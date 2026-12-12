package com.tarjamp.music;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;
/** Blur the pixels of the moving content under the dock, at a small reusable sampling resolution. */
final class DockFrost extends Drawable{
 final MainActivity host;final View stage,source,owner;final int overlap;final Paint paint=new Paint(3);final RectF dst=new RectF();final int[] a=new int[2],b=new int[2],s=new int[2];Bitmap sample;long last;boolean busy;int alpha=255;
 DockFrost(MainActivity h,View stage,View source,View owner,int overlap){host=h;this.stage=stage;this.source=source;this.owner=owner;this.overlap=overlap;}
 boolean capture(Rect bounds){if(busy||source.getWidth()<2||source.getHeight()<2||!source.isAttachedToWindow())return false;long now=SystemClock.uptimeMillis();float scale=.18f;int w=Math.max(2,Math.round(bounds.width()*scale)),height=Math.max(2,Math.round(bounds.height()*scale));if(sample!=null&&sample.getWidth()==w&&sample.getHeight()==height&&now-last<180)return true;if(host.screenAnimating&&sample!=null)return true;
  try{if(sample==null||sample.getWidth()!=w||sample.getHeight()!=height)sample=Bitmap.createBitmap(w,height,Bitmap.Config.ARGB_8888);
   source.getLocationInWindow(a);owner.getLocationInWindow(b);stage.getLocationInWindow(s);float x=b[0]-a[0],y=b[1]-a[1];float strip=Math.max(1,Math.min(source.getHeight(),bounds.height()));
   // Scrolling screens physically extend under the dock. On fixed layouts use the nearest visible bottom strip.
   float top=Math.max(0,Math.min(source.getHeight()-strip,overlap>0?y:source.getHeight()-strip));
   sample.eraseColor(host.bg);Canvas c=new Canvas(sample);c.scale(w/(float)Math.max(1,bounds.width()),height/strip);c.translate(-x,-top);
   busy=true;boolean before=GlassLens.capturing;GlassLens.capturing=true;try{Drawable background=stage.getBackground();if(background!=null){int save=c.save();c.translate(s[0]-a[0],s[1]-a[1]);background.draw(c);c.restoreToCount(save);}source.draw(c);}finally{busy=false;GlassLens.capturing=before;}
   int radius=Math.min(18,Math.round(host.dp(host.designInt("dockFrostBlur",28))*scale*.48f));if(radius>0){GlassLens.soften(sample,radius);GlassLens.soften(sample,radius);}last=now;return true;
  }catch(RuntimeException|OutOfMemoryError ex){busy=false;return false;}
 }
 @Override public void draw(Canvas c){Rect bounds=getBounds();if(bounds.isEmpty())return;dst.set(bounds);boolean ready=capture(bounds);paint.setShader(null);paint.setAlpha(alpha);if(ready)c.drawBitmap(sample,null,dst,paint);else{paint.setColor(host.bg);paint.setAlpha(Math.round(alpha*.35f));c.drawRect(dst,paint);}paint.setColor(Color.BLACK);paint.setAlpha(Math.round(alpha*host.designInt("dockFrostDim",58)/100f));c.drawRect(dst,paint);paint.setAlpha(255);if(owner.isShown()&&!host.screenAnimating)owner.postInvalidateDelayed(180);}
 public void setAlpha(int a){alpha=a;invalidateSelf();}public void setColorFilter(ColorFilter f){paint.setColorFilter(f);invalidateSelf();}public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
