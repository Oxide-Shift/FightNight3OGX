#include "recomp_types.h"
#include <stdio.h>

extern int xbox_DspAckAdd(uint32_t address);

/* The guest sends its effects image to the Xbox general-purpose DSP and
   polls the command word at 0x0046A1D5. Register the live mailbox with the
   runtime's DSP service before the guest publishes its first command. */
void sub_0046A06E_enter(void) {
    uint32_t device = MEM32(g_ecx + 8);
    uint32_t descriptor = MEM32(device + 0x10);
    uint32_t image = MEM32(descriptor);
    xbox_DspAckAdd(image + 0x810);
}

/* The sound library keeps intrusive doubly linked lists ({next, prev} at the start of each node, the list head is a
   single pointer). 0x002BCD15 pushes a node at the head and 0x002BCD2F unlinks one; both are thiscall with ecx = head
   and the node at [esp+4], ret 4. The six per-voice ramp timers on the sound timer list count as linked exactly when
   their rate is non-zero, but the voice release path unlinks them without clearing the rate, so a later fade or stop
   on the same voice can unlink them again and write through stale neighbours (Alpha 83 exit 139 at module offset
   17fa2f4, Alpha 84.2 at 17f8aac on an AYN Thor after a won bout). These are the original routines with the same
   results whenever the list is consistent; an unlink of a node that is not linked, or an insert of a node that
   already is, is skipped. */
static int list_node_ok(uint32_t a) {
    uint32_t low = a & 0x7FFFFFFFu; /* sound memory is also addressed through the 0x80000000 mirror */
    return (a & 3u) == 0 && low >= 0x10000u && low < 0x04000000u;
}
static int list_linked(uint32_t head, uint32_t node) {
    uint32_t next = MEM32(node), prev = MEM32(node + 4);
    if (prev ? !list_node_ok(prev) || MEM32(prev) != node : MEM32(head) != node) return 0;
    return !next || (list_node_ok(next) && MEM32(next + 4) == node);
}
static void list_skipped(const char *what, uint32_t head, uint32_t node) {
    static int reported;
    if (reported < 4) {
        reported++;
        printf("FNR3/1 LISTGUARD %s head=%08x node=%08x caller=%08x\n", what, head, node, MEM32(g_esp));
        fflush(stdout);
    }
}
void sub_002BCD15(void) {
    uint32_t head = g_ecx, node = MEM32(g_esp + 4);
    if (!list_node_ok(head) || !list_node_ok(node)) list_skipped("insert-bad", head, node);
    else if (MEM32(head) == node || list_linked(head, node)) list_skipped("insert-linked", head, node);
    else {
        uint32_t first = MEM32(head);
        MEM32(node + 4) = 0;
        MEM32(node) = first;
        if (first) MEM32(first + 4) = node;
        MEM32(head) = node;
        g_eax = node; g_edx = first;
    }
    g_esp += 8;
}
void sub_002BCD2F(void) {
    uint32_t head = g_ecx, node = MEM32(g_esp + 4);
    if (!list_node_ok(head) || !list_node_ok(node)) list_skipped("unlink-bad", head, node);
    else if (!list_linked(head, node)) list_skipped("unlink-stale", head, node);
    else {
        uint32_t next = MEM32(node), prev = MEM32(node + 4);
        if (MEM32(head) == node) MEM32(head) = next;
        if (prev) MEM32(prev) = next;
        if (next) MEM32(next + 4) = prev;
        g_eax = next ? prev : node; g_ecx = next; g_edx = next;
    }
    g_esp += 8;
}
