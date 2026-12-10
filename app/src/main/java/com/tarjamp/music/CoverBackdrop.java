package com.tarjamp.music;
import android.graphics.*;
import android.graphics.drawable.Drawable;
final class CoverBackdrop extends Drawable{
    final Bitmap bitmap; final int base,dim; final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    CoverBackdrop(Bitmap b,int base,int dim){bitmap=b;this.base=base;this.dim=dim;}
    static Bitmap prepare(Bitmap b,int blur){return prepare(b,blur,100);}
    static Bitmap prepare(Bitmap b,int blur,int saturation){
        int size=160;float ratio=Math.min(1f,size/(float)Math.max(b.getWidth(),b.getHeight()));int w=Math.max(1,Math.round(b.getWidth()*ratio)),h=Math.max(1,Math.round(b.getHeight()*ratio));Bitmap small=Bitmap.createScaledBitmap(b,w,h,true);if(blur<=0&&saturation==100)return small;
        int[] pixels=new int[w*h],tmp=new int[pixels.length];small.getPixels(pixels,0,w,0,0,w,h);int r=Math.max(1,Math.min(32,blur/5));
        for(int pass=0;pass<(blur>0?6:0);pass++){boolean horizontal=(pass&1)==0;int lines=horizontal?h:w,len=horizontal?w:h,step=horizontal?1:w,diameter=2*r+1;
            for(int line=0;line<lines;line++){int base=horizontal?line*w:line,red=0,green=0,blue=0;
                for(int j=-r;j<=r;j++){int color=pixels[base+Math.max(0,Math.min(len-1,j))*step];red+=(color>>>16)&255;green+=(color>>>8)&255;blue+=color&255;}
                for(int i=0;i<len;i++){tmp[base+i*step]=0xff000000|((red/diameter)<<16)|((green/diameter)<<8)|(blue/diameter);int remove=pixels[base+Math.max(0,i-r)*step],add=pixels[base+Math.min(len-1,i+r+1)*step];red+=((add>>>16)&255)-((remove>>>16)&255);green+=((add>>>8)&255)-((remove>>>8)&255);blue+=(add&255)-(remove&255);}
            }int[] swap=pixels;pixels=tmp;tmp=swap;if(Thread.currentThread().isInterrupted())return small;
        }if(saturation!=100){float s=Math.max(0,Math.min(160,saturation))/100f;for(int i=0;i<pixels.length;i++){int v=pixels[i],rr=(v>>>16)&255,gg=(v>>>8)&255,bb=v&255;float l=.213f*rr+.715f*gg+.072f*bb;pixels[i]=Color.rgb(channel(l+(rr-l)*s),channel(l+(gg-l)*s),channel(l+(bb-l)*s));}}return Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888);
    }
    static int channel(float v){return Math.max(0,Math.min(255,Math.round(v)));}
    public void draw(Canvas c){Rect r=getBounds();paint.setAlpha(255);paint.setShader(null);c.drawColor(base);float scale=Math.max(r.width()/(float)bitmap.getWidth(),r.height()/(float)bitmap.getHeight());float w=bitmap.getWidth()*scale,h=bitmap.getHeight()*scale;RectF dst=new RectF(r.centerX()-w/2,r.centerY()-h/2,r.centerX()+w/2,r.centerY()+h/2);c.save();c.clipRect(r);c.drawBitmap(bitmap,null,dst,paint);int a=(base&0xffffff)|(Math.min(245,30+dim*2)<<24),b=(base&0xffffff)|(Math.min(250,110+dim)<<24);paint.setShader(new LinearGradient(0,r.top,0,Math.max(r.top+1,r.bottom),new int[]{a,b,base},new float[]{0,.55f,1},Shader.TileMode.CLAMP));c.drawRect(r,paint);paint.setShader(null);c.restore();}
    static final class Transition extends Drawable{
        final int base,dim,style;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);final RectF dst=new RectF();Bitmap old,current;float fraction=1;NativeMotion.Handle motion;LinearGradient scrim;
        Transition(int base,int dim,int style){this.base=base;this.dim=dim;this.style=style;}
        void present(Bitmap bitmap,int ms){if(bitmap==null||current==bitmap)return;if(motion!=null){motion.cancel();motion=null;}old=current;current=bitmap;if(old==null||ms<=0){fraction=1;old=null;invalidateSelf();return;}fraction=0;invalidateSelf();motion=NativeMotion.tweenFloat(0f,1f,ms,p->{fraction=p;invalidateSelf();},()->{fraction=1;old=null;motion=null;invalidateSelf();});}
        @Override protected void onBoundsChange(Rect r){int a=(base&0xffffff)|(Math.min(245,20+dim*2)<<24),b=(base&0xffffff)|(Math.min(245,60+dim*2)<<24);scrim=new LinearGradient(0,r.top,0,Math.max(r.top+1,r.bottom),style==0?new int[]{a,(base&0xffffff)|0x30000000,b,base}:new int[]{a,b,(base&0xffffff)|(Math.min(252,150+dim)<<24)},style==0?new float[]{0,.23f,.58f,1}:new float[]{0,.55f,1},Shader.TileMode.CLAMP);}
        void image(Canvas c,Bitmap b,Rect r,int alpha){if(b==null||alpha<=0)return;float sc=Math.max(r.width()/(float)b.getWidth(),r.height()/(float)b.getHeight()),w=b.getWidth()*sc,h=b.getHeight()*sc;dst.set(r.centerX()-w/2,r.centerY()-h/2,r.centerX()+w/2,r.centerY()+h/2);p.setAlpha(alpha);c.drawBitmap(b,null,dst,p);p.setAlpha(255);}
        @Override public void draw(Canvas c){Rect r=getBounds();if(r.isEmpty())return;float f=fraction;c.save();c.clipRect(r);c.drawColor(base);if(old!=null)image(c,old,r,255);image(c,current,r,Math.round(255*f));if(scrim!=null){p.setShader(scrim);c.drawRect(r,p);p.setShader(null);}c.restore();if(f>=1)old=null;}
        @Override public void setAlpha(int a){}@Override public void setColorFilter(ColorFilter f){}@Override public int getOpacity(){return PixelFormat.OPAQUE;}
    }
    public void setAlpha(int a){} public void setColorFilter(ColorFilter f){} public int getOpacity(){return PixelFormat.OPAQUE;}
}