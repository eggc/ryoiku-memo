package net.eggc.ryoikumemo.ui

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import net.eggc.ryoikumemo.data.Note

/** 選択中のノートの内容を流す。前のノートの内容が残らないように、読み込みが済むまでは null を流す */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T : Any> Flow<Note?>.flatMapNote(load: (Note) -> Flow<T>): Flow<T?> =
    filterNotNull()
        .distinctUntilChanged { old, new -> old.id == new.id && old.ownerId == new.ownerId }
        .flatMapLatest { note -> load(note).map<T, T?> { it }.onStart { emit(null) } }
