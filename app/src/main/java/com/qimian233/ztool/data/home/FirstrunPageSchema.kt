package com.qimian233.ztool.data.home

/**
 * Registry of first-run (OOBE) pages in flow order, each with a schema version.
 * Bump `schemaVersion` only when content or semantics change so users see it
 * again; keep `AGREEMENT.schemaVersion` in sync with `res/raw/agreement.md`.
 */
enum class FirstrunPageSchema(val order: Int, val schemaVersion: Int) {
    AGREEMENT(order = 0, schemaVersion = 2),
    SOURCE_VERIFY(order = 1, schemaVersion = 2),
    REPORT(order = 2, schemaVersion = 1),
    PERMISSIONS(order = 3, schemaVersion = 2),
    THEME(order = 4, schemaVersion = 1),
    UPDATE_SOURCE(order = 5, schemaVersion = 1);
}
