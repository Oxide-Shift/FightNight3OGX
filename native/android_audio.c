#include <aaudio/AAudio.h>
#include <stdio.h>
#include <pthread.h>
#include <math.h>
#include "audio_ring.h"

static AAudioStream *stream;
static pthread_mutex_t output_lock=PTHREAD_MUTEX_INITIALIZER;
static int sleeping,requested,retry_pings;
static atomic_int reopen,stream_error;
static void output_error(AAudioStream *source,void *user,aaudio_result_t error){
    (void)source;(void)user;
    atomic_store(&stream_error,error);
}
static AudioRing queue={.prime=PRIME_FRAMES};
static atomic_int device_xruns, online;
static atomic_uint clock_recoveries, callbacks, stalls;
static unsigned submitted,old_under,old_drops,old_refills;

#ifdef AUDIO_TEST_CLOCK
static int64_t test_clock_ms;
static int64_t audio_clock_ms(void){return test_clock_ms;}
#else
#include <time.h>
static int64_t audio_clock_ms(void){
    struct timespec t;clock_gettime(CLOCK_MONOTONIC,&t);return (int64_t)t.tv_sec*1000+t.tv_nsec/1000000;
}
#endif

static aaudio_data_callback_result_t render(AAudioStream *source,void *user,void *dest,int32_t frames){
    (void)source;(void)user;
    atomic_fetch_add_explicit(&callbacks,1,memory_order_relaxed);
    if(frames>0)ring_read(&queue,dest,(unsigned)frames);
    return AAUDIO_CALLBACK_RESULT_CONTINUE;
}

/* A stream can stop asking for audio without an error callback (seen as game sound going silent for good while the
 * Java-side music played on). The game keeps mixing, so a stream that takes no callback for STALL_MS while the mixer
 * writes or drops blocks is reopened like a reported error. Called with output_lock held. */
enum { STALL_MS=1500 };
static unsigned seen_callbacks,seen_written;
static int suspect;
static int64_t quiet_since;
static int output_stalled(void){
    unsigned c=atomic_load(&callbacks),w=atomic_load(&queue.head)+atomic_load(&queue.drops);
    int64_t now=audio_clock_ms();
    int producing=w!=seen_written;
    seen_written=w;
    if(!stream || sleeping || c!=seen_callbacks || !producing){seen_callbacks=c;suspect=0;return 0;}
    if(!suspect){suspect=1;quiet_since=now;return 0;}
    return now-quiet_since>=STALL_MS;
}
static int open_output(void){
    if(stream)return 1;
    AAudioStreamBuilder *builder=NULL;
    if(AAudio_createStreamBuilder(&builder)!=AAUDIO_OK)return 0;
    AAudioStreamBuilder_setDirection(builder,AAUDIO_DIRECTION_OUTPUT);
    AAudioStreamBuilder_setFormat(builder,AAUDIO_FORMAT_PCM_I16);
    AAudioStreamBuilder_setChannelCount(builder,2);
    AAudioStreamBuilder_setSampleRate(builder,48000);
    AAudioStreamBuilder_setUsage(builder,AAUDIO_USAGE_GAME);
    AAudioStreamBuilder_setPerformanceMode(builder,AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
    AAudioStreamBuilder_setErrorCallback(builder,output_error,NULL);
    AAudioStreamBuilder_setDataCallback(builder,render,NULL);
    aaudio_result_t result=AAudioStreamBuilder_openStream(builder,&stream);
    AAudioStreamBuilder_delete(builder);
    if(result!=AAUDIO_OK)return 0;
    int burst=AAudioStream_getFramesPerBurst(stream);
    if(AAudioStream_getSampleRate(stream)==48000 && AAudioStream_getChannelCount(stream)==2 &&
       AAudioStream_getFormat(stream)==AAUDIO_FORMAT_PCM_I16){
        if(burst>0 && burst<=2048)AAudioStream_setBufferSizeInFrames(stream,burst*4);
        if(AAudioStream_requestStart(stream)==AAUDIO_OK){atomic_store(&online,1);return 1;}
    }
    AAudioStream_close(stream);stream=NULL;return 0;
}
static void close_output(void){
    atomic_store(&online,0);
    if(stream){
        AAudioStream_requestStop(stream);
        AAudioStream_close(stream);
        stream=NULL;
    }
    atomic_store(&stream_error,AAUDIO_OK);
    suspect=0;
    /* No callback or producer can now access the sample storage. */
    atomic_store(&queue.tail,atomic_load(&queue.head));
    queue.prime=PRIME_FRAMES;queue.gain=queue.stable=queue.shortCallbacks=queue.crossfade=0;
    queue.playing=0;
    submitted=0;
}
int xa2_init(void){
    pthread_mutex_lock(&output_lock);requested=1;
    int ok=sleeping || open_output();
    atomic_store(&reopen,!ok);
    pthread_mutex_unlock(&output_lock);return ok;
}
void xa2_shutdown(void){
    pthread_mutex_lock(&output_lock);requested=0;atomic_store(&reopen,0);close_output();
    queue.startup=(AudioStartup){0};pthread_mutex_unlock(&output_lock);
}
void fight_audio_sleep(int value){
    pthread_mutex_lock(&output_lock);
    if(value!=sleeping){
        sleeping=value;
        atomic_store(&reopen,0);
        retry_pings=0;
        if(sleeping)close_output();
        else if(requested && !open_output())atomic_store(&reopen,1);
    }
    pthread_mutex_unlock(&output_lock);
}
/* Some routes become available shortly after unlock. Retry off the game and
 * audio threads, using the existing foreground heartbeat. */
void fight_audio_check_route(void){
    pthread_mutex_lock(&output_lock);
    int error=atomic_load(&stream_error);
    if(stream && error!=AAUDIO_OK){
        fprintf(stderr,"[Fight Night] audio stream error %d; reopening output\n",(int)error);
        close_output();retry_pings=3;atomic_store(&reopen,1);
    }else if(output_stalled()){
        unsigned n=atomic_fetch_add(&stalls,1)+1;
        printf("FNR3/1 AUDIOSTALL %u\n",n);fflush(stdout);
        fprintf(stderr,"[Fight Night] audio output took no samples for %d ms; reopening output\n",(int)STALL_MS);
        close_output();retry_pings=3;atomic_store(&reopen,1);
    }
    if(requested && !sleeping && !stream && ++retry_pings>=4){
        retry_pings=0;
        if(open_output())atomic_store(&reopen,0);
    }
    pthread_mutex_unlock(&output_lock);
}
int xa2_is_active(void){return atomic_load(&online);}
/* The game's own mix (EA Trax plays separately on the Java side), metered every 3 s of audio so a silent game
 * can be told apart from a quiet one in logs. */
static unsigned level_frames;static int level_peak;static double level_sum;
static void meter_level(const int16_t *pcm,int frames){
    for(int i=0;i<frames*2;i++){int v=pcm[i]<0?-pcm[i]:pcm[i];if(v>level_peak)level_peak=v;level_sum+=(double)v*v;}
    if((level_frames+=(unsigned)frames)>=48000*3){
        printf("FNR3/1 AUDIOLEVEL peak=%d rms=%d\n",level_peak,(int)sqrt(level_sum/(level_frames*2.0)));fflush(stdout);
        level_frames=0;level_peak=0;level_sum=0;
    }
}
int xa2_submit_samples(const int16_t *pcm,int frames){
    if(frames<=0 || !atomic_load(&online))return 0;
    pthread_mutex_lock(&output_lock);
    meter_level(pcm,frames);
    int ok=stream && ring_write(&queue,pcm,(unsigned)frames);
    if(ok && (submitted+=(unsigned)frames)>=48000){
        atomic_store(&device_xruns,AAudioStream_getXRunCount(stream));submitted=0;
    }
    pthread_mutex_unlock(&output_lock);
    return ok;
}
int64_t fight_audio_recover_clock(int64_t now,int64_t period){
    atomic_fetch_add(&clock_recoveries,1);
    unsigned w=atomic_load_explicit(&queue.head,memory_order_acquire);
    unsigned r=atomic_load_explicit(&queue.tail,memory_order_acquire);
    return ring_recover_clock(w-r,now,period);
}
void fight_audio_hitch_stats(char *out,size_t size){
    unsigned r=atomic_load_explicit(&queue.tail,memory_order_acquire);
    unsigned w=atomic_load_explicit(&queue.head,memory_order_acquire);
    snprintf(out,size,"queued_frames=%u gaps=%u drops=%u xruns=%d clock_recoveries=%u",
             w-r,atomic_load(&queue.underruns),atomic_load(&queue.drops),
             atomic_load(&device_xruns),atomic_load(&clock_recoveries));
}
int xa2_get_buffer_size(void){return 256;}
int xa2_channels(void){return 2;}
int xa2_queued(void){
    unsigned r=atomic_load_explicit(&queue.tail,memory_order_acquire);
    return (int)((atomic_load_explicit(&queue.head,memory_order_acquire)-r)/256);
}
void xa2_surround_push(const int16_t *samples,int count){(void)samples;(void)count;}
void fight_audio_report(void){
    if(!atomic_load(&online)){fprintf(stderr,"[Fight Night] audio output unavailable\n");return;}
    fprintf(stderr,"[Fight Night] audio gaps %u drops %u xruns %d\n",atomic_load(&queue.underruns),
            atomic_load(&queue.drops),atomic_load(&device_xruns));
}
void xa2_take_stats(int *under,int *drop,int *min,int *waits,int *refill){
    unsigned u=atomic_load(&queue.underruns),d=atomic_load(&queue.drops),f=atomic_load(&queue.refills);
    if(under)*under=(int)(u-old_under);
    if(drop)*drop=(int)(d-old_drops);
    if(refill)*refill=(int)(f-old_refills);
    if(min)*min=xa2_queued();
    if(waits)*waits=0;
    old_under=u;old_drops=d;old_refills=f;
}
