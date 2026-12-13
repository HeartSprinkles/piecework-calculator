package com.chemical.piecework.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

class WorkRepository(private val db: AppDatabase) {
    private val reportDao = db.reportDao()
    private val priceDao = db.priceDao()

    val reports = reportDao.all()
    val prices = priceDao.all()
    val user = db.userDao().current()

    fun reportsBetween(from: Long, to: Long): Flow<List<WorkReportEntity>> =
        reportDao.between(from, to)

    suspend fun submit(report: WorkReportEntity, config: PriceConfigEntity) {
        require(report.id == 0L && report.requestId.isNotBlank()) { "报工请求标识无效" }
        db.withTransaction {
            check(!reportDao.hasRequest(report.requestId)) { "该报工已提交，请勿重复提交" }
            check(priceDao.find(config.id) == config) { "单价配置已修改或删除，请重新选择" }
            require(report.product == config.product && report.process == config.process &&
                (report.unit == config.unit || report.unit == config.auxiliaryUnit)) { "报工的产品、工序或单位与单价配置不一致" }
            reportDao.insert(report)
        }
    }

    suspend fun savePrice(price: PriceConfigEntity) {
        val product = price.product.trim()
        val process = price.process.trim()
        require(product.isNotEmpty() && process.isNotEmpty()) { "产品和工序不能为空" }
        db.withTransaction {
            val old = if (price.id == 0L) null else checkNotNull(priceDao.find(price.id)) {
                "单价配置已删除，请刷新后重试"
            }
            // 允许旧库同名记录原地修改单价，新增或改名时才查重。
            if (old == null || old.product.trim() != product || old.process.trim() != process) {
                check(!priceDao.hasName(product, process)) { "该产品和工序已有单价配置" }
            }
            val normalized = price.copy(product = product, process = process)
            if (old == null) priceDao.insert(normalized) else priceDao.update(normalized)
        }
    }

    suspend fun deletePrice(price: PriceConfigEntity) {
        db.withTransaction {
            check(priceDao.find(price.id) == price) { "单价配置已修改或删除，请刷新后重试" }
            priceDao.delete(price.id)
        }
    }

    suspend fun setVoided(id: Long, voided: Boolean) {
        check(reportDao.setVoided(id, voided) == 1) { "报工记录不存在" }
    }
}
