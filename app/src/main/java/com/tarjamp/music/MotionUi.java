package com.tarjamp.music;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.PathInterpolator;
final class MotionUi {
 static final PathInterpolator EASE=new PathInterpolator(.22f,.62f,.25f,1f);
 static boolean systemEnabled(){return android.os.Build.VERSION.SDK_INT<26||ValueAnimator.areAnimatorsEnabled();}
 static int duration(int base,float factor,int min,int max){return Math.max(min,Math.min(max,Math.round(base*factor)));}
 static void enter(View v,float x,float y,float alpha,int duration,int delay){if(v==null)return;v.animate().cancel();v.setTranslationX(x);v.setTranslationY(y);v.setAlpha(alpha);v.animate().translationX(0).translationY(0).alpha(1).setStartDelay(delay).setDuration(duration).setInterpolator(EASE).start();}
 static void resetTransform(View v,int duration){if(v==null)return;v.animate().cancel();v.animate().translationX(0).translationY(0).scaleX(1).scaleY(1).alpha(1).setStartDelay(0).setDuration(duration).setInterpolator(EASE).start();}
 static void reset(View v,int duration){if(v==null)return;v.animate().cancel();v.animate().translationX(0).translationY(0).alpha(1).setStartDelay(0).setDuration(duration).setInterpolator(EASE).start();}
}