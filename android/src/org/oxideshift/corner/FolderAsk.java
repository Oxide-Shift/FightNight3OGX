package org.oxideshift.corner;

import android.content.SharedPreferences;

/** "Later" to the backup folder question means a week, not the next time the app opens. The folder can be chosen under
 *  Save & sound at any time. */
final class FolderAsk {
    static final String KEY="backupFolderAskedAt";
    static final long AGAIN_MS=7L*24*60*60*1000;
    static boolean due(SharedPreferences prefs,long now){
        long asked=prefs.getLong(KEY,0);
        return asked<=0 || now<asked || now-asked>=AGAIN_MS;   // a clock set back does not silence it for good
    }
    static void asked(SharedPreferences prefs,long now){prefs.edit().putLong(KEY,now).apply();}
}
