package desktopkit.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import desktopkit.theme.DeskTheme

/** What parts the parts of a line: "Hafta içi · 07:30–09:00 · 1 sa 30 dk". */
private const val DOT = " · "

/**
 * [parts] on one line, parted by dots ("Hafta içi · 07:30–09:00 · 1 sa 30 dk"): a row's second line of facts. Where
 * they do not fit (a 360 dp phone, large text) the line breaks between two parts and the dot there goes: no line ends
 * or begins with one, and a time, a length or a size is never split. A part wider than the whole width wraps within
 * itself. More than [maxLines] lines end in "…".
 *
 * It reads its own width to decide (a `BoxWithConstraints`): give it a width that does not depend on its content
 * (`Modifier.weight(1f)` in a row, `fillMaxWidth()`), and do not place it where a parent asks for intrinsic sizes.
 */
@Composable
fun PartsText(
    parts: List<String>,
    modifier: Modifier = Modifier,
    style: TextStyle = DeskTheme.type.labelSmall,
    color: Color = DeskTheme.colors.textSecondary,
    maxLines: Int = Int.MAX_VALUE,
) {
    BoxWithConstraints(modifier) {
        val measurer = rememberTextMeasurer()
        // as the Text below has it
        val whole = LocalTextStyle.current.merge(style)
        val width = constraints.maxWidth
        val text = remember(parts, whole, width, measurer) {
            partLines(parts, width) { measurer.measure(it, whole, softWrap = false, maxLines = 1).size.width }.joinToString("\n")
        }
        Text(text, style = style, color = color, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * [parts] by line: on each as many as fit in [width] with a dot between them, [measure] giving a line's width. A part
 * may hold dots of its own ("2:00 · 4 MB"): it stays together where it has a line's room, and is taken apart where it
 * has not.
 */
internal fun partLines(parts: List<String>, width: Int, measure: (String) -> Int): List<String> {
    val lines = mutableListOf<String>()
    for (part in parts.flatMap { if (DOT in it && measure(it) > width) it.split(DOT) else listOf(it) }) {
        val longer = lines.lastOrNull()?.let { it + DOT + part }
        if (longer != null && measure(longer) <= width) lines[lines.lastIndex] = longer else lines += part
    }
    return lines
}

/**
 * A file's [path] on [maxLines] lines at most: a longer one loses folders from its beginning
 * ("…/Gece Yolcusu/07 Şafak.opus"), since its end says which file it is. The file's own name is always whole, on as
 * many lines as it takes.
 *
 * It reads its own width to decide, as [PartsText] does: the same two cautions hold.
 */
@Composable
fun PathText(
    path: String,
    modifier: Modifier = Modifier,
    style: TextStyle = DeskTheme.type.labelSmall,
    color: Color = DeskTheme.colors.textSecondary,
    maxLines: Int = 2,
) {
    BoxWithConstraints(modifier) {
        val measurer = rememberTextMeasurer()
        val whole = LocalTextStyle.current.merge(style)
        val width = constraints.maxWidth
        val text = remember(path, whole, width, maxLines, measurer) {
            shortPath(path) { measurer.measure(it, whole, constraints = Constraints(maxWidth = width)).lineCount <= maxLines }
        }
        Text(text, style = style, color = color)
    }
}

/** [path], or as much of its end as [fits] with "…/" before it; at the least the file's name. */
internal fun shortPath(path: String, fits: (String) -> Boolean): String {
    if (fits(path)) return path
    var rest = path
    while ('/' in rest) {
        rest = rest.substringAfter('/')
        if ('/' !in rest) break
        val shown = "…/$rest"
        if (fits(shown)) return shown
    }
    return "…/$rest".takeIf(fits) ?: rest
}
