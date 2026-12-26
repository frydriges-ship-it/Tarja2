package com.tarjamp.music;

import android.graphics.*;
import android.view.View;
import android.os.SystemClock;

/** Full-bleed artwork and a restrained portal ripple. No second playback engine. */
final class TsunamiPortal extends View {
 final MainActivity host; final MixBackdrop source; final Paint paint=new Paint(3);
 final RectF rect=new RectF(); final Path ring=new Path();Shader shade;
 Bitmap displayed,previous; float mix=1,energy=0; boolean running,loading; NativeMotion.Handle transition,pulse;
 TsunamiPortal(MainActivity h,MixBackdrop b){super(h);host=h;source=b;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
 void state(boolean active,boolean busy){loading=busy;if(running!=active){running=active;if(pulse!=null)pulse.cancel();float start=energy,target=active?1:0;
   if(host.motion)pulse=NativeMotion.tweenFloat(start,target,650,f->{energy=f;invalidate();},null);else energy=target;
 }invalidate();}
 void artwork(){Bitmap next=source.portrait;if(next==displayed)return;if(transition!=null)transition.cancel();previous=displayed;displayed=next;mix=previous==null||!host.motion?1:0;
   if(mix<1)transition=NativeMotion.tweenFloat(0,1,480,f->{mix=f;invalidate();},()->{previous=null;});else previous=null;invalidate();}
 void bitmap(Canvas c,Bitmap b,float alpha){if(b==null||b.isRecycled())return;float scale=Math.max(getWidth()/(float)b.getWidth(),getHeight()/(float)b.getHeight());float w=b.getWidth()*scale,h=b.getHeight()*scale;rect.set((getWidth()-w)/2,(getHeight()-h)/2,(getWidth()+w)/2,(getHeight()+h)/2);paint.setAlpha(Math.round(alpha*255));c.drawBitmap(b,null,rect,paint);paint.setAlpha(255);}
 @Override protected void onSizeChanged(int w,int h,int ow,int oh){super.onSizeChanged(w,h,ow,oh);if(h>0)shade=new LinearGradient(0,0,0,h,new int[]{0xb010121b,0x0010121b,0x3010121b,0xef10121b},new float[]{0,.25f,.53f,1},Shader.TileMode.CLAMP);}
 @Override protected void onDraw(Canvas c){super.onDraw(c);int w=getWidth(),h=getHeight();if(w<=0||h<=0)return;artwork();
   c.drawColor(0xff10121b);paint.setStyle(Paint.Style.FILL);bitmap(c,previous,displayed==null?1-mix:1);bitmap(c,displayed,mix);
   paint.setColor(0xff10121b);paint.setAlpha(Math.round(100-40*energy));c.drawRect(0,0,w,h,paint);paint.setAlpha(255);
   paint.setShader(shade);c.drawRect(0,0,w,h,paint);paint.setShader(null);
   float cx=w*.5f,cy=h*.46f,radius=Math.min(w*.38f,h*.34f);
   float phase=host.motion?(SystemClock.uptimeMillis()%12000L)/12000f:0;
   int color=host.designFlag("tsunamiGlowArtColor",true)?host.blend(source.artColor,0xffd5e8ff,.35f):host.designInt("tsunamiGlowColor",0xffc7baff);
   int waves=Math.max(1,Math.min(7,host.designInt("portalRings",4)));float strength=host.designInt("portalIntensity",60)/100f;
   paint.setStrokeWidth(host.dp(1.25f));paint.setStyle(Paint.Style.STROKE);
   for(int j=0;j<waves;j++){float spread=(j+phase)%waves/waves;float rr=radius*(.86f+.48f*spread+.07f*energy);ring.reset();
     for(int k=0;k<=96;k++){double a=k*Math.PI*2/96;float ripple=(float)(Math.sin(a*5+phase*6.283+j*.9)*.017+Math.sin(a*9-phase*12.566)*.009);float v=rr*(1+ripple*(1+energy));float x=cx+(float)Math.cos(a)*v,y=cy+(float)Math.sin(a)*v;if(k==0)ring.moveTo(x,y);else ring.lineTo(x,y);}ring.close();
     paint.setColor(color);paint.setAlpha(Math.round((1-spread)*(55+110*energy)*strength));c.drawPath(ring,paint);
   }
   paint.setStyle(Paint.Style.FILL);paint.setColor(0xa0131722);c.drawCircle(cx,cy,host.dp(26),paint);
   paint.setColor(Color.WHITE);paint.setAlpha(235);if(loading){paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(host.dp(2));float q=host.dp(10);c.drawArc(cx-q,cy-q,cx+q,cy+q,phase*360*4,260,false,paint);paint.setStyle(Paint.Style.FILL);}else if(running){c.drawRoundRect(cx-host.dp(8),cy-host.dp(10),cx-host.dp(3),cy+host.dp(10),2,2,paint);c.drawRoundRect(cx+host.dp(3),cy-host.dp(10),cx+host.dp(8),cy+host.dp(10),2,2,paint);}else{ring.reset();ring.moveTo(cx-host.dp(6),cy-host.dp(11));ring.lineTo(cx+host.dp(11),cy);ring.lineTo(cx-host.dp(6),cy+host.dp(11));ring.close();c.drawPath(ring,paint);}
   paint.setAlpha(255);if(host.motion&&isShown()&&hasWindowFocus())postInvalidateDelayed(32);
 }
 @Override protected void onDetachedFromWindow(){if(transition!=null)transition.cancel();if(pulse!=null)pulse.cancel();super.onDetachedFromWindow();}
}
