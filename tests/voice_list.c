#include <assert.h>
#include <stdbool.h>
#include <stdint.h>
#include <stdio.h>
#include <string.h>
enum { MCPX_HW_MAX_VOICES=256, NV_PAVS_VOICE_TAR_PITCH_LINK=0, NV_PAVS_VOICE_TAR_PITCH_LINK_NEXT_VOICE_HANDLE=65535,
    NV_PAVS_VOICE_CFG_FMT=1, NV_PAVS_VOICE_CFG_FMT_LOOP=1, NV_PAVS_VOICE_PAR_STATE=2, NV_PAVS_VOICE_PAR_STATE_ACTIVE_VOICE=1,
    NV_PAVS_VOICE_PAR_STATE_PAUSED=2, NV_PAVS_VOICE_PAR_STATE_EACUR=4,
    NV_PAVS_VOICE_PAR_STATE_EFCUR_RELEASE=6, NV_PAVS_VOICE_PAR_STATE_EFCUR_FORCE_RELEASE=7 };
typedef struct { unsigned regs[3], link[256], loop[256], active[256], paused[256], envelope[256]; } MCPXAPUState;
static const struct { unsigned top; } voice_list_regs[]={{0},{1},{2}};
static unsigned voice_get_mask(MCPXAPUState *d,unsigned v,unsigned off,unsigned mask){
    assert(v<256);
    if(off==NV_PAVS_VOICE_CFG_FMT)return d->loop[v];
    if(off==NV_PAVS_VOICE_PAR_STATE)return mask==NV_PAVS_VOICE_PAR_STATE_ACTIVE_VOICE?d->active[v]
        :mask==NV_PAVS_VOICE_PAR_STATE_PAUSED?d->paused[v]:d->envelope[v];
    return d->link[v];
}
static void voice_set_mask(MCPXAPUState *d,unsigned v,unsigned off,unsigned mask,unsigned next){
    assert(v<256);(void)off;(void)mask;d->link[v]=next;
}
#include "../native/voice_list.h"
static unsigned count(MCPXAPUState *d,unsigned list){
    VoiceVisits seen={0};unsigned n=0;
    for(unsigned v=d->regs[list];visit_voice(&seen,v);v=d->link[v])++n;
    return n;
}
/* The mix (244-246) and the four output voices (67-64) in one chain, behind two short voices. */
static void mix_list(MCPXAPUState *d){
    static const unsigned chain[]={214,216,244,245,246,67,66,65,64};
    memset(d,0,sizeof *d);
    for(unsigned v=0;v<256;v++)d->link[v]=v;
    d->regs[0]=214;d->regs[1]=d->regs[2]=0xffff;
    for(unsigned i=0;i<9;i++){
        d->link[chain[i]]=i==8?0xffff:chain[i+1];
        d->active[chain[i]]=1;d->loop[chain[i]]=i>1;
    }
}
static void lost_voices(void){
    MCPXAPUState d;VoiceVisits lost;
    mix_list(&d);assert(find_lost_voices(&d,&lost)==0);
    /* Two unlinks at once: the head stays on a voice that points to itself. */
    d.regs[0]=216;d.link[216]=216;d.active[214]=d.active[216]=0;
    assert(find_lost_voices(&d,&lost)==7);
    VoiceVisits none={0};
    assert(rejoin_lost_voices(&d,&none)==0 && d.link[216]==216);   /* seen once only: leave it */
    assert(rejoin_lost_voices(&d,&lost)==7);
    assert(d.link[216]==244 && d.link[246]==67 && d.link[64]==0xffff && find_lost_voices(&d,&lost)==0);
    relink_voice(&d,216,1,0);                                       /* the title starts that voice again */
    assert(d.regs[0]==216 && d.link[216]==244 && find_lost_voices(&d,&lost)==0);
    mix_list(&d);d.regs[0]=0xffff;find_lost_voices(&d,&lost);       /* an empty list */
    assert(rejoin_lost_voices(&d,&lost)==7 && d.regs[0]==244);
    mix_list(&d);d.regs[0]=0xffff;d.link[64]=244;find_lost_voices(&d,&lost);   /* a ring */
    assert(rejoin_lost_voices(&d,&lost)==7 && find_lost_voices(&d,&lost)==0);
    /* Voices the title stopped, paused or never looped stay off. */
    mix_list(&d);d.regs[0]=0xffff;
    for(unsigned v=0;v<256;v++)d.envelope[v]=v&1?6:7;
    assert(find_lost_voices(&d,&lost)==0);
    mix_list(&d);d.regs[0]=0xffff;for(unsigned v=0;v<256;v++)d.paused[v]=1;
    assert(find_lost_voices(&d,&lost)==0);
    mix_list(&d);d.regs[0]=0xffff;memset(d.loop,0,sizeof d.loop);
    assert(find_lost_voices(&d,&lost)==0);
    puts("Lost looping voices rejoin the list; stopped, paused and one-shot voices stay off");
}
int main(void){
    MCPXAPUState d;memset(&d,0xff,sizeof d);
    for(unsigned i=0;i<256;i++)relink_voice(&d,i,1,0);
    assert(count(&d,0)==256);
    for(unsigned i=0;i<60000;i++){
        unsigned v=(i*37)%256,which=(i/19)%3;
        relink_voice(&d,v,which+1,0);
        relink_voice(&d,v,which+1,0);
        if(i%7==0)relink_voice(&d,(v+1)%256,0,v);
        relink_voice(&d,v,0,v);
        assert(count(&d,0)+count(&d,1)+count(&d,2)==256);
    }
    d.regs[0]=254;d.link[254]=254;assert(count(&d,0)==1);
    d.link[254]=255;d.link[255]=254;assert(count(&d,0)==2);
    d.link[255]=420;assert(count(&d,0)==2);
    lost_voices();
    puts("60,000 voice restarts, relocation, cyclic and invalid links passed");
}
