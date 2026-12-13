package com.qimian233.ztool.hook.modules.zuiui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for [DialogButtonSkinPolicy] color math, clamping, specs, and button role mapping. */
class DialogButtonSkinPolicyTest {

    @Test
    fun `options isActive and clampedRadiusDp respect bounds`() {
        assertFalse(DialogButtonSkinOptions(hideDivider = false, filledButtons = false).isActive)
        assertTrue(DialogButtonSkinOptions(hideDivider = true, filledButtons = false).isActive)
        assertTrue(DialogButtonSkinOptions(hideDivider = false, filledButtons = true).isActive)
        assertTrue(DialogButtonSkinOptions(hideDivider = true, filledButtons = true).isActive)

        assertEquals(0, DialogButtonSkinOptions(radiusDp = -5).clampedRadiusDp)
        assertEquals(22, DialogButtonSkinOptions(radiusDp = 22).clampedRadiusDp)
        assertEquals(32, DialogButtonSkinOptions(radiusDp = 100).clampedRadiusDp)
    }

    @Test
    fun `resolvePalette honors followSystemColors and forces opaque fills`() {
        val hostColors = DialogButtonHostColors(
            positiveSystemColor = 0x80112233.toInt(),
            negativeSystemColor = 0x40EEEEEE
        )

        val systemPalette = DialogButtonSkinPolicy.resolvePalette(
            options = DialogButtonSkinOptions(
                followSystemColors = true,
                positiveColor = 0x12AA0000,
                negativeColor = 0x3400BB00
            ),
            hostColors = hostColors
        )
        assertEquals(0xFF112233.toInt(), systemPalette.positive.fill)
        assertEquals(0xFFEEEEEE.toInt(), systemPalette.negative.fill)

        val customPalette = DialogButtonSkinPolicy.resolvePalette(
            options = DialogButtonSkinOptions(
                followSystemColors = false,
                positiveColor = 0x12AA0000,
                negativeColor = 0x3400BB00
            ),
            hostColors = hostColors
        )
        assertEquals(0xFFAA0000.toInt(), customPalette.positive.fill)
        assertEquals(0xFF00BB00.toInt(), customPalette.negative.fill)
    }

    @Test
    fun `resolvePillColors flips text color and feedback direction around luminance threshold`() {
        val darkFill = 0xFF1979FF.toInt()
        assertTrue(DialogButtonSkinPolicy.relativeLuminance(darkFill) < DialogButtonSkinPolicy.LIGHT_FILL_LUMINANCE)
        val darkPill = DialogButtonSkinPolicy.resolvePillColors(darkFill)
        assertEquals(DialogButtonSkinPolicy.WHITE_TEXT_COLOR, darkPill.text)
        assertEquals(
            DialogButtonSkinPolicy.withAlpha(
                DialogButtonSkinPolicy.WHITE_TEXT_COLOR,
                DialogButtonSkinPolicy.DISABLED_TEXT_ALPHA
            ),
            darkPill.disabledText
        )
        assertEquals(
            DialogButtonSkinPolicy.withAlpha(darkFill, DialogButtonSkinPolicy.DISABLED_FILL_ALPHA),
            darkPill.disabledFill
        )
        // Dark fill shifts brighter toward white on press/focus.
        assertTrue((darkPill.pressedFill and 0xFF) >= (darkFill and 0xFF))
        assertTrue((darkPill.focusedFill and 0xFF) >= (darkFill and 0xFF))
        assertTrue(
            DialogButtonSkinPolicy.relativeLuminance(darkPill.pressedFill) >
                DialogButtonSkinPolicy.relativeLuminance(darkPill.focusedFill)
        )

        val lightFill = 0xFFF2F2F2.toInt()
        assertTrue(DialogButtonSkinPolicy.relativeLuminance(lightFill) > DialogButtonSkinPolicy.LIGHT_FILL_LUMINANCE)
        val lightPill = DialogButtonSkinPolicy.resolvePillColors(lightFill)
        assertEquals(DialogButtonSkinPolicy.DARK_TEXT_COLOR, lightPill.text)
        assertEquals(
            DialogButtonSkinPolicy.withAlpha(
                DialogButtonSkinPolicy.DARK_TEXT_COLOR,
                DialogButtonSkinPolicy.DISABLED_TEXT_ALPHA
            ),
            lightPill.disabledText
        )
        // Light fill shifts darker toward black on press/focus.
        assertTrue(
            DialogButtonSkinPolicy.relativeLuminance(lightPill.pressedFill) <
                DialogButtonSkinPolicy.relativeLuminance(lightPill.focusedFill)
        )
        assertTrue(
            DialogButtonSkinPolicy.relativeLuminance(lightPill.focusedFill) <
                DialogButtonSkinPolicy.relativeLuminance(lightFill)
        )
    }

    @Test
    fun `resolvePackageInstallerButtonRole maps install choice uninstall and intro buttons`() {
        // Primary actions
        assertEquals(
            DialogButtonRole.POSITIVE,
            DialogButtonSkinPolicy.resolvePackageInstallerButtonRole("safe_install")
        )
        assertEquals(
            DialogButtonRole.POSITIVE,
            DialogButtonSkinPolicy.resolvePackageInstallerButtonRole("btn_safe_install")
        )
        assertEquals(
            DialogButtonRole.POSITIVE,
            DialogButtonSkinPolicy.resolvePackageInstallerButtonRole("btn_sample_app")
        )
        assertEquals(
            DialogButtonRole.POSITIVE,
            DialogButtonSkinPolicy.resolvePackageInstallerButtonRole("launch_success_button")
        )
        assertEquals(
            DialogButtonRole.POSITIVE,
            DialogButtonSkinPolicy.resolvePackageInstallerButtonRole("uninsall_comfirm_btn")
        )
        assertEquals(
            DialogButtonRole.POSITIVE,
            DialogButtonSkinPolicy.resolvePackageInstallerButtonRole("open_safe_center")
        )

        // Context-dependent ok_button & unsafe_clean_btn
        assertEquals(
            DialogButtonRole.POSITIVE,
            DialogButtonSkinPolicy.resolvePackageInstallerButtonRole("ok_button", hasVisibleSafeInstallSibling = false)
        )
        assertEquals(
            DialogButtonRole.NEGATIVE,
            DialogButtonSkinPolicy.resolvePackageInstallerButtonRole("ok_button", hasVisibleSafeInstallSibling = true)
        )
        assertEquals(
            DialogButtonRole.POSITIVE,
            DialogButtonSkinPolicy.resolvePackageInstallerButtonRole("unsafe_clean_btn", hasVisibleSafeInstallSibling = false)
        )
        assertEquals(
            DialogButtonRole.NEGATIVE,
            DialogButtonSkinPolicy.resolvePackageInstallerButtonRole("unsafe_clean_btn", hasVisibleSafeInstallSibling = true)
        )

        // Secondary / neutral actions
        listOf(
            "cancel_button",
            "done_success_button",
            "done_fail_button",
            "btn_install",
            "btn_cancel",
            "uninsall_cancel_btn",
            "got_it"
        ).forEach { entry ->
            assertEquals(
                DialogButtonRole.NEGATIVE,
                DialogButtonSkinPolicy.resolvePackageInstallerButtonRole(entry)
            )
        }

        // Unknown IDs remain unstyled
        assertNull(DialogButtonSkinPolicy.resolvePackageInstallerButtonRole("btn_clear_password"))
        assertNull(DialogButtonSkinPolicy.resolvePackageInstallerButtonRole("unknown"))
    }

    @Test
    fun `container specs enforce activity and choice stack invariants`() {
        assertTrue(DialogButtonSkinPolicy.DIALOG_BAR_SPEC.applyPanelBackground)
        assertFalse(DialogButtonSkinPolicy.DIALOG_BAR_SPEC.expandFixedHeight)

        assertTrue(DialogButtonSkinPolicy.UNINSTALL_DIALOG_BAR_SPEC.applyPanelBackground)
        assertTrue(DialogButtonSkinPolicy.UNINSTALL_DIALOG_BAR_SPEC.expandFixedHeight)

        assertFalse(DialogButtonSkinPolicy.ACTIVITY_BOTTOM_BAR_SPEC.applyPanelBackground)
        assertTrue(DialogButtonSkinPolicy.ACTIVITY_BOTTOM_BAR_SPEC.expandFixedHeight)
        assertTrue(DialogButtonSkinPolicy.ACTIVITY_BOTTOM_BAR_SPEC.hideNonButtonChildren)

        assertFalse(DialogButtonSkinPolicy.CHOICE_STACK_SPEC.applyContainerPadding)
        assertFalse(DialogButtonSkinPolicy.CHOICE_STACK_SPEC.applyPanelBackground)
        assertFalse(DialogButtonSkinPolicy.CHOICE_STACK_SPEC.applyButtonGaps)
        assertFalse(DialogButtonSkinPolicy.CHOICE_STACK_SPEC.overrideMinHeight)
        assertFalse(DialogButtonSkinPolicy.CHOICE_STACK_SPEC.expandFixedHeight)
        assertFalse(DialogButtonSkinPolicy.CHOICE_STACK_SPEC.hideNonButtonChildren)
    }
}
