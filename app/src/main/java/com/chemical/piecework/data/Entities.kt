package com.chemical.piecework.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "work_reports",
    indices = [Index(value = ["requestId"], unique = true)],
)
data class WorkReportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val product: String,
    val process: String,
    val qualified: String,
    val rework: String,
    val laborScrap: String,
    val materialScrap: String,
    val adjustment: String,
    val unit: String,
    /** 实际报工时间戳（毫秒）。 */
    val timestamp: Long,
    /** 计算得出的应发金额（元）。 */
    val payable: String,
    val snapshot: String = "",
    val voided: Boolean = false,
    val requestId: String = UUID.randomUUID().toString(),
)

/** 单价配置：产品+工序一份方案。 */
@Entity(tableName = "price_configs")
data class PriceConfigEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val product: String,
    val process: String,
    val unit: String,
    val qualifiedPrice: String,
    val reworkPrice: String,
    val materialScrapPrice: String,
    val laborScrapPrice: String,
    val tieredEnabled: Boolean = false,
    /** 阶梯价序列化："上限:单价,上限:单价"。 */
    val tiers: String = "",
    val teamEnabled: Boolean = false,
    val auxiliaryUnit: String? = null,
    val auxiliaryPerMain: String? = null,
)

/** 用户。 */
@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val id: String,
    val name: String,
    val teamSize: Int = 1,
)
