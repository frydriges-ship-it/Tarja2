package com.tarjamp.music

import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.platform.AndroidUiDispatcher
import java.util.WeakHashMap
import java.util.function.Consumer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** The single timing engine for Compose and transitional legacy surfaces. */
object ComposeMotion {
    class Handle internal constructor(internal val job: Job) {
        fun cancel() { job.cancel() }
    }
    private val scope = CoroutineScope(SupervisorJob() + AndroidUiDispatcher.Main)
    private val easing = CubicBezierEasing(.2f,0f,.12f,1f)
    private val views = WeakHashMap<View,Handle>()
    @JvmStatic fun tweenFloat(from:Float,to:Float,duration:Int,update:Consumer<Float>,done:Runnable?):Handle {
        val job=scope.launch {
            val a=Animatable(from)
            a.animateTo(to,tween(duration.coerceAtLeast(1),easing=easing)) { update.accept(value) }
            done?.run()
        }
        return Handle(job)
    }
    @JvmStatic fun springFloat(from:Float,to:Float,velocity:Float,update:Consumer<Float>,done:Runnable?):Handle {
        val job=scope.launch {
            val a=Animatable(from)
            a.animateTo(to,spring(dampingRatio=.97f,stiffness=680f,visibilityThreshold=.002f),initialVelocity=velocity.coerceIn(-4f,4f)) { update.accept(value.coerceIn(0f,1f)) }
            done?.run()
        }
        return Handle(job)
    }
    @JvmStatic fun cancelView(view:View) { views.remove(view)?.cancel() }
    @JvmStatic fun transform(view:View,x:Float,y:Float,alpha:Float,scale:Float,duration:Int,done:Runnable?) {
        cancelView(view)
        val sx=view.translationX;val sy=view.translationY;val sa=view.alpha;val ss=view.scaleX
        val handle=tweenFloat(0f,1f,duration,Consumer { p ->
            if(view.isAttachedToWindow) {
                view.translationX=sx+(x-sx)*p;view.translationY=sy+(y-sy)*p
                view.alpha=sa+(alpha-sa)*p;view.scaleX=ss+(scale-ss)*p;view.scaleY=view.scaleX
            }
        },Runnable { views.remove(view);if(view.isAttachedToWindow)done?.run() })
        views[view]=handle
    }
}
