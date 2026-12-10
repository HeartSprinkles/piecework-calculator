package com.chemical.piecework.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** 报工流水。syncState: PENDING / SYNCED。 */
@Entity(tableName = "work_reports")
data class WorkReportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val product: String,
    val process: String,
    val qualified: Double,
    val rework: Double,
    val laborScrap: Double,
    val materialScrap: Double,
    val adjustment: Double,
    val unit: String,
    /** 实际报工时间戳（毫秒）；离线暂存恢复后保留原始值，不用上传时刻覆盖。 */
    val timestamp: Long,
    /** 计算得出的应发金额（元）。 */
    val payable: Double,
    val syncState: String = SYNC_PENDING,
) {
    companion object {
        const val SYNC_PENDING = "PENDING"
        const val SYNC_SYNCED = "SYNCED"
    }
}

/** 单价配置：产品+工序一份方案。 */
@Entity(tableName = "price_configs")
data class PriceConfigEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val product: String,
    val process: String,
    val unit: String,
    val qualifiedPrice: Double,
    val reworkPrice: Double,
    val materialScrapPrice: Double,
    val laborScrapPrice: Double,
    val tieredEnabled: Boolean = false,
    /** 阶梯价序列化："上限:单价,上限:单价"。 */
    val tiers: String = "",
    val teamEnabled: Boolean = false,
    val auxiliaryUnit: String? = null,
    val auxiliaryPerMain: Double? = null,
)

/** 用户。 */
@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val id: String,
    val name: String,
    val teamSize: Int = 1,
)
