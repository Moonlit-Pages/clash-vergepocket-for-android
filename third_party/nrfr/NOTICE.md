# Nrfr-derived carrier configuration code

- Upstream: https://github.com/lmh-codes/Nrfr (commit `16f2236b74ce597afcf80c68e7fcaf967c6eb373`, 2026-10-05)
- Original project: https://github.com/Ackites/Nrfr
- License: Apache-2.0; see `LICENSE`.

The following files under `app/src/main/java/io/github/moonlitpages/vergepocket/region/` were adapted from the Nrfr manager package (`app/src/main/java/com/github/nrfr/manager`):

- `carrier/CarrierConfigManager.kt`
- `carrier/DelegatedCarrierConfigOverride.kt`
- `carrier/OperationState.kt`
- `carrier/PrivilegedCarrierConfigInstrumentation.kt`
- `carrier/PrivilegedCarrierConfigRunner.kt`
- `carrier/ShizukuHelper.kt`
- `carrier/SubscriptionHiddenApi.kt`
- `carrier/TelephonyHiddenApi.kt`
- `model/SimCardInfo.kt`
- `data/CountryPresets.kt`
- `data/PresetCarriers.kt`

Changes:

1. Moved code into the `io.github.moonlitpages.vergepocket.region.*` packages and adapted imports.
2. `ShizukuHelper` no longer looks for or opens an external Shizuku app; it checks the Binder injected by the embedded backend.
3. `PrivilegedCarrierConfigInstrumentation` obtains the server Binder through the embedded host bridge before using the standard Shizuku API, because this fallback runs in a separate instrumentation process.
4. UI, update manager, and download/install code were not copied; Clash Vergepocket for Android implements its own Compose region-unlock screen.
5. No changes were made to the CarrierConfig override field choices or fallback order.
