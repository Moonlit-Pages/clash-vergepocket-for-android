# System locale helper

`VergePocketLocale.java` is compiled into the tiny dex shipped as
`app/src/main/assets/system-locale.dex`. `SystemLocaleSync` copies the asset to
`/data/local/tmp/vergepocket-system-locale.dex` and runs it through the
embedded privileged shell using `app_process`:

```text
ANDROID_DATA=/data/local/tmp app_process \
  -Djava.class.path=/data/local/tmp/vergepocket-system-locale.dex \
  /system/bin VergePocketLocale <bcp47-tags>
```

It mirrors `LocaleManager.setSystemLocales()`: read the current
`ActivityManager` Configuration, replace its `LocaleList`, then persist it via
`IActivityManager.updatePersistentConfiguration(Configuration)`. The helper
writes `before=` / `after=` (or `error=` / `cause=`) to
`/data/local/tmp/vergepocket-locale.out` and exits normally so failures are
shown in the app's sync report.

## Rebuild

With JDK 21 and Android SDK Platform 36 / Build-Tools 36 installed:

```powershell
$env:JAVA_HOME = 'C:\tools\jdk21'
$androidJar = 'C:\tools\android-sdk\platforms\android-36\android.jar'
javac -source 11 -target 11 -Xlint:-options -cp $androidJar `
  -d build tools/system-locale/VergePocketLocale.java
d8 --lib $androidJar --output build build/VergePocketLocale.class
Copy-Item build/classes.dex app/src/main/assets/system-locale.dex
```

(`javac`/`d8` may be on PATH or use their full paths under JDK 21 and
Build-Tools 36.0.0.) The helper uses only framework APIs and keeps the dex
small (about 2.7 KB); it needs the shell-writable `ANDROID_DATA` directory
created by `SystemLocaleSync`.
