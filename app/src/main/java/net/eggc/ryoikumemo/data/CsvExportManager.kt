package net.eggc.ryoikumemo.data

import android.content.Context
import android.net.Uri
import android.util.Log

class CsvExportManager(
    private val context: Context,
    private val timelineRepository: TimelineRepository
) {
    private val tag = "CsvExportManager"

    suspend fun exportCsv(uri: Uri, targetNote: Note): Result<Unit> {
        Log.d(tag, "Starting CSV export for note: ${targetNote.name} (ID: ${targetNote.id})")
        return try {
            Log.d(tag, "Fetching all stamp items from repository...")
            val stamps = timelineRepository.getAllStampItems(targetNote.ownerId, targetNote.id)
            Log.d(tag, "Fetched ${stamps.size} stamps.")

            val csvContent = buildTimelineCsv(stamps)
            Log.d(tag, "CSV content generated successfully (length: ${csvContent.length} chars).")

            Log.d(tag, "Opening output stream for URI: $uri")
            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                outputStream.write(csvContent.toByteArray())
                outputStream.flush()
            } ?: throw Exception("Could not open output stream for the selected location.")

            Log.d(tag, "CSV export completed successfully.")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(tag, "Error during CSV export", e)
            Result.failure(e)
        }
    }
}
