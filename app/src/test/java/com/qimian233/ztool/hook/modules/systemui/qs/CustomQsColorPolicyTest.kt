package com.qimian233.ztool.hook.modules.systemui.qs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomQsColorPolicyTest {

    @Test
    fun `normal tile uses global colors when enabled and returns null when disabled`() {
        val enabled = QsTileColorConfig(
            globalBgEnabled = true,
            globalBgColor = 0xFF112233.toInt(),
            globalLabelEnabled = true,
            globalLabelColor = 0xFF445566.toInt(),
            globalSecondLabelEnabled = true,
            globalSecondLabelColor = 0xFF778899.toInt(),
            headUp1 = HeadUpTileColorConfig(
                enabled = true,
                bgEnabled = true,
                bgColor = 0xFFAAAAAA.toInt()
            )
        )

        assertEquals(0xFF112233.toInt(), enabled.resolveBackgroundColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_NORMAL))
        assertEquals(0xFF445566.toInt(), enabled.resolveLabelColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_NORMAL))
        assertEquals(0xFF778899.toInt(), enabled.resolveSecondaryLabelColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_NORMAL))

        val disabled = QsTileColorConfig()
        assertNull(disabled.resolveBackgroundColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_NORMAL))
        assertNull(disabled.resolveLabelColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_NORMAL))
        assertNull(disabled.resolveSecondaryLabelColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_NORMAL))
    }

    @Test
    fun `head-up slots resolve independent colors without affecting each other`() {
        val config = QsTileColorConfig(
            globalBgEnabled = true,
            globalBgColor = 0xFF000001.toInt(),
            headUp1 = HeadUpTileColorConfig(
                enabled = true,
                bgEnabled = true,
                bgColor = 0xFF100001.toInt(),
                labelEnabled = true,
                labelColor = 0xFF100002.toInt(),
                secondLabelEnabled = true,
                secondLabelColor = 0xFF100003.toInt()
            ),
            headUp2 = HeadUpTileColorConfig(
                enabled = true,
                bgEnabled = true,
                bgColor = 0xFF200001.toInt(),
                labelEnabled = true,
                labelColor = 0xFF200002.toInt(),
                secondLabelEnabled = true,
                secondLabelColor = 0xFF200003.toInt()
            )
        )

        assertEquals(0xFF100001.toInt(), config.resolveBackgroundColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_HEAD_UP_1))
        assertEquals(0xFF100002.toInt(), config.resolveLabelColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_HEAD_UP_1))
        assertEquals(0xFF100003.toInt(), config.resolveSecondaryLabelColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_HEAD_UP_1))

        assertEquals(0xFF200001.toInt(), config.resolveBackgroundColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_HEAD_UP_2))
        assertEquals(0xFF200002.toInt(), config.resolveLabelColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_HEAD_UP_2))
        assertEquals(0xFF200003.toInt(), config.resolveSecondaryLabelColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_HEAD_UP_2))

        assertEquals(0xFF000001.toInt(), config.resolveBackgroundColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_NORMAL))
        assertNull(config.resolveLabelColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_NORMAL))
        assertNull(config.resolveSecondaryLabelColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_NORMAL))
    }

    @Test
    fun `partial slot overrides fall back to global or null for unconfigured channels`() {
        val config = QsTileColorConfig(
            globalBgEnabled = true,
            globalBgColor = 0xFF010203.toInt(),
            globalLabelEnabled = true,
            globalLabelColor = 0xFF040506.toInt(),
            globalSecondLabelEnabled = false,
            headUp1 = HeadUpTileColorConfig(
                enabled = true,
                bgEnabled = true,
                bgColor = 0xFFABCDEF.toInt(),
                labelEnabled = false,
                secondLabelEnabled = false
            )
        )

        assertEquals(0xFFABCDEF.toInt(), config.resolveBackgroundColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_HEAD_UP_1))
        assertEquals(0xFF040506.toInt(), config.resolveLabelColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_HEAD_UP_1))
        assertNull(config.resolveSecondaryLabelColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_HEAD_UP_1))
    }

    @Test
    fun `disabled slot master switch ignores channel overrides and falls back`() {
        val config = QsTileColorConfig(
            globalBgEnabled = false,
            globalLabelEnabled = true,
            globalLabelColor = 0xFF040506.toInt(),
            headUp1 = HeadUpTileColorConfig(
                enabled = false,
                bgEnabled = true,
                bgColor = 0xFFABCDEF.toInt(),
                labelEnabled = true,
                labelColor = 0xFF111111.toInt(),
                secondLabelEnabled = true,
                secondLabelColor = 0xFF222222.toInt()
            )
        )

        assertNull(config.resolveBackgroundColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_HEAD_UP_1))
        assertEquals(0xFF040506.toInt(), config.resolveLabelColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_HEAD_UP_1))
        assertNull(config.resolveSecondaryLabelColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_HEAD_UP_1))
    }

    @Test
    fun `inactive or policy-disabled states always return null`() {
        val config = QsTileColorConfig(
            globalBgEnabled = true,
            globalLabelEnabled = true,
            globalSecondLabelEnabled = true,
            headUp1 = HeadUpTileColorConfig(
                enabled = true,
                bgEnabled = true,
                labelEnabled = true,
                secondLabelEnabled = true
            ),
            headUp2 = HeadUpTileColorConfig(
                enabled = true,
                bgEnabled = true,
                labelEnabled = true,
                secondLabelEnabled = true
            )
        )

        for (slot in listOf(QS_SLOT_NORMAL, QS_SLOT_HEAD_UP_1, QS_SLOT_HEAD_UP_2)) {
            for (state in listOf(0, 1)) {
                assertNull(config.resolveBackgroundColor(state, false, slot))
                assertNull(config.resolveLabelColor(state, false, slot))
                assertNull(config.resolveSecondaryLabelColor(state, false, slot))
            }
            assertNull(config.resolveBackgroundColor(QS_TILE_STATE_ACTIVE, true, slot))
            assertNull(config.resolveLabelColor(QS_TILE_STATE_ACTIVE, true, slot))
            assertNull(config.resolveSecondaryLabelColor(QS_TILE_STATE_ACTIVE, true, slot))
        }
    }

    @Test
    fun `head-up tile colors still resolve when global master switch is off`() {
        val config = QsTileColorConfig(
            globalMasterEnabled = false,
            globalBgEnabled = true,
            globalBgColor = 0xFF010203.toInt(),
            globalLabelEnabled = true,
            globalLabelColor = 0xFF040506.toInt(),
            globalSecondLabelEnabled = true,
            globalSecondLabelColor = 0xFF070809.toInt(),
            headUp1 = HeadUpTileColorConfig(
                enabled = true,
                bgEnabled = true,
                bgColor = 0xFF100001.toInt(),
                labelEnabled = false,
                secondLabelEnabled = false
            ),
            headUp2 = HeadUpTileColorConfig(
                enabled = false,
                bgEnabled = true,
                bgColor = 0xFF200001.toInt()
            )
        )

        assertTrue(config.isHookEnabled)
        assertEquals(0xFF100001.toInt(), config.resolveBackgroundColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_HEAD_UP_1))
        assertNull(config.resolveLabelColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_HEAD_UP_1))
        assertNull(config.resolveSecondaryLabelColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_HEAD_UP_1))
        assertNull(config.resolveBackgroundColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_HEAD_UP_2))
        assertNull(config.resolveBackgroundColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_NORMAL))
        assertNull(config.resolveLabelColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_NORMAL))
        assertNull(config.resolveSecondaryLabelColor(QS_TILE_STATE_ACTIVE, false, QS_SLOT_NORMAL))
    }

    @Test
    fun `hook stays disabled when global master and both head-up switches are off`() {
        val config = QsTileColorConfig(
            globalMasterEnabled = false,
            globalBgEnabled = true,
            headUp1 = HeadUpTileColorConfig(enabled = false, bgEnabled = true),
            headUp2 = HeadUpTileColorConfig(enabled = false, labelEnabled = true)
        )

        assertFalse(config.isHookEnabled)
    }
}
