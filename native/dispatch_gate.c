/* One DISPATCH_LEVEL context at a time, as on the Xbox's single CPU.
 *
 * The console has one processor. A thread that raises IRQL to DISPATCH_LEVEL
 * (a spinlock, KeRaiseIrqlToDpcLevel) cannot be interrupted by a DPC, and the
 * XDK relies on that instead of real locks: XPP, the USB driver, edits its
 * transfer lists at DISPATCH_LEVEL on the game thread and completes transfers
 * in its DPC.
 *
 * Here, game threads run in parallel, and DPCs run on the timer thread and the
 * USB interrupt on the controller thread. The kernel only counted raised
 * threads, and the controller checked that count before calling the ISR, which
 * still leaves a window. The DPC drain did not check at all. So XPP's
 * transfer-completion routine could retire a transfer the game thread was
 * replacing at that moment, mostly rumble during a stagger. The retired
 * transfer's request pointer was stale, and the routine faulted writing through
 * it (exit 139 at module offset 0244748c on a Mali phone and on the Thor).
 *
 * This gate makes those contexts take turns: a game thread holds it from
 * raising to DISPATCH_LEVEL until it lowers again, and the DPC drain and the
 * USB ISR hold it while they run. It is recursive per thread. Waits are
 * bounded (FIGHT_GATE_WAIT_MS): a raise that is never lowered must not freeze
 * the game. After the timeout the caller runs anyway, as every build before
 * this one did, and the timeout is counted and logged.
 * FNR3_DISPATCH_GATE=0 turns the gate off. */
#include <stdatomic.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#ifdef _WIN32
#include <windows.h>
#else
#include <pthread.h>
#include <sched.h>
#include <time.h>
#include <unistd.h>
#endif

#define FIGHT_GATE_WAIT_MS 200u
#define DISPATCH 2

#ifdef _WIN32
static CRITICAL_SECTION gate;
static INIT_ONCE gate_once = INIT_ONCE_STATIC_INIT;
static BOOL CALLBACK gate_init(PINIT_ONCE o, PVOID p, PVOID *c) {
    (void)o; (void)p; (void)c;
    InitializeCriticalSection(&gate);
    return TRUE;
}
static int gate_try(void) { InitOnceExecuteOnce(&gate_once, gate_init, NULL, NULL); return TryEnterCriticalSection(&gate) != 0; }
static void gate_unlock(void) { LeaveCriticalSection(&gate); }
static void gate_pause(unsigned spins) { if (spins < 64) SwitchToThread(); else Sleep(1); }
static uint64_t gate_ms(void) { return GetTickCount64(); }
static unsigned long gate_tid(void) { return (unsigned long)GetCurrentThreadId(); }
#else
static pthread_mutex_t gate = PTHREAD_RECURSIVE_MUTEX_INITIALIZER_NP;
static int gate_try(void) { return pthread_mutex_trylock(&gate) == 0; }
static void gate_unlock(void) { pthread_mutex_unlock(&gate); }
static void gate_pause(unsigned spins) {
    if (spins < 64) { sched_yield(); return; }
    struct timespec t = {0, 1000000};
    nanosleep(&t, NULL);
}
static uint64_t gate_ms(void) {
    struct timespec t;
    clock_gettime(CLOCK_MONOTONIC, &t);
    return (uint64_t)t.tv_sec * 1000u + (uint64_t)t.tv_nsec / 1000000u;
}
static unsigned long gate_tid(void) { return (unsigned long)gettid(); }
#endif

static _Thread_local int depth;     /* nesting on this thread */
static _Thread_local int owned;     /* this thread holds the lock (not a timed-out pass) */
static atomic_ulong owner;          /* thread id of the holder, for the timeout log */
static atomic_uint waits, timeouts, device_waits;

static int gate_on(void) {
    static int on = -1;
    if (on < 0) {
        const char *e = getenv("FNR3_DISPATCH_GATE");
        on = !(e && e[0] == '0');
    }
    return on;
}

/* device: a DPC or ISR is asking. Each device wait is a moment when, before
 * this gate, that routine would have run inside a game thread's raised section. */
static void take(int device) {
    if (depth++ > 0) return;
    if (gate_try()) { owned = 1; atomic_store(&owner, gate_tid()); return; }
    unsigned w = atomic_fetch_add(&waits, 1) + 1;
    unsigned dw = device ? atomic_fetch_add(&device_waits, 1) + 1 : atomic_load(&device_waits);
    if (w >= 64 && !(w & (w - 1))) {
        fprintf(stderr, "[Fight Night] dispatch gate: %u waits (%u by a DPC or ISR)\n", w, dw);
        fflush(stderr);
    }
    uint64_t start = gate_ms();
    for (unsigned spins = 0;; spins++) {
        gate_pause(spins);
        if (gate_try()) { owned = 1; atomic_store(&owner, gate_tid()); return; }
        if (gate_ms() - start >= FIGHT_GATE_WAIT_MS) break;
    }
    owned = 0;
    unsigned n = atomic_fetch_add(&timeouts, 1) + 1;
    if (n <= 5 || !(n & (n - 1))) {
        fprintf(stderr, "[Fight Night] dispatch gate: thread %lu waited %u ms for thread %lu; running anyway (%u)\n",
                gate_tid(), FIGHT_GATE_WAIT_MS, (unsigned long)atomic_load(&owner), n);
        fflush(stderr);
    }
}

static void give_all(void) {
    depth = 0;
    if (owned) { owned = 0; atomic_store(&owner, 0); gate_unlock(); }
}

/* Every IRQL change made by guest code (KfRaiseIrql, KfLowerIrql,
 * KeRaiseIrqlToDpcLevel). Only crossings of DISPATCH_LEVEL matter. */
void fight_gate_irql(int old_level, int new_level) {
    if (!gate_on()) return;
    int was = old_level >= DISPATCH, now = new_level >= DISPATCH;
    if (now && !was) take(0);
    else if (was && !now && depth > 0) {
        if (--depth == 0 && owned) { owned = 0; atomic_store(&owner, 0); gate_unlock(); }
    }
}

/* Around a DPC or the USB ISR. Returns the depth to hand back to
 * fight_gate_leave, which restores it even if the routine changed IRQL
 * in an unbalanced way. */
int fight_gate_enter(void) {
    if (!gate_on()) return -1;
    int saved = depth;
    take(1);
    return saved;
}

void fight_gate_leave(int saved) {
    if (saved < 0 || !gate_on()) return;
    if (saved == 0) give_all();
    else depth = saved;
}

void fight_gate_stats(unsigned *wait_count, unsigned *timeout_count) {
    *wait_count = atomic_load(&waits);
    *timeout_count = atomic_load(&timeouts);
}
