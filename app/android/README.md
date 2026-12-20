# Android companion (Java)

A companion for on-device, user-authorized diagnostics and simple operations
that Android exposes to ordinary apps.

## Scope (v0.2)

- Display device/build information: manufacturer, model, codename, Android,
  SDK, security patch, SoC (API 31+), kernel, ABI, build ID.
- Build a versioned JSON report with public build data only.
- Share that report through the standard Android share sheet.
- Open or copy a Finder deep link for the device.
- Clearly report unavailable permissions instead of attempting hidden privilege
  escalation.

## Build

The module now includes a minimal Gradle scaffold (AGP 8.7.3, compileSdk 35,
minSdk 24, Java 17). It needs **JDK 17** and a Gradle installation — no wrapper
is committed:

```bash
cd app/android
gradle assembleDebug      # or open the folder in Android Studio
```

If your Android Studio ships a newer AGP, update the version in
`build.gradle.kts`; the module has no third-party dependencies.

## Report

The companion builds a schema-1 JSON report with `read_only: true` and
`source: "android-companion"`, using public `Build` fields only. On Android 11+
the SoC fields come from `Build.SOC_MANUFACTURER` / `Build.SOC_MODEL`; on older
releases they are omitted instead of guessed. Unknown chipset values are left
empty so the Finder shows "unknown".

## Important

An ordinary Android application cannot silently grant itself root or access
protected partitions. MTK-specific service or diagnostic operations depend on
the exact chipset, firmware, permissions, and vendor interfaces. Support will be
added only for documented, compatible workflows; unverified exploit chains are
not bundled or triggered automatically.
