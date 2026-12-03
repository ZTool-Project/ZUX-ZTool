package com.qimian233.ztool.hook.modules.resolver

/**
 * Shared broadcast IPC constants for scheduling screenshot deletion between
 * `com.zui.resolver` and `system_server`.
 */
internal object ShareDeleteScreenshotContract {
    const val ACTION_SCHEDULE_DELETE = "com.qimian233.ztool.action.SCHEDULE_DELETE_SCREENSHOT"
    const val TARGET_SYSTEM_PACKAGE = "android"

    const val EXTRA_URIS = "uris"
    const val EXTRA_FILE_PATHS = "file_paths"
    const val EXTRA_TARGET_PACKAGE = "target_package"
    const val EXTRA_TARGET_CLASS = "target_class"
    const val EXTRA_TARGET_USER_ID = "target_user_id"
    const val EXTRA_SOURCE_USER_ID = "source_user_id"
    const val EXTRA_CALLER_PACKAGE = "caller_package"
    const val EXTRA_TIMESTAMP_MS = "timestamp_ms"

    const val EDIT_SOURCE_EXTRA = "edit_source"
    const val SYSTEMUI_PACKAGE = "com.android.systemui"
    const val DELETE_SCREENSHOT_RECEIVER_CLASS =
        "com.android.systemui.screenshot.DeleteScreenshotReceiver"
    const val EXTRA_SYSTEMUI_SCREENSHOT_URI = "android:screenshot_uri_id"
}
