package net.eggc.ryoikumemo.ui

import net.eggc.ryoikumemo.data.StampItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

fun hasStampChanges(original: StampItem, timestamp: Long, note: String): Boolean =
    timestamp != original.timestamp || note != original.note

/** 未保存の変更があるときは、画面を離れる操作を確認が取れるまで保留する */
class LeaveGuard {
    var hasUnsavedChanges = false

    private var pendingAction: (() -> Unit)? = null
    private val _isConfirming = MutableStateFlow(false)
    val isConfirming: StateFlow<Boolean> = _isConfirming.asStateFlow()

    fun request(action: () -> Unit) {
        if (hasUnsavedChanges) {
            pendingAction = action
            _isConfirming.value = true
        } else {
            action()
        }
    }

    fun discard() {
        val action = pendingAction
        hasUnsavedChanges = false
        keepEditing()
        action?.invoke()
    }

    fun keepEditing() {
        pendingAction = null
        _isConfirming.value = false
    }
}
