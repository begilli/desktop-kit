package desktopkit.shell

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import desktopkit.TestShell
import desktopkit.components.DeskIcons
import desktopkit.components.fadingFoot
import desktopkit.sampleSpec
import desktopkit.screenshots.ShellScreenshotTest
import desktopkit.theme.DeskTheme
import desktopkit.theme.DesktopKitTheme
import desktopkit.theme.InputMode
import desktopkit.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The navigation's names in large text (2.11.0): the bottom bar's and the rail's labels are whole at every text
 * size (they said "Ana s…", "Belge…", "Daha …"), the sidebar's go on a second line between their words before they
 * are cut, and entries that no longer fit fade out over the foot. At the normal size nothing changes.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NavLabelsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun shell(widthClass: WidthClass, fontScale: Float, input: InputMode = InputMode.Touch, spec: ShellSpec = sampleSpec) {
        compose.runOnUiThread { compose.activity.actionBar?.hide() }
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                DesktopKitTheme(themeMode = ThemeMode.Dark, inputMode = input) {
                    Box(Modifier.fillMaxSize().background(DeskTheme.colors.background)) { TestShell(widthClass, spec = spec) }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun layoutOf(node: SemanticsNode): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(results)
        // an entry's name comes first; a sidebar entry's badge ("128") follows it
        return results.first()
    }

    private val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    /** The navigation's names as laid out, by their words. */
    private fun labels(): Map<String, TextLayoutResult> =
        compose.onAllNodes(tab).fetchSemanticsNodes().associate { node -> layoutOf(node).let { it.layoutInput.text.text to it } }

    /** Nothing cut, and no word broken over two lines. */
    private fun assertWhole(label: String, layout: TextLayoutResult) {
        // not hasVisualOverflow, which a line a fraction of a pixel wider or higher than its whole pixels sets too
        val last = layout.lineCount - 1
        assertFalse("$label ends in …", (0..last).any { layout.isLineEllipsized(it) })
        assertEquals("$label is cut", label.length, layout.getLineEnd(last, visibleEnd = true))
        val widest = (0..last).maxOf { layout.getLineRight(it) - layout.getLineLeft(it) }
        assertTrue("$label: $widest px in ${layout.size.width}", widest <= layout.size.width + 1f)
        (0 until layout.lineCount - 1).forEach { line ->
            assertTrue("$label breaks inside a word", label[layout.getLineEnd(line) - 1] == ' ' || label.getOrNull(layout.getLineEnd(line)) == ' ')
        }
    }

    private fun save(name: String) {
        val window = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(window.width, window.height, Bitmap.Config.ARGB_8888)
        compose.runOnIdle { window.draw(Canvas(bitmap)) }
        ShellScreenshotTest.save(name, bitmap)
    }

    private fun bottomBar(fontScale: Float): Map<String, TextLayoutResult> {
        shell(WidthClass.Compact, fontScale)
        val labels = labels()
        assertEquals(setOf("Ana sayfa", "Belgeler", "Müzik", "Videolar", "Daha fazla"), labels.keys)
        labels.forEach { (label, layout) ->
            assertWhole(label, layout)
            assertEquals("$label on one line", 1, layout.lineCount)
        }
        // all of them alike
        assertEquals(1, labels.values.map { it.layoutInput.style.fontSize }.toSet().size)
        return labels
    }

    @Test @Config(qualifiers = "tr-w360dp-h780dp-xhdpi")
    fun theBottomBarsLabelsAreAsTheyWereAtTheNormalSize() {
        val labels = bottomBar(1f)
        assertEquals("the caption's own size", 12f, labels.values.first().layoutInput.style.fontSize.value, 0f)
    }

    @Test @Config(qualifiers = "tr-w360dp-h780dp-xhdpi")
    fun theBottomBarsLabelsAreWholeAtTwiceTheSize() {
        val labels = bottomBar(2f)
        // 2 × 12 sp asked for; no more than 1.3 × 12 dp drawn, and less where five entries leave less room
        val drawn = labels.values.first().layoutInput.style.fontSize.value * 2f
        assertTrue("larger than normal, within the cap: $drawn dp", drawn > 12f && drawn <= 12f * NAV_LABEL_MAX_SCALE + 0.01f)
    }

    /**
     * A narrow split-screen window: five entries of 52 dp. No label is made smaller than the kit's smallest text to
     * fit; those with no room end in "…" as they did (with more of their letters), and a short one is whole.
     */
    @Test @Config(qualifiers = "tr-w260dp-h780dp-xhdpi")
    fun inANarrowWindowNoLabelIsSmallerThanTheSmallestText() {
        shell(WidthClass.Compact, 2f)
        val labels = labels()
        assertEquals(setOf("Ana sayfa", "Belgeler", "Müzik", "Videolar", "Daha fazla"), labels.keys)
        val sizes = labels.values.map { it.layoutInput.style.fontSize.value * 2f }.toSet()
        assertEquals("all alike: $sizes", 1, sizes.size)
        assertTrue("$sizes", sizes.single() >= 11f && sizes.single() <= 12f * NAV_LABEL_MAX_SCALE + 0.01f)
        assertWhole("Müzik", labels.getValue("Müzik"))
        assertTrue(labels.getValue("Daha fazla").isLineEllipsized(0))
        labels.values.forEach { assertEquals(1, it.lineCount) }
    }

    @Test @Config(qualifiers = "tr-w1000dp-h800dp-mdpi")
    fun theRailsLabelsAreWholeAtTwiceTheSize() {
        shell(WidthClass.Expanded, 2f)
        val labels = labels()
        assertEquals(setOf("Ana sayfa", "Belgeler", "Müzik", "Videolar", "Son", "Cihaz", "Ağ", "Daha fazla", "Ayarlar"), labels.keys)
        labels.forEach { (label, layout) -> assertWhole(label, layout) }
        // all of them alike, larger than normal and within the cap (a tablet's caption is 13 sp)
        val sizes = labels.values.map { it.layoutInput.style.fontSize.value * 2f }.toSet()
        assertEquals("$sizes", 1, sizes.size)
        assertTrue("$sizes", sizes.single() > 13f && sizes.single() <= 13f * NAV_LABEL_MAX_SCALE + 0.01f)
    }

    @Test @Config(qualifiers = "tr-w1000dp-h800dp-mdpi")
    fun theRailsLabelsAreAsTheyWereAtTheNormalSize() {
        shell(WidthClass.Expanded, 1f)
        val labels = labels()
        labels.forEach { (label, layout) ->
            assertWhole(label, layout)
            assertEquals("$label on one line", 1, layout.lineCount)
            // (on a tablet's window the shell sets text one sp larger: 12 + 1)
            assertEquals("the caption's own size", 13f, layout.layoutInput.style.fontSize.value, 0f)
        }
    }

    /**
     * A name of two words too long for the rail goes on a second line between them. One word wider than the rail at
     * its smallest size keeps to one line and ends in "…": it is not broken in two.
     */
    @Test @Config(qualifiers = "tr-w1000dp-h800dp-mdpi")
    fun aRailLabelIsNeverBrokenInsideAWord() {
        val spec = ShellSpec(
            appTitle = "Örnek",
            sections = listOf(NavSection(null, listOf(
                NavItem("home", "Ana sayfa", DeskIcons.Home),
                NavItem("playlists", "Çalma listeleri", DeskIcons.PlaylistAdd),
                NavItem("sync", "Eşzamanlamalarımızdakiler", DeskIcons.Convert),
            ))),
        )
        shell(WidthClass.Expanded, 2f, spec = spec)
        val labels = labels()
        val long = labels.getValue("Eşzamanlamalarımızdakiler")
        assertEquals(1, long.lineCount)
        assertTrue(long.isLineEllipsized(0))
        assertWhole("Ana sayfa", labels.getValue("Ana sayfa"))
        assertWhole("Çalma listeleri", labels.getValue("Çalma listeleri"))
        assertEquals(2, labels.getValue("Çalma listeleri").lineCount)
        save("expanded-rail-text-200-dark")
    }

    /** At the normal size, too, a name of two words wider than the rail is whole on two lines (it ended in "…"). */
    @Test @Config(qualifiers = "tr-w1000dp-h800dp-mdpi")
    fun aLongRailLabelIsWholeAtTheNormalSize() {
        val spec = ShellSpec(
            appTitle = "Örnek",
            sections = listOf(NavSection(null, listOf(
                NavItem("home", "Ana sayfa", DeskIcons.Home),
                NavItem("playlists", "Çalma listeleri", DeskIcons.PlaylistAdd),
            ))),
        )
        shell(WidthClass.Expanded, 1f, spec = spec)
        val labels = labels()
        assertWhole("Çalma listeleri", labels.getValue("Çalma listeleri"))
        assertEquals(2, labels.getValue("Çalma listeleri").lineCount)
        assertEquals(1, labels.getValue("Ana sayfa").lineCount)
        assertEquals("the caption's own size", 13f, labels.getValue("Çalma listeleri").layoutInput.style.fontSize.value, 0f)
    }

    @Test
    fun aLabelGrowsToItsCapAndNoWiderThanItsRoom() {
        val widths = listOf(40.dp, 60.dp)
        assertEquals(12.dp, navLabelSize(asked = 12.dp, base = 12.dp, widths, room = 86.dp))
        assertEquals(12.dp * NAV_LABEL_MAX_SCALE, navLabelSize(asked = 24.dp, base = 12.dp, widths, room = 86.dp))
        assertEquals(13.2f, navLabelSize(asked = 24.dp, base = 12.dp, widths, room = 66.dp).value, 0.01f)
        assertEquals("smaller than normal when asked", 10.dp, navLabelSize(asked = 10.dp, base = 12.dp, widths, room = 86.dp))
        // a little too little room: a little smaller
        assertEquals(11.6f, navLabelSize(asked = 12.dp, base = 12.dp, widths, room = 58.dp).value, 0.01f)
        assertEquals(11.6f, navLabelSize(asked = 24.dp, base = 12.dp, widths, room = 58.dp).value, 0.01f)
    }

    /** The kit's smallest text is 11: a label is not made smaller than that, whatever the room. */
    @Test
    fun aLabelIsNeverSmallerThanTheKitsSmallestText() {
        assertEquals(11.dp, NavLabelMin)
        // 60 dp at 12 is 55 dp at 11: that fits in 56, so the labels come down to 11.2
        assertEquals(11.2f, navLabelSize(asked = 12.dp, base = 12.dp, listOf(40.dp, 60.dp), room = 56.dp).value, 0.01f)
        // in 54 it does not fit even at 11: it ends in "…", and the other keeps its size
        assertEquals(12.dp, navLabelSize(asked = 12.dp, base = 12.dp, listOf(40.dp, 60.dp), room = 54.dp))
        // a pointer's caption is the smallest text already: it is not made smaller
        assertEquals(11.dp, navLabelSize(asked = 11.dp, base = 11.dp, listOf(40.dp, 60.dp), room = 58.dp))
        assertEquals("the floor never raises what was asked", 8.dp, navLabelSize(asked = 8.dp, base = 12.dp, listOf(40.dp, 60.dp), room = 20.dp))
    }

    /** A label with no room even at the smallest size ends in "…"; the others are not made small for it. */
    @Test
    fun aLabelThatCannotFitDoesNotShrinkTheOthers() {
        assertEquals(12.dp, navLabelSize(asked = 12.dp, base = 12.dp, listOf(40.dp, 60.dp, 200.dp), room = 80.dp))
        assertEquals(12.dp * NAV_LABEL_MAX_SCALE, navLabelSize(asked = 24.dp, base = 12.dp, listOf(40.dp, 60.dp, 200.dp), room = 80.dp))
        // 84 dp wide: 77 dp at 11 fits in 80, so all of them come down to it
        assertEquals(11.43f, navLabelSize(asked = 12.dp, base = 12.dp, listOf(40.dp, 60.dp, 84.dp), room = 80.dp).value, 0.01f)
        // none fits: as asked, within the cap
        assertEquals(12.dp, navLabelSize(asked = 12.dp, base = 12.dp, listOf(200.dp), room = 80.dp))
        assertEquals(12.dp, navLabelSize(asked = 12.dp, base = 12.dp, emptyList(), room = 80.dp))
    }

    /** Labels that fit at the size the system asks for get the style they were given, not a copy of it. */
    @Test @Config(qualifiers = "tr-w360dp-h780dp-xhdpi")
    fun whereTheLabelsFitTheStyleIsUntouched() {
        lateinit var given: TextStyle
        lateinit var fitting: TextStyle
        lateinit var squeezed: TextStyle
        compose.setContent {
            DesktopKitTheme(themeMode = ThemeMode.Dark, inputMode = InputMode.Touch) {
                given = DeskTheme.type.caption
                fitting = rememberNavLabelStyle(listOf("Müzik", "Daha fazla"), given, room = 86.dp, heaviest = FontWeight.Medium)
                // a little less room than the longer one takes: it comes down a little (12 → 11.4)
                val longer = rememberWidths(listOf("Daha fazla"), given.copy(fontWeight = FontWeight.Medium)).single()
                squeezed = rememberNavLabelStyle(listOf("Müzik", "Daha fazla"), given, room = longer * 0.95f, heaviest = FontWeight.Medium)
            }
        }
        compose.waitForIdle()
        assertSame(given, fitting)
        assertNotSame(given, squeezed)
        assertTrue(squeezed.fontSize.value < given.fontSize.value)
        // the line keeps its ratio to the size
        assertEquals(given.lineHeight.value / given.fontSize.value, squeezed.lineHeight.value / squeezed.fontSize.value, 0.001f)
    }

    // ------------------------------------------------------------------ sidebar

    @Test @Config(qualifiers = "tr-w1280dp-h800dp-mdpi")
    fun aLongSidebarNameTakesASecondLineInLargeText() {
        shell(WidthClass.Large, 2f, InputMode.Pointer)
        val labels = labels()
        val recent = labels.getValue("Son kullanılanlar")
        assertEquals(2, recent.lineCount)
        assertWhole("Son kullanılanlar", recent)
        // one word that does not fit beside its badge keeps to one line, as it did, and is not broken in two
        val downloads = labels.getValue("İndirilenler")
        assertEquals(1, downloads.lineCount)
        assertTrue(downloads.isLineEllipsized(0))
        assertEquals(1, labels.getValue("Ana sayfa").lineCount)
    }

    @Test @Config(qualifiers = "tr-w1280dp-h800dp-mdpi")
    fun atTheNormalSizeEachSidebarNameIsOnOneLineAndWhole() {
        shell(WidthClass.Large, 1f, InputMode.Pointer)
        labels().forEach { (label, layout) ->
            assertEquals("$label on one line", 1, layout.lineCount)
            assertWhole(label, layout)
        }
    }

    private val sidebar = hasAnyAncestor(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Kenar çubuğu"))
    private val rail = hasAnyAncestor(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Ana gezinme"))
    private val scrolls = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

    /** By touch in large text, in a short window, the sidebar's entries do not all fit: they fade out over the foot, and the last one is reached by scrolling. */
    @Test @Config(qualifiers = "tr-w1280dp-h520dp-mdpi")
    fun theSidebarInLargeTextShowsThatItScrolls() {
        shell(WidthClass.Large, 1.5f)
        val list = compose.onNode(scrolls and sidebar)
        assertTrue(list.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].let { it.value() == 0f && it.maxValue() > 0f })
        assertTrue("the entries end in the sidebar's colour", contrastAtFoot(list) < 8)
        save("large-short-touch-text-150-dark")
        compose.onNode(tab and hasText("İndirilenler")).performScrollTo()
        compose.waitForIdle()
        // the last entry is reached by scrolling, whole over the sidebar's foot
        val last = compose.onNode(tab and hasText("İndirilenler")).fetchSemanticsNode().boundsInWindow
        val foot = list.fetchSemanticsNode().boundsInWindow.bottom
        assertTrue("$last over $foot", last.bottom <= foot)
        assertTrue(list.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value() > 0f)
    }

    @Test @Config(qualifiers = "tr-w1000dp-h420dp-mdpi")
    fun theRailInAShortWindowShowsThatItScrolls() {
        shell(WidthClass.Expanded, 1.3f)
        val list = compose.onNode(scrolls and rail)
        assertTrue(list.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].let { it.value() == 0f && it.maxValue() > 0f })
        assertTrue("the entries end in the rail's colour", contrastAtFoot(list) < 8)
    }

    /** How far apart the pixels of [list]'s last line are, over its entries' icons and names: 0 when nothing shows there. */
    private fun contrastAtFoot(list: SemanticsNodeInteraction): Int {
        val bounds = list.fetchSemanticsNode().boundsInWindow
        val window = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(window.width, window.height, Bitmap.Config.ARGB_8888)
        compose.runOnIdle { window.draw(Canvas(bitmap)) }
        val y = bounds.bottom.toInt() - 1
        val greens = (bounds.left.toInt() + 8 until bounds.right.toInt() - 8).map { android.graphics.Color.green(bitmap.getPixel(it, y)) }
        return greens.max() - greens.min()
    }

    /** The fade is there while the column has more below, and gone at its end. */
    @Test @Config(qualifiers = "tr-w1280dp-h800dp-mdpi")
    fun aColumnsFootFadesOnlyWhileThereIsMoreBelow() {
        val scroll = ScrollState(0)
        compose.runOnUiThread { compose.activity.actionBar?.hide() }
        compose.setContent {
            Box(Modifier.size(100.dp).fadingFoot(scroll, 32.dp, Color.Black).verticalScroll(scroll)) {
                Box(Modifier.size(100.dp, 300.dp).background(Color.White))
            }
        }
        fun pixel(y: Int): Int {
            compose.waitForIdle()
            val window = compose.activity.window.decorView
            val bitmap = Bitmap.createBitmap(window.width, window.height, Bitmap.Config.ARGB_8888)
            compose.runOnIdle { window.draw(Canvas(bitmap)) }
            return android.graphics.Color.red(bitmap.getPixel(50, y))
        }
        assertEquals(255, pixel(60))
        assertTrue("faded at the foot", pixel(98) < 30)
        // 8 px from the end: only they fade
        compose.runOnIdle { scroll.dispatchRawDelta(192f) }
        assertEquals(255, pixel(90))
        compose.runOnIdle { scroll.dispatchRawDelta(1_000f) }
        assertEquals("the end is whole", 255, pixel(98))
    }
}
