package com.chemical.piecework

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class Book(val rows: List<SavedShift>)
data class Session(val book: Book? = null, val busy: Boolean = false, val error: String? = null)

class Workbench(app: Application) : AndroidViewModel(app) {
    private val appContext = app.applicationContext
    private val state = MutableStateFlow(Session())
    val session = state.asStateFlow()

    init { reload() }

    fun reload() = update { }
    fun dismiss() { state.value = state.value.copy(error = null) }
    fun save(shift: Shift, done: () -> Unit) = update(done) { add(shift, System.currentTimeMillis()) }
    fun change(id: String, voided: Boolean) = update { void(id, voided) }

    private fun update(done: () -> Unit = {}, change: ShiftStore.() -> Unit) {
        val old = state.value
        if (old.busy) return
        state.value = old.copy(busy = true, error = null)
        viewModelScope.launch {
            var committed = false
            val book = try {
                withContext(Dispatchers.IO) {
                    ShiftStore(appContext).use {
                        it.change()
                        committed = true
                        Book(it.all())
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = when {
                    committed -> "请重新读取账本后核对结果"
                    e is IllegalArgumentException || e is IllegalStateException -> e.message ?: "请检查输入"
                    else -> "无法访问本地账本，请检查存储空间后重试"
                }
                state.value = Session(if (committed) null else old.book, error = message)
                return@launch
            }
            state.value = Session(book)
            done()
        }
    }
}
