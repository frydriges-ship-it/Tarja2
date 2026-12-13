package com.tarjamp.music;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;
/** Continuous bottom scrim, without bitmap capture, frosted plate or border. */
final class DockFrost extends Drawable {
 final MainActivity host; final int overlap; final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
 final Rect last=new Rect(); int alpha=255, rgb=-1; Shader gradient;
 DockFrost(MainActivity h,View stage,View source,View owner,int overlap){host=h;this.overlap=overlap;}
 @Override public void draw(Canvas c){Rect r=getBounds();if(r.isEmpty()||GlassLens.capturing)return;
   int color=(host.page.equals("mix")?MixBackdrop.DARK:host.bg)&0xffffff;
   if(!last.equals(r)||rgb!=color||gradient==null){last.set(r);rgb=color;
     float end=r.bottom;
     gradient=new LinearGradient(0,r.top,0,end,new int[]{color,0x05000000|color,0x22000000|color,0x75000000|color,0xc5000000|color},new float[]{0,.22f,.48f,.78f,1},Shader.TileMode.CLAMP);}
   paint.setShader(gradient);paint.setAlpha(alpha);c.drawRect(r,paint);
 }
 public void setAlpha(int a){if(alpha!=a){alpha=a;invalidateSelf();}}
 public void setColorFilter(ColorFilter f){paint.setColorFilter(f);invalidateSelf();}
 public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
