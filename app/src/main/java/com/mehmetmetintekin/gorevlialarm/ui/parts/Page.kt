package com.mehmetmetintekin.gorevlialarm.ui.parts

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.ui.coach.CoachLook

/** Wide windows keep a readable column in the middle. */
val PAGE_WIDTH = 600.dp

/** A page below the list: a way back, a title and content that scrolls. */
@Composable
fun Page(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    bottom: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                Modifier.widthIn(max = PAGE_WIDTH + 40.dp).fillMaxWidth().padding(start = 6.dp, end = 12.dp, top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onBack) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
                Text(
                    title, Modifier.weight(1f).padding(horizontal = 6.dp).semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                )
                actions()
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).widthIn(max = PAGE_WIDTH).fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = content,
            )
            bottom()
        }
    }
}

/** Rows that belong together, on one white (or night) card. */
@Composable
fun Group(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column {
        if (title != null) {
            Text(
                title, Modifier.padding(start = 6.dp, bottom = 6.dp, top = 6.dp).semantics { heading() },
                style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.large, MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.padding(vertical = 8.dp), content = content)
        }
    }
}

@Composable
private fun RowText(title: String, note: String?, modifier: Modifier) = Column(modifier.padding(vertical = 8.dp)) {
    Text(title, style = MaterialTheme.typography.bodyLarge)
    if (note != null) {
        Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Leads somewhere. */
@Composable
fun LinkRow(icon: Int, title: String, note: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 56.dp).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary)
        RowText(title, note, Modifier.weight(1f).padding(horizontal = 14.dp))
        Icon(painterResource(R.drawable.ic_chevron), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The whole row is the switch. */
@Composable
fun SwitchRow(title: String, checked: Boolean, note: String? = null, icon: Int? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 56.dp).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(painterResource(icon), null, Modifier.padding(end = 14.dp), tint = MaterialTheme.colorScheme.primary)
        RowText(title, note, Modifier.weight(1f).padding(end = 14.dp))
        Switch(checked, onCheckedChange = null)
    }
}

/** A number with a smaller and a larger neighbour. */
@Composable
fun StepperRow(title: String, value: String, onLess: (() -> Unit)?, onMore: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 18.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f).padding(end = 8.dp), style = MaterialTheme.typography.bodyLarge)
        StepButton(R.drawable.ic_less, stringResource(R.string.less_of, title), onLess)
        Text(
            value, Modifier.widthIn(min = 72.dp).padding(horizontal = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
        )
        StepButton(R.drawable.ic_add, stringResource(R.string.more_of, title), onMore)
    }
}

@Composable
private fun StepButton(icon: Int, name: String, onClick: (() -> Unit)?) {
    FilledTonalIconButton(onClick = { onClick?.invoke() }, enabled = onClick != null, modifier = Modifier.size(48.dp)) {
        Icon(painterResource(icon), name)
    }
}

/** One of a few, side by side; wraps when the text is large. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ChoiceRow(options: List<T>, selected: T?, name: @Composable (T) -> String, modifier: Modifier = Modifier, onChoose: (T) -> Unit) {
    FlowRow(
        modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (option in options) {
            Choice(name(option), option == selected, Modifier.weight(1f), Role.RadioButton) { onChoose(option) }
        }
    }
}

@Composable
fun Choice(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    role: Role,
    small: Boolean = false,
    description: String? = null,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val back by animateColorAsState(if (selected) colors.primary else colors.secondaryContainer, label = "choice")
    val front by animateColorAsState(if (selected) colors.onPrimary else colors.onSecondaryContainer, label = "choice")
    val press = if (role == Role.RadioButton) Modifier.selectable(selected, role = role, onClick = onClick)
    else Modifier.toggleable(selected, role = role) { onClick() }
    Box(
        modifier.clip(MaterialTheme.shapes.small).background(back).then(press)
            .heightIn(min = 48.dp).padding(horizontal = if (small) 2.dp else 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, color = front, style = if (small) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center, maxLines = 1,
            softWrap = false, // so that the row, not the word, is broken when the text is large
            modifier = if (description == null) Modifier else Modifier.clearAndSetSemantics { contentDescription = description },
        )
    }
}

/** The coach on an ordinary page, light or dark. */
@Composable
fun coachLookOnPage(): CoachLook =
    if (MaterialTheme.colorScheme.background.luminance() < .5f) CoachLook.ON_NIGHT else CoachLook.ON_CREAM
