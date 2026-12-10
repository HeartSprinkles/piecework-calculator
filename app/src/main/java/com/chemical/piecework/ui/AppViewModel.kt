package com.chemical.piecework.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chemical.piecework.core.PieceworkCalculator
import com.chemical.piecework.data.AppDatabase
import com.chemical.piecework.data.PriceConfigEntity
import com.chemical.piecework.data.WorkRepository
import com.chemical.piecework.data.WorkReportEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.YearMonth
import java.time.ZoneId

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = WorkRepository(AppDatabase.get(app))

    val reports = repo.reports
    val prices = repo.prices
    val user = repo.user

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _month = MutableStateFlow(YearMonth.now())
    val month: StateFlow<YearMonth> = _month.asStateFlow()

    private val _filterProcess = MutableStateFlow<String?>(null)
    val filterProcess: StateFlow<String?> = _filterProcess.asStateFlow()
    private val _filterProduct = MutableStateFlow<String?>(null)
    val filterProduct: StateFlow<String?> = _filterProduct.asStateFlow()
    private val _filterDate = MutableStateFlow<String?>(null)
    val filterDate: StateFlow<String?> = _filterDate.asStateFlow()

    fun setMonth(month: YearMonth) { _month.value = month }
    fun setFilter(process: String?, product: String?, date: String?) {
        _filterProcess.value = process
        _filterProduct.value = product
        _filterDate.value = date
    }

    fun clearMessage() { _message.value = null }

    /** 提交报工：使用 PieceworkCalculator 计算应发，连同实际时间戳落库。 */
    fun submitReport(
        product: String,
        process: String,
        unit: PieceworkCalculator.Unit,
        config: PriceConfigEntity?,
        quantity: PieceworkCalculator.ReportQuantity,
        teamSize: Int = 1,
    ) {
        if (config == null) {
            _message.value = "缺少该工序的单价配置"
            return
        }
        val priceConfig = config.toDomain()
        val result = PieceworkCalculator.calculate(priceConfig, quantity, teamSize)
        val report = WorkReportEntity(
            product = product,
            process = process,
            qualified = quantity.qualified.toDouble(),
            rework = quantity.rework.toDouble(),
            laborScrap = quantity.laborScrap.toDouble(),
            materialScrap = quantity.materialScrap.toDouble(),
            adjustment = quantity.adjustment.toDouble(),
            unit = unit.name,
            timestamp = System.currentTimeMillis(),
            payable = result.payable.toDouble(),
            syncState = WorkReportEntity.SYNC_PENDING,
        )
        viewModelScope.launch {
            repo.submit(report)
            _message.value = "报工已提交（应发 ¥${result.payable}）"
        }
    }

    fun savePrice(price: PriceConfigEntity) {
        viewModelScope.launch {
            repo.savePrice(price)
            _message.value = "单价配置已保存"
        }
    }

    fun deletePrice(price: PriceConfigEntity) {
        viewModelScope.launch { repo.deletePrice(price) }
    }

    fun retrySync() {
        viewModelScope.launch {
            repo.trySync()
            _message.value = "已尝试上传待同步报工"
        }
    }

    /** 按月汇总报工流水。 */
    suspend fun reportsForMonth(month: YearMonth): List<WorkReportEntity> {
        val zone = ZoneId.systemDefault()
        val from = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val to = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return repo.reportsBetween(from, to)
    }
}

private fun PriceConfigEntity.toDomain(): PieceworkCalculator.PriceConfig {
    val tiers = tiers.split(",").filter { it.isNotBlank() }.mapNotNull { part ->
        val kv = part.split(":")
        if (kv.size == 2) {
            runCatching {
                PieceworkCalculator.Tier(
                    upTo = BigDecimal(kv[0]),
                    pricePerUnit = BigDecimal(kv[1]),
                )
            }.getOrNull()
        } else null
    }
    val unit = runCatching { PieceworkCalculator.Unit.valueOf(unit) }
        .getOrDefault(PieceworkCalculator.Unit.PIECE)
    val aux = auxiliaryUnit?.let { name ->
        runCatching {
            PieceworkCalculator.UnitConversion(
                auxiliaryUnit = PieceworkCalculator.Unit.valueOf(name),
                auxiliaryPerMain = BigDecimal.valueOf(auxiliaryPerMain ?: 1.0),
            )
        }.getOrNull()
    }
    return PieceworkCalculator.PriceConfig(
        product = product,
        process = process,
        unit = unit,
        qualifiedPrice = BigDecimal.valueOf(qualifiedPrice),
        reworkPrice = BigDecimal.valueOf(reworkPrice),
        materialScrapPrice = BigDecimal.valueOf(materialScrapPrice),
        laborScrapPrice = BigDecimal.valueOf(laborScrapPrice),
        tieredEnabled = tieredEnabled,
        tiers = tiers,
        teamEnabled = teamEnabled,
        auxiliary = aux,
    )
}
