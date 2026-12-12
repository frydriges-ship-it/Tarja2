package com.tarjamp.music;
import android.graphics.*;
/** A single continuous polar light field. Bass stretches its outer isocontours into
 * flame tongues; the same field smoothly contracts. No flame sprites or image assets. */
final class OrbFlame {
 static final int SAMPLES=64,LAYERS=8;
 RadialGradient radial;int radialColor;final Paint smoothPaint=new Paint(3);Object gpu;boolean gpuFailed;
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
   outer=Math.max(radius,Math.min(limit,outer));
   boolean rendered=false;
   if(android.os.Build.VERSION.SDK_INT>=33&&c.isHardwareAccelerated()&&!gpuFailed){try{if(gpu==null)gpu=new Gpu();((Gpu)gpu).draw(c,x,y,radius,outer,limit,opacity,color,extent,clock);rendered=true;}catch(RuntimeException|LinkageError ex){gpuFailed=true;}}
   if(!rendered&&extent<.015f){int rgb=color&0xffffff;if(radial==null||radialColor!=rgb){radialColor=rgb;radial=new RadialGradient(0,0,1,new int[]{0x00ffffff&rgb,0xb0000000|rgb,0xe0000000|rgb,0x50000000|rgb,rgb},new float[]{0,.44f,.60f,.80f,1},Shader.TileMode.CLAMP);smoothPaint.setShader(radial);}int save=c.save();c.translate(x,y);c.scale(outer,outer);smoothPaint.setAlpha(Math.round(255*opacity));c.drawCircle(0,0,1,smoothPaint);c.restoreToCount(save);rendered=true;}
   if(!rendered)for(int i=0;i<SAMPLES;i++){double a=i*Math.PI*2/SAMPLES;shape[i]=lobe(a,clock);}
   outer=Math.max(radius,Math.min(limit,outer));
   float width=Math.max(1,outer-radius);
   // All layers share a continuous contour. Longer outer lobes fade into transparent air.
   if(!rendered)for(int layer=0;layer<LAYERS;layer++){
     float u=1f-layer/(float)(LAYERS-1),stretch=extent*radius*.85f*u*u;
     float r=radius+width*u;contour.reset();
     for(int i=0;i<SAMPLES;i++){float rr=Math.min(limit,r+stretch*shape[i]);float px=x+cos[i]*rr,py=y+sin[i]*rr;if(i==0)contour.moveTo(px,py);else contour.lineTo(px,py);}
     contour.close();float warmth=extent*(.24f+.60f*u);
     int warm=mix(0xffffdf93,0xffff5d18,u);p.setColor(mix(color,warm,warmth));
     // Many low-alpha contours produce one soft light field, not separate opaque tongues.
     float density=(.07f+.25f*(1-u))*(.25f+.75f*(1-u*u));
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
 @android.annotation.TargetApi(33) static final class Gpu {
   static final String CODE="uniform float2 center; uniform float radius,outer,limit,opacity,flame,clock; uniform float3 tint;"+
   "half4 main(float2 p){float2 v=p-center;float d=length(v);float a=atan(v.y,v.x+0.00001);"+
   "float l=pow(max(0.0,0.52*sin(5.0*a+clock*0.75)+0.32*sin(9.0*a-clock*1.4)+0.16*sin(13.0*a+clock*1.1)),1.7);"+
   "float edge=min(limit,outer+flame*radius*0.85*l);float u=clamp((d-radius)/max(1.0,edge-radius),0.0,1.0);"+
   "float fall=1.0-smoothstep(0.05,1.0,u);float inner=smoothstep(radius*0.58,radius*0.96,d);"+
   "float alpha=opacity*inner*fall;float3 warm=mix(float3(1.0,0.88,0.58),float3(1.0,0.36,0.09),u);"+
   "float3 rgb=mix(tint,warm,flame*(0.24+0.6*u));return half4(half3(rgb*alpha),half(alpha));}";
   final RuntimeShader shader=new RuntimeShader(CODE);final Paint paint=new Paint(3);
   void draw(Canvas c,float x,float y,float radius,float outer,float limit,float opacity,int color,float flame,float clock){
     shader.setFloatUniform("center",x,y);shader.setFloatUniform("radius",radius);shader.setFloatUniform("outer",outer);shader.setFloatUniform("limit",limit);shader.setFloatUniform("opacity",opacity);shader.setFloatUniform("flame",flame);shader.setFloatUniform("clock",clock);
     shader.setFloatUniform("tint",Color.red(color)/255f,Color.green(color)/255f,Color.blue(color)/255f);paint.setShader(shader);float bound=Math.min(limit,outer+flame*radius*.85f);c.drawRect(x-bound,y-bound,x+bound,y+bound,paint);
   }
 }
}
