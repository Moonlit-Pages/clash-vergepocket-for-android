# Third-party notices

VergePocket is licensed under **GPL-3.0-only** (see `LICENSE`). It embeds and/or depends on the following third-party components. Versions are pinned in `gradle/libs.versions.toml` and `app/libs/`.

## Embedded proxy core

### libmihomo-android v0.3.23

- Upstream: <https://github.com/oviron/libmihomo-android> (release `v0.3.23`, published 2026-12-24)
- Bundled core version: **mihomo v1.19.36**
- License: **GPL-3.0** (the JNI wrapper and statically linked Mihomo core form a combined work under GPL; VergePocket is therefore distributed under GPL-3.0 as well)
- Artifact: `v0.3.23/libmihomo-android-v0.3.23.aar`
- SHA-256: `a143c177c5199f601b59a8c5e2dc11072d2d1d53ec1b625f1c43522865ff6294`
- Size: 51,787,754 bytes
- ABI bridge: 4; ABIs included: `arm64-v8a`, `armeabi-v7a`, `x86_64`
- Corresponding source for the prebuilt AAR: upstream tag `v0.3.23` and its Go/C++/Kotlin sources, plus the pinned Mihomo module v1.19.36. No modifications were made to the AAR or native libraries by this project.

### Mihomo (Clash.Meta) v1.19.36

- Upstream: <https://github.com/MetaCubeX/mihomo>
- License: **GPL-3.0**
- The native `libclash.so` embedded in libmihomo-android is built from these sources. Source availability follows the upstream project and release tag. If upstream assets become unavailable, the GPL requires making corresponding source available; this repository records the exact versions and checksum so the same source can be rebuilt.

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
| Android Gradle Plugin, Gradle Wrapper | 8.12.2 / 8.14.3 | Apache-2.0 / Apache-2.0 | <https://developer.android.com/build>, <https://gradle.org> |
| JUnit | 4.13.2 | Eclipse Public License 1.0 | <https://junit.org/junit4/> |

Development-only tools (JDK, Android SDK tools) are not redistributed in the APK.

## License texts

The full GPL-3.0 text is in `LICENSE`. Apache-2.0, EPL-1.0 and other license texts are available from the respective projects and Maven artifacts. The AAR may carry its own `META-INF` license files; they are not removed from the embedded native code by this project.
