package org.oxideshift.corner;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

/** Three directly selectable choices. Keyboard focus and the saved choice have separate cues: focus is a cream
 *  outline, the saved choice a warmer plate with a gold foot and dot that glide to the new choice. */
final class PresetStrip extends RadioGroup {
    /** Whether the gold marker may glide (Fight Setup passes its launcher animation setting). */
    BooleanSupplier animated=SheetMotion::on;
    private final Marker marker=new Marker();

    PresetStrip(Context context,String title,String[] labels,int selected,IntConsumer change){
        super(context);setOrientation(HORIZONTAL);setContentDescription(title);
        int[][] states={{-android.R.attr.state_enabled},{android.R.attr.state_checked},{}};
        ColorStateList text=new ColorStateList(states,new int[]{0xff8a7e70,FightMenu.PAPER,0xffd9ccb6});
        for(int i=0;i<labels.length;i++){
            RadioButton item=new RadioButton(context);
            item.setId(View.generateViewId());item.setSaveEnabled(false);
            item.setButtonDrawable(null);item.setBackgroundTintList(null);
            item.setText(labels[i]);item.setGravity(Gravity.CENTER);item.setTextSize(17);
            item.setTextColor(text);item.setTypeface(DiscFonts.FALLBACK.body);
            item.setPadding(dp(3),dp(3),dp(3),dp(3));item.setMinHeight(dp(52));
            item.setBackground(new RippleDrawable(ColorStateList.valueOf(0x35ffffff),background(),null));
            item.setStateListAnimator(FightMenu.pressAndLift());
            LayoutParams lp=new LayoutParams(0,-2,1);if(i>0)lp.leftMargin=dp(8);addView(item,lp);
        }
        check(getChildAt(selected).getId());
        addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{marker.setBounds(0,0,r-l,b-t);marker.place(false);});
        setOnCheckedChangeListener((group,id)->{
            View item=findViewById(id);
            marker.place(animated.getAsBoolean() && isLaidOut());
            if(item!=null)change.accept(indexOfChild(item));
        });
    }
    private int dp(float units){return Math.round(units*getResources().getDisplayMetrics().density);}
    private GradientDrawable tile(int fill,int border,float stroke){
        GradientDrawable o=new GradientDrawable();o.setColor(fill);o.setCornerRadius(dp(3));o.setStroke(Math.max(1,dp(stroke)),border);return o;
    }
    private StateListDrawable background(){
        int checked=android.R.attr.state_checked,focus=android.R.attr.state_focused,enabled=android.R.attr.state_enabled,pressed=android.R.attr.state_pressed;
        StateListDrawable bg=new StateListDrawable();
        bg.addState(new int[]{-enabled,checked},tile(0xff3a3027,0xff5a4c3c,1));
        bg.addState(new int[]{-enabled},tile(0xff221d19,0xff3a332c,1));
        bg.addState(new int[]{focus,checked},tile(0xff5a3a24,0xfffff3da,2));
        bg.addState(new int[]{focus},tile(0xff3a2e24,0xfffff3da,2));
        bg.addState(new int[]{pressed},tile(0xff3a2e24,0xff8a6a40,1));
        bg.addState(new int[]{checked},tile(0xff4c3222,0xff9a7444,1));
        bg.addState(new int[0],tile(0xff2a231e,0xff5d4f40,1));return bg;
    }
    int index(){return indexOfChild(findViewById(getCheckedRadioButtonId()));}
    /** New captions in the same order (language change); the saved choice is kept. */
    void relabel(String[] labels){
        for(int i=0;i<labels.length && i<getChildCount();i++)((RadioButton)getChildAt(i)).setText(labels[i]);
    }
    @Override public void setEnabled(boolean enabled){
        super.setEnabled(enabled);
        for(int i=0;i<getChildCount();i++)getChildAt(i).setEnabled(enabled);
        invalidate();
    }
    @Override protected void dispatchDraw(Canvas c){super.dispatchDraw(c);marker.draw(c);}

    /** The saved choice's gold foot and dot, drawn over the strip so it can slide between segments. */
    private final class Marker extends Drawable {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF at=new RectF(),from=new RectF(),to=new RectF();
        android.animation.ValueAnimator glide;
        void place(boolean animate){
            View item=findViewById(getCheckedRadioButtonId());
            if(item==null || item.getWidth()==0){at.setEmpty();invalidate();return;}
            float inset=dp(1);
            to.set(item.getLeft()+inset,item.getBottom()-dp(4),item.getRight()-inset,item.getBottom()-inset);
            if(glide!=null)glide.cancel();
            if(!animate || at.isEmpty()){at.set(to);invalidate();return;}
            from.set(at);
            glide=android.animation.ValueAnimator.ofFloat(0f,1f).setDuration(200);
            glide.setInterpolator(SheetMotion.arrive());
            glide.addUpdateListener(a->{float f=(float)a.getAnimatedValue();
                at.set(from.left+(to.left-from.left)*f,to.top,from.right+(to.right-from.right)*f,to.bottom);invalidate();});
            glide.start();
        }
        @Override public void draw(Canvas c){
            if(at.isEmpty())return;
            boolean on=isEnabled();
            paint.setColor(on?GameInk.GOLD:0xff6c5c48);c.drawRect(at,paint);
            float r=dp(2.5f);c.drawCircle(at.left+dp(12),at.top-(getChildAt(0).getHeight()*.5f-dp(2)),r,paint);
        }
        @Override public void setAlpha(int alpha){}
        @Override public void setColorFilter(ColorFilter filter){}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
}
