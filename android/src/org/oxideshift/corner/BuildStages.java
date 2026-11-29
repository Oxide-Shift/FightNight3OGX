package org.oxideshift.corner;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
import java.util.function.BooleanSupplier;

/** Prepare game: the four build stages as a strip of plates (Prepare, Translate, Compile, Finish). Done plates are
 *  gold with a check; the working plate is a steady red plate with a gold edge that gets one light pass when it
 *  becomes active, then holds; later plates wait dimmed. Event driven: it only redraws when the stage changes
 *  (directive: a still frame for the wait). Stage 4 means all done. */
final class BuildStages extends View {
    static final String[] NAMES={"PREPARE","TRANSLATE","COMPILE","FINISH"};
    private static final long ACCENT_MS=650;
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path plate=new Path(),tick=new Path();
    private Typeface face=Typeface.DEFAULT_BOLD;
    private int stage=-1;
    private String[] labels=NAMES.clone();
    /** Plate captions in the launcher language (same order as NAMES). */
    void names(String[] captions){labels=captions;invalidate();}
    private long changedAt=-1;
    /** Whether the accent pass may play (Fight Setup's launcher animation setting). */
    BooleanSupplier motion=android.animation.ValueAnimator::areAnimatorsEnabled;
    long frozenAt=-1;   // previews: draw as if this many ms after the stage changed

    BuildStages(Context c){super(c);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    void font(Typeface t){if(t!=null){face=t;invalidate();}}
    /** 0-3 from a phase label such as "3/4 · Compile", -1 for anything else. */
    static int stageOf(String phase){
        if(phase==null || phase.length()<3 || phase.charAt(1)!='/')return -1;
        int n=phase.charAt(0)-'1';
        return n>=0 && n<4?n:-1;
    }
    void stage(int next){
        if(next==stage)return;
        stage=next;changedAt=SystemClock.uptimeMillis();invalidate();
    }
    private float dp(float n){return n*getResources().getDisplayMetrics().density;}

    @Override protected void onDraw(Canvas c){
        float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
        long since=frozenAt>=0?frozenAt:SystemClock.uptimeMillis()-changedAt;
        boolean accent=(frozenAt>=0 || motion.getAsBoolean()) && changedAt>=0 && since<ACCENT_MS && stage>=0 && stage<4;
        float gap=dp(6),slant=dp(8),pw=(w-gap*3)/4f,ph=h*.56f;
        ink.setTypeface(face);ink.setTextAlign(Paint.Align.CENTER);ink.setTextSize(Math.min(h*.26f,dp(12)));ink.setLetterSpacing(.1f);
        for(int i=0;i<4;i++){
            float x=i*(pw+gap);
            plate.reset();plate.moveTo(x+slant,0);plate.lineTo(x+pw,0);plate.lineTo(x+pw-slant,ph);plate.lineTo(x,ph);plate.close();
            boolean done=i<stage,current=i==stage;
            ink.setShader(null);ink.setStyle(Paint.Style.FILL);
            if(done)ink.setShader(new LinearGradient(0,0,0,ph,0xfff3c160,0xffd29a3a,Shader.TileMode.CLAMP));
            else ink.setColor(current?0xff7a2a1a:0xff2a201b);
            c.drawPath(plate,ink);ink.setShader(null);
            if(done){
                // A filled check, so done reads without colour too.
                float cx=x+pw*.5f,cy=ph*.5f,s=ph*.22f;
                tick.reset();tick.moveTo(cx-s,cy);tick.lineTo(cx-s*.25f,cy+s*.7f);tick.lineTo(cx+s*1.05f,cy-s*.75f);
                ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(dp(2.2f));ink.setStrokeCap(Paint.Cap.ROUND);ink.setStrokeJoin(Paint.Join.ROUND);
                ink.setColor(0xff2a170c);c.drawPath(tick,ink);ink.setStyle(Paint.Style.FILL);
            }
            if(current){
                ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(dp(1.6f));ink.setColor(GameInk.GOLD);c.drawPath(plate,ink);
                ink.setStyle(Paint.Style.FILL);
                if(accent){
                    float f=since/(float)ACCENT_MS,sx=x-pw*.4f+f*(pw*1.8f);
                    ink.setShader(new LinearGradient(sx-pw*.25f,0,sx+pw*.25f,0,new int[]{0x00fff3d6,0xa0fff3d6,0x00fff3d6},null,Shader.TileMode.CLAMP));
                    c.save();c.clipPath(plate);c.drawRect(x,0,x+pw,ph,ink);c.restore();ink.setShader(null);
                }
            }
            ink.setColor(done?0xfff6bf55:current?GameInk.TEXT:0xff7a6a5c);
            c.drawText(labels[i],x+pw/2f,h-dp(1),ink);
        }
        if(accent && frozenAt<0 && isShown())postInvalidateOnAnimation();
    }
}
