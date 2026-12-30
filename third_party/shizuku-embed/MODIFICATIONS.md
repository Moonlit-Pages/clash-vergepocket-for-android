# Modifications to vendored shizuku-embed

- Upstream: https://github.com/702fbtngus/shizuku-embed
- Pinned commit: `8f96f3fca576d60e12cdbe63fb65b0da873dd45b` (2026-11-12)
- Upstream base: RikkaApps/Shizuku `b844bc491f1790c72328e1a8e5b2349f8978f0ea`
- API submodule: RikkaApps/Shizuku-API `a27f6e4151ba7b39965ca47edb2bf0aeed7102e5`
- License: Apache-2.0; see `LICENSE` and bundled upstream notices under `embedded/src/main/assets/open_source/`.

Vendoring changes made for this repository (2026-12-30):

1. Removed `.git`, `.github`, the Gradle wrapper, demonstration modules under `api/demo*`, and the `integration-consumer`/`integration-host` example projects. The `settings.gradle` no longer includes `:integration-host`.
2. `embedded/build.gradle`: added `api project(':api')` so the host application can use the standard Shizuku client API (`rikka.shizuku.Shizuku` / `ShizukuBinderWrapper`) from the same fork.
3. `server/src/main/java/rikka/shizuku/server/ShizukuService.java`: in `attachApplication`, when the requesting package is the host manager package, mark its existing `ClientRecord` as `allowed`. The host application is both the manager and its only intended API client; this lets the injected server binder be used by the standard Shizuku client without a self-issued runtime API permission. The branch is gated on `isManager` and does not grant access to any other package or UID.
4. Host identity is supplied by `systemProp.org.gradle.project.shizukuHostApplicationId=io.github.moonlitpages.vergepocket`; the library derives `<host>.shizuku` provider authorities and `<host>.shizuku.permission.*` permissions from it. No forked identifier or upstream launcher icon is used as Clash Vergepocket for Android branding.
5. `shell/build.gradle`: both build variants copy their `classes*.dex` to the same shared `manager/src/main/assets/rish_shizuku.dex`. Added `releaseAssemble.mustRunAfter(debugAssemble)` so that, when Debug and Release are built in one Gradle invocation, the release variant runs last and the release APK embeds the minified release dex. Without this ordering the last variant to run wins, which produced a larger release APK with the debug dex.

No other upstream logic was intentionally modified. Behavioral verification of pairing, backend startup, ADB recovery and CarrierConfig fallbacks requires a real device and has not been performed in this environment.
