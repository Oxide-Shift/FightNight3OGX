package org.oxideshift.corner;

import android.graphics.*;

/** The printed fight bill Fight Setup shows before a disc is imported (and while artwork loads): a two-line stencil
 *  title over a ring corner under copper arena light. Everything here is drawn by the app; nothing comes from the
 *  game. Size once with size(), then draw any frame with draw(); draws allocate nothing. */
final class FightBill {
    static final int PAPER_INK=0xfff3e3c3, COPPER=0xffd2693a;
    private final float d;
    private final Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path[] ropes={new Path(),new Path(),new Path()};
    private final Path floor=new Path(),hatch=new Path();
    private final RectF pad=new RectF(),post=new RectF();
    private Shader base,floorShade,padShade,postShade,grain;
    private RadialGradient glow;
    private Bitmap title;
    private float titleX,titleY,glowX,glowY,glowR,ropeWidth,margin;
    private int w,h;
    private boolean wide;
    private final Dust dust;
    private final Matrix glowScale=new Matrix(),band=new Matrix();
    private LinearGradient glint,ropeLight,beam;
    private final Path beams=new Path();

    FightBill(float density){d=density;dust=new Dust(density,22);}

    /** Lay the bill out for a w x h area. wide: the tall left column of a landscape screen; otherwise a short banner. */
    void size(int w,int h,boolean wide,Typeface display){
        if(w<=0 || h<=0)return;
        this.w=w;this.h=h;this.wide=wide;
        margin=Math.max(24*d,w*.07f);
        base=new LinearGradient(0,0,0,h,new int[]{0xff4f2116,0xff331610,0xff1b100c},new float[]{0,.55f,1},Shader.TileMode.CLAMP);
        glowX=wide?w*.54f:w*.6f;glowY=wide?h*.42f:h*.55f;glowR=wide?Math.max(w,h*.6f)*.62f:w*.42f;
        glow=new RadialGradient(0,0,1,new int[]{0x9ae07a45,0x66c75a32,0x5cbf5530,0x1aa8452a,0x00a8452a},
                new float[]{0,.55f,.69f,.72f,1},Shader.TileMode.CLAMP);
        // Faint diagonal pressing lines, like ink pulled across a printed bill.
        hatch.reset();
        float step=Math.max(9*d,w/42f);
        for(float x=-h;x<w;x+=step){hatch.moveTo(x,h);hatch.lineTo(x+h*.42f,0);}
        // Ring geometry: three ropes from the left edge, kinking toward the corner post, then on across the ring.
        float postX=wide?w*.84f:w*.86f,postW=Math.max(10*d,(wide?w*.07f:h*.16f));
        float topY=wide?h*.475f:h*.18f,bottomY=wide?h*.9f:h*1.05f;
        post.set(postX-postW*.5f,topY+postW*.55f,postX+postW*.5f,bottomY);
        pad.set(postX-postW*.62f,topY,postX+postW*.62f,topY+(bottomY-topY)*(wide?.36f:.55f));
        ropeWidth=Math.max(3*d,wide?w*.012f:h*.035f);
        for(int i=0;i<3;i++){
            float left=wide?h*(.585f+i*.095f):h*(.52f+i*.2f);
            float kinkX=wide?w*.3f:w*.42f,kink=left+(wide?h*.012f:h*.03f);
            float atPost=wide?h*(.505f+i*.085f):h*(.3f+i*.21f),right=atPost+(wide?h*.01f:h*.02f);
            ropes[i].reset();ropes[i].moveTo(-ropeWidth,left);ropes[i].lineTo(kinkX,kink);
            ropes[i].lineTo(postX,atPost);ropes[i].lineTo(w+ropeWidth,right);
        }
        floor.reset();
        float floorLeft=wide?h*.82f:h*1.2f,floorRight=wide?h*.68f:h*1.2f;
        floor.moveTo(0,floorLeft);floor.lineTo(w,floorRight);floor.lineTo(w,h);floor.lineTo(0,h);floor.close();
        floorShade=new LinearGradient(0,floorRight,0,h,0xff24130d,0xff120b08,Shader.TileMode.CLAMP);
        padShade=new LinearGradient(pad.left,0,pad.right,0,new int[]{0xffc4553a,0xffa13a24,0xff6d2416},null,Shader.TileMode.CLAMP);
        postShade=new LinearGradient(post.left,0,post.right,0,0xff3a2016,0xff170d09,Shader.TileMode.CLAMP);
        grain=Grain.shader();
        glint=new LinearGradient(-1,0,1,0,new int[]{0x00fff3d6,0x88fff6dc,0x00fff3d6},null,Shader.TileMode.CLAMP);
        ropeLight=new LinearGradient(-1,0,1,0,new int[]{0x00ffb27a,0xffffc896,0x00ffb27a},null,Shader.TileMode.CLAMP);
        // Three soft shafts of arena light falling from above the ring into the glow.
        beams.reset();
        float src=-h*.12f,spread=wide?w*.16f:w*.08f;
        for(int i=-1;i<=1;i++){float x=glowX+i*spread*1.6f;beams.moveTo(x-spread*.08f,src);beams.lineTo(x+spread*.08f,src);beams.lineTo(x+spread*.9f+i*spread*.6f,glowY+glowR*.7f);beams.lineTo(x-spread*.9f+i*spread*.6f,glowY+glowR*.7f);beams.close();}
        beam=new LinearGradient(0,src,0,glowY+glowR*.7f,new int[]{0x30ffd6a8,0x14ffcf9a,0x00ffcf9a},new float[]{0,.55f,1},Shader.TileMode.CLAMP);
        buildTitle(display);
        dust.area(glowX-glowR*.8f,glowY-glowR*.75f,glowX+glowR*.8f,glowY+glowR*.55f);
    }

    /** The title as an alpha mask with stencil bridges cut through the first line. */
    private void buildTitle(Typeface display){
        if(title!=null){title.recycle();title=null;}
        Paint type=new Paint(Paint.ANTI_ALIAS_FLAG);type.setTypeface(display);type.setColor(0xffffffff);
        type.setLetterSpacing(.02f);
        float room=w-margin*2;
        if(!wide)room=w*.68f-margin;
        type.setTextSize(100);
        float first=type.measureText("FIGHT NIGHT");
        float size=Math.min(100*room/first,wide?h*.12f:h*.3f);
        Paint.FontMetrics m;
        type.setTextSize(size);m=type.getFontMetrics();
        Rect cap=new Rect();type.getTextBounds("FIGHT NIGHT",0,11,cap);
        float capH=cap.height(),second=size*.66f,gap=size*.12f;
        int tw=(int)Math.ceil(type.measureText("FIGHT NIGHT")+4*d),th=(int)Math.ceil(capH+gap+second*.78f+6*d);
        title=Bitmap.createBitmap(Math.max(1,tw),Math.max(1,th),Bitmap.Config.ALPHA_8);
        Canvas c=new Canvas(title);
        float base1=capH+d;
        c.drawText("FIGHT NIGHT",-cap.left+d,base1,type);
        // Stencil bridges: two cut rows across the first line, broken so letters read as cut, not striped.
        Paint cut=new Paint();cut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
        float bar=Math.max(1.5f*d,capH*.055f);
        for(int row=0;row<2;row++){
            float y=base1-capH*(row==0?.64f:.33f);
            float x=0;int k=row*7;
            while(x<tw){
                float dash=capH*(.35f+.5f*hash(k++)),skip=capH*(.12f+.3f*hash(k++));
                c.drawRect(x,y-bar*.5f,x+dash,y+bar*.5f,cut);x+=dash+skip;
            }
        }
        type.setTextSize(second);
        Rect cap2=new Rect();type.getTextBounds("ROUND 3",0,7,cap2);
        c.drawText("ROUND 3",-cap2.left+d,base1+gap+cap2.height(),type);
        titleX=margin;
        titleY=wide?h*.17f:(h-th)*.5f;
    }

    /** One frame at clock time t (ms). moving=false draws the settled frame (no passes, dust at rest). */
    void draw(Canvas c,long t,boolean moving,float alpha){
        if(w==0)return;
        int a=Math.round(255*alpha);
        fill.setAlpha(255);fill.setShader(base);fill.setAlpha(a);c.drawRect(0,0,w,h,fill);
        // Copper arena light: warms up in the first 280 ms, then breathes slowly.
        float warm=moving?Math.min(1f,t/280f):1f;
        float breathe=moving?.9f+.1f*(float)Math.sin(t*2*Math.PI/5200.0):1f;
        glowScale.setScale(glowR*(.98f+.02f*breathe),glowR*(.98f+.02f*breathe));glowScale.postTranslate(glowX,glowY);
        glow.setLocalMatrix(glowScale);fill.setShader(glow);fill.setAlpha(Math.round(a*warm*breathe));
        c.drawCircle(glowX,glowY,glowR,fill);fill.setShader(null);
        // The shafts sway a degree or two, slowly, as if the rig were moving.
        c.save();c.rotate(moving?(float)Math.sin(t*2*Math.PI/14000.0)*1.6f:0f,glowX,-h*.12f);
        fill.setShader(beam);fill.setAlpha(Math.round(a*warm*(moving?.75f+.25f*(float)Math.sin(t*2*Math.PI/9000.0+1):1f)));c.drawPath(beams,fill);fill.setShader(null);
        c.restore();
        pen.setShader(null);pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(Math.max(1,d*.6f));
        pen.setColor(0xffffd8b0);pen.setAlpha(Math.round(a*.05f));c.drawPath(hatch,pen);
        fill.setShader(floorShade);fill.setAlpha(a);c.drawPath(floor,fill);fill.setShader(null);
        // Ropes behind the post: dark cord with a warm top edge.
        pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);
        for(Path rope:ropes){
            pen.setColor(0xff1d0f0a);pen.setAlpha(a);pen.setStrokeWidth(ropeWidth);c.drawPath(rope,pen);
        }
        c.save();c.translate(0,-ropeWidth*.28f);
        pen.setStrokeWidth(Math.max(1,ropeWidth*.28f));pen.setColor(0xffb8653d);pen.setAlpha(Math.round(a*.7f));
        for(Path rope:ropes)c.drawPath(rope,pen);
        c.restore();
        // Every 6.5 s a soft highlight runs along the ropes toward the post.
        float ropePhase=moving?((t+500)%6500)/1800f:2f;
        if(ropePhase<1f){
            float x=-w*.2f+ropePhase*w*1.4f;
            band.setScale(w*.18f,1);band.postTranslate(x,0);ropeLight.setLocalMatrix(band);
            pen.setShader(ropeLight);pen.setAlpha(a);pen.setStrokeWidth(ropeWidth*.8f);
            c.save();c.translate(0,-ropeWidth*.18f);for(Path rope:ropes)c.drawPath(rope,pen);c.restore();
            pen.setShader(null);
        }
        pen.setStyle(Paint.Style.FILL);
        fill.setShader(postShade);fill.setAlpha(a);c.drawRect(post,fill);
        fill.setShader(padShade);c.drawRoundRect(pad,3*d,3*d,fill);fill.setShader(null);
        fill.setColor(0xffffb48a);fill.setAlpha(Math.round(a*.55f));c.drawRect(pad.left+d,pad.top+2*d,pad.left+2.2f*d,pad.bottom-2*d,fill);
        fill.setColor(0xff000000);fill.setAlpha(Math.round(a*.25f));c.drawRect(pad.left,pad.bottom-2*d,pad.right,pad.bottom,fill);
        dust.draw(c,t,moving,a,fill);
        // Title: a soft print shadow, the ink, then (every 7.5 s) a light pass across the letters.
        if(title!=null){
            fill.setShader(null);fill.setColor(0xff0c0604);fill.setAlpha(Math.round(a*.45f));
            c.drawBitmap(title,titleX+2*d,titleY+3*d,fill);
            fill.setColor(PAPER_INK);fill.setAlpha(a);c.drawBitmap(title,titleX,titleY,fill);
            float pass=moving?((t+1600)%7500)/1100f:2f;
            if(pass<1f){
                float bw=title.getWidth()*.22f,x=titleX-bw+pass*(title.getWidth()+bw*2);
                band.setScale(bw,1);band.postTranslate(x,0);glint.setLocalMatrix(band);
                fill.setShader(glint);fill.setAlpha(a);c.drawBitmap(title,titleX,titleY,fill);fill.setShader(null);
            }
        }
        brand(c,a);
        fill.setShader(grain);fill.setColor(0xfffff0d8);fill.setAlpha(Math.round(a*.09f));c.drawRect(0,0,w,h,fill);fill.setShader(null);
    }

    /** "FN3OGX" with a gold dash at the top, and a ruled foot like a bill's printer line. */
    private void brand(Canvas c,int a){
        fill.setShader(null);fill.setColor(GameInk.GOLD);fill.setAlpha(a);
        float top=wide?22*d:14*d;
        c.drawRect(margin,top+5*d,margin+22*d,top+7.5f*d,fill);
        fill.setColor(GameInk.TEXT);fill.setAlpha(Math.round(a*.92f));fill.setTextSize(11.5f*d);fill.setLetterSpacing(.28f);
        fill.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        c.drawText("FN3OGX",margin+30*d,top+10.5f*d,fill);fill.setLetterSpacing(0);
        if(!wide)return;
        fill.setColor(0xff71604a);fill.setAlpha(a);c.drawRect(margin,h-44*d,w*.56f,h-44*d+Math.max(1,d),fill);
        fill.setColor(GameInk.GOLD);c.drawRect(margin,h-36*d,margin+18*d,h-36*d+2*d,fill);
    }

    static float hash(int n){
        int x=n*0x45d9f3b+0x27d4eb2d;x=(x^(x>>>15))*0x2c1b3c6d;x^=x>>>12;
        return (x&0xffff)/65535f;
    }

    /** Warm specks drifting up through the arena light. */
    static final class Dust {
        private final float d;private final int count;
        private float left,top,right,bottom;
        Dust(float density,int count){d=density;this.count=count;}
        void area(float l,float t,float r,float b){left=l;top=t;right=r;bottom=b;}
        void draw(Canvas c,long t,boolean moving,int alpha,Paint p){
            float hgt=bottom-top,wid=right-left;
            if(hgt<=0 || wid<=0)return;
            p.setShader(null);
            for(int i=0;i<count;i++){
                float speed=(6+8*hash(i*3+1))*d/1000f,phase=hash(i*3+2);
                float y=bottom-((phase*hgt+(moving?t*speed:0))%hgt);
                float sway=moving?(float)Math.sin(t/1700.0+i)*6*d:0;
                float x=left+hash(i*3)*wid+sway;
                float edge=Math.min(1f,Math.min((y-top)/(hgt*.2f),(bottom-y)/(hgt*.2f)));
                float twinkle=moving?.55f+.45f*(float)Math.sin(t/900.0+i*1.7):.7f;
                float r=(.7f+1.5f*hash(i*5+4))*d;
                p.setColor(0xffffd9a0);p.setAlpha(Math.round(alpha*.55f*Math.max(0,edge)*twinkle));
                c.drawCircle(x,y,r,p);
            }
        }
    }

    /** A small tile of static paper grain, shared by every launcher surface. */
    static final class Grain {
        private static Bitmap tile;
        static synchronized Shader shader(){
            if(tile==null){
                int s=96;byte[] px=new byte[s*s];
                for(int i=0;i<px.length;i++){float v=hash(i*7+3);px[i]=(byte)(v>.55f?(v-.55f)*560:0);}
                tile=Bitmap.createBitmap(s,s,Bitmap.Config.ALPHA_8);
                tile.copyPixelsFromBuffer(java.nio.ByteBuffer.wrap(px));
            }
            return new BitmapShader(tile,Shader.TileMode.REPEAT,Shader.TileMode.REPEAT);
        }
    }
}
