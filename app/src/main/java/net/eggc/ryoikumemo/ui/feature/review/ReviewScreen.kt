package net.eggc.ryoikumemo.ui.feature.review

import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.eggc.ryoikumemo.data.AppPreferences
import net.eggc.ryoikumemo.data.Note
import net.eggc.ryoikumemo.data.StampType
import net.eggc.ryoikumemo.data.TimelineRepository
import net.eggc.ryoikumemo.ui.components.MonthSelector
import net.eggc.ryoikumemo.ui.components.isShortScreen
import net.eggc.ryoikumemo.ui.feature.graph.GraphMonthPage
import net.eggc.ryoikumemo.ui.feature.graph.SLEEP_TYPES
import net.eggc.ryoikumemo.ui.feature.graph.createGraphPdf
import net.eggc.ryoikumemo.ui.feature.graph.sharePdf
import net.eggc.ryoikumemo.ui.feature.timeline.TimelineFilterBar
import java.io.IOException
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private val BASE_MONTH = LocalDate.of(2020, 1, 1)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReviewScreen(
    modifier: Modifier = Modifier,
    timelineRepository: TimelineRepository,
    note: Note,
    currentMonth: LocalDate,
    onMonthChange: (LocalDate) -> Unit
) {
    val initialPage = remember { ChronoUnit.MONTHS.between(BASE_MONTH, currentMonth.withDayOfMonth(1)).toInt() }
    val pagerState = rememberPagerState(initialPage = initialPage) { 1200 } // 100 years

    // Sync pager -> external state
    LaunchedEffect(pagerState.currentPage) {
        val month = BASE_MONTH.plusMonths(pagerState.currentPage.toLong())
        if (!month.isEqual(currentMonth.withDayOfMonth(1))) {
            onMonthChange(month)
        }
    }

    // Sync external state -> pager
    LaunchedEffect(currentMonth) {
        val page = ChronoUnit.MONTHS.between(BASE_MONTH, currentMonth.withDayOfMonth(1)).toInt()
        if (pagerState.currentPage != page) {
            pagerState.animateScrollToPage(page)
        }
    }

    val context = LocalContext.current
    val appPreferences = remember { AppPreferences(context) }
    val hiddenStampTypes = remember { appPreferences.getHiddenStampTypes() }
    var selectedTypes by remember {
        val saved = appPreferences.getGraphStampTypes()
        mutableStateOf(StampType.entries
                .filter { (saved == null || it.name in saved) && it.name !in hiddenStampTypes && it !in SLEEP_TYPES }
                .toSet())
    }

    var isChoosingOutput by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun share(types: Set<StampType>) {
        isChoosingOutput = false
        val month = currentMonth.withDayOfMonth(1)
        scope.launch {
            try {
                val items = timelineRepository.getTimelineItemsForMonthFlow(note.ownerId, note.id, month).first()
                val file = withContext(Dispatchers.IO) { createGraphPdf(context.cacheDir, month, items, types) }
                sharePdf(context, file)
            } catch (e: IOException) {
                Log.e("ReviewScreen", "Failed to create PDF", e)
                Toast.makeText(context, "PDF を作れませんでした", Toast.LENGTH_SHORT).show()
            }
        }
    }

    if (isChoosingOutput) {
        GraphOutputDialog(onDismiss = { isChoosingOutput = false }, onShare = ::share)
    }

    Column(modifier = modifier.fillMaxSize()) {
        val monthSelector = @Composable { selectorModifier: Modifier ->
            MonthSelector(currentMonth = currentMonth, onMonthChange = onMonthChange, modifier = selectorModifier)
        }
        val filterBar = @Composable { filterModifier: Modifier ->
            TimelineFilterBar(
                selectedFilters = selectedTypes,
                hiddenStampTypes = hiddenStampTypes + SLEEP_TYPES.map { it.name },
                onFilterChange = { types ->
                    selectedTypes = types
                    appPreferences.saveGraphStampTypes(types.map { it.name }.toSet())
                },
                modifier = filterModifier,
            )
        }
        val printButton = @Composable {
            TextButton(onClick = { isChoosingOutput = true }) {
                Icon(Icons.Default.Print, contentDescription = null)
                Text("印刷", modifier = Modifier.padding(start = 4.dp))
            }
        }
        if (isShortScreen()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                monthSelector(Modifier)
                filterBar(Modifier.weight(1f))
                printButton()
            }
        } else {
            monthSelector(Modifier.fillMaxWidth())
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 16.dp),
            ) {
                Text(
                    text = "睡眠・活動グラフ",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                printButton()
            }
            filterBar(Modifier)
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val month = BASE_MONTH.plusMonths(page.toLong())
            GraphMonthPage(
                timelineRepository = timelineRepository,
                note = note,
                month = month,
                selectedTypes = selectedTypes,
            )
        }
    }
}

private enum class PrintContent(val label: String, val types: Set<StampType>) {
    SLEEP_AND_MEDICATION("睡眠と服薬", setOf(StampType.MEDICATION)),
    ALL("すべて", StampType.entries.toSet()),
}

/** 印刷は共有先のプリンターから行う */
@Composable
private fun GraphOutputDialog(onDismiss: () -> Unit, onShare: (Set<StampType>) -> Unit) {
    var content by rememberSaveable { mutableStateOf(PrintContent.SLEEP_AND_MEDICATION) }
    var isExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("印刷") },
        text = {
            Column {
                Text("印刷するもの")
                Box {
                    OutlinedButton(onClick = { isExpanded = true }) {
                        Text(content.label)
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(expanded = isExpanded, onDismissRequest = { isExpanded = false }) {
                        PrintContent.entries.forEach {
                            DropdownMenuItem(
                                text = { Text(it.label) },
                                onClick = {
                                    content = it
                                    isExpanded = false
                                },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onShare(content.types) }) { Text("共有") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } },
    )
}
