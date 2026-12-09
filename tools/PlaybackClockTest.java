package com.tarjamp.music;
public final class PlaybackClockTest{
 static void near(double a,double b){if(Math.abs(a-b)>1)throw new AssertionError(a+" != "+b);}
 public static void main(String[] args){PlaybackClock c=new PlaybackClock();c.update(1,1000,10000,true,1,100,true);near(c.value(150),1050);near(c.value(900),1800);c.update(1,1050,10000,false,1,150,false);near(c.value(300),1050);c.update(2,0,20000,false,1,400,false);near(c.value(600),0);c.update(2,19000,20000,true,2,700,true);near(c.value(750),19100);c.update(2,19990,20000,true,2,1000,true);near(c.value(1100),20000);c.update(2,4000,20000,true,1,1200,true);near(c.value(1250),4050);System.out.println("Playback clock: seek, pause, track switch, rate and end tests passed");}
}