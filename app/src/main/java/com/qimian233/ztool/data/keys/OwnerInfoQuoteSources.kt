package com.qimian233.ztool.data.keys

/** Shared data source constants and path for lock-screen random signature. */
object OwnerInfoQuoteSources {
    const val NETWORK_API = "network_api"
    const val LOCAL_FILE = "local_file"
    const val LOCAL_FILE_RELATIVE_PATH = "/Download/ZTool/owner_info.txt"

    val entries: List<String> = listOf(NETWORK_API, LOCAL_FILE)

    fun normalize(raw: String?): String = if (raw in entries) raw!! else NETWORK_API
}
