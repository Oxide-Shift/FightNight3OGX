/* A DPC (or the USB ISR) never runs while a game thread is at DISPATCH_LEVEL, and the
 * reverse; nesting does not deadlock; a raise that is never lowered costs a bounded wait. */
#include <windows.h>
#include <assert.h>
#include <stdio.h>
#include <stdlib.h>
void fight_gate_irql(int old_level, int new_level);
int fight_gate_enter(void);
void fight_gate_leave(int saved);
void fight_gate_stats(unsigned *waits, unsigned *timeouts);

static volatile LONG in_guest, in_dpc, overlaps, phase, rounds;

/* The game thread: XPP edits its transfer lists at DISPATCH_LEVEL. */
static DWORD WINAPI guest(LPVOID p) {
    (void)p;
    for (int i = 0; i < 20000; i++) {
        fight_gate_irql(0, 2);
        InterlockedExchange(&in_guest, 1);
        if (in_dpc) InterlockedIncrement(&overlaps);
        fight_gate_irql(2, 2);          /* a spinlock taken inside: no crossing */
        if (!(i & 63)) Sleep(0);
        InterlockedExchange(&in_guest, 0);
        fight_gate_irql(2, 0);
    }
    return 0;
}

/* The timer thread draining DPCs, and the controller thread's ISR. */
static DWORD WINAPI dpc(LPVOID p) {
    (void)p;
    while (InterlockedCompareExchange(&phase, 0, 0) == 0) {
        int saved = fight_gate_enter();
        InterlockedExchange(&in_dpc, 1);
        if (in_guest) InterlockedIncrement(&overlaps);
        /* The DPC raises and lowers inside itself, without crossing DISPATCH_LEVEL. */
        fight_gate_irql(2, 5); fight_gate_irql(5, 2);
        InterlockedExchange(&in_dpc, 0);
        fight_gate_leave(saved);
        InterlockedIncrement(&rounds);
    }
    return 0;
}

static DWORD WINAPI leaker(LPVOID p) {
    (void)p;
    fight_gate_irql(0, 2);              /* never lowered */
    InterlockedExchange(&phase, 2);
    Sleep(INFINITE);
    return 0;
}

int main(void) {
    HANDLE g = CreateThread(NULL, 0, guest, NULL, 0, NULL);
    HANDLE d = CreateThread(NULL, 0, dpc, NULL, 0, NULL);
    WaitForSingleObject(g, INFINITE);
    InterlockedExchange(&phase, 1);
    WaitForSingleObject(d, INFINITE);
    assert(overlaps == 0 && rounds > 0);

    /* Same thread: a DPC entered at DISPATCH_LEVEL nests, and an unbalanced lower inside
     * the routine does not leave the gate held after leave. */
    fight_gate_irql(0, 2);
    int saved = fight_gate_enter();
    fight_gate_leave(saved);
    fight_gate_irql(2, 0);
    saved = fight_gate_enter();
    fight_gate_irql(2, 0);              /* routine lowers below DISPATCH... */
    fight_gate_irql(0, 2);              /* ...and raises again */
    fight_gate_leave(saved);
    unsigned waits0, timeouts0;
    fight_gate_stats(&waits0, &timeouts0);
    assert(timeouts0 == 0);

    /* Another thread can take it now (it was released). */
    InterlockedExchange(&phase, 0);
    HANDLE again = CreateThread(NULL, 0, dpc, NULL, 0, NULL);
    while (InterlockedCompareExchange(&rounds, 0, 0) < 10) Sleep(1);
    LONG before = rounds; Sleep(20); assert(rounds > before);
    InterlockedExchange(&phase, 1);
    WaitForSingleObject(again, INFINITE);

    /* A leaked raise: DPCs still run, each after a bounded wait. */
    InterlockedExchange(&phase, 0);
    CreateThread(NULL, 0, leaker, NULL, 0, NULL);
    while (InterlockedCompareExchange(&phase, 0, 0) != 2) Sleep(1);
    ULONGLONG t0 = GetTickCount64();
    saved = fight_gate_enter();
    fight_gate_leave(saved);
    ULONGLONG waited = GetTickCount64() - t0;
    unsigned waits, timeouts;
    fight_gate_stats(&waits, &timeouts);
    assert(timeouts == 1 && waited >= 150 && waited < 2000);
    printf("Dispatch gate: %ld DPC rounds against 20000 raised sections, no overlap; leaked raise cost %llu ms (%u waits)\n",
           (long)rounds, (unsigned long long)waited, waits);
    return 0;
}
