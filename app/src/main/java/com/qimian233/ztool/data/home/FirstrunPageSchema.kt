package com.qimian233.ztool.data.home

/**
 * Registry of first-run (OOBE) pages in flow order, each with a schema version.
 * Bump `schemaVersion` only when content or semantics change so users see it
 * again; keep `AGREEMENT` and `PRIVACY_POLICY` in sync with `res/raw/`.
 */
enum class FirstrunPageSchema(val order: Int, val schemaVersion: Int) {
    AGREEMENT(order = 0, schemaVersion = 2),
    PRIVACY_POLICY(order = 1, schemaVersion = 1),
    SOURCE_VERIFY(order = 2, schemaVersion = 2),
    REPORT(order = 3, schemaVersion = 1),
    PERMISSIONS(order = 4, schemaVersion = 2),
    THEME(order = 5, schemaVersion = 1),
    UPDATE_SOURCE(order = 6, schemaVersion = 1);
}
