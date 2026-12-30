package desktopkit.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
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

/** A segmented choice too wide for its row goes on more lines, in order, and never cuts an option ([segmentLines]). */
class SegmentLinesTest {

    @Test
    fun optionsThatFitStayOnOneLine() {
        assertEquals(listOf(0..3), segmentLines(listOf(80, 70, 90, 60), maxWidth = 306, gap = 2))
    }

    @Test
    fun theOutputRowOfAPhoneWraps() {
        // "Otomatik · AAudio · Bit-perfect · USB DAC" at a phone's width: two by two, not three and one
        assertEquals(listOf(0..1, 2..3), segmentLines(listOf(96, 80, 104, 92), maxWidth = 300, gap = 2))
        assertEquals(listOf(0..1, 2..3), segmentLines(listOf(120, 100, 130, 110), maxWidth = 250, gap = 2))
        // two by two would not fit: as many on each line as fit
        assertEquals(listOf(0..1, 2..2, 3..3), segmentLines(listOf(120, 100, 130, 110), maxWidth = 240, gap = 2))
        // three options on two lines: two, then one
        assertEquals(listOf(0..1, 2..2), segmentLines(listOf(90, 120, 110), maxWidth = 260, gap = 2))
    }

    @Test
    fun anOptionWiderThanTheRowHasALineOfItsOwn() {
        assertEquals(listOf(0..0, 1..1, 2..2), segmentLines(listOf(50, 400, 50), maxWidth = 300, gap = 2))
    }

    @Test
    fun nothingToLayOut() {
        assertEquals(emptyList<IntRange>(), segmentLines(emptyList(), maxWidth = 300, gap = 2))
        assertEquals(emptyList<IntRange>(), segmentLines(emptyList(), maxWidth = Constraints.Infinity, gap = 2))
    }

    @Test
    fun aWidthWithNoEndHoldsThemAll() {
        assertEquals(listOf(0..3), segmentLines(listOf(120, 100, 130, 110), maxWidth = Constraints.Infinity, gap = 2))
    }
}

/**
 * [SegmentedChoice] in the room it has (2.11.0): options that fit stand side by side at their own widths, as they
 * always did; options that do not go on more lines, each filling the width, and none ends in "…"; with `squeeze`
 * those that miss the width by a little stay on one line.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "tr-w411dp-h891dp-hdpi")
class SegmentedChoiceLinesTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val output = listOf(1 to "Otomatik", 2 to "AAudio", 3 to "Bit-perfect", 4 to "USB DAC")
    private var chosen by mutableIntStateOf(1)
    private var squeeze by mutableStateOf(false)

    private fun show(input: InputMode = InputMode.Touch, content: @Composable () -> Unit) {
        compose.setContent {
            DesktopKitTheme(themeMode = ThemeMode.Dark, inputMode = input) { Column { content() } }
        }
        compose.waitForIdle()
    }

    private fun bounds(text: String): DpRect = compose.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot()

    /** An option's own bounds: the selectable box around its label. */
    private fun option(text: String): DpRect = compose.onNodeWithText(text).getUnclippedBoundsInRoot()

    private fun layoutOf(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!.invoke(results)
        return results.single()
    }

    private fun assertWhole(text: String) {
        val layout = layoutOf(text)
        assertFalse("$text ends in …", (0 until layout.lineCount).any { layout.isLineEllipsized(it) })
        assertEquals("$text is cut", text.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
    }

    private fun assertClose(message: String, expected: Dp, actual: Dp) = assertEquals(message, expected.value, actual.value, 0.5f)

    @Test
    fun optionsThatFitStandSideBySideAtTheirOwnWidths() {
        show { SegmentedChoice(listOf(1 to "Açık", 2 to "Koyu", 3 to "OLED"), chosen, { chosen = it }, Modifier.testTag("choice")) }
        val control = compose.onNodeWithTag("choice").getUnclippedBoundsInRoot()
        val options = listOf("Açık", "Koyu", "OLED").map { option(it) }
        assertEquals("on one line", 1, options.map { it.top }.toSet().size)
        // the control is as wide as its options, the gaps between them and its own frame: it does not fill the row
        val own = options.fold(0.dp) { sum, o -> sum + o.width } + 2.dp * 2 + 2.dp * 2
        assertClose("$control", own, control.width)
        assertTrue("narrower than the window: $control", control.width < 300.dp)
        // an option is its label and 12 dp on either side
        assertClose("Koyu", bounds("Koyu").width + 24.dp, option("Koyu").width)
    }

    @Test
    fun optionsThatDoNotFitGoOnTwoLinesThatFillTheWidth() {
        show { SegmentedChoice(output, chosen, { chosen = it }, Modifier.width(300.dp).testTag("choice")) }
        val control = compose.onNodeWithTag("choice").getUnclippedBoundsInRoot()
        val options = output.map { option(it.second) }
        output.forEach { assertWhole(it.second) }
        // two by two, in order
        assertEquals(options[0].top, options[1].top)
        assertEquals(options[2].top, options[3].top)
        assertTrue("the second line is under the first", options[2].top >= options[0].bottom)
        assertTrue(options[0].right <= options[1].left && options[2].right <= options[3].left)
        // each line fills the width, inside the control's frame
        assertClose("the control fills its row", 300.dp, control.width)
        assertClose("first line", control.left + 2.dp, options[0].left)
        assertClose("first line", control.right - 2.dp, options[1].right)
        assertClose("second line", control.left + 2.dp, options[2].left)
        assertClose("second line", control.right - 2.dp, options[3].right)
    }

    @Test
    fun anOptionOfTheSecondLineIsChosenAsAnyOther() {
        chosen = 1
        show { SegmentedChoice(output, chosen, { chosen = it }, Modifier.width(300.dp)) }
        compose.onNodeWithText("USB DAC").performClick()
        compose.waitForIdle()
        assertEquals(4, chosen)
        compose.onNodeWithText("USB DAC").assertIsSelected()
    }

    @Test
    fun aLabelWiderThanTheWholeWidthWrapsWithinItsOption() {
        val long = "Albümün kendi düzeyine göre eşitle"
        show { SegmentedChoice(listOf(1 to "Kapalı", 2 to long, 3 to "Parça"), 1, {}, Modifier.width(220.dp).testTag("choice")) }
        assertWhole(long)
        assertEquals(2, layoutOf(long).lineCount)
        val control = compose.onNodeWithTag("choice").getUnclippedBoundsInRoot()
        // on a line of its own, as wide as the control lets it be
        assertTrue(option("Kapalı").bottom <= option(long).top && option(long).bottom <= option("Parça").top)
        assertClose("the long option fills its line", control.width - 4.dp, option(long).width)
    }

    /** Three options that miss a 276 dp row by a little: on two lines as they are, on one with less room beside their labels. */
    @Test
    fun squeezedOptionsThatMissTheWidthByALittleStayOnOneLine() {
        val gain = listOf(1 to "Kapalı", 2 to "Parçaya göre", 3 to "Albüme göre")
        show { SegmentedChoice(gain, 1, {}, Modifier.width(276.dp).testTag("choice"), squeeze = squeeze) }
        // as they are: more than one line
        val plain = gain.map { option(it.second) }
        assertTrue("the plain ones need a second line: $plain", plain.map { it.top }.toSet().size > 1)
        // squeezed: one line, whole, filling the width
        compose.runOnUiThread { squeeze = true }
        compose.waitForIdle()
        val squeezed = gain.map { option(it.second) }
        assertEquals("$squeezed", 1, squeezed.map { it.top }.toSet().size)
        gain.forEach { assertWhole(it.second) }
        val control = compose.onNodeWithTag("choice").getUnclippedBoundsInRoot()
        assertClose("fills the width", 276.dp, control.width)
        assertClose("from the frame's start", control.left + 2.dp, squeezed.first().left)
        assertClose("to the frame's end", control.right - 2.dp, squeezed.last().right)
        // less room beside a label than the 12 dp it has otherwise, and no less than 8 dp
        gain.forEach { (_, label) ->
            val beside = (option(label).width - bounds(label).width) / 2
            assertTrue("$label: $beside", beside >= 8.dp - 0.5.dp && beside < 12.dp)
        }
    }

    @Test
    fun squeezedOptionsThatFitStandAsThePlainOnes() {
        val theme = listOf(1 to "Açık", 2 to "Koyu", 3 to "OLED")
        show { SegmentedChoice(theme, 1, {}, Modifier.testTag("choice"), squeeze = squeeze) }
        val plain = compose.onNodeWithTag("choice").getUnclippedBoundsInRoot()
        val plainOptions = theme.map { option(it.second) }
        compose.runOnUiThread { squeeze = true }
        compose.waitForIdle()
        val squeezed = compose.onNodeWithTag("choice").getUnclippedBoundsInRoot()
        assertEquals(plain, squeezed)
        assertEquals(plainOptions, theme.map { option(it.second) })
        assertClose("Koyu", bounds("Koyu").width + 24.dp, option("Koyu").width)
    }

    @Test
    fun squeezedOptionsThatDoNotFitEvenSoGoOnMoreLines() {
        show { SegmentedChoice(output, 1, {}, Modifier.width(240.dp), squeeze = true) }
        val options = output.map { option(it.second) }
        output.forEach { assertWhole(it.second) }
        assertTrue("more than one line: $options", options.map { it.top }.toSet().size > 1)
        // on more lines the options have all of their room again
        assertTrue(option("AAudio").width - bounds("AAudio").width >= 24.dp - 0.5.dp)
    }

    /** No options yet (a list still loading), also where the width has no end: an empty frame, as the row it was. */
    @Test
    fun withNoOptionsItIsAnEmptyFrame() {
        show {
            SegmentedChoice(emptyList<Pair<Int, String>>(), 1, {}, Modifier.testTag("bounded"))
            Row(Modifier.horizontalScroll(rememberScrollState())) { SegmentedChoice(emptyList<Pair<Int, String>>(), 1, {}, Modifier.testTag("endless")) }
            Row(Modifier.height(IntrinsicSize.Min)) { SegmentedChoice(emptyList<Pair<Int, String>>(), 1, {}, Modifier.testTag("intrinsic")) }
        }
        listOf("bounded", "endless", "intrinsic").forEach { tag ->
            val frame = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot()
            assertClose(tag, 4.dp, frame.width)
            assertClose(tag, 4.dp, frame.height)
        }
    }

    /** Where the width has no end (a row that scrolls sideways) the options stand side by side, however many. */
    @Test
    fun inARowThatScrollsSidewaysTheOptionsStayOnOneLine() {
        show { Row(Modifier.width(200.dp).horizontalScroll(rememberScrollState())) { SegmentedChoice(output, 1, {}, squeeze = squeeze) } }
        assertEquals(1, output.map { option(it.second).top }.toSet().size)
        output.forEach { assertWhole(it.second) }
        assertClose("AAudio", bounds("AAudio").width + 24.dp, option("AAudio").width)
    }

    /** A height the app gives holds the options within the frame, on one line and on two, as it held the row's. */
    @Test
    fun theOptionsKeepWithinAHeightTheyAreGiven() {
        show {
            SegmentedChoice(listOf(1 to "Açık", 2 to "Koyu"), 1, {}, Modifier.height(36.dp).testTag("low"))
            SegmentedChoice(output, 1, {}, Modifier.width(300.dp).height(70.dp).testTag("two lines"))
        }
        val low = compose.onNodeWithTag("low").getUnclippedBoundsInRoot()
        listOf("Açık", "Koyu").forEach { assertTrue("$it: ${option(it)} in $low", option(it).top >= low.top && option(it).bottom <= low.bottom) }
        val two = compose.onNodeWithTag("two lines").getUnclippedBoundsInRoot()
        output.forEach { (_, label) -> assertTrue("$label: ${option(label)} in $two", option(label).top >= two.top && option(label).bottom <= two.bottom) }
    }

    @Test
    fun byPointerTooTheOptionsGoOnMoreLines() {
        show(InputMode.Pointer) { SegmentedChoice(output, 1, {}, Modifier.width(200.dp)) }
        val options = output.map { option(it.second) }
        output.forEach { assertWhole(it.second) }
        assertEquals(2, options.map { it.top }.toSet().size)
    }
}
