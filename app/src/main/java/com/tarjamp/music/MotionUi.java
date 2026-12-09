package com.tarjamp.music;
import android.animation.ValueAnimator;
/** System accessibility setting and duration math only; animations live in ComposeMotion. */
final class MotionUi {
 static boolean systemEnabled(){return ValueAnimator.areAnimatorsEnabled();}
 static int duration(int base,float factor,int min,int max){return Math.max(min,Math.min(max,Math.round(base*factor)));}
}
