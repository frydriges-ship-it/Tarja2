package com.tarjamp.music

import android.graphics.Bitmap
import android.graphics.RectF
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import java.util.function.Consumer
import kotlin.math.abs

/**
 * Two live content surfaces, one stationary viewport and dock. A single native
 * progress drives the incoming and outgoing content and the shared cover.
 * Interactive gestures can pause, reverse or finish without rebuilding the old view.
 */
class LibrarySurfaceTransition(
    private val host:FrameLayout,private val viewport:FrameLayout,
    private val outgoing:View,private val incoming:View,
    private val oldHero:View?,private val newHero:View?,
    private val oldImage:ImageView?,private val newImage:ImageView?,
    private val direction:Int,private val sign:Float,private val mode:Int,
    private val interactive:Boolean,private val duration:Int,
    private val selected:Bitmap?,private val selectedBounds:RectF?,
    private val previous:Bitmap?,private val previousBounds:RectF?,private val returnBounds:RectF?,
    private val rowRadius:Float,private val heroRadius:Float,
    private val oldList:NativeLibraryView?,private val newList:NativeLibraryView?,
    private val selectedKey:String?,private val returnKey:String?,
    private val oldTitle:TextView?,private val newTitle:TextView?,
    private val completed:Consumer<Boolean>
) {
    private var ready=false
    private var ended=false
    private var progress=0f
    private var pending:Pair<Boolean,Float>?=null
    private var listener:ViewTreeObserver.OnPreDrawListener?=null
    private var animation:NativeMotion.Handle?=null
    private var cover:LibraryCoverMotion?=null
    private var title:LibrarySharedTitle?=null
    private var sharedList:NativeLibraryView?=null
    private var sharedKey:String?=null
    private var sharedHeaderTitle:TextView?=null
    private var headerTitleAlpha=1f
    private var maskedImage:ImageView?=null
    private var maskedImageVisibility=View.VISIBLE
    private var frames=0
    private var layoutAttempts=0
    private var parentPivotX=0f
    private var parentPivotY=0f
    private var childPivotX=0f
    private var childPivotY=0f
    private var horizontalSign=1f
    private var motionLogged=false
    private data class Piece(val view:View,val alpha:Float,val pivotX:Float,val pivotY:Float)
    private val childPieces=mutableListOf<Piece>()
    private var childHero:View?=null
    private var heroChrome:View?=null
    private var heroAlpha=1f
    private var chromeAlpha=1f
    private var sharedLanded=false
    private val landing=.86f
    private fun bounds(v:View?):RectF? {
        if(v==null||v.width<2||v.height<2)return null
        val root=IntArray(2);val here=IntArray(2);host.getLocationOnScreen(root);v.getLocationOnScreen(here)
        val x=(here[0]-root[0]).toFloat();val y=(here[1]-root[1]).toFloat()
        return RectF(x,y,x+v.width,y+v.height)
    }
    private fun visible(r:RectF?)=r!=null&&r.width()>1&&r.height()>1&&r.top>=0&&r.bottom<=host.height
    fun start(){
        incoming.alpha=0f;outgoing.alpha=1f
        outgoing.bringToFront()
        listener=object:ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw():Boolean {
                if(ended)return true
                // Lazy rows may finish placement a frame after Android layout.
                // Wait briefly for the actual target rather than using a stale rectangle.
                val key=if(direction<0)returnKey else selectedKey
                val row=if(direction<0)newList?.sharedRow(key) else oldList?.sharedRow(key)
                if(mode==0&&key!=null&&row?.title==null&&layoutAttempts++<2){viewport.postInvalidateOnAnimation();return true}
                listener?.let{if(viewport.viewTreeObserver.isAlive)viewport.viewTreeObserver.removeOnPreDrawListener(it)}
                listener=null
                if(mode==0){
                    val back=direction<0
                    sharedList=if(back)newList else oldList
                    sharedKey=if(back)returnKey else selectedKey
                    val row=sharedList?.sharedRow(sharedKey)
                    val hero=if(back)oldHero else newHero
                    val heroBounds=bounds(hero)
                    val bitmap=if(back)previous?:row?.bitmap else row?.bitmap?:selected
                    val rowBounds=row?.art?:if(!back)selectedBounds else null
                    if(bitmap!=null&&visible(rowBounds)&&visible(heroBounds)&&heroBounds!!.height()>rowRadius*4){
                        // Exclusive ownership: the sprite is the only visible shared
                        // artwork, including the first and last animation frames.
                        // INVISIBLE preserves geometry even if a refresh changes alpha.
                        maskedImage=if(back)oldImage else newImage
                        maskedImageVisibility=maskedImage?.visibility?:View.VISIBLE
                        maskedImage?.visibility=View.INVISIBLE
                        sharedList?.hideSharedRow(sharedKey,true,false)
                        cover=if(back)LibraryCoverMotion(host,bitmap,heroBounds,rowBounds!!,heroRadius,rowRadius,true)
                            else LibraryCoverMotion(host,bitmap,rowBounds!!,heroBounds,rowRadius,heroRadius,false)
                    }
                    val header=if(back)oldTitle else newTitle
                    val ht=LibrarySharedTitle.anchor(host,header)
                    val rt=row?.title
                    if(ht!=null&&rt!=null&&visible(rt.rect)&&visible(ht.rect)&&heroBounds!=null&&heroBounds.height()>rowRadius*4){
                        title=if(back)LibrarySharedTitle(host,ht,rt)else LibrarySharedTitle(host,rt,ht)
                        sharedHeaderTitle=header;headerTitleAlpha=header?.alpha?:1f;header?.alpha=0f
                    }
                    sharedList?.hideSharedRow(sharedKey,cover!=null,title!=null)
                    if(cover!=null)android.util.Log.i("TarjaMotion","libraryCover exclusive="+(maskedImage?.visibility==View.INVISIBLE&&sharedList?.sharedCoverHidden(sharedKey)==true)+" reverse="+back)
                }
                // Shared sprites are anchored in screen space, independent
                // of both content layers. All layer transforms are calculated
                // from the same forward fraction (1-p on return).
                val back=direction<0
                val parent=if(back)incoming else outgoing
                val child=if(back)outgoing else incoming
                val parentBounds=bounds(parent)
                val childBounds=bounds(child)
                val anchor=(if(back)newList?.sharedRow(returnKey)else oldList?.sharedRow(selectedKey))?.art
                    ?:if(back)returnBounds else selectedBounds
                parentPivotX=(anchor?.centerX()?.minus(parentBounds?.left?:0f)?:parent.width*.5f).coerceIn(0f,parent.width.toFloat())
                parentPivotY=(anchor?.centerY()?.minus(parentBounds?.top?:0f)?:parent.height*.4f).coerceIn(0f,parent.height.toFloat())
                childPivotX=child.width*.5f
                childPivotY=(bounds(if(back)oldHero else newHero)?.centerY()?.minus(childBounds?.top?:0f)?:child.height*.2f).coerceIn(0f,child.height.toFloat())
                horizontalSign=1f
                parent.pivotX=parentPivotX;parent.pivotY=parentPivotY
                child.pivotX=childPivotX;child.pivotY=childPivotY
                if(mode==0){
                    childHero=if(back)oldHero else newHero
                    heroAlpha=childHero?.alpha?:1f
                    heroChrome=(childHero as? ViewGroup)?.let{if(it.childCount>=3)it.getChildAt(2)else null}
                    chromeAlpha=heroChrome?.alpha?:1f
                    (child as? ViewGroup)?.let { group ->
                        for(i in 0 until group.childCount){
                            val piece=group.getChildAt(i)
                            if(piece===childHero)continue
                            childPieces.add(Piece(piece,piece.alpha,piece.pivotX,piece.pivotY))
                            piece.pivotX=childPivotX-piece.left
                            piece.pivotY=childPivotY-piece.top
                        }
                    }
                    // The same stacking order is used in both directions.
                    parent.bringToFront()
                }
                ready=true
                apply(progress)
                android.util.Log.i("TarjaMotion","libraryLive ready=true interactive="+interactive+" shared="+(cover!=null)+" title="+(title!=null))
                if(!interactive)settle(true,0f)else pending?.let{settle(it.first,it.second)}
                return true
            }
        }
        viewport.viewTreeObserver.addOnPreDrawListener(listener!!)
        viewport.requestLayout();viewport.invalidate()
    }
    private fun smooth(v:Float):Float {val p=v.coerceIn(0f,1f);return p*p*(3f-2f*p)}
    private fun apply(value:Float){
        progress=value.coerceIn(0f,1f)
        if(!ready||ended)return
        val p=progress
        frames++
        if(mode==0){
            val forward=if(direction<0)1f-p else p
            val parent=if(direction<0)incoming else outgoing
            val child=if(direction<0)outgoing else incoming
            // The parent recedes and slides away. The new list grows from
            // 76% while it is actually visible, not during a hidden prelude.
            // Header geometry is independent and never scales a second time.
            val q=forward
            val w=viewport.width.toFloat()
            parent.scaleX=1f-.30f*q;parent.scaleY=parent.scaleX
            parent.translationX=-horizontalSign*w*.36f*q
            parent.translationY=-viewport.height*.035f*q
            parent.alpha=1f-smooth((forward-.12f)/.66f)
            child.alpha=1f;child.scaleX=1f;child.scaleY=1f
            child.translationX=0f;child.translationY=0f
            val listProgress=((forward-.12f)/.88f).coerceIn(0f,1f)
            val childScale=.76f+.24f*listProgress
            val listAlpha=smooth((forward-.23f)/.68f)
            for(piece in childPieces){
                val v=piece.view
                v.alpha=piece.alpha*listAlpha
                v.scaleX=childScale;v.scaleY=childScale
                v.translationX=w*.12f*(1f-listProgress)
                v.translationY=viewport.height*.045f*(1f-listProgress)
            }
            if(cover!=null){
                // Do not expose a blank dark hero frame below the traveling
                // cover. At landing the real image is in the exact same rect.
                val landed=forward>=landing
                childHero?.alpha=if(landed)heroAlpha else 0f
                heroChrome?.alpha=if(landed)chromeAlpha*smooth((forward-landing)/(1f-landing)) else 0f
                if(landed!=sharedLanded || p==0f || p==1f){
                    maskedImage?.visibility=if(landed)maskedImageVisibility else View.INVISIBLE
                    cover?.show(!landed)
                    sharedLanded=landed
                }
                val morph=smooth((forward/landing).coerceIn(0f,1f))
                cover?.frame(if(direction<0)1f-morph else morph)
            }else{
                childHero?.alpha=heroAlpha*listAlpha
            }
            val titleProgress=smooth((forward/landing).coerceIn(0f,1f))
            title?.frame(if(direction<0)1f-titleProgress else titleProgress)
            if(!motionLogged&&p in 0.12f..0.88f){
                motionLogged=true
                android.util.Log.i("TarjaMotion","libraryZoom active=true reverse="+(direction<0)+" parentScale="+parent.scaleX+" childScale="+childScale)
            }
        }else{
            outgoing.alpha=1f-smooth(p/.46f)
            incoming.alpha=smooth((p-.44f)/.56f)
        }
        if(mode!=0){cover?.frame(p);title?.frame(p)}

    }
    fun drag(p:Float){if(interactive&&pending==null&&!ended)apply(p)}
    fun release(commit:Boolean,velocity:Float){
        if(!interactive||ended||pending!=null)return
        pending=commit to velocity
        if(ready)settle(commit,velocity)
    }
    private fun settle(commit:Boolean,velocity:Float){
        val end=if(commit)1f else 0f
        val update=Consumer<Float>{apply(it)}
        val done=Runnable{finish(commit,true)}
        animation=if(interactive)NativeMotion.springFloat(progress,end,velocity,update,done)
            else NativeMotion.tweenFloat(progress,end,duration,update,done)
    }
    private fun reset(v:View){v.alpha=1f;v.translationX=0f;v.translationY=0f;v.scaleX=1f;v.scaleY=1f;v.pivotX=v.width*.5f;v.pivotY=v.height*.5f}
    private fun finish(commit:Boolean,notify:Boolean){
        if(ended)return
        ended=true
        animation?.cancel()
        listener?.let{if(viewport.viewTreeObserver.isAlive)viewport.viewTreeObserver.removeOnPreDrawListener(it)}
        listener=null
        // Commit the winning surface first. The overlay still owns the
        // artwork until the losing surface has been detached.
        val header=maskedImage
        val rowList=sharedList
        val headerTitle=sharedHeaderTitle
        if(commit){reset(incoming);outgoing.alpha=0f}else{reset(outgoing);incoming.alpha=0f}
        for(piece in childPieces){
            val v=piece.view
            reset(v);v.alpha=piece.alpha;v.pivotX=piece.pivotX;v.pivotY=piece.pivotY
        }
        childHero?.alpha=heroAlpha;heroChrome?.alpha=chromeAlpha
        if(notify)completed.accept(commit)
        // These changes happen synchronously before the next draw.
        header?.visibility=maskedImageVisibility
        rowList?.hideSharedRow(null,false,false)
        headerTitle?.alpha=headerTitleAlpha
        cover?.close();cover=null;title?.close();title=null
        android.util.Log.i("TarjaMotion","libraryEnter frames="+frames+" duration="+duration+" committed="+commit)
    }
    fun dispose(){finish(true,false)}
}
