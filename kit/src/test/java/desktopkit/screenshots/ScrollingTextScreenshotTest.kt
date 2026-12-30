package desktopkit.screenshots

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import desktopkit.components.DeskCard
import desktopkit.components.ScrollingText
import desktopkit.components.rememberScrollingTextTurns
import desktopkit.sampleArtwork
import desktopkit.theme.DeskTheme
import desktopkit.theme.DesktopKitTheme
import desktopkit.theme.InputMode
import desktopkit.theme.LocalMotionTier
import desktopkit.theme.MotionTier
import desktopkit.theme.ThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * [ScrollingText] as it stands (2.11.0), four seconds after it is shown: a name that fits; one too long for its
 * card, on its way with both edges soft, while the line under it waits for its turn at its start (a soft edge where
 * it goes on); the two lines a name wraps to before it scrolls; and with "Remove animations", where nothing moves
 * and the names end in "…".
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "tr-w328dp-h600dp-mdpi")
class ScrollingTextScreenshotTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun capture(name: String, theme: ThemeMode) {
        compose.runOnUiThread { compose.activity.actionBar?.hide() }
        // the clock is the test's: the picture is taken four seconds in, with the first long name on its way
        compose.mainClock.autoAdvance = false
        compose.setContent {
            DesktopKitTheme(themeMode = theme, inputMode = InputMode.Touch) {
                Box(Modifier.fillMaxSize().background(DeskTheme.colors.background)) { Names() }
            }
        }
        repeat(5) { compose.mainClock.advanceTimeByFrame() }
        compose.mainClock.advanceTimeBy(4_000)
        compose.waitForIdle()
        val window = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(window.width, window.height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { window.draw(Canvas(bitmap)) }
        ShellScreenshotTest.save(name, bitmap)
    }

    @Composable
    private fun Names() {
        Column(Modifier.padding(24.dp).width(280.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            DeskCard(title = "Sığıyor") { Playing("Gesi Bağları", "Kayseri türküsü") }
            DeskCard(title = "Sığmıyor") { Playing(LONG, LONG_ARTIST) }
            DeskCard(title = "İki satıra sığıyor") { Playing(LONG, "Kayseri türküsü", lines = 2) }
            DeskCard(title = "Animasyonlar kapalı") {
                CompositionLocalProvider(LocalMotionTier provides MotionTier.Reduced) { Playing(LONG, LONG_ARTIST) }
            }
        }
    }

    /** A player's two lines beside its artwork: the name and the artist, which scroll in turn. */
    @Composable
    private fun Playing(title: String, artist: String, lines: Int = 1) {
        Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).background(sampleArtwork[0], RoundedCornerShape(8.dp)))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                val turns = rememberScrollingTextTurns()
                ScrollingText(title, style = DeskTheme.type.bodyStrong, lines = lines, turns = turns)
                ScrollingText(artist, style = DeskTheme.type.labelSmall, color = DeskTheme.colors.textSecondary, turns = turns)
            }
        }
    }

    @Test
    fun dark() = capture("scrolling-text-dark", ThemeMode.Dark)

    @Test
    fun light() = capture("scrolling-text-light", ThemeMode.Light)

    private companion object {
        const val LONG = "Sabaha Kadar (Canlı, Kadıköy Sahnesi 2019)"
        const val LONG_ARTIST = "Kudsi Erguner ve Ensemble al-Kindî ile birlikte"
    }
}
