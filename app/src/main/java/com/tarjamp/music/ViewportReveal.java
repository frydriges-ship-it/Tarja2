package com.tarjamp.music;
/** Scroll-position driven reveal: no per-row animator, no restart on recycle. */
public final class ViewportReveal {
    private ViewportReveal(){}
    public static float fraction(float top,float bottom,float viewport,float band){
        if(viewport<=0||bottom<=top)return 0;
        float visible=Math.max(0,Math.min(viewport,bottom)-Math.max(0,top));
        float t=Math.max(0,Math.min(1,visible/Math.max(1,Math.min(band,bottom-top))));
        return t*t*(3-2*t);
    }
    public static float edgeFraction(float center,float top,float bottom,float band){if(bottom<=top)return 0;float t=Math.max(0,Math.min(1,Math.min(center-top,bottom-center)/Math.max(1,band)));return t*t*(3-2*t);}
    public static float approach(float current,float target,float dt){float next=current+(target-current)*(1f-(float)Math.exp(-Math.max(1,Math.min(42,dt))/45f));return Math.abs(target-next)<.008f?target:next;}
    public static float offset(float fraction){
        float f=Math.max(0,Math.min(1,fraction));
        return (1-f)*(1-f)*(float)Math.cos(f*Math.PI*1.20);
    }
}
