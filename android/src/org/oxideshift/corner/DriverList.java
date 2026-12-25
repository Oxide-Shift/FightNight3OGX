package org.oxideshift.corner;

import android.app.AlertDialog;
import android.opengl.*;
import android.util.TypedValue;
import android.widget.*;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** The "Download a GPU driver" dialog: drivers made for this device's Adreno first, the rest below. */
final class DriverList {
    private static int adreno=-1;
    private final CornerActivity owner;
    private final String installed;
    private final float d;
    private AlertDialog dialog;

    static void show(CornerActivity owner,String installedTitle,Consumer<DriverCatalog.Entry> pick){
        new DriverList(owner,installedTitle).open(pick);
    }
    private DriverList(CornerActivity owner,String installed){
        this.owner=owner;this.installed=installed;d=owner.getResources().getDisplayMetrics().density;
    }
    private void open(Consumer<DriverCatalog.Entry> pick){
        if(adreno<0)adreno=DriverCatalog.adreno(gpuName());
        LinearLayout list=new LinearLayout(owner);list.setOrientation(LinearLayout.VERTICAL);
        int side=px(20);list.setPadding(side,px(2),side,px(8));
        TextView intro=text(tr("Free community drivers, downloaded from their authors' own pages. Results vary: if one misbehaves, try another or go back to the device driver."),14,GameInk.MUTED);
        intro.setPadding(px(8),0,px(8),px(4));list.addView(intro);
        List<DriverCatalog.Entry> fitting=DriverCatalog.list(adreno,android.os.Build.VERSION.SDK_INT,true),
                others=DriverCatalog.list(adreno,android.os.Build.VERSION.SDK_INT,false);
        if(!fitting.isEmpty())section(list,String.format(tr("For your Adreno %d"),adreno),fitting,pick);
        section(list,tr(fitting.isEmpty()?"All drivers":"For other Adreno chips"),others,pick);
        ScrollView scroll=new ScrollView(owner);scroll.addView(list);
        dialog=new GameDialog(owner).setTitle(tr("Download a GPU driver")).setView(scroll)
                .setNegativeButton(tr("Close"),null).show();
    }
    private void section(LinearLayout list,String heading,List<DriverCatalog.Entry> drivers,Consumer<DriverCatalog.Entry> pick){
        TextView title=text(heading,16,GameInk.GOLD);
        title.setPadding(px(8),px(14),px(8),px(4));list.addView(title);
        for(DriverCatalog.Entry e:drivers){
            LinearLayout row=new LinearLayout(owner);row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(px(8),px(8),px(8),px(8));row.setMinimumHeight(px(48));
            boolean here=e.title().equals(installed);
            row.addView(text(here?e.name+"  \u00b7  "+tr("Installed"):e.name,17,here?GameInk.GOLD:GameInk.TEXT));
            row.addView(text(e.author+"  \u00b7  "+e.chipText()+"  \u00b7  "+size(e.bytes),13,GameInk.MUTED));
            row.addView(text(tr(e.note),13,GameInk.MUTED));
            row.setBackground(GameDialog.buttonBack(d,false));
            row.setFocusable(true);row.setClickable(true);
            row.setOnClickListener(v->{dialog.dismiss();pick.accept(e);});
            list.addView(row,new LinearLayout.LayoutParams(-1,-2));
        }
    }
    private String size(long bytes){return Lang.counts(Lang.launcher(owner.getSharedPreferences("fight-setup",0)),String.format(Locale.ROOT,"%.1f MB",bytes/1e6)).replace("MB",tr("MB"));}
    private TextView text(String words,int sp,int color){
        TextView t=new TextView(owner);t.setText(words);t.setTextSize(TypedValue.COMPLEX_UNIT_SP,sp);t.setTextColor(color);
        t.setTypeface(owner.plainFace());return t;
    }
    private String tr(String english){return Lang.tr(owner,english);}
    private int px(int dp){return Math.round(dp*d);}

    /** The GPU's own name, asked through a throwaway 1x1 OpenGL ES surface; "" when it can't be read. */
    private static String gpuName(){
        EGLDisplay display=EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
        int[] version=new int[2];
        if(display==EGL14.EGL_NO_DISPLAY || !EGL14.eglInitialize(display,version,0,version,1))return "";
        // The display is the app's own too: free what is made here, but never terminate it.
        EGLContext context=EGL14.EGL_NO_CONTEXT;EGLSurface surface=EGL14.EGL_NO_SURFACE;
        try{
            EGLConfig[] configs=new EGLConfig[1];int[] count=new int[1];
            if(!EGL14.eglChooseConfig(display,new int[]{EGL14.EGL_RENDERABLE_TYPE,EGL14.EGL_OPENGL_ES2_BIT,
                    EGL14.EGL_SURFACE_TYPE,EGL14.EGL_PBUFFER_BIT,EGL14.EGL_NONE},0,configs,0,1,count,0) || count[0]==0)return "";
            context=EGL14.eglCreateContext(display,configs[0],EGL14.EGL_NO_CONTEXT,new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION,2,EGL14.EGL_NONE},0);
            surface=EGL14.eglCreatePbufferSurface(display,configs[0],new int[]{EGL14.EGL_WIDTH,1,EGL14.EGL_HEIGHT,1,EGL14.EGL_NONE},0);
            if(!EGL14.eglMakeCurrent(display,surface,surface,context))return "";
            String name=GLES20.glGetString(GLES20.GL_RENDERER);
            return name==null?"":name;
        }catch(RuntimeException e){return "";}
        finally{
            EGL14.eglMakeCurrent(display,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_CONTEXT);
            if(surface!=null && surface!=EGL14.EGL_NO_SURFACE)EGL14.eglDestroySurface(display,surface);
            if(context!=null && context!=EGL14.EGL_NO_CONTEXT)EGL14.eglDestroyContext(display,context);
        }
    }
}
