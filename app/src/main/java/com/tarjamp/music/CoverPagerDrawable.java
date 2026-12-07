package com.tarjamp.music;
import android.graphics.*;import android.graphics.drawable.Drawable;
final class CoverPagerDrawable extends Drawable{
 final Drawable old,next;final int direction;float f=0;CoverPagerDrawable(Drawable a,Drawable b,int d){old=a;next=b;direction=d>=0?1:-1;}
 @Override public void draw(Canvas c){Rect r=getBounds();c.save();c.clipRect(r);int shift=Math.round(r.width()*f)*direction;drawOne(c,old,r,-shift);drawOne(c,next,r,direction*r.width()-shift);c.restore();}
 void drawOne(Canvas c,Drawable d,Rect r,int offset){int iw=Math.max(1,d.getIntrinsicWidth()),ih=Math.max(1,d.getIntrinsicHeight());float scale=Math.max(r.width()/(float)iw,r.height()/(float)ih);int w=Math.round(iw*scale),h=Math.round(ih*scale),x=r.centerX()-w/2,y=r.centerY()-h/2;c.save();c.clipRect(r.left+offset,r.top,r.right+offset,r.bottom);d.setBounds(x+offset,y,x+w+offset,y+h);d.draw(c);c.restore();}
 @Override public int getIntrinsicWidth(){return Math.max(1,next.getIntrinsicWidth());}@Override public int getIntrinsicHeight(){return Math.max(1,next.getIntrinsicHeight());}@Override public void setAlpha(int a){old.setAlpha(a);next.setAlpha(a);}@Override public void setColorFilter(ColorFilter f){old.setColorFilter(f);next.setColorFilter(f);}@Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}