package io.github.secnewt.reader.ui

import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.secnewt.reader.engine.Block
import io.github.secnewt.reader.engine.NodeRef
import io.github.secnewt.reader.engine.TapKind
import io.github.secnewt.reader.reader.Footer
import io.github.secnewt.reader.reader.ReaderController
import io.github.secnewt.reader.reader.ReaderPrefs
import io.github.secnewt.reader.reader.ReaderState
import io.github.secnewt.reader.speech.ListenState
import io.github.secnewt.reader.speech.Playback
import io.github.secnewt.reader.speech.ReadAloud
import io.github.secnewt.ui.NewtFonts
import io.github.secnewt.ui.NewtTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlin.math.roundToInt

/** Connects the overlay to the controller and the saved text size. */
@Composable
fun ReaderRoute(controller: ReaderController, prefs: ReaderPrefs, readAloud: ReadAloud) {
    val state by controller.state.collectAsState()
    val listen by readAloud.state.collectAsState()
    var scale by remember { mutableFloatStateOf(prefs.textScale) }
    NewtTheme {
        ReaderScreen(
            state = state,
            textScale = scale,
            onTextScale = {
                scale = it
                prefs.textScale = it
            },
            onTap = controller::tap,
            onClose = controller::close,
            onNearEnd = { controller.nearEnd() },
            onLoadMore = controller::loadMore,
            onJumpDone = controller::jumpDone,
            listen = listen,
            listenActions = remember(readAloud) {
                ListenActions(readAloud::start, readAloud::pause, readAloud::resume, readAloud::next, readAloud::back, readAloud::stop)
            },
        )
    }
}

/** What the read-aloud buttons do. [start] gets the first block on screen. */
class ListenActions(
    val start: (Int) -> Unit = {},
    val pause: () -> Unit = {},
    val resume: () -> Unit = {},
    val next: () -> Unit = {},
    val back: () -> Unit = {},
    val stop: () -> Unit = {},
)

@Composable
fun ReaderScreen(
    state: ReaderState,
    textScale: Float,
    onTextScale: (Float) -> Unit,
    onTap: (NodeRef, TapKind) -> Unit,
    onClose: () -> Unit,
    onNearEnd: () -> Unit,
    onLoadMore: () -> Unit,
    onJumpDone: () -> Unit,
    listen: ListenState = ListenState(),
    listenActions: ListenActions = ListenActions(),
    textSizeOpen: Boolean = false,
) {
    val list = rememberLazyListState()
    val nearEnd by rememberUpdatedState(onNearEnd)
    val currentScale by rememberUpdatedState(textScale)

    LaunchedEffect(state.jumpTo) {
        state.jumpTo?.let {
            list.scrollToItem(it)
            onJumpDone()
        }
    }
    // "Near the end" = the last three items are on screen.
    LaunchedEffect(list) {
        snapshotFlow {
            val info = list.layoutInfo
            info.totalItemsCount > 0 && (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 3
        }.distinctUntilChanged().filter { it }.collect { nearEnd() }
    }
    // Keep the block being read on screen.
    LaunchedEffect(listen.current) {
        val current = listen.current ?: return@LaunchedEffect
        val info = list.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == current }
        val whole = item != null && item.offset >= info.viewportStartOffset && item.offset + item.size <= info.viewportEndOffset
        if (!whole) list.animateScrollToItem(current)
    }
    // The screen stays on while reading aloud.
    val view = LocalView.current
    val reading = listen.playback != Playback.IDLE
    DisposableEffect(view, reading) {
        view.keepScreenOn = reading
        onDispose { view.keepScreenOn = false }
    }

    // The top bar slides away as you scroll down the page and comes back as soon as you scroll up,
    // following the finger (no animation). It stays put with TalkBack on, while the text-size panel
    // is open, and while there's a message or loading bar to see.
    var sizeOpen by remember { mutableStateOf(textSizeOpen) }
    val message = state.message ?: listen.message
    val pinned = rememberTouchExploration() || sizeOpen || state.busy || message != null
    val pinnedNow by rememberUpdatedState(pinned)
    var barHeight by remember { mutableIntStateOf(0) }
    var barOffset by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(pinned) { if (pinned) barOffset = 0f }
    val slide = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!pinnedNow) barOffset = (barOffset + available.y).coerceIn(-barHeight.toFloat(), 0f)
                return Offset.Zero
            }
        }
    }
    val barShown = barOffset > -barHeight / 2f

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            val keys = remember(state.blocks) { itemKeys(state.blocks) }
            val density = LocalDensity.current
            val barHeightDp = with(density) { barHeight.toDp() }
            val playerOpen = listen.playback == Playback.PLAYING || listen.playback == Playback.PAUSED
            // Clipped, so the bar slides off the page rather than up behind the status bar.
            Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().nestedScroll(slide)) {
                // Reader's own text size, on top of the phone's; the bars stay normal size.
                CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * textScale)) {
                    LazyColumn(
                        state = list,
                        modifier = Modifier.fillMaxSize().pinchToScale({ currentScale }, onTextScale),
                        // Room at the top for the bar, and at the bottom so Listen never hides the last lines.
                        contentPadding = PaddingValues(
                            start = 20.dp,
                            top = barHeightDp + 20.dp,
                            end = 20.dp,
                            bottom = if (playerOpen) 20.dp else 96.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        // Keys keep the reader's place when a load puts text above it (see Merge.placeNew).
                        items(state.blocks.size, key = { keys[it] }) { i ->
                            val beingRead = i == listen.current
                            Box(if (beingRead) Modifier.beingRead() else Modifier) { BlockView(state.blocks[i], onTap) }
                        }
                        item { FooterView(state.footer, onLoadMore) }
                    }
                }
                Column(
                    Modifier.fillMaxWidth()
                        .onSizeChanged { barHeight = it.height }
                        .graphicsLayer { translationY = barOffset }
                        .background(MaterialTheme.colorScheme.background)
                        // Read first by TalkBack, though it's drawn over the page.
                        .semantics {
                            isTraversalGroup = true
                            traversalIndex = -1f
                        },
                ) {
                    TopBar(state.title, sizeOpen, { sizeOpen = !sizeOpen }, onClose)
                    if (sizeOpen) TextSizePanel(textScale, onTextScale)
                    if (state.busy) {
                        LinearProgressIndicator(Modifier.fillMaxWidth().semantics { contentDescription = "Loading" })
                    }
                    message?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(16.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
                // Listen steps aside with the bar while you read down the page; back with it, or at the end.
                val showListen = barShown || pinned || !list.canScrollForward
                if (!playerOpen && state.blocks.isNotEmpty() && showListen) {
                    ListenButton(
                        starting = listen.playback == Playback.STARTING,
                        onClick = { listenActions.start(list.firstVisibleItemIndex) },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                    )
                }
            }
            if (playerOpen) PlayerBar(listen.playback == Playback.PAUSED, listenActions)
        }
    }
}

/** True while TalkBack (or another touch-exploration reader) is on. */
@Composable
private fun rememberTouchExploration(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(AccessibilityManager::class.java) }
    var on by remember { mutableStateOf(manager?.isTouchExplorationEnabled == true) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { on = it }
        manager?.addTouchExplorationStateChangeListener(listener)
        onDispose { manager?.removeTouchExplorationStateChangeListener(listener) }
    }
    return on
}

/** ✕ to close, the page's title, and Aa for text size. */
@Composable
private fun TopBar(title: String, sizeOpen: Boolean, onSize: () -> Unit, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        BarAction(onClose, Modifier.semantics { contentDescription = "Close Reader" }) {
            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(28.dp))
        }
        Text(
            title.ifBlank { "Newt Reader" },
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = NewtFonts.Display),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp).semantics { heading() },
        )
        BarAction(
            onSize,
            Modifier.semantics {
                contentDescription = "Text size"
                stateDescription = if (sizeOpen) "Open" else "Closed"
            },
            lit = sizeOpen,
        ) {
            Text("Aa", style = MaterialTheme.typography.titleLarge.copy(fontFamily = NewtFonts.Display))
        }
    }
}

/** A plain 56 dp top-bar action; lit (a soft fill) while what it opens is open. */
@Composable
private fun BarAction(onClick: () -> Unit, modifier: Modifier, lit: Boolean = false, content: @Composable () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
            .clip(CircleShape)
            .background(if (lit) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp),
    ) { content() }
}

/** A− · 150% · A+, under the top bar while Aa is open. */
@Composable
private fun TextSizePanel(scale: Float, onScale: (Float) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SoftButton({ onScale(ReaderPrefs.stepped(scale, up = false)) }, Modifier.semantics { contentDescription = "Smaller text" }) {
            Text("A−", style = MaterialTheme.typography.titleMedium)
        }
        Text(
            "${(scale * 100).roundToInt()}%",
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = NewtFonts.Mono),
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        SoftButton({ onScale(ReaderPrefs.stepped(scale, up = true)) }, Modifier.semantics { contentDescription = "Bigger text" }) {
            Text("A+", style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** The block being read: a thick gradient outline drawn just outside it, so the text doesn't move. */
@Composable
private fun Modifier.beingRead(): Modifier {
    val brush = Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary))
    return semantics { stateDescription = "Being read aloud" }.drawWithContent {
        drawContent()
        val out = 8.dp.toPx()
        drawRoundRect(
            brush,
            topLeft = Offset(-out, -out),
            size = Size(size.width + 2 * out, size.height + 2 * out),
            cornerRadius = CornerRadius(12.dp.toPx()),
            style = Stroke(3.dp.toPx()),
        )
    }
}

@Composable
private fun ListenButton(starting: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilledButton(onClick = onClick, enabled = !starting, modifier = modifier) {
        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(28.dp))
        Text(if (starting) "Starting…" else "Listen", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

/**
 * Back, Pause or Resume, Next, Stop on one calm strip; only Pause/Resume is filled. Each keeps its
 * word. Two rows when the phone's text is large.
 */
@Composable
private fun PlayerBar(paused: Boolean, actions: ListenActions) {
    val back = @Composable { m: Modifier -> PlayerButton(Icons.Filled.SkipPrevious, "Back", "Back: read the block before", m, actions.back) }
    val toggle = @Composable { m: Modifier ->
        if (paused) {
            PlayerButton(Icons.Filled.PlayArrow, "Resume", null, m, actions.resume, filled = true)
        } else {
            PlayerButton(Icons.Filled.Pause, "Pause", null, m, actions.pause, filled = true)
        }
    }
    val next = @Composable { m: Modifier -> PlayerButton(Icons.Filled.SkipNext, "Next", "Next: skip to the next block", m, actions.next) }
    val stop = @Composable { m: Modifier -> PlayerButton(Icons.Filled.Stop, "Stop", "Stop: stop reading aloud", m, actions.stop) }
    val gap = Arrangement.spacedBy(8.dp)
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        val padding = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
        if (LocalDensity.current.fontScale >= 1.5f) {
            Column(padding, verticalArrangement = gap) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = gap) {
                    back(Modifier.weight(1f))
                    toggle(Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = gap) {
                    next(Modifier.weight(1f))
                    stop(Modifier.weight(1f))
                }
            }
        } else {
            Row(padding, horizontalArrangement = gap) {
                back(Modifier.weight(1f))
                toggle(Modifier.weight(1f))
                next(Modifier.weight(1f))
                stop(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PlayerButton(
    icon: ImageVector,
    label: String,
    description: String?,
    modifier: Modifier,
    onClick: () -> Unit,
    filled: Boolean = false,
) {
    val talk = if (description != null) Modifier.semantics { contentDescription = description } else Modifier
    val content = @Composable {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(28.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        }
    }
    val padding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
    if (filled) {
        FilledButton(onClick, modifier.heightIn(min = 64.dp).then(talk), contentPadding = padding) { content() }
    } else {
        // Plain: no fill or outline of its own, just the strip behind it. Full text color, not the dimmer default.
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier.heightIn(min = 64.dp).then(talk)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(role = Role.Button, onClick = onClick)
                    .padding(padding),
            ) { content() }
        }
    }
}

@Composable
private fun FooterView(footer: Footer, onLoadMore: () -> Unit) {
    when (footer) {
        Footer.NONE -> Spacer(Modifier.height(1.dp))
        Footer.LOADING -> Text("Loading more…", style = readingStyle())
        Footer.LOAD_MORE -> ReaderButton("Load more", TapKind.FOLLOW, onClick = onLoadMore)
        Footer.END -> Text("That's everything this app is showing.", style = readingStyle())
    }
}

/** Two-finger pinch changes Reader's text size; one finger still scrolls. */
private fun Modifier.pinchToScale(current: () -> Float, onScale: (Float) -> Unit) = pointerInput(Unit) {
    awaitEachGesture {
        var scale = current()
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.count { it.pressed } >= 2) {
                val zoom = event.calculateZoom()
                if (zoom != 1f) {
                    scale = (scale * zoom).coerceIn(ReaderPrefs.MIN_SCALE, ReaderPrefs.MAX_SCALE)
                    onScale(scale)
                    event.changes.forEach { it.consume() }
                }
            }
        } while (event.changes.any { it.pressed })
    }
}

/** A key per block, unique even when a block repeats ("Share" under every post): its key and how many came before. */
internal fun itemKeys(blocks: List<Block>): List<String> {
    val counts = HashMap<String, Int>()
    return blocks.map { b ->
        val n = counts.merge(b.key, 1, Int::plus)!!
        "${b.key}#$n"
    }
}
