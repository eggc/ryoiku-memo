package net.eggc.ryoikumemo.ui.feature.timeline

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import net.eggc.ryoikumemo.data.StampType
import net.eggc.ryoikumemo.ui.components.MonthSelector
import net.eggc.ryoikumemo.ui.components.StampTypeSetSaver
import net.eggc.ryoikumemo.ui.components.datePickerMillisToLocalDate
import net.eggc.ryoikumemo.ui.components.isShortScreen
import net.eggc.ryoikumemo.ui.components.toDatePickerMillis
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import android.widget.Toast
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.collectAsState

private val BASE_MONTH = LocalDate.of(2020, 1, 1)

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TimelineScreen(
    modifier: Modifier = Modifier,
    viewModel: TimelineViewModel,
    currentMonth: LocalDate,
    onMonthChange: (LocalDate) -> Unit,
    onCopyStampClick: (Long) -> Unit,
    onEditStampClick: (Long) -> Unit,
    onAddStampClick: () -> Unit
) {
    val initialPage = remember { ChronoUnit.MONTHS.between(BASE_MONTH, currentMonth.withDayOfMonth(1)).toInt() }
    val pagerState = rememberPagerState(initialPage = initialPage) { 1200 } // 100 years
    var showJumpDatePicker by remember { mutableStateOf(false) }
    var targetDate by remember { mutableStateOf<LocalDate?>(null) }

    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }

    var selectedFilters by rememberSaveable(stateSaver = StampTypeSetSaver) { mutableStateOf(setOf<StampType>()) }
    // 選んだ後にカスタマイズで非表示にした種類は、解除できなくなるので絞り込みに使わない
    val activeFilters = selectedFilters.intersect(uiState.filterTypes.toSet())

    LaunchedEffect(pagerState.currentPage) {
        val month = BASE_MONTH.plusMonths(pagerState.currentPage.toLong())
        if (!month.isEqual(currentMonth.withDayOfMonth(1))) {
            onMonthChange(month)
        }
    }

    LaunchedEffect(currentMonth) {
        val page = ChronoUnit.MONTHS.between(BASE_MONTH, currentMonth.withDayOfMonth(1)).toInt()
        if (pagerState.currentPage != page) {
            pagerState.animateScrollToPage(page)
        }
    }

    if (showJumpDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = currentMonth.toDatePickerMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showJumpDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val selectedDate = datePickerMillisToLocalDate(millis)
                        targetDate = selectedDate
                        onMonthChange(selectedDate)
                        showJumpDatePicker = false
                    }
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showJumpDatePicker = false }) {
                    Text("キャンセル")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // 二重 Scaffold を解消するために Box で FAB を浮かせる
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            val monthSelector = @Composable { selectorModifier: Modifier ->
                MonthSelector(
                    currentMonth = currentMonth,
                    onMonthChange = onMonthChange,
                    onMonthClick = { showJumpDatePicker = true },
                    modifier = selectorModifier,
                )
            }
            val filterBar = @Composable { filterModifier: Modifier ->
                TimelineFilterBar(
                    types = uiState.filterTypes,
                    selectedFilters = activeFilters,
                    onFilterChange = { selectedFilters = it },
                    modifier = filterModifier,
                )
            }
            if (isShortScreen()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    monthSelector(Modifier)
                    filterBar(Modifier.weight(1f))
                }
            } else {
                monthSelector(Modifier.fillMaxWidth())
                filterBar(Modifier)
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val month = BASE_MONTH.plusMonths(page.toLong())
                TimelineMonthPage(
                    items = remember(viewModel, month) { viewModel.monthItems(month) },
                    selectedFilters = activeFilters,
                    targetDate = if (targetDate?.year == month.year && targetDate?.month == month.month) targetDate else null,
                    onTargetDateScrolled = { targetDate = null },
                    onCopyStampClick = { onCopyStampClick(it) },
                    onEditStampClick = { onEditStampClick(it) },
                    onDeleteStamp = viewModel::delete,
                    onDateClick = { showJumpDatePicker = true }
                )
            }
        }

        ExtendedFloatingActionButton(
            onClick = onAddStampClick,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            icon = { Icon(Icons.Default.Add, contentDescription = null) },
            text = { Text("新規追加") },
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

@Composable
fun TimelineFilterBar(
    types: List<StampType>,
    selectedFilters: Set<StampType>,
    onFilterChange: (Set<StampType>) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .heightIn(min = 40.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(types) { type ->
            val isSelected = selectedFilters.contains(type)
            Surface(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable {
                        val newFilters = if (isSelected) {
                            selectedFilters - type
                        } else {
                            selectedFilters + type
                        }
                        onFilterChange(newFilters)
                    },
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                tonalElevation = 2.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = type.icon,
                        contentDescription = type.label,
                        modifier = Modifier.size(24.dp),
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
