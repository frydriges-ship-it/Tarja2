package com.tarjamp.music

import android.graphics.*
import android.graphics.drawable.Drawable
import android.widget.FrameLayout
import kotlin.math.max
import kotlin.math.min

/** A single artwork sprite. Timing is supplied exclusively by the live native
 * library transition. No screenshots, no new window, no second list. */
class LibraryCoverMotion @JvmOverloads constructor(
    private val host:FrameLayout,
    private val bitmap:Bitmap,
    from:RectF,
    to:RectF,
    private val startRadius:Float,
    private val endRadius:Float,
    private val reverse:Boolean,
    private val sourceCrop:Float=if(reverse)0f else .5f,
    private val targetCrop:Float=if(reverse).5f else 0f
) {
    private val start=RectF(from)
    private val end=RectF(to)
    private val rect=RectF()
    private val shader=BitmapShader(bitmap,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP)
    private val matrix=Matrix()
    private val shade=Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadeMatrix=Matrix()
    private val gradient=LinearGradient(0f,0f,0f,1f,intArrayOf(0x80000000.toInt(),0x42000000,0x68000000,0xBC000000.toInt()),null,Shader.TileMode.CLAMP)
    private var showing=true
    private var opacity=1f
    private val path=Path()
    private val radii=FloatArray(8)
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.shader=this@LibraryCoverMotion.shader }
    private var fraction=0f
    private var offsetX=0f
    private fun mix(a:Float,b:Float,t:Float)=a+(b-a)*t
    private val layer=object:Drawable(){
        override fun draw(canvas:Canvas){
            if(!showing)return
            val p=fraction
            rect.set(mix(start.left,end.left,p),mix(start.top,end.top,p),mix(start.right,end.right,p),mix(start.bottom,end.bottom,p))
            rect.offset(offsetX,0f)
            if(rect.width()<=0||rect.height()<=0)return
            val scale=max(rect.width()/bitmap.width,rect.height()/bitmap.height)
            val h=bitmap.height*scale
            val top=rect.top+(rect.height()-h)*mix(sourceCrop,targetCrop,p)
            matrix.setScale(scale,scale);matrix.postTranslate(rect.centerX()-bitmap.width*scale*.5f,top);shader.setLocalMatrix(matrix)
            val r=min(min(rect.width(),rect.height())*.5f,mix(startRadius,endRadius,p))
            // Never fade the shared bitmap into a second differently-sized
            // bitmap. Both endpoints remain masked until the atomic handoff.
            paint.alpha=(opacity*255).toInt()
            val topRadius=min(r,mix(if(sourceCrop==0f)0f else startRadius,if(targetCrop==0f)0f else endRadius,p))
            for(i in 0..3)radii[i]=topRadius
            for(i in 4..7)radii[i]=r
            path.reset();path.addRoundRect(rect,radii,Path.Direction.CW)
            canvas.drawPath(path,paint)
            val d=if(reverse)1f-p else p
            val dark=if(sourceCrop==0f||targetCrop==0f){val v=((d-.48f)/.52f).coerceIn(0f,1f);v*v*(3f-2f*v)}else 0f
            shadeMatrix.setScale(1f,rect.height());shadeMatrix.postTranslate(0f,rect.top)
            gradient.setLocalMatrix(shadeMatrix)
            shade.shader=gradient
            shade.alpha=(dark*opacity*255).toInt()
            canvas.drawPath(path,shade)
        }
        override fun setAlpha(alpha:Int){paint.alpha=alpha}
        override fun setColorFilter(filter:ColorFilter?){paint.colorFilter=filter}
        @Deprecated("Deprecated in Java") override fun getOpacity()=PixelFormat.TRANSLUCENT
    }
    init { layer.setBounds(0,0,host.width,host.height);host.overlay.add(layer) }
    @JvmOverloads fun frame(p:Float,dx:Float=0f){fraction=p.coerceIn(0f,1f);offsetX=dx;layer.invalidateSelf()}
    fun opacity(value:Float){opacity=value.coerceIn(0f,1f);layer.invalidateSelf()}
    fun show(value:Boolean){if(showing!=value){showing=value;layer.invalidateSelf()}}
    fun close(){host.overlay.remove(layer)}
}
