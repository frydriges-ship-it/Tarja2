package com.tarjamp.music
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.text.TextUtils
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ItemTouchHelper
import android.graphics.Canvas
import android.graphics.Paint
import java.util.concurrent.Future

/** Native recycled rows with real view coordinates for the shared title and cover. */
class NativeLibraryView(private val host:MainActivity):FrameLayout(host){
    private var geometry=LibraryAppearance.read(host)
    private val grid=geometry.grid()
    private val appearance=LibraryStyle.get(host,0)
    private val centered=grid&&LibraryStyle.get(host,1)==1
    private val circular=LibraryStyle.get(host,2)==1
    private val cardInset=if(appearance==0)host.dp(2f) else host.dp(9f)
    private val filter=host.filter
    private val sessions=filter=="Плейлисты"&&host.selectedGroup==null&&!grid
    private val folder=host.leaf(host.folderPath)
    private val folders=filter=="Папки"
    private val folderArt=LibraryAppearance.folderSize(host,false)
    private val folderColumns=LibraryAppearance.folderSize(host,true)
    private fun spans()=geometry.count()*(if(folders)folderColumns else 1)
    private val layout:LinearLayoutManager=if(grid)GridLayoutManager(host,spans()) else LinearLayoutManager(host)
    private var entries:List<MainActivity.LibraryEntry> = emptyList()
    private var consumedSurface=0
    private var headerOffset=0
    private val edgeListener=android.view.ViewTreeObserver.OnPreDrawListener { applyEdgeReveal(); true }
    private var restoring=false
    private var pending:IntArray?=null
    private var hiddenCover:String?=null
    private var hiddenTitle:String?=null
    private val rows=Rows()
    private val list=RecyclerView(host)
    fun atStart()=!list.canScrollVertically(-1)
    fun stopSurfaceScroll(){list.stopScroll()}
    fun scrollSurfaceBy(dy:Int):Int{
        consumedSurface=0
        list.scrollBy(0,dy)
        return consumedSurface
    }
    private val alphabet=AlphabetRail()
    init{
        if(folders&&layout is GridLayoutManager){
            layout.spanSizeLookup=object:GridLayoutManager.SpanSizeLookup(){
                init { setSpanIndexCacheEnabled(true);setSpanGroupIndexCacheEnabled(true) }
                override fun getSpanSize(position:Int):Int =
                    if(entries.getOrNull(position)?.kind=="folder")geometry.count() else folderColumns
            }
        }
        list.layoutManager=layout;list.adapter=rows;list.itemAnimator=null
        if(host.bannerContent!=null)list.overScrollMode=View.OVER_SCROLL_NEVER
        list.setHasFixedSize(true);list.setItemViewCacheSize(20);layout.isItemPrefetchEnabled=true;layout.initialPrefetchItemCount=12;list.clipToPadding=false
        list.setPadding(host.dp(host.skin.listInset.toFloat()),0,host.dp(host.skin.listInset.toFloat()),host.dp(8f)+host.dockOverlapPx())
        list.isVerticalScrollBarEnabled=true
        list.addOnScrollListener(object:RecyclerView.OnScrollListener(){
            override fun onScrolled(recyclerView:RecyclerView,dx:Int,dy:Int){consumedSurface+=dy;applyEdgeReveal()}
            override fun onScrollStateChanged(recyclerView:RecyclerView,newState:Int){
                if(newState==RecyclerView.SCROLL_STATE_IDLE&&active()&&!host.screenAnimating&&!restoring){
                    host.rememberLibraryPosition()
                }
            }
        })
        addView(list,LayoutParams(-1,-1))
        addView(alphabet,LayoutParams(host.dp(24f),-1,Gravity.RIGHT));alphabet.visibility=View.GONE
    }
    fun updateEdgeReveal(offset:Int){headerOffset=offset;applyEdgeReveal()}
    private fun applyEdgeReveal(){
        val enabled=host.motionFor("libraryMotion")&&!zooming
        val visibleBottom=(list.height-headerOffset-host.dockOverlapPx()).coerceAtLeast(0)
        val band=host.dp(110f).toFloat()
        val atFirst=!list.canScrollVertically(-1)
        val atLast=!list.canScrollVertically(1)&&headerOffset==0
        for(i in 0 until list.childCount){
            val child=list.getChildAt(i)
            val row=list.getChildViewHolder(child) as? Row?:continue
            val top=child.top.toFloat();val bottom=child.bottom.toFloat()
            val center=(top+bottom)*.5f
            val f=if(enabled)ViewportReveal.edgeFraction(center,if(atFirst)-band else 0f,visibleBottom.toFloat()+(if(atLast)band else 0f),band) else 1f
            val direction=if(center<visibleBottom*.5f)-1f else 1f
            row.edgeReveal(f,direction,enabled)
        }
    }
    override fun onAttachedToWindow(){super.onAttachedToWindow();viewTreeObserver.addOnPreDrawListener(edgeListener)}
    private inner class AlphabetRail:View(host){val paint=Paint(3);var last=-1;var letters=emptyList<String>();var indexes=emptyList<Int>();fun rebuild(){val found=linkedMapOf<String,Int>();if(host.sortMode==0&&!host.reverseSort&&!grid&&entries.size>=35&&entries.all{it.kind=="track"})entries.forEachIndexed{i,e->val key=e.name.trim().firstOrNull()?.uppercaseChar()?.toString()?:"#";if(!found.containsKey(key))found[key]=i};letters=found.keys.toList();indexes=found.values.toList();visibility=if(letters.size>=4)VISIBLE else GONE;list.setPadding(host.dp(host.skin.listInset.toFloat()),0,host.dp((host.skin.listInset+if(visibility==VISIBLE)24 else 0).toFloat()),host.dp(8f)+host.dockOverlapPx());invalidate()}
        override fun onDraw(canvas:Canvas){if(letters.isEmpty())return;paint.color=host.muted;paint.textSize=host.dp(10f).toFloat();paint.textAlign=Paint.Align.CENTER;val step=height.toFloat()/letters.size;letters.forEachIndexed{i,s->canvas.drawText(s,width/2f,step*(i+.5f)+paint.textSize*.33f,paint)}}
        override fun onTouchEvent(e:MotionEvent):Boolean{if(letters.isEmpty())return false;if(e.actionMasked==MotionEvent.ACTION_DOWN||e.actionMasked==MotionEvent.ACTION_MOVE){parent?.requestDisallowInterceptTouchEvent(true);val i=(e.y/height*letters.size).toInt().coerceIn(0,letters.lastIndex);if(last!=i){last=i;layout.scrollToPositionWithOffset(indexes[i],0);host.haptic(this,"drag")};return true};if(e.actionMasked==MotionEvent.ACTION_UP||e.actionMasked==MotionEvent.ACTION_CANCEL){last=-1;parent?.requestDisallowInterceptTouchEvent(false);return true};return true}}
    fun trackSwipeAt(x:Float,y:Float):Boolean{if(grid||host.selectingTracks)return false;val xy=IntArray(2);list.getLocationOnScreen(xy);if(x-xy[0]>list.width-host.dp(28f)&&alphabet.visibility==VISIBLE)return false;val view=list.findChildViewUnder(x-xy[0],y-xy[1])?:return false;return (list.getChildViewHolder(view) as? Row)?.entry?.kind=="track"}
    fun updatePlaybackRows(){for(i in 0 until list.childCount){val row=list.getChildViewHolder(list.getChildAt(i)) as? Row?:continue;row.updatePulse()}}
    private var zooming=false
    private var zoomStart=0f
    private var zoomFactor=1f
    private var zoomDraft=geometry
    private var zoomMidX=0f
    private var zoomMidY=0f
    private val zoomLabel=host.text("",14,host.fg).apply {
        gravity=Gravity.CENTER
        setPadding(host.dp(14f),host.dp(8f),host.dp(14f),host.dp(8f))
        background=host.shape(host.panel,12)
        visibility=View.GONE
    }
    private fun span(e:MotionEvent)=if(e.pointerCount<2)0f else kotlin.math.hypot((e.getX(1)-e.getX(0)).toDouble(),(e.getY(1)-e.getY(0)).toDouble()).toFloat()
    override fun dispatchTouchEvent(e:MotionEvent):Boolean{
        val action=e.actionMasked
        if(action==MotionEvent.ACTION_DOWN&&active()&&host.bannerContent!=null){
            host.cancelBannerMotion()
        }
        if(!zooming&&action==MotionEvent.ACTION_POINTER_DOWN&&e.pointerCount==2&&active()&&!host.screenAnimating&&!host.selectingTracks){
            zoomStart=span(e)
            if(zoomStart>host.dp(12f)){
                val cancel=MotionEvent.obtain(e);cancel.action=MotionEvent.ACTION_CANCEL;super.dispatchTouchEvent(cancel);cancel.recycle()
                list.stopScroll();zooming=true;zoomFactor=1f;zoomDraft=geometry
                NativeMotion.cancelView(list);list.scaleX=1f;list.scaleY=1f
                zoomMidX=(e.getX(0)+e.getX(1))*.5f;zoomMidY=(e.getY(0)+e.getY(1))*.5f
                list.pivotX=zoomMidX;list.pivotY=zoomMidY
                if(zoomLabel.parent==null)addView(zoomLabel,LayoutParams(-2,-2,Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply{topMargin=host.dp(12f)})
                zoomLabel.text=LibraryGeometry.NAMES[geometry.mode];zoomLabel.visibility=View.VISIBLE
                parent?.requestDisallowInterceptTouchEvent(true)
                return true
            }
        }
        if(zooming){
            if(action==MotionEvent.ACTION_MOVE&&e.pointerCount>=2){
                zoomFactor=(span(e)/zoomStart).coerceIn(.35f,3f)
                zoomDraft=geometry.zoom(zoomFactor)
                val scale=MuseMotionCurve.pinch(zoomFactor);list.scaleX=scale;list.scaleY=scale
                zoomLabel.text=if(zoomDraft.grid())"${zoomDraft.count()} столбцов" else "${zoomDraft.artSize(true)} dp · ${zoomDraft.text}%"
            }
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
                zooming=false;zoomLabel.visibility=View.GONE;parent?.requestDisallowInterceptTouchEvent(false)
                if(action==MotionEvent.ACTION_UP&&zoomDraft!==geometry&&active()&&!host.screenAnimating){
                    val chosen=zoomDraft
                    val anchor=firstIndex();val offset=firstOffset()
                    post{if(active()&&!host.destroyed&&!host.screenAnimating){
                        LibraryAppearance.save(host,chosen,false)
                        geometry=chosen;host.libraryView=chosen.mode;host.gridMode=chosen.grid()
                        list.stopScroll();list.scaleX=1f;list.scaleY=1f
                        list.recycledViewPool.clear()
                        if(layout is GridLayoutManager)layout.spanCount=spans()
                        rows.notifyDataSetChanged()
                        list.recycledViewPool.clear()
                        restorePosition(anchor,offset)
                        host.rememberLibraryPosition()
                    }else{list.scaleX=1f;list.scaleY=1f}}
                }else{NativeMotion.transform(list,0f,0f,1f,1f,160,null)}
            }
            return true
        }
        return super.dispatchTouchEvent(e)
    }
    private fun active()=host.libraryList===this
    private fun id(e:MainActivity.LibraryEntry)=if(e.kind=="track")"track:"+e.track.id else e.kind+":"+e.path
    fun replace(items:List<MainActivity.LibraryEntry>){val same=entries.size==items.size&&entries.indices.all{i->val a=entries[i];val b=items[i];id(a)==id(b)&&a.name==b.name&&a.track===b.track&&a.count==b.count&&a.duration==b.duration};if(!same){val previous=entries;val updated=items.toList();if(previous.isEmpty()){entries=updated;rows.notifyItemRangeInserted(0,updated.size);alphabet.rebuild()}else{val diff=androidx.recyclerview.widget.DiffUtil.calculateDiff(object:androidx.recyclerview.widget.DiffUtil.Callback(){override fun getOldListSize()=previous.size;override fun getNewListSize()=updated.size;override fun areItemsTheSame(a:Int,b:Int)=id(previous[a])==id(updated[b]);override fun areContentsTheSame(a:Int,b:Int):Boolean{val x=previous[a];val y=updated[b];return x.name==y.name&&x.track===y.track&&x.count==y.count&&x.duration==y.duration}},false);entries=updated;diff.dispatchUpdatesTo(rows);alphabet.rebuild()}}else refreshRows();pending?.let{scrollToEntry(it[0],it[1])}}
    fun refreshRows(){for(i in 0 until list.childCount){val h=list.getChildViewHolder(list.getChildAt(i)) as? Row?:continue;h.entry?.let{h.highlight(it)}}}
    fun firstIndex()=layout.findFirstVisibleItemPosition().coerceAtLeast(0)
    fun firstOffset()=layout.findViewByPosition(firstIndex())?.top?:0
    fun scrollToEntry(index:Int,top:Int){
        if(entries.isEmpty()){pending=intArrayOf(index,top);return}
        pending=null;layout.scrollToPositionWithOffset(index.coerceIn(0,entries.lastIndex),top);post{restoring=false}
    }
    fun restorePosition(index:Int,top:Int){restoring=true;scrollToEntry(index,top)}
    fun restoringPosition()=restoring
    fun cancelNavigationMotion(){list.stopScroll();NativeMotion.cancelView(list);list.scaleX=1f;list.scaleY=1f;zooming=false;zoomLabel.visibility=View.GONE}
    fun hideSharedRow(key:String?,art:Boolean,title:Boolean){
        val before=hiddenCover
        val previousTitle=hiddenTitle
        hiddenCover=if(art)key else null
        hiddenTitle=if(title)key else null
        if(before==hiddenCover&&previousTitle==hiddenTitle)return
        for(i in 0 until list.childCount){
            val row=list.getChildViewHolder(list.getChildAt(i)) as? Row?:continue
            val rowKey=row.entry?.let{id(it)}?:continue
            if(rowKey==key||rowKey==before||rowKey==previousTitle)row.mask(rowKey)
        }
    }
    fun sharedCoverHidden(key:String?):Boolean {
        if(key==null||hiddenCover!=key)return false
        for(i in 0 until list.childCount){
            val row=list.getChildViewHolder(list.getChildAt(i)) as? Row?:continue
            if(row.entry?.let{id(it)}==key&&row.art.visibility==View.VISIBLE)return false
        }
        return true
    }
    private fun rect(v:View?):RectF?{
        if(v==null||!v.isAttachedToWindow||v.width<2||v.height<2||v.visibility!=View.VISIBLE)return null
        val root=IntArray(2);val here=IntArray(2);host.screenHost?.getLocationInWindow(root)?:return null;v.getLocationInWindow(here)
        val x=(here[0]-root[0]).toFloat();val y=(here[1]-root[1]).toFloat()
        return RectF(x,y,x+v.width,y+v.height)
    }
    fun sharedRow(key:String?):LibraryRowAnchor?{
        if(key==null)return null
        for(i in 0 until list.childCount){
            val row=list.getChildViewHolder(list.getChildAt(i)) as? Row?:continue
            if(row.entry?.let{id(it)}!=key)continue
            return LibraryRowAnchor((row.art.drawable as? BitmapDrawable)?.bitmap,rect(row.art),LibrarySharedTitle.anchor(host.screenHost,row.name),if(circular)minOf(row.art.width,row.art.height)*.5f else host.dp(geometry.radius.toFloat()).toFloat())
        }
        return null
    }
    override fun onDetachedFromWindow(){if(viewTreeObserver.isAlive)viewTreeObserver.removeOnPreDrawListener(edgeListener);list.stopScroll();super.onDetachedFromWindow()}
    private inner class Rows:RecyclerView.Adapter<Row>(){
        override fun getItemCount()=entries.size
        override fun onCreateViewHolder(parent:ViewGroup,viewType:Int)=Row()
        override fun onBindViewHolder(holder:Row,position:Int)=holder.bind(entries[position],position)
        override fun onViewRecycled(holder:Row){holder.task?.let{it.cancel(true);(it as? Runnable)?.let{r->host.thumbs.remove(r)}};holder.task=null;holder.entry=null;holder.resetReveal();super.onViewRecycled(holder)}
    }
    private inner class Row:RecyclerView.ViewHolder(LinearLayout(host)){
        private val box=itemView as LinearLayout
        val art=object:ImageView(host){override fun onMeasure(w:Int,h:Int){if(grid){val width=View.MeasureSpec.getSize(w);if(width>0){setMeasuredDimension(width,(width/(if(circular)1f else geometry.aspect())).toInt().coerceAtLeast(1));return}};super.onMeasure(w,h)}}
        val name=host.text("",host.listText,host.fg)
        private val sub=host.text("",host.skin.listSub,host.muted)
        private val meta=host.text("",host.skin.listMeta,host.muted)
        private val more=ImageView(host)
        private val labels=LinearLayout(host)
        private val pulse=TrackPulseView(host)
        private var reveal=-1f
        private var lastReveal=0L
        fun resetReveal(){reveal=-1f;lastReveal=0;box.alpha=1f;box.translationY=0f;box.scaleX=1f;box.scaleY=1f;labels.alpha=1f;labels.translationY=0f;art.alpha=1f;more.alpha=1f}
        fun edgeReveal(f:Float,direction:Float,enabled:Boolean){
            val now=android.os.SystemClock.uptimeMillis()
            val dt=(now-lastReveal).coerceIn(1L,42L).toFloat()
            if(reveal<0f||!enabled)reveal=f else reveal=ViewportReveal.approach(reveal,f,dt)
            lastReveal=now
            if(f!=reveal)list.postInvalidateOnAnimation()
            // One coherent transform for the whole item, including art, accent
            // material, waveform and actions. No independent label snapping.
            box.alpha=reveal
            box.translationY=direction*host.dp(if(grid)24f else 27f)*ViewportReveal.offset(reveal)
            val scale=if(grid).94f+.06f*reveal else .985f+.015f*reveal
            box.scaleX=scale;box.scaleY=scale
        }
        var entry:MainActivity.LibraryEntry?=null
        var task:Future<*>?=null
        init{
            box.orientation=if(grid||sessions)LinearLayout.VERTICAL else LinearLayout.HORIZONTAL;box.gravity=Gravity.CENTER_VERTICAL
            val gap=host.dp((if(geometry.custom())geometry.gap else host.skin.rowGap).toFloat());box.setPadding(host.dp(2f),gap,host.dp(2f),gap);if(!grid&&geometry.custom())box.minimumHeight=host.dp(44f)
            val lp=RecyclerView.LayoutParams(-1,-2);if(grid){val gapLimit=((host.resources.configuration.screenWidthDp-host.skin.listInset*2)/geometry.count()/3).coerceAtLeast(0);lp.leftMargin=host.dp((if(geometry.custom())geometry.gap.coerceAtMost(gapLimit) else host.skin.gridGap)/2f);lp.rightMargin=lp.leftMargin};box.layoutParams=lp
            val round=GradientDrawable();round.setColor(host.panel);round.cornerRadius=host.dp((if(geometry.custom())geometry.radius else host.listRadius).toFloat()).toFloat()
            art.background=round;art.clipToOutline=true;art.scaleType=ImageView.ScaleType.CENTER_CROP
            if(sessions){box.addView(art,LinearLayout.LayoutParams(-1,host.dp(140f)))}else if(grid){box.addView(art,LinearLayout.LayoutParams(-1,-2))}
            else box.addView(art,LinearLayout.LayoutParams(host.dp(host.skin.rowArt.toFloat()),host.dp(host.skin.rowArt.toFloat())).apply{rightMargin=host.dp(12f)})
            labels.orientation=LinearLayout.VERTICAL
            if(centered){
                labels.gravity=Gravity.CENTER_HORIZONTAL
                name.gravity=Gravity.CENTER;sub.gravity=Gravity.CENTER;meta.gravity=Gravity.CENTER
            }
            if(grid||sessions)box.addView(labels,LinearLayout.LayoutParams(-1,-2).apply{topMargin=gap})else box.addView(labels,LinearLayout.LayoutParams(0,-2,1f))
            name.typeface=FontCatalog.medium(host.fontStyle);name.maxLines=if(grid)2 else host.skin.listLines;name.ellipsize=TextUtils.TruncateAt.END
            sub.maxLines=if(grid)1 else host.skin.listLines;sub.ellipsize=TextUtils.TruncateAt.END;meta.maxLines=1;meta.ellipsize=TextUtils.TruncateAt.END
            labels.addView(name);labels.addView(sub);labels.addView(meta);labels.addView(pulse,LinearLayout.LayoutParams(-1,host.dp(16f)));pulse.visibility=View.GONE;more.scaleType=ImageView.ScaleType.CENTER_INSIDE
            if(!grid&&!sessions)box.addView(more,LinearLayout.LayoutParams(host.dp(34f),host.dp(44f)))
            box.setOnClickListener{val e=entry?:return@setOnClickListener;if(active()){
                val raw=rect(art);if(raw!=null){val origin=IntArray(2);host.screenHost.getLocationInWindow(origin);raw.offset(origin[0].toFloat(),origin[1].toFloat())}
                host.openNativeLibraryEntry(e,(art.drawable as? BitmapDrawable)?.bitmap,raw)
            }}
            box.setOnLongClickListener{val e=entry;if(e!=null&&active()){host.longLibraryEntry(e);true}else false}
            more.setOnClickListener{val e=entry;if(active()&&e!=null&&e.kind=="track"){if(host.selectingTracks)host.toggleSelected(e.track)else host.trackMenu(e.track)}}
        }
        fun updatePulse(){val e=entry?:return;val current=e.kind=="track"&&host.isPlayingTrack(e.track);val playing=current&&host.service?.isPlaying()==true;val label=if(current)(if(playing)"▶  " else "Ⅱ  ")+e.name else e.name;if(name.text.toString()!=label&&hiddenTitle!=id(e))name.text=label;pulse.bind(if(current&&!grid)e.track else null)}
        fun mask(key:String){
            name.alpha=if(hiddenTitle==key)0f else 1f
            val visible=if(folders&&entry?.kind=="folder")grid||folderArt>0 else geometry.cover()
            art.visibility=if(!visible)View.GONE else if(hiddenCover==key)View.INVISIBLE else View.VISIBLE
        }
        fun highlight(e:MainActivity.LibraryEntry){
            val track=e.kind=="track";val current=track&&host.isPlayingTrack(e.track);val selected=track&&host.selectingTracks&&host.selectedTracks.contains(e.track.id)
            box.background=if(selected||current)host.skin.row(selected,current) else if(appearance==0)host.skin.libraryCard(grid) else GradientDrawable().apply{
                cornerRadius=host.dp((geometry.radius+6).coerceIn(12,26).toFloat()).toFloat()
                setColor(if(appearance==1)host.blend(host.panel,host.accent,.055f) else 0)
                if(appearance==2)setStroke(host.dp(1f),host.blend(host.bg,host.fg,.16f))
            }
            name.setTextColor(if(current)host.accent else host.fg)
            if(current&&!selected){
                box.background=GradientDrawable().apply{
                    setColor(host.blend(host.bg,host.accent,.20f))
                    cornerRadius=host.dp(14f).toFloat()
                    setStroke(host.dp(1f),host.blend(host.bg,host.accent,.52f))
                }
            }
            box.isSelected=current||selected
            mask(id(e))
            art.alpha=1f
            updatePulse()
            more.setImageDrawable(PlayerIcon(if(track)if(selected)"check" else "more" else "forward",if(selected)host.accent else host.muted,host.dp(20f)));more.contentDescription=if(track)"Действия трека" else "Открыть";more.isClickable=track
        }
        fun bind(e:MainActivity.LibraryEntry,index:Int){
            task?.let{it.cancel(true);(it as? Runnable)?.let{r->host.thumbs.remove(r)}};entry=e;val track=e.kind=="track";val artist=e.kind=="group"&&filter=="Артисты"
            val directory=folders&&e.kind=="folder"
            val columns=if(directory)folderColumns else geometry.count()
            val rowSize=if(directory){if(folderArt==0)0 else folderArt.coerceAtLeast(24)}else if(geometry.cover())geometry.artSize(track) else 0
            val rowCover=grid||rowSize>0
            val rowGap=host.dp((if(geometry.custom())geometry.gap else host.skin.rowGap).toFloat());val inner=if(appearance==0)rowGap else host.dp(8f)
            val pad=if(grid&&columns>4)host.dp(2f) else cardInset
            box.setPadding(pad,inner,pad,inner)
            val bounds=box.layoutParams as RecyclerView.LayoutParams
            bounds.topMargin=if(appearance==0)0 else rowGap/2
            bounds.bottomMargin=bounds.topMargin
            if(!grid&&geometry.custom())box.minimumHeight=host.dp(44f)
            if(grid){val lp=box.layoutParams as RecyclerView.LayoutParams;val limit=((host.resources.configuration.screenWidthDp-host.skin.listInset*2)/columns/3).coerceAtLeast(0);lp.leftMargin=host.dp((if(geometry.custom())geometry.gap.coerceAtMost(limit) else host.skin.gridGap)/2f);lp.rightMargin=lp.leftMargin;box.layoutParams=lp}
            (art.background as? GradientDrawable)?.cornerRadius=if(circular)10000f else host.dp((if(geometry.custom())geometry.radius else host.listRadius).toFloat()).toFloat()
            box.contentDescription=e.name;name.text=e.name;val textFactor=if(geometry.custom())geometry.text/100f else 1f;val limit=if(grid&&columns>=5)12f else 100f;name.setTextSize(((if(track||grid)host.listText else host.listText+2)*host.uiDensity/100f*textFactor).coerceAtMost(limit));sub.setTextSize((host.skin.listSub*host.uiDensity/100f*textFactor).coerceAtMost(limit));meta.setTextSize((host.skin.listMeta*host.uiDensity/100f*textFactor).coerceAtMost(limit));
            sub.text=if(track)if(grid)e.track.artist else e.track.artist+" · "+e.track.album else {
                val detail=if(filter=="Альбомы"&&!grid)e.track?.artist.orEmpty() else host.durationTotal(e.duration)
                host.trackCount(e.count)+(if(detail.isBlank())"" else " · $detail")
            }
            meta.text=when{
                track -> (if(e.track.formatName().isEmpty())"" else e.track.formatName()+" · ")+host.format(e.track.duration)
                filter=="Альбомы"&&!grid -> (e.track?.year?.takeIf{it>0}?.let{"$it · "}?:"")+host.durationTotal(e.duration)
                else -> ""
            }
            labels.visibility=if(grid&&geometry.custom()&&geometry.labels==0)View.GONE else View.VISIBLE;sub.visibility=if(geometry.custom()&&geometry.labels==0)View.GONE else View.VISIBLE;meta.visibility=if(meta.text.isNotEmpty()&&((!geometry.custom()&&!grid&&host.skin.listMetadata)||(geometry.custom()&&geometry.labels==2)))View.VISIBLE else View.GONE;more.visibility=if(!grid&&!sessions&&host.skin.listMenu)View.VISIBLE else View.GONE
            art.visibility=if(!rowCover)View.GONE else View.VISIBLE
            if(!grid&&!sessions&&rowCover){val side=rowSize.coerceAtMost((host.resources.configuration.screenWidthDp-120).coerceAtLeast(40));art.layoutParams=LinearLayout.LayoutParams(host.dp(side.toFloat()),host.dp(side.toFloat())).apply{rightMargin=host.dp(12f)}}
            highlight(e)
            val key=host.entryKey(e)
            art.scaleType=ImageView.ScaleType.CENTER_CROP
            val hit=if(art.visibility==View.GONE)null else host.customCache.get(key)?:e.track?.let{host.thumbCache.get(it.id)?:host.artCache[it.id]}
            if(hit!=null)art.setImageBitmap(hit)else{art.setImageDrawable(PlayerIcon(if(artist)"artist" else if(e.kind=="folder")"folder" else if(e.kind=="playlist")"queue" else if(e.kind=="group"||e.kind=="artistAlbum")"album" else "music",host.muted,host.dp(28f)));art.scaleType=ImageView.ScaleType.CENTER_INSIDE}
            if(art.visibility!=View.GONE&&hit==null)task=host.thumbs.submit{
                val bitmap=host.nativeLibraryArtwork(key,e.track,artist)
                if(!Thread.currentThread().isInterrupted&&bitmap!=null)host.runOnUiThread{if(entry===e&&!host.destroyed){art.scaleType=ImageView.ScaleType.CENTER_CROP;art.setImageBitmap(bitmap)}}
            }
        }
    }
}
