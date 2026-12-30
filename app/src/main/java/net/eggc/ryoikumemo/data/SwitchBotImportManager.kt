package net.eggc.ryoikumemo.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SwitchBotImportManager(
    private val context: Context,
    private val roomClimateRepository: RoomClimateRepository,
) {
    /** 取り込んだ日数を返す */
    suspend fun importCsv(uri: Uri, targetNote: Note): Result<Int> = try {
        val days = withContext(Dispatchers.IO) {
            val csv = context.contentResolver.openInputStream(uri)?.use { it.bufferedReader().readText() }
            parseSwitchBotCsv(csv.orEmpty())
        }
        when {
            days == null -> Result.failure(Exception("SwitchBot の CSV（摂氏）を選んでください"))
            days.isEmpty() -> Result.failure(Exception("読み取れるデータがありません"))
            else -> {
                roomClimateRepository.save(targetNote.ownerId, targetNote.id, days)
                Result.success(days.size)
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
