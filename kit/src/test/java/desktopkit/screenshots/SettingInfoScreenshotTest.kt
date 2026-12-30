package desktopkit.screenshots

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import desktopkit.components.DeskCard
import desktopkit.components.DeskSwitch
import desktopkit.components.HorizontalRule
import desktopkit.components.MenuButton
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
 * [SettingRow]'s `info` (2.11.0): a card of settings whose explanations are behind an ⓘ. The second row's is open,
 * in its quiet box under the row. Beside a control the ⓘ follows the label; with the control under the label (the
 * output's choice on the phone) it ends the label's line; on a line without a control it ends the line; a row
 * without an explanation stands as it always did.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingInfoScreenshotTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun capture(name: String, theme: ThemeMode, input: InputMode) {
        compose.runOnUiThread { compose.activity.actionBar?.hide() }
        compose.setContent {
            DesktopKitTheme(themeMode = theme, inputMode = input) {
                Box(Modifier.fillMaxSize().background(DeskTheme.colors.background)) { Settings() }
            }
        }
        compose.onNodeWithContentDescription("Ses düzeyini eşitle: açıklama").performClick()
        compose.waitForIdle()
        val window = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(window.width, window.height, Bitmap.Config.ARGB_8888)
        compose.runOnIdle { window.draw(Canvas(bitmap)) }
        ShellScreenshotTest.save(name, bitmap)
    }

    @Composable
    private fun Settings() {
        Column(Modifier.padding(16.dp)) {
            DeskCard(title = "Çalma") {
                SettingRow("Çapraz geçiş", subtitle = "Şu an: 4 sn", info = "Sonraki parça, çalanın sonunun üstüne girer.") {
                    DeskSwitch(true, {})
                }
                HorizontalRule()
                SettingRow(
                    "Ses düzeyini eşitle",
                    info = "Parçaların ReplayGain etiketleri okunur; etiketi olmayan parça olduğu gibi çalar. Albüm dinlerken albümün kendi düzeyi korunur.",
                ) {
                    DeskSwitch(false, {})
                }
                HorizontalRule()
                SettingRow("Çıkış", info = "Bit-perfect çıkışta ses, Android'in karıştırıcısına uğramadan DAC'a gider.") {
                    SegmentedChoice(listOf(1 to "Otomatik", 2 to "AAudio", 3 to "Bit-perfect"), 1, {})
                }
                HorizontalRule()
                SettingRow("Kulaklık çıkınca duraklat", subtitle = "Açık", info = "Bluetooth bağlantısı kopunca da duraklar.")
                HorizontalRule()
                SettingRow("Ön tampon", subtitle = "Ağ paylaşımından çalarken") { MenuButton("2 sn", entries = { emptyList() }) }
                HorizontalRule()
                SettingRow("Scrobble", subtitle = "Last.fm", onClick = {}, info = "Dinlenen parçalar hesabına yazılır.")
            }
        }
    }

    @Test @Config(qualifiers = "tr-w360dp-h640dp-hdpi")
    fun phoneDark() = capture("setting-info-phone-dark", ThemeMode.Dark, InputMode.Touch)

    @Test @Config(qualifiers = "tr-w720dp-h520dp-mdpi")
    fun dexLight() = capture("setting-info-dex-light", ThemeMode.Light, InputMode.Pointer)
}
