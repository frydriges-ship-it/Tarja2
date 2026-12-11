package com.tarjamp.music
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.view.View
import android.view.animation.LinearInterpolator
import android.view.animation.PathInterpolator
import java.util.WeakHashMap
import java.util.function.Consumer
import kotlin.math.abs
import kotlin.math.exp

/** Single native animation clock, tied to the Android frame scheduler. */
object NativeMotion {
    class Handle internal constructor(private val animator:ValueAnimator){fun cancel(){animator.cancel()}}
    private val easing=PathInterpolator(.2f,0f,.12f,1f)
    private var gestureDuration=300;private var gestureSpring=65
    @JvmStatic fun configureGesture(duration:Int,spring:Int){gestureDuration=duration.coerceIn(120,600);gestureSpring=spring.coerceIn(0,100)}
    private val views=WeakHashMap<View,Handle>()
    private fun run(duration:Int,curve:(Float)->Float,update:Consumer<Float>,done:Runnable?):Handle{
        val a=ValueAnimator.ofFloat(0f,1f)
        a.duration=duration.coerceAtLeast(1).toLong();a.interpolator=LinearInterpolator()
        var cancelled=false
        a.addUpdateListener{update.accept(curve(it.animatedValue as Float))}
        a.addListener(object:AnimatorListenerAdapter(){
            override fun onAnimationCancel(animation:Animator){cancelled=true}
            override fun onAnimationEnd(animation:Animator){if(!cancelled)done?.run()}
        })
        val h=Handle(a);a.start();return h
    }
    @JvmStatic fun linearFloat(from:Float,to:Float,duration:Int,update:Consumer<Float>,done:Runnable?):Handle =
        run(duration,{p->from+(to-from)*p},update,done)
    @JvmStatic fun tweenFloat(from:Float,to:Float,duration:Int,update:Consumer<Float>,done:Runnable?):Handle =
        run(duration,{p->from+(to-from)*easing.getInterpolation(p)},update,done)
    @JvmStatic fun springFloat(from:Float,to:Float,velocity:Float,update:Consumer<Float>,done:Runnable?):Handle{
        val duration=(270+abs(to-from)*70).toInt();val speed=velocity.coerceIn(-4f,4f)
        return run(duration,{p->if(p>=1f)to else {val t=p*duration/1000f;val d=from-to;(to+(d+(speed+20f*d)*t)*exp(-20f*t)).coerceIn(0f,1f)}},update,done)
    }
    @JvmStatic fun settleGesture(from:Float,to:Float,velocity:Float,update:Consumer<Float>,done:Runnable?):Handle{
        val spring=gestureSpring
        val speed=velocity.takeIf { it.isFinite() }?.coerceIn(-12f,12f) ?: 0f
        val duration=MuseMotionCurve.tunedDuration(from,to,speed,gestureDuration)
        return run(duration,{p->MuseMotionCurve.tunedSettle(from,to,speed,duration,p,spring)},update,done)
    }
    @JvmStatic fun cancelView(view:View){views.remove(view)?.cancel()}
    @JvmStatic fun transform(view:View,x:Float,y:Float,alpha:Float,scale:Float,duration:Int,done:Runnable?){
        cancelView(view);val sx=view.translationX;val sy=view.translationY;val sa=view.alpha;val ss=view.scaleX
        val h=tweenFloat(0f,1f,duration,Consumer{p->if(view.isAttachedToWindow){view.translationX=sx+(x-sx)*p;view.translationY=sy+(y-sy)*p;view.alpha=sa+(alpha-sa)*p;view.scaleX=ss+(scale-ss)*p;view.scaleY=view.scaleX}},Runnable{views.remove(view);if(view.isAttachedToWindow)done?.run()})
        views[view]=h
    }
}
