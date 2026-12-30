package desktopkit.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import desktopkit.theme.DeskMotion
import desktopkit.theme.DeskPalette
import desktopkit.theme.DeskTheme
import desktopkit.theme.LocalMotionTier
import desktopkit.theme.rememberDeskHaptics

/** Row of mutually exclusive options (theme, density, view mode). */
@Composable
fun <T> SegmentedChoice(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val colors = DeskTheme.colors
    val dimens = DeskTheme.dimens
    val outer = RoundedCornerShape(dimens.radiusControl + 2.dp)
    val haptics = rememberDeskHaptics()
    Row(
        modifier = modifier
            .background(colors.surface, outer)
            .border(1.dp, colors.border, outer)
            .padding(2.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { (value, label) ->
            val interaction = remember { MutableInteractionSource() }
            val state = interaction.collectState()
            val isSelected = value == selected
            val shape = RoundedCornerShape(dimens.radiusControl)
            val background by animatedStateBackground(state, isSelected)
            val labelColor by animateColorAsState(if (isSelected) colors.onSelection else colors.textSecondary,
                DeskMotion.fade(LocalMotionTier.current, DeskMotion.color()), label = "segmentLabel")
            Box(
                modifier = Modifier
                    .heightIn(min = dimens.minTarget.coerceAtLeast(dimens.controlHeight))
                    .pressScale(state.pressed)
                    .focusRing(state, shape)
                    .background(background, shape)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .selectable(selected = isSelected, interactionSource = interaction, indication = null, role = Role.RadioButton) {
                        if (!isSelected) haptics.tick()
                        onSelect(value)
                    }
                    .padding(horizontal = dimens.gapM),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = DeskTheme.type.label, color = labelColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Colour swatches for the accent choice. */
@Composable
@OptIn(ExperimentalLayoutApi::class)
fun <T> SwatchChoice(options: List<Triple<T, Color, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val colors = DeskTheme.colors
    // more colours than fit (a phone's width with touch targets) go on to a second line
    FlowRow(modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        options.forEach { (value, swatch, label) ->
            val interaction = remember { MutableInteractionSource() }
            val state = interaction.collectState()
            val isSelected = value == selected
            Box(
                modifier = Modifier
                    .size(DeskTheme.dimens.minTarget.coerceAtLeast(32.dp))
                    .focusRing(state, CircleShape)
                    .background(stateBackground(state), CircleShape) // hover and press: a halo around the swatch
                    .pointerHoverIcon(PointerIcon.Hand)
                    .semantics { contentDescription = label }
                    .selectable(selected = isSelected, interactionSource = interaction, indication = null, role = Role.RadioButton) {
                        onSelect(value)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(26.dp)
                        .background(swatch, CircleShape)
                        .border(if (isSelected) 2.dp else 1.dp, if (isSelected) colors.text else colors.borderStrong, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) Icon(DeskIcons.Check, contentDescription = null, tint = DeskPalette.onSwatch, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

/**
 * Label and control on one settings line. When the control does not fit beside the label (a long
 * segmented choice on a phone), the control moves under the label instead of squeezing it.
 *
 * With [onClick] the whole line is one button that opens something (an account's page, a
 * sub-page): a chevron ends it, after [control] if there is one (a value: "2 hesap"), and hover
 * and press tint the line a little beyond its edges, so its text stays in line with the other rows.
 *
 * A row says no more than its title, its control and one short [subtitle] (its state: "Şu an: 4 sn"). What needs
 * explaining is [info]: an ⓘ ([InfoButton]) on the line opens it under the row ([InfoText]), closed at first, and
 * whether it is open survives a rotation. With the control beside the label the ⓘ follows the label; with the
 * control under it (a phone) the ⓘ ends the label's line, and on a line without a control it ends the line. The ⓘ
 * takes its room from the label's, on one line more if need be, but never so much that a word breaks.
 */
@Composable
fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    info: String? = null,
    control: @Composable () -> Unit = {},
) {
    if (info == null) {
        SettingLine(title, modifier, subtitle, onClick, explain = null, control = control)
    } else {
        var open by rememberSaveable { mutableStateOf(false) }
        val under = DeskTheme.dimens.gapS
        Column(modifier) {
            SettingLine(title, Modifier, subtitle, onClick, explain = { InfoButton(title, open, { open = !open }) }, control = control)
            if (open) InfoText(info, Modifier.padding(bottom = under))
        }
    }
}

/** The line of a [SettingRow]; [explain] is its ⓘ. Without one it is laid out as it always was. */
@Composable
private fun SettingLine(
    title: String,
    modifier: Modifier,
    subtitle: String?,
    onClick: (() -> Unit)?,
    explain: (@Composable () -> Unit)?,
    control: @Composable () -> Unit,
) {
    val colors = DeskTheme.colors
    val dimens = DeskTheme.dimens
    val gap = dimens.gapL
    val stackGap = dimens.gapS
    // the ⓘ's sign inside its target, and how far the target may reach past the line's end
    val sign = dimens.icon
    val overhang = dimens.infoOverhang
    // a line's own room above and below it, and the least an ⓘ keeps: its target is taller than a line of text, so
    // with an ⓘ the room is counted in the layout, and a line is no taller for an ⓘ that fits within it
    val room = dimens.gapS
    val infoRoom = dimens.gapXs
    val interaction = remember { MutableInteractionSource() }
    val state = interaction.collectState()
    val tint by animatedStateBackground(state)
    val reach = dimens.gapS
    val radius = dimens.radiusControl
    val clickable = if (onClick == null) Modifier else Modifier
        // the tint and the focus ring reach past the row's edges: its text keeps the column of the rows around it
        .drawBehind {
            val out = reach.toPx()
            val corner = CornerRadius(radius.toPx())
            if (tint.alpha > 0f) drawRoundRect(tint, topLeft = Offset(-out, 0f), size = Size(size.width + 2 * out, size.height), cornerRadius = corner)
            if (state.focused) {
                drawRoundRect(colors.focusRing, topLeft = Offset(-out, 0f), size = Size(size.width + 2 * out, size.height),
                    cornerRadius = corner, style = Stroke(2.dp.toPx()))
            }
        }
        .deskClickable(interaction, onClick)
    Layout(
        modifier = modifier.then(clickable).heightIn(min = if (onClick != null) dimens.minTarget else 0.dp).padding(vertical = if (explain == null) room else 0.dp),
        content = {
            Column {
                Text(title, style = DeskTheme.type.bodyStrong, color = colors.text)
                if (subtitle != null) Text(subtitle, style = DeskTheme.type.labelSmall, color = colors.textTertiary)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                control()
                if (onClick != null) {
                    Spacer(Modifier.width(dimens.gapXs))
                    Icon(DeskIcons.ChevronRight, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(dimens.icon))
                }
            }
            if (explain != null) explain()
        },
    ) { measurables, constraints ->
        val label = measurables[0]
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val controlPlaceable = measurables[1].measure(loose)
        val gapPx = gap.roundToPx()
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
        val infoPlaceable = measurables.getOrNull(2)?.measure(loose)
        if (infoPlaceable != null) {
            val infoWidth = infoPlaceable.width
            val infoHeight = infoPlaceable.height
            // the ⓘ's target reaches past its sign: that much of the space before the control is there already
            val infoGap = (gapPx - (infoWidth - sign.roundToPx()) / 2).coerceAtLeast(0)
            // the ⓘ's room comes off the label's, not the control's, but never so much that a word breaks
            val least = maxOf(MinLabelWidth.roundToPx() - infoWidth, label.minIntrinsicWidth(Constraints.Infinity))
            val minLabel = minOf(label.maxIntrinsicWidth(Constraints.Infinity), least)
            // the ⓘ's sign, not its target, lines up with the edge of what is under it
            val out = overhang.roundToPx()
            val sideBySide = !constraints.hasBoundedWidth || controlPlaceable.width + infoGap + infoWidth + minLabel <= width
            val roomPx = room.roundToPx()
            val infoRoomPx = infoRoom.roundToPx()
            return@Layout if (sideBySide) {
                val labelMax = if (constraints.hasBoundedWidth) (width - controlPlaceable.width - infoGap - infoWidth).coerceAtLeast(0) else Constraints.Infinity
                val labelPlaceable = label.measure(loose.copy(maxWidth = labelMax))
                val rowWidth = if (constraints.hasBoundedWidth) width else labelPlaceable.width + infoWidth + infoGap + controlPlaceable.width
                val height = maxOf(labelPlaceable.height + 2 * roomPx, controlPlaceable.height + 2 * roomPx, infoHeight + 2 * infoRoomPx)
                    .coerceIn(constraints.minHeight, constraints.maxHeight)
                layout(rowWidth, height) {
                    labelPlaceable.placeRelative(0, (height - labelPlaceable.height) / 2)
                    controlPlaceable.placeRelative(rowWidth - controlPlaceable.width, (height - controlPlaceable.height) / 2)
                    // after the label it explains; on a line without a control at the line's end
                    infoPlaceable.placeRelative(if (controlPlaceable.width > 0) labelPlaceable.width else rowWidth - infoWidth + out, (height - infoHeight) / 2)
                }
            } else {
                val labelPlaceable = label.measure(loose.copy(maxWidth = (width - infoWidth + out).coerceAtLeast(0)))
                val top = maxOf(labelPlaceable.height, infoHeight)
                // what the ⓘ's target adds above and below the label counts as the room above the line and as the
                // space before the control
                val spare = (top - labelPlaceable.height) / 2
                val above = (roomPx - spare).coerceAtLeast(infoRoomPx)
                val between = (stackGap.roundToPx() - spare).coerceAtLeast(0)
                val height = (above + top + between + controlPlaceable.height + roomPx).coerceIn(constraints.minHeight, constraints.maxHeight)
                layout(width, height) {
                    labelPlaceable.placeRelative(0, above + spare)
                    infoPlaceable.placeRelative(width - infoWidth + out, above + (top - infoHeight) / 2)
                    controlPlaceable.placeRelative(0, above + top + between)
                }
            }
        }
        val minLabel = minOf(label.maxIntrinsicWidth(constraints.maxHeight), MinLabelWidth.roundToPx())
        val sideBySide = !constraints.hasBoundedWidth || controlPlaceable.width + gapPx + minLabel <= width
        if (sideBySide) {
            val labelMax = if (constraints.hasBoundedWidth) (width - controlPlaceable.width - gapPx).coerceAtLeast(0) else Constraints.Infinity
            val labelPlaceable = label.measure(loose.copy(maxWidth = labelMax))
            val rowWidth = if (constraints.hasBoundedWidth) width else labelPlaceable.width + gapPx + controlPlaceable.width
            val height = maxOf(labelPlaceable.height, controlPlaceable.height).coerceIn(constraints.minHeight, constraints.maxHeight)
            layout(rowWidth, height) {
                labelPlaceable.placeRelative(0, (height - labelPlaceable.height) / 2)
                controlPlaceable.placeRelative(rowWidth - controlPlaceable.width, (height - controlPlaceable.height) / 2)
            }
        } else {
            val labelPlaceable = label.measure(loose.copy(maxWidth = width))
            val between = stackGap.roundToPx()
            val height = (labelPlaceable.height + between + controlPlaceable.height).coerceIn(constraints.minHeight, constraints.maxHeight)
            layout(width, height) {
                labelPlaceable.placeRelative(0, 0)
                controlPlaceable.placeRelative(0, labelPlaceable.height + between)
            }
        }
    }
}

/** The narrowest a setting's label may get beside its control. */
private val MinLabelWidth = 120.dp
