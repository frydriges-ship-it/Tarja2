package com.tarjamp.music

import android.graphics.Outline
import android.graphics.Rect
import android.view.View
import android.view.ViewOutlineProvider

/** The real cover remains mounted for the entire drag, including pause tint and image upgrades. */
internal class PlayerExpansion(private val pane:View,private val content:View?,
                               source:View?,container:View,private val cover:CoverCarousel?,
                               private val thumbnail:View?) : ViewOutlineProvider(){
    private val previous=pane.outlineProvider
    private val clipped=pane.clipToOutline
    private val density=pane.resources.displayMetrics.density
    private val bounds=Rect()
    private val origin=Rect()
    private var radius=0f
    private val w=container.width
    private val h=container.height
    private val well=cover?.parent as? MainActivity.CoverWell
    private val deck=(well?.parent as? MainActivity.PlayerColumn)?.deck
    private val mirror=cover?.reflectionLayer
    private val thumbAlpha=thumbnail?.alpha?:1f
    private val oldX=cover?.pivotX?:0f
    private val oldY=cover?.pivotY?:0f
    private val mini=Rect()
    val live=cover!=null && cover.fullBleed && cover.width>0 && cover.height>0 && deck!=null
    init {
        val base=IntArray(2)
        val loc=IntArray(2)
        container.getLocationInWindow(base)
        fun locate(v:View,r:Rect){
            v.getLocationInWindow(loc)
            val left=loc[0]-base[0]
            val top=loc[1]-base[1]
            r.set(left,top,left+v.width,top+v.height)
        }
        if(source!=null && source.width>0 && source.isShown)locate(source,origin)
        else origin.set(0,h-(120*density).toInt(),w,h-(56*density).toInt())
        if(thumbnail!=null&&thumbnail.width>0&&thumbnail.height>0)locate(thumbnail,mini)
        else mini.set(origin.left,origin.top,origin.left+origin.height(),origin.bottom)
        if(live){
            cover!!.pivotX=0f
            cover!!.pivotY=0f
        }
        bounds.set(origin)
        pane.outlineProvider=this
        pane.clipToOutline=true
    }
    override fun getOutline(v:View,o:Outline){o.setRoundRect(bounds,radius)}
    fun update(fraction:Float){
        val f=fraction.coerceIn(0f,1f)
        val rest=1f-f
        val top=(if(live)mini.top else origin.top)*rest
        bounds.set((origin.left*rest).toInt(),(origin.top*rest).toInt(),
            w-((w-origin.right)*rest).toInt(),h-((h-origin.bottom)*rest).toInt())
        radius=22f*density*rest
        pane.invalidateOutline()
        pane.alpha=(f*6f).coerceIn(0f,1f)
        content?.translationY=top
        if(!live)return
        val art=cover!!
        val size=f+rest*mini.width()/art.width
        val edge=art.height*size
        val offset=edge-art.height
        val chrome=((f-.28f)/.72f).coerceIn(0f,1f)
        art.scaleX=size
        art.scaleY=size
        art.translationX=mini.left*rest
        thumbnail?.alpha=thumbAlpha*(1f-pane.alpha)
        well?.floatingNext?.alpha=chrome
        deck?.translationY=offset
        deck?.alpha=chrome
        mirror?.translationY=top+offset
        mirror?.alpha=chrome
    }
    fun clear(){
        pane.clipToOutline=clipped
        pane.outlineProvider=previous
        pane.invalidateOutline()
        pane.alpha=1f
        content?.translationY=0f
        if(!live)return
        thumbnail?.alpha=thumbAlpha
        cover?.apply{scaleX=1f;scaleY=1f;translationX=0f;pivotX=oldX;pivotY=oldY}
        well?.floatingNext?.alpha=1f
        deck?.apply{translationY=0f;alpha=1f}
        mirror?.apply{translationY=0f;alpha=1f;invalidate()}
    }
}
