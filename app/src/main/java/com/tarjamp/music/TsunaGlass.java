package com.tarjamp.music;
import android.graphics.*;
import android.graphics.drawable.Drawable;
/** Common translucent material with a directionally lit, softly varying rim. */
final class TsunaGlass {
 static Drawable plate(MainActivity h,int corner,boolean selected){
   return new Drawable(){final Paint p=new Paint(3);final RectF rect=new RectF();LinearGradient body,rim;final Rect last=new Rect();int alpha=255;
     public void draw(Canvas c){Rect r=getBounds();if(r.isEmpty())return;float density=h.getResources().getDisplayMetrics().density,stroke=Math.max(1,density*.8f);float radius=Math.min(h.dp(corner),Math.min(r.width(),r.height())*.5f);
       if(body==null||!last.equals(r)){last.set(r);body=new LinearGradient(r.left,r.top,r.right,r.bottom,new int[]{selected?0x32ffffff:0x20ffffff,0x0affffff,0x12111120,0x1affffff},new float[]{0,.32f,.74f,1},Shader.TileMode.CLAMP);rim=new LinearGradient(r.left,r.top,r.right,r.bottom,new int[]{0xb0ffffff,0x18ffffff,0x22ffffff,0x70ffffff},new float[]{0,.37f,.65f,1},Shader.TileMode.CLAMP);}
       rect.set(r);rect.inset(stroke*.5f,stroke*.5f);p.setAlpha(alpha);p.setStyle(Paint.Style.FILL);p.setShader(body);c.drawRoundRect(rect,radius,radius,p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(stroke);p.setShader(rim);c.drawRoundRect(rect,radius,radius,p);p.setStyle(Paint.Style.FILL);p.setShader(null);}
     public void setAlpha(int a){alpha=a;invalidateSelf();}public void setColorFilter(ColorFilter f){p.setColorFilter(f);invalidateSelf();}public int getOpacity(){return PixelFormat.TRANSLUCENT;}
   };
 }
}
