package com.tarjamp.music

import android.graphics.*
import android.graphics.drawable.Drawable
import android.text.TextPaint
import android.text.TextUtils
import android.widget.FrameLayout
import android.widget.TextView

data class LibraryTitleAnchor(val text:String,val rect:RectF,val baseline:Float,val size:Float,val color:Int,val typeface:Typeface)
data class LibraryRowAnchor(val bitmap:Bitmap?,val art:RectF?,val title:LibraryTitleAnchor?,val radius:Float)

class LibrarySharedTitle(private val host:FrameLayout,private val from:LibraryTitleAnchor,private val to:LibraryTitleAnchor) {
    companion object {
        fun anchor(host:FrameLayout,v:TextView?):LibraryTitleAnchor? {
            if(v==null||v.width<2||v.height<2||v.baseline<0||!v.isShown)return null
            val root=IntArray(2);val pos=IntArray(2);host.getLocationInWindow(root);v.getLocationInWindow(pos)
            val x=(pos[0]-root[0]).toFloat();val y=(pos[1]-root[1]).toFloat()
            val r=RectF(x+v.compoundPaddingLeft,y,x+v.width-v.compoundPaddingRight,y+v.height)
            return LibraryTitleAnchor(v.text.toString(),r,y+v.baseline,v.textSize,v.currentTextColor,v.typeface?:Typeface.DEFAULT)
        }
    }
    private var p=0f
    private var offsetX=0f
    private val paint=TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private fun mix(a:Float,b:Float)=a+(b-a)*p
    private fun channel(a:Int,b:Int)=mix(a.toFloat(),b.toFloat()).toInt().coerceIn(0,255)
    private val drawable=object:Drawable(){
        override fun draw(c:Canvas){
            paint.typeface=if(p<.5f)from.typeface else to.typeface
            paint.textSize=mix(from.size,to.size)
            paint.color=Color.argb(channel(Color.alpha(from.color),Color.alpha(to.color)),channel(Color.red(from.color),Color.red(to.color)),channel(Color.green(from.color),Color.green(to.color)),channel(Color.blue(from.color),Color.blue(to.color)))
            val w=mix(from.rect.width(),to.rect.width()).coerceAtLeast(1f)
            val text=TextUtils.ellipsize(to.text,paint,w,TextUtils.TruncateAt.END).toString()
            c.drawText(text,mix(from.rect.left,to.rect.left)+offsetX,mix(from.baseline,to.baseline),paint)
        }
        override fun setAlpha(a:Int){paint.alpha=a}
        override fun setColorFilter(f:ColorFilter?){paint.colorFilter=f}
        @Deprecated("Deprecated in Java") override fun getOpacity()=PixelFormat.TRANSLUCENT
    }
    init{drawable.setBounds(0,0,host.width,host.height);host.overlay.add(drawable)}
    @JvmOverloads fun frame(value:Float,dx:Float=0f){p=value.coerceIn(0f,1f);offsetX=dx;drawable.invalidateSelf()}
    fun close(){host.overlay.remove(drawable)}
}
