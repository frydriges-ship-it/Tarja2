package com.tarjamp.music;

final class FadeCurve {
    static float in(float fraction) {
        float t = Math.max(0, Math.min(1, fraction));
        return (float)Math.sin(t*t*(3-2*t)*Math.PI/2);
    }
    static float out(float fraction) { return in(1-fraction); }
    static int window(int ms,int duration,float speed) {
        return Math.min(Math.max(0,duration/2),Math.round(ms*speed));
    }
}
