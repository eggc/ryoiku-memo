package net.eggc.ryoikumemo.ui.feature.memo

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import net.eggc.ryoikumemo.data.Memo
import net.eggc.ryoikumemo.data.MemoRepository
import net.eggc.ryoikumemo.data.Note
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val IntSetSaver = listSaver<Set<Int>, Int>(save = { it.toList() }, restore = { it.toSet() })

/**
 * [onUnsavedChangesChange] と [requestLeave] は、編集中の内容を確認なしに捨てないために使う。
 */
@Composable
fun MemoScreen(
    modifier: Modifier = Modifier,
    memoRepository: MemoRepository,
    note: Note,
    onUnsavedChangesChange: (Boolean) -> Unit,
    requestLeave: (() -> Unit) -> Unit,
) {
    val memos by remember(memoRepository, note.ownerId, note.id) {
        memoRepository.getMemosFlow(note.ownerId, note.id)
    }.collectAsState(initial = null)

    var openedId by rememberSaveable(note.id) { mutableStateOf<String?>(null) }
    var isEditing by rememberSaveable(note.id) { mutableStateOf(false) }

    val opened = memos?.firstOrNull { it.id == openedId }

    when {
        memos == null -> Column(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) { CircularProgressIndicator() }

        isEditing -> {
            val close = { requestLeave { isEditing = false } }
            BackHandler(onBack = close)
            MemoEditor(
                modifier = modifier,
                memo = opened,
                onUnsavedChangesChange = onUnsavedChangesChange,
                onClose = close,
                onSave = { title, body ->
                    openedId = memoRepository.saveMemo(note.ownerId, note.id, openedId, title, body)
                    onUnsavedChangesChange(false)
                    isEditing = false
                },
            )
        }

        opened != null -> {
            BackHandler { openedId = null }
            MemoView(
                modifier = modifier,
                memo = opened,
                onBack = { openedId = null },
                onEdit = { isEditing = true },
                onDelete = {
                    openedId = null
                    memoRepository.deleteMemo(note.ownerId, note.id, opened.id)
                },
            )
        }

        else -> MemoList(
            modifier = modifier,
            memos = memos.orEmpty(),
            onOpen = { openedId = it.id },
            onAdd = {
                openedId = null
                isEditing = true
            },
        )
    }
}

@Composable
private fun MemoList(modifier: Modifier, memos: List<Memo>, onOpen: (Memo) -> Unit, onAdd: () -> Unit) {
    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("ストックメモ", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            Button(onClick = onAdd) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text("追加")
            }
        }
        if (memos.isEmpty()) {
            Text("メモはまだありません。", modifier = Modifier.padding(top = 16.dp))
        }
        LazyColumn(
            modifier = Modifier.padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(memos, key = { it.id }) { memo ->
                Card(modifier = Modifier.fillMaxWidth(), onClick = { onOpen(memo) }) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(memo.title, style = MaterialTheme.typography.titleMedium)
                        Text("${memo.updatedAt.formatDate()} 更新", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoView(modifier: Modifier, memo: Memo, onBack: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    var collapsed by rememberSaveable(memo.id, stateSaver = IntSetSaver) { mutableStateOf(emptySet<Int>()) }
    var isConfirmingDelete by rememberSaveable(memo.id) { mutableStateOf(false) }
    val lines = remember(memo.body) { parseMemo(memo.body) }

    if (isConfirmingDelete) {
        AlertDialog(
            onDismissRequest = { isConfirmingDelete = false },
            title = { Text("削除") },
            text = { Text("「${memo.title}」を削除しますか？") },
            confirmButton = { TextButton(onClick = onDelete) { Text("はい") } },
            dismissButton = { TextButton(onClick = { isConfirmingDelete = false }) { Text("いいえ") } },
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "戻る")
            }
            Text(memo.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = { isConfirmingDelete = true }) {
                Icon(Icons.Default.Delete, contentDescription = "削除")
            }
            TextButton(onClick = onEdit) { Text("編集") }
        }
        LazyColumn(modifier = Modifier.padding(horizontal = 16.dp)) {
            items(visibleLines(lines, collapsed), key = { it.index }) { line ->
                when (line) {
                    is MemoLine.Heading -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                collapsed = if (line.index in collapsed) collapsed - line.index else collapsed + line.index
                            }
                            .padding(top = 12.dp, bottom = 4.dp),
                    ) {
                        Text(
                            text = line.text,
                            style = if (line.level == 1) {
                                MaterialTheme.typography.titleLarge
                            } else {
                                MaterialTheme.typography.titleMedium
                            },
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = if (line.index in collapsed) Icons.Default.ChevronRight else Icons.Default.ExpandMore,
                            contentDescription = if (line.index in collapsed) "開く" else "畳む",
                        )
                    }

                    is MemoLine.Bullet -> Row(modifier = Modifier.padding(start = 8.dp, top = 2.dp)) {
                        Text("・")
                        Text(line.text)
                    }

                    is MemoLine.Text -> Text(line.text)
                }
            }
        }
    }
}

@Composable
private fun MemoEditor(
    modifier: Modifier,
    memo: Memo?,
    onUnsavedChangesChange: (Boolean) -> Unit,
    onClose: () -> Unit,
    onSave: (title: String, body: String) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf(memo?.title ?: "") }
    var body by rememberSaveable { mutableStateOf(memo?.body ?: "") }
    // 編集中に相手が保存しても、変更の判定が変わらないように開いた時点の内容と比べる
    val originalTitle = rememberSaveable { memo?.title ?: "" }
    val originalBody = rememberSaveable { memo?.body ?: "" }

    SideEffect { onUnsavedChangesChange(title != originalTitle || body != originalBody) }
    DisposableEffect(Unit) {
        onDispose { onUnsavedChangesChange(false) }
    }

    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "戻る")
            }
            Text(
                text = if (memo == null) "新しいメモ" else "メモを編集",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = { onSave(title.trim(), body) }, enabled = title.isNotBlank()) {
                Text("保存")
            }
        }
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("タイトル") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = body,
            onValueChange = { body = it },
            label = { Text("本文") },
            placeholder = { Text("# 見出し\n- 箇条書き") },
            modifier = Modifier.fillMaxWidth().weight(1f),
        )
    }
}

private fun Long.formatDate(): String =
    Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("M/d"))
