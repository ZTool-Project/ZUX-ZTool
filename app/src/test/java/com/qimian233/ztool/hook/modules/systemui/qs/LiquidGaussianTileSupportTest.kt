package com.qimian233.ztool.hook.modules.systemui.qs

import android.graphics.drawable.Drawable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiquidGaussianTileSupportTest {

    private open class FakeBaseTile
    private open class FakeCustomTile : FakeBaseTile()
    private class FakeLiquidHeadUpTile : FakeBaseTile()
    private class FakeLiquidCustomTile : FakeCustomTile()

    private interface FakeHost {
        fun getGlassCornerRadius(): Float
        fun getExtraLayers(): List<Drawable>
        fun resolveOverlayRenamed(state: Int): Drawable?
        fun resolveOther(state: Int, flag: Boolean): Drawable?
    }

    @Test
    fun `isHeadUpTileClass matches legacy base tile and liquid head-up tile only`() {
        assertTrue(
            isHeadUpTileClass(
                FakeBaseTile::class.java,
                FakeBaseTile::class.java,
                FakeLiquidHeadUpTile::class.java
            )
        )
        assertTrue(
            isHeadUpTileClass(
                FakeLiquidHeadUpTile::class.java,
                FakeBaseTile::class.java,
                FakeLiquidHeadUpTile::class.java
            )
        )
        assertFalse(
            isHeadUpTileClass(
                FakeCustomTile::class.java,
                FakeBaseTile::class.java,
                FakeLiquidHeadUpTile::class.java
            )
        )
        assertFalse(
            isHeadUpTileClass(
                FakeLiquidCustomTile::class.java,
                FakeBaseTile::class.java,
                FakeLiquidHeadUpTile::class.java
            )
        )
        assertTrue(
            isHeadUpTileClass(
                FakeBaseTile::class.java,
                FakeBaseTile::class.java,
                null
            )
        )
    }

    @Test
    fun `isHostResolveOverlayMethod matches single-int Drawable method regardless of name`() {
        val methods = FakeHost::class.java.declaredMethods.associateBy { it.name }
        assertTrue(isHostResolveOverlayMethod(methods.getValue("resolveOverlayRenamed")))
        assertFalse(isHostResolveOverlayMethod(methods.getValue("getGlassCornerRadius")))
        assertFalse(isHostResolveOverlayMethod(methods.getValue("getExtraLayers")))
        assertFalse(isHostResolveOverlayMethod(methods.getValue("resolveOther")))
    }

    @Test
    fun `safeLiquidBorderRadius replaces non-positive values with epsilon to prevent onBoundsChange reset`() {
        assertEquals(MIN_LIQUID_BORDER_RADIUS, safeLiquidBorderRadius(0f), 0f)
        assertEquals(MIN_LIQUID_BORDER_RADIUS, safeLiquidBorderRadius(-5f), 0f)
        assertEquals(16f, safeLiquidBorderRadius(16f), 0f)
    }

    @Test
    fun `probeLiquidGaussianTileClasses returns null when classes are absent`() {
        assertNull(probeLiquidGaussianBackgroundClasses(javaClass.classLoader!!))
        assertNull(probeLiquidGaussianTileClasses(javaClass.classLoader!!))
    }
}
