package com.tarjamp.music;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;
/** Soft bottom scrim: blurred real content fades in vertically, never a plate. */
final class DockFrost extends Drawable {
 final MainActivity host;final View stage,source,owner;final int overlap;final Paint paint=new Paint(3);final RectF dst=new RectF();final int[] a=new int[2],b=new int[2],s=new int[2];Bitmap sample;BitmapShader texture;ComposeShader composite;LinearGradient shade;final Matrix matrix=new Matrix();long last;boolean pending;int alpha=255,lastDim=-1,lastFade=-1;final Rect cachedBounds=new Rect();
 DockFrost(MainActivity h,View stage,View source,View owner,int overlap){host=h;this.stage=stage;this.source=source;this.owner=owner;this.overlap=overlap;}
 void capture(Rect bounds){if(pending||host.screenAnimating||GlassLens.capturing||source.getWidth()<2||source.getHeight()<2||!source.isAttachedToWindow())return;long now=SystemClock.uptimeMillis();if(now-last<300)return;last=now;
   try{float scale=.16f;int w=Math.max(2,Math.round(bounds.width()*scale)),height=Math.max(2,Math.round(bounds.height()*scale));Bitmap raw=Bitmap.createBitmap(w,height,Bitmap.Config.ARGB_8888);
   source.getLocationInWindow(a);owner.getLocationInWindow(b);stage.getLocationInWindow(s);float x=b[0]-a[0],y=b[1]-a[1];float strip=Math.max(1,Math.min(source.getHeight(),bounds.height()));
   float top=Math.max(0,Math.min(source.getHeight()-strip,overlap>0?y:source.getHeight()-strip));
   raw.eraseColor(host.bg);Canvas c=new Canvas(raw);c.scale(w/(float)Math.max(1,bounds.width()),height/strip);c.translate(-x,-top);
   boolean before=GlassLens.capturing;GlassLens.capturing=true;try{Drawable background=stage.getBackground();if(background!=null){int save=c.save();c.translate(s[0]-a[0],s[1]-a[1]);background.draw(c);c.restoreToCount(save);}source.draw(c);}finally{GlassLens.capturing=before;}
   int radius=Math.min(15,Math.round(host.dp(host.designInt("dockFrostBlur",28))*scale*.50f));pending=true;
   if(!FrostWorker.submit(raw,radius,ready->{pending=false;if(ready==null||!owner.isAttachedToWindow())return;sample=ready;texture=null;composite=null;invalidateSelf();owner.invalidate();}))pending=false;
   }catch(RuntimeException|OutOfMemoryError ex){pending=false;}
 }
 void shaders(Rect r){int dim=host.designInt("dockFrostDim",58),fade=host.designInt("dockFrostFade",70);if(!cachedBounds.equals(r)||lastDim!=dim||lastFade!=fade||shade==null){cachedBounds.set(r);lastDim=dim;lastFade=fade;float end=r.top+r.height()*Math.max(.15f,fade/100f);int rgb=0;shade=new LinearGradient(0,r.top,0,end,new int[]{rgb,(Math.round(dim*2.55f*.25f)<<24),(Math.round(dim*2.55f)<<24)},new float[]{0,.44f,1},Shader.TileMode.CLAMP);composite=null;}
   if(sample!=null&&composite==null){if(texture==null)texture=new BitmapShader(sample,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);matrix.reset();matrix.setScale(r.width()/(float)sample.getWidth(),r.height()/(float)sample.getHeight());matrix.postTranslate(r.left,r.top);texture.setLocalMatrix(matrix);float end=r.top+r.height()*Math.max(.15f,fade/100f);LinearGradient mask=new LinearGradient(0,r.top,0,end,new int[]{0x00ffffff,0x24ffffff,0xc0ffffff,0xffffffff},new float[]{0,.30f,.74f,1},Shader.TileMode.CLAMP);composite=new ComposeShader(texture,mask,PorterDuff.Mode.DST_IN);}
 }
 @Override public void draw(Canvas c){Rect r=getBounds();if(r.isEmpty()||GlassLens.capturing)return;capture(r);shaders(r);dst.set(r);paint.setAlpha(alpha);if(composite!=null){paint.setShader(composite);c.drawRect(dst,paint);}paint.setShader(shade);c.drawRect(dst,paint);paint.setShader(null);paint.setAlpha(255);if(owner.isShown()&&!host.screenAnimating)owner.postInvalidateDelayed(340);}
 public void setAlpha(int a){alpha=a;invalidateSelf();}public void setColorFilter(ColorFilter f){paint.setColorFilter(f);invalidateSelf();}public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
