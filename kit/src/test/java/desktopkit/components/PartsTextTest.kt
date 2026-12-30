package desktopkit.components

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import desktopkit.theme.DeskTheme
import desktopkit.theme.DesktopKitTheme
import desktopkit.theme.InputMode
import desktopkit.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A line of parts breaks between two of them, without the dot; a path is shortened from its beginning. */
class PartLinesTest {

    /** A letter is one pixel wide. */
    private fun lines(width: Int, vararg parts: String) = partLines(parts.toList(), width) { it.length }

    @Test
    fun oneLineWhereItFits() {
        assertEquals(listOf("Hafta içi · 07:30–09:00 · 1 sa 30 dk"), lines(36, "Hafta içi", "07:30–09:00", "1 sa 30 dk"))
        assertEquals(emptyList<String>(), lines(36))
    }

    @Test
    fun noLineEndsOrBeginsWithTheDot() {
        assertEquals(listOf("Hafta içi · 07:30–09:00", "1 sa 30 dk"), lines(35, "Hafta içi", "07:30–09:00", "1 sa 30 dk"))
        assertEquals(listOf("Hafta içi", "07:30–09:00", "1 sa 30 dk"), lines(12, "Hafta içi", "07:30–09:00", "1 sa 30 dk"))
    }

    @Test
    fun aPartWiderThanTheLineHasItToItself() {
        assertEquals(listOf("Barış Manço ve Kurtalan Ekspres", "3:00 · 6 MB"), lines(14, "Barış Manço ve Kurtalan Ekspres", "3:00", "6 MB"))
    }

    @Test
    fun aPartWithDotsOfItsOwnIsTakenApartOnlyWhereItMustBe() {
        assertEquals(listOf("Sezen Aksu", "2:00 · 4 MB"), lines(17, "Sezen Aksu", "2:00 · 4 MB"))
        assertEquals(listOf("Radyo", "1:30:00", "129 MB"), lines(12, "Radyo", "1:30:00 · 129 MB"))
    }

    @Test
    fun aPathLosesItsFoldersNeverItsName() {
        val path = "Şebnem Ağaoğlu/Gece Yolcusu/07 Şafak.opus"
        fun within(room: Int) = shortPath(path) { it.length <= room }
        assertEquals(path, within(41))
        assertEquals("…/Gece Yolcusu/07 Şafak.opus", within(40))
        assertEquals("…/07 Şafak.opus", within(27))
        assertEquals("07 Şafak.opus", within(13))
        assertEquals("07 Şafak.opus", within(5))
        assertEquals("tek.opus", shortPath("tek.opus") { false })
    }
}

/** [PartsText] and [PathText] as they are laid out in a narrow column, and [DeskButton]'s `edge`. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "tr-w411dp-h891dp-mdpi")
class PartsTextTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun show(content: @Composable () -> Unit) {
        compose.runOnUiThread { compose.activity.actionBar?.hide() }
        compose.setContent {
            DesktopKitTheme(themeMode = ThemeMode.Dark, inputMode = InputMode.Touch) { Column { content() } }
        }
        compose.waitForIdle()
    }

    /** The one text under [tag], as it is laid out. */
    private fun layoutUnder(tag: String): TextLayoutResult {
        val node = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text) and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true).fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(results)
        return results.single()
    }

    private fun TextLayoutResult.lines(): List<String> = (0 until lineCount).map { layoutInput.text.text.substring(getLineStart(it), getLineEnd(it, visibleEnd = true)) }

    @Test
    fun partsThatFitAreOneLine() {
        show { PartsText(listOf("Hafta içi", "07:30–09:00", "1 sa 30 dk"), Modifier.width(360.dp).testTag("parts")) }
        assertEquals(listOf("Hafta içi · 07:30–09:00 · 1 sa 30 dk"), layoutUnder("parts").lines())
    }

    @Test
    fun inANarrowColumnTheLineBreaksBetweenTwoPartsAndTheDotGoes() {
        show { PartsText(listOf("Hafta içi", "07:30–09:00", "1 sa 30 dk"), Modifier.width(170.dp).testTag("parts")) }
        val lines = layoutUnder("parts").lines()
        assertEquals(listOf("Hafta içi · 07:30–09:00", "1 sa 30 dk"), lines)
        lines.forEach { assertFalse("\"$it\" ends or begins with the dot", it.trim().startsWith("·") || it.trim().endsWith("·")) }
    }

    @Test
    fun moreLinesThanAllowedEndInDots() {
        show { PartsText(listOf("Hafta içi", "07:30–09:00", "1 sa 30 dk"), Modifier.width(90.dp).testTag("parts"), maxLines = 2) }
        val layout = layoutUnder("parts")
        assertEquals(2, layout.lineCount)
        assertTrue(layout.isLineEllipsized(1))
    }

    @Test
    fun aPathKeepsItsEndOnTwoLines() {
        val path = "/storage/2A1F-0C33/Müzik/Şebnem Ağaoğlu/Gece Yolcusu (2019, yeniden düzenlenmiş baskı)/07 Şafak.opus"
        show {
            PathText(path, Modifier.width(240.dp).testTag("short"))
            PathText(path, Modifier.width(1_200.dp).testTag("whole"))
        }
        val short = layoutUnder("short")
        val shown = short.layoutInput.text.text
        assertTrue("$shown: at most two lines", short.lineCount <= 2)
        assertTrue(shown, shown.startsWith("…/") && shown.endsWith("07 Şafak.opus"))
        assertTrue("$shown is the end of the path", path.endsWith(shown.removePrefix("…")))
        assertEquals(path, layoutUnder("whole").layoutInput.text.text)
    }

    /** A plain button's edge in the colour it is given; without one, the theme's strong border as always. */
    @Test
    fun aButtonsEdgeTakesTheColourItIsGiven() {
        val mark = Color(0xFFFF00FF)
        var strong = Color.Unspecified
        show {
            strong = DeskTheme.colors.borderStrong
            Box(Modifier.background(DeskTheme.colors.background).padding(8.dp)) {
                Column {
                    DeskButton("Aç", {}, Modifier.testTag("plain"))
                    DeskButton("Aç", {}, Modifier.testTag("edged"), edge = mark)
                }
            }
        }
        val window = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(window.width, window.height, Bitmap.Config.ARGB_8888)
        compose.runOnIdle { window.draw(Canvas(bitmap)) }
        // the middle of a button's left edge
        fun edgeOf(tag: String): Int {
            val b = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot()
            return bitmap.getPixel(b.left.value.toInt(), ((b.top + b.bottom) / 2).value.toInt())
        }
        assertEquals(mark.toArgb(), edgeOf("edged"))
        assertEquals(strong.toArgb(), edgeOf("plain"))
    }
}
