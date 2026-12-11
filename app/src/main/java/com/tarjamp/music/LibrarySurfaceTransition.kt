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
    private val oldTitle:TextView?,private val newTitle:TextView?,private val sceneProfile:Int,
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
    private val landing=.90f
    private var sourceAnchor:RectF?=null
    private var preparedAt=0L
    // Scene geometry is chosen once; all layers still follow the same gesture fraction.
    private val scene=when(sceneProfile){1->floatArrayOf(.16f,.22f,.84f,.44f,.56f);2->floatArrayOf(.08f,.52f,.94f,.78f,.72f);else->floatArrayOf(.30f,.36f,.68f,.58f,.88f)}
    private fun bounds(v:View?):RectF? {
        if(v==null||v.width<2||v.height<2)return null
        val root=IntArray(2);val here=IntArray(2);host.getLocationOnScreen(root);v.getLocationOnScreen(here)
        val x=(here[0]-root[0]).toFloat();val y=(here[1]-root[1]).toFloat()
        return RectF(x,y,x+v.width,y+v.height)
    }
    private fun visible(r:RectF?)=r!=null&&r.width()>1&&r.height()>1&&r.top>=0&&r.bottom<=host.height
    fun start(){
        preparedAt=android.os.SystemClock.uptimeMillis()
        incoming.alpha=0f;outgoing.alpha=1f
        outgoing.bringToFront()
        listener=object:ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw():Boolean {
                if(ended)return true
                // Lazy rows may finish placement a frame after Android layout.
                // Wait briefly for the actual target rather than using a stale rectangle.
                val key=if(direction<0)returnKey else selectedKey
                val row=if(direction<0)newList?.sharedRow(key) else oldList?.sharedRow(key)
                if(!interactive&&mode==0&&key!=null&&row?.title==null&&layoutAttempts++<2){viewport.postInvalidateOnAnimation();return true}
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
                    sourceAnchor=rowBounds?.let{RectF(it)}?:row?.title?.rect?.let{RectF(it)}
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
                val anchor=sourceAnchor?:row?.art?:row?.title?.rect?:if(back)returnBounds else selectedBounds
                parentPivotX=(anchor?.centerX()?.minus(parentBounds?.left?:0f)?:parent.width*.5f).coerceIn(0f,parent.width.toFloat())
                parentPivotY=(anchor?.centerY()?.minus(parentBounds?.top?:0f)?:parent.height*.4f).coerceIn(0f,parent.height.toFloat())
                childPivotX=(anchor?.centerX()?.minus(childBounds?.left?:0f)?:child.width*.5f).coerceIn(0f,child.width.toFloat())
                childPivotY=(anchor?.centerY()?.minus(childBounds?.top?:0f)?:child.height*.4f).coerceIn(0f,child.height.toFloat())
                horizontalSign=if(back&&interactive&&sign<0f)-1f else 1f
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
                android.util.Log.i("TarjaMotion","libraryLive ready=true interactive="+interactive+" shared="+(cover!=null)+" title="+(title!=null)+" readyMs="+(android.os.SystemClock.uptimeMillis()-preparedAt))
                if(!interactive)settle(true,0f)else pending?.let{settle(it.first,it.second)}
                return true
            }
        }
        viewport.viewTreeObserver.addOnPreDrawListener(listener!!)
        viewport.requestLayout();viewport.invalidate()
    }
    private fun smooth(v:Float):Float {val p=v.coerceIn(0f,1f);return p*p*(3f-2f*p)}
    private fun apply(value:Float){
        progress=if(value.isFinite())value.coerceIn(0f,1f) else progress
        if(!ready||ended)return
        val p=progress
        frames++
        if(mode==0){
            val forward=if(direction<0)1f-p else p
            val parent=if(direction<0)incoming else outgoing
            val child=if(direction<0)outgoing else incoming
            val back=direction<0
            val w=viewport.width.toFloat()
            val q=forward
            // The layer position is linear in finger progress. A left back
            // swipe takes the active folder left, a right swipe takes it right.
            // Tap-open zoom uses the actual clicked row as its pivot.
            parent.scaleX=1f-scene[0]*q;parent.scaleY=parent.scaleX
            parent.translationX=-horizontalSign*w*scene[1]*q
            parent.translationY=-viewport.height*.035f*q
            parent.alpha=1f-smooth((forward-.08f)/.72f)
            child.alpha=1f;child.scaleX=1f;child.scaleY=1f
            child.translationX=0f;child.translationY=0f
            val listProgress=if(back)1f-p else ((forward-.08f)/.92f).coerceIn(0f,1f)
            val childScale=if(sceneProfile==0) .68f+.32f*listProgress else scene[2]+(1f-scene[2])*listProgress
            val listAlpha=if(back)1f-smooth(p/.92f) else smooth((forward-.08f)/.78f)
            val childDx=if(back)horizontalSign*w*scene[3]*p else 0f
            for(piece in childPieces){
                val v=piece.view
                v.alpha=piece.alpha*listAlpha
                v.scaleX=childScale;v.scaleY=childScale
                v.translationX=childDx
                v.translationY=0f
            }
            // Shared header follows the drag immediately; no stationary
            // first 14% and no second easing while the finger is down.
            val morph=if(back)p else (forward/landing).coerceIn(0f,1f)
            val lateral=if(back)horizontalSign*w*scene[4]*p*(1f-p) else 0f
            if(cover!=null){
                val landed=if(back)p<=0f else forward>=landing
                childHero?.alpha=if(landed)heroAlpha else 0f
                heroChrome?.alpha=if(landed)chromeAlpha*(if(back)1f else smooth((forward-landing)/(1f-landing))) else 0f
                if(landed!=sharedLanded || p==0f || p==1f){
                    maskedImage?.visibility=if(landed)maskedImageVisibility else View.INVISIBLE
                    cover?.show(!landed)
                    sharedLanded=landed
                }
                cover?.frame(morph,lateral)
            }else{
                childHero?.alpha=heroAlpha*listAlpha
                childHero?.translationX=childDx
                childHero?.scaleX=childScale;childHero?.scaleY=childScale
            }
            title?.frame(morph,lateral)
            if(!motionLogged&&p in 0.12f..0.88f){
                motionLogged=true
                android.util.Log.i("TarjaMotion","libraryZoom active=true reverse="+(direction<0)+" parentScale="+parent.scaleX+" childScale="+childScale)
            }
        }else if(mode==3){
            val side=if(interactive)horizontalSign else if(direction<0)1f else -1f
            val distance=if(interactive)viewport.width.toFloat() else viewport.width*.055f
            incoming.alpha=1f;outgoing.alpha=1f-smooth(p)
            outgoing.translationX=side*distance*p
            incoming.translationX=-side*distance*.16f*(1f-p)
        }else{
            // Keep an opaque destination behind the outgoing surface; the old fade-through
            // briefly hid both lists and exposed the bare viewport.
            incoming.alpha=1f
            outgoing.alpha=1f-smooth(p)
        }
        if(mode!=0){cover?.frame(p);title?.frame(p)}

    }
    // Re-grab an already settling interactive scene without recreating either surface.
    fun resume():Float {
        if(!interactive||ended||pending==null)return -1f
        animation?.cancel();animation=null;pending=null
        return progress
    }
    fun drag(p:Float){if(interactive&&pending==null&&!ended)apply(p)}
    fun release(commit:Boolean,velocity:Float){
        if(!interactive||ended||pending!=null)return
        val speed=if(velocity.isFinite())velocity.coerceIn(-4f,4f) else 0f
        pending=commit to speed
        if(ready)settle(commit,speed)
    }
    private fun settle(commit:Boolean,velocity:Float){
        val end=if(commit)1f else 0f
        val update=Consumer<Float>{apply(it)}
        val done=Runnable{finish(commit,true)}
        animation?.cancel()
        animation=if(interactive)NativeMotion.settleGesture(progress,end,velocity,update,done)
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
        childHero?.let{reset(it);it.alpha=heroAlpha};heroChrome?.alpha=chromeAlpha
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
