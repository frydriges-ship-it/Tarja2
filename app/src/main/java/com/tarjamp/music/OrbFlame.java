package com.tarjamp.music;
import android.graphics.*;
/** A single continuous polar light field. Bass stretches its outer isocontours into
 * flame tongues; the same field smoothly contracts. No flame sprites or image assets. */
final class OrbFlame {
 static final int SAMPLES=96,LAYERS=24;
 final Paint p=new Paint(3);final Path contour=new Path();
 final float[] cos=new float[SAMPLES],sin=new float[SAMPLES],shape=new float[SAMPLES];
 final float[] sparkAngle=new float[32],sparkSpeed=new float[32],sparkLife=new float[32];
 final java.util.Random random=new java.util.Random(37);long lastBeat;
 OrbFlame(){for(int i=0;i<SAMPLES;i++){double a=i*Math.PI*2/SAMPLES;cos[i]=(float)Math.cos(a);sin[i]=(float)Math.sin(a);}}
 void reset(){lastBeat=0;}
 void spawn(long beat){lastBeat=beat;random.setSeed(beat);for(int i=0;i<sparkAngle.length;i++){sparkAngle[i]=(float)(random.nextDouble()*Math.PI*2);sparkSpeed[i]=.22f+random.nextFloat()*.68f;sparkLife[i]=.30f+random.nextFloat()*.50f;}}
 int mix(int a,int b,float f){f=Math.max(0,Math.min(1,f));return Color.rgb(Math.round(Color.red(a)*(1-f)+Color.red(b)*f),Math.round(Color.green(a)*(1-f)+Color.green(b)*f),Math.round(Color.blue(a)*(1-f)+Color.blue(b)*f));}
 float lobe(double a,float time){float crest=(float)(.52*Math.sin(5*a+time*.75)+.32*Math.sin(9*a-time*1.4)+.16*Math.sin(13*a+time*1.1));return (float)Math.pow(Math.max(0,crest),1.7);}
 void drawField(Canvas c,float x,float y,float radius,float outer,float limit,float opacity,int color,float flame,long now,long beat,int sparks){
   if(radius<=0||opacity<=0)return;
   float clock=(now%60000)/1000f;
   float extent=Math.max(0,Math.min(1,flame));
   for(int i=0;i<SAMPLES;i++){double a=i*Math.PI*2/SAMPLES;shape[i]=lobe(a,clock);}
   outer=Math.max(radius,Math.min(limit,outer));
   float width=Math.max(1,outer-radius);
   // All layers share a continuous contour. Longer outer lobes fade into transparent air.
   for(int layer=0;layer<LAYERS;layer++){
     float u=1f-layer/(float)(LAYERS-1),stretch=extent*radius*.85f*u*u;
     float r=radius+width*u;contour.reset();
     for(int i=0;i<SAMPLES;i++){float rr=Math.min(limit,r+stretch*shape[i]);float px=x+cos[i]*rr,py=y+sin[i]*rr;if(i==0)contour.moveTo(px,py);else contour.lineTo(px,py);}
     contour.close();float warmth=extent*(.24f+.60f*u);
     int warm=mix(0xffffdf93,0xffff5d18,u);p.setColor(mix(color,warm,warmth));
     // Many low-alpha contours produce one soft light field, not separate opaque tongues.
     float density=(.035f+.13f*(1-u))*(.25f+.75f*(1-u*u));
     p.setAlpha(Math.min(255,Math.round(255*opacity*density)));c.drawPath(contour,p);
   }
   if(sparks>0&&beat>0&&extent>.02f&&beat!=lastBeat)spawn(beat);
   if(sparks>0&&lastBeat>0){float age=(now-lastBeat)/1000f;if(age>=0&&age<.8f){
     int count=Math.round(sparkAngle.length*Math.max(0,Math.min(100,sparks))/100f);
     for(int i=0;i<count;i++){float t=age/sparkLife[i];if(t<0||t>=1)continue;float a=sparkAngle[i];float rr=Math.min(limit,radius+width*.62f+radius*(.18f*lobe(a,clock)+sparkSpeed[i]*age*.85f));float px=x+(float)Math.cos(a)*rr,py=y+(float)Math.sin(a)*rr-radius*.12f*t*t;float fade=(1-t)*(1-t)*opacity*OrbBeat.smooth(age/.055f);
       p.setColor(mix(color,i%3==0?0xffffe4a4:0xffff8c37,.76f));p.setAlpha(Math.round(190*fade));float size=Math.max(1,radius*(.007f+.009f*(1-t)));c.drawCircle(px,py,size,p);}
   }}
   p.setAlpha(255);
 }
}
