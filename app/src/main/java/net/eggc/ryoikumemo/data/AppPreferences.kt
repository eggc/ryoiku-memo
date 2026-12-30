package net.eggc.ryoikumemo.data

import kotlinx.coroutines.flow.Flow

/** 端末に保存する設定 */
interface AppPreferences {
    val hiddenStampTypes: Flow<Set<String>>
    val hiddenShortcutSections: Flow<Set<String>>

    /** 一度も選んでいなければ null。全部外した状態とは区別する */
    val graphStampTypes: Flow<Set<String>?>
    /** グラフに重ねる室内環境の種類。重ねなければ null */
    val graphRoomMetric: Flow<String?>
    val lastSelectedNote: Flow<Note?>

    suspend fun saveHiddenStampTypes(hiddenStampTypes: Set<String>)
    suspend fun saveHiddenShortcutSections(hiddenSections: Set<String>)
    suspend fun saveGraphStampTypes(stampTypes: Set<String>)
    suspend fun saveGraphRoomMetric(metric: String?)
    suspend fun saveLastSelectedNote(note: Note)
}
