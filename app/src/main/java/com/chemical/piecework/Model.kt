package com.chemical.piecework

import java.util.UUID

enum class Measure(val label: String) {
    PIECE("件"), KILOGRAM("千克"), TON("吨"), SQUARE_METER("平方米"), METER("米"), WORK_HOUR("工时")
}

data class Rate(
    val id: String = UUID.randomUUID().toString(),
    val revision: Int = 0,
    val product: String = "", val process: String = "",
    val unit: Measure = Measure.PIECE,
    val good: String = "", val redo: String = "", val material: String = "", val penalty: String = "",
    val tiers: String = "", val team: Boolean = false,
    val auxiliary: Measure? = null, val ratio: String = "",
)

data class Ticket(
    val id: String = UUID.randomUUID().toString(),
    val good: String = "", val redo: String = "", val material: String = "", val scrap: String = "",
    val adjustment: String = "", val people: String = "", val useAuxiliary: Boolean = false,
)

data class Receipt(val id: String, val product: String, val process: String, val time: Long,
    val cents: Long, val detail: String, val voided: Boolean = false)

fun Long.yuan(): String = java.math.BigDecimal.valueOf(this, 2).toPlainString()
