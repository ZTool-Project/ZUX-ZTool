package com.qimian233.ztool.hook.modules.systemui.qs

import android.annotation.SuppressLint
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import com.qimian233.ztool.data.keys.BoolKey
import com.qimian233.ztool.data.keys.IntKey
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.lang.reflect.Method
import java.lang.reflect.Proxy

internal const val QS_TILE_STATE_ACTIVE = 2
internal const val QS_SLOT_NORMAL = -1
internal const val QS_SLOT_HEAD_UP_1 = 0
internal const val QS_SLOT_HEAD_UP_2 = 1

private const val DEFAULT_QS_ACTIVE_COLOR = 0xbfadd8e6.toInt()
private const val DEFAULT_LABEL_ACTIVE_COLOR = 0xFFFFFFFF.toInt()
private const val DEFAULT_SECOND_LABEL_ACTIVE_COLOR = 0xbfffffff.toInt()

/** Active-state color overrides for one head-up QS tile slot. */
internal data class HeadUpTileColorConfig(
    val enabled: Boolean = false,
    val bgEnabled: Boolean = false,
    val bgColor: Int = DEFAULT_QS_ACTIVE_COLOR,
    val labelEnabled: Boolean = false,
    val labelColor: Int = DEFAULT_LABEL_ACTIVE_COLOR,
    val secondLabelEnabled: Boolean = false,
    val secondLabelColor: Int = DEFAULT_SECOND_LABEL_ACTIVE_COLOR
)

/** Combined active-state color configuration for global tiles and head-up tile slots. */
internal data class QsTileColorConfig(
    val globalMasterEnabled: Boolean = true,
    val globalBgEnabled: Boolean = false,
    val globalBgColor: Int = DEFAULT_QS_ACTIVE_COLOR,
    val globalLabelEnabled: Boolean = false,
    val globalLabelColor: Int = DEFAULT_LABEL_ACTIVE_COLOR,
    val globalSecondLabelEnabled: Boolean = false,
    val globalSecondLabelColor: Int = DEFAULT_SECOND_LABEL_ACTIVE_COLOR,
    val headUp1: HeadUpTileColorConfig = HeadUpTileColorConfig(),
    val headUp2: HeadUpTileColorConfig = HeadUpTileColorConfig()
) {
    val isHookEnabled: Boolean
        get() = globalMasterEnabled || headUp1.enabled || headUp2.enabled

    fun resolveBackgroundColor(state: Int, disabledByPolicy: Boolean, headUpSlot: Int): Int? =
        resolveChannel(
            state,
            disabledByPolicy,
            headUpSlot,
            globalMasterEnabled && globalBgEnabled,
            globalBgColor
        ) {
            if (it.bgEnabled) it.bgColor else null
        }

    fun resolveLabelColor(state: Int, disabledByPolicy: Boolean, headUpSlot: Int): Int? =
        resolveChannel(
            state,
            disabledByPolicy,
            headUpSlot,
            globalMasterEnabled && globalLabelEnabled,
            globalLabelColor
        ) {
            if (it.labelEnabled) it.labelColor else null
        }

    fun resolveSecondaryLabelColor(state: Int, disabledByPolicy: Boolean, headUpSlot: Int): Int? =
        resolveChannel(
            state,
            disabledByPolicy,
            headUpSlot,
            globalMasterEnabled && globalSecondLabelEnabled,
            globalSecondLabelColor
        ) {
            if (it.secondLabelEnabled) it.secondLabelColor else null
        }

    private inline fun resolveChannel(
        state: Int,
        disabledByPolicy: Boolean,
        headUpSlot: Int,
        globalEnabled: Boolean,
        globalColor: Int,
        slotColor: (HeadUpTileColorConfig) -> Int?
    ): Int? {
        if (state != QS_TILE_STATE_ACTIVE || disabledByPolicy) return null
        val slotConfig = when (headUpSlot) {
            QS_SLOT_HEAD_UP_1 -> headUp1
            QS_SLOT_HEAD_UP_2 -> headUp2
            else -> null
        }
        if (slotConfig != null && slotConfig.enabled) {
            slotColor(slotConfig)?.let { return it }
        }
        return if (globalEnabled) globalColor else null
    }
}

@SuppressLint("PrivateApi")
class CustomQsColor : AppHookModule() {

    private var colorConfig = QsTileColorConfig()

    override fun getModuleName(): String = PreferenceKeys.QS_COLOR.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SYSTEM_UI.packageName)

    override fun isEnabled(): Boolean =
        readBoolean(PreferenceKeys.QS_COLOR) ||
            readBoolean(PreferenceKeys.CUSTOM_HEAD_UP_TILE_1_COLOR) ||
            readBoolean(PreferenceKeys.CUSTOM_HEAD_UP_TILE_2_COLOR)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
        updatePrefs()
        val liquidClasses = probeLiquidGaussianTileClasses(classLoader)
        try {
            val qsTileViewImplClass = classLoader.loadClass(QS_TILE_VIEW_CLASS)

            val getBackgroundMethod: Method = qsTileViewImplClass.getDeclaredMethod(
                "getBackgroundColorForState",
                Int::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType
            )
            hookWithId(getBackgroundMethod, "get_background") { chain ->
                updatePrefs()
                val state = chain.args[0] as Int
                val disabledByPolicy = chain.args[2] as Boolean
                val slot = resolveHeadUpSlot(
                    chain.thisObject,
                    qsTileViewImplClass,
                    liquidClasses?.headUpTileClass
                )
                colorConfig.resolveBackgroundColor(state, disabledByPolicy, slot)
                    ?: chain.proceed()
            }

            val getLabelMethod: Method = qsTileViewImplClass.getDeclaredMethod(
                "getLabelColorForState",
                Int::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType
            )
            hookWithId(getLabelMethod, "get_label") { chain ->
                updatePrefs()
                val state = chain.args[0] as Int
                val disabledByPolicy = chain.args[1] as Boolean
                val slot = resolveHeadUpSlot(
                    chain.thisObject,
                    qsTileViewImplClass,
                    liquidClasses?.headUpTileClass
                )
                colorConfig.resolveLabelColor(state, disabledByPolicy, slot)
                    ?: chain.proceed()
            }

            val getSecondaryMethod: Method = qsTileViewImplClass.getDeclaredMethod(
                "getSecondaryLabelColorForState",
                Int::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType
            )
            hookWithId(getSecondaryMethod, "get_secondary") { chain ->
                updatePrefs()
                val state = chain.args[0] as Int
                val disabledByPolicy = chain.args[1] as Boolean
                val slot = resolveHeadUpSlot(
                    chain.thisObject,
                    qsTileViewImplClass,
                    liquidClasses?.headUpTileClass
                )
                colorConfig.resolveSecondaryLabelColor(state, disabledByPolicy, slot)
                    ?: chain.proceed()
            }

            if (liquidClasses != null) {
                hookLiquidGaussianTileColors(classLoader, qsTileViewImplClass, liquidClasses)
            }
        } catch (e: Exception) {
            logger.error("Error!", e)
        }
    }

    private fun hookLiquidGaussianTileColors(
        classLoader: ClassLoader,
        qsTileViewImplClass: Class<*>,
        liquidClasses: LiquidGaussianTileClasses
    ) {
        val getLabelMethod = liquidClasses.headUpTileClass.getDeclaredMethod(
            "getLabelColorForState",
            Int::class.javaPrimitiveType,
            Boolean::class.javaPrimitiveType
        )
        hookWithId(getLabelMethod, "liquid_qs_color_label") { chain ->
            updatePrefs()
            val state = chain.args[0] as Int
            val disabledByPolicy = chain.args[1] as Boolean
            val slot = resolveHeadUpSlot(
                chain.thisObject,
                qsTileViewImplClass,
                liquidClasses.headUpTileClass
            )
            colorConfig.resolveLabelColor(state, disabledByPolicy, slot)
                ?: chain.proceed()
        }

        val getSecondaryMethod = liquidClasses.headUpTileClass.getDeclaredMethod(
            "getSecondaryLabelColorForState",
            Int::class.javaPrimitiveType,
            Boolean::class.javaPrimitiveType
        )
        hookWithId(getSecondaryMethod, "liquid_qs_color_secondary_label") { chain ->
            updatePrefs()
            val state = chain.args[0] as Int
            val disabledByPolicy = chain.args[1] as Boolean
            val slot = resolveHeadUpSlot(
                chain.thisObject,
                qsTileViewImplClass,
                liquidClasses.headUpTileClass
            )
            colorConfig.resolveSecondaryLabelColor(state, disabledByPolicy, slot)
                ?: chain.proceed()
        }

        val lastDisabledByPolicyField = findField(qsTileViewImplClass, "lastDisabledByPolicy")
        val getGlassCornerRadiusMethod = findMethod(
            liquidClasses.backgroundHostInterface,
            HOST_METHOD_GET_GLASS_CORNER_RADIUS
        )
        val createTreeAlphaDrivenMethod = findMethod(
            liquidClasses.backgroundHelperClass,
            "createTreeAlphaDriven",
            View::class.java,
            liquidClasses.backgroundHostInterface
        )
        hookWithId(createTreeAlphaDrivenMethod, "liquid_qs_color_create_helper") { chain ->
            val clientView = chain.args[0] as? View ?: return@hookWithId chain.proceed()
            val originalHost = chain.args[1] ?: return@hookWithId chain.proceed()
            val isTileView = liquidClasses.headUpTileClass.isInstance(clientView) ||
                liquidClasses.customTileClass.isInstance(clientView)
            if (!isTileView) return@hookWithId chain.proceed()

            val proxyHost = Proxy.newProxyInstance(
                classLoader,
                arrayOf(liquidClasses.backgroundHostInterface)
            ) { proxy, method, args ->
                if (method.name == "equals" && args?.size == 1 && args[0] === proxy) {
                    return@newProxyInstance true
                }
                if (isHostResolveOverlayMethod(method)) {
                    updatePrefs()
                    val state = args?.getOrNull(0) as? Int ?: 0
                    val disabledByPolicy = runCatching {
                        lastDisabledByPolicyField.getBoolean(clientView)
                    }.getOrDefault(false)
                    val slot = resolveHeadUpSlot(
                        clientView,
                        qsTileViewImplClass,
                        liquidClasses.headUpTileClass
                    )
                    val bgColor = colorConfig.resolveBackgroundColor(state, disabledByPolicy, slot)
                    if (bgColor != null) {
                        val radius = runCatching {
                            getGlassCornerRadiusMethod.invoke(originalHost) as? Float
                        }.getOrNull()?.coerceAtLeast(0f) ?: 0f
                        return@newProxyInstance GradientDrawable().apply {
                            shape = GradientDrawable.RECTANGLE
                            setColor(bgColor)
                            if (radius > 0f) {
                                cornerRadius = radius
                            }
                        }
                    }
                }
                invokeProxyTarget(method, originalHost, args)
            }
            chain.proceed(arrayOf(clientView, proxyHost))
        }
    }

    private fun resolveHeadUpSlot(
        target: Any,
        qsTileViewImplClass: Class<*>,
        liquidHeadUpTileClass: Class<*>?
    ): Int {
        // FixedQSPanel/FixedQuickQSPanel use QSTileViewImpl or LiquidGaussianQSTileViewImpl;
        // normal QS panels use CustomQSTileViewImpl or LiquidGaussianCustomQSTileViewImpl.
        if (!isHeadUpTileClass(target.javaClass, qsTileViewImplClass, liquidHeadUpTileClass)) {
            return QS_SLOT_NORMAL
        }
        val view = target as? View ?: return QS_SLOT_NORMAL
        val parent = view.parent as? ViewGroup ?: return QS_SLOT_NORMAL
        var slot = 0
        for (i in 0 until parent.childCount) {
            val child = parent.getChildAt(i)
            if (child === view) return slot
            if (isHeadUpTileClass(child.javaClass, qsTileViewImplClass, liquidHeadUpTileClass)) {
                slot++
            }
        }
        return QS_SLOT_NORMAL
    }

    private fun updatePrefs() {
        colorConfig = QsTileColorConfig(
            globalMasterEnabled = readBoolean(PreferenceKeys.QS_COLOR),
            globalBgEnabled = readBoolean(PreferenceKeys.CUSTOM_QS_COLOR),
            globalBgColor = readInt(PreferenceKeys.CUSTOM_QS_ACTIVE_COLOR_VAL),
            globalLabelEnabled = readBoolean(PreferenceKeys.CUSTOM_LABEL_COLOR),
            globalLabelColor = readInt(PreferenceKeys.CUSTOM_LABEL_ACTIVE_COLOR_VAL),
            globalSecondLabelEnabled = readBoolean(PreferenceKeys.CUSTOM_SECOND_LABEL_COLOR),
            globalSecondLabelColor = readInt(PreferenceKeys.CUSTOM_SECOND_LABEL_ACTIVE_COLOR_VAL),
            headUp1 = HeadUpTileColorConfig(
                enabled = readBoolean(PreferenceKeys.CUSTOM_HEAD_UP_TILE_1_COLOR),
                bgEnabled = readBoolean(PreferenceKeys.CUSTOM_HEAD_UP_TILE_1_BG_COLOR),
                bgColor = readInt(PreferenceKeys.CUSTOM_HEAD_UP_TILE_1_BG_COLOR_VAL),
                labelEnabled = readBoolean(PreferenceKeys.CUSTOM_HEAD_UP_TILE_1_LABEL_COLOR),
                labelColor = readInt(PreferenceKeys.CUSTOM_HEAD_UP_TILE_1_LABEL_COLOR_VAL),
                secondLabelEnabled = readBoolean(PreferenceKeys.CUSTOM_HEAD_UP_TILE_1_SECOND_LABEL_COLOR),
                secondLabelColor = readInt(PreferenceKeys.CUSTOM_HEAD_UP_TILE_1_SECOND_LABEL_COLOR_VAL)
            ),
            headUp2 = HeadUpTileColorConfig(
                enabled = readBoolean(PreferenceKeys.CUSTOM_HEAD_UP_TILE_2_COLOR),
                bgEnabled = readBoolean(PreferenceKeys.CUSTOM_HEAD_UP_TILE_2_BG_COLOR),
                bgColor = readInt(PreferenceKeys.CUSTOM_HEAD_UP_TILE_2_BG_COLOR_VAL),
                labelEnabled = readBoolean(PreferenceKeys.CUSTOM_HEAD_UP_TILE_2_LABEL_COLOR),
                labelColor = readInt(PreferenceKeys.CUSTOM_HEAD_UP_TILE_2_LABEL_COLOR_VAL),
                secondLabelEnabled = readBoolean(PreferenceKeys.CUSTOM_HEAD_UP_TILE_2_SECOND_LABEL_COLOR),
                secondLabelColor = readInt(PreferenceKeys.CUSTOM_HEAD_UP_TILE_2_SECOND_LABEL_COLOR_VAL)
            )
        )
    }

    private fun readBoolean(key: BoolKey): Boolean =
        runCatching { remotePreferences.getBoolean(key.name, key.default) }.getOrDefault(key.default)

    private fun readInt(key: IntKey): Int =
        runCatching { remotePreferences.getInt(key.name, key.default) }.getOrDefault(key.default)
}
