package com.chemical.piecework

import android.content.Context
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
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
class LedgerTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val rate = Rate(product = "轴", process = "车削", good = "1.25")
    private val receipt = Receipt("ticket", "轴", "车削", 100L, 125L, "合格 1 件")

    @Before fun reset() {
        context.deleteDatabase("payroll.db")
        context.deleteDatabase("piecework.db")
    }

    @Test fun revisionsProtectEditsDeletesAndNewPosts() {
        Ledger(context).use { book ->
            book.save(rate)
            val first = book.rates().single()
            assertEquals(rate.copy(revision = 1), first)
            assertThrows(IllegalStateException::class.java) { book.save(rate) }
            assertThrows(IllegalArgumentException::class.java) {
                book.save(rate.copy(id = "other", process = " 车削 "))
            }
            book.save(first.copy(good = "2"))
            assertThrows(IllegalStateException::class.java) { book.save(first) }
            assertThrows(IllegalStateException::class.java) { book.delete(first) }
            assertThrows(IllegalStateException::class.java) { book.post(first, receipt) }
            assertTrue(book.receipts().isEmpty())
            val second = book.rates().single()
            assertEquals(first.copy(revision = 2, good = "2"), second)
            book.delete(second)
            assertThrows(IllegalStateException::class.java) { book.save(second) }
            assertTrue(book.rates().isEmpty())
        }
    }

    @Test fun retryKeepsFirstReceiptAndVoidStateAcrossReopen() {
        val newer = receipt.copy(id = "later", time = 200L)
        Ledger(context).use { book ->
            book.save(rate)
            val saved = book.rates().single()
            book.post(saved, newer)
            book.post(saved, receipt)
            book.post(saved, receipt.copy(time = 300L))
            assertEquals(listOf(newer, receipt), book.receipts())
            book.setVoided(receipt.id, true)
            book.delete(saved)
        }
        Ledger(context).use { book ->
            book.post(rate.copy(revision = 1), receipt)
            assertEquals(listOf(newer, receipt.copy(voided = true)), book.receipts())
            book.setVoided(receipt.id, false)
            assertEquals(listOf(newer, receipt), book.receipts())
        }
    }

    @Test fun v1PreservesBothNamesAndImportsOnlyOnce() {
        legacy(1)
        val original = context.getDatabasePath("piecework.db")
        val bytes = original.readBytes()
        Ledger(context).use { book ->
            val rates = book.rates()
            assertEquals(2, rates.map { it.id }.distinct().size)
            assertEquals(listOf("1.25", "2.5"), rates.map { it.good })
            assertTrue(rates.all { it.product == "轴" && it.process == "车削" && it.revision == 1 })
            assertEquals(Measure.KILOGRAM, rates.first().auxiliary)
            assertEquals("10:1.25", rates.first().tiers)
            val imported = book.receipts().single()
            assertEquals(124L, imported.cents)
            assertTrue(imported.detail.contains("合格 3"))
            book.setVoided(imported.id, true)
            book.save(rates.first().copy(good = "3"))
            book.delete(rates.last())
        }
        Ledger(context).use { book ->
            assertEquals("3", book.rates().single().good)
            assertTrue(book.receipts().single().voided)
        }
        assertArrayEquals(bytes, original.readBytes())
    }

    @Test fun v2KeepsRequestSnapshotAndExactDecimals() {
        legacy(2)
        Ledger(context).use { book ->
            val saved = book.rates().first()
            assertEquals("1.25000000000000001", saved.good)
            assertEquals(receipt.copy(cents = -124L, detail = "历史快照", voided = true), book.receipts().single())
            book.post(saved, receipt)
            assertTrue(book.receipts().single().voided)
            book.setVoided(receipt.id, false)
            assertEquals(-124L, book.receipts().single().cents)
        }
    }

    private fun legacy(version: Int) {
        val numeric = if (version == 1) "REAL" else "TEXT"
        val extra = if (version == 1) "syncState TEXT" else "snapshot TEXT, voided INTEGER, requestId TEXT UNIQUE"
        val report = if (version == 1) "1.235, 'PENDING'" else "'-1.235', '历史快照', 1, 'ticket'"
        val price = if (version == 1) "1.25" else "1.25000000000000001"
        context.openOrCreateDatabase("piecework.db", Context.MODE_PRIVATE, null).use { db ->
            db.version = version
            db.execSQL("""CREATE TABLE price_configs(id INTEGER PRIMARY KEY, product TEXT, process TEXT,
                unit TEXT, qualifiedPrice $numeric, reworkPrice $numeric, materialScrapPrice $numeric,
                laborScrapPrice $numeric, tieredEnabled INTEGER, tiers TEXT, teamEnabled INTEGER,
                auxiliaryUnit TEXT, auxiliaryPerMain $numeric)""")
            db.execSQL("""INSERT INTO price_configs VALUES
                (1,'轴','车削','PIECE','$price',0,0,0,1,'10:1.25',1,'KILOGRAM',0.25),
                (2,'轴','车削','件',2.5,0,0,0,0,'',0,NULL,NULL)""")
            db.execSQL("""CREATE TABLE work_reports(id INTEGER PRIMARY KEY, product TEXT, process TEXT,
                qualified $numeric, rework $numeric, laborScrap $numeric, materialScrap $numeric,
                adjustment $numeric, unit TEXT, timestamp INTEGER, payable $numeric, $extra)""")
            db.execSQL("INSERT INTO work_reports VALUES (7,'轴','车削',3,0,0,0,0,'件',100,$report)")
        }
    }
}
