package com.tarjamp.music;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;
/** Soft bottom fade sampling the shared artwork texture, not the live view tree. */
final class DockFrost extends Drawable {
 final MainActivity host;final View stage,owner;final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);final RectF dst=new RectF();final int[] a=new int[2],b=new int[2];final Matrix matrix=new Matrix();final Rect bounds=new Rect();int serial=-1,dim=-1,fade=-1,alpha=255;BitmapShader texture;LinearGradient mask,shade;ComposeShader composite;
 DockFrost(MainActivity h,View stage,View source,View owner,int overlap){host=h;this.stage=stage;this.owner=owner;}
 @Override public void draw(Canvas c){Rect r=getBounds();if(r.isEmpty()||GlassLens.capturing)return;
   GlassScene scene=GlassScene.get(stage);scene.request(host);
   int d=Math.max(45,Math.min(95,host.designInt("dockFrostDim",76))),f=host.designInt("dockFrostFade",85);
   if(!bounds.equals(r)||d!=dim||f!=fade||shade==null){bounds.set(r);dim=d;fade=f;float end=r.top+r.height()*Math.max(.15f,f/100f);int rgb=host.bg&0xffffff;shade=new LinearGradient(0,r.top,0,end,new int[]{rgb,(Math.round(d*2.55f*.35f)<<24)|rgb,(Math.round(d*2.55f)<<24)|rgb,0xff000000|rgb},new float[]{0,.24f,.72f,1},Shader.TileMode.CLAMP);mask=new LinearGradient(0,r.top,0,end,new int[]{0x00ffffff,0x45ffffff,0xd0ffffff},new float[]{0,.38f,1},Shader.TileMode.CLAMP);composite=null;}
   if(serial!=scene.serial){serial=scene.serial;texture=scene.dock==null?null:new BitmapShader(scene.dock,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);composite=null;}
   if(texture!=null){stage.getLocationInWindow(a);owner.getLocationInWindow(b);matrix.setScale(scene.scaleX,scene.scaleY);matrix.postTranslate(a[0]-b[0]+r.left,a[1]-b[1]+r.top);texture.setLocalMatrix(matrix);if(composite==null)composite=new ComposeShader(texture,mask,PorterDuff.Mode.DST_IN);}
   dst.set(r);paint.setAlpha(alpha);if(composite!=null){paint.setShader(composite);c.drawRect(dst,paint);}paint.setShader(shade);c.drawRect(dst,paint);paint.setShader(null);
 }
 public void setAlpha(int a){if(alpha!=a){alpha=a;invalidateSelf();}}public void setColorFilter(ColorFilter f){paint.setColorFilter(f);invalidateSelf();}public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
