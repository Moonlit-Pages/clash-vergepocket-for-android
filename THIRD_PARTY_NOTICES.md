# Third-party notices

Clash Vergepocket for Android is licensed under **GPL-3.0-only** (see `LICENSE`). It embeds and/or depends on the following third-party components. Versions are pinned in `gradle/libs.versions.toml` and `app/libs/`.

## Embedded proxy core

### libmihomo-android v0.3.23

- Upstream: <https://github.com/oviron/libmihomo-android> (release `v0.3.23`, published 2026-12-24)
- Bundled core version: **mihomo v1.19.36**
- License: **GPL-3.0** (the JNI wrapper and statically linked Mihomo core form a combined work under GPL; Clash Vergepocket for Android is therefore distributed under GPL-3.0 as well)
- Artifact: `v0.3.23/libmihomo-android-v0.3.23.aar`
- SHA-256: `a143c177c5199f601b59a8c5e2dc11072d2d1d53ec1b625f1c43522865ff6294`
- Size: 51,787,754 bytes
- ABI bridge: 4; ABIs included: `arm64-v8a`, `armeabi-v7a`, `x86_64`
- Corresponding source for the prebuilt AAR: upstream tag `v0.3.23` and its Go/C++/Kotlin sources, plus the pinned Mihomo module v1.19.36. No modifications were made to the AAR or native libraries by this project.

### Mihomo (Clash.Meta) v1.19.36

- Upstream: <https://github.com/MetaCubeX/mihomo>
- License: **GPL-3.0**
- The native `libclash.so` embedded in libmihomo-android is built from these sources. Source availability follows the upstream project and release tag. If upstream assets become unavailable, the GPL requires making corresponding source available; this repository records the exact versions and checksum so the same source can be rebuilt.

## Embedded privileged-service stack

### shizuku-embed (community fork of RikkaApps/Shizuku)

- Upstream: <https://github.com/702fbtngus/shizuku-embed>
- Pinned commit: `8f96f3fca576d60e12cdbe63fb65b0da873dd45b` (2026-11-12)
- Original project: <https://github.com/RikkaApps/Shizuku> (Apache-2.0; upstream base `b844bc491f1790c72328e1a8e5b2349f8978f0ea`)
- Nested Shizuku-API: <https://github.com/RikkaApps/Shizuku-API> at `a27f6e4151ba7b39965ca47edb2bf0aeed7102e5`
- License: **Apache-2.0**. The vendored source is under `third_party/shizuku-embed/`; the license and upstream notices (including the Shizuku branding restrictions) are preserved there.
- Included natively compiled starter (`libshizuku.so`) and Android components are built by the host build from the vendored source, not downloaded as a binary.
- Modifications made by this project are documented in `third_party/shizuku-embed/MODIFICATIONS.md`. The significant change allows the host manager UID to act as an API client of its own embedded backend. This is a community fork and has not been independently security-audited by this project; see `SECURITY.md` and `docs/SHIZUKU_NRFR_INTEGRATION.md`.
- Upstream Shizuku's branding terms are retained. Clash Vergepocket for Android does not use `Shizuku` as its app name, does not use the official application id or launcher icons, and does not declare `moe.shizuku.manager.permission.*`; the embedded build uses Clash Vergepocket for Android's own application id and permissions.

### Nrfr-derived carrier configuration code

- Upstream: <https://github.com/lmh-codes/Nrfr> (commit `16f2236b74ce597afcf80c68e7fcaf967c6eb373`, 2026-10-05)
- Original project: <https://github.com/Ackites/Nrfr>
- License: **Apache-2.0**. The license is in `third_party/nrfr/LICENSE`.
- Adapted files and changes are listed in `third_party/nrfr/NOTICE.md`. The Nrfr UI, updater and download/install code are not included; Clash Vergepocket for Android provides its own region-unlock screen.

### Other libraries bundled by shizuku-embed

The embedded-UI artifact also includes or depends on RikkaX AppCompat/Compatibility/Material/Insets/Lifecycle/Preference libraries, Topjohnwu libsu, AndroidX Browser/Fragment/Preference, Bouncy Castle, `org.lsposed.libcxx`, BoringSSL for Android, and `dev.rikka.hidden` compat/stub. Their licenses and notices are retained in the vendored source and Maven artifacts (predominantly Apache-2.0, with Bouncy Castle under its MIT-style license and the Android NDK libc++ under Apache-2.0 with LLVM exceptions). Review `third_party/shizuku-embed/` and the resolved dependency metadata before redistribution.

## Bundled GeoIP / GeoSite data

### MetaCubeX meta-rules-dat

- Upstream: <https://github.com/MetaCubeX/meta-rules-dat>
- Release used: `latest` (published 2027-01-01T03:01:44Z, fetched 2027-01-01)
- License: **GPL-3.0-only**. The full license text is shipped beside the data at `app/src/main/assets/geodata/LICENSE.txt` and in this repository's `LICENSE`.
- Bundled files and SHA-256:
  - `country.mmdb` — 7,671,268 bytes — `939abb7b487be8b3e84cc54fadddb2e794b76b73bc548817cb66e35292cfc2f5`
  - `geoip.dat` — 16,876,236 bytes — `3886f20a9b8bc0f3e0eddac56b400f6d2a8ea1b31a2537d59e9872ae7826070d`
  - `geosite.dat` — 4,410,457 bytes — `5a8c5a5733c9589b94a93373842d430c219e0f7e050cd753c4db7629548bae68`
- Role: first-run and offline GEOIP/GEOSITE support. The app copies these assets into its private Mihomo home directory on first VPN start (or when the bundled revision changes); no modification to the upstream files is made.
- Additional notice is stored in `app/src/main/assets/geodata/NOTICE.txt`.

## Reference project

- **Clash Verge Rev**, version 2.6.1: <https://github.com/clash-verge-rev/clash-verge-rev>, **GPL-3.0-only**.
- Used only for capability/architecture research. No source code, UI assets or logos from Clash Verge Rev were copied into this repository. The app is an independent implementation and is not affiliated with or endorsed by the project or MetaCubeX.

## Runtime libraries

| Component | Version | License | Project |
| --- | --- | --- | --- |
| Kotlin / kotlinx.coroutines / kotlinx.serialization | 2.2.10 / 1.10.2 / 1.8.1 | Apache-2.0 | <https://github.com/JetBrains/kotlin>, <https://github.com/Kotlin/kotlinx.coroutines>, <https://github.com/Kotlin/kotlinx.serialization> |
| AndroidX Core, Activity, Lifecycle, Navigation, DataStore | as pinned | Apache-2.0 | <https://github.com/androidx/androidx> |
| Jetpack Compose (UI, Foundation, Material 3) | BOM 2025.06.01 | Apache-2.0 | <https://github.com/androidx/androidx> |
| Material Components for Android | 1.12.0 | Apache-2.0 | <https://github.com/material-components/material-components-android> |
| OkHttp | 4.12.0 | Apache-2.0 | <https://github.com/square/okhttp> |
| SnakeYAML | 2.4 | Apache-2.0 | <https://bitbucket.org/snakeyaml/snakeyaml> |
| ZXing Android Embedded | 4.3.0 | Apache-2.0 | <https://github.com/journeyapps/zxing-android-embedded> |
| ZXing Core (transitive of ZXing Android Embedded) | 3.4.1 | Apache-2.0 | <https://github.com/zxing/zxing> |
| HiddenApiBypass | 4.3 (host) / bundled by embedded library | Apache-2.0 | <https://github.com/LSPosed/AndroidHiddenApiBypass> |
| Android Gradle Plugin, Gradle Wrapper | 8.12.2 / 8.14.3 | Apache-2.0 / Apache-2.0 | <https://developer.android.com/build>, <https://gradle.org> |
| JUnit | 4.13.2 | Eclipse Public License 1.0 | <https://junit.org/junit4/> |

Development-only tools (JDK, Android SDK tools) are not redistributed in the APK.

## License texts

The full GPL-3.0 text is in `LICENSE`. Apache-2.0, EPL-1.0 and other license texts are available from the respective projects and Maven artifacts. The AAR may carry its own `META-INF` license files; they are not removed from the embedded native code by this project.
