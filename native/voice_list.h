#ifndef FIGHT_VOICE_LIST_H
#define FIGHT_VOICE_LIST_H

/* A physical voice has one next link, even when restarted or moved to another list. */
typedef struct { uint64_t bits[(MCPX_HW_MAX_VOICES + 63) / 64]; } VoiceVisits;

static bool visit_voice(VoiceVisits *seen, unsigned handle)
{
    if (handle >= MCPX_HW_MAX_VOICES) return false;
    uint64_t mask = UINT64_C(1) << (handle % 64);
    uint64_t *word = &seen->bits[handle / 64];
    if (*word & mask) return false;
    *word |= mask;
    return true;
}

static unsigned voice_next(MCPXAPUState *d, unsigned v)
{
    return voice_get_mask(d, v, NV_PAVS_VOICE_TAR_PITCH_LINK,
                          NV_PAVS_VOICE_TAR_PITCH_LINK_NEXT_VOICE_HANDLE);
}

static void set_voice_next(MCPXAPUState *d, unsigned v, unsigned next)
{
    voice_set_mask(d, v, NV_PAVS_VOICE_TAR_PITCH_LINK,
                   NV_PAVS_VOICE_TAR_PITCH_LINK_NEXT_VOICE_HANDLE, next);
}

static void relink_voice(MCPXAPUState *d, unsigned v, unsigned list, unsigned after)
{
    if (v >= MCPX_HW_MAX_VOICES || list > 3) return;
    if (list == 0 && (after >= MCPX_HW_MAX_VOICES || after == v)) return;
    if (list ? d->regs[voice_list_regs[list - 1].top] == v : voice_next(d, after) == v) return;

    for (unsigned i = 0; i < 3; ++i) {
        unsigned top = voice_list_regs[i].top;
        unsigned current = d->regs[top], previous = 0xffff;
        VoiceVisits seen = {0};
        while (visit_voice(&seen, current)) {
            unsigned next = voice_next(d, current);
            if (current == v) {
                if (next == v) next = 0xffff;
                if (previous == 0xffff) d->regs[top] = next;
                else set_voice_next(d, previous, next);
                break;
            }
            previous = current;
            current = next;
        }
    }
    if (list) {
        unsigned top = voice_list_regs[list - 1].top;
        set_voice_next(d, v, d->regs[top]);
        d->regs[top] = v;
    } else {
        set_voice_next(d, v, voice_next(d, after));
        set_voice_next(d, after, v);
    }
}

/* A looping voice that is active, not paused and not released plays until the title stops it, and both of
 * the title's stops (VOICE_OFF, VOICE_RELEASE) reach every linked channel. So one that is on no list was
 * dropped by a broken link, and it stays silent for ever. This title mixes all its sound into one such
 * buffer and times speech by its play position: losing it is total silence and a game that waits for ever. */
static bool voice_must_play(MCPXAPUState *d, unsigned v)
{
    unsigned ea = voice_get_mask(d, v, NV_PAVS_VOICE_PAR_STATE, NV_PAVS_VOICE_PAR_STATE_EACUR);
    return voice_get_mask(d, v, NV_PAVS_VOICE_PAR_STATE, NV_PAVS_VOICE_PAR_STATE_ACTIVE_VOICE)
        && voice_get_mask(d, v, NV_PAVS_VOICE_CFG_FMT, NV_PAVS_VOICE_CFG_FMT_LOOP)
        && !voice_get_mask(d, v, NV_PAVS_VOICE_PAR_STATE, NV_PAVS_VOICE_PAR_STATE_PAUSED)
        && ea != NV_PAVS_VOICE_PAR_STATE_EFCUR_RELEASE && ea != NV_PAVS_VOICE_PAR_STATE_EFCUR_FORCE_RELEASE;
}

static unsigned find_lost_voices(MCPXAPUState *d, VoiceVisits *lost)
{
    VoiceVisits listed = {0};
    unsigned count = 0;
    memset(lost, 0, sizeof *lost);
    for (unsigned i = 0; i < 3; ++i)
        for (unsigned v = d->regs[voice_list_regs[i].top]; visit_voice(&listed, v); v = voice_next(d, v)) {}
    for (unsigned v = 0; v < MCPX_HW_MAX_VOICES; ++v)
        if (!(listed.bits[v / 64] >> (v % 64) & 1) && voice_must_play(d, v)) {
            visit_voice(lost, v);
            ++count;
        }
    return count;
}

/* Append the voices lost now and at the previous check (`before`) to the end of the 2D list, keeping the
 * links they still have among themselves. Returns how many came back. */
static unsigned rejoin_lost_voices(MCPXAPUState *d, const VoiceVisits *before)
{
    VoiceVisits lost;
    unsigned at_first = find_lost_voices(d, &lost), left = at_first;
    while (left) {
        unsigned head = MCPX_HW_MAX_VOICES, any = MCPX_HW_MAX_VOICES;
        for (unsigned v = 0; v < MCPX_HW_MAX_VOICES; ++v) {
            if (!(lost.bits[v / 64] & before->bits[v / 64] & UINT64_C(1) << (v % 64))) continue;
            if (any == MCPX_HW_MAX_VOICES) any = v;
            bool follows = false;
            for (unsigned u = 0; u < MCPX_HW_MAX_VOICES && !follows; ++u)
                follows = u != v && (lost.bits[u / 64] >> (u % 64) & 1) && voice_next(d, u) == v;
            if (!follows) { head = v; break; }
        }
        if (head == MCPX_HW_MAX_VOICES) head = any;   /* a ring: start anywhere */
        if (head == MCPX_HW_MAX_VOICES) break;
        unsigned top = voice_list_regs[0].top, tail = 0xffff;
        VoiceVisits seen = {0};
        for (unsigned v = d->regs[top]; visit_voice(&seen, v); v = voice_next(d, v)) tail = v;
        if (tail == 0xffff) d->regs[top] = head;
        else set_voice_next(d, tail, head);
        unsigned now = find_lost_voices(d, &lost);
        if (now >= left) break;
        left = now;
    }
    return at_first - left;
}
#endif
