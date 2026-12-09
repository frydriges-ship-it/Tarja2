package com.tarjamp.music

import android.graphics.Bitmap
import android.graphics.RectF
import android.view.View
import android.widget.FrameLayout
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.collect

/** Native Compose library list/grid. Image loading is shared with the existing catalog. */
class ComposeLibraryView(private val host: MainActivity) : FrameLayout(host) {
    private var entries by mutableStateOf<List<MainActivity.LibraryEntry>>(emptyList())
    private var revision by mutableIntStateOf(0)
    private var artworkRevision by mutableIntStateOf(0)
    private var request by mutableStateOf<ScrollRequest?>(null)
    private var sequence = 0
    private var restoring = false
    private var initialIndex=0
    private var initialOffset=0
    private var navProgress by mutableFloatStateOf(1f)
    private var navSign by mutableFloatStateOf(1f)
    private var navKind by mutableIntStateOf(0)
    private var navFadeOnly by mutableStateOf(false)
    private var navHandle:ComposeMotion.Handle?=null
    private data class EnterRequest(val duration:Int,val done:Runnable)
    private var enterRequest by mutableStateOf<EnterRequest?>(null)
    private companion object { val artworkSlots=Semaphore(3) }
    private class ArtworkState {
        var bitmap by mutableStateOf<Bitmap?>(null)
        var bounds:RectF?=null
        var artCoordinates:LayoutCoordinates?=null
        var titleCoordinates:LayoutCoordinates?=null
        var layout:TextLayoutResult?=null
        var name=""
        var color=0
        var textSize=0f
    }
    private val rowAnchors=HashMap<String,ArtworkState>()
    private var hiddenCover by mutableStateOf<String?>(null)
    private var hiddenTitle by mutableStateOf<String?>(null)
    fun hideSharedRow(key:String?,art:Boolean,title:Boolean){hiddenCover=if(art)key else null;hiddenTitle=if(title)key else null}
    fun sharedRow(key:String?):LibraryRowAnchor? {
        val row=rowAnchors[key?:return null]?:return null
        val origin=IntArray(2);host.screenHost?.getLocationInWindow(origin)?:return null
        fun rect(c:LayoutCoordinates?):RectF? {
            if(c==null||!c.isAttached)return null
            val b=c.boundsInWindow()
            if(b.width<=1||b.height<=1)return null
            return RectF(b.left-origin[0],b.top-origin[1],b.right-origin[0],b.bottom-origin[1])
        }
        val textRect=rect(row.titleCoordinates)
        val textLayout=row.layout
        val title=if(textRect!=null&&textLayout!=null&&row.textSize>0)
            LibraryTitleAnchor(row.name,textRect,textRect.top+textLayout.firstBaseline,row.textSize,row.color,FontCatalog.medium(host.fontStyle)) else null
        return LibraryRowAnchor(row.bitmap,rect(row.artCoordinates),title)
    }
    private var first = 0
    private var offset = 0
    private val grid = host.gridMode
    private val columns = host.libraryColumns().coerceAtLeast(1)
    private val viewMode = host.libraryView
    private val fg = Color(host.fg)
    private val muted = Color(host.muted)
    private val accent = Color(host.accent)
    private val bg = Color(host.bg)
    private val inset = host.skin.listInset
    private val rowGap = host.skin.rowGap
    private val artSize = host.skin.rowArt
    private val radius = host.listRadius
    private val gridGap = host.skin.gridGap
    private val titleSize = host.listText
    private val subSize = host.skin.listSub
    private val metaSize = host.skin.listMeta
    private val lines = host.skin.listLines.coerceAtLeast(1)
    private val showMeta = host.skin.listMetadata
    private val showMenu = host.skin.listMenu
    private val filter = host.filter
    private val group = host.selectedGroup
    private val artistAlbums = host.artistAlbums
    private val albumFilter = host.artistAlbumFilter
    private val folderLabel = host.leaf(host.folderPath)
    private val customTypeface = FontFamily(FontCatalog.type(host.fontStyle,android.graphics.Typeface.NORMAL))
    private val mediumTypeface = FontFamily(FontCatalog.medium(host.fontStyle))
    private data class ScrollRequest(val id: Int,val index: Int,val offset: Int)
    private val compose = ComposeView(host).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        setContent { this@ComposeLibraryView.LibraryContent() }
    }
    init { addView(compose, LayoutParams(-1,-1)) }
    fun replace(items: List<MainActivity.LibraryEntry>) {
        val next=items.toList()
        if(entries.map { entryId(it) } != next.map { entryId(it) } || entries.zip(next).any { (a,b)->a.track?.id!=b.track?.id || a.name!=b.name }) artworkRevision++
        entries=next; revision++
    }
    fun refreshRows() { revision++ }
    fun firstIndex(): Int = first
    fun firstOffset(): Int = -offset
    fun scrollToEntry(index: Int, top: Int) { request = ScrollRequest(++sequence,index.coerceAtLeast(0),(-top).coerceAtLeast(0)) }
    fun restorePosition(index:Int,top:Int) { restoring=true;initialIndex=index.coerceAtLeast(0);initialOffset=(-top).coerceAtLeast(0);scrollToEntry(index,top) }
    fun cancelNavigationMotion(){enterRequest=null;navHandle?.cancel();navHandle=null;navKind=0;navProgress=1f}
    fun beginNavigation(){cancelNavigationMotion();navKind=2;navProgress=0f}
    private fun navigationFrame(progress:Float){navProgress=progress.coerceIn(0f,1f);host.libraryHeroMotion(this,navKind,navProgress)}
    fun dragNavigation(progress:Float,sign:Float){navSign=sign;navigationFrame(progress)}
    fun releaseNavigation(commit:Boolean,velocity:Float,done:Runnable){
        navHandle?.cancel()
        navHandle=ComposeMotion.springFloat(navProgress,if(commit)1f else 0f,velocity,java.util.function.Consumer{navigationFrame(it)},Runnable{
            navHandle=null
            if(!commit){navKind=0;navProgress=1f}
            done.run()
        })
    }
    fun enterNavigation(direction:Int,duration:Int,fadeOnly:Boolean,done:Runnable){
        cancelNavigationMotion();navKind=1;navSign=if(direction<0)-1f else 1f;navFadeOnly=fadeOnly;navProgress=0f
        navigationFrame(0f);enterRequest=EnterRequest(duration,done)
    }
    fun exitNavigation(direction:Int,duration:Int,fadeOnly:Boolean,done:Runnable){
        cancelNavigationMotion();navKind=3;navSign=if(direction<0)-1f else 1f;navFadeOnly=fadeOnly;navProgress=0f
        navHandle=ComposeMotion.tweenFloat(0f,1f,duration,java.util.function.Consumer{navigationFrame(it)},Runnable{navHandle=null;done.run()})
    }
    override fun onDetachedFromWindow(){cancelNavigationMotion();super.onDetachedFromWindow()}
    fun restoringPosition():Boolean = restoring
    private fun active(): Boolean = host.libraryList === this
    @Composable private fun LibraryContent() {
        val list = rememberLazyListState(initialIndex,initialOffset)
        val cells = rememberLazyGridState(initialIndex,initialOffset)
        val data = entries
        val version = revision
        val artVersion = artworkRevision
        val scope = rememberCoroutineScope()
        val entering=enterRequest
        LaunchedEffect(entering) {
            val r=entering ?: return@LaunchedEffect
            // Start the clock only after Compose has attached and produced its first frame.
            withFrameNanos { }; withFrameNanos { }
            host.prepareLibraryCover(this@ComposeLibraryView)
            var frames=0
            val animation=androidx.compose.animation.core.Animatable(0f)
            animation.animateTo(1f,androidx.compose.animation.core.tween(r.duration,easing=androidx.compose.animation.core.CubicBezierEasing(.2f,0f,.12f,1f))) { navigationFrame(value);frames++ }
            navKind=0;navProgress=1f
            android.util.Log.i("TarjaMotion","libraryEnter frames="+frames+" duration="+r.duration)
            r.done.run();enterRequest=null
        }
        val connection = remember {
            object: NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (!active() || restoring || host.screenAnimating || host.bannerContent == null) return Offset.Zero
                    val height = host.bannerHeight()
                    val atTop = if (grid) !cells.canScrollBackward else !list.canScrollBackward
                    if ((available.y < 0 && height > 0) || (available.y > 0 && atTop && height < host.bannerFullHeight)) {
                        val target = (height + available.y.roundToInt()).coerceIn(0,host.bannerFullHeight)
                        host.cancelBannerMotion()
                        host.applyBannerHeight(target)
                        return Offset(0f,(target-height).toFloat())
                    }
                    return Offset.Zero
                }
                override suspend fun onPreFling(available: Velocity): Velocity {
                    if (active() && !restoring && !host.screenAnimating && host.bannerContent != null) {
                        val h=host.bannerHeight()
                        if(h>0 && h<host.bannerFullHeight)
                            host.setBannerCollapsed(if(kotlin.math.abs(available.y)>80f) available.y<0 else h<host.bannerFullHeight/2,true)
                    }
                    return Velocity.Zero
                }
            }
        }
        LaunchedEffect(request,data.size) {
            val r=request ?: return@LaunchedEffect
            if (data.isNotEmpty()) {
                val n=r.index.coerceIn(0,data.lastIndex)
                if(grid) cells.scrollToItem(n,r.offset) else list.scrollToItem(n,r.offset)
                first=if(grid) cells.firstVisibleItemIndex else list.firstVisibleItemIndex
                offset=if(grid) cells.firstVisibleItemScrollOffset else list.firstVisibleItemScrollOffset
                request=null
                restoring=false
            } else if (!host.loading) {
                request=null
                restoring=false
            }
        }
        LaunchedEffect(grid) {
            snapshotFlow {
                if(grid) Triple(cells.firstVisibleItemIndex,cells.firstVisibleItemScrollOffset,cells.isScrollInProgress)
                else Triple(list.firstVisibleItemIndex,list.firstVisibleItemScrollOffset,list.isScrollInProgress)
            }.collect { (i,o,scrolling) ->
                first=i; offset=o
                if(active() && !scrolling && request == null && !restoring && !host.screenAnimating) {
                    host.rememberLibraryPosition()
                }
            }
        }
        val pad=PaddingValues(start=inset.dp,end=inset.dp,bottom=8.dp)
        Box(Modifier.fillMaxSize().clipToBounds()) {
        Box(Modifier.fillMaxSize().graphicsLayer {
            val p=navProgress.coerceIn(0f,1f)
            compositingStrategy=CompositingStrategy.ModulateAlpha
            alpha=1f;translationX=0f;translationY=0f;scaleX=1f;scaleY=1f
            transformOrigin=TransformOrigin(.5f,.18f)
            if(navKind==1){alpha=.25f+.75f*p;if(!navFadeOnly){translationX=navSign*size.width*.09f*(1f-p);translationY=size.height*.035f*(1f-p);scaleX=if(navSign>0).93f+.07f*p else 1.05f-.05f*p;scaleY=scaleX}}
            else if(navKind==2){translationX=navSign*size.width*.42f*p;scaleX=1f-.06f*p;scaleY=scaleX;alpha=1f-.55f*p}
            else if(navKind==3){alpha=1f-.82f*p;if(!navFadeOnly){translationX=-navSign*size.width*.055f*p;scaleX=if(navSign>0)1f+.10f*p else 1f-.10f*p;scaleY=scaleX}}
        }) {
        if(grid) LazyVerticalGrid(columns=GridCells.Fixed(columns),state=cells,
            modifier=Modifier.fillMaxSize().nestedScroll(connection),contentPadding=pad,
            horizontalArrangement=Arrangement.spacedBy(gridGap.dp),verticalArrangement=Arrangement.spacedBy((rowGap+4).dp)) {
            itemsIndexed(data,key={_,e->entryId(e)}) { i,e-> Entry(e,i,version,artVersion,true) }
        } else LazyColumn(state=list,modifier=Modifier.fillMaxSize().nestedScroll(connection),contentPadding=pad) {
            itemsIndexed(data,key={_,e->entryId(e)}) { i,e-> Entry(e,i,version,artVersion,false) }
        }
        }
        if(data.size>30) {
            var pending by remember { mutableStateOf<Job?>(null) }
            val fraction=(if(grid)cells.firstVisibleItemIndex else list.firstVisibleItemIndex).toFloat()/(data.size-1).coerceAtLeast(1)
            fun seek(f:Float) {
                val n=(f.coerceIn(0f,1f)*(data.size-1)).roundToInt()
                pending?.cancel()
                pending=scope.launch { if(grid)cells.scrollToItem(n) else list.scrollToItem(n) }
            }
            BoxWithConstraints(Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(18.dp)
                .pointerInput(data.size) { detectTapGestures { seek(it.y/size.height.coerceAtLeast(1)) } }
                .pointerInput(data.size) { detectDragGestures(onDragStart={seek(it.y/size.height.coerceAtLeast(1))}) { change,_ ->
                    change.consume(); seek(change.position.y/size.height.coerceAtLeast(1))
                } },contentAlignment=Alignment.TopCenter) {
                val thumb=32.dp
                Box(Modifier.offset(y=(maxHeight-thumb).coerceAtLeast(0.dp)*fraction).size(4.dp,thumb)
                    .background(muted.copy(alpha=.45f),RoundedCornerShape(3.dp)))
            }
        }
        }
    }
    private fun entryId(e: MainActivity.LibraryEntry): String =
        if(e.kind=="track") "track:"+e.track.id else e.kind+":"+e.path
    @OptIn(ExperimentalFoundationApi::class)
    @Composable private fun Entry(e: MainActivity.LibraryEntry, index: Int, version: Int, artVersion: Int, tile: Boolean) {
        val track=e.kind=="track"
        val current=track && host.isPlayingTrack(e.track)
        val selected=track && host.selectingTracks && host.selectedTracks.contains(e.track.id)
        val selection=host.selectingTracks
        val count=if(track && filter=="Артисты" && group!=null) host.historyPrefs().getInt("count:"+e.track.id,0) else 0
        val name=(if(count>0 && !artistAlbums && albumFilter==null && index<5) "★  " else "")+e.name
        val subtitle=if(track) if(tile) e.track.artist else e.track.artist+" · "+e.track.album else if(tile) e.count.toString()+" треков · "+host.durationTotal(e.duration)
            else when(e.kind) {"folder"->folderLabel;"playlist"->"Плейлист";else->"Музыка"}
        val metadata=if(track) host.format(e.track.duration)+(if(count>0) " · "+count+" просл." else "") else
            (if(e.track!=null && e.track.year>0 && (e.kind=="artistAlbum" || filter=="Альбомы")) e.track.year.toString()+" · " else "")+e.count+" треков · "+host.durationTotal(e.duration)
        val rowId=entryId(e)
        val artRef=remember(rowId) { ArtworkState() }
        DisposableEffect(rowId,artRef){rowAnchors[rowId]=artRef;onDispose{if(rowAnchors[rowId]===artRef)rowAnchors.remove(rowId)}}
        val click=Modifier.clip(RoundedCornerShape(10.dp))
            .background(if(selected) accent.copy(alpha=.18f) else if(current) accent.copy(alpha=.075f) else Color.Transparent)
            .combinedClickable(onClick={if(active())host.openComposeLibraryEntry(e,artRef.bitmap,artRef.bounds)},onLongClick={if(active())host.longLibraryEntry(e)})
        if(tile) Column(click.fillMaxWidth()) {
            Artwork(e,artVersion,Modifier.fillMaxWidth().aspectRatio(1f),artRef)
            Spacer(Modifier.height(rowGap.dp))
            SharedLabel(name,titleSize,if(current)accent else fg,2,rowId,artRef)
            Spacer(Modifier.height(4.dp))
            Label(subtitle,subSize,muted,1,false)
        } else Row(click.fillMaxWidth().padding(horizontal=2.dp,vertical=rowGap.dp),verticalAlignment=Alignment.CenterVertically) {
            if(viewMode!=4) {
                val side=when(viewMode){0->(artSize-18).coerceAtLeast(28);7->artSize+14;8->artSize+42;else->if(track)artSize else artSize+16}
                Artwork(e,artVersion,Modifier.size(side.dp),artRef)
                Spacer(Modifier.width(12.dp))
            } else Spacer(Modifier.width(4.dp))
            Column(Modifier.weight(1f)) {
                SharedLabel(name,if(track)titleSize else titleSize+2,if(current)accent else fg,lines,rowId,artRef)
                Spacer(Modifier.height(6.dp))
                Label(subtitle,subSize,muted,lines,false)
                if(showMeta){Spacer(Modifier.height(5.dp));Label(metadata,metaSize,muted,1,false)}
            }
            if(showMenu) Box(Modifier.size(34.dp,44.dp).then(if(track)Modifier.clickable { if(active()){if(selection)host.toggleSelected(e.track) else host.trackMenu(e.track)} }else Modifier),contentAlignment=Alignment.Center) {
                Label(if(track) if(selection && selected)"✓" else "⋮" else "›",22,if(current)accent else muted,1,true)
            }
        }
    }
    @Composable private fun SharedLabel(value:String,size:Int,color:Color,max:Int,key:String,ref:ArtworkState) {
        val density=androidx.compose.ui.platform.LocalDensity.current
        SideEffect {ref.name=value;ref.color=color.toArgb();ref.textSize=with(density){size.sp.toPx()}}
        BasicText(value,modifier=Modifier.graphicsLayer{alpha=if(hiddenTitle==key)0f else 1f}.onGloballyPositioned{ref.titleCoordinates=it},
            style=TextStyle(color=color,fontSize=size.sp,fontFamily=mediumTypeface,fontWeight=FontWeight.Medium),
            maxLines=max,overflow=TextOverflow.Ellipsis,onTextLayout={ref.layout=it})
    }
    @Composable private fun Label(value:String,size:Int,color:Color,max:Int,bold:Boolean) {
        BasicText(value,style=TextStyle(color=color,fontSize=size.sp,fontFamily=if(bold)mediumTypeface else customTypeface,fontWeight=if(bold)FontWeight.Medium else FontWeight.Normal),maxLines=max,overflow=TextOverflow.Ellipsis)
    }
    @Composable private fun Artwork(e:MainActivity.LibraryEntry,version:Int,modifier:Modifier,ref:ArtworkState) {
        val artist=e.kind=="group"&&filter=="Артисты"
        val key=when(e.kind) {
            "artistAlbum"->"album:"+e.name
            "folder"->"folder:"+e.path
            "group"->(if(filter=="Альбомы")"album:" else "artist:")+e.name
            "track"->"album:"+(e.track?.album ?: "")
            else->"playlist:"+e.name
        }
        LaunchedEffect(key,e.track?.id,version) {
            ref.bitmap=withContext(Dispatchers.IO){artworkSlots.withPermit{host.composeLibraryArtwork(key,e.track,artist)}}
        }
        Box(modifier.graphicsLayer{alpha=if(hiddenCover==entryId(e))0f else 1f}.clip(RoundedCornerShape(radius.dp)).background(Color(host.panel)).onGloballyPositioned {
            ref.artCoordinates=it;val b=it.boundsInWindow();ref.bounds=RectF(b.left,b.top,b.right,b.bottom)
        },contentAlignment=Alignment.Center) {
            val bitmap=ref.bitmap
            if(bitmap!=null)Image(bitmap.asImageBitmap(),contentDescription=null,modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
            else BasicText(if(artist)"♙" else if(e.kind=="folder")"▰" else "♫",style=TextStyle(color=muted,fontSize=24.sp))
        }
    }
}
