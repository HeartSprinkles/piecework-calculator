package com.chemical.piecework.data

import android.database.Cursor
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.math.BigDecimal
import java.util.UUID

val MIGRATION_1_2: Migration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE work_reports_v2 (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                product TEXT NOT NULL, process TEXT NOT NULL,
                qualified TEXT NOT NULL, rework TEXT NOT NULL,
                laborScrap TEXT NOT NULL, materialScrap TEXT NOT NULL,
                adjustment TEXT NOT NULL, unit TEXT NOT NULL,
                timestamp INTEGER NOT NULL, payable TEXT NOT NULL,
                snapshot TEXT NOT NULL, voided INTEGER NOT NULL, requestId TEXT NOT NULL
            )"""
        )
        db.query("SELECT * FROM work_reports").use { row ->
            while (row.moveToNext()) {
                db.execSQL(
                    """INSERT INTO work_reports_v2
                        (id, product, process, qualified, rework, laborScrap, materialScrap,
                         adjustment, unit, timestamp, payable, snapshot, voided, requestId)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, '', 0, ?)""",
                    arrayOf<Any?>(
                        row.number("id"), row.text("product"), row.text("process"),
                        row.decimal("qualified"), row.decimal("rework"), row.decimal("laborScrap"),
                        row.decimal("materialScrap"), row.decimal("adjustment"), row.text("unit"),
                        row.number("timestamp"), row.decimal("payable"), UUID.randomUUID().toString(),
                    ),
                )
            }
        }
        db.replaceTable("work_reports")
        db.execSQL("CREATE UNIQUE INDEX index_work_reports_requestId ON work_reports(requestId)")

        db.execSQL(
            """CREATE TABLE price_configs_v2 (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                product TEXT NOT NULL, process TEXT NOT NULL, unit TEXT NOT NULL,
                qualifiedPrice TEXT NOT NULL, reworkPrice TEXT NOT NULL,
                materialScrapPrice TEXT NOT NULL, laborScrapPrice TEXT NOT NULL,
                tieredEnabled INTEGER NOT NULL, tiers TEXT NOT NULL, teamEnabled INTEGER NOT NULL,
                auxiliaryUnit TEXT, auxiliaryPerMain TEXT
            )"""
        )
        db.query("SELECT * FROM price_configs").use { row ->
            while (row.moveToNext()) {
                db.execSQL(
                    """INSERT INTO price_configs_v2
                        (id, product, process, unit, qualifiedPrice, reworkPrice, materialScrapPrice,
                         laborScrapPrice, tieredEnabled, tiers, teamEnabled, auxiliaryUnit, auxiliaryPerMain)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                    arrayOf<Any?>(
                        row.number("id"), row.text("product"), row.text("process"), row.text("unit"),
                        row.decimal("qualifiedPrice"), row.decimal("reworkPrice"),
                        row.decimal("materialScrapPrice"), row.decimal("laborScrapPrice"),
                        row.number("tieredEnabled"), row.text("tiers"), row.number("teamEnabled"),
                        row.text("auxiliaryUnit"), row.decimal("auxiliaryPerMain"),
                    ),
                )
            }
        }
        db.replaceTable("price_configs")
    }
}

private fun Cursor.number(column: String) = getLong(getColumnIndexOrThrow(column))
private fun Cursor.text(column: String): String? = getString(getColumnIndexOrThrow(column))

// 直接读取 v1 REAL，避免 SQLite CAST AS TEXT 截断有效位。金额仍为元，不做舍入。
private fun Cursor.decimal(column: String): String? {
    val index = getColumnIndexOrThrow(column)
    if (isNull(index)) return null
    val value = getDouble(index)
    check(value.isFinite()) { "旧数据的 $column 字段不是有限小数，无法迁移" }
    return BigDecimal.valueOf(value).toPlainString()
}

private fun SupportSQLiteDatabase.replaceTable(table: String) {
    // 已删除记录可能持有历史最大 ID，空表也要保留自增进度。
    execSQL(
        """INSERT INTO sqlite_sequence(name, seq)
           SELECT '${table}_v2', seq FROM sqlite_sequence WHERE name = '$table'
           AND NOT EXISTS (SELECT 1 FROM sqlite_sequence WHERE name = '${table}_v2')"""
    )
    execSQL(
        """UPDATE sqlite_sequence SET seq = max(seq, coalesce(
           (SELECT seq FROM sqlite_sequence WHERE name = '$table'), 0)) WHERE name = '${table}_v2'"""
    )
    execSQL("DROP TABLE $table")
    execSQL("ALTER TABLE ${table}_v2 RENAME TO $table")
}
