package net.eggc.ryoikumemo.ui.feature.stamp

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import net.eggc.ryoikumemo.data.StampItem
import net.eggc.ryoikumemo.ui.hasStampChanges
import net.eggc.ryoikumemo.ui.components.datePickerMillisToLocalDate
import net.eggc.ryoikumemo.ui.components.replaceDate
import net.eggc.ryoikumemo.ui.components.timestampToLocalDate
import net.eggc.ryoikumemo.ui.components.toDatePickerMillis
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext

@Composable
fun StampEditScreen(
    modifier: Modifier = Modifier,
    viewModel: StampEditViewModel,
    onUnsavedChangesChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is StampEditEvent.Saved -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                    onUnsavedChangesChange(false)
                    onSaved()
                }

                is StampEditEvent.Failed -> Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                StampEditEvent.NotFound -> {
                    Toast.makeText(context, "記録が見つかりませんでした", Toast.LENGTH_SHORT).show()
                    onBack()
                }
            }
        }
    }
    BackHandler(onBack = onBack)

    uiState.stamp?.let { stamp ->
        StampEditor(
            modifier = modifier,
            stampItem = stamp,
            isCopying = uiState.isCopying,
            suggestions = uiState.suggestions,
            onUnsavedChangesChange = onUnsavedChangesChange,
            onBack = onBack,
            onSave = viewModel::save,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StampEditor(
    modifier: Modifier,
    stampItem: StampItem,
    isCopying: Boolean,
    suggestions: List<String>,
    onUnsavedChangesChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onSave: (Long, String) -> Unit
) {
    var timestamp by rememberSaveable { mutableStateOf(stampItem.timestamp) }
    var memoText by rememberSaveable { mutableStateOf(stampItem.note) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    var suggestionsExpanded by rememberSaveable { mutableStateOf(false) }

    val hasChanges = hasStampChanges(stampItem, timestamp, memoText)
    SideEffect { onUnsavedChangesChange(hasChanges) }
    DisposableEffect(Unit) {
        onDispose { onUnsavedChangesChange(false) }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = timestampToLocalDate(timestamp).toDatePickerMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        timestamp = replaceDate(timestamp, datePickerMillisToLocalDate(millis))
                    }
                    showDatePicker = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("キャンセル")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).hour,
            initialMinute = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("時刻を選択") },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val currentCalendar = Calendar.getInstance().apply {
                        timeInMillis = timestamp
                    }
                    currentCalendar.set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                    currentCalendar.set(Calendar.MINUTE, timePickerState.minute)
                    timestamp = currentCalendar.timeInMillis
                    showTimePicker = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("キャンセル")
                }
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(if (isCopying) "${stampItem.type.label}をコピー" else "${stampItem.type.label}を記録") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "戻る")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .padding(16.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { showDatePicker = true }, modifier = Modifier.weight(1f)) {
                    val dateStr = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MM/dd"))
                    Text(dateStr)
                }
                Button(onClick = { showTimePicker = true }, modifier = Modifier.weight(1f)) {
                    val timeStr = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))
                    Text(timeStr)
                }
            }

            // アコーディオン方式のサジェストを上に移動（TextFieldを最大化するため）
            if (suggestions.isNotEmpty()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { suggestionsExpanded = !suggestionsExpanded }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "過去の履歴から選択",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = if (suggestionsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (suggestionsExpanded) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            suggestions.forEach { suggestion ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            memoText = suggestion
                                            suggestionsExpanded = false
                                        },
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(
                                        text = suggestion,
                                        modifier = Modifier.padding(12.dp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            TextField(
                value = memoText,
                onValueChange = { memoText = it },
                label = { Text("詳細 (任意)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )

            Button(
                onClick = { onSave(timestamp, memoText) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isCopying) "コピー作成" else "保存")
            }
        }
    }
}
