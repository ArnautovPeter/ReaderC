package io.github.arnautovpeter.readerc.translation

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException

internal data class TranslatorState(
    val targets: List<TranslatorTarget> = emptyList(),
    val pickerOpen: Boolean = false,
    val unavailable: Boolean = false,
    val preferenceFailed: Boolean = false,
    val busy: Boolean = false,
)

/** Scoped to the selection popup; no Activity or coroutine outlives its owner. */
internal class TranslatorController(
    private val actions: SelectedTextActions,
    private val preferences: TranslatorPreferencesStore,
    private val scope: CoroutineScope,
    private val onLaunched: () -> Unit,
) {
    private val mutableState = MutableStateFlow(TranslatorState())
    val state = mutableState.asStateFlow()

    fun request(
        text: String,
        changeApp: Boolean = false,
    ) {
        if (state.value.busy) return
        mutableState.value = state.value.copy(busy = true)
        scope.launch {
            try {
                val available = actions.targets()
                mutableState.value = state.value.copy(targets = available, unavailable = available.isEmpty())
                val preferred =
                    try {
                        preferences.preferred.first()
                    } catch (_: IOException) {
                        mutableState.value = state.value.copy(preferenceFailed = true)
                        null
                    }
                val selected = available.find { it.component == preferred }
                if (!changeApp && selected != null) {
                    launch(text, selected)
                } else {
                    mutableState.value = state.value.copy(pickerOpen = available.isNotEmpty())
                }
            } finally {
                mutableState.value = state.value.copy(busy = false)
            }
        }
    }

    fun choose(
        text: String,
        target: TranslatorTarget,
    ) {
        if (state.value.busy) return
        mutableState.value = state.value.copy(pickerOpen = false, busy = true)
        scope.launch {
            try {
                launch(text, target)
            } finally {
                mutableState.value = state.value.copy(busy = false)
            }
        }
    }

    fun dismissPicker() {
        mutableState.value = state.value.copy(pickerOpen = false)
    }

    private suspend fun launch(
        text: String,
        target: TranslatorTarget,
    ) {
        if (!actions.translate(text, target)) {
            val available = actions.targets()
            mutableState.value = state.value.copy(targets = available, unavailable = true, pickerOpen = available.isNotEmpty())
            return
        }
        try {
            preferences.choose(target.component)
        } catch (_: IOException) {
            mutableState.value = state.value.copy(preferenceFailed = true)
            return
        }
        onLaunched()
    }
}
