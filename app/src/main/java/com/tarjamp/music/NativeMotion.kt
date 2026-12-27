package com.tarjamp.music
import android.animation.ValueAnimator
import android.view.View
import android.view.Choreographer
import android.os.Looper
import android.os.Handler
import android.view.animation.PathInterpolator
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import androidx.dynamicanimation.animation.FloatValueHolder
import java.util.WeakHashMap
import java.util.function.Consumer
import kotlin.math.abs
import kotlin.math.exp

/** Single native animation clock, tied to the Android frame scheduler. */
object NativeMotion {
    class Handle internal constructor(private val stop:()->Unit){fun cancel(){stop()}}
    private val easing=PathInterpolator(.24f,.08f,.18f,1f)
    private var gestureDuration=300;private var gestureSpring=65
    @JvmStatic fun configureGesture(duration:Int,spring:Int){gestureDuration=duration.coerceIn(120,600);gestureSpring=spring.coerceIn(0,100)}
    private val views=WeakHashMap<View,Handle>()
    // All tracks share one vsync timestamp. No individual ValueAnimator, timers,
    // or secondary interpolation. A cancelled track never runs its completion.
    private class FrameTrack(val durationNs:Long,val curve:(Float)->Float,val update:Consumer<Float>,val done:Runnable?){
        var startNs=Long.MIN_VALUE
        var cancelled=false
    }
    private val tracks=LinkedHashSet<FrameTrack>()
    private val main=Handler(Looper.getMainLooper())
    private var framePosted=false
    private val driver=Choreographer.FrameCallback{time->advance(time)}
    private fun schedule(){
        if(!framePosted&&tracks.isNotEmpty()){
            framePosted=true
            Choreographer.getInstance().postFrameCallback(driver)
        }
    }
    private fun advance(time:Long){
        framePosted=false
        // Completion can start or cancel other tracks; snapshot avoids invalidation.
        val frame=tracks.toTypedArray()
        for(track in frame){
            if(track.cancelled||!tracks.contains(track))continue
            if(track.startNs==Long.MIN_VALUE)track.startNs=time
            val progress=if(track.durationNs<=0)1f else ((time-track.startNs).coerceAtLeast(0L).toDouble()/track.durationNs).coerceIn(0.0,1.0).toFloat()
            track.update.accept(track.curve(progress))
            if(progress>=1f&&!track.cancelled&&tracks.remove(track))track.done?.run()
        }
        schedule()
    }
    private fun run(duration:Int,curve:(Float)->Float,update:Consumer<Float>,done:Runnable?):Handle{
        val scale=if(!ValueAnimator.areAnimatorsEnabled())0f else if(android.os.Build.VERSION.SDK_INT>=33)ValueAnimator.getDurationScale() else 1f
        val track=FrameTrack((duration.coerceAtLeast(1)*scale*1_000_000.0).toLong(),curve,update,done)
        val add=Runnable{if(!track.cancelled){tracks.add(track);schedule()}}
        if(Looper.myLooper()==Looper.getMainLooper())add.run() else main.post(add)
        return Handle{
            val cancel=Runnable{track.cancelled=true;tracks.remove(track);if(tracks.isEmpty()&&framePosted){Choreographer.getInstance().removeFrameCallback(driver);framePosted=false}}
            if(Looper.myLooper()==Looper.getMainLooper())cancel.run() else main.post(cancel)
        }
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
        val start=from.coerceIn(0f,1f);val end=to.coerceIn(0f,1f)
        if(!ValueAnimator.areAnimatorsEnabled()||abs(end-start)<.001f)return run(1,{end},update,done)
        val holder=FloatValueHolder(start)
        val speed=velocity.takeIf{it.isFinite()}?.coerceIn(-7f,7f)?:0f
        val omega=4.8f/(gestureDuration.coerceIn(200,550)/1000f)
        val anim=SpringAnimation(holder)
        anim.spring=SpringForce(end).setStiffness(omega*omega).setDampingRatio(.90f+(.1f*(100-gestureSpring)/100f))
        anim.setStartValue(start).setStartVelocity(speed).setMinValue(0f).setMaxValue(1f).setMinimumVisibleChange(.001f)
        var cancelled=false
        anim.addUpdateListener{_,value,_->if(!cancelled)update.accept(value.coerceIn(0f,1f))}
        anim.addEndListener{_,wasCancelled,_,_->if(!cancelled&&!wasCancelled){update.accept(end);done?.run()}}
        val begin=Runnable{if(!cancelled)anim.start()}
        if(Looper.myLooper()==Looper.getMainLooper())begin.run()else main.post(begin)
        return Handle{val stop=Runnable{cancelled=true;anim.cancel()};if(Looper.myLooper()==Looper.getMainLooper())stop.run()else main.post(stop)}
    }
    @JvmStatic fun cancelView(view:View){views.remove(view)?.cancel()}
    // Keep the chrome outside this pair. Progress is linear under the finger,
    // already eased during automatic playback; both end poses are exact.
    @JvmStatic fun dissolve(old:View,current:View,progress:Float,back:Boolean,amount:Float){
        val p=progress.coerceIn(0f,1f)
        // Keep the text at actual measured size. Fade only the upper surface,
        // otherwise two translucent views produce a dark flash midway.
        old.scaleX=1f;old.scaleY=1f;current.scaleX=1f;current.scaleY=1f
        val direction=if(back)1f else -1f
        val distance=old.width*amount.coerceIn(0f,.16f)
        old.translationX=direction*distance*p
        current.translationX=-direction*distance*(1f-p)
        if(above(current,old)){old.alpha=1f;current.alpha=p}
        else {old.alpha=1f-p;current.alpha=1f}
    }
    private fun above(a:View,b:View):Boolean {
        fun depth(v:View):Int {var current=v;var d=0;while(current.parent is View){current=current.parent as View;d++};return d}
        var first=a;var second=b
        var ad=depth(first);var bd=depth(second)
        while(ad>bd){first=first.parent as View;ad--}
        while(bd>ad){second=second.parent as View;bd--}
        while(first.parent!==second.parent){
            first=first.parent as? View?:return true
            second=second.parent as? View?:return true
        }
        if(first===second)return true
        val parent=first.parent as? android.view.ViewGroup?:return true
        if(first.parent!==second.parent)return true
        return if(first.z!=second.z)first.z>second.z else parent.indexOfChild(first)>parent.indexOfChild(second)
    }

    /** Local button feedback, independent from icon/content animations. */
    @JvmStatic fun pressScale(view:View,target:Float,release:Boolean){
        cancelView(view)
        val start=view.scaleX
        val h=run(if(release)320 else 110,{p->
            if(p>=1f)target else if(!release)start+(target-start)*easing.getInterpolation(p)
            else {val t=p*.32f;target+(start-target)*exp(-17f*t)*(kotlin.math.cos(21f*t)+.81f*kotlin.math.sin(21f*t))}
        },Consumer{v->if(view.isAttachedToWindow){view.scaleX=v;view.scaleY=v}},Runnable{views.remove(view)})
        views[view]=h
    }
    @JvmStatic fun transformDepth(view:View,x:Float,y:Float,alpha:Float,scale:Float,rotation:Float,z:Float,duration:Int){
        cancelView(view)
        val sx=view.translationX;val sy=view.translationY;val sa=view.alpha;val ss=view.scaleX;val sr=view.rotationY;val sz=view.translationZ
        val h=tweenFloat(0f,1f,duration,Consumer{p->if(view.isAttachedToWindow){
            view.translationX=sx+(x-sx)*p;view.translationY=sy+(y-sy)*p;view.alpha=sa+(alpha-sa)*p
            view.scaleX=ss+(scale-ss)*p;view.scaleY=view.scaleX;view.rotationY=sr+(rotation-sr)*p;view.translationZ=sz+(z-sz)*p
        }},Runnable{views.remove(view)})
        views[view]=h
    }
    @JvmStatic fun transform(view:View,x:Float,y:Float,alpha:Float,scale:Float,duration:Int,done:Runnable?){
        cancelView(view);val sx=view.translationX;val sy=view.translationY;val sa=view.alpha;val ss=view.scaleX
        val h=tweenFloat(0f,1f,duration,Consumer{p->if(view.isAttachedToWindow){view.translationX=sx+(x-sx)*p;view.translationY=sy+(y-sy)*p;view.alpha=sa+(alpha-sa)*p;view.scaleX=ss+(scale-ss)*p;view.scaleY=view.scaleX}},Runnable{views.remove(view);if(view.isAttachedToWindow)done?.run()})
        views[view]=h
    }
}
