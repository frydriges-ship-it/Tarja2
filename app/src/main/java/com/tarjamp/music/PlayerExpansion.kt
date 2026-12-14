package com.tarjamp.music

import android.graphics.Outline
import android.graphics.Rect
import android.graphics.RectF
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
    private val box=RectF()
    private val imageOrigin=Rect()
    private val column=well?.parent as? MainActivity.PlayerColumn
    private val rows=ArrayList<View>()
    val live=cover!=null && cover.width>0 && cover.height>0 && column!=null && cover.currentBitmap()!=null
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
            val image=checkNotNull(cover)
            locate(image,imageOrigin)
            image.artworkBounds(box)
            if(image.fullBleed)box.set(0f,0f,image.width.toFloat(),image.height.toFloat())
            image.pivotX=box.left
            image.pivotY=box.top
            column?.let { parent ->
                for(i in 0 until parent.childCount){
                    val v=parent.getChildAt(i)
                    if(v!==well&&v.visibility==View.VISIBLE)rows.add(v)
                }
            }
        }
        bounds.set(origin)
        pane.outlineProvider=this
        pane.clipToOutline=true
    }
    override fun getOutline(v:View,o:Outline){o.setRoundRect(bounds,radius)}
    fun update(fraction:Float){
        val f=fraction.coerceIn(0f,1f)
        val rest=1f-f
        val top=if(live)(mini.top-imageOrigin.top-box.top)*rest else origin.top*rest
        bounds.set((origin.left*rest).toInt(),(origin.top*rest).toInt(),
            w-((w-origin.right)*rest).toInt(),h-((h-origin.bottom)*rest).toInt())
        radius=22f*density*rest
        pane.invalidateOutline()
        pane.alpha=(f*6f).coerceIn(0f,1f)
        content?.translationY=top
        if(!live)return
        val art=cover!!
        val size=f+rest*mini.width()/box.width().coerceAtLeast(1f)
        val offset=box.height()*(size-1f)
        val amount=((f-.22f)/.78f).coerceIn(0f,1f)
        val chrome=amount*amount*(3f-2f*amount)
        art.scaleX=size
        art.scaleY=size
        art.translationX=(mini.left-imageOrigin.left-box.left)*rest
        thumbnail?.alpha=thumbAlpha*(1f-pane.alpha)
        well?.floatingNext?.alpha=chrome
        for(i in rows.indices){
            val row=rows[i]
            row.translationY=offset+rest*density*(if(deck!=null)10 else 4+i*3)
            row.alpha=chrome
        }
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
        rows.forEach{it.translationY=0f;it.alpha=1f}
        mirror?.apply{translationY=0f;alpha=1f;invalidate()}
    }
}
