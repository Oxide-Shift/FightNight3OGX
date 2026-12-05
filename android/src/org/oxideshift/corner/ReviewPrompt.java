package org.oxideshift.corner;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;

/**
 * Asks a player who has spent real time in the game to rate the port on Recompa (owner, 2026-12-05): a star rating and
 * a "How it runs" report for their device (Perfect / Playable with issues / Doesn't work), not a written review. Counts
 * only time with the game on screen and the device awake. First ask after FIRST_MS of play; "Not now" asks once more
 * after another AGAIN_MS; "Rate it on Recompa" or "Don't ask again" ends it. Shown only in Fight Setup after a game, never over
 * another dialog. Nothing is sent anywhere: the link opens in the player's browser.
 */
final class ReviewPrompt {
    static final String URL="https://recompa.app/port/fightnight3ogx/";
    static final long FIRST_MS=3*60*60*1000L, AGAIN_MS=10*60*60*1000L;
    static final int MAX_ASKS=2;
    private static final String PLAYED="playedMs", ASKED_AT="askedAtMs", ASKS="asks", DONE="done";
    private final SharedPreferences store;
    private long unsaved;

    ReviewPrompt(Activity activity){store=activity.getSharedPreferences("review-prompt",Activity.MODE_PRIVATE);}

    /** True when a player with this history should be asked now. */
    static boolean due(long playedMs,long askedAtMs,int asks,boolean done){
        if(done || asks>=MAX_ASKS)return false;
        return asks==0 ? playedMs>=FIRST_MS : playedMs-askedAtMs>=AGAIN_MS;
    }

    /** Add game time (called from the Fight Setup tick while a game is on screen). Saved about once a minute. */
    void played(long ms){
        if(ms<=0 || ms>60_000L)return;   // a long gap is a pause or a sleep, not play
        unsaved+=ms;
        if(unsaved>=60_000L)flush();
    }
    void flush(){
        if(unsaved<=0)return;
        store.edit().putLong(PLAYED,store.getLong(PLAYED,0)+unsaved).apply();unsaved=0;
    }

    /** Show the ask if it is due. Returns true when a dialog opened. */
    boolean maybeShow(Activity activity){
        flush();
        long played=store.getLong(PLAYED,0);
        if(!due(played,store.getLong(ASKED_AT,0),store.getInt(ASKS,0),store.getBoolean(DONE,false)))return false;
        store.edit().putLong(ASKED_AT,played).putInt(ASKS,store.getInt(ASKS,0)+1).apply();
        new GameDialog(activity).focus(AlertDialog.BUTTON_POSITIVE)
                .setTitle(Lang.tr(activity,"Enjoying Fight Night Round 3 OGX?"))
                .setMessage(Lang.tr(activity,"Rate it on Recompa: give it stars and say how it runs on your device (Perfect, Playable with issues or Doesn't work). It takes a few seconds and opens in your browser."))
                .setPositiveButton(Lang.tr(activity,"Rate it on Recompa"),(d,w)->{
                    store.edit().putBoolean(DONE,true).apply();
                    try{activity.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(URL)));}
                    catch(android.content.ActivityNotFoundException ignored){}
                })
                .setNegativeButton(Lang.tr(activity,"Not now"),null)
                .setNeutralButton(Lang.tr(activity,"Don't ask again"),(d,w)->store.edit().putBoolean(DONE,true).apply())
                .show();
        return true;
    }
}
