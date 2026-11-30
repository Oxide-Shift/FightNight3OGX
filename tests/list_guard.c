/* The guarded sound-list routines in native/title_hooks.c (insert 0x002BCD15, unlink 0x002BCD2F) match the original
 * translated routines whenever the list is consistent, and skip the double unlink and double insert that corrupt it.
 * Built with -I <build>/gen (recomp_types.h) and native/title_hooks.c. */
#include "recomp_types.h"
#include <assert.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

ptrdiff_t g_xbox_mem_offset;
RECOMP_TLS uint32_t g_eax, g_ecx, g_edx, g_esp;
int xbox_DspAckAdd(uint32_t address) { (void)address; return 0; }
void sub_002BCD15(void);
void sub_002BCD2F(void);

enum { RAM = 1 << 20, NODES = 0x10000, COUNT = 48, STRIDE = 0x24, HEAD = 0xE0000, STACK = 0xF0000 };
static uint8_t *ram;

/* The translated originals, transcribed from the generated C. */
static void original_insert(void) {
    g_edx = MEM32(g_ecx); g_eax = MEM32(g_esp + 4);
    MEM32(g_eax + 4) = 0; MEM32(g_eax) = g_edx; g_edx = MEM32(g_ecx);
    if (g_edx) MEM32(g_edx + 4) = g_eax;
    MEM32(g_ecx) = g_eax; g_esp += 8;
}
static void original_unlink(void) {
    g_edx = MEM32(g_ecx); g_eax = MEM32(g_esp + 4);
    if (g_eax == g_edx) { g_edx = MEM32(g_edx); MEM32(g_ecx) = g_edx; }
    g_ecx = MEM32(g_eax + 4);
    if (g_ecx) { g_edx = MEM32(g_eax); MEM32(g_ecx) = g_edx; }
    g_ecx = MEM32(g_eax);
    if (g_ecx) { g_eax = MEM32(g_eax + 4); MEM32(g_ecx + 4) = g_eax; }
    g_esp += 8;
}

static void call(void (*fn)(void), uint32_t head, uint32_t node) {
    g_esp = STACK; MEM32(STACK) = 0x00123456u; MEM32(STACK + 4) = node; g_ecx = head;
    fn();
    assert(g_esp == STACK + 8);
}
static uint32_t node(int i) { return NODES + (uint32_t)i * STRIDE; }
/* The list memory (head and nodes) matches a snapshot; the call's own stack slot is not part of it. */
static int same(const uint8_t *snapshot) {
    return memcmp(snapshot + NODES, ram + NODES, COUNT * STRIDE) == 0 && memcmp(snapshot + HEAD, ram + HEAD, 4) == 0;
}
static int length(void) {
    int n = 0; uint32_t prev = 0;
    for (uint32_t p = MEM32(HEAD); p; p = MEM32(p), n++) { assert(MEM32(p + 4) == prev); prev = p; assert(n < COUNT); }
    return n;
}

int main(void) {
    ram = calloc(1, RAM);
    g_xbox_mem_offset = (ptrdiff_t)(uintptr_t)ram;

    /* 1. Consistent use: same memory and registers as the originals. */
    static uint8_t mirror[RAM];
    int linked[COUNT] = {0};
    srand(7);
    enum { SPAN = COUNT * STRIDE };
    static uint8_t before[SPAN], after[SPAN];
    for (int step = 0; step < 20000; step++) {
        int i = rand() % COUNT;
        void (*guarded)(void) = linked[i] ? sub_002BCD2F : sub_002BCD15;
        void (*plain)(void) = linked[i] ? original_unlink : original_insert;
        uint32_t head = MEM32(HEAD);
        memcpy(before, ram + NODES, SPAN);
        call(plain, HEAD, node(i));
        uint32_t want[4] = {g_eax, g_ecx, g_edx, MEM32(HEAD)};
        memcpy(after, ram + NODES, SPAN);
        memcpy(ram + NODES, before, SPAN); MEM32(HEAD) = head;
        call(guarded, HEAD, node(i));
        assert(memcmp(after, ram + NODES, SPAN) == 0 && MEM32(HEAD) == want[3]);
        assert(g_eax == want[0] && g_ecx == want[1] && g_edx == want[2]);
        linked[i] = !linked[i];
        length();
    }

    /* 2. Double unlink after the neighbours changed (the crash): the original corrupts the list, the guard skips. */
    memset(ram, 0, RAM);
    uint32_t a = node(0), b = node(1), c = node(2);
    call(sub_002BCD15, HEAD, a); call(sub_002BCD15, HEAD, b); call(sub_002BCD15, HEAD, c); /* c b a */
    call(sub_002BCD2F, HEAD, b);                                                          /* c a; b stale */
    call(sub_002BCD2F, HEAD, a);                                                          /* c; a stale */
    memset(ram + a, 0xEE, STRIDE);                                                        /* a's memory reused */
    memcpy(mirror, ram, RAM);
    call(original_unlink, HEAD, b);
    assert(MEM32(c) != 0);                       /* original: c->next now points at reused memory */
    memcpy(ram, mirror, RAM);
    call(sub_002BCD2F, HEAD, b);
    assert(same(mirror) && MEM32(HEAD) == c && MEM32(c) == 0 && length() == 1);

    /* 3. Insert of a node already in the list: the original makes it point at itself. */
    call(sub_002BCD15, HEAD, a);                 /* a c */
    memcpy(mirror, ram, RAM);
    call(sub_002BCD15, HEAD, a);
    assert(same(mirror) && length() == 2);
    call(sub_002BCD15, HEAD, c);                 /* c is linked (not at the head) */
    assert(same(mirror) && length() == 2);

    /* 4. Garbage pointers are refused without touching memory (nothing outside guest RAM is read). */
    MEM32(node(5)) = 0x7F123456u; MEM32(node(5) + 4) = 0x00000002u;
    memcpy(mirror, ram, RAM);
    call(sub_002BCD2F, HEAD, node(5));
    call(sub_002BCD2F, HEAD, 0x00000004u);
    call(sub_002BCD2F, HEAD, 0xFFFFFFF0u);
    call(sub_002BCD15, HEAD, 0x00000006u);
    assert(same(mirror) && length() == 2);

    /* 5. Unlink the head and the tail. */
    call(sub_002BCD2F, HEAD, a); assert(MEM32(HEAD) == c && MEM32(c + 4) == 0 && length() == 1);
    call(sub_002BCD2F, HEAD, c); assert(MEM32(HEAD) == 0 && length() == 0);
    puts("list guard: consistent ops match the original; stale unlink, double insert and bad pointers skipped");
    return 0;
}
