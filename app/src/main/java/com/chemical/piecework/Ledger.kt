package com.chemical.piecework

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.Closeable
import java.math.BigDecimal
import java.math.RoundingMode

class Ledger(context: Context) : Closeable {
    private val store = PayrollStore(context.applicationContext)

    fun rates(): List<Rate> = store.readableDatabase.rawQuery(
        "SELECT * FROM rates ORDER BY product, process, rowid", null
    ).use { rows -> buildList { while (rows.moveToNext()) add(rows.rate()) } }

    fun receipts(): List<Receipt> = store.readableDatabase.rawQuery(
        "SELECT * FROM receipts ORDER BY recorded DESC, rowid DESC", null
    ).use { rows ->
        buildList {
            while (rows.moveToNext()) add(Receipt(
                id = rows.text("id"), product = rows.text("product"), process = rows.text("process"),
                time = rows.number("recorded"), cents = rows.number("cents"),
                detail = rows.text("detail"), voided = rows.flag("voided")
            ))
        }
    }

    fun save(rate: Rate) = write {
        val next = rate.copy(product = rate.product.trim(), process = rate.process.trim())
        require(next.id.isNotBlank() && next.product.isNotBlank() && next.process.isNotBlank()) {
            "请填写产品和工序"
        }
        require(next.revision in 0 until Int.MAX_VALUE)
        val current = findRate(rate.id)
        check(if (next.revision == 0) current == null else current?.revision == next.revision) { STALE }
        // Historical duplicates may keep their names. Only new names need to be available.
        if (current == null || current.product != next.product || current.process != next.process) {
            val taken = rawQuery("SELECT 1 FROM rates WHERE product=? AND process=? LIMIT 1",
                arrayOf(next.product, next.process)).use { it.moveToFirst() }
            require(!taken) { "该产品和工序已有计价方案" }
        }
        val values = next.copy(revision = next.revision + 1).values()
        if (current == null) insertOrThrow("rates", null, values)
        else check(update("rates", values, "id=? AND revision=?", next.key()) == 1) { STALE }
    }

    fun delete(rate: Rate) = write {
        check(delete("rates", "id=? AND revision=?", rate.key()) == 1) { STALE }
    }

    fun post(rate: Rate, receipt: Receipt) = write {
        require(receipt.id.isNotBlank())
        // A retry must not undo a later void or require a rate that has since been deleted.
        val posted = rawQuery("SELECT 1 FROM receipts WHERE id=?", arrayOf(receipt.id))
            .use { it.moveToFirst() }
        if (posted) return@write
        check(findRate(rate.id) == rate) { STALE }
        require(receipt.product == rate.product && receipt.process == rate.process) { "报工与方案不匹配" }
        insertReceipt(receipt)
    }

    fun setVoided(id: String, voided: Boolean) = write {
        val values = ContentValues().apply { put("voided", voided) }
        check(update("receipts", values, "id=?", arrayOf(id)) == 1) { "未找到报工记录" }
    }

    private fun write(action: SQLiteDatabase.() -> Unit) {
        val db = store.writableDatabase
        db.beginTransaction()
        try {
            db.action()
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    override fun close() = store.close()
}

private const val STALE = "计价方案已变更或删除，请刷新后重试"
private fun Rate.key() = arrayOf(id, revision.toString())
private fun SQLiteDatabase.findRate(id: String): Rate? =
    rawQuery("SELECT * FROM rates WHERE id=?", arrayOf(id)).use { if (it.moveToFirst()) it.rate() else null }

private fun Cursor.text(column: String): String = getString(getColumnIndexOrThrow(column)).orEmpty()
private fun Cursor.number(column: String) = getLong(getColumnIndexOrThrow(column))
private fun Cursor.flag(column: String) = number(column) != 0L

private fun Cursor.rate() = Rate(
    id = text("id"), revision = number("revision").toInt(), product = text("product"),
    process = text("process"), unit = Measure.valueOf(text("unit")), good = text("good"),
    redo = text("redo"), material = text("material"), penalty = text("penalty"), tiers = text("tiers"),
    team = flag("team"), auxiliary = text("auxiliary").takeIf { it.isNotEmpty() }?.let { Measure.valueOf(it) },
    ratio = text("ratio")
)

private fun Rate.values() = ContentValues().also { row ->
    row.put("id", id)
    row.put("revision", revision)
    row.put("product", product)
    row.put("process", process)
    row.put("unit", unit.name)
    row.put("good", good)
    row.put("redo", redo)
    row.put("material", material)
    row.put("penalty", penalty)
    row.put("tiers", tiers)
    row.put("team", team)
    row.put("auxiliary", auxiliary?.name)
    row.put("ratio", ratio)
}

private fun SQLiteDatabase.insertReceipt(receipt: Receipt) {
    insertOrThrow("receipts", null, ContentValues().apply {
        put("id", receipt.id)
        put("product", receipt.product)
        put("process", receipt.process)
        put("recorded", receipt.time)
        put("cents", receipt.cents)
        put("detail", receipt.detail)
        put("voided", receipt.voided)
    })
}

private class PayrollStore(private val context: Context) : SQLiteOpenHelper(context, "payroll.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE rates (
            id TEXT PRIMARY KEY NOT NULL, revision INTEGER NOT NULL CHECK(revision >= 1),
            product TEXT NOT NULL, process TEXT NOT NULL, unit TEXT NOT NULL,
            good TEXT NOT NULL, redo TEXT NOT NULL, material TEXT NOT NULL, penalty TEXT NOT NULL,
            tiers TEXT NOT NULL, team INTEGER NOT NULL, auxiliary TEXT, ratio TEXT NOT NULL)""")
        db.execSQL("CREATE INDEX rate_names ON rates(product, process)")
        db.execSQL("""CREATE TABLE receipts (
            id TEXT PRIMARY KEY NOT NULL, product TEXT NOT NULL, process TEXT NOT NULL,
            recorded INTEGER NOT NULL, cents INTEGER NOT NULL, detail TEXT NOT NULL, voided INTEGER NOT NULL)""")
        db.execSQL("CREATE INDEX receipt_dates ON receipts(recorded)")

        // SQLiteOpenHelper commits the schema, imported rows and version together.
        val file = context.getDatabasePath("piecework.db")
        if (!file.isFile) return
        // Android's default corruption handler can delete the original even on a read-only open.
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY,
            { error("旧账本损坏，已停止导入并保留原文件") }).use { old ->
            old.rawQuery("SELECT * FROM price_configs ORDER BY id", null).use { rows ->
                while (rows.moveToNext()) db.insertOrThrow("rates", null, rows.oldRate().values())
            }
            old.rawQuery("SELECT * FROM work_reports ORDER BY id", null).use { rows ->
                while (rows.moveToNext()) db.insertReceipt(rows.oldReceipt())
            }
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) =
        error("暂不支持账本升级 $oldVersion → $newVersion")
}

private fun String.measure() = Measure.entries.first { it.name == this || it.label == this }

private fun Cursor.decimal(column: String): String {
    val index = getColumnIndexOrThrow(column)
    return when (getType(index)) {
        Cursor.FIELD_TYPE_NULL -> ""
        Cursor.FIELD_TYPE_FLOAT -> BigDecimal.valueOf(getDouble(index)).stripTrailingZeros().toPlainString()
        else -> text(column)
    }
}

private fun Cursor.oldRate() = Rate(
    id = "legacy-rate-${number("id")}", revision = 1,
    product = text("product").trim(), process = text("process").trim(), unit = text("unit").measure(),
    good = decimal("qualifiedPrice"), redo = decimal("reworkPrice"),
    material = decimal("materialScrapPrice"), penalty = decimal("laborScrapPrice"),
    tiers = if (flag("tieredEnabled")) text("tiers") else "", team = flag("teamEnabled"),
    auxiliary = text("auxiliaryUnit").takeIf { it.isNotBlank() }?.measure(), ratio = decimal("auxiliaryPerMain")
)

private fun Cursor.oldReceipt(): Receipt {
    val request = getColumnIndex("requestId")
    val snapshot = getColumnIndex("snapshot")
    val detail = if (snapshot >= 0) text("snapshot") else ""
    val amount = decimal("payable").toBigDecimal().movePointRight(2).setScale(0, RoundingMode.HALF_UP)
    return Receipt(
        id = if (request >= 0) text("requestId") else "legacy-report-${number("id")}",
        product = text("product"), process = text("process"), time = number("timestamp"),
        cents = amount.longValueExact(), voided = getColumnIndex("voided") >= 0 && flag("voided"),
        detail = detail.ifBlank {
            "原报工（${text("unit")}）合格 ${decimal("qualified")}，返工 ${decimal("rework")}，" +
                "料废 ${decimal("materialScrap")}，工废 ${decimal("laborScrap")}，调整 ${decimal("adjustment")} 元"
        }
    )
}
