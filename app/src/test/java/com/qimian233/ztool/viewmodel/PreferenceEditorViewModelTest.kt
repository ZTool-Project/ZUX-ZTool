package com.qimian233.ztool.viewmodel

import com.qimian233.ztool.data.preferences.PreferenceEditOutcome
import com.qimian233.ztool.data.preferences.PreferenceEditorDataSource
import com.qimian233.ztool.data.preferences.PreferenceEditorFailureReason
import com.qimian233.ztool.data.preferences.PreferenceEditorTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TreeMap

class PreferenceEditorViewModelTest {

    @Test
    fun `init loads entries for default target and selectEntry copies key into keyText`() {
        val dataSource = FakePreferenceEditorDataSource(
            xposed = linkedMapOf("alpha_key" to true, "beta_key" to 42),
            theme = linkedMapOf("theme_mode" to "dark")
        )
        val vm = createViewModel(dataSource)

        assertEquals(listOf("alpha_key", "beta_key"), vm.uiState.value.entries.map { it.key })
        assertEquals("", vm.uiState.value.keyText)
        assertNull(vm.uiState.value.selectedKey)

        vm.selectEntry("beta_key")

        assertEquals("beta_key", vm.uiState.value.keyText)
        assertEquals("beta_key", vm.uiState.value.selectedKey)
    }

    @Test
    fun `switching target reloads entries and clears previous outcome`() {
        val dataSource = FakePreferenceEditorDataSource(
            xposed = linkedMapOf("alpha_key" to true),
            theme = linkedMapOf("frontend_style" to "Miuix", "theme_mode" to "dark")
        )
        val vm = createViewModel(dataSource)
        vm.selectEntry("alpha_key")
        vm.read()
        assertTrue(vm.uiState.value.outcome is PreferenceEditOutcome.Read)

        vm.selectTarget(PreferenceEditorTarget.UI_THEME_PREFERENCES)

        assertEquals(PreferenceEditorTarget.UI_THEME_PREFERENCES, vm.uiState.value.target)
        assertNull(vm.uiState.value.outcome)
        assertEquals(
            listOf("frontend_style", "theme_mode"),
            vm.uiState.value.entries.map { it.key }
        )
    }

    @Test
    fun `write and delete keep entries list synchronized`() {
        val dataSource = FakePreferenceEditorDataSource(
            xposed = linkedMapOf("alpha_key" to "old"),
            registeredKeys = setOf("alpha_key")
        )
        val vm = createViewModel(dataSource)

        vm.selectEntry("alpha_key")
        vm.updateValueText("updated")
        vm.write()

        assertTrue(vm.uiState.value.outcome is PreferenceEditOutcome.Write)
        assertEquals("updated", vm.uiState.value.entries.single().value)

        vm.delete()
        vm.confirmPending()

        assertTrue(vm.uiState.value.outcome is PreferenceEditOutcome.Delete)
        assertTrue(vm.uiState.value.entries.isEmpty())
    }

    @Test
    fun `listAll refreshes entries and clears prior single-key outcome`() {
        val dataSource = FakePreferenceEditorDataSource(
            xposed = linkedMapOf("alpha_key" to true)
        )
        val vm = createViewModel(dataSource)
        vm.selectEntry("alpha_key")
        vm.read()
        assertTrue(vm.uiState.value.outcome is PreferenceEditOutcome.Read)

        dataSource.store(PreferenceEditorTarget.XPOSED_MODULE_CONFIG)["gamma_key"] = 7
        vm.listAll()

        assertNull(vm.uiState.value.outcome)
        assertEquals(listOf("alpha_key", "gamma_key"), vm.uiState.value.entries.map { it.key })
    }

    private fun createViewModel(dataSource: FakePreferenceEditorDataSource): PreferenceEditorViewModel =
        PreferenceEditorViewModel(
            repository = dataSource,
            ioDispatcher = Dispatchers.Unconfined,
            scopeOverride = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        )

    private class FakePreferenceEditorDataSource(
        xposed: Map<String, Any> = emptyMap(),
        theme: Map<String, Any> = emptyMap(),
        private val registeredKeys: Set<String> = emptySet()
    ) : PreferenceEditorDataSource {

        private val stores = mapOf(
            PreferenceEditorTarget.XPOSED_MODULE_CONFIG to LinkedHashMap(xposed),
            PreferenceEditorTarget.UI_THEME_PREFERENCES to LinkedHashMap(theme)
        )

        fun store(target: PreferenceEditorTarget): MutableMap<String, Any> = stores.getValue(target)

        override fun isRegisteredKey(target: PreferenceEditorTarget, key: String): Boolean =
            key in registeredKeys

        override fun read(target: PreferenceEditorTarget, key: String): PreferenceEditOutcome {
            val map = store(target)
            if (!map.containsKey(key)) {
                return PreferenceEditOutcome.Failure(
                    PreferenceEditorFailureReason.KEY_NOT_FOUND,
                    "missing"
                )
            }
            val value = map[key]
            return PreferenceEditOutcome.Read(
                key = key,
                value = value,
                typeName = value?.javaClass?.simpleName ?: "null",
                viaRemote = null
            )
        }

        override fun write(
            target: PreferenceEditorTarget,
            key: String,
            rawValue: String,
            allowUnregisteredAsString: Boolean
        ): PreferenceEditOutcome {
            store(target)[key] = rawValue
            return PreferenceEditOutcome.Write(key = key, writtenTypeName = "String", viaRemote = null)
        }

        override fun delete(target: PreferenceEditorTarget, key: String): PreferenceEditOutcome {
            val removed = store(target).remove(key)
            return if (removed != null) {
                PreferenceEditOutcome.Delete(key = key, viaRemote = null)
            } else {
                PreferenceEditOutcome.Failure(
                    PreferenceEditorFailureReason.KEY_NOT_FOUND,
                    "missing"
                )
            }
        }

        override fun listAll(target: PreferenceEditorTarget): PreferenceEditOutcome =
            PreferenceEditOutcome.ListAll(TreeMap(store(target)))
    }
}
