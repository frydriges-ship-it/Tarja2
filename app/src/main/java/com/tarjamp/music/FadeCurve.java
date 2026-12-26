package com.tarjamp.music;

final class FadeCurve {
    static float in(float fraction) {
        float t = Math.max(0, Math.min(1, fraction));
        return (float)Math.sin(t*t*(3-2*t)*Math.PI/2);
    }
    static float out(float fraction) { return in(1-fraction); }
    static float incoming(float position,int mode){
        float t=Math.max(0,Math.min(1,position));
        if(mode==1)return (float)Math.sin(t*Math.PI*.5);
        if(mode==2)return t;
        return in(t);
    }
    static int window(int ms,int duration,float speed) {
        if(ms<=0||duration<=0||!Float.isFinite(speed)||speed<=0)return 0;
        return Math.min(Math.max(0,duration/2),Math.round(ms*speed));
    }
    /** Preserve each endpoint's ReplayGain; gently budget overlapping peaks. */
    static float overlapHeadroom(float outgoing,float incoming,float gainA,float gainB){
        float peak=Math.max(1.15f,Math.max(gainA,gainB));
        float sum=Math.max(0,outgoing)+Math.max(0,incoming);
        return sum<=peak?1f:peak/sum;
    }
}
