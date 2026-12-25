package net.eggc.ryoikumemo.ui.feature.stamp

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.style.TextOverflow
import net.eggc.ryoikumemo.data.StampItem
import net.eggc.ryoikumemo.ui.components.StringSetSaver
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import net.eggc.ryoikumemo.data.AppPreferences
import net.eggc.ryoikumemo.data.Note
import net.eggc.ryoikumemo.data.TimelineRepository
import net.eggc.ryoikumemo.data.StampType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StampAddScreen(
    modifier: Modifier = Modifier,
    timelineRepository: TimelineRepository,
    note: Note?,
    onBack: () -> Unit,
    onStampSaved: () -> Unit,
    onStampSelected: (StampType) -> Unit,
    onShortcutSelected: (StampShortcut) -> Unit
) {
    val context = LocalContext.current
    val appPreferences = remember { AppPreferences(context) }

    var isCustomizing by rememberSaveable { mutableStateOf(false) }
    var hiddenStampTypes by rememberSaveable(stateSaver = StringSetSaver) {
        mutableStateOf(appPreferences.getHiddenStampTypes())
    }

    val visibleStampTypes = StampType.entries.filter { !hiddenStampTypes.contains(it.name) }

    var hiddenSections by rememberSaveable(stateSaver = StringSetSaver) {
        mutableStateOf(appPreferences.getHiddenShortcutSections())
    }

    var recentItems by remember { mutableStateOf<List<StampItem>>(emptyList()) }
    LaunchedEffect(note?.ownerId, note?.id) {
        if (note != null) {
            val from = LocalDate.now().minusDays(FREQUENT_DAYS)
                .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            recentItems = timelineRepository.getStampItemsSince(note.ownerId, note.id, from)
        }
    }
    val shortcuts = remember(recentItems, hiddenStampTypes) {
        buildStampShortcuts(recentItems, LocalDateTime.now(), hiddenStampTypes)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("記録を選択") },
                windowInsets = WindowInsets(0, 0, 0, 0),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "戻る")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.End
            ) {
                if (isCustomizing) {
                    TextButton(onClick = {
                        appPreferences.saveHiddenStampTypes(hiddenStampTypes)
                        appPreferences.saveHiddenShortcutSections(hiddenSections)
                        isCustomizing = false
                    }) {
                        Text("完了")
                    }
                } else {
                    TextButton(onClick = { isCustomizing = true }) {
                        Text("カスタマイズ")
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 104.dp),
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val itemsToShow = if (isCustomizing) StampType.entries else visibleStampTypes
                if (isCustomizing) {
                    sectionSwitches(hiddenSections) { hiddenSections = it }
                } else {
                    shortcutSections(shortcuts, hiddenSections, onShortcutSelected)
                }
                items(itemsToShow) { stampType ->
                    StampButton(
                        type = stampType,
                        onClick = {
                            if (!isCustomizing && note != null) {
                                onStampSelected(stampType)
                            }
                        }
                    ) {
                        if (isCustomizing) {
                            Switch(
                                checked = !hiddenStampTypes.contains(stampType.name),
                                onCheckedChange = { isChecked ->
                                    hiddenStampTypes = if (isChecked) {
                                        hiddenStampTypes - stampType.name
                                    } else {
                                        hiddenStampTypes + stampType.name
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

private val fullLine: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }

private fun ShortcutSection.title(): String = when (this) {
    ShortcutSection.LAST_WEEK ->
        "先週の${LocalDate.now().dayOfWeek.getDisplayName(TextStyle.FULL, Locale.JAPAN)}"

    ShortcutSection.FREQUENT -> "よく使う"
}

private fun LazyGridScope.shortcutSections(
    shortcuts: StampShortcuts,
    hiddenSections: Set<String>,
    onSelected: (StampShortcut) -> Unit,
) {
    val sections = listOf(
        ShortcutSection.LAST_WEEK to shortcuts.lastWeek,
        ShortcutSection.FREQUENT to shortcuts.frequent,
    ).filter { (section, list) -> section.name !in hiddenSections && list.isNotEmpty() }

    sections.forEach { (section, list) ->
        item(span = fullLine) { SectionTitle(section.title(), MaterialTheme.colorScheme.tertiaryContainer) }
        items(list) { shortcut ->
            StampButton(type = shortcut.type, onClick = { onSelected(shortcut) }) {
                val time = if (shortcut.hasPresetTime) shortcut.timestamp.formatTime() else ""
                DetailText("$time ${shortcut.note}".trim())
            }
        }
    }

    if (sections.isNotEmpty()) {
        item(span = fullLine) { SectionTitle("種類から選ぶ", MaterialTheme.colorScheme.primaryContainer) }
    }
}

/** 候補が無い欄も、再表示できるように並べる */
private fun LazyGridScope.sectionSwitches(
    hiddenSections: Set<String>,
    onChange: (Set<String>) -> Unit,
) {
    ShortcutSection.entries.forEach { section ->
        item(span = fullLine) {
            SectionTitle(section.title(), MaterialTheme.colorScheme.tertiaryContainer) {
                Switch(
                    checked = section.name !in hiddenSections,
                    onCheckedChange = { isChecked ->
                        onChange(if (isChecked) hiddenSections - section.name else hiddenSections + section.name)
                    }
                )
            }
        }
    }
    item(span = fullLine) { SectionTitle("種類から選ぶ", MaterialTheme.colorScheme.primaryContainer) }
}

@Composable
private fun StampButton(
    type: StampType,
    onClick: () -> Unit,
    detail: @Composable ColumnScope.() -> Unit,
) {
    Card(onClick = onClick) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(6.dp)
        ) {
            Icon(type.icon, contentDescription = type.label)
            Text(type.label, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            detail()
        }
    }
}

@Composable
private fun DetailText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun SectionTitle(text: String, color: Color, trailing: @Composable () -> Unit = {}) {
    Surface(modifier = Modifier.fillMaxWidth(), color = color, shape = MaterialTheme.shapes.small) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 4.dp, horizontal = 12.dp),
        ) {
            Text(text = text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            trailing()
        }
    }
}

private fun Long.formatTime(): String =
    Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))

