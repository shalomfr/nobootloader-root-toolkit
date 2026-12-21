# Android companion (Java)

A companion for on-device, user-authorized diagnostics and for browsing the
repository's documented tool catalog from the phone itself.

## Scope (v0.3)

- Display device/build information: manufacturer, model, codename, Android,
  SDK, security patch, SoC (API 31+), kernel, ABI, build ID.
- Build a versioned JSON report with public build data only.
- Share that report through the standard Android share sheet.
- Open or copy a Finder deep link for the device.
- Show a bundled catalog of the **14 documented tools**, sorted by how much of
  each workflow can run on the device, with requirements, SU-manager support,
  reboot persistence, and links to the upstream project and this repo's doc.
- Open an installed tool by verified package name only (currently just
  `com.littlecodesauce.oplusroot` for Oplus Multi Root); the app never installs
  or launches anything by an unverified name.
- Clearly report unavailable permissions instead of attempting hidden privilege
  escalation.

## Tool catalog

`app/src/main/assets/tools.json` (schema 1) is descriptive metadata only: it
contains no exploit code, APK, binary, or kernel module. Each entry records:

| Field | Meaning |
|---|---|
| `mode` | `apk`, `shizuku`, `mixed`, `terminal`, or `pc` |
| `on_device` | `yes` (documented on-device path), `partial` (on-device port/app exists but the official chain is ADB), `no` (PC-assisted) |
| `requires` | Documented prerequisites, one string per item |
| `manager` | Supported SU managers, or "none" when the tool does not load one |
| `persistence` | `temp`, `persistent`, or `unknown` — never inferred |
| `package` | Only present when a package name is documented upstream |
| `doc` / `docs` | Local doc filename and full URL in this repository |
| `repo` | Verified upstream repository |

Current split: **7 fully on-device · 5 partial · 2 PC-assisted = 14 documented
tools**. Unknowns stay explicit (`unknown`, or a requirement that names what
must be checked) rather than being filled with guesses.

## Build

The module includes a minimal Gradle scaffold (AGP 8.7.3, compileSdk 35,
minSdk 17, targetSdk 35, Java 17). It needs **JDK 17** and a Gradle
installation — no wrapper is committed:

```bash
cd app/android
gradle assembleDebug      # or open the folder in Android Studio
```

If your Android Studio ships a newer AGP, update the version in
`build.gradle.kts`; the module has no third-party dependencies.

## Older Android releases (API 17+)

The module runs from **Android 4.2 (API 17)**. Framework fields that appeared
later are guarded and fall back to an explicit `unknown` instead of crashing:

- `Build.VERSION.SECURITY_PATCH` (API 23) — older releases report `unknown`.
- `Build.SUPPORTED_ABIS` (API 21) — older releases use the legacy
  `Build.CPU_ABI`.
- `Build.SOC_MANUFACTURER` / `Build.SOC_MODEL` (API 31) — omitted below
  Android 12.
- The manifest uses `Theme.DeviceDefault.Light.NoActionBar` (API 14), because
  `Theme.Material.*` requires API 21; the catalog uses `"UTF-8"` instead of
  `StandardCharsets` (API 19), and sorting avoids `Integer.compare` (API 19).

Java 8 language features (lambdas, try-with-resources) are desugared by the
build, so they do not raise the floor. No AndroidX or third-party libraries are
used, which is what allows the low `minSdk`.

## Report

The companion builds a schema-1 JSON report with `read_only: true` and
`source: "android-companion"`, using public `Build` fields only. On Android 11+
the SoC fields come from `Build.SOC_MANUFACTURER` / `Build.SOC_MODEL`; on older
releases they are omitted instead of guessed. Unknown chipset values are left
empty so the Finder shows "unknown".

The catalog is intentionally **not** part of that report: it is static metadata,
not a measurement of the device.

## Important

An ordinary Android application cannot silently grant itself root or access
protected partitions. MTK-specific service or diagnostic operations depend on
the exact chipset, firmware, permissions, and vendor interfaces. Support will be
added only for documented, compatible workflows; unverified exploit chains are
not bundled or triggered automatically.

A catalog entry is not proof of compatibility. Always confirm the exact build
(`uname -r`, model, SPL) in the Finder and the upstream README before running
anything, and only on hardware you own.
