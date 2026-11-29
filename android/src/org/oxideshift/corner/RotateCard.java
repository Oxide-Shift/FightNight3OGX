package org.oxideshift.corner;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import java.util.function.Supplier;

/** "Turn your device sideways": covers the app whenever its window is taller than wide. The activity asks for
 *  landscape, but split screen, pop-up windows and large screens on newer Android can still hand it a portrait
 *  window, and the game only plays in landscape. A phone outline turns a quarter turn (three times, then holds),
 *  over the launcher's ink. "Show setup anyway" lets someone in split screen still read import progress; the card
 *  returns the next time the window turns portrait. In landscape it draws nothing and lets every touch through. */
final class RotateCard extends View {
    private final SharedPreferences prefs;
    private final Supplier<Typeface> display,plain;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r=new RectF();
    private final Rect anyway=new Rect();
    private final Shader grain=FightBill.Grain.shader();
    private boolean portrait,dismissed;
    private long shownAt=-1;
    private static final long CYCLE_MS=2600,CYCLES=3;

    RotateCard(Context c,SharedPreferences prefs,Supplier<Typeface> display,Supplier<Typeface> plain){
        super(c);this.prefs=prefs;this.display=display;this.plain=plain;
        setContentDescription("Turn your device sideways. Fight Night plays in landscape.");
    }
    private float dp(float n){return n*getResources().getDisplayMetrics().density;}
    private boolean covering(){return portrait && !dismissed;}
    private boolean moving(){return SheetMotion.on() && LauncherMotion.level(prefs)!=LauncherMotion.OFF;}

    @Override protected void onSizeChanged(int w,int h,int ow,int oh){
        boolean now=h>w*1.05f;
        if(now!=portrait){portrait=now;if(!now)dismissed=false;shownAt=SystemClock.uptimeMillis();}
        setFocusable(covering());setFocusableInTouchMode(covering());
        if(covering()){requestFocus();announceForAccessibility(Lang.tr(Lang.launcher(prefs),"Turn your device sideways. Fight Night plays in landscape."));}
        invalidate();
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(!covering())return false;
        if(e.getActionMasked()==MotionEvent.ACTION_UP && anyway.contains((int)e.getX(),(int)e.getY()))dismiss();
        return true;   // nothing underneath works in a portrait window
    }
    @Override public boolean onKeyDown(int code,KeyEvent e){
        if(covering() && (code==KeyEvent.KEYCODE_BUTTON_A || code==KeyEvent.KEYCODE_ENTER || code==KeyEvent.KEYCODE_DPAD_CENTER)){dismiss();return true;}
        return super.onKeyDown(code,e);
    }
    private void dismiss(){dismissed=true;setFocusable(false);setFocusableInTouchMode(false);invalidate();}

    @Override protected void onDraw(Canvas c){
        if(!covering())return;
        float w=getWidth(),h=getHeight(),d=dp(1);
        paint.setShader(new LinearGradient(0,0,0,h,0xff2a1912,0xff15100d,Shader.TileMode.CLAMP));paint.setStyle(Paint.Style.FILL);
        c.drawRect(0,0,w,h,paint);
        paint.setShader(new RadialGradient(w*.5f,h*.36f,Math.max(w,h)*.42f,0x66c75a32,0x00c75a32,Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,paint);
        paint.setShader(grain);paint.setColor(0xfffff0d8);paint.setAlpha(16);c.drawRect(0,0,w,h,paint);paint.setShader(null);paint.setAlpha(255);
        // The phone: upright, then a quarter turn to landscape with a little overshoot, hold, and back.
        long t=SystemClock.uptimeMillis()-shownAt;
        boolean live=moving() && t<CYCLE_MS*CYCLES;
        float turn=1f;
        if(live){
            float f=(t%CYCLE_MS)/(float)CYCLE_MS;
            turn=f<.2f?0f:f<.5f?ease((f-.2f)/.3f):f<.85f?1f:1f-ease((f-.85f)/.15f);
        }
        float cx=w*.5f,cy=h*.36f,ph=Math.min(w*.34f,h*.24f),pw=ph*.52f;
        // The arc it travels along.
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2.5f*d);paint.setStrokeCap(Paint.Cap.ROUND);paint.setColor(0x99f6bf55);
        float arc=ph*.72f;r.set(cx-arc,cy-arc,cx+arc,cy+arc);c.drawArc(r,-150,80,false,paint);
        float ax=cx+arc*(float)Math.cos(Math.toRadians(-70)),ay=cy+arc*(float)Math.sin(Math.toRadians(-70));
        c.drawLine(ax,ay,ax-9*d,ay-3*d,paint);c.drawLine(ax,ay,ax-2*d,ay+9*d,paint);
        c.save();c.rotate(90f*turn,cx,cy);
        r.set(cx-pw*.5f,cy-ph*.5f,cx+pw*.5f,cy+ph*.5f);
        paint.setStyle(Paint.Style.FILL);paint.setColor(0xff1b1411);c.drawRoundRect(r,pw*.16f,pw*.16f,paint);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(3*d);paint.setColor(GameInk.TEXT);c.drawRoundRect(r,pw*.16f,pw*.16f,paint);
        r.inset(pw*.09f,pw*.12f);paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(r.left,r.top,r.right,r.bottom,0xff873a2c,0xff2a1912,Shader.TileMode.CLAMP));
        c.drawRoundRect(r,pw*.05f,pw*.05f,paint);paint.setShader(null);
        c.restore();
        // Words.
        paint.setStyle(Paint.Style.FILL);paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(display.get());paint.setColor(GameInk.TEXT);paint.setLetterSpacing(.03f);
        float title=Math.min(30*getResources().getDisplayMetrics().scaledDensity,w*.075f);paint.setTextSize(title);
        float y=cy+ph*.5f+arc*.55f+title;
        String code=Lang.launcher(prefs);
        String line1=Lang.tr(code,"TURN YOUR DEVICE"),line2=Lang.tr(code,"SIDEWAYS");
        float widest=Math.max(paint.measureText(line1),paint.measureText(line2));
        if(widest>w*.9f){paint.setTextSize(title*w*.9f/widest);}
        c.drawText(line1,cx,y,paint);c.drawText(line2,cx,y+title*1.1f,paint);
        paint.setTypeface(plain.get());paint.setLetterSpacing(0);paint.setColor(0xffd9ccb6);
        float body=Math.min(16*getResources().getDisplayMetrics().scaledDensity,w*.045f);paint.setTextSize(body);
        y+=title*1.1f+body*2.2f;
        String body1=Lang.tr(code,"Fight Night plays in landscape."),body2=Lang.tr(code,"Rotate your phone, or make this window wider.");
        float bodyWidest=Math.max(paint.measureText(body1),paint.measureText(body2));
        if(bodyWidest>w*.9f)paint.setTextSize(body*w*.9f/bodyWidest);
        c.drawText(body1,cx,y,paint);
        c.drawText(body2,cx,y+body*1.45f,paint);
        paint.setColor(GameInk.GOLD);paint.setTextSize(body);
        float ly=h-Math.max(28*d,h*.06f);
        String anywayText=Lang.tr(code,"Show setup anyway");
        c.drawText(anywayText,cx,ly,paint);
        float lw=paint.measureText(anywayText);
        anyway.set((int)(cx-lw*.5f-16*d),(int)(ly-body-14*d),(int)(cx+lw*.5f+16*d),(int)(ly+14*d));
        if(isFocused()){paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2*d);paint.setColor(0xfffff3da);
            c.drawRoundRect(new RectF(anyway),3*d,3*d,paint);}
        if(live)postInvalidateOnAnimation();
    }
    private static float ease(float x){x=Math.max(0,Math.min(1,x));float s=1.4f;x-=1;return x*x*((s+1)*x+s)+1;}
}
