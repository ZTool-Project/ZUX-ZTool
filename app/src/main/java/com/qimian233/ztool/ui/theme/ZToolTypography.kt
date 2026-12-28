package com.qimian233.ztool.ui.theme

import android.graphics.Typeface
import android.graphics.fonts.Font as NativeFont
import android.graphics.fonts.FontFamily as NativeFontFamily
import android.os.Build
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.InternalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Typeface as ComposeTypeface
import androidx.compose.ui.text.font.emptyCacheFontFamilyResolver
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.qimian233.ztool.R
import top.yukonga.miuix.kmp.theme.TextStyles
import top.yukonga.miuix.kmp.theme.defaultTextStyles

/** Shared font family applied across both Material3 Expressive and Miuix themes. */
// Must stay SansSerif: Default resolves to a stale Typeface.DEFAULT on ZUI theme fonts.
// See docs/research/zui_theme_font_compose_bridge.md
val ZToolDefaultFontFamily: FontFamily = FontFamily.SansSerif

/** Pure-Kotlin fallback pixel family for JVM tests and non-Context call sites. */
internal val ZToolBiosFallbackFontFamily: FontFamily = FontFamily(
    Font(R.font.blockzone),
    Font(R.font.ztool_bios_pixel_cjk)
)

/** Builds the native VGA + CJK pixel fallback chain so Latin and Hanzi glyphs chain cleanly. */
@Composable
internal fun rememberBiosFontFamily(): FontFamily {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            val nativeTypeface = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val primary = NativeFontFamily.Builder(
                    NativeFont.Builder(context.resources, R.font.blockzone).build()
                ).build()
                val cjk = NativeFontFamily.Builder(
                    NativeFont.Builder(context.resources, R.font.ztool_bios_pixel_cjk).build()
                ).build()
                Typeface.CustomFallbackBuilder(primary)
                    .addCustomFallback(cjk)
                    .setSystemFallback("monospace")
                    .build()
            } else {
                ResourcesCompat.getFont(context, R.font.ztool_bios_pixel_cjk) ?: Typeface.MONOSPACE
            }
            FontFamily(ComposeTypeface(nativeTypeface))
        }.getOrElse { ZToolBiosFallbackFontFamily }
    }
}

/** Returns a font resolver that is replaced whenever the ZUI theme font changes. */
// Compose's shared resolver caches typefaces process-wide, so a theme font switch would
// otherwise only show after a restart. See docs/research/zui_theme_font_compose_bridge.md
@OptIn(InternalTextApi::class)
@Composable
internal fun rememberThemeFontFamilyResolver(): FontFamily.Resolver {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val themedSansSerif = remember(configuration) {
        Typeface.create(FontFamily.SansSerif.name, Typeface.NORMAL)
    }
    return remember(context, themedSansSerif) { emptyCacheFontFamilyResolver(context) }
}

/** Family-only style for library parameters that otherwise build styles without a family. */
// The Miuix InputField label is a raw TextStyle merged with its textStyle parameter.
val ZToolFontFamilyTextStyle: TextStyle = TextStyle(fontFamily = ZToolDefaultFontFamily)

/** Builds Miuix [TextStyles] with [fontFamily] applied across every slot. */
internal fun buildZToolMiuixTextStyles(
    fontFamily: FontFamily = ZToolDefaultFontFamily
): TextStyles {
    val base = defaultTextStyles()
    return base.copy(
        main = base.main.copy(fontFamily = fontFamily),
        paragraph = base.paragraph.copy(fontFamily = fontFamily),
        body1 = base.body1.copy(fontFamily = fontFamily),
        body2 = base.body2.copy(fontFamily = fontFamily),
        button = base.button.copy(fontFamily = fontFamily),
        footnote1 = base.footnote1.copy(fontFamily = fontFamily),
        footnote2 = base.footnote2.copy(fontFamily = fontFamily),
        headline1 = base.headline1.copy(fontFamily = fontFamily),
        headline2 = base.headline2.copy(fontFamily = fontFamily),
        subtitle = base.subtitle.copy(fontFamily = fontFamily),
        title1 = base.title1.copy(fontFamily = fontFamily),
        title2 = base.title2.copy(fontFamily = fontFamily),
        title3 = base.title3.copy(fontFamily = fontFamily),
        title4 = base.title4.copy(fontFamily = fontFamily)
    )
}

/** Builds Material3 [Typography] matching [style], unified under [fontFamily]. */
internal fun buildZToolTypography(
    style: FrontendStyle,
    miuixTextStyles: TextStyles,
    fontFamily: FontFamily = ZToolDefaultFontFamily,
    biosFontFamily: FontFamily = ZToolBiosFallbackFontFamily
): Typography = when (style) {
    FrontendStyle.Material3Expressive -> Typography(fontFamily = fontFamily)
    FrontendStyle.Miuix -> miuixTextStyles.toMaterialTypography()
    FrontendStyle.Bios -> buildBiosTypography(biosFontFamily)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun buildBiosTypography(fontFamily: FontFamily): Typography {
    fun pixel(sizeSp: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
        fontFamily = fontFamily,
        fontWeight = weight,
        fontSize = sizeSp.sp,
        lineHeight = (sizeSp * 3 / 2).sp,
        letterSpacing = 0.sp
    )
    val displayLarge = pixel(24, FontWeight.Bold)
    val displayMedium = pixel(24)
    val displaySmall = pixel(20, FontWeight.Bold)
    val headlineLarge = pixel(20, FontWeight.Bold)
    val headlineMedium = pixel(18, FontWeight.Bold)
    val headlineSmall = pixel(16, FontWeight.Bold)
    val titleLarge = pixel(18, FontWeight.Bold)
    val titleMedium = pixel(16)
    val titleSmall = pixel(14, FontWeight.Bold)
    val bodyLarge = pixel(16)
    val bodyMedium = pixel(14)
    val bodySmall = pixel(12)
    val labelLarge = pixel(14, FontWeight.Bold)
    val labelMedium = pixel(12)
    val labelSmall = pixel(12)
    return Typography(
        displayLarge = displayLarge,
        displayMedium = displayMedium,
        displaySmall = displaySmall,
        headlineLarge = headlineLarge,
        headlineMedium = headlineMedium,
        headlineSmall = headlineSmall,
        titleLarge = titleLarge,
        titleMedium = titleMedium,
        titleSmall = titleSmall,
        bodyLarge = bodyLarge,
        bodyMedium = bodyMedium,
        bodySmall = bodySmall,
        labelLarge = labelLarge,
        labelMedium = labelMedium,
        labelSmall = labelSmall,
        displayLargeEmphasized = displayLarge,
        displayMediumEmphasized = displayMedium,
        displaySmallEmphasized = displaySmall,
        headlineLargeEmphasized = headlineLarge,
        headlineMediumEmphasized = headlineMedium,
        headlineSmallEmphasized = headlineSmall,
        titleLargeEmphasized = titleLarge,
        titleMediumEmphasized = titleMedium,
        titleSmallEmphasized = titleSmall,
        bodyLargeEmphasized = bodyLarge,
        bodyMediumEmphasized = bodyMedium,
        bodySmallEmphasized = bodySmall,
        labelLargeEmphasized = labelLarge,
        labelMediumEmphasized = labelMedium,
        labelSmallEmphasized = labelSmall
    )
}

private fun TextStyles.toMaterialTypography(): Typography = Typography(
    displayLarge = title1,
    displayMedium = title1,
    displaySmall = title1,
    headlineLarge = title1,
    headlineMedium = title2,
    headlineSmall = title3.copy(fontWeight = FontWeight.Medium),
    titleLarge = title4.copy(fontWeight = FontWeight.Medium),
    titleMedium = headline1.copy(fontWeight = FontWeight.Medium),
    titleSmall = subtitle,
    bodyLarge = body1,
    bodyMedium = body2,
    bodySmall = footnote1,
    labelLarge = body2.copy(fontWeight = FontWeight.Medium),
    labelMedium = footnote1.copy(fontWeight = FontWeight.Medium),
    labelSmall = footnote2
)
