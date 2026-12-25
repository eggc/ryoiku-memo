package net.eggc.ryoikumemo

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import net.eggc.ryoikumemo.data.StampItem
import net.eggc.ryoikumemo.data.StampType
import net.eggc.ryoikumemo.ui.feature.graph.createGraphPdf
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class GraphPdfTest {

    @Test
    fun createsSinglePage() {
        val month = LocalDate.of(2026, 1, 1)
        fun stamp(type: StampType, day: Int, hour: Int) = StampItem(
            LocalDateTime.of(2026, 1, day, hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
            type,
            "",
        )
        val items = (1..31).flatMap { day ->
            listOf(
                stamp(StampType.WAKE_UP, day, 6 + day % 2),
                stamp(StampType.MEDICATION, day, 8),
                stamp(StampType.MEAL, day, 8),
                stamp(StampType.OUTING, day, 14),
                stamp(StampType.SLEEP, day, 21 - day % 3),
            )
        }
        val cacheDir = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir

        val file = createGraphPdf(cacheDir, month, items, StampType.entries.toSet())

        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { assertEquals(1, it.pageCount) }
        }
    }
}
