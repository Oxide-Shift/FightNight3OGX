package org.oxideshift.corner;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;

/**
 * Invites the player to the project's Discord, once (owner, 2026-12-29). Shown in Fight Setup when the game is ready and
 * has been started before, never over another dialog. Either answer ends it; the link stays at the foot of Fight Setup.
 * Nothing is sent anywhere: the link opens in the player's browser or Discord app.
 */
final class DiscordNotice {
    static final String URL="https://oxideshift.com/discord";
    static final String TITLE="Come talk in our corner";
    static final String TEXT="We have a Discord now, and it's new, so come say hi. Get help with your setup, show off your knockouts, "
            +"tell us what you play on, and share your ideas for what comes next.\n\nThe link stays at the bottom of Fight Setup.";
    static final String JOIN="Join the Discord";
    static final String NO_BROWSER="This device has no browser to open the link. On your phone or computer, go to:";
    private final SharedPreferences store;

    DiscordNotice(Activity activity){store=activity.getSharedPreferences("discord-notice",Activity.MODE_PRIVATE);}

    /** A new player sets up and plays first; the invitation waits. */
    static boolean due(boolean shown,boolean gameReady,boolean startedBefore){return !shown && gameReady && startedBefore;}
    boolean shown(){return store.getBoolean("shown",false);}

    void show(Activity activity){
        store.edit().putBoolean("shown",true).apply();
        new GameDialog(activity).focus(AlertDialog.BUTTON_NEGATIVE)
                .setTitle(Lang.tr(activity,TITLE)).setMessage(Lang.tr(activity,TEXT))
                .setPositiveButton(Lang.tr(activity,JOIN),(d,w)->open(activity))
                .setNegativeButton(Lang.tr(activity,"Not now"),null).show();
    }
    static void open(Activity activity){
        try{activity.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(URL)));}
        catch(android.content.ActivityNotFoundException noBrowser){
            // Some handhelds have no browser: give the player something to type on another device.
            new GameDialog(activity).setTitle(Lang.tr(activity,"Join our Discord")).setMessage(Lang.tr(activity,NO_BROWSER)+"\n\n"+URL.substring("https://".length()))
                    .setPositiveButton(Lang.tr(activity,"OK"),null).show();
        }
    }
}
