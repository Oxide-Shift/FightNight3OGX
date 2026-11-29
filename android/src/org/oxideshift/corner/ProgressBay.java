package org.oxideshift.corner;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.BooleanSupplier;

/** Fight Setup's progress bay: takes the main action's place while a disc imports or the game is prepared.
 *  The operation and elapsed time, the four build plates once compiling starts, a bar that shows the real
 *  measured share (or a still hatch when the worker gives no count), the counts in the worker's own unit, and a
 *  second line for the import running beside the compiler. Ends with a "Game ready" stamp. Updates arrive from
 *  BuildProgress snapshots; nothing here animates on its own between updates. */
final class ProgressBay extends FrameLayout {
    private final BooleanSupplier motion;
    private final TextView operation,elapsed,counts,alongside,stamp;
    private final BuildStages stages;
    private final Rail rail;
    private int lastStage=-2;
    private String lastOperation="";
    private boolean stamping;
    private String lang=Lang.EN;
    /** Launcher language for the bay's own words (operations, units, plates, stamp). */
    void language(String code){
        lang=code;stamp.setText(Lang.tr(lang,"GAME READY"));
        String[] plates=new String[BuildStages.NAMES.length];
        for(int i=0;i<plates.length;i++)plates[i]=Lang.tr(lang,BuildStages.NAMES[i]);
        stages.names(plates);lastOperation="";
    }

    ProgressBay(Context c,BooleanSupplier motion){
        super(c);this.motion=motion;
        LinearLayout column=new LinearLayout(c);column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(16),dp(12),dp(16),dp(12));
        column.setBackground(new Plate(dp(1)));
        addView(column,new LayoutParams(-1,-2));
        LinearLayout head=new LinearLayout(c);head.setGravity(Gravity.CENTER_VERTICAL);column.addView(head);
        operation=text(18,GameInk.TEXT);head.addView(operation,new LinearLayout.LayoutParams(0,-2,1));
        elapsed=text(14,GameInk.MUTED);elapsed.setTypeface(Typeface.MONOSPACE);head.addView(elapsed);
        stages=new BuildStages(c);stages.motion=motion;
        LinearLayout.LayoutParams plates=new LinearLayout.LayoutParams(-1,dp(42));plates.topMargin=dp(10);
        column.addView(stages,plates);
        rail=new Rail();
        LinearLayout.LayoutParams bar=new LinearLayout.LayoutParams(-1,dp(10));bar.topMargin=dp(10);
        column.addView(rail,bar);
        counts=text(14,0xffe3d5bd);counts.setPadding(0,dp(8),0,0);column.addView(counts);
        alongside=text(13,GameInk.MUTED);alongside.setPadding(0,dp(2),0,0);column.addView(alongside);
        stamp=new TextView(c);stamp.setText("GAME READY");stamp.setTextSize(30);stamp.setTextColor(GameInk.GOLD);
        stamp.setLetterSpacing(.06f);stamp.setPadding(dp(24),dp(12),dp(24),dp(12));stamp.setBackground(new StampEdge(dp(1)));
        stamp.setVisibility(GONE);stamp.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(stamp,new LayoutParams(-2,-2,Gravity.CENTER));
        setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView text(int size,int color){
        TextView t=new TextView(getContext());t.setTextSize(size);t.setTextColor(color);return t;
    }
    void fonts(Typeface display,Typeface body){
        stages.font(display);stamp.setTypeface(display);
        for(TextView t:new TextView[]{operation,counts,alongside})t.setTypeface(body);
    }
    boolean stamping(){return stamping;}

    /** Show one snapshot. Cheap when nothing changed, so it can be called on every poll. */
    void show(BuildProgress.Snapshot s,long now){
        set(operation,Lang.tr(lang,s.operation.isEmpty()?"Working":s.operation));
        set(elapsed,BuildProgress.elapsed(s.elapsed(now)));
        stages.setVisibility(s.stage>=0?VISIBLE:GONE);stages.stage(s.stage);
        String measure=s.counts(),label=s.stageLabel();
        String line=label.isEmpty()?measure:measure.isEmpty()?label:label+"  ·  "+measure;
        if(s.measured() && s.unit!=BuildProgress.Unit.FILES)line+="  ·  "+Math.round(s.fraction()*100)+"% of "+shortName(s);
        line=Lang.counts(lang,line);
        set(counts,line);counts.setVisibility(line.isEmpty()?GONE:VISIBLE);
        set(alongside,Lang.counts(lang,s.alongside));alongside.setVisibility(s.alongside.isEmpty()?GONE:VISIBLE);
        rail.to(s.fraction(),motion.getAsBoolean());
        if(s.stage!=lastStage || !s.operation.equals(lastOperation)){
            // Announce major steps, not every count.
            if(s.stage!=lastStage && s.stage>=0)announceForAccessibility(Lang.counts(lang,label));
            lastStage=s.stage;lastOperation=s.operation;
        }
    }
    private static String shortName(BuildProgress.Snapshot s){
        if(s.stage>=0)return BuildProgress.STAGES[s.stage];
        String o=s.operation;
        return o.startsWith("Copying")?"Copy":o.startsWith("Unpacking")?"Unpack":o.startsWith("Reading")?"Read":"this step";
    }
    private static void set(TextView t,String value){if(!value.contentEquals(t.getText()))t.setText(value);}

    /** The job finished: plates settle, "Game ready" lands like a stamp, holds, then the bay hands back. */
    void stamp(boolean animate,Runnable after){
        if(stamping)return;
        stamping=true;
        stages.stage(4);rail.to(1f,animate);
        announceForAccessibility(Lang.tr(lang,"Game ready"));
        if(!animate){stamping=false;after.run();return;}
        stamp.setVisibility(VISIBLE);stamp.setAlpha(0f);stamp.setScaleX(1.7f);stamp.setScaleY(1.7f);stamp.setRotation(-11f);
        stamp.animate().alpha(1f).scaleX(1f).scaleY(1f).rotation(-4f).setDuration(260).setInterpolator(SheetMotion.slam())
                .withEndAction(()->animate().alpha(0f).setStartDelay(1400).setDuration(160).withEndAction(()->{
                    stamp.setVisibility(GONE);setAlpha(1f);stamping=false;after.run();
                }).start()).start();
    }
    void reset(){
        stamp.animate().cancel();animate().cancel();stamp.setVisibility(GONE);setAlpha(1f);stamping=false;
        lastStage=-2;lastOperation="";rail.reset();
    }

    /** The bar: gold fill to the measured share, eased between updates; a still gold hatch when unmeasured. */
    private final class Rail extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF r=new RectF();
        float shown=-1f,target=-1f;
        android.animation.ValueAnimator tick;
        Shader hatch;
        Rail(){super(ProgressBay.this.getContext());setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        void reset(){if(tick!=null)tick.cancel();shown=target=-1f;invalidate();}
        void to(float value,boolean animate){
            if(value==target)return;
            target=value;
            if(tick!=null)tick.cancel();
            if(!animate || value<0 || shown<0 || value<shown){shown=value;invalidate();return;}
            tick=android.animation.ValueAnimator.ofFloat(shown,value).setDuration(120);
            tick.setInterpolator(SheetMotion.settle());
            tick.addUpdateListener(a->{shown=(float)a.getAnimatedValue();invalidate();});tick.start();
        }
        @Override protected void onSizeChanged(int w,int h,int ow,int oh){
            Bitmap tile=Bitmap.createBitmap(Math.max(2,h*2),Math.max(2,h*2),Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(tile);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(0x66f6bf55);
            p.setStrokeWidth(h*.55f);int s=tile.getWidth();
            for(int k=-1;k<=1;k++)c.drawLine(k*s,s,k*s+s,0,p);
            hatch=new BitmapShader(tile,Shader.TileMode.REPEAT,Shader.TileMode.REPEAT);
        }
        @Override protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight(),rad=h*.5f;
            r.set(0,0,w,h);paint.setShader(null);paint.setColor(0xff15110e);c.drawRoundRect(r,rad,rad,paint);
            if(shown<0){
                c.save();c.clipRect(r);paint.setShader(hatch);c.drawRoundRect(r,rad,rad,paint);paint.setShader(null);c.restore();
            }else if(shown>0){
                r.set(0,0,Math.max(h,w*shown),h);
                paint.setShader(new LinearGradient(0,0,0,h,0xfff8c963,0xffd99a36,Shader.TileMode.CLAMP));
                c.drawRoundRect(r,rad,rad,paint);paint.setShader(null);
                paint.setColor(0x80fff4d8);c.drawRect(r.left+rad,r.top+Math.max(1,h*.12f),r.right-rad,r.top+Math.max(2,h*.22f),paint);
            }
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Math.max(1,h*.1f));paint.setColor(0xff5d4f40);
            r.set(0,0,w,h);r.inset(paint.getStrokeWidth()*.5f,paint.getStrokeWidth()*.5f);c.drawRoundRect(r,rad,rad,paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    /** The bay's own plate: warm dark with a hairline and a gold rule on top. */
    private static final class Plate extends Drawable {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final float d;
        Plate(float density){d=density;}
        @Override public void draw(Canvas c){
            Rect b=getBounds();p.setStyle(Paint.Style.FILL);p.setColor(0xf0211a16);c.drawRect(b,p);
            p.setColor(GameInk.GOLD);c.drawRect(b.left,b.top,b.right,b.top+2*d,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(d);p.setColor(0xff4a3d31);
            c.drawRect(b.left+d*.5f,b.top+d*.5f,b.right-d*.5f,b.bottom-d*.5f,p);
        }
        @Override public void setAlpha(int a){}
        @Override public void setColorFilter(ColorFilter f){}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
    /** Double gold rule around the stamp, on an ink ground so it reads over the plates. */
    private static final class StampEdge extends Drawable {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final float d;
        StampEdge(float density){d=density;}
        @Override public void draw(Canvas c){
            Rect b=getBounds();p.setStyle(Paint.Style.FILL);p.setColor(0xf2191512);c.drawRect(b,p);
            p.setStyle(Paint.Style.STROKE);p.setColor(GameInk.GOLD);
            p.setStrokeWidth(2.5f*d);c.drawRect(b.left+2*d,b.top+2*d,b.right-2*d,b.bottom-2*d,p);
            p.setStrokeWidth(d);c.drawRect(b.left+6*d,b.top+6*d,b.right-6*d,b.bottom-6*d,p);
        }
        @Override public void setAlpha(int a){}
        @Override public void setColorFilter(ColorFilter f){}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
}
