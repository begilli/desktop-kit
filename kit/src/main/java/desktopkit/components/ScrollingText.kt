package desktopkit.components

import android.text.TextDirectionHeuristics
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import desktopkit.theme.DeskTheme
import desktopkit.theme.LocalMotionTier
import desktopkit.theme.MotionTier
import kotlin.math.min
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** How a text stands in the room it has ([ScrollingTextRules.fit]). */
internal enum class TextFit {
    /** On one line, or on the lines it may wrap to. */
    Whole,

    /** Too long for them: it scrolls. */
    Scrolls,

    /** Too long, and nothing moves (the system's "Remove animations"): it wraps to its lines and ends in "…". */
    Cut,
}

/** The rules of a [ScrollingText], free of Compose so that they can be tested on their own. */
internal object ScrollingTextRules {
    /** How many times a text goes round before it rests at its start; under the pointer as many again. */
    const val RUNS = 3

    /** How long the start of the text rests before each run. */
    const val REST_MS = 2_000L

    /** With a pointer over it, the first run starts this soon. */
    const val HOVER_REST_MS = 300L

    /** How far it goes in a second, in dp: a walking pace, slow enough to read. */
    const val SPEED_DP = 30f

    /** Between the end of the text and its second copy. */
    val GAP = 48.dp

    /** The soft edges the text goes under. */
    val FADE = 16.dp

    /** How a text [natural] px wide stands in [room] px; [wraps]: whether the lines it may take hold it; [reduced]: "Remove animations". */
    fun fit(natural: Int, room: Int, reduced: Boolean, wraps: () -> Boolean): TextFit = when {
        natural <= room || wraps() -> TextFit.Whole
        reduced -> TextFit.Cut
        else -> TextFit.Scrolls
    }

    /** The runs still to make: under the pointer all of them, running what is left of them, otherwise none. */
    fun runsLeft(running: Boolean, hovered: Boolean, done: Int): Int = when {
        hovered -> RUNS
        running -> (RUNS - done).coerceAtLeast(0)
        else -> 0
    }

    /** How much of the edge the text leaves by has faded, 0..1, [at] px into a run of [span]: none at the start, which is whole. */
    fun startFade(at: Float, span: Float, fade: Float): Float = (min(at, span - at) / fade).coerceIn(0f, 1f)
}

/**
 * One text's way: where it is, and how many runs it has made. Its [play] is started again whenever what it shows,
 * [ScrollingText]'s `running` or the pointer changes, and goes on from where the text is.
 */
@Stable
internal class TextRun {
    /** How far the text has gone, in px. */
    var offset by mutableFloatStateOf(0f)
        private set

    var done = 0
        private set

    private var wasHovered = false

    /** Back at its start, its runs to make again. */
    fun rest() {
        offset = 0f
        done = 0
        wasHovered = false
    }

    /**
     * The runs of [span] px at [speed] px a millisecond: [ScrollingTextRules.RUNS] while it is [running], each after
     * the start has rested; under the pointer sooner, also when not running or done. Left by the pointer or no longer
     * running, the text is back at its start. The [turns] are the lines' that scroll together: one goes at a time.
     */
    suspend fun play(running: Boolean, hovered: Boolean, span: Float, speed: Float, turns: ScrollingTextTurns) {
        if (!hovered && (wasHovered || !running)) offset = 0f
        if (!hovered && !running) done = 0
        wasHovered = hovered
        var rest = if (hovered) ScrollingTextRules.HOVER_REST_MS else ScrollingTextRules.REST_MS
        repeat(ScrollingTextRules.runsLeft(running, hovered, done)) {
            // caught on its way by the pointer it goes on
            if (offset == 0f) delay(rest)
            turns.mutex.withLock { run(span, speed) }
            if (!hovered) done++
            rest = ScrollingTextRules.REST_MS
        }
    }

    /** To the second copy, which stands where the text started. An infinite animation's frames: a test's clock does not wait on them. */
    private suspend fun run(span: Float, speed: Float) {
        var last = -1L
        while (offset < span) {
            withInfiniteAnimationFrameMillis { now ->
                if (last >= 0) offset = min(span, offset + (now - last) * speed)
                last = now
            }
        }
        offset = 0f
    }
}

/**
 * The turns of the [ScrollingText]s that name one thing (a title and the artist under it): given the same turns
 * they scroll one after the other, the first line first, instead of all at once.
 */
@Stable
class ScrollingTextTurns {
    internal val mutex = Mutex()
}

@Composable
fun rememberScrollingTextTurns(): ScrollingTextTurns = remember { ScrollingTextTurns() }

/**
 * Whether the [ScrollingText]s here keep still, asked while something covers them or they are not yet in sight:
 * [ExpandablePlayer] says so for its strip under the open player, for the strip's copy on its way and for the full
 * player until it is up.
 */
internal val LocalScrollingTextStill = compositionLocalOf<() -> Boolean> { { false } }

/** What [ScrollingText] found while it was laid out. */
@Stable
private class TextPlace {
    var fit by mutableStateOf(TextFit.Whole)
    var natural by mutableIntStateOf(0)
}

/**
 * A text that is shown whole: where it does not fit it scrolls, instead of ending in "…" (the name of what plays in
 * a player's strip, a file's name in a narrow panel). It wraps to [lines] first and scrolls, on one line, only when
 * they do not hold it either.
 *
 * It waits two seconds, goes round to its second copy at a walking pace, three times, then rests at its start with
 * a soft edge where it goes on. It does so again for another [restartKey] (the next track by the same artist: the
 * words stay, what they name does not) and when [running] turns true again; while [running] is false it rests at
 * its start (a paused player). A pointer over it, or over what it is in ([hovered]: a row, a card), starts it
 * whether it is running or not, sooner, and leaving brings it back. Lines given the same [turns] scroll in turn.
 *
 * With the system's "Remove animations" nothing scrolls: the text wraps to its [lines] and ends in "…". A screen
 * reader and the tests have one text, the whole of it. At rest (as in a screenshot: a test's clock does not run the
 * scroll) it is the text from its start. `Modifier.basicMarquee` is not used: it neither heeds "Remove animations"
 * nor wraps first, and it does not stop where a pause and the pointer ask it to.
 *
 * Not for the rows of a list or a table, where many of them moving at once would be noise: those keep their "…".
 * Inside an [ExpandablePlayer] it keeps still while its side is covered or on its way.
 */
@Composable
fun ScrollingText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = DeskTheme.type.body,
    color: Color = DeskTheme.colors.text,
    lines: Int = 1,
    running: Boolean = true,
    restartKey: Any? = text,
    hovered: Boolean = false,
    turns: ScrollingTextTurns = rememberScrollingTextTurns(),
) {
    val reduced = LocalMotionTier.current == MotionTier.Reduced
    val whole = LocalTextStyle.current.merge(style)
    val measurer = rememberTextMeasurer(cacheSize = 2)
    val place = remember { TextPlace() }
    val run = remember(text, restartKey) { TextRun() }
    val hover = remember { MutableInteractionSource() }
    val over by hover.collectIsHoveredAsState()
    val inSight = !LocalScrollingTextStill.current()
    // a text written from the right starts at the right and goes the other way
    val fromRight = remember(text) { startsAtRight(text) }
    val (gap, speed) = with(LocalDensity.current) { ScrollingTextRules.GAP.toPx() to ScrollingTextRules.SPEED_DP.dp.toPx() / 1_000f }
    val scrolls = place.fit == TextFit.Scrolls
    val span = place.natural + gap
    val pointed = hovered || over
    LaunchedEffect(run, scrolls, inSight, running, pointed, span, speed, turns) {
        if (scrolls && inSight) run.play(running, pointed, span, speed, turns) else run.rest()
    }
    Text(
        text,
        style = style,
        color = color,
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .hoverable(hover)
            // a layer of its own: a frame of the scroll draws the text again, not what it lies on
            .graphicsLayer { clip = place.fit == TextFit.Scrolls }
            .drawWithContent {
                if (place.fit == TextFit.Scrolls) drawScrolling(run.offset, place.natural, gap, fromRight) { this@drawWithContent.drawContent() } else drawContent()
            }
            .layout { measurable, constraints ->
                val room = constraints.maxWidth
                val natural = if (constraints.hasBoundedWidth) measurable.maxIntrinsicWidth(Constraints.Infinity) else 0
                val fit = ScrollingTextRules.fit(natural, room, reduced) { lines > 1 && measurer.holds(text, whole, room, lines) }
                val scrolling = fit == TextFit.Scrolls
                val placeable = measurable.measure(if (scrolling) constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity) else constraints)
                layout(if (scrolling) room else placeable.width, placeable.height) {
                    // told once it is placed: a parent that only asks for its size does not start it
                    place.natural = natural
                    place.fit = fit
                    placeable.place(0, 0)
                }
            },
    )
}

/** Whether [lines] lines of [room] px hold the whole of [text]. */
private fun TextMeasurer.holds(text: String, style: TextStyle, room: Int, lines: Int): Boolean =
    !measure(text, style, TextOverflow.Clip, maxLines = lines, constraints = Constraints(maxWidth = room)).hasVisualOverflow

/** Whether [text] is written from the right (Arabic, Hebrew): its first strong letter says so. */
private fun startsAtRight(text: String): Boolean =
    TextDirectionHeuristics.FIRSTSTRONG_LTR.isRtl(text, 0, text.length)

/**
 * The text [natural] px wide, [at] px on its way, and its second copy [gap] px after it; both edges soften it, the one
 * it leaves by only while it is on its way. The fade is cut out of the text itself, so it is right on any ground (a
 * bar's glass, a player's backdrop).
 */
private fun DrawScope.drawScrolling(at: Float, natural: Int, gap: Float, fromRight: Boolean, text: DrawScope.() -> Unit) {
    val canvas = drawContext.canvas
    val span = natural + gap
    val base = if (fromRight) size.width - natural else 0f
    val way = if (fromRight) 1f else -1f
    val fade = ScrollingTextRules.FADE.toPx().coerceAtMost(size.width / 3f)
    canvas.saveLayer(Rect(Offset.Zero, size), Paint())
    translate(left = base + way * at) { text() }
    if (at > 0f) translate(left = base + way * (at - span)) { text() }
    val start = ScrollingTextRules.startFade(at, span, fade)
    fadeEdge(left = !fromRight, fade, start)
    fadeEdge(left = fromRight, fade, 1f)
    canvas.restore()
}

/** Fades what is drawn towards the [left] or the right edge over [fade] px, by [amount]. */
private fun DrawScope.fadeEdge(left: Boolean, fade: Float, amount: Float) {
    if (amount <= 0f) return
    val edge = Color.Black.copy(alpha = 1f - amount)
    val from = if (left) 0f else size.width - fade
    val brush = Brush.horizontalGradient(if (left) listOf(edge, Color.Black) else listOf(Color.Black, edge), startX = from, endX = from + fade)
    drawRect(brush, Offset(from, 0f), Size(fade, size.height), blendMode = BlendMode.DstIn)
}
