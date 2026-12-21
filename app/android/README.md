# Android companion (Java)

A companion for on-device, user-authorized diagnostics and for browsing the
repository's documented tool catalog from the phone itself.

## Scope (v0.4)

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
- Detect an already installed root manager (Magisk, KernelSU, APatch, `su`).
- Run **mtk-su** on compatible MediaTek devices to obtain temporary root, and
  run user-entered commands in that root shell (see below).
- Clearly report unavailable permissions instead of attempting hidden privilege
  escalation.

## MTK-SU temporary root

The **Root access (MTK-SU)** section runs the exploit documented in
[`docs/mtk-su.md`](../../docs/mtk-su.md) on MediaTek devices running Android 9
or older. It provides temporary root: the shell runs as uid 0 until the process
ends, and everything is lost on reboot. No SU manager is installed and no
partition is modified.

Two build modes are supported:

| Build | Behaviour |
|---|---|
| default | Fetches `mtk-su_r20.zip` on first use, verifies its SHA-256, then runs it. Needs network access once. |
| `-PbundleMtkSu=true` | Stages the checksum-verified binary as an asset, so the APK works on offline devices. |

The archive is pinned in `MtkSuProvider.java` and in the Gradle task:

```
https://raw.githubusercontent.com/pikpikcu/mtk-su/master/mtk-su_r20.zip
SHA-256 35074de50087b7f34dffb1252bd271eee5b59401933e757855bc89e473505b37
```

A mismatch aborts the operation before anything is executed. The binaries are
**never committed to the repository**: the upstream project declares no license,
and antivirus engines classify them as `Exploit:Linux/Mtksu!MTB`, so a
committed copy would be quarantined and every clone would be flagged. Only the
opt-in build produces an APK that contains them.

Limits worth knowing before pressing the button:

- MediaTek only, and only kernels that still carry the 2019 flaw. Most devices
  patched after 2019 are immune, and the app reports that instead of trying.
- Android 10+ refuses to execute binaries written to app storage, so the runner
  reports this and stops; the same build on Android 9 still works.
- `dm-verity` is usually active on Android 6+, so remounting `/system` fails and
  forcing it can leave the device unusable.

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
gradle assembleDebug                      # or open the folder in Android Studio
gradle assembleDebug -PbundleMtkSu=true   # offline APK with bundled mtk-su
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

An ordinary Android application cannot grant itself root unless a matching
kernel flaw is present. The diagnostics report never requests root; the MTK-SU
section asks for it only when you press its button, and only on MediaTek
hardware it recognises. Root lasts until the process exits and disappears on
reboot. The app can only target `mtk-su`; all other documented workflows
(`unisoc-su`, the Qualcomm/Mali drivers, PC-assisted chains) remain catalog
entries only.

A catalog entry is not proof of compatibility. Always confirm the exact build
(`uname -r`, model, SPL) in the Finder and the upstream README before running
anything, and only on hardware you own.
