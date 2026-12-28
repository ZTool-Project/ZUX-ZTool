package com.qimian233.ztool.hook.modules.ota

/** Shared IPC contract between the OTA picker hook and the tbengine staging hook. */
internal object LocalOtaSafContract {
    const val ACTION_AB_INSTALLING = "com.lenovo.ota.ab.installing"
    const val TB_ENGINE_NOTIFICATION_RECEIVER = "com.lenovo.tbengine.core.receiver.NotificationReceiver"
    const val PERMISSION_UDS_EXPORTED = "lenovo.permission.udsengine.exported"
    const val EXTRA_LOCAL_OTA_URI = "ztool_local_ota_uri"
    const val STAGED_LOCAL_OTA_PATH = "/data/ota_package/local_lenovoota.zip"
    const val STAGED_LOCAL_OTA_TMP_PATH = "/data/ota_package/local_lenovoota.zip.tmp"
    const val STAGED_FILE_MODE = 438 // octal 0666, matching stock SwfABInstalling
}
