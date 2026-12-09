package com.tarjamp.music;
final class PlaybackClock{
 private long id=Long.MIN_VALUE,at;private int duration;private double position;private float speed=1;private boolean playing;
 void update(long track,int sample,int length,boolean active,float rate,long now,boolean snap){double old=value(now);boolean reset=snap||track!=id||length!=duration||active!=playing||Math.abs(old-sample)>240;id=track;duration=Math.max(0,length);speed=Math.max(.1f,rate);playing=active;at=now;position=clamp(reset||!active?sample:Math.max(old-18,old+(sample-old)*.38));}
 private double clamp(double p){return Math.max(0,Math.min(duration,p));}
 double value(long now){return clamp(position+(playing?Math.max(0,Math.min(2000,now-at))*speed:0));}
 float fraction(long now){return duration<=0?0:(float)(value(now)/duration);}
}