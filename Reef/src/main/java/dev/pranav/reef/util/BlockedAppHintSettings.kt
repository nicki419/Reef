package dev.pranav.reef.util

import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal object BlockedAppHintSettings {
    private const val KEY = "blocked_app_hint"

    private val _selection by lazy { MutableStateFlow(read()) }
    val selection: StateFlow<BlockedAppHint> by lazy { _selection.asStateFlow() }

    fun read(): BlockedAppHint = try {
        BlockedAppHint.fromStoredValue(prefs.getString(KEY, null))
    } catch (_: ClassCastException) {
        BlockedAppHint.NOTIFICATION
    }

    fun set(selection: BlockedAppHint) {
        prefs.edit { putString(KEY, selection.storedValue) }
        _selection.value = selection
    }
}
