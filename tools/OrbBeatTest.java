package com.tarjamp.music;
final class OrbBeatTest{
 public static void main(String[] args){
  OrbBeat b=new OrbBeat();b.update(1000,.04f,55);b.update(1050,.8f,55);if(b.beatAt!=1050)throw new AssertionError("onset");
  b.update(1100,.04f,55);b.update(1150,.8f,55);if(b.beatAt!=1050)throw new AssertionError("rate limit");
  if(b.glow<0||b.glow>1||b.pulse<0||b.pulse>1)throw new AssertionError("envelope");
  b.update(1600,0,55);if(b.glow!=0||b.pulse!=0)throw new AssertionError("decay");
  b.reset();if(b.beatAt!=0||b.glow!=0||b.level!=0)throw new AssertionError("reset");
  b.update(2000,Float.NaN,55);if(!Float.isFinite(b.level))throw new AssertionError("finite");
  System.out.println("OrbBeat onset, refractory interval, decay and reset passed");
 }
}
