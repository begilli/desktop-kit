package desktopkit.screenshots

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import desktopkit.components.DeskCard
import desktopkit.components.HorizontalRule
import desktopkit.components.PartsText
import desktopkit.components.PathText
import desktopkit.components.SegmentedChoice
import desktopkit.components.SettingRow
import desktopkit.theme.DeskTheme
import desktopkit.theme.DesktopKitTheme
import desktopkit.theme.InputMode
import desktopkit.theme.ThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Choices and lines of facts where the room is short (2.11.0): a [SegmentedChoice] whose options do not fit goes on
 * two lines (the output, two by two) instead of cutting one; with `squeeze` three options that miss the width by a
 * little stay on one line; options that fit stand as they always did. Under them a row's facts ([PartsText]) break
 * between two of them, and a file's path ([PathText]) keeps its end. The same at twice the text size.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NarrowChoicesScreenshotTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun capture(name: String) {
        compose.runOnUiThread { compose.activity.actionBar?.hide() }
        compose.setContent {
            DesktopKitTheme(themeMode = ThemeMode.Dark, inputMode = InputMode.Touch) {
                Box(Modifier.fillMaxSize().background(DeskTheme.colors.background)) { Page() }
            }
        }
        compose.waitForIdle()
        val window = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(window.width, window.height, Bitmap.Config.ARGB_8888)
        compose.runOnIdle { window.draw(Canvas(bitmap)) }
        ShellScreenshotTest.save(name, bitmap)
    }

    @Composable
    private fun Page() {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            DeskCard(title = "Ses") {
                SettingRow("Tema") { SegmentedChoice(listOf(1 to "Açık", 2 to "Koyu", 3 to "OLED"), 2, {}) }
                HorizontalRule()
                SettingRow("Çıkış") { SegmentedChoice(listOf(1 to "Otomatik", 2 to "AAudio", 3 to "Bit-perfect", 4 to "USB DAC"), 1, {}) }
                HorizontalRule()
                // three options that miss the card's width by a little: on two lines as they are, on one squeezed
                SettingRow("Ses düzeyi") { SegmentedChoice(listOf(1 to "Kapalı", 2 to "Parçaya göre", 3 to "Albüme göre"), 2, {}) }
                HorizontalRule()
                SettingRow("Ses düzeyi, sıkışık") { SegmentedChoice(listOf(1 to "Kapalı", 2 to "Parçaya göre", 3 to "Albüme göre"), 2, {}, squeeze = true) }
            }
            DeskCard(title = "Kayıt") {
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text("Sabah programı", style = DeskTheme.type.bodyStrong, color = DeskTheme.colors.text)
                    PartsText(listOf("Hafta içi", "07:30–09:00", "1 sa 30 dk", "129 MB"), Modifier.fillMaxWidth())
                    PathText("/storage/2A1F-0C33/Müzik/Kayıtlar/Radyo/Sabah programı/2026-12-30 07.30 Sabah programı.opus", Modifier.fillMaxWidth())
                }
            }
        }
    }

    @Test @Config(qualifiers = "tr-w340dp-h760dp-hdpi")
    fun phone() = capture("narrow-choices-phone-dark")

    @Test @Config(qualifiers = "tr-w360dp-h1100dp-hdpi", fontScale = 2f)
    fun phoneAtTwiceTheTextSize() = capture("narrow-choices-phone-text-200-dark")
}
