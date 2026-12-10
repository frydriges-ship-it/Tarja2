package com.tarjamp.music;
public final class SeekDesignTest {
 public static void main(String[] args){
  java.util.Set<Integer> seen=new java.util.HashSet<>();
  for(int s=0;s<SeekDesign.NAMES.length;s++){if(!seen.add(SeekDesign.renderer(s)))throw new AssertionError("duplicate shape");for(int b=0;b<3;b++)if(SeekDesign.clamp(b,2)!=b)throw new AssertionError();}
  if(SeekDesign.legacyStyle(5,true)!=5||SeekDesign.legacyBehavior(5,true)!=1||SeekDesign.legacyStyle(5,false)!=3)throw new AssertionError("migration");
  for(float p:new float[]{0,.25f,.5f,.95f,1}){float w=SeekDesign.window(45,240000),s=SeekDesign.start(p,w),v=SeekDesign.local(p,s,w);if(s<0||s+w>1.00001f||v<0||v>1||Math.abs((s+v*w)-p)>.0001f)throw new AssertionError("window");}
  System.out.println("SeekDesign: all 27 combinations and window/migration checks passed");
 }
}
