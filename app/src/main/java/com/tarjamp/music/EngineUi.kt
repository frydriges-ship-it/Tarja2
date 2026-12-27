@file:Suppress("EXPOSED_PARAMETER_TYPE", "EXPOSED_PROPERTY_TYPE", "EXPOSED_RETURN_TYPE")

package com.tarjamp.music

import android.graphics.Bitmap
import android.widget.ImageView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.abs
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.activity.ComponentDialog
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.allowHardware
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import java.util.function.Consumer
import kotlinx.coroutines.flow.collect
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner

/** New Compose surfaces use existing theme colors, typefaces, and navigation actions. */
object EngineUi {
    class Entry(val icon: String, val title: String, val detail: String, val action: Runnable)
    private fun font(h: MainActivity, weight: Int) = FontFamily(FontCatalog.face(h.fontStyle, weight, false))

    @Composable private fun Scheme(h: MainActivity, content: @Composable () -> Unit) {
        val light = android.graphics.Color.red(h.bg) + android.graphics.Color.green(h.bg) + android.graphics.Color.blue(h.bg) > 450
        val colors = if (light) lightColorScheme(primary = Color(h.accent), surface = Color(h.bg), onSurface = Color(h.fg))
        else darkColorScheme(primary = Color(h.accent), surface = Color(h.bg), onSurface = Color(h.fg))
        MaterialTheme(colorScheme = colors, content = content)
    }

    /** The native host retains its scroll position and existing preference controls. */
    @JvmStatic fun settingsRows(h: MainActivity, rows: List<Entry>, group: Boolean): ComposeView =
        ComposeView(h).apply {
            setContent {
                Scheme(h) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 5.dp)) {
                        rows.forEachIndexed { index, entry ->
                            Row(
                                Modifier.fillMaxWidth().clickable { entry.action.run() }
                                    .heightIn(min = if (group) 68.dp else 58.dp)
                                    .padding(horizontal = 12.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (group) {
                                    AndroidView(factory = { ctx ->
                                        ImageView(ctx).apply {
                                            scaleType = ImageView.ScaleType.CENTER_INSIDE
                                            setImageDrawable(PlayerIcon(entry.icon, h.accent, h.dp(24f)))
                                            importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
                                        }
                                    }, modifier = Modifier.size(32.dp))
                                    Spacer(Modifier.width(15.dp))
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(entry.title, color = Color(h.fg), fontSize = (if (group) 16 else 15).sp,
                                        fontFamily = font(h, 500), lineHeight = 23.sp)
                                    if (entry.detail.isNotBlank()) {
                                        Spacer(Modifier.height(3.dp))
                                        Text(entry.detail, color = Color(h.muted), fontFamily = font(h, 400),
                                            fontSize = 12.sp, lineHeight = 18.sp)
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Canvas(Modifier.size(16.dp)) {
                                    val ink = Color(h.muted)
                                    drawLine(ink, Offset(size.width * .33f, size.height * .2f),
                                        Offset(size.width * .66f, size.height * .5f), 1.8.dp.toPx())
                                    drawLine(ink, Offset(size.width * .66f, size.height * .5f),
                                        Offset(size.width * .33f, size.height * .8f), 1.8.dp.toPx())
                                }
                            }
                            if (index != rows.lastIndex) Box(Modifier.padding(start = if (group) 59.dp else 12.dp, end = 12.dp)
                                .fillMaxWidth().height(0.5.dp).background(Color(h.muted).copy(alpha = .22f)))
                        }
                    }
                }
            }
        }

    /** The grid receives metadata immediately. Coil independently loads only visible thumbnails. */
    class PhotoGrid(private val h: MainActivity, dialog: ComponentDialog, private val selected: Consumer<PhotoCatalog.Photo>) {
        private var closed = false
        private var photoItems by mutableStateOf<List<PhotoCatalog.Photo>>(emptyList())
        val view = ComposeView(h).apply {
            setViewTreeLifecycleOwner(dialog)
            setViewTreeSavedStateRegistryOwner(dialog)
            setViewTreeViewModelStoreOwner(h)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                Scheme(h) {
                    LazyVerticalGrid(columns = GridCells.Adaptive(140.dp),
                        contentPadding = PaddingValues(8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(photoItems, key = { it.url }) { photo ->
                            Column(Modifier.fillMaxWidth().clickable { selected.accept(photo) }) {
                                AsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current).data(photo.thumb).httpHeaders(NetworkHeaders.Builder().set("User-Agent",OnlineArt.AGENT).build()).crossfade(true).build(),
                                    contentDescription = photo.title,
                                    modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                                        .clip(RoundedCornerShape(12.dp)).background(Color(h.panel)),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(Modifier.height(5.dp))
                                Text(photo.title, color = Color(h.fg), fontFamily = font(h, 400),
                                    fontSize = 12.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(photo.credit, color = Color(h.muted), fontSize = 10.sp, maxLines = 2,
                                    overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
        fun setPhotos(value: List<PhotoCatalog.Photo>) { if (!closed) photoItems = value.distinctBy { it.url }.take(240) }
        fun close() { closed = true; view.disposeComposition() }
    }

    /** Real pager follows the finger and uses Foundation snap/fling; dots follow settled page. */
    class ArtistPager(h: MainActivity, private val changed: Consumer<Int>, private val artwork: Consumer<Bitmap>) {
        private var images by mutableStateOf<List<Any>>(emptyList())
        private var requested by mutableStateOf(0)
        private var revision by mutableStateOf(0)
        private var selected = 0
        private val decoded = mutableMapOf<Int,Bitmap>()
        private var backdropTone by mutableIntStateOf(h.bg)
        val view = ComposeView(h).apply {
            setContent {
                val count = images.size
                if (count > 0) {
                    val pager = rememberPagerState(pageCount = { images.size })
                    LaunchedEffect(revision) { pager.animateScrollToPage(requested.coerceIn(0, images.lastIndex)) }
                    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect { selected=it; changed.accept(it); ((images.getOrNull(it) as? Bitmap) ?: decoded[it])?.let { bitmap -> artwork.accept(bitmap) } } }
                    HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { index ->
                        val image = images.getOrNull(index)
                        Box(Modifier.fillMaxSize()) {
                            if (image is Bitmap) {
                                androidx.compose.foundation.Image(image.asImageBitmap(), null, Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
                            } else if (image != null) {
                                AsyncImage(model = ImageRequest.Builder(LocalContext.current).data(image).size(800).allowHardware(false).httpHeaders(NetworkHeaders.Builder().set("User-Agent",OnlineArt.AGENT).build()).crossfade(true).build(),
                                    contentDescription = "Фото артиста ${index + 1}", modifier = Modifier.fillMaxSize(),
                                    onSuccess = { state -> (state.result.image as? coil3.BitmapImage)?.bitmap?.let { bitmap -> if(images.getOrNull(index)==image){ decoded[index]=bitmap; if(selected==index) artwork.accept(bitmap) } } },
                                    contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
                            }
                            if(image!=null)Canvas(Modifier.matchParentSize()){
                                val end=size.height.coerceAtLeast(1f)
                                val start=end*.53f
                                val tone=Color(backdropTone)
                                drawRect(Brush.verticalGradient(listOf(tone.copy(alpha=0f),tone),startY=start,endY=end),
                                    topLeft=Offset(0f,start),size=androidx.compose.ui.geometry.Size(size.width,(end-start).coerceAtLeast(0f)))
                            }
                        }
                    }
                }
            }
        }
        fun setTone(value:Int){backdropTone=value}
        fun setPhotos(photos: List<Any>) { if (images == photos) return; val old=images.getOrNull(selected); decoded.clear(); images = photos.toList(); requested=images.indexOf(old).takeIf { it>=0 } ?: selected.coerceIn(0,(images.size-1).coerceAtLeast(0)); revision++ }
        fun move(index: Int) { if (images.isNotEmpty()) { requested = index.coerceIn(0, images.lastIndex); revision++ } }
    }
    class QueueItem(val slot: Int, val track: Track, val past: Boolean, val select: Runnable, val menu: Runnable)

    /** Foundation snap physics and lazy composition replace the hand-laid-out queue wheel. */
    @OptIn(ExperimentalFoundationApi::class)
    class QueueWheel(private val h: MainActivity, private val side: Int) {
        private var entries by mutableStateOf<List<QueueItem>>(emptyList())
        private var active by mutableStateOf(-1)
        private var revision by mutableStateOf(0)
        val view = ComposeView(h).apply {
            setContent {
                val listState = rememberLazyListState()
                val fling = rememberSnapFlingBehavior(lazyListState = listState)
                LaunchedEffect(revision) {
                    if (active in entries.indices) {
                        if (h.motionFor("screenMotion") && listState.layoutInfo.totalItemsCount > 0) listState.animateScrollToItem(active)
                        else listState.scrollToItem(active)
                    }
                }
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val gap = h.designInt("deWheelGap", 6).coerceIn(2, 18)
                    val pad = ((maxWidth - side.dp) / 2).coerceAtLeast(0.dp)
                    LazyRow(state = listState, flingBehavior = fling,
                        contentPadding = PaddingValues(horizontal = pad),
                        horizontalArrangement = Arrangement.spacedBy((gap * 2).dp),
                        verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(entries, key = { _, e -> "${e.slot}:${e.track.id}" }) { index, item ->
                            Box(Modifier.size(side.dp).graphicsLayer {
                                val layout = listState.layoutInfo
                                val center = (layout.viewportStartOffset + layout.viewportEndOffset) * .5f
                                val visible = layout.visibleItemsInfo.firstOrNull { it.index == index }
                                val signed = if (visible == null) 0f else ((visible.offset + visible.size * .5f - center) / (size.width * 2f)).coerceIn(-1f, 1f)
                                val scale = 1.075f - (.14f + (100-h.designInt("deWheelScale",89)) / 250f) * abs(signed)
                                scaleX=scale; scaleY=scale; rotationY=-signed*14f
                                alpha=if(item.past) .78f else 1f
                            }.clip(RoundedCornerShape(11.dp)).background(Color(h.panel))
                                .semantics { contentDescription = (if (index==active) "Сейчас" else if(item.past) "Прослушано" else "Далее") + " · " + item.track.title + " · " + item.track.artist }
                                .combinedClickable(onClick={item.select.run()}, onLongClick={item.menu.run()})) {
                                AndroidView(factory = { ctx ->
                                    ImageView(ctx).apply {
                                        scaleType=ImageView.ScaleType.CENTER_CROP
                                        importantForAccessibility=android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
                                    }
                                }, modifier = Modifier.fillMaxSize(), update = { image -> h.loadThumb(image,item.track) })
                                if (index == active) Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Transparent, .85f to Color.Transparent, 1f to Color(h.accent).copy(alpha=.65f))))
                            }
                        }
                    }
                }
            }
        }
        fun submit(items: List<QueueItem>, current: Int) { entries=items.toList(); active=current; revision++ }
    }

    /** Search and history use the same unboxed rows and original navigation/playback callbacks. */
    @OptIn(ExperimentalFoundationApi::class)
    class SearchRows(private val h: MainActivity, private val open: Consumer<DiscoverySearch.Result>, private val menu: Consumer<DiscoverySearch.Result>) {
        private var searchItems by mutableStateOf<List<DiscoverySearch.Result>>(emptyList())
        private var enabled by mutableStateOf(true)
        val view = ComposeView(h).apply {
            setContent {
                Scheme(h) {
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom=12.dp)) {
                        items(searchItems, key={"${it.kind}:${it.key}"}) { item ->
                            val current=item.kind==1 && item.track!=null && h.isPlayingTrack(item.track)
                            Row(Modifier.fillMaxWidth().combinedClickable(enabled=enabled, onClick={open.accept(item)}, onLongClick={menu.accept(item)})
                                .heightIn(min=66.dp).padding(horizontal=3.dp, vertical=8.dp),
                                verticalAlignment=Alignment.CenterVertically) {
                                if (current) Box(Modifier.width(3.dp).height(36.dp).clip(RoundedCornerShape(2.dp)).background(Color(h.accent)))
                                else Spacer(Modifier.width(3.dp))
                                Spacer(Modifier.width(7.dp))
                                if(item.kind != 0 && item.kind != 6) {
                                    AndroidView(factory={ ctx -> ImageView(ctx).apply {scaleType=ImageView.ScaleType.CENTER_CROP;importantForAccessibility=android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO}},
                                        modifier=Modifier.size(51.dp).clip(RoundedCornerShape(if(item.kind==3) 26.dp else 8.dp)).background(Color(h.panel)),
                                        update={ image -> if(item.kind==3)h.bindArtistImage(image,item.name) else h.loadThumb(image,item.track) })
                                    Spacer(Modifier.width(12.dp))
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(item.name, color=Color(if(current)h.accent else h.fg), fontSize=15.sp, fontFamily=font(h,500), maxLines=2, overflow=TextOverflow.Ellipsis, lineHeight=20.sp)
                                    if(item.sub.isNotBlank()) Text(item.sub+(if(item.kind in 2..5) " · "+item.number+" треков" else ""),
                                        color=Color(h.muted), fontSize=11.sp,fontFamily=font(h,400),maxLines=1,overflow=TextOverflow.Ellipsis)
                                }
                                Spacer(Modifier.width(8.dp))
                                if(item.kind==1&&item.track!=null)Text(h.format(item.track.duration),color=Color(h.muted),fontSize=11.sp)
                                else if(item.kind in 2..5)Text("›",color=Color(h.accent),fontSize=23.sp)
                            }
                        }
                    }
                }
            }
        }
        fun submit(items: List<DiscoverySearch.Result>) { searchItems=items.toList(); enabled=true }
        fun loading() { enabled=false }
    }

    @JvmStatic fun historySummary(h: MainActivity, duration: String, plays: String): ComposeView = ComposeView(h).apply {
        setContent {
            Scheme(h) {
                Row(Modifier.fillMaxWidth().padding(vertical=14.dp,horizontal=8.dp),verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(duration,color=Color(h.fg),fontFamily=font(h,500),fontSize=24.sp,maxLines=2)
                        Text("Время прослушивания",color=Color(h.muted),fontFamily=font(h,400),fontSize=11.sp,lineHeight=16.sp)
                    }
                    Box(Modifier.height(54.dp).width(0.5.dp).background(Color(h.muted).copy(alpha=.3f)))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(plays,color=Color(h.accent),fontFamily=font(h,500),fontSize=24.sp)
                        Text("Засчитано треков",color=Color(h.muted),fontFamily=font(h,400),fontSize=11.sp,lineHeight=16.sp)
                    }
                }
            }
        }
    }

    @JvmStatic fun historyChart(h: MainActivity, days: Array<String>, values: LongArray): ComposeView = ComposeView(h).apply {
        setContent {
            Scheme(h) {
                val max=values.maxOrNull()?.coerceAtLeast(1L) ?: 1L
                Row(Modifier.fillMaxWidth().padding(vertical=14.dp), horizontalArrangement=Arrangement.spacedBy(7.dp),verticalAlignment=Alignment.Bottom) {
                    days.forEachIndexed { index, day ->
                        val minutes=values.getOrElse(index){0L}/60000
                        val ratio=(values.getOrElse(index){0L}.toDouble()/max).toFloat().coerceIn(0f,1f)
                        Column(Modifier.weight(1f).semantics {contentDescription="$day, $minutes мин."},horizontalAlignment=Alignment.CenterHorizontally) {
                            Text(minutes.toString(),color=Color(h.muted),fontSize=10.sp)
                            Spacer(Modifier.height(5.dp))
                            Box(Modifier.height(102.dp).fillMaxWidth(),contentAlignment=Alignment.BottomCenter) {
                                Box(Modifier.height((4+94*ratio).dp).width(23.dp).clip(RoundedCornerShape(6.dp))
                                    .background(Brush.verticalGradient(listOf(Color(h.accent),Color(h.accent).copy(alpha=.38f)))))
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(day,color=Color(h.muted),fontSize=10.sp)
                        }
                    }
                }
            }
        }
    }

}
