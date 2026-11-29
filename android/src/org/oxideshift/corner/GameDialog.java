package org.oxideshift.corner;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** One dialog frame for the whole app (launcher directive, 2026-11-29): a warm opaque plate with a gold top rule
 *  over a dark scrim, the heading in the display face and the copy in the plain face, gold text buttons with a
 *  cream focus outline. Errors get a burnt-red edge; a destructive action is red. The dialog rises 8 dp into place,
 *  starts controller focus on the safe action (focus()), and hands focus back to the row that opened it. Platform
 *  behaviour (buttons, lists, scrolling, Back) is untouched. Set the options before the Builder setters. */
final class GameDialog extends AlertDialog.Builder {
    private final Activity owner;
    private boolean error;
    private int focus,destructive;

    GameDialog(Activity owner){super(owner);this.owner=owner;}
    /** Burnt-red edge for a failure or a problem the player must act on. */
    GameDialog error(){error=true;return this;}
    /** The button (AlertDialog.BUTTON_*) that takes controller focus when the dialog opens. */
    GameDialog focus(int which){focus=which;return this;}
    /** The button drawn in red because it ends or discards something. */
    GameDialog destructive(int which){destructive=which;return this;}

    @Override public AlertDialog create(){
        AlertDialog dialog=super.create();
        Window window=dialog.getWindow();
        float d=owner.getResources().getDisplayMetrics().density;
        if(window!=null){
            window.setBackgroundDrawable(new Frame(d,error));
            window.setWindowAnimations(0);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);window.setDimAmount(.72f);
        }
        View origin=owner.getCurrentFocus();
        dialog.setOnShowListener(shown->style(dialog,origin,d));
        return dialog;
    }

    private void style(AlertDialog dialog,View origin,float d){
        Window window=dialog.getWindow();
        if(window==null)return;
        View decor=window.getDecorView();
        // Width: about 520 dp on a landscape screen, the screen less 16 dp a side in portrait.
        android.util.DisplayMetrics m=owner.getResources().getDisplayMetrics();
        int side=Math.round(16*d),width=m.widthPixels>m.heightPixels?Math.min(Math.round(520*d),m.widthPixels-side*2):m.widthPixels-side*2;
        window.setLayout(width,ViewGroup.LayoutParams.WRAP_CONTENT);
        Typeface display=DiscFonts.FALLBACK.stencil,plain=DiscFonts.FALLBACK.body;
        if(owner instanceof CornerActivity){display=((CornerActivity)owner).displayFace();plain=((CornerActivity)owner).plainFace();}
        int titleId=owner.getResources().getIdentifier("alertTitle","id","android");
        faces(decor,titleId,display,plain);
        // List rows are recycled as they scroll: keep their face too.
        Typeface heading=display,body=plain;
        decor.getViewTreeObserver().addOnGlobalLayoutListener(()->faces(decor,titleId,heading,body));
        for(int which:new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL}){
            Button b=dialog.getButton(which);
            if(b==null)continue;
            b.setTypeface(display);b.setAllCaps(false);b.setTextSize(TypedValue.COMPLEX_UNIT_SP,16);
            b.setTextColor(which==destructive?GameInk.RED_CORNER:GameInk.GOLD);
            b.setBackground(buttonBack(d,which==destructive));
            int pad=Math.round(14*d);b.setPadding(pad,0,pad,0);b.setMinHeight(Math.round(48*d));b.setMinimumHeight(Math.round(48*d));
            b.setStateListAnimator(FightMenu.pressAndLift());
        }
        Button[] actions={dialog.getButton(AlertDialog.BUTTON_POSITIVE),dialog.getButton(AlertDialog.BUTTON_NEGATIVE),dialog.getButton(AlertDialog.BUTTON_NEUTRAL)};
        decor.post(()->stackIfNarrow(actions));
        if(focus!=0){
            Button first=dialog.getButton(focus);
            if(first!=null && first.getVisibility()==View.VISIBLE)first.requestFocus();
        }
        if(motionOn()){
            decor.setAlpha(0f);decor.setTranslationY(8*d);
            decor.animate().alpha(1f).translationY(0).setDuration(140).setInterpolator(SheetMotion.settle()).start();
        }
        decor.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){}
            public void onViewDetachedFromWindow(View v){
                v.removeOnAttachStateChangeListener(this);
                if(origin!=null && origin.isAttachedToWindow() && origin.isShown() && !origin.isInTouchMode())
                    origin.post(origin::requestFocus);
            }
        });
    }
    /** Narrow or large-text screens: when the actions do not fit side by side, stack them full width, right
     *  aligned, the main action on top (directive: stack footer actions). Platform stacking is left as it is. */
    static void stackIfNarrow(Button... buttons){
        LinearLayout bar=null;float need=0;int count=0;
        for(Button b:buttons){
            if(b==null || b.getVisibility()!=View.VISIBLE || !(b.getParent() instanceof LinearLayout))continue;
            bar=(LinearLayout)b.getParent();count++;
            need+=b.getPaint().measureText(b.getText().toString())+b.getPaddingLeft()+b.getPaddingRight();
            if(b.getLayoutParams() instanceof ViewGroup.MarginLayoutParams){
                ViewGroup.MarginLayoutParams lp=(ViewGroup.MarginLayoutParams)b.getLayoutParams();need+=lp.leftMargin+lp.rightMargin;
            }
        }
        if(bar==null || count<2 || bar.getOrientation()==LinearLayout.VERTICAL)return;
        int room=bar.getWidth()-bar.getPaddingLeft()-bar.getPaddingRight();
        if(room<=0 || need<=room)return;
        bar.setOrientation(LinearLayout.VERTICAL);bar.setGravity(Gravity.END);
        java.util.List<View> order=new java.util.ArrayList<>();
        for(int i=bar.getChildCount()-1;i>=0;i--)order.add(bar.getChildAt(i));
        bar.removeAllViews();
        for(View v:order){
            if(!(v instanceof Button)){v.setVisibility(View.GONE);bar.addView(v);continue;}
            ((Button)v).setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
            bar.addView(v,lp);
        }
    }
    private boolean motionOn(){
        return SheetMotion.on() && LauncherMotion.level(owner.getSharedPreferences("fight-setup",Activity.MODE_PRIVATE))!=LauncherMotion.OFF;
    }
    /** Title in the display face; the message and list rows in the plain face. Custom bodies keep their colours. */
    private static void faces(View view,int titleId,Typeface display,Typeface plain){
        if(view instanceof Button)return;
        if(view instanceof TextView){
            TextView t=(TextView)view;
            if(view.getId()==titleId && titleId!=0){
                t.setTypeface(display);t.setTextSize(TypedValue.COMPLEX_UNIT_SP,22);t.setTextColor(GameInk.TEXT);t.setLetterSpacing(.01f);
            }else if(view.getId()==android.R.id.message){
                t.setTypeface(plain);t.setTextSize(TypedValue.COMPLEX_UNIT_SP,16);t.setTextColor(0xffe3d5bd);t.setLineSpacing(0,1.08f);
            }else{
                t.setTypeface(plain);
                if(t.getCurrentTextColor()==0xde000000 || t.getCurrentTextColor()==0xff000000)t.setTextColor(GameInk.TEXT);
            }
        }
        if(view instanceof ViewGroup){
            ViewGroup g=(ViewGroup)view;
            for(int i=0;i<g.getChildCount();i++)faces(g.getChildAt(i),titleId,display,plain);
        }
    }
    private static StateListDrawable buttonBack(float d,boolean red){
        StateListDrawable bg=new StateListDrawable();
        GradientDrawable focused=new GradientDrawable();focused.setCornerRadius(3*d);
        focused.setColor(red?0x2eff7865:0x2ef6bf55);focused.setStroke(Math.round(2*d),0xfffff3da);
        GradientDrawable pressed=new GradientDrawable();pressed.setCornerRadius(3*d);pressed.setColor(red?0x40ff7865:0x40f6bf55);
        bg.addState(new int[]{android.R.attr.state_pressed},pressed);
        bg.addState(new int[]{android.R.attr.state_focused},focused);
        bg.addState(new int[0],new ColorDrawable(0));
        return bg;
    }

    /** The plate: warm and opaque, a gold rule on top (burnt red for errors, with a red left edge), a hairline
     *  and a little paper grain. */
    private static final class Frame extends Drawable {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final float d;final boolean error;final Shader grain=FightBill.Grain.shader();
        Frame(float density,boolean error){d=density;this.error=error;}
        @Override public void draw(Canvas c){
            Rect b=getBounds();
            p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(0xff221b17);c.drawRect(b,p);
            p.setShader(grain);p.setColor(0xfffff0d8);p.setAlpha(12);c.drawRect(b,p);p.setShader(null);p.setAlpha(255);
            p.setColor(error?GameInk.ORANGE:GameInk.GOLD);c.drawRect(b.left,b.top,b.right,b.top+3*d,p);
            if(error)c.drawRect(b.left,b.top,b.left+4*d,b.bottom,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,d));p.setColor(0xff4a3d31);
            c.drawRect(b.left+d*.5f,b.top+d*.5f,b.right-d*.5f,b.bottom-d*.5f,p);
        }
        @Override public boolean getPadding(Rect padding){padding.set(0,Math.round(3*d),0,0);return true;}
        @Override public void setAlpha(int a){}
        @Override public void setColorFilter(ColorFilter f){}
        @Override public int getOpacity(){return PixelFormat.OPAQUE;}
    }
}
