package org.oxideshift.corner;

import android.content.SharedPreferences;
import android.view.Display;
import android.view.View;

/** Fight Setup's ambient motion: one clock for the poster, the light on the main action and the drifting dust.
 *  The player picks its rate (Advanced graphics -> Launcher animations): Off, 30, 60 or the screen's own rate.
 *  Off, or Android's animations switched off, draws final frames only. The clock also rests after a quiet spell
 *  so a launcher left open does not keep the GPU busy; any touch or button wakes it. */
final class LauncherMotion {
    static final String KEY="launcherFps";
    static final String[] LABELS={"Off","30 FPS","60 FPS","Full (screen rate)"};
    static final int OFF=0,FPS30=1,FPS60=2,FULL=3,DEFAULT=FPS60;
    /** No input for this long and the ambient layers settle into a still frame. */
    static final long REST_MS=45000;

    private final SharedPreferences prefs;
    private final View host;
    private final Runnable frame;
    private long lastInput,started=-1;
    private boolean scheduled;

    LauncherMotion(SharedPreferences prefs,View host,Runnable frame){
        this.prefs=prefs;this.host=host;this.frame=frame;
        lastInput=android.os.SystemClock.uptimeMillis();
    }

    static int level(SharedPreferences prefs){
        int value=prefs.getInt(KEY,DEFAULT);
        return value<OFF || value>FULL?DEFAULT:value;
    }
    /** Animations allowed at all (setting and system). Transitions use this; the ambient clock also needs awake(). */
    boolean on(){return level(prefs)!=OFF && SheetMotion.on();}
    /** Milliseconds since the launcher's ambient clock first ran (stable across rests, so loops resume in place). */
    long time(){
        long now=android.os.SystemClock.uptimeMillis();
        if(started<0)started=now;
        return now-started;
    }
    /** True while the ambient layers should move: animations on, the host on screen and someone around. */
    boolean awake(){
        return on() && host.isShown() && host.isAttachedToWindow()
                && android.os.SystemClock.uptimeMillis()-lastInput<REST_MS;
    }
    /** Any touch, key or stick movement: wake the clock. */
    void input(){
        boolean was=awake();
        lastInput=android.os.SystemClock.uptimeMillis();
        if(!was)kick();
    }
    /** Request the next frame at the chosen rate; does nothing once asleep. */
    void kick(){
        if(scheduled || !awake())return;
        scheduled=true;
        int level=level(prefs);
        float screen=60f;
        Display display=host.getDisplay();
        if(display!=null && display.getRefreshRate()>1f)screen=display.getRefreshRate();
        float target=level==FPS30?30f:level==FPS60?60f:screen;
        if(target>=screen-1f)host.postOnAnimation(tick);
        else host.postDelayed(tick,Math.max(1,Math.round(1000f/target)-2));
    }
    private final Runnable tick=this::onTick;
    private void onTick(){
        scheduled=false;
        frame.run();
        kick();
    }
    void stop(){
        scheduled=false;
        host.removeCallbacks(tick);
    }
}
