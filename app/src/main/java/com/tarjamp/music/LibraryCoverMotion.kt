package com.tarjamp.music

import android.graphics.*
import android.graphics.drawable.Drawable
import android.widget.FrameLayout
import kotlin.math.max
import kotlin.math.min

/** A single artwork sprite. Timing is supplied exclusively by the live Compose
 * library transition. No screenshots, no new window, no second list. */
class LibraryCoverMotion(
    private val host:FrameLayout,
    private val bitmap:Bitmap,
    from:RectF,
    to:RectF,
    private val startRadius:Float,
    private val endRadius:Float,
    private val reverse:Boolean
) {
    private val start=RectF(from)
    private val end=RectF(to)
    private val rect=RectF()
    private val shader=BitmapShader(bitmap,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP)
    private val matrix=Matrix()
    private val shade=Paint(Paint.ANTI_ALIAS_FLAG)
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.shader=this@LibraryCoverMotion.shader }
    private var fraction=0f
    private fun mix(a:Float,b:Float,t:Float)=a+(b-a)*t
    private val layer=object:Drawable(){
        override fun draw(canvas:Canvas){
            val p=fraction
            rect.set(mix(start.left,end.left,p),mix(start.top,end.top,p),mix(start.right,end.right,p),mix(start.bottom,end.bottom,p))
            if(rect.width()<=0||rect.height()<=0)return
            val scale=max(rect.width()/bitmap.width,rect.height()/bitmap.height)
            val h=bitmap.height*scale
            val top=rect.top+(rect.height()-h)*(if(reverse)p*.5f else (1-p)*.5f)
            matrix.setScale(scale,scale);matrix.postTranslate(rect.centerX()-bitmap.width*scale*.5f,top);shader.setLocalMatrix(matrix)
            val r=min(min(rect.width(),rect.height())*.5f,mix(startRadius,endRadius,p))
            // The final header is already underneath; hand over to it instead
            // of keeping the sprite over its buttons or text.
            val opacity=(if(reverse)(p/.16f).coerceIn(0f,1f) else 1f)*(1f-((p-.68f)/.32f).coerceIn(0f,1f))
            paint.alpha=(255f*opacity).toInt()
            canvas.drawRoundRect(rect,r,r,paint)
            shade.color=Color.BLACK
            shade.alpha=(opacity*(if(reverse)105f*(1f-p) else 105f*p)).toInt()
            canvas.drawRoundRect(rect,r,r,shade)
        }
        override fun setAlpha(alpha:Int){paint.alpha=alpha}
        override fun setColorFilter(filter:ColorFilter?){paint.colorFilter=filter}
        @Deprecated("Deprecated in Java") override fun getOpacity()=PixelFormat.TRANSLUCENT
    }
    init { layer.setBounds(0,0,host.width,host.height);host.overlay.add(layer) }
    fun frame(p:Float){fraction=p.coerceIn(0f,1f);layer.invalidateSelf()}
    fun close(){host.overlay.remove(layer)}
}
