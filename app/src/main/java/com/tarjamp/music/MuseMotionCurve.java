package com.tarjamp.music;
/** Pure progress functions: no UI objects, no secondary timing or overshoot. */
public final class MuseMotionCurve {
 public static float clamp(float x){return Math.max(0,Math.min(1,x));}
 public static float smooth(float x){float p=clamp(x);return p*p*(3-2*p);}
 public static int duration(float from,float to,float velocity){float d=Math.abs(to-from);if(d<.005f)return 1;float toward=velocity*Math.signum(to-from);return Math.max(85,Math.min(260,(int)(d/(Math.max(0,toward)+2.5f)*1000)));}
 public static float settle(float from,float to,float velocity,int duration,float t){if(t<=0)return from;if(t>=1)return to;float d=to-from,dist=Math.abs(d);if(dist<.00001f)return to;float slope=Math.max(0,Math.min(3,velocity*Math.signum(d)*duration/1000f/dist));float p=clamp(t),q=p*p,r=q*p;return from+d*clamp(3*q-2*r+slope*(r-2*q+p));}
 public static int tunedDuration(float from,float to,float velocity,int nominal){return Math.max(1,Math.round(duration(from,to,velocity)*Math.max(120,Math.min(600,nominal))/300f));}
 public static float tunedSettle(float from,float to,float velocity,int duration,float t,int spring){float p=clamp(t),weight=Math.max(0,Math.min(100,spring))/100f*.55f;float eased=1-(1-p)*(1-p)*(1-p);return settle(from,to,velocity,duration,p)*(1-weight)+(from+(to-from)*eased)*weight;}
 public static float resume(float base,float delta,float span){return clamp(base+delta/Math.max(1,span));}
 public static float visible(float from,float to,float p){return from+(to-from)*clamp(p);}
 public static float pinch(float factor){return Math.max(.74f,Math.min(1.40f,factor));}
}
