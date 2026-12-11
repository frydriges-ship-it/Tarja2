package com.tarjamp.music;
public final class ExperienceModelTest{
 public static void main(String[] args){for(String k:HapticShape.KINDS)for(int profile=0;profile<3;profile++)for(int strength:new int[]{0,1,35,75,100})for(int sharp:new int[]{0,65,100}){HapticShape.Pattern p=HapticShape.make(HapticShape.defaultMode(k,profile),strength,24,sharp);if(strength==0){if(p!=null)throw new AssertionError();continue;}if(p==null||p.times.length!=p.amplitudes.length)throw new AssertionError();for(int i=0;i<p.times.length;i++)if(p.times[i]<0||p.amplitudes[i]<0||p.amplitudes[i]>255)throw new AssertionError();}
 for(int spring:new int[]{0,65,100})for(int duration:new int[]{120,300,600}){float last=-1;int ms=MuseMotionCurve.tunedDuration(0,1,1,duration);for(int i=0;i<=100;i++){float v=MuseMotionCurve.tunedSettle(0,1,1,ms,i/100f,spring);if(v<last-0.00001f||v<0||v>1.00001f)throw new AssertionError("curve");last=v;}if(Math.abs(last-1)>0.00001f)throw new AssertionError();}
 System.out.println("Experience pulse bounds and gesture curves verified");}
}
