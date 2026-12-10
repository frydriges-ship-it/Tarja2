package com.tarjamp.music
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.text.TextUtils
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.GridLayoutManager
import java.util.concurrent.Future

/** Native recycled rows with real view coordinates for the shared title and cover. */
class NativeLibraryView(private val host:MainActivity):FrameLayout(host){
    private val grid=host.gridMode
    private val filter=host.filter
    private val folder=host.leaf(host.folderPath)
    private val viewMode=host.libraryView
    private val layout:LinearLayoutManager=if(grid)GridLayoutManager(host,host.libraryColumns().coerceAtLeast(1)) else LinearLayoutManager(host)
    private var entries:List<MainActivity.LibraryEntry> = emptyList()
    private var restoring=false
    private var pending:IntArray?=null
    private var hiddenCover:String?=null
    private var hiddenTitle:String?=null
    private val rows=Rows()
    private val list=object:RecyclerView(host){
        override fun dispatchNestedPreScroll(dx:Int,dy:Int,consumed:IntArray?,offsetInWindow:IntArray?,type:Int):Boolean{
            if(type!=0||!active()||host.screenAnimating||restoring||host.bannerContent==null)return super.dispatchNestedPreScroll(dx,dy,consumed,offsetInWindow,type)
            val h=host.bannerHeight()
            if(dy>0&&h>0||dy<0&&!canScrollVertically(-1)&&h<host.bannerFullHeight){
                host.cancelBannerMotion();val target=(h-dy).coerceIn(0,host.bannerFullHeight);host.applyBannerHeight(target)
                if(consumed!=null){consumed[0]=0;consumed[1]=h-target}
                if(offsetInWindow!=null){offsetInWindow[0]=0;offsetInWindow[1]=0}
                return h!=target
            }
            return super.dispatchNestedPreScroll(dx,dy,consumed,offsetInWindow,type)
        }
    }
    init{
        list.layoutManager=layout;list.adapter=rows;list.itemAnimator=null
        list.setHasFixedSize(true);list.clipToPadding=false
        list.setPadding(host.dp(host.skin.listInset.toFloat()),0,host.dp(host.skin.listInset.toFloat()),host.dp(8f))
        list.isVerticalScrollBarEnabled=true
        list.addOnScrollListener(object:RecyclerView.OnScrollListener(){
            override fun onScrollStateChanged(recyclerView:RecyclerView,newState:Int){
                if(newState==RecyclerView.SCROLL_STATE_IDLE&&active()&&!host.screenAnimating&&!restoring){
                    val h=host.bannerHeight();if(h>0&&h<host.bannerFullHeight)host.setBannerCollapsed(h<host.bannerFullHeight/2,true)
                    host.rememberLibraryPosition()
                }
            }
        })
        addView(list,LayoutParams(-1,-1))
    }
    private fun active()=host.libraryList===this
    private fun id(e:MainActivity.LibraryEntry)=if(e.kind=="track")"track:"+e.track.id else e.kind+":"+e.path
    fun replace(items:List<MainActivity.LibraryEntry>){entries=items.toList();rows.notifyDataSetChanged();pending?.let{scrollToEntry(it[0],it[1])}}
    fun refreshRows(){for(i in 0 until list.childCount){val h=list.getChildViewHolder(list.getChildAt(i)) as? Row?:continue;h.entry?.let{h.highlight(it)}}}
    fun firstIndex()=layout.findFirstVisibleItemPosition().coerceAtLeast(0)
    fun firstOffset()=layout.findViewByPosition(firstIndex())?.top?:0
    fun scrollToEntry(index:Int,top:Int){
        if(entries.isEmpty()){pending=intArrayOf(index,top);return}
        pending=null;layout.scrollToPositionWithOffset(index.coerceIn(0,entries.lastIndex),top);post{restoring=false}
    }
    fun restorePosition(index:Int,top:Int){restoring=true;scrollToEntry(index,top)}
    fun restoringPosition()=restoring
    fun cancelNavigationMotion(){list.stopScroll()}
    fun hideSharedRow(key:String?,art:Boolean,title:Boolean){hiddenCover=if(art)key else null;hiddenTitle=if(title)key else null;refreshRows()}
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
            return LibraryRowAnchor((row.art.drawable as? BitmapDrawable)?.bitmap,rect(row.art),LibrarySharedTitle.anchor(host.screenHost,row.name))
        }
        return null
    }
    override fun onDetachedFromWindow(){list.stopScroll();super.onDetachedFromWindow()}
    private inner class Rows:RecyclerView.Adapter<Row>(){
        override fun getItemCount()=entries.size
        override fun onCreateViewHolder(parent:ViewGroup,viewType:Int)=Row()
        override fun onBindViewHolder(holder:Row,position:Int)=holder.bind(entries[position],position)
        override fun onViewRecycled(holder:Row){holder.task?.cancel(true);holder.entry=null;super.onViewRecycled(holder)}
    }
    private inner class Row:RecyclerView.ViewHolder(LinearLayout(host)){
        private val box=itemView as LinearLayout
        val art=ImageView(host)
        val name=host.text("",host.listText,host.fg)
        private val sub=host.text("",host.skin.listSub,host.muted)
        private val meta=host.text("",host.skin.listMeta,host.muted)
        private val more=ImageView(host)
        private val labels=LinearLayout(host)
        var entry:MainActivity.LibraryEntry?=null
        var task:Future<*>?=null
        init{
            box.orientation=if(grid)LinearLayout.VERTICAL else LinearLayout.HORIZONTAL;box.gravity=Gravity.CENTER_VERTICAL
            val gap=host.dp(host.skin.rowGap.toFloat());box.setPadding(host.dp(2f),gap,host.dp(2f),gap)
            val lp=RecyclerView.LayoutParams(-1,-2);if(grid){lp.leftMargin=host.dp(host.skin.gridGap/2f);lp.rightMargin=lp.leftMargin};box.layoutParams=lp
            val round=GradientDrawable();round.setColor(host.panel);round.cornerRadius=host.dp(host.listRadius.toFloat()).toFloat()
            art.background=round;art.clipToOutline=true;art.scaleType=ImageView.ScaleType.CENTER_CROP
            if(grid){val width=(host.resources.displayMetrics.widthPixels-host.dp((host.skin.listInset*2+host.skin.gridGap*host.libraryColumns()).toFloat()))/host.libraryColumns().coerceAtLeast(1);box.addView(art,LinearLayout.LayoutParams(-1,width.coerceAtLeast(host.dp(48f))))}
            else box.addView(art,LinearLayout.LayoutParams(host.dp(host.skin.rowArt.toFloat()),host.dp(host.skin.rowArt.toFloat())).apply{rightMargin=host.dp(12f)})
            labels.orientation=LinearLayout.VERTICAL
            if(grid)box.addView(labels,LinearLayout.LayoutParams(-1,-2).apply{topMargin=gap})else box.addView(labels,LinearLayout.LayoutParams(0,-2,1f))
            name.typeface=FontCatalog.medium(host.fontStyle);name.maxLines=if(grid)2 else host.skin.listLines;name.ellipsize=TextUtils.TruncateAt.END
            sub.maxLines=if(grid)1 else host.skin.listLines;sub.ellipsize=TextUtils.TruncateAt.END;meta.maxLines=1;meta.ellipsize=TextUtils.TruncateAt.END
            labels.addView(name);labels.addView(sub);labels.addView(meta);more.scaleType=ImageView.ScaleType.CENTER_INSIDE
            if(!grid)box.addView(more,LinearLayout.LayoutParams(host.dp(34f),host.dp(44f)))
            box.setOnClickListener{val e=entry?:return@setOnClickListener;if(active()){
                val raw=rect(art);if(raw!=null){val origin=IntArray(2);host.screenHost.getLocationInWindow(origin);raw.offset(origin[0].toFloat(),origin[1].toFloat())}
                host.openNativeLibraryEntry(e,(art.drawable as? BitmapDrawable)?.bitmap,raw)
            }}
            box.setOnLongClickListener{val e=entry;if(e!=null&&active()){host.longLibraryEntry(e);true}else false}
            more.setOnClickListener{val e=entry;if(active()&&e!=null&&e.kind=="track"){if(host.selectingTracks)host.toggleSelected(e.track)else host.trackMenu(e.track)}}
        }
        fun highlight(e:MainActivity.LibraryEntry){
            val track=e.kind=="track";val current=track&&host.isPlayingTrack(e.track);val selected=track&&host.selectingTracks&&host.selectedTracks.contains(e.track.id)
            box.background=host.skin.row(selected,current);name.setTextColor(if(current)host.accent else host.fg)
            name.alpha=if(hiddenTitle==id(e))0f else 1f
            art.visibility=if(!grid&&viewMode==4)View.GONE else if(hiddenCover==id(e))View.INVISIBLE else View.VISIBLE
            art.alpha=1f
            more.setImageDrawable(PlayerIcon(if(track)if(selected)"check" else "more" else "forward",if(selected)host.accent else host.muted,host.dp(20f)));more.contentDescription=if(track)"Действия трека" else "Открыть";more.isClickable=track
        }
        fun bind(e:MainActivity.LibraryEntry,index:Int){
            task?.cancel(true);entry=e;val track=e.kind=="track";val artist=e.kind=="group"&&filter=="Артисты"
            name.text=e.name;name.setTextSize((if(track||grid)host.listText else host.listText+2)*host.uiDensity/100f)
            sub.text=if(track)if(grid)e.track.artist else e.track.artist+" · "+e.track.album else if(grid)e.count.toString()+" треков · "+host.durationTotal(e.duration) else when(e.kind){"folder"->folder;"playlist"->"Плейлист";else->"Музыка"}
            meta.text=if(track)host.format(e.track.duration)else (if(e.track!=null&&e.track.year>0&&(e.kind=="artistAlbum"||filter=="Альбомы"))e.track.year.toString()+" · " else "")+e.count+" треков · "+host.durationTotal(e.duration)
            meta.visibility=if(!grid&&host.skin.listMetadata)View.VISIBLE else View.GONE;more.visibility=if(!grid&&host.skin.listMenu)View.VISIBLE else View.GONE
            art.visibility=if(!grid&&viewMode==4)View.GONE else View.VISIBLE
            if(!grid&&viewMode!=4){val side=when(viewMode){0->(host.skin.rowArt-18).coerceAtLeast(28);7->host.skin.rowArt+14;8->host.skin.rowArt+42;else->if(track)host.skin.rowArt else host.skin.rowArt+16};art.layoutParams=LinearLayout.LayoutParams(host.dp(side.toFloat()),host.dp(side.toFloat())).apply{rightMargin=host.dp(12f)}}
            highlight(e)
            val key=when(e.kind){"folder"->"folder:"+e.path;"artistAlbum"->"album:"+e.name;"group"->(if(filter=="Альбомы")"album:" else "artist:")+e.name;"track"->"album:"+e.track.album;else->"playlist:"+e.name}
            art.scaleType=ImageView.ScaleType.CENTER_CROP
            val hit=host.customCache.get(key)?:e.track?.let{host.thumbCache.get(it.id)}
            if(hit!=null)art.setImageBitmap(hit)else{art.setImageDrawable(PlayerIcon(if(artist)"artist" else if(e.kind=="folder")"folder" else if(e.kind=="playlist")"queue" else if(e.kind=="group"||e.kind=="artistAlbum")"album" else "music",host.muted,host.dp(28f)));art.scaleType=ImageView.ScaleType.CENTER_INSIDE}
            if(art.visibility!=View.GONE)task=host.thumbs.submit{
                val bitmap=host.nativeLibraryArtwork(key,e.track,artist)
                if(!Thread.currentThread().isInterrupted&&bitmap!=null)host.runOnUiThread{if(entry===e&&!host.destroyed){art.scaleType=ImageView.ScaleType.CENTER_CROP;art.setImageBitmap(bitmap)}}
            }
        }
    }
}
