package com.qimian233.ztool.hook.modules.systemui.qs

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.systemui.HeadUpTileCatalog
import com.qimian233.ztool.data.systemui.HeadUpTileOption
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.lang.ref.WeakReference
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.lang.reflect.Proxy
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Replaces the Control Center head-up (FixedQS) tiles with user-selected
 * system or platform tiles, unblocks displaced tiles in the normal QS grid,
 * and falls back to defaults if a selected tile becomes unavailable.
 */
@SuppressLint("PrivateApi", "DiscouragedApi")
class CustomHeadUpTilesHook : AppHookModule() {

    private val inNormalTileCollection = ThreadLocal.withInitial { false }
    private val bypassGetSpecRewrite = ThreadLocal.withInitial { false }
    private val receiverRegistered = AtomicBoolean(false)

    @Volatile
    private var defaultFixedSpecs: List<String> = listOf("wifi", "cell", "bt")

    @Volatile
    private var activeFixedSpecs: Set<String> = emptySet()

    @Volatile
    private var hostRef: WeakReference<Any>? = null

    @Volatile
    private var interactorRef: WeakReference<Any>? = null

    @Volatile
    private var hostContext: Context? = null

    private val fixedControllers: MutableList<WeakReference<Any>> =
        Collections.synchronizedList(ArrayList())

    override fun getModuleName(): String = PreferenceKeys.CUSTOM_HEAD_UP_TILES.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SYSTEM_UI.packageName)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
        hookTileSpecRepository(classLoader)
        hookFixedTileCollection(classLoader)
        hookHostAdapter(classLoader)
        hookFixedPanelControllers(classLoader)
        hookNormalTileCollectionAndSpecs(classLoader)
        hookTileQueryHelper(classLoader)
    }

    private fun hookTileSpecRepository(classLoader: ClassLoader) {
        try {
            val repoClass = classLoader.loadClass(TILE_SPEC_REPO_CLASS)
            val delegateField = findField(repoClass, "fixedRetailModeTiles\$delegate")
            repoClass.declaredConstructors.forEachIndexed { index, ctor ->
                hookWithId(ctor, "head_up_tiles_repo_ctor_$index") { chain ->
                    val result = chain.proceed()
                    try {
                        val repo = chain.thisObject ?: return@hookWithId result
                        val originalLazy = delegateField.get(repo)
                        val originalList = readLazyList(originalLazy)
                        if (originalList.isNotEmpty()) {
                            defaultFixedSpecs = originalList.mapNotNull { extractSpecRaw(it) }
                                .ifEmpty { defaultFixedSpecs }
                        }
                        val replacement = createHostLazy(classLoader) {
                            if (!isEnabled()) {
                                originalList
                            } else {
                                val candidates = resolveCandidateSpecs(
                                    context = hostContext,
                                    installedComponents = null,
                                    defaults = defaultFixedSpecs,
                                    classLoader = classLoader
                                )
                                buildHostTileSpecList(classLoader, candidates).ifEmpty { originalList }
                            }
                        }
                        delegateField.set(repo, replacement)
                    } catch (t: Throwable) {
                        logger.error("Failed to override fixedRetailModeTiles\$delegate", t)
                    }
                    result
                }
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook TileSpecSettingsRepository", t)
        }
    }

    private fun hookFixedTileCollection(classLoader: ClassLoader) {
        try {
            val collectClass = classLoader.loadClass(START_FIXED_COLLECTION_INNER_CLASS)
            val invokeSuspend = findMethod(collectClass, "invokeSuspend", Any::class.java)
            val labelField = findField(collectClass, "label")
            val l0Field = findField(collectClass, "L\$0")
            val outerField = findField(collectClass, "this\$0")

            val interactorClass = classLoader.loadClass(CURRENT_TILES_INTERACTOR_CLASS)
            val fixedFlowField = findField(interactorClass, "_currentFixedSpecsAndTiles")
            val userContextField = findField(interactorClass, "userContext")

            val dataClass = classLoader.loadClass(DATA_WITH_USER_CHANGE_CLASS)
            val tilesField = findField(dataClass, "tiles")
            val installedField = findField(dataClass, "installedComponents")

            hookWithId(invokeSuspend, "head_up_tiles_fixed_collect") { chain ->
                val instance = chain.thisObject
                val interactor = instance?.let { outerField.get(it) }
                if (interactor != null) {
                    interactorRef = WeakReference(interactor)
                }
                if (instance != null && isEnabled() && labelField.getInt(instance) == 0) {
                    try {
                        val data = l0Field.get(instance)
                        if (data != null) {
                            @Suppress("UNCHECKED_CAST")
                            val installed = installedField.get(data) as? Set<ComponentName>
                            val ctx = hostContext
                                ?: interactor?.let { readUserContext(it, userContextField) }
                            val candidates = resolveCandidateSpecs(
                                context = ctx,
                                installedComponents = installed,
                                defaults = defaultFixedSpecs,
                                classLoader = classLoader
                            )
                            val tileSpecs = buildHostTileSpecList(classLoader, candidates)
                            if (tileSpecs.isNotEmpty()) {
                                tilesField.set(data, tileSpecs)
                            }
                        }
                    } catch (t: Throwable) {
                        logger.error("Failed to update fixed DataWithUserChange tiles", t)
                    }
                }

                val result = chain.proceed()
                if (interactor != null && !isCoroutineSuspended(result) && isEnabled()) {
                    try {
                        val flowObj = fixedFlowField.get(interactor)
                        val models = readStateFlowList(flowObj)
                        val active = LinkedHashSet<String>()
                        for (model in models) {
                            val specObj = findField(model.javaClass, "spec").get(model)
                            extractSpecRaw(specObj)?.let { active.add(it) }
                        }
                        if (active.isNotEmpty()) {
                            activeFixedSpecs = active
                            deduplicateNormalTilesFromHost(active)
                            postRefreshFixedPanels()
                        }
                    } catch (t: Throwable) {
                        logger.error("Failed to propagate fixed tiles update", t)
                    }
                }
                result
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook startFixedTileCollection", t)
        }
    }

    private fun hookHostAdapter(classLoader: ClassLoader) {
        try {
            val hostClass = classLoader.loadClass(QS_HOST_ADAPTER_CLASS)
            val contextField = findField(hostClass, "context")
            val interactorField = findField(hostClass, "interactor")
            hostClass.declaredConstructors.forEachIndexed { index, ctor ->
                hookWithId(ctor, "head_up_tiles_host_ctor_$index") { chain ->
                    val result = chain.proceed()
                    try {
                        val host = chain.thisObject ?: return@hookWithId result
                        hostRef = WeakReference(host)
                        val ctx = contextField.get(host) as? Context
                        if (ctx != null) {
                            hostContext = ctx
                            ensureQueryReceiver(ctx, classLoader)
                        }
                        interactorField.get(host)?.let { interactorRef = WeakReference(it) }
                    } catch (t: Throwable) {
                        logger.error("Failed to capture QSHostAdapter", t)
                    }
                    result
                }
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook QSHostAdapter", t)
        }
    }

    private fun hookFixedPanelControllers(classLoader: ClassLoader) {
        for ((className, id) in listOf(
            FIXED_QS_CONTROLLER_CLASS to "head_up_tiles_capture_fixed_qs",
            FIXED_QQS_CONTROLLER_CLASS to "head_up_tiles_capture_fixed_qqs"
        )) {
            try {
                val cls = classLoader.loadClass(className)
                val setTilesMethod = findMethod(cls, "setTiles")
                hookWithId(setTilesMethod, id) { chain ->
                    chain.thisObject?.let { captureFixedController(it) }
                    chain.proceed()
                }
            } catch (t: Throwable) {
                logger.error("Failed to hook $className.setTiles", t)
            }
        }
    }

    private fun hookNormalTileCollectionAndSpecs(classLoader: ClassLoader) {
        try {
            val collectClass = classLoader.loadClass(START_TILE_COLLECTION_INNER_CLASS)
            val invokeSuspend = findMethod(collectClass, "invokeSuspend", Any::class.java)
            hookWithId(invokeSuspend, "head_up_tiles_normal_collect") { chain ->
                val previous = inNormalTileCollection.get() ?: false
                inNormalTileCollection.set(true)
                try {
                    chain.proceed()
                } finally {
                    inNormalTileCollection.set(previous)
                }
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook startTileCollection", t)
        }

        // Prevent getSpec() rewriting inside TileModel.<init> and createTile$tile$1
        try {
            val tileModelClass = classLoader.loadClass(TILE_MODEL_CLASS)
            tileModelClass.declaredConstructors.forEachIndexed { index, ctor ->
                hookWithId(ctor, "head_up_tiles_tile_model_ctor_$index") { chain ->
                    val prev = bypassGetSpecRewrite.get() ?: false
                    bypassGetSpecRewrite.set(true)
                    try {
                        chain.proceed()
                    } finally {
                        bypassGetSpecRewrite.set(prev)
                    }
                }
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook TileModel constructors", t)
        }

        try {
            val createTileLambdaClass = classLoader.loadClass(CREATE_TILE_LAMBDA_CLASS)
            val createInvoke = findMethod(createTileLambdaClass, "invokeSuspend", Any::class.java)
            hookWithId(createInvoke, "head_up_tiles_create_tile_lambda") { chain ->
                val prev = bypassGetSpecRewrite.get() ?: false
                bypassGetSpecRewrite.set(true)
                try {
                    chain.proceed()
                } finally {
                    bypassGetSpecRewrite.set(prev)
                }
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook createTile lambda", t)
        }

        for ((specClassName, id) in listOf(
            PLATFORM_TILE_SPEC_CLASS to "head_up_tiles_platform_spec",
            CUSTOM_TILE_SPEC_CLASS to "head_up_tiles_custom_spec"
        )) {
            try {
                val specClass = classLoader.loadClass(specClassName)
                val getSpecMethod = findMethod(specClass, "getSpec")
                hookWithId(getSpecMethod, id) { chain ->
                    val raw = chain.proceed() as? String ?: return@hookWithId null
                    if (inNormalTileCollection.get() != true ||
                        bypassGetSpecRewrite.get() == true ||
                        !isEnabled()
                    ) {
                        return@hookWithId raw
                    }
                    val fixed = effectiveActiveFixedSpecs(classLoader)
                    when {
                        raw in fixed -> "internet"
                        raw in DISPLACEABLE_DEFAULT_SPECS -> UNBLOCKED_SPEC_SENTINEL
                        else -> raw
                    }
                }
            } catch (t: Throwable) {
                logger.error("Failed to hook $specClassName.getSpec", t)
            }
        }
    }

    private fun hookTileQueryHelper(classLoader: ClassLoader) {
        try {
            val helperClass = classLoader.loadClass(TILE_QUERY_HELPER_CLASS)
            val stateClass = classLoader.loadClass(QS_TILE_STATE_CLASS)
            val hostClass = classLoader.loadClass(QS_HOST_ADAPTER_CLASS)
            val qsTileClass = classLoader.loadClass(QS_TILE_CLASS)
            val qsTileCallbackClass = classLoader.loadClass(QS_TILE_CALLBACK_CLASS)

            val addTileMethod = findMethod(
                helperClass,
                "addTile",
                String::class.java,
                CharSequence::class.java,
                stateClass,
                Boolean::class.javaPrimitiveType
            )
            hookWithId(addTileMethod, "head_up_tiles_query_add") { chain ->
                if (isEnabled()) {
                    val spec = chain.args[0] as? String
                    if (spec != null && spec in effectiveActiveFixedSpecs(classLoader)) {
                        return@hookWithId null
                    }
                }
                chain.proceed()
            }

            val queryTilesMethod = findMethod(
                helperClass,
                "queryTiles",
                hostClass,
                Boolean::class.javaPrimitiveType
            )
            val notifyTilesChangedMethod = findMethod(
                helperClass,
                "notifyTilesChanged",
                Boolean::class.javaPrimitiveType
            )
            val finishedField = findField(helperClass, "mFinished")
            val mSpecsField = findField(helperClass, "mSpecs")
            val mTilesLockField = findField(helperClass, "mTilesLock")
            val interactorField = findField(hostClass, "interactor")
            val tileFactoryField = findField(
                classLoader.loadClass(CURRENT_TILES_INTERACTOR_CLASS),
                "tileFactory"
            )
            val createTileMethod = findMethod(
                classLoader.loadClass(QS_FACTORY_CLASS),
                "createTile",
                String::class.java
            )
            val isAvailableMethod = findMethod(qsTileClass, "isAvailable")
            val isTileReadyMethod = findMethod(qsTileClass, "isTileReady")
            val getStateMethod = findMethod(qsTileClass, "getState")
            val getTileLabelMethod = findMethod(qsTileClass, "getTileLabel")
            val copyStateMethod = findMethod(stateClass, "copy")
            val labelStateField = findField(stateClass, "label")
            val addCallbackMethod = findMethod(qsTileClass, "addCallback", qsTileCallbackClass)
            val removeCallbackMethod = findMethod(qsTileClass, "removeCallback", qsTileCallbackClass)
            val setListeningMethod = findMethod(
                qsTileClass,
                "setListening",
                Any::class.java,
                Boolean::class.javaPrimitiveType
            )
            val refreshStateMethod = findMethod(qsTileClass, "refreshState")
            val destroyMethod = findMethod(qsTileClass, "destroy")

            hookWithId(queryTilesMethod, "head_up_tiles_query_tiles") { chain ->
                val result = chain.proceed()
                if (!isEnabled()) return@hookWithId result

                val helper = chain.thisObject ?: return@hookWithId result
                val host = chain.args[0] ?: return@hookWithId result
                val fixed = effectiveActiveFixedSpecs(classLoader)
                val interactor = interactorField.get(host) ?: return@hookWithId result
                val tileFactory = tileFactoryField.get(interactor) ?: return@hookWithId result
                val mainHandler = Handler(Looper.getMainLooper())

                for (spec in listOf("wifi", "cell")) {
                    if (spec in fixed) continue
                    val alreadyAdded = synchronized(mTilesLockField.get(helper) ?: helper) {
                        (mSpecsField.get(helper) as? Set<*>)?.contains(spec) == true
                    }
                    if (alreadyAdded) continue

                    val tile = try {
                        createTileMethod.invoke(tileFactory, spec)
                    } catch (_: Throwable) {
                        null
                    } ?: continue

                    val available = runCatching {
                        isAvailableMethod.invoke(tile) as? Boolean ?: false
                    }.getOrDefault(false)
                    if (!available) {
                        try { destroyMethod.invoke(tile) } catch (_: Throwable) {}
                        continue
                    }

                    val completed = AtomicBoolean(false)
                    lateinit var callbackProxy: Any

                    val finishTile = Runnable {
                        if (!completed.compareAndSet(false, true)) return@Runnable
                        try {
                            try { removeCallbackMethod.invoke(tile, callbackProxy) } catch (_: Throwable) {}
                            try { setListeningMethod.invoke(tile, callbackProxy, false) } catch (_: Throwable) {}
                            val rawState = getStateMethod.invoke(tile)
                            val copiedState = copyStateMethod.invoke(rawState)
                            val tileLabel = getTileLabelMethod.invoke(tile) as? CharSequence
                            if (!tileLabel.isNullOrBlank()) {
                                labelStateField.set(copiedState, tileLabel)
                            }
                            try { destroyMethod.invoke(tile) } catch (_: Throwable) {}
                            if (spec !in effectiveActiveFixedSpecs(classLoader)) {
                                addTileMethod.invoke(helper, spec, null, copiedState, true)
                                val finished = finishedField.getBoolean(helper)
                                notifyTilesChangedMethod.invoke(helper, finished)
                            }
                        } catch (t: Throwable) {
                            logger.error("Failed to restore displaced tile '$spec' in editor", t)
                            try { destroyMethod.invoke(tile) } catch (_: Throwable) {}
                        }
                    }

                    callbackProxy = Proxy.newProxyInstance(
                        classLoader,
                        arrayOf(qsTileCallbackClass)
                    ) { _, method, _ ->
                        if (method.name == "onStateChanged" && !completed.get()) {
                            val ready = runCatching {
                                isTileReadyMethod.invoke(tile) as? Boolean ?: false
                            }.getOrDefault(false)
                            if (ready) {
                                mainHandler.removeCallbacks(finishTile)
                                mainHandler.post(finishTile)
                            }
                        }
                        null
                    }

                    addCallbackMethod.invoke(tile, callbackProxy)
                    setListeningMethod.invoke(tile, callbackProxy, true)
                    refreshStateMethod.invoke(tile)
                    mainHandler.postDelayed(finishTile, EDITOR_TILE_PROBE_TIMEOUT_MS)
                }

                result
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook TileQueryHelper", t)
        }
    }

    private fun ensureQueryReceiver(context: Context, classLoader: ClassLoader) {
        if (!receiverRegistered.compareAndSet(false, true)) return
        val appContext = context.applicationContext ?: context
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action != HeadUpTileCatalog.ACTION_QUERY_SYSTEM_TILES) return
                try {
                    val options = collectAvailableSystemTiles(appContext, classLoader)
                    resultData = HeadUpTileCatalog.serializeOptions(options)
                } catch (t: Throwable) {
                    logger.error("Failed to answer system QS tiles query", t)
                }
            }
        }
        val filter = IntentFilter(HeadUpTileCatalog.ACTION_QUERY_SYSTEM_TILES)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                appContext.registerReceiver(receiver, filter)
            }
        } catch (t: Throwable) {
            receiverRegistered.set(false)
            logger.warn("Failed to register system QS tiles query receiver: ${t.message}")
        }
    }

    private fun collectAvailableSystemTiles(
        context: Context,
        classLoader: ClassLoader
    ): List<HeadUpTileOption> {
        val stockResId = context.resources.getIdentifier(
            "quick_settings_tiles_stock",
            "string",
            ScopeKeys.SYSTEM_UI.packageName
        )
        val stockCsv = if (stockResId != 0) {
            runCatching { context.getString(stockResId) }.getOrDefault("")
        } else {
            ""
        }
        val stockCustomPackages = HeadUpTileCatalog.parseStockCustomPackages(stockCsv)

        val host = hostRef?.get()
        val existingLabels = HashMap<String, String>()
        if (host != null) {
            for (methodName in listOf("getFixedTiles", "getTiles")) {
                val tiles = runCatching {
                    findMethod(host.javaClass, methodName).invoke(host) as? Collection<*>
                }.getOrNull().orEmpty()
                for (tile in tiles) {
                    if (tile == null) continue
                    val spec = runCatching {
                        findMethod(tile.javaClass, "getTileSpec").invoke(tile) as? String
                    }.getOrNull() ?: continue
                    val label = runCatching {
                        findMethod(tile.javaClass, "getTileLabel").invoke(tile)?.toString()
                    }.getOrNull()
                    if (!label.isNullOrBlank()) {
                        existingLabels[spec] = label
                    }
                }
            }
        }

        val interactor = interactorRef?.get()
        val tileFactory = interactor?.let {
            runCatching { findField(it.javaClass, "tileFactory").get(it) }.getOrNull()
        }
        val createTileMethod = tileFactory?.let {
            runCatching { findMethod(it.javaClass, "createTile", String::class.java) }.getOrNull()
        }

        val pm = context.packageManager
        val options = ArrayList<HeadUpTileOption>()
        val seenSpecs = HashSet<String>()

        for (raw in stockCsv.split(',')) {
            val spec = raw.trim()
            if (spec.isEmpty() ||
                spec.startsWith("custom(") ||
                spec in HeadUpTileCatalog.EXCLUDED_PLATFORM_SPECS
            ) {
                continue
            }
            if (!seenSpecs.add(spec)) continue
            if (spec == "calculator" && !isAppInstalled(pm, "com.zui.calculator")) continue
            if (spec == "qlevoice" &&
                !isAppInstalled(pm, "com.lenovo.menu_assistant") &&
                !isAppInstalled(pm, "com.lenovo.menu_assistant.hd")
            ) {
                continue
            }

            val existing = existingLabels[spec]
            if (existing != null) {
                options.add(HeadUpTileOption(spec = spec, label = existing, isCustom = false))
                continue
            }

            if (tileFactory != null && createTileMethod != null) {
                var tempTile: Any? = null
                try {
                    tempTile = createTileMethod.invoke(tileFactory, spec) ?: continue
                    val available = findMethod(tempTile.javaClass, "isAvailable")
                        .invoke(tempTile) as? Boolean ?: false
                    if (!available) continue
                    val label = findMethod(tempTile.javaClass, "getTileLabel")
                        .invoke(tempTile)?.toString()?.takeIf { it.isNotBlank() }
                        ?: HeadUpTileCatalog.resolvePlatformLabel(context.resources, spec)
                        ?: spec
                    options.add(HeadUpTileOption(spec = spec, label = label, isCustom = false))
                } catch (_: Throwable) {
                    continue
                } finally {
                    if (tempTile != null) {
                        try { findMethod(tempTile.javaClass, "destroy").invoke(tempTile) } catch (_: Throwable) {}
                    }
                }
            }
        }

        // Probe platform CustomTiles strictly via PackageManager to avoid TileServices.mTiles mutations.
        val isTianxi = runCatching {
            val xSystemUtil = classLoader.loadClass(X_SYSTEM_UTIL_CLASS)
            findMethod(xSystemUtil, "checkTianxiMiaoji", Context::class.java)
                .invoke(null, context) as? Boolean ?: false
        }.getOrDefault(false)

        val resolveInfos = runCatching {
            pm.queryIntentServices(Intent(HeadUpTileCatalog.ACTION_QS_TILE), 0)
        }.getOrDefault(emptyList())

        for (info in resolveInfos) {
            val serviceInfo = info.serviceInfo ?: continue
            if (serviceInfo.permission != HeadUpTileCatalog.BIND_QS_TILE_PERMISSION) continue
            if (serviceInfo.name in HeadUpTileCatalog.EXCLUDED_CUSTOM_CLASS_NAMES) continue
            if (isTianxi && serviceInfo.name == HeadUpTileCatalog.AI_MEETING_TILE_CLASS) continue
            if (serviceInfo.icon == 0 && serviceInfo.applicationInfo.icon == 0) continue
            if (!HeadUpTileCatalog.isSystemOrPlatformTilePackage(
                    serviceInfo.applicationInfo,
                    stockCustomPackages
                )
            ) {
                continue
            }
            val component = ComponentName(serviceInfo.packageName, serviceInfo.name)
            val spec = "custom(${component.flattenToShortString()})"
            if (!seenSpecs.add(spec)) continue
            val label = existingLabels[spec]
                ?: serviceInfo.loadLabel(pm).toString().takeIf { it.isNotBlank() }
                ?: serviceInfo.applicationInfo.loadLabel(pm).toString().takeIf { it.isNotBlank() }
                ?: serviceInfo.name
            options.add(HeadUpTileOption(spec = spec, label = label, isCustom = true))
        }

        return options
    }

    private fun resolveCandidateSpecs(
        context: Context?,
        installedComponents: Set<ComponentName>?,
        defaults: List<String>,
        classLoader: ClassLoader
    ): List<String> {
        val isLtePad = isDeviceLtePad(classLoader)
        val defaultSlot1 = defaults.firstOrNull { it != "internet" } ?: "wifi"
        val defaultSlot2 = if (isLtePad) "cell" else "bt"

        val prefs = runCatching { remotePreferences }.getOrNull()
        val slot1 = prefs?.getString(
            PreferenceKeys.HEAD_UP_TILE_SLOT_1.name,
            PreferenceKeys.HEAD_UP_TILE_SLOT_1.default
        ).orEmpty().trim()
        val slot2 = prefs?.getString(
            PreferenceKeys.HEAD_UP_TILE_SLOT_2.name,
            PreferenceKeys.HEAD_UP_TILE_SLOT_2.default
        ).orEmpty().trim()

        val rawCandidates = listOf(
            slot1.ifEmpty { defaultSlot1 },
            slot2.ifEmpty { defaultSlot2 },
            defaultSlot1,
            defaultSlot2,
            "wifi",
            "bt",
            "cell"
        )
        val resolved = ArrayList<String>(rawCandidates.size)
        val seen = HashSet<String>()
        for (spec in rawCandidates) {
            if (spec.isEmpty() || spec == "internet" || !seen.add(spec)) continue
            if (isCandidateAvailable(spec, context, installedComponents)) {
                resolved.add(spec)
            }
        }
        return resolved
    }

    private fun isCandidateAvailable(
        spec: String,
        context: Context?,
        installedComponents: Set<ComponentName>?
    ): Boolean {
        if (spec.startsWith("custom(") && spec.endsWith(")")) {
            val flattened = spec.substring(7, spec.length - 1)
            val component = ComponentName.unflattenFromString(flattened) ?: return false
            if (installedComponents != null) {
                return component in installedComponents
            }
            val pm = context?.packageManager ?: return true
            return runCatching {
                val info = pm.getServiceInfo(component, 0)
                info.isEnabled
            }.getOrDefault(false)
        }
        val pm = context?.packageManager ?: return true
        return when (spec) {
            "calculator" -> isAppInstalled(pm, "com.zui.calculator")
            "qlevoice" -> isAppInstalled(pm, "com.lenovo.menu_assistant") ||
                isAppInstalled(pm, "com.lenovo.menu_assistant.hd")
            else -> true
        }
    }

    private fun effectiveActiveFixedSpecs(classLoader: ClassLoader): Set<String> {
        val live = activeFixedSpecs
        if (live.isNotEmpty()) return live
        return resolveCandidateSpecs(
            context = hostContext,
            installedComponents = null,
            defaults = defaultFixedSpecs,
            classLoader = classLoader
        ).take(MAX_FIXED_SLOTS).toSet()
    }

    private fun deduplicateNormalTilesFromHost(active: Set<String>) {
        val host = hostRef?.get() ?: return
        val currentNormalSpecs = runCatching {
            @Suppress("UNCHECKED_CAST")
            findMethod(host.javaClass, "getSpecs").invoke(host) as? List<String>
        }.getOrNull() ?: return
        val removeTileMethod = runCatching {
            findMethod(host.javaClass, "removeTile", String::class.java)
        }.getOrNull() ?: return
        for (spec in active) {
            // Only auto-remove built-in fallback specs here; CustomTile removal triggers onCustomTileRemoved.
            if (!spec.startsWith("custom(") && spec in currentNormalSpecs) {
                try { removeTileMethod.invoke(host, spec) } catch (_: Throwable) {}
            }
        }
    }

    private fun captureFixedController(controller: Any) {
        synchronized(fixedControllers) {
            val iterator = fixedControllers.iterator()
            var alreadyTracked = false
            while (iterator.hasNext()) {
                val existing = iterator.next().get()
                if (existing == null) {
                    iterator.remove()
                } else if (existing === controller) {
                    alreadyTracked = true
                }
            }
            if (!alreadyTracked) {
                fixedControllers.add(WeakReference(controller))
            }
        }
    }

    private fun postRefreshFixedPanels() {
        Handler(Looper.getMainLooper()).post {
            val snapshot = synchronized(fixedControllers) {
                fixedControllers.mapNotNull { it.get() }
            }
            for (controller in snapshot) {
                val destroyed = runCatching {
                    findField(controller.javaClass, "mDestroyed").getBoolean(controller)
                }.getOrDefault(false)
                if (!destroyed) {
                    try { findMethod(controller.javaClass, "setTiles").invoke(controller) } catch (_: Throwable) {}
                }
            }
        }
    }

    private fun createHostLazy(classLoader: ClassLoader, provider: () -> List<Any>): Any {
        val lazyInterface = classLoader.loadClass("kotlin.Lazy")
        return Proxy.newProxyInstance(classLoader, arrayOf(lazyInterface)) { _, method, _ ->
            when (method.name) {
                "getValue" -> provider()
                "isInitialized" -> true
                "toString" -> "ZToolFixedTilesLazy"
                else -> null
            }
        }
    }

    private fun readLazyList(lazyObj: Any?): List<Any> {
        if (lazyObj == null) return emptyList()
        return runCatching {
            val value = findMethod(lazyObj.javaClass, "getValue").invoke(lazyObj)
            (value as? List<*>)?.filterNotNull().orEmpty()
        }.getOrDefault(emptyList())
    }

    private fun readStateFlowList(flowObj: Any?): List<Any> {
        if (flowObj == null) return emptyList()
        return runCatching {
            val value = findMethod(flowObj.javaClass, "getValue").invoke(flowObj)
            (value as? List<*>)?.filterNotNull().orEmpty()
        }.getOrDefault(emptyList())
    }

    private fun readUserContext(interactor: Any, userContextField: Field): Context? {
        return runCatching {
            val readonlyStateFlow = userContextField.get(interactor) ?: return null
            val delegate = findField(readonlyStateFlow.javaClass, "\$\$delegate_0")
                .get(readonlyStateFlow) ?: return null
            findMethod(delegate.javaClass, "getValue").invoke(delegate) as? Context
        }.getOrNull()
    }

    private fun buildHostTileSpecList(classLoader: ClassLoader, specs: List<String>): List<Any> {
        val companionClass = classLoader.loadClass(TILE_SPEC_COMPANION_CLASS)
        val createMethod = findMethod(companionClass, "create", String::class.java)
        val companionReceiver = if (Modifier.isStatic(createMethod.modifiers)) {
            null
        } else {
            findField(classLoader.loadClass(TILE_SPEC_CLASS), "Companion").get(null)
        }
        val result = ArrayList<Any>(specs.size)
        for (raw in specs) {
            val tileSpec = runCatching { createMethod.invoke(companionReceiver, raw) }.getOrNull()
                ?: continue
            if (!tileSpec.javaClass.name.endsWith("\$Invalid")) {
                result.add(tileSpec)
            }
        }
        return result
    }

    private fun extractSpecRaw(tileSpec: Any?): String? {
        if (tileSpec == null) return null
        val prev = bypassGetSpecRewrite.get() ?: false
        bypassGetSpecRewrite.set(true)
        return try {
            findMethod(tileSpec.javaClass, "getSpec").invoke(tileSpec) as? String
        } catch (_: Throwable) {
            null
        } finally {
            bypassGetSpecRewrite.set(prev)
        }
    }

    private fun isDeviceLtePad(classLoader: ClassLoader): Boolean = runCatching {
        val xSystemUtil = classLoader.loadClass(X_SYSTEM_UTIL_CLASS)
        findMethod(xSystemUtil, "isDeviceLtePad").invoke(null) as? Boolean ?: false
    }.getOrDefault(false)

    private fun isAppInstalled(pm: PackageManager, packageName: String): Boolean = runCatching {
        pm.getPackageInfo(packageName, 0)
        true
    }.getOrDefault(false)

    private fun isCoroutineSuspended(result: Any?): Boolean =
        result?.javaClass?.name == "kotlin.coroutines.intrinsics.CoroutineSingletons"

    private companion object {
        const val MAX_FIXED_SLOTS = 2
        const val EDITOR_TILE_PROBE_TIMEOUT_MS = 800L
        const val UNBLOCKED_SPEC_SENTINEL = "__ztool_unblocked__"
        val DISPLACEABLE_DEFAULT_SPECS = setOf("wifi", "bt", "cell")

        const val TILE_SPEC_REPO_CLASS =
            "com.android.systemui.qs.pipeline.data.repository.TileSpecSettingsRepository"
        const val CURRENT_TILES_INTERACTOR_CLASS =
            "com.android.systemui.qs.pipeline.domain.interactor.CurrentTilesInteractorImpl"
        const val START_FIXED_COLLECTION_INNER_CLASS =
            "com.android.systemui.qs.pipeline.domain.interactor.CurrentTilesInteractorImpl\$startFixedTileCollection\$1\$1\$1"
        const val START_TILE_COLLECTION_INNER_CLASS =
            "com.android.systemui.qs.pipeline.domain.interactor.CurrentTilesInteractorImpl\$startTileCollection\$1\$2\$1"
        const val CREATE_TILE_LAMBDA_CLASS =
            "com.android.systemui.qs.pipeline.domain.interactor.CurrentTilesInteractorImpl\$createTile\$tile\$1"
        const val DATA_WITH_USER_CHANGE_CLASS =
            "com.android.systemui.qs.pipeline.domain.interactor.DataWithUserChange"
        const val TILE_MODEL_CLASS =
            "com.android.systemui.qs.pipeline.domain.model.TileModel"
        const val TILE_SPEC_CLASS =
            "com.android.systemui.qs.pipeline.shared.TileSpec"
        const val TILE_SPEC_COMPANION_CLASS =
            "com.android.systemui.qs.pipeline.shared.TileSpec\$Companion"
        const val PLATFORM_TILE_SPEC_CLASS =
            "com.android.systemui.qs.pipeline.shared.TileSpec\$PlatformTileSpec"
        const val CUSTOM_TILE_SPEC_CLASS =
            "com.android.systemui.qs.pipeline.shared.TileSpec\$CustomTileSpec"
        const val QS_HOST_ADAPTER_CLASS =
            "com.android.systemui.qs.QSHostAdapter"
        const val FIXED_QS_CONTROLLER_CLASS =
            "com.android.systemui.qs.FixedQSPanelController"
        const val FIXED_QQS_CONTROLLER_CLASS =
            "com.android.systemui.qs.FixedQuickQSPanelController"
        const val TILE_QUERY_HELPER_CLASS =
            "com.android.systemui.qs.customize.TileQueryHelper"
        const val QS_TILE_STATE_CLASS =
            "com.android.systemui.plugins.qs.QSTile\$State"
        const val QS_TILE_CLASS =
            "com.android.systemui.plugins.qs.QSTile"
        const val QS_TILE_CALLBACK_CLASS =
            "com.android.systemui.plugins.qs.QSTile\$Callback"
        const val QS_FACTORY_CLASS =
            "com.android.systemui.plugins.qs.QSFactory"
        const val X_SYSTEM_UTIL_CLASS =
            "com.android.systemui.utils.XSystemUtil"
    }
}
