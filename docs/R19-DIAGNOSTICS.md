# R19 — Private Diagnostics Expressive

Base: `72ea0244d50c5ff20ec319a6be0055aa89455303`. Android `0.11.0`, versionCode `267`, unchanged. No changes to release/tag/Gradle/USSD/ETECSA protocols or R18.1 update eligibility, signature or checksum policy. The APK download entry point adds instrumentation around the original implementation only.

> Historical R19 contract. R19.2 supersedes the public entry points and default opt-out: see [R19.2-EXPRESSIVE-ADAPTIVE.md](R19.2-EXPRESSIVE-ADAPTIVE.md). The retention, schema and explicit export approval continue to apply.

## Approved design

- User: full-screen Diagnostics Center, theme roles, ExpressiveSwitch/ExpressiveButton, storage hero, connected period selector, empty/error states.
- Developer: full-screen Timeline, local/imported source, newest 200 events by time, filters, date grouping, expandable structured fields, optional JSON and explicit clipboard copy.
- Existing entry points (Settings/Data, About, USSD errors, development) remain; user-facing entry indexed in Settings search. Back returns to the caller; USSD error dialog is hidden while diagnostics is open.
- Export creates a private staged ZIP, shows the actual event count, period, archive size and whether consumption metrics are present, and moves that same file to the FileProvider share directory only after explicit approval. Cancel discards staging. Empty periods cannot create a shareable ZIP. No automatic transmission.

## Findings D01–D10

| ID | Change |
|---|---|
| D01 | Retention at startup, on access/write and periodic WorkManager job every 12 hours, even when disabled. UTC daily buckets are removed conservatively at the 90-day boundary (may shorten history by less than one day). WorkManager is best-effort, not a strict wall-clock guarantee while stopped/offline to the OS. |
| D02 | Clear deletes local history, staged ZIPs and shared ZIPs, revokes local URI grants where possible. Recipients' independent copies cannot be erased. Shared/staged files expire after 24h on maintenance. |
| D03 | Whitelist keys and event values, typed numeric bounds, UUIDs and bounded version strings, strict UTF-8, bounded ZIP entries and size, no extraction and no untrusted summary displayed. Imported data stays in memory. Legacy reports from the preceding diagnostics commit remain supported. |
| D04 | `UPDATE_FOUND` = detected candidate, `UPDATE_NOTIFICATION` = notification posted; historical entries cannot be retrospectively disambiguated. |
| D05 | Count queue overflow and disk write failures during current process; expose in center and report summary. Intentional cancellation of queued records on consent changes/clear is not counted. Counter resets at process restart/clear. |
| D06 | Mutation revision + coalesced refresh while screen is open (4 seconds); no full log scan per incoming event. |
| D07 | Disable empty export; check selected period again when preparing; explicit preview before chooser. |
| D08 | Correlated download start/success/error/cancel events; success means APK verified, not installed. Installer event remains separate. |
| D09 | Mutex serializes disk operations and consent changes; generation invalidates stale queued events; short monitor protects producers without disk I/O. |
| D10 | Public Settings search entry + matching search anchor. Development tools remain gated by existing developer settings. |

## Required verification in the full repository

- `git apply --check MegasCU_R19_Private_Diagnostics_Expressive.diff`
- `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`
- On Android: default opt-out, activate/deactivate under concurrent events, clear during logging, actual periodic worker, ZIP cancellation/approval, URI access and revocation, import malformed/large ZIP, rotation/back navigation, error USSD return, search highlight, font scaling, light/dark/AMOLED/dynamic themes. Test on supported API levels. Confirm update selection, signature and installation paths still behave as R18.1.

The patch includes JVM policy tests and Robolectric codec tests. Local preparation uses partial source reference, not an Android build. See the delivery report for actual executed checks. No remote actions authorized.
