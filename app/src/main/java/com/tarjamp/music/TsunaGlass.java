package com.tarjamp.music;
import android.graphics.*;
import android.graphics.drawable.Drawable;
/** Common translucent material with a directionally lit, softly varying rim. */
final class TsunaGlass {
 static Drawable plate(MainActivity h,int corner,boolean selected){return plate(h,corner,selected,false);}
 static Drawable plate(MainActivity h,int corner,boolean selected,boolean sheet){
   return new Drawable(){final Paint p=new Paint(3);final RectF rect=new RectF();LinearGradient body,rim,highlight;final Rect last=new Rect();int alpha=255,revision=-1;
     public void draw(Canvas c){Rect r=getBounds();if(r.isEmpty())return;float density=h.getResources().getDisplayMetrics().density,stroke=Math.max(1,density*.8f);float radius=Math.min(h.dp(corner),Math.min(r.width(),r.height())*.5f);
       if(body==null||!last.equals(r)||revision!=h.glassMaterialRevision){last.set(r);revision=h.glassMaterialRevision;int opacity=h.designInt(sheet?"glassOpacity":"glassControlOpacity",sheet?38:22),shine=h.designInt("glassShine",55);int a=Math.min(230,Math.round(opacity*2.55f));int tint=h.bg&0xffffff;if(selected)a=Math.min(220,a+22);body=new LinearGradient(r.left,r.top,r.right,r.bottom,new int[]{(Math.min(135,a+10)<<24)|0xffffff,(Math.round(a*.55f)<<24)|tint,(a<<24)|tint,(Math.round(a*.55f)<<24)|0xffffff},new float[]{0,.20f,.75f,1},Shader.TileMode.CLAMP);rim=new LinearGradient(r.left,r.top,r.right,r.bottom,new int[]{(Math.round(shine*2.25f)<<24)|0xffffff,(Math.round(shine*.23f)<<24)|0xffffff,(Math.round(shine*.48f)<<24)|0xffffff,(Math.round(shine*1.35f)<<24)|0xffffff},new float[]{0,.37f,.65f,1},Shader.TileMode.CLAMP);highlight=new LinearGradient(r.left,r.top,r.left,r.top+Math.max(1,r.height()*.48f),new int[]{(Math.min(65,shine/2+8)<<24)|0xffffff,0x00ffffff},null,Shader.TileMode.CLAMP);}
       rect.set(r);rect.inset(stroke*.5f,stroke*.5f);p.setAlpha(alpha);p.setStyle(Paint.Style.FILL);p.setShader(body);c.drawRoundRect(rect,radius,radius,p);p.setShader(highlight);c.drawRoundRect(rect,radius,radius,p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(stroke);p.setShader(rim);c.drawRoundRect(rect,radius,radius,p);p.setStyle(Paint.Style.FILL);p.setShader(null);}
     public void setAlpha(int a){if(alpha!=a){alpha=a;invalidateSelf();}}public void setColorFilter(ColorFilter f){p.setColorFilter(f);invalidateSelf();}public int getOpacity(){return PixelFormat.TRANSLUCENT;}
   };
 }
}
