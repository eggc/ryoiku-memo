package net.eggc.ryoikumemo.data

import android.content.Context
import android.net.Uri

class CsvImportManager(
    private val context: Context,
    private val timelineRepository: TimelineRepository
) {
    suspend fun importCsv(uri: Uri, targetNote: Note): Result<Int> {
        return try {
            val lines = context.contentResolver.openInputStream(uri)
                ?.use { it.bufferedReader().readLines() }
                .orEmpty()

            if (lines.size < 2) {
                return Result.failure(Exception("ファイルが空か、データがありません"))
            }

            val stamps = parseTimelineCsv(lines)

            // 100件ずつのチャンクに分けて一括保存を実行
            assignUniqueTimestamps(stamps).chunked(100).forEach { chunk ->
                timelineRepository.saveStamps(targetNote.ownerId, targetNote.id, chunk)
            }

            Result.success(stamps.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
