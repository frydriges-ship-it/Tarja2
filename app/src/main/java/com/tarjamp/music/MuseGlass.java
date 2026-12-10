package com.tarjamp.music;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
/** Cached optical glass surface. Bounded highlight, not an expensive blur per control. */
final class MuseGlass extends Drawable {
 final Paint p=new Paint(3); final RectF rect=new RectF();final float density,radius,strength; final int base,tint; final boolean bright; Shader fill,edge;int alpha=255;
 MuseGlass(Context c,int base,int tint,int radius,int glow,boolean bright){density=c.getResources().getDisplayMetrics().density;this.base=base;this.tint=tint;this.radius=radius*density;this.strength=Math.max(0,Math.min(1,glow/100f));this.bright=bright;}
 static int a(int color,int alpha){return (color&0xffffff)|(Math.max(0,Math.min(255,alpha))<<24);}
 @Override protected void onBoundsChange(Rect b){super.onBoundsChange(b);float l=b.left,t=b.top,r=b.right,y=b.bottom;rect.set(l+density,t+density,r-density,y-density);if(r<=l||y<=t)return;int shade=SkinUi.mix(base,tint,bright?.08f:.015f);fill=new LinearGradient(l,t,r,y,new int[]{a(SkinUi.mix(shade,Color.WHITE,bright?.20f:.075f),bright?212:220),a(shade,bright?175:205),a(SkinUi.mix(shade,tint,bright?.06f:0f),bright?190:198)},new float[]{0,.58f,1},Shader.TileMode.CLAMP);edge=new LinearGradient(l,t,r,y,new int[]{a(Color.WHITE,(int)(bright?90+strength*100:34+strength*25)),a(tint,bright?92:16),a(tint,bright?65:10),a(SkinUi.mix(tint,Color.WHITE,.45f),(int)(bright?70+strength*130:22+strength*26))},new float[]{0,.33f,.66f,1},Shader.TileMode.CLAMP);}
 @Override public void draw(Canvas c){if(rect.width()<=0||rect.height()<=0||fill==null)return;float r=Math.min(radius,Math.min(rect.width(),rect.height())/2);p.setStyle(Paint.Style.FILL);p.setShader(fill);p.setAlpha(alpha);c.drawRoundRect(rect,r,r,p);p.setShader(null);p.setStyle(Paint.Style.STROKE);if(bright&&strength>0){for(int i=4;i>=1;i--){p.setColor(a(tint,Math.round(alpha*strength*(5-i)*.065f)));p.setStrokeWidth(i*1.65f*density);c.drawRoundRect(rect,r,r,p);}}p.setShader(edge);p.setAlpha(alpha);p.setStrokeWidth(density*(bright?1.4f:1f));c.drawRoundRect(rect,r,r,p);p.setShader(null);p.setStyle(Paint.Style.FILL);p.setAlpha(255);}
 @Override public void setAlpha(int value){alpha=value;invalidateSelf();} @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);invalidateSelf();} @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
