package com.tarjamp.music;
import android.graphics.*;
import android.os.Build;
/** Procedural shader, with fixed uniforms and no imported executable code. */
final class MuseShader {
 private final Paint p=new Paint(3);
 private final Object shader;
 private final RectF rect=new RectF();
 MuseShader(){Object s=null;if(Build.VERSION.SDK_INT>=33)try{s=Api33.create();}catch(Throwable ignored){}shader=s;}
 void draw(Canvas c,float w,float h,float t,float bass,float mid,float high,MusePreset preset,boolean tunnel){if(shader!=null&&Build.VERSION.SDK_INT>=33&&c.isHardwareAccelerated()){try{Api33.draw(shader,p,c,w,h,t,bass,mid,high,preset,tunnel);return;}catch(Throwable ignored){}}
  c.drawColor(0xff080910);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2+3*bass);float radius=Math.min(w,h)*.47f;int color=Color.rgb((int)(255*preset.red),(int)(255*preset.green),(int)(255*preset.blue));for(int i=0;i<18;i++){float q=(i+1)/18f,r=radius*q*(1+.12f*bass),a=t*.45f+i*.21f;rect.set(w*.5f-r,h*.5f-r,w*.5f+r,h*.5f+r);p.setColor(color);p.setAlpha((int)(40+180*q*preset.alpha));c.drawArc(rect,(float)Math.toDegrees(a),210+50*mid,false,p);}p.setStyle(Paint.Style.FILL);p.setAlpha(255);
 }
 @android.annotation.TargetApi(33) static final class Api33{
  static final String CODE="uniform float2 resolution; uniform float time; uniform float3 bands; uniform float4 tint; uniform float4 params; half4 main(float2 xy){float2 p=(xy-resolution*0.5)/max(1.0,min(resolution.x,resolution.y)); p*=params.x; float r=length(p); float a=atan(p.y,p.x)+time*params.y; float z=sin(a*5.0+time*0.8+r*10.0+bands.x*2.0); float rip=sin(r*(18.0+params.z*8.0)-time*1.7+z*0.8); float shape=params.w>0.5?sin(11.0/(r+0.18)+time*1.8+a*3.0):sin(p.x*11.0+z*3.0+time)*cos(p.y*11.0-rip*2.0); float glow=pow(max(0.0,0.5+0.5*shape),4.0); float3 col=tint.rgb*(0.10+glow*(0.55+bands.x*0.55))+float3(0.08,0.12,0.20)*(0.5+0.5*rip)*(0.7+bands.y); return half4(half3(clamp(col*tint.a,0.0,1.0)),1.0);}";
  static Object create(){return new RuntimeShader(CODE);}
  static void draw(Object obj,Paint p,Canvas c,float w,float h,float t,float bass,float mid,float high,MusePreset x,boolean tunnel){RuntimeShader s=(RuntimeShader)obj;s.setFloatUniform("resolution",w,h);s.setFloatUniform("time",t);s.setFloatUniform("bands",bass,mid,high);s.setFloatUniform("tint",x.red,x.green,x.blue,x.alpha);s.setFloatUniform("params",x.zoom*x.scale,x.rotation,x.warp,tunnel?1:0);p.setColor(Color.WHITE);p.setStyle(Paint.Style.FILL);p.setShader(s);c.drawRect(0,0,w,h,p);p.setShader(null);}
 }
}
