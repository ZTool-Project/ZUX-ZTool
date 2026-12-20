package com.qimian233.ztool.data.health

import android.content.Context
import com.qimian233.ztool.ZToolApplication
import com.qimian233.ztool.utils.ModulePreferencesUtils
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * Reactive app-side repository combining [HookHealthStore] records and local SSOT preferences.
 * Shares one hot [StateFlow] across the Home card and all setting screens.
 */
class HookHealthRepository(context: Context) {
    private val appContext: Context = context.applicationContext ?: context
    private val store: HookHealthFileStore = HookHealthStore.getInstance(appContext)

    val stateFlow: StateFlow<HookHealthState> = getOrCreateSharedStateFlow(appContext)

    fun clearRecord(key: HookRecordKey) {
        store.clearRecord(key)
    }

    fun clearAll() {
        store.clearAll()
    }

    companion object {
        private val flowLock = Any()

        @Volatile
        private var sharedFlow: StateFlow<HookHealthState>? = null

        private fun getOrCreateSharedStateFlow(appContext: Context): StateFlow<HookHealthState> {
            return sharedFlow ?: synchronized(flowLock) {
                sharedFlow ?: buildSharedStateFlow(appContext).also { sharedFlow = it }
            }
        }

        private fun buildSharedStateFlow(appContext: Context): StateFlow<HookHealthState> {
            val store = HookHealthStore.getInstance(appContext)
            val prefsUtils = ModulePreferencesUtils(appContext)
            val initial = HookHealthEvaluator.evaluate(
                rawPreferences = prefsUtils.getAllSettings(),
                records = store.readAll()
            )
            return combine(
                store.recordsFlow,
                ModulePreferencesUtils.preferenceRevisionFlow
            ) { records, _ ->
                HookHealthEvaluator.evaluate(
                    rawPreferences = prefsUtils.getAllSettings(),
                    records = records
                )
            }.stateIn(
                scope = ZToolApplication.startupScope,
                started = SharingStarted.Eagerly,
                initialValue = initial
            )
        }
    }
}
