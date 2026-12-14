package com.chemical.piecework

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.Closeable

data class SavedShift(
    val id: String,
    val time: Long,
    val detail: String,
    val total: String,
    val voided: Boolean = false,
)

// Snapshot the breakdown at posting time so later rule changes cannot alter history.
private fun Shift.breakdown(score: Score) = buildString {
    quick?.let { input ->
        appendLine(input.explanation(score, manual))
        appendLine("接班分数　${input.left}")
        appendLine("交班分数　${input.right}")
        append("整批 ${score.whole} 批 × 50.5 分")
        return@buildString
    }
    fun section(label: String, lines: List<Line>, subtotal: String) {
        appendLine("$label · $subtotal 分")
        for (line in lines) {
            if (line.code.isBlank() && line.points.isBlank()) continue
            appendLine("${line.code.trim()}　${line.points.trim()} 分")
        }
    }
    section("接班", incoming, score.left)
    section("交班", outgoing, score.right)
    val source = if (manual.isBlank()) "自动" else "手动"
    append("整批 ${score.whole} 批 × 50.5 分（$source）")
    if (score.ranges.isNotBlank()) append("\n批号范围：${score.ranges}")
}

class ShiftStore(context: Context) : Closeable {
    private val store = object : SQLiteOpenHelper(context.applicationContext, "shifts.db", null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("""CREATE TABLE shifts (
                id TEXT PRIMARY KEY NOT NULL, recorded INTEGER NOT NULL,
                detail TEXT NOT NULL, total TEXT NOT NULL, voided INTEGER NOT NULL DEFAULT 0
            )""")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            error("班次记录暂不支持从版本 $oldVersion 升级到 $newVersion")
        }
    }

    fun all(): List<SavedShift> = store.readableDatabase.rawQuery(
        "SELECT id, recorded, detail, total, voided FROM shifts ORDER BY recorded DESC, rowid DESC", null
    ).use { rows ->
        buildList {
            while (rows.moveToNext()) add(SavedShift(
                id = rows.getString(0), time = rows.getLong(1), detail = rows.getString(2),
                total = rows.getString(3), voided = rows.getInt(4) != 0,
            ))
        }
    }

    fun add(shift: Shift, time: Long) {
        require(shift.id.isNotBlank()) { "班次编号不能为空" }
        val db = store.writableDatabase
        db.beginTransaction()
        try {
            val saved = db.rawQuery("SELECT 1 FROM shifts WHERE id=?", arrayOf(shift.id))
                .use { it.moveToFirst() }
            if (!saved) {
                val score = shift.calculate()
                db.insertOrThrow("shifts", null, ContentValues().apply {
                    put("id", shift.id)
                    put("recorded", time)
                    put("detail", shift.breakdown(score))
                    put("total", score.total)
                })
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun void(id: String, voided: Boolean) {
        val values = ContentValues().apply { put("voided", if (voided) 1 else 0) }
        check(store.writableDatabase.update("shifts", values, "id=?", arrayOf(id)) == 1) {
            "未找到该班次，请刷新记录"
        }
    }

    override fun close() = store.close()
}
