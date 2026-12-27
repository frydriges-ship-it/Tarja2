package com.tarjamp.music;

/** Single-axis ownership: slop prevents jitter, direction is sticky for a pointer stream. */
public final class GestureIntent {
    public static final int NONE=0,HORIZONTAL=1,VERTICAL=2;
    private int axis=NONE;
    public void reset(){axis=NONE;}
    public int axis(){return axis;}
    public int update(float dx,float dy,float slop){
        if(axis!=NONE)return axis;
        float x=Math.abs(dx),y=Math.abs(dy);
        if(Math.max(x,y)<Math.max(1,slop))return NONE;
        // Ambiguous diagonal input waits briefly, then uses the dominant axis.
        if(x>y*1.17f)axis=HORIZONTAL;
        else if(y>x*1.17f)axis=VERTICAL;
        else if(Math.max(x,y)>slop*2.35f)axis=x>y?HORIZONTAL:VERTICAL;
        return axis;
    }
    public static float smoothRange(float value,float low,float high){
        float t=Math.max(0f,Math.min(1f,(value-low)/(high-low)));return t*t*(3-2*t);
    }
    /** Predict a free resting position. Only the small edge zones latch. */
    public static float projectReveal(float reveal,float velocity,float edge){
        float v=Float.isFinite(velocity)?Math.max(-7f,Math.min(7f,velocity)):0f;
        float p=Math.max(0f,Math.min(1f,reveal+v*.19f));
        float e=Math.max(.025f,Math.min(.10f,edge));
        return p<=e?0f:p>=1f-e?1f:p;
    }
    public static boolean collapse(float reveal,float velocity,float initial,float fast){
        if(Math.abs(velocity)>=fast)return velocity<0;
        return reveal<(initial>.5f?.62f:.38f);
    }
    public static int page(float progress,float velocity,float threshold){
        if(Math.abs(velocity)>=threshold)return velocity<0?1:-1;
        return progress<-.22f?1:progress>.22f?-1:0;
    }
}
