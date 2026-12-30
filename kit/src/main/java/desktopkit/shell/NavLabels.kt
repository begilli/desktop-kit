package desktopkit.shell

import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import desktopkit.theme.DeskType

/** How far the labels of the bottom bar and the rail grow with the system's text size: the room of an entry does not grow with it. */
internal const val NAV_LABEL_MAX_SCALE = 1.3f

/**
 * The smallest a label gets where a window leaves its entry too little room: the kit's smallest text (DESIGN.md: no
 * text is under the pointer set's caption). What is longer still ends in "…".
 */
internal val NavLabelMin: Dp get() = DeskType.Pointer.caption.fontSize.value.dp

/** The widths of [texts] in [style] at the system's normal text size. */
@Composable
internal fun rememberWidths(texts: List<String>, style: TextStyle): List<Dp> {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val real = LocalDensity.current
    return remember(measurer, texts, style, real.density) {
        val plain = Density(real.density, 1f)
        with(plain) { texts.map { measurer.measure(it, style, softWrap = false, maxLines = 1, density = plain).size.width.toDp() } }
    }
}

/**
 * [style] for the [labels] of a bar's entries, [room] wide each: they grow with the system's text size up to
 * [NAV_LABEL_MAX_SCALE] and no further than the longest one stays whole, all of them alike (at a large text size the
 * bar said "Ana s…", "Belge…", "Daha …"); where the room is less still they come down as far as [NavLabelMin].
 * [wraps]: a label goes on a second line between its words, so only its words need the room. [heaviest]: the weight
 * a label is drawn in at its widest (the chosen entry's), if not [style]'s own.
 *
 * Where the labels fit at the size the system asks for, [style] comes back as it is: nothing changes for them.
 */
@Composable
internal fun rememberNavLabelStyle(labels: List<String>, style: TextStyle, room: Dp, wraps: Boolean = false, heaviest: FontWeight? = null): TextStyle {
    val density = LocalDensity.current
    val texts = remember(labels, wraps) { if (wraps) labels.flatMap { it.split(' ') } else labels }
    val widths = rememberWidths(texts, if (heaviest == null) style else style.copy(fontWeight = heaviest))
    return remember(style, widths, room, density) {
        val base = style.fontSize.value.dp
        val asked = with(density) { style.fontSize.toDp() }
        val size = navLabelSize(asked, base, widths, room)
        if (size == asked) {
            style
        } else {
            // the line keeps its ratio to the size (a style without a line height of its own keeps none)
            val ratio = if (style.lineHeight.isSp && style.fontSize.value > 0f) style.lineHeight.value / style.fontSize.value else Float.NaN
            with(density) { style.copy(fontSize = size.toSp(), lineHeight = if (ratio.isNaN()) style.lineHeight else (size * ratio).toSp()) }
        }
    }
}

/**
 * The labels' size: [asked] by the system's text size, at most [NAV_LABEL_MAX_SCALE] times [base], and the widest of
 * them ([widths], at [base]) within [room]; never under [smallest] (the kit's smallest text), unless [base] or
 * [asked] itself is. A label that has no room even at the smallest size is left out of the reckoning: it ends in
 * "…", and the others are not made small for it.
 */
internal fun navLabelSize(asked: Dp, base: Dp, widths: List<Dp>, room: Dp, smallest: Dp = NavLabelMin): Dp {
    val cap = minOf(asked, base * NAV_LABEL_MAX_SCALE)
    val floor = minOf(asked, base, smallest)
    val widest = widths.filter { it * (floor / base) <= room }.maxOrNull() ?: return cap
    val fits = if (widest > 0.dp) base * (room / widest) else cap
    return minOf(cap, fits).coerceAtLeast(floor)
}

/**
 * For a label that may take two lines: it takes the second one only between its words. Where one of its words alone
 * is wider than the room, the label keeps to one line and ends in "…", instead of breaking inside the word
 * ("İndirilenl", "er"). [style] is the label's at its widest (the chosen entry's weight).
 */
@Composable
internal fun rememberWholeWords(text: String, style: TextStyle): Modifier {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current
    val whole = LocalTextStyle.current.merge(style)
    val widestWord = remember(text, whole, density, measurer) {
        text.split(' ').maxOf { measurer.measure(it, whole, softWrap = false, maxLines = 1, density = density).size.width }
    }
    return remember(widestWord) {
        Modifier.layout { measurable, constraints ->
            val broken = constraints.hasBoundedWidth && widestWord > constraints.maxWidth
            // one line's height: the text then ends in "…" on that line
            val line = if (broken) measurable.maxIntrinsicHeight(Constraints.Infinity).coerceIn(constraints.minHeight, constraints.maxHeight) else 0
            val placeable = measurable.measure(if (broken) constraints.copy(maxHeight = line) else constraints)
            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        }
    }
}
