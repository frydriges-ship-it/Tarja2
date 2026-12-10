package com.tarjamp.music;
public final class MuseMotionCurveTest {
 public static void main(String[] args){
  for(float from:new float[]{0,.12f,.4f,.72f,1})for(float to:new float[]{0,1})for(float v:new float[]{-4,-1,0,1,4}){
   int d=MuseMotionCurve.duration(from,to,v);float prev=from;
   for(int i=0;i<=120;i++){float p=MuseMotionCurve.settle(from,to,v,d,i/120f);
    if(p<0||p>1||Float.isNaN(p)||to>from&&p+.00001f<prev||to<from&&p-.00001f>prev)throw new AssertionError("progress discontinuity");prev=p;}
   if(Math.abs(prev-to)>.00001f)throw new AssertionError("endpoint");
  }
  if(Math.abs(MuseMotionCurve.resume(.62f,-80,400)-.42f)>.00001f||MuseMotionCurve.resume(.62f,0,400)!=.62f)throw new AssertionError("resume jump");
  if(MuseMotionCurve.pinch(5)>1.4f||MuseMotionCurve.pinch(.2f)<.74f)throw new AssertionError("pinch bounds");
  System.out.println("MuseMotionCurve: monotonic completion, reverse, resume and pinch OK");
 }
}
