# Firstrun (OOBE) Schema Discipline

The first-run (OOBE) flow is schema-driven. Every flow page registers an `order` and a `schemaVersion` in `app/src/main/java/com/qimian233/ztool/data/home/FirstrunPageSchema.kt`; per-page acceptance lives in `FirstrunSchemaRepository` (`noBackupFilesDir`).

Maintain these rules whenever the Firstrun flow is touched:

- **Bump the page's `schemaVersion`** whenever its content or semantics change in a way users must see again (agreement text, verify question, permission list, etc.). The next launch replays the flow from Splash, limited to stale pages, and re-records them.
  - Keep `AGREEMENT.schemaVersion` in sync with `协议版本` in `app/src/main/res/raw/agreement.md`.
- **Adding a page** requires:
  1. A registry entry in `FirstrunPageSchema.kt` (its `order` decides the flow position).
  2. A `FirstrunPage` value with its `toFirstrunPage()` mapping and `AnimatedContent` branch in `ui/firstrun/FirstrunAgreementRoute.kt`.
  3. Matching string resources in both `res/values/` and `res/values-en-rUS/`.
- **Never persist schema acceptance in `SharedPreferences` / `PreferenceKeys`**: it must stay out of adb backup and the in-app config export, so a restored backup can never silently skip pages the user never saw.
- **Degrade safely on I/O failure**: the acceptance store is bookkeeping, not a gate. I/O failures must degrade to a replay, never to a crash or a blocked flow.
