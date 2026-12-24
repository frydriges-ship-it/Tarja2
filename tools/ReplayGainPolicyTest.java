package com.tarjamp.music;
public final class ReplayGainPolicyTest {
    static void near(double a,double b){if(Math.abs(a-b)>.0001)throw new AssertionError(a+" != "+b);}
    public static void main(String[] args){
        ReplayGainPolicy.Tags t=new ReplayGainPolicy.Tags();
        near(ReplayGainPolicy.multiplier(t,false,0,0,true),1);
        t.add("REPLAYGAIN_TRACK_GAIN","+6.0 dB");t.add("REPLAYGAIN_TRACK_PEAK","1.25");
        near(ReplayGainPolicy.multiplier(t,false,0,0,true),.8);
        t.add("REPLAYGAIN_ALBUM_GAIN","-6,0 dB");t.add("REPLAYGAIN_ALBUM_PEAK","0.9");
        near(ReplayGainPolicy.multiplier(t,true,0,0,true),Math.pow(10,-6./20));
        t.add("REPLAYGAIN_ALBUM_GAIN","NaN");near(ReplayGainPolicy.multiplier(t,true,0,0,true),Math.pow(10,-6./20));
        ReplayGainPolicy.Tags no=new ReplayGainPolicy.Tags();near(ReplayGainPolicy.multiplier(no,true,0,-12,true),Math.pow(10,-12./20));
    }
}
