/* The sound chip's interrupt and a game thread each retire a finished voice, through the disc's own
 * translated unlink routine. The game mixes everything into one looping buffer (three linked voices,
 * here 244-246) behind the short-lived ones. Two unlinks at once can leave the list head on a voice that
 * points to itself: the mix drops off the list, all sound stops, and the game waits for ever for speech
 * to end (career training stayed on "Training complete"). The dispatch gate keeps them apart.
 * Argument "ungated": run without the gate and only count the losses. */
#include <windows.h>
#include <assert.h>
#include <stdint.h>
#include <stdio.h>
#include <string.h>
#include "recomp_types.h"

enum { OWNER=0x10000, FIRST=0x30000, SECOND=0x31000, MIX=0x32000, TABLE=0x60000, HEAD=OWNER+0x488, TOP=0xFE802054u, ROUNDS=200000 };
ptrdiff_t g_xbox_mem_offset;
ptrdiff_t xbox_GetMemoryOffset(void){return g_xbox_mem_offset;}
RECOMP_TLS uint32_t g_eax,g_ebx,g_ecx,g_edx,g_esi,g_edi,g_esp,g_ebp,g_seh_ebp;
RECOMP_TLS int g_loop_budget=4096;
void recomp_loop_yield(void){g_loop_budget=4096;}
void sub_0046CB0E(void);
void sub_0046DD4C(void){g_esp+=4;}   /* clears the flags given in dx */
void unlink_import(uint32_t site){(void)site;assert(!"unexpected kernel call");}
void fight_gate_irql(int old_level,int new_level);
int fight_gate_enter(void);
void fight_gate_leave(int saved);
void fight_gate_stats(unsigned *waits,unsigned *timeouts);

static int gated=1;
static volatile LONG round_no,ready,done;

static void node(uint32_t v,uint32_t previous,uint32_t next){
    MEM32(v+0x4c)=next;MEM32(v+0x50)=previous;
}
static void voice(uint32_t v,unsigned slot,unsigned count){
    MEM32(v+8)=OWNER;MEM16(v+0x12)=0x8001;MEM8(v+0x64)=(uint8_t)count;MEM8(v+0x65)=0;
    for(unsigned i=0;i<count;i++)MEM16(v+0xc+i*2)=(uint16_t)(slot+i);
}
static void link_slot(unsigned slot,unsigned next){MEM32(TABLE+slot*128+0x7c)=0x12340000u|next;}
static void rebuild(void){
    voice(FIRST,214,2);voice(SECOND,216,2);voice(MIX,244,3);
    node(FIRST,HEAD,SECOND+0x4c);node(SECOND,FIRST+0x4c,MIX+0x4c);node(MIX,SECOND+0x4c,HEAD);
    MEM32(HEAD)=FIRST+0x4c;MEM32(HEAD+4)=MIX+0x4c;
    link_slot(214,215);link_slot(215,216);link_slot(216,217);link_slot(217,244);
    link_slot(244,245);link_slot(245,246);link_slot(246,0xffff);
    MEM32(TOP)=214;MEM32(TOP+4)=0xffff;MEM32(TOP+8)=0xffff;
}
static int mix_reachable(void){
    unsigned at=MEM32(TOP)&0xffff,found=0;
    for(unsigned i=0;i<256&&at<256;i++){
        if(at>=244&&at<=246)found|=1u<<(at-244);
        unsigned next=MEM32(TABLE+at*128+0x7c)&0xffff;
        if(next==at)break;
        at=next;
    }
    return found==7;
}
static void unlink_voice(uint32_t v,uint32_t stack){
    g_ecx=v;g_esp=stack;g_ebp=stack+0x100;MEM32(g_esp)=0;MEM32(g_esp+4)=0;
    sub_0046CB0E();
    assert(g_esp==stack+8);
}
static void meet(LONG n){
    InterlockedIncrement(&ready);
    while(round_no!=n)YieldProcessor();
}
static DWORD WINAPI interrupt_thread(LPVOID p){
    (void)p;
    for(LONG n=1;n<=ROUNDS;n++){
        meet(n);
        int saved=gated?fight_gate_enter():-1;       /* as apu_deliver_irq does */
        unlink_voice(n&1?FIRST:SECOND,0x7000);
        if(gated)fight_gate_leave(saved);
        InterlockedIncrement(&done);
    }
    return 0;
}
static DWORD WINAPI game_thread(LPVOID p){
    (void)p;
    for(LONG n=1;n<=ROUNDS;n++){
        meet(n);
        fight_gate_irql(0,2);                        /* KfRaiseIrql in the disc's lock */
        unlink_voice(n&1?SECOND:FIRST,0x9000);
        fight_gate_irql(2,0);
        InterlockedIncrement(&done);
    }
    return 0;
}
int main(int argc,char **argv){
    gated=!(argc>1&&!strcmp(argv[1],"ungated"));
    /* The whole guest address range, so the chip's registers are plain memory at their own addresses. */
    uint8_t *space=VirtualAlloc(NULL,1ull<<32,MEM_RESERVE,PAGE_NOACCESS);
    assert(space);
    assert(VirtualAlloc(space,0x500000,MEM_COMMIT,PAGE_READWRITE)&&VirtualAlloc(space+0xFE800000u,0x10000,MEM_COMMIT,PAGE_READWRITE));
    g_xbox_mem_offset=(ptrdiff_t)space;
    MEM32(0x471bd0)=TABLE;MEM32(0x4712b8)=0x2054;MEM32(0x4712bc)=0x2058;MEM32(0x4712c0)=0x205c;
    HANDLE threads[2]={CreateThread(NULL,0,interrupt_thread,NULL,0,NULL),CreateThread(NULL,0,game_thread,NULL,0,NULL)};
    unsigned lost=0;
    for(LONG n=1;n<=ROUNDS;n++){
        while(ready!=2)YieldProcessor();
        ready=0;done=0;rebuild();
        InterlockedExchange(&round_no,n);
        while(done!=2)YieldProcessor();
        lost+=!mix_reachable();
    }
    WaitForMultipleObjects(2,threads,TRUE,INFINITE);
    unsigned waits,timeouts;
    fight_gate_stats(&waits,&timeouts);
    printf("Voice unlink: the mix was lost in %u of %d simultaneous unlinks (%s, %u waits)\n",lost,ROUNDS,gated?"gated":"ungated",waits);
    if(gated)assert(lost==0&&timeouts==0);
    return 0;
}