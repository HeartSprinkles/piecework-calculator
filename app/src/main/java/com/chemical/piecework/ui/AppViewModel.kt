package com.chemical.piecework.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chemical.piecework.data.AppDatabase
import com.chemical.piecework.data.PriceConfigEntity
import com.chemical.piecework.data.WorkRepository
import com.chemical.piecework.data.WorkReportEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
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

    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val monthlyReports = month.flatMapLatest { selected ->
        val zone = ZoneId.systemDefault()
        fun YearMonth.start() = atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        repo.reportsBetween(selected.start(), selected.plusMonths(1).start()).map { selected to it }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private fun write(onSuccess: () -> Unit = {}, action: suspend () -> String) {
        if (!_busy.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                _message.value = action()
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = when (e) {
                    is IllegalArgumentException, is IllegalStateException -> e.message ?: "请检查输入"
                    else -> "本地写入失败，请检查剩余空间后重试"
                }
            } finally {
                _busy.value = false
            }
        }
    }

    internal fun submitReport(config: PriceConfigEntity, draft: ReportDraft, onSuccess: () -> Unit) = write(onSuccess) {
        val report = draft.prepare(config, System.currentTimeMillis())
        repo.submit(report, config)
        "已保存到本机，应发 ¥${report.payable}"
    }

    fun savePrice(price: PriceConfigEntity, onSuccess: () -> Unit) = write(onSuccess) {
        repo.savePrice(price.validated())
        "已保存单价配置"
    }

    fun deletePrice(price: PriceConfigEntity) = write {
        repo.deletePrice(price)
        "已删除配置，历史报工仍保留"
    }

    fun setVoided(id: Long, voided: Boolean) = write {
        repo.setVoided(id, voided)
        if (voided) "已作废，不再计入工资" else "已恢复并计入工资"
    }
}
