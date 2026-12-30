package desktopkit.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import desktopkit.theme.DesktopKitTheme
import desktopkit.theme.InputMode
import desktopkit.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import androidx.compose.ui.input.InputMode as ComposeInputMode

/**
 * A setting's explanation behind its ⓘ ([SettingRow]'s `info`, [InfoButton], [InfoText]): closed at first, opened and
 * closed in place by a button that names what it explains and says its state; the row's state line stays; the ⓘ never
 * lies on the control, sends no control under its label, and breaks no word.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "tr-w390dp-h844dp-hdpi")
class SettingRowInfoTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val explanation = "Sonraki parça, çalanın sonunun üstüne girer."

    private fun show(input: InputMode = InputMode.Touch, content: @Composable () -> Unit) {
        compose.setContent {
            DesktopKitTheme(themeMode = ThemeMode.Dark, inputMode = input) { Column { content() } }
        }
    }

    private fun state(text: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, text)

    private fun button(title: String) = compose.onNodeWithContentDescription("$title: açıklama")

    @Test
    fun theExplanationIsClosedUntilTheButtonOpensIt() {
        show { SettingRow("Çapraz geçiş", subtitle = "Şu an: 4 sn", info = explanation) }
        compose.onNodeWithText(explanation).assertDoesNotExist()
        compose.onNodeWithText("Şu an: 4 sn").assertExists()
        button("Çapraz geçiş")
            .assert(state("Gizli"))
            .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.Expand))
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)

        button("Çapraz geçiş").performClick()
        compose.onNodeWithText(explanation).assertExists()
        compose.onNodeWithText("Şu an: 4 sn").assertExists()
        button("Çapraz geçiş").assert(state("Gösteriliyor")).assert(SemanticsMatcher.keyIsDefined(SemanticsActions.Collapse))

        button("Çapraz geçiş").performClick()
        compose.onNodeWithText(explanation).assertDoesNotExist()
        button("Çapraz geçiş").assert(state("Gizli"))
    }

    @Test
    fun aScreenReaderExpandsAndCollapsesIt() {
        show { SettingRow("Çapraz geçiş", info = explanation) }
        button("Çapraz geçiş").performSemanticsAction(SemanticsActions.Expand)
        compose.onNodeWithText(explanation).assertExists()
        button("Çapraz geçiş").performSemanticsAction(SemanticsActions.Collapse)
        compose.onNodeWithText(explanation).assertDoesNotExist()
    }

    @Test
    fun aRowWithoutAnExplanationHasNoButton() {
        show { SettingRow("Tek kanal", subtitle = "Kapalı") }
        compose.onNodeWithContentDescription("Tek kanal: açıklama").assertDoesNotExist()
    }

    @Test
    fun theOpenExplanationIsUnderItsRowAndAboveTheNextOne() {
        show {
            SettingRow("Çapraz geçiş", Modifier.width(328.dp), info = explanation) { DeskSwitch(false, {}) }
            SettingRow("Tek kanal", Modifier.width(328.dp))
        }
        button("Çapraz geçiş").performClick()
        val text = compose.onNodeWithText(explanation).getUnclippedBoundsInRoot()
        val title = compose.onNodeWithText("Çapraz geçiş").getUnclippedBoundsInRoot()
        val next = compose.onNodeWithText("Tek kanal").getUnclippedBoundsInRoot()
        assertTrue("$title, $text, $next", title.bottom <= text.top && text.bottom <= next.top)
        // its box is as wide as the row; the words stand 12 dp inside it on either side
        assertEquals(12.dp, text.left)
        assertEquals(316.dp, text.right)
    }

    @Test
    fun underItsTitleAWideControlStaysClearOfTheButton() {
        show {
            SettingRow("Çıkış", Modifier.width(328.dp).testTag("row"), info = explanation) {
                SegmentedChoice(listOf(1 to "Otomatik", 2 to "AAudio", 3 to "Bit-perfect", 4 to "USB DAC"), 1, {}, Modifier.testTag("control"))
            }
        }
        val info = button("Çıkış").getUnclippedBoundsInRoot()
        val control = compose.onNodeWithTag("control").getUnclippedBoundsInRoot()
        assertTrue("the ⓘ ($info) lies on the control ($control)", info.bottom <= control.top)
        // at the end of the title's line, its sign at the row's edge (the target reaches past it)
        val row = compose.onNodeWithTag("row").getUnclippedBoundsInRoot()
        assertTrue("the ⓘ ($info) is not at the end of the row ($row)", info.right > row.right && info.right - row.right < 16.dp)
    }

    @Test
    fun besideItsLabelTheButtonFollowsTheTitle() {
        show {
            SettingRow("Tek kanal", Modifier.width(328.dp), info = explanation) {
                DeskSwitch(false, {}, Modifier.testTag("control"))
            }
        }
        val info = button("Tek kanal").getUnclippedBoundsInRoot()
        val title = compose.onNodeWithText("Tek kanal").getUnclippedBoundsInRoot()
        val control = compose.onNodeWithTag("control").getUnclippedBoundsInRoot()
        assertTrue("$title then $info then $control", title.right <= info.left && info.right <= control.left)
    }

    @Test
    fun onALineWithoutAControlTheButtonEndsTheLine() {
        show { SettingRow("Çapraz geçiş", Modifier.width(328.dp).testTag("row"), subtitle = "Şu an: 4 sn", info = explanation) }
        val info = button("Çapraz geçiş").getUnclippedBoundsInRoot()
        val row = compose.onNodeWithTag("row").getUnclippedBoundsInRoot()
        assertTrue("the ⓘ ($info) is not at the end of the row ($row)", info.right > row.right && info.right - row.right < 16.dp)
    }

    /** The part of the ⓘ's target that reaches past the row's end takes a finger as the rest of it does. */
    @Test
    fun theButtonsWholeTargetWorksAlsoWhereItReachesPastTheRow() {
        show {
            Box(Modifier.padding(horizontal = 20.dp)) {
                SettingRow("Çapraz geçiş", Modifier.width(288.dp).testTag("row"), subtitle = "Şu an: 4 sn", info = explanation)
            }
        }
        val row = compose.onNodeWithTag("row").getUnclippedBoundsInRoot()
        val info = button("Çapraz geçiş").getUnclippedBoundsInRoot()
        assertTrue("the ⓘ ($info) reaches past the row ($row)", info.right - row.right >= 8.dp)
        // 3 dp inside the target's own end: past the row's
        button("Çapraz geçiş").performTouchInput { click(Offset(width - 3.dp.toPx(), height / 2f)) }
        compose.onNodeWithText(explanation).assertExists()
        button("Çapraz geçiş").performTouchInput { click(Offset(3.dp.toPx(), height / 2f)) }
        compose.onNodeWithText(explanation).assertDoesNotExist()
    }

    @Test
    fun onALineThatOpensSomethingTheButtonFollowsTheTitleAndBothWork() {
        var opened = 0
        show {
            SettingRow("Hesap", Modifier.width(328.dp).testTag("row"), subtitle = "Gmail", onClick = { opened++ }, info = explanation)
        }
        val info = button("Hesap").getUnclippedBoundsInRoot()
        // (the line is one button: its words are the line's own, so the title is asked for unmerged)
        val title = compose.onNodeWithText("Hesap", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val row = compose.onNodeWithTag("row").getUnclippedBoundsInRoot()
        // the chevron ends the line, the ⓘ follows the label
        assertTrue("$title then $info within $row", title.right <= info.left && info.right < row.right)
        button("Hesap").performClick()
        compose.onNodeWithText(explanation).assertExists()
        assertEquals("the ⓘ did not open the line's page", 0, opened)
        compose.onNodeWithText("Hesap").performClick()
        assertEquals(1, opened)
    }

    /** A 360 dp phone's card: with the ⓘ, too, the control stays at the end of the title's line, and no word breaks. */
    @Test
    fun onAPhoneTheControlStaysOnTheTitlesLine() {
        val titles = listOf("Kütüphane denetimi", "Dinlenenleri sil", "Ekran dışına kaydırılınca durdurulsun", "Kulaklık düğmesine basma yok sayılsın")
        show {
            titles.forEach { title ->
                SettingRow(title, Modifier.width(296.dp).testTag("row $title"), info = explanation) { DeskSwitch(false, {}, Modifier.testTag("control $title")) }
            }
        }
        titles.forEach { title ->
            val row = compose.onNodeWithTag("row $title").getUnclippedBoundsInRoot()
            val control = compose.onNodeWithTag("control $title").getUnclippedBoundsInRoot()
            val label = compose.onNodeWithText(title)
            val words = label.getUnclippedBoundsInRoot()
            val info = button(title).getUnclippedBoundsInRoot()
            assertEquals("$title: the control ends the line", row.right.value, control.right.value, 1f)
            assertTrue("$title ($words): the control ($control) is under it", control.top < words.bottom && words.top < control.bottom)
            assertTrue("$title ($words) then $info then $control", words.right <= info.left && info.right <= control.left)
            val lines = mutableListOf<TextLayoutResult>()
            label.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!.invoke(lines)
            val layout = lines.single()
            (0 until layout.lineCount - 1).forEach { line -> assertEquals("$title breaks inside a word", ' ', title[layout.getLineEnd(line) - 1]) }
        }
    }

    /** A control that needs the whole line still goes under the title, the ⓘ at the title's end. */
    @Test
    fun aControlThatLeavesTheTitleNoRoomGoesUnderIt() {
        show {
            SettingRow("ReplayGain", Modifier.width(296.dp), info = explanation) {
                SegmentedChoice(listOf(1 to "Kapalı", 2 to "Parçaya göre", 3 to "Albüme göre"), 1, {}, Modifier.testTag("control"))
            }
        }
        val title = compose.onNodeWithText("ReplayGain").getUnclippedBoundsInRoot()
        assertTrue(compose.onNodeWithTag("control").getUnclippedBoundsInRoot().top >= title.bottom)
    }

    /** By keyboard the ⓘ comes where it is read, before the control: beside the label, and with the control under it. */
    @OptIn(ExperimentalComposeUiApi::class, ExperimentalTestApi::class)
    @Test
    fun tabReachesTheButtonBeforeTheControlAndEnterOpensIt() {
        lateinit var inputModeManager: InputModeManager
        show(InputMode.Pointer) {
            inputModeManager = LocalInputModeManager.current
            DeskButton("Önce", {}, Modifier.testTag("before"))
            SettingRow("Tek kanal", Modifier.width(328.dp), info = explanation) { DeskButton("Seç", {}, Modifier.testTag("beside")) }
            SettingRow("Çıkış", Modifier.width(200.dp), info = explanation) { DeskButton("Bir çıkış aygıtı seç…", {}, Modifier.width(180.dp).testTag("under")) }
        }
        compose.runOnIdle { inputModeManager.requestInputMode(ComposeInputMode.Keyboard) }
        val under = compose.onNodeWithTag("under").getUnclippedBoundsInRoot()
        assertTrue("the wide control is under its label", under.top >= compose.onNodeWithText("Çıkış").getUnclippedBoundsInRoot().bottom)
        compose.onNodeWithTag("before").requestFocus()
        fun tab() {
            compose.onNode(isFocused()).performKeyInput { pressKey(Key.Tab) }
            compose.waitForIdle()
        }
        tab()
        button("Tek kanal").assertIsFocused()
        compose.onNode(isFocused()).performKeyInput { pressKey(Key.Enter) }
        compose.waitForIdle()
        compose.onNodeWithText(explanation).assertExists()
        button("Tek kanal").assertIsFocused().assert(state("Gösteriliyor"))
        tab()
        compose.onNodeWithTag("beside").assertIsFocused()
        tab()
        button("Çıkış").assertIsFocused()
        tab()
        compose.onNodeWithTag("under").assertIsFocused()
    }

    @Test
    fun byPointerTheButtonIsAPointersTarget() {
        show(InputMode.Pointer) { SettingRow("Çapraz geçiş", info = explanation) }
        button("Çapraz geçiş").assertWidthIsAtLeast(24.dp).assertHeightIsAtLeast(24.dp)
        val b = button("Çapraz geçiş").getUnclippedBoundsInRoot()
        assertTrue("no finger's target by pointer: $b", b.right - b.left < 40.dp)
    }

    @Test
    fun whetherItIsOpenSurvivesARestore() {
        val restore = StateRestorationTester(compose)
        restore.setContent {
            DesktopKitTheme(themeMode = ThemeMode.Dark, inputMode = InputMode.Touch) { SettingRow("Çapraz geçiş", info = explanation) }
        }
        button("Çapraz geçiş").performClick()
        compose.onNodeWithText(explanation).assertExists()
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithText(explanation).assertExists()
        button("Çapraz geçiş").assert(state("Gösteriliyor"))
    }

    @Test
    fun theButtonAndTheTextStandOnTheirOwn() {
        show {
            var open by remember { mutableStateOf(false) }
            InfoButton("Scrobble", open, { open = !open })
            if (open) InfoText(explanation)
        }
        compose.onNodeWithText(explanation).assertDoesNotExist()
        button("Scrobble").assert(state("Gizli")).performClick()
        compose.onNodeWithText(explanation).assertExists()
        button("Scrobble").assert(state("Gösteriliyor"))
    }
}
