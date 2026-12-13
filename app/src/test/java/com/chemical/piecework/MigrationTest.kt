package com.chemical.piecework.data

import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class MigrationTest {
    @Test fun upgradeAndCorrectPayroll() {
        val context = RuntimeEnvironment.getApplication()
        val file = "migration-test.db"
        context.deleteDatabase(file)
        context.openOrCreateDatabase(file, Context.MODE_PRIVATE, null).use { old ->
            old.execSQL("CREATE TABLE users(id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, teamSize INTEGER NOT NULL)")
            old.execSQL("INSERT INTO users VALUES('u','张',3)")
            old.execSQL("""CREATE TABLE work_reports(id INTEGER PRIMARY KEY AUTOINCREMENT, product TEXT, process TEXT,
                qualified REAL, rework REAL, laborScrap REAL, materialScrap REAL, adjustment REAL, unit TEXT,
                timestamp INTEGER, payable REAL, syncState TEXT)""")
            old.execSQL("INSERT INTO work_reports VALUES(7,'P','S',1,0,0,0,0,'PIECE',99,12.34,'SYNCED')")
            old.execSQL("""CREATE TABLE price_configs(id INTEGER PRIMARY KEY AUTOINCREMENT, product TEXT, process TEXT,
                unit TEXT, qualifiedPrice REAL, reworkPrice REAL, materialScrapPrice REAL, laborScrapPrice REAL,
                tieredEnabled INTEGER, tiers TEXT, teamEnabled INTEGER, auxiliaryUnit TEXT, auxiliaryPerMain REAL)""")
            repeat(2) { old.execSQL("INSERT INTO price_configs VALUES(NULL,'P','S','PIECE',12.34,0,0,0,0,'',0,NULL,NULL)") }
            old.version = 1
        }
        val db = Room.databaseBuilder(context, AppDatabase::class.java, file).addMigrations(MIGRATION_1_2).build()
        try {
            runBlocking {
                val repo = WorkRepository(db)
                val row = repo.reports.first().single()
                assertEquals(7L, row.id)
                assertEquals("12.34", row.payable)
                assertEquals(3, repo.user.first()?.teamSize)
                val configs = repo.prices.first()
                assertEquals(2, configs.size)
                val price = configs.first()
                assertTrue(runCatching { repo.savePrice(price.copy(id = 0)) }.exceptionOrNull() is IllegalStateException)
                repo.setVoided(7, true)
                assertTrue(repo.reportsBetween(99, 100).first().isEmpty())
                repo.setVoided(7, false)
                assertEquals(1, repo.reportsBetween(99, 100).first().size)
                val new = row.copy(id = 0, requestId = "second", timestamp = 100)
                repo.submit(new, price)
                assertTrue(runCatching { repo.submit(new, price) }.exceptionOrNull() is IllegalStateException)
                assertEquals(2, repo.reports.first().size)
                assertEquals(1, repo.reportsBetween(99, 100).first().size)
            }
        } finally {
            db.close()
            context.deleteDatabase(file)
        }
    }
}
