package net.eggc.ryoikumemo.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch

/** 画面の回転では購読を張り直さない */
val WhileUiSubscribed: SharingStarted = SharingStarted.WhileSubscribed(5_000)

/** 失敗してもアプリを落とさず、[onFailure] で利用者に伝える */
fun ViewModel.launchCatching(onFailure: suspend () -> Unit, block: suspend () -> Unit): Job =
    viewModelScope.launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(this@launchCatching::class.simpleName, "operation failed", e)
            onFailure()
        }
    }
