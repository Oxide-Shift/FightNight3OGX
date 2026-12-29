package org.oxideshift.corner;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.DisplayMetrics;
import android.view.WindowManager;

/** Widescreen or the Xbox's own 4:3 picture. The game has a layout for each. In 4:3 the menus fill a 4:3 screen;
 *  training and fights keep the bars above and below that the disc draws there. */
final class ScreenShape {
    static final String KEY="aspect";
    static final int WIDE=0,ORIGINAL=1;
    /** The shape that covers more of this screen, whichever way it is held. */
    static int fit(int width,int height){
        int longer=Math.max(width,height),shorter=Math.min(width,height);
        // 1.54 (the geometric middle of 4:3 and 16:9) is where both waste the same area.
        return shorter>0 && longer*100L<shorter*154L?ORIGINAL:WIDE;
    }
    /** Runs until a choice is saved, which happens the first time Fight Setup is built. A player's choice stands. */
    static void chooseDefault(SharedPreferences prefs,int width,int height){
        if(!prefs.contains(KEY))prefs.edit().putInt(KEY,fit(width,height)).apply();
    }
    @SuppressWarnings("deprecation")
    static void chooseDefault(SharedPreferences prefs,Context context){
        DisplayMetrics screen=new DisplayMetrics();
        ((WindowManager)context.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(screen);
        chooseDefault(prefs,screen.widthPixels,screen.heightPixels);
    }
}
