package desktopkit.components

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import desktopkit.TestShell
import desktopkit.mediaSpec
import desktopkit.shell.WidthClass
import desktopkit.theme.DeskTheme
import desktopkit.theme.DesktopKitTheme
import desktopkit.theme.InputMode
import desktopkit.theme.LocalMotionTier
import desktopkit.theme.MotionTier
import desktopkit.theme.ThemeMode
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A scrolling text's decisions: whether it fits, wraps, scrolls or is cut; how many runs; how its edges fade. */
class ScrollingTextRulesTest {

    @Test
    fun aTextThatFitsStaysAndOneThatDoesNotScrolls() {
        assertEquals(TextFit.Whole, ScrollingTextRules.fit(100, 100, reduced = false) { false })
        assertEquals(TextFit.Scrolls, ScrollingTextRules.fit(101, 100, reduced = false) { false })
        // the lines it may wrap to come first
        assertEquals(TextFit.Whole, ScrollingTextRules.fit(180, 100, reduced = false) { true })
    }

    @Test
    fun withoutAnimationsNothingScrolls() {
        assertEquals(TextFit.Cut, ScrollingTextRules.fit(101, 100, reduced = true) { false })
        assertEquals(TextFit.Whole, ScrollingTextRules.fit(100, 100, reduced = true) { false })
        assertEquals(TextFit.Whole, ScrollingTextRules.fit(180, 100, reduced = true) { true })
    }

    @Test
    fun threeRunsWhileRunningNoneOtherwiseAndAllUnderThePointer() {
        assertEquals(3, ScrollingTextRules.runsLeft(running = true, hovered = false, done = 0))
        assertEquals(1, ScrollingTextRules.runsLeft(running = true, hovered = false, done = 2))
        assertEquals(0, ScrollingTextRules.runsLeft(running = true, hovered = false, done = 3))
        assertEquals(0, ScrollingTextRules.runsLeft(running = false, hovered = false, done = 0))
        assertEquals(3, ScrollingTextRules.runsLeft(running = false, hovered = true, done = 0))
        assertEquals(3, ScrollingTextRules.runsLeft(running = true, hovered = true, done = 3))
    }

    @Test
    fun theStartFadesOnlyOnItsWay() {
        assertEquals(0f, ScrollingTextRules.startFade(0f, 300f, 16f), 0f)
        assertEquals(0.5f, ScrollingTextRules.startFade(8f, 300f, 16f), 0.001f)
        assertEquals(1f, ScrollingTextRules.startFade(150f, 300f, 16f), 0f)
        // its second copy comes in whole, where the first one stood
        assertEquals(0f, ScrollingTextRules.startFade(300f, 300f, 16f), 0f)
    }
}

/**
 * A text as it stands and moves ([ScrollingText]): still at first, on its way after two seconds, three times round,
 * then at its start; again for another key and when it is running again; under the pointer also while it is not;
 * never with "Remove animations"; a screen reader's text is whole throughout.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "tr-w400dp-h300dp-mdpi")
class ScrollingTextTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var text by mutableStateOf(LONG)
    private var key by mutableStateOf("1")
    private var running by mutableStateOf(true)
    private var still by mutableStateOf(false)

    private fun show(lines: Int = 1, second: String? = null, tier: MotionTier = MotionTier.Timed) {
        compose.runOnUiThread { compose.activity.actionBar?.hide() }
        // the clock is the test's from the start: an infinite animation's frames run only so
        compose.mainClock.autoAdvance = false
        compose.setContent {
            DesktopKitTheme(themeMode = ThemeMode.Dark, inputMode = InputMode.Pointer) {
                CompositionLocalProvider(LocalScrollingTextStill provides { still }, LocalMotionTier provides tier) {
                    Box(Modifier.padding(40.dp)) {
                        Column(Modifier.width(200.dp)) {
                            val turns = rememberScrollingTextTurns()
                            ScrollingText(text, Modifier.testTag("text"), DeskTheme.type.bodyStrong, lines = lines, running = running, restartKey = key, turns = turns)
                            if (second != null) ScrollingText(second, Modifier.testTag("second"), DeskTheme.type.body, running = running, turns = turns)
                        }
                    }
                }
            }
        }
        repeat(5) { compose.mainClock.advanceTimeByFrame() }
        compose.waitForIdle()
    }

    /** What is drawn at [tag]. */
    private fun picture(tag: String = "text"): IntArray {
        compose.waitForIdle()
        val b = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot()
        val window = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(window.width, window.height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { window.draw(Canvas(bitmap)) }
        val w = b.width.value.toInt()
        val h = b.height.value.toInt()
        return IntArray(w * h).also { bitmap.getPixels(it, 0, w, b.left.value.toInt(), b.top.value.toInt(), w, h) }
    }

    private fun after(millis: Long) {
        compose.mainClock.advanceTimeBy(millis)
        compose.waitForIdle()
    }

    /** [change] seen by the composition before the clock moves on. */
    private fun change(change: () -> Unit) {
        compose.runOnUiThread {
            change()
            Snapshot.sendApplyNotifications()
        }
        compose.waitForIdle()
    }

    private fun assertRests(rest: IntArray, tag: String = "text") = assertArrayEquals(rest, picture(tag))

    private fun assertMoves(rest: IntArray, tag: String = "text") = assertFalse("$tag moved", rest.contentEquals(picture(tag)))

    private fun layoutOf(tag: String = "text"): TextLayoutResult {
        val layout = mutableListOf<TextLayoutResult>()
        val node = compose.onNodeWithTag(tag).fetchSemanticsNode()
        compose.runOnUiThread { node.config[SemanticsActions.GetTextLayoutResult].action!!(layout) }
        return layout.single()
    }

    /** How long one run of [LONG] takes: its width (measured on one line) and the gap, at 30 dp a second. */
    private fun runMillis(): Long = ((layoutOf().size.width + 48) / 30f * 1000).toLong()

    @Test
    fun itWaitsTwoSecondsGoesRoundThreeTimesAndRests() {
        show()
        val rest = picture()
        after(1_800)
        assertRests(rest)
        after(1_200)
        assertMoves(rest)
        val run = runMillis()
        // three runs, each after two seconds of rest, begun a second ago
        after(run - 400)
        assertRests(rest)
        after(2_400)
        assertMoves(rest)
        after(run + 2_600)
        assertMoves(rest)
        after(run + 1_000)
        assertRests(rest)
        after(20_000)
        assertRests(rest)
    }

    @Test
    fun aTextThatFitsNeverMoves() {
        text = "Neva Kâr"
        show()
        val rest = picture()
        after(5_000)
        assertRests(rest)
    }

    @Test
    fun notRunningItIsAtItsStartAndGoesAgainWhenItRunsAgain() {
        show()
        val rest = picture()
        after(4_000)
        assertMoves(rest)
        change { running = false }
        after(100)
        assertRests(rest)
        after(10_000)
        assertRests(rest)
        change { running = true }
        after(4_000)
        assertMoves(rest)
    }

    @Test
    fun anotherKeyStartsItAgain() {
        show()
        val rest = picture()
        after(60_000)
        assertRests(rest)
        change { key = "2" }
        after(100)
        assertRests(rest)
        after(4_000)
        assertMoves(rest)
    }

    @Test
    fun aPointerStartsItAlsoWhileNotRunningAndLeavingBringsItBack() {
        running = false
        show()
        val rest = picture()
        compose.onNodeWithTag("text").performMouseInput { moveTo(center) }
        after(200)
        assertRests(rest)
        after(1_000)
        assertMoves(rest)
        compose.onRoot().performMouseInput { moveTo(Offset(390f, 290f)) }
        after(100)
        assertRests(rest)
        after(5_000)
        assertRests(rest)
    }

    @Test
    fun coveredItKeepsStill() {
        still = true
        show()
        val rest = picture()
        after(5_000)
        assertRests(rest)
        // uncovered, it starts from its rest
        change { still = false }
        after(1_800)
        assertRests(rest)
        after(1_200)
        assertMoves(rest)
    }

    @Test
    fun theLineUnderItWaitsForItsTurn() {
        show(second = "Kudsi Erguner ve Ensemble al-Kindî ile birlikte")
        val title = picture()
        val line = picture("second")
        after(4_000)
        assertMoves(title)
        assertRests(line, "second")
        // the title is round: the line under it goes while the title rests
        after(runMillis())
        assertRests(title)
        assertMoves(line, "second")
    }

    @Test
    fun itWrapsBeforeItScrolls() {
        show(lines = 2)
        val b = compose.onNodeWithTag("text").getUnclippedBoundsInRoot()
        assertTrue("two lines: ${b.height}", b.height > 30.dp)
        val rest = picture()
        after(5_000)
        assertRests(rest)
    }

    @Test
    fun tooLongForTwoLinesItScrollsOnOne() {
        text = "$LONG, $LONG"
        show(lines = 2)
        val b = compose.onNodeWithTag("text").getUnclippedBoundsInRoot()
        assertTrue("one line: ${b.height}", b.height < 24.dp)
        val rest = picture()
        after(4_000)
        assertMoves(rest)
    }

    @Test
    fun itTakesTheRoomItIsGivenNotItsOwnWidth() {
        show()
        val b = compose.onNodeWithTag("text").getUnclippedBoundsInRoot()
        assertEquals(200.dp, b.width)
        // the words are laid out whole, on one line: nothing ends in "…"
        val layout = layoutOf()
        assertEquals(1, layout.lineCount)
        assertFalse(layout.isLineEllipsized(0))
        assertTrue("wider than its room: ${layout.size.width}", layout.size.width > 200)
    }

    @Test
    fun withRemoveAnimationsItKeepsStillAndEndsInDots() {
        show(tier = MotionTier.Reduced)
        val rest = picture()
        after(5_000)
        assertRests(rest)
        compose.onNodeWithTag("text").performMouseInput { moveTo(center) }
        after(2_000)
        assertRests(rest)
        val layout = layoutOf()
        assertTrue(layout.isLineEllipsized(0))
        assertTrue("within its room: ${layout.size.width}", layout.size.width <= 200)
    }

    @Test
    fun aScreenReaderHasTheWholeText() {
        show()
        compose.onNodeWithTag("text").assertTextEquals(LONG)
        after(4_000)
        compose.onNodeWithTag("text").assertTextEquals(LONG)
    }

    private companion object {
        const val LONG = "Sabaha Kadar (Canlı, Kadıköy Sahnesi 2019)"
    }
}

/**
 * [ScrollingText] in an [ExpandablePlayer]: the strip's texts keep still while the open player covers them, the
 * strip's copy on the sheet always, and the full player's until the sheet is up.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "tr-w411dp-h891dp-hdpi")
class ScrollingTextInPlayerTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var player: ExpandablePlayerState

    /** What the strip (and its copy on the sheet) and the full player were last told, by the order they compose in. */
    private val strip = mutableListOf<Boolean>()
    private val full = mutableListOf<Boolean>()

    private fun phone() {
        compose.runOnUiThread { compose.activity.actionBar?.hide() }
        compose.setContent {
            DesktopKitTheme(themeMode = ThemeMode.Dark, inputMode = InputMode.Touch) {
                player = rememberExpandablePlayerState()
                TestShell(
                    WidthClass.Compact,
                    startRoute = "music",
                    spec = mediaSpec,
                    bottomBar = {
                        ExpandablePlayer(
                            player,
                            mini = {
                                val still = LocalScrollingTextStill.current()
                                SideEffect { strip += still }
                                ScrollingText("Sabaha Kadar (Canlı, Kadıköy Sahnesi 2019)", Modifier.padding(16.dp))
                            },
                            full = {
                                val still = LocalScrollingTextStill.current()
                                SideEffect { full += still }
                                ScrollingText("Sabaha Kadar (Canlı, Kadıköy Sahnesi 2019)", Modifier.padding(16.dp).testTag("full-text"))
                            },
                            modifier = Modifier.testTag("mini"),
                        )
                    },
                ) { route, _ -> Text("screen-$route") }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun theStripScrollsOnlyWhileItIsInSight() {
        phone()
        assertEquals("collapsed: the strip is in sight", listOf(false), strip.takeLast(1))
        assertTrue("nothing of the full player yet", full.isEmpty())
        strip.clear()
        compose.onNodeWithTag("mini").performClick()
        compose.waitForIdle()
        assertTrue(player.isExpanded)
        assertEquals(1f, player.progress)
        // the strip under the sheet and its copy on the sheet were both told to keep still
        assertTrue("the strip keeps still under the open player: $strip", strip.isNotEmpty() && strip.all { it })
        assertEquals("up, the full player's text may go", false, full.last())
        assertTrue("while the sheet rose it kept still: $full", full.first())
    }

    @Test
    fun backOnTheStripItMayGoAgain() {
        phone()
        compose.onNodeWithTag("mini").performClick()
        compose.waitForIdle()
        strip.clear()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertFalse(player.isExpanded)
        assertEquals(false, strip.last())
    }
}
