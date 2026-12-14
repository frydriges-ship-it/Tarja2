package com.tarjamp.music

import android.graphics.Outline
import android.graphics.Rect
import android.view.View
import android.view.ViewOutlineProvider

/** The mini player and expanded player share one moving boundary. */
internal class PlayerExpansion(private val pane:View, private val content:View?,
                               source:View?, container:View) : ViewOutlineProvider(){
    private val previous=pane.outlineProvider
    private val clipped=pane.clipToOutline
    private val density=pane.resources.displayMetrics.density
    private val bounds=Rect()
    private val origin=Rect()
    private var radius=0f
    private val w=container.width
    private val h=container.height
    init {
        if(source!=null && source.width>0 && source.isShown){
            val a=IntArray(2)
            val b=IntArray(2)
            source.getLocationInWindow(a)
            container.getLocationInWindow(b)
            origin.set(a[0]-b[0],a[1]-b[1],a[0]-b[0]+source.width,a[1]-b[1]+source.height)
        }else origin.set(0,h-(120*density).toInt(),w,h-(56*density).toInt())
        bounds.set(origin)
        pane.outlineProvider=this
        pane.clipToOutline=true
    }
    override fun getOutline(v:View,o:Outline){o.setRoundRect(bounds,radius)}
    fun update(fraction:Float){
        val f=fraction.coerceIn(0f,1f)
        val rest=1f-f
        bounds.set((origin.left*rest).toInt(),(origin.top*rest).toInt(),
            w-((w-origin.right)*rest).toInt(),h-((h-origin.bottom)*rest).toInt())
        radius=24f*density*rest
        pane.invalidateOutline()
        pane.alpha=(f*6f).coerceIn(0f,1f)
        content?.apply {
            translationY=rest*rest*origin.top
            alpha=(f*1.35f).coerceIn(0f,1f)
        }
    }
    fun clear(){
        pane.clipToOutline=clipped
        pane.outlineProvider=previous
        pane.invalidateOutline()
        pane.alpha=1f
        content?.apply { translationY=0f;alpha=1f }
    }
}
