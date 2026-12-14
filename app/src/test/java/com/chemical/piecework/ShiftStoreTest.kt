package com.chemical.piecework

import android.content.Context
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class ShiftStoreTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val shift = Shift(
        UUID.randomUUID().toString(),
        listOf(Line("1-513", "2"), Line("", "")),
        listOf(Line("1-515", "3")),
        manual = "1",
    )

    @Before fun reset() {
        context.deleteDatabase("shifts.db")
    }

    @Test fun retryPreservesFirstSnapshotAndVoidAcrossReopen() {
        val original = ShiftStore(context).use { store ->
            store.add(shift, 100L)
            val row = store.all().single()
            assertEquals(shift.id, row.id)
            assertEquals(100L, row.time)
            assertEquals(shift.calculate().total, row.total)
            assertTrue(row.detail.contains("1-513"))
            assertTrue(row.detail.contains("1-515"))
            assertTrue(row.detail.contains("手动"))
            assertFalse(row.detail.lines().any { it.trim() == "分" })
            store.void(shift.id, true)
            row
        }
        ShiftStore(context).use { store ->
            store.add(shift.copy(manual = "2"), 200L)
            assertEquals(original.copy(voided = true), store.all().single())
            store.void(shift.id, false)
            assertEquals(original, store.all().single())
        }
    }

    @Test fun invalidPostDoesNotReserveIdAndIdenticalShiftsHaveSeparateRecords() {
        ShiftStore(context).use { store ->
            assertThrows(IllegalArgumentException::class.java) { store.add(shift.copy(id = ""), 0L) }
            assertTrue(runCatching { store.add(shift.copy(manual = "abc"), 0L) }.isFailure)
            assertTrue(store.all().isEmpty())
            val other = shift.copy(id = UUID.randomUUID().toString())
            store.add(other, 20L)
            store.add(shift, 10L)
            assertEquals(listOf(other.id, shift.id), store.all().map { it.id })
            assertThrows(IllegalStateException::class.java) { store.void("missing", true) }
        }
    }

    @Test fun localMonthKeepsVoidsVisibleAndCountsOnlyValidPoints() {
        val zone = ZoneId.of("Asia/Shanghai")
        val month = YearMonth.of(2024, 2)
        val start = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val rows = listOf(
            SavedShift("before", start - 1, "", "1"), SavedShift("first", start, "", "0.1"),
            SavedShift("void", start + 1, "", "5", true), SavedShift("last", end - 1, "", "0.2"),
            SavedShift("after", end, "", "1"),
        )
        val visible = rows.inMonth(month, zone)
        assertEquals(listOf("first", "void", "last"), visible.map { it.id })
        assertEquals("0.3", visible.totalPoints())
        assertEquals("0", visible.filter { it.voided }.totalPoints())
        assertEquals("5.3", visible.map { it.copy(voided = false) }.totalPoints())
    }
}
