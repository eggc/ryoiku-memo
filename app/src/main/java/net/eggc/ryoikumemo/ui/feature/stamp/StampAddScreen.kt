package net.eggc.ryoikumemo.ui.feature.stamp

import androidx.compose.runtime.collectAsState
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.text.style.TextOverflow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import net.eggc.ryoikumemo.data.StampType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StampAddScreen(
    modifier: Modifier = Modifier,
    viewModel: StampAddViewModel,
    onBack: () -> Unit,
    onStampSelected: (StampType) -> Unit,
    onShortcutSelected: (StampShortcut) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val isCustomizing = uiState.isCustomizing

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
                    TextButton(onClick = viewModel::finishCustomizing) {
                        Text("完了")
                    }
                } else {
                    TextButton(onClick = viewModel::startCustomizing) {
                        Text("カスタマイズ")
                    }
                }
            }

            // 非表示にした種類が一瞬見えないように、設定を読み込むまで何も出さない
            val visibility = uiState.visibility ?: return@Column
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 104.dp),
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val itemsToShow = if (isCustomizing) {
                    StampType.entries
                } else {
                    StampType.entries.filter { it.name !in visibility.hiddenTypes }
                }
                if (isCustomizing) {
                    sectionSwitches(visibility.hiddenSections, viewModel::setHiddenSections)
                } else {
                    shortcutSections(uiState.shortcuts, visibility.hiddenSections, onShortcutSelected)
                }
                items(itemsToShow) { stampType ->
                    StampButton(
                        type = stampType,
                        onClick = {
                            if (!isCustomizing) {
                                onStampSelected(stampType)
                            }
                        }
                    ) {
                        if (isCustomizing) {
                            Switch(
                                checked = stampType.name !in visibility.hiddenTypes,
                                onCheckedChange = { viewModel.setTypeVisible(stampType, it) }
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

