package desktopkit.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import desktopkit.R
import desktopkit.theme.DeskDimens
import desktopkit.theme.DeskTheme

/**
 * The ⓘ of a line whose explanation is not written on it: a button that opens the text in place ([InfoText]) and
 * closes it again, so that a page of settings reads as titles and controls, and what needs explaining is one press
 * away. [title] is what it explains, for the screen reader and the pointer's tooltip ("Crossfade: explanation");
 * whether the text is shown is said as the button's state, and it can be expanded and collapsed as such.
 *
 * [SettingRow]'s `info` places one on its line and the text under it. A card's heading or a line of the app's own
 * carries one the same way: the button at the end of the line (`Modifier.offset(x = …)` by the room its target takes
 * past its sign, if the sign is to end where the lines around it do), the [InfoText] under it while it is open.
 */
@Composable
fun InfoButton(title: String, open: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val state = stringResource(if (open) R.string.dk_explain_shown else R.string.dk_explain_hidden)
    DeskIconButton(
        DeskIcons.Info,
        stringResource(R.string.dk_explain, title),
        onToggle,
        modifier = modifier.semantics {
            stateDescription = state
            if (open) collapse { onToggle(); true } else expand { onToggle(); true }
        },
    )
}

/**
 * The explanation an [InfoButton] opened: quiet text in a box of its own, under the line it belongs to. The box is a
 * raised surface with a hairline: on a dark card the surface shows it, on a light one (where a card is as white as a
 * raised surface) the hairline does.
 */
@Composable
fun InfoText(text: String, modifier: Modifier = Modifier) {
    val colors = DeskTheme.colors
    val dimens = DeskTheme.dimens
    val shape = RoundedCornerShape(dimens.radiusControl)
    Text(
        text,
        style = DeskTheme.type.labelSmall,
        color = colors.textSecondary,
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surfaceRaised, shape)
            .border(1.dp, colors.border, shape)
            .padding(horizontal = dimens.gapM, vertical = dimens.gapS),
    )
}

/**
 * How far an [InfoButton]'s target reaches past the end of its line, so that its sign ends about where the lines
 * around it do: more for a finger's target than for a pointer's.
 */
internal val DeskDimens.infoOverhang: Dp get() = ((minTarget.coerceAtLeast(controlHeight) - icon) / 2 - 2.dp).coerceAtLeast(0.dp)
