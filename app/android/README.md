# Android companion (Java)

A companion for on-device, user-authorized diagnostics and for browsing the
repository's documented tool catalog from the phone itself.

## Scope (v0.8)

- Display device/build information: manufacturer, model, codename, Android,
  SDK, security patch, SoC (API 31+), kernel, ABI, build ID.
- Build a versioned JSON report with public build data only.
- Share that report through the standard Android share sheet.
- Open or copy a Finder deep link for the device.
- Show a bundled catalog of the **14 documented tools**, sorted by how much of
  each workflow can run on the device, with requirements, SU-manager support,
  reboot persistence, and links to the upstream project and this repo's doc.
- Open an installed tool from the catalog by verified package name (currently
  just `com.littlecodesauce.oplusroot` for Oplus Multi Root). The only other
  packages the app can open are the separately disclosed GhostLock fork
  (`com.ghostlock.app`) and the BakaSU KernelSU-family manager
  (`com.resukisu.resukisu`); neither is ever launched automatically.
- Detect an already installed root manager (Magisk, KernelSU, APatch, `su`).
- Run **mtk-su** on compatible MediaTek devices to obtain temporary root, and
  run user-entered commands in that root shell (see below).
- Drive the **unisoc-su** flow on compatible Unisoc devices up to Android 13:
  compatibility checks, EngineerMode/dialer shortcuts, a direct TCP client for
  the EngineerMode reverse shell, and the pinned `unisoc-su.sh` + `cli-pie`
  root client (see below).
- Run read-only **GhostLock (CVE-2026-43499)** triage (kernel range/fixed
  releases, Exynos signal, `CONFIG_FUTEX_PI` when `/proc/config.gz` is
  readable, ABI/root/app status) and open the canonical installed
  GhostLock/LSPrivilege app. An opt-in build additionally bundles a
  checksum-pinned, unverified community Android 11 fork APK and the
  checksum-pinned BakaSU KernelSU-family manager APK, each of which can be
  handed to Android's package installer after explicit warnings and OS
  confirmation. The default build bundles no GhostLock payload and nothing runs
  an exploit automatically; installing the manager alone grants no root (see
  below).
- Clearly report unavailable permissions instead of attempting hidden privilege
  escalation.

## Interface (Hebrew, RTL)

The UI runs right-to-left and all labels and messages are Hebrew; protocol
strings (commands, prompts, and `cli-pie` text) stay in English where required.
All action sections (MTK-SU, Unisoc-SU and GhostLock) share:

- **העתקת פלט (Copy output)** copies that section's output, or reports that
  there is nothing to copy; **ניקוי פלט (Clear output)** empties it.
- **פקודות מהירות (Quick commands)** buttons (`id`, `getprop`, `uname -r`)
  fill the command field without running anything.
- A source/status line states whether `mtk-su` is bundled in this APK or
  downloaded on demand (and whether it is already extracted), and whether
  `unisoc-su.sh` has been downloaded and verified plus the current connection
  mode (not connected / system shell / active root shell).
- Buttons are disabled while an operation is in progress, and an unexpected
  runtime error is shown in the relevant output instead of leaving a button
  stuck.
- **אודות (About)** shows the app version, intended audience, and links to the
  project site, repository, and Finder.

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

## Unisoc-SU (EngineerMode + cmd_services)

The **Root access (Unisoc-SU)** section drives the flow documented in
[`docs/unisoc-su.md`](../../docs/unisoc-su.md) on Unisoc/Spreadtrum devices up
to Android 13. It gives temporary root through the `cmd_services` service
(abstract socket `cmd_skt`) and does not disable SELinux or any other
protection.

The EngineerMode preparation stays manual, because an ordinary app cannot run
it:

1. On newer models, run the upstream `UnisocEngSyshell_Enabler_Script.sh` from
   adb or Shizuku (it also disables OTA apps; review it first).
2. Dial `*#*#83781#*#*` — the app's "Dial EngineerMode code" button opens the
   dialer with the code filled in — or use "Open EngineerMode": it tries the
   explicit main activity `com.sprd.engineermode/.EngineerModeActivity`
   (`MAIN`/`DEFAULT` in EngineerMode's manifest) and falls back to the package's
   launcher intent. With ADB you can also start it directly:
   "Copy am start (ADB)" copies
   `adb shell am start -n com.sprd.engineermode/com.sprd.engineermode.EngineerModeActivity`,
   and
   "Copy am start (shell)" copies the same `am start` line for `adb shell` or
   Shizuku `rish`. The "Adb shell" activity is opened from EngineerMode's own
   UI; its class name differs between builds, so the app does not hard-code it.
   If the device locks EngineerMode, the upstream enabler script sets
   `persist.sys.snd.level.pwd` and `persist.sys.emode.enable` (with adb/Shizuku)
   and then uses three dialer codes, all available as "Dial ..." buttons:
   `*#*#983#*#*` opens EMode Keypad, `*983*673636#` enables EMode there, and
   `*#*#83781#*#*` opens EngineerMode. Apps may prefill the dialer but cannot
   dial secret codes themselves. "Copy emode.enable prop" and "Copy
   snd.level.pwd prop" copy `setprop persist.sys.emode.enable 1` and
   `setprop persist.sys.snd.level.pwd 1` for adb/Shizuku.
3. In EngineerMode's "Adb shell" activity, run the reverse-shell listener.
   "Copy listener cmd" copies `nc -s 127.0.0.1 -p 1234 -L sh -l`; "Copy toybox
   listener" copies the `toybox nc` variant, and "Copy setprop cmd" copies
   `setprop persist.sys.cmdservice.enable enable` for the timing step described
   in `docs/unisoc-su.md`.

After that the in-app controls take over:

- **Check compatibility** reports the Android version (must be 13 or older),
  whether `com.sprd.engineermode` and the `com.sammy.systools` helper (which
  carries `cli-pie`) are installed, the hardware strings, `init.svc.cmd_services`
  and any existing root manager, then probes `127.0.0.1:1234` and requires
  `id -Z` to show the `u:r:sprd_engineermode_app` SELinux domain.
- **Connect shell** opens the TCP connection directly from Java; no terminal app
  or `nc` binary is needed on the app side. **Run command** executes one command
  in that system shell.
- **Enter root shell (unisoc-su.sh)** downloads the upstream script from a
  pinned commit, verifies its SHA-256, writes it to `/sdcard/unisoc-su.sh`
  through the system shell and runs it. The script puts the `com.sammy.systools`
  library directory on `PATH` and starts `cli-pie`, the `cmd_skt` client. The
  app then sends each command line to `cli-pie` (one line of at most 255 bytes,
  the `fgets` limit) and shows the `Server response:` block. **Exit root shell**
  sends `exit` and returns to the system shell.

The script is GPL-3.0 and, like the mtk-su archive, is **never committed**. It
is pinned to commit `d862639979134b76a93248afe98f301a4b61e1d4`:

```
https://raw.githubusercontent.com/Skorpion96/unisoc-su/d862639979134b76a93248afe98f301a4b61e1d4/unisoc-su%20shell%20scripts/unisoc-su.sh
SHA-256 f0085dd58feec1cbf05a7be7ce924afbee757fe6bbe00967bacd2499377323d7
```

A checksum mismatch stops before anything is run.

Limits worth knowing:

- Android 14+ removed the `sharedUserId` from EngineerMode, so SELinux denies
  executing `cli-pie`; the app reports this and does not try.
- SELinux stays enforcing, so root commands are limited to what the
  `cmd_services` context allows. On newer devices the service switches off when
  no client is connected, so the EngineerMode timing step still applies.
- Root is temporary: it is gone when the connection/process ends or the device
  reboots. Nothing is installed as an SU manager and no partition is written.
- The app does not bundle `com.sammy.systools`; install the upstream helper
  from the Skorpion96/unisoc-su repository yourself.

## GhostLock (CVE-2026-43499)

The **GhostLock (CVE-2026-43499)** section is a read-only triage and hand-off
screen, not a universal exploit runner. GhostLock is a futex-PI
use-after-free in `kernel/locking/rtmutex.c` (`remove_waiter`) with documented
vulnerable range Linux 2.6.39–7.1 when `CONFIG_FUTEX_PI=y`. Every port needs
offsets from the exact build (`boot.img`/kernel); a wrong port can cause a
kernel panic or bootloop. Ports are probabilistic and the result is
temporary root that disappears on reboot.

**Requires ADB (USB or wireless debugging).** There is no one-tap root here:
this screen never runs the exploit, and the exploit's `su` is installed into
`adbd`'s mount namespace, so without `adbd` there is no daemon to reach. The
temporary root is lost on reboot and is not available to other apps. Wireless
debugging plus an on-device ADB client can replace the PC cable, but the port
and offsets still have to match the exact build.

**בדיקת התאמה מלאה (Full compatibility check)** runs on a background thread and
reports:

- model, Android release/SDK, full kernel string (`uname -r`/`os.version`),
  kernel branch and ABI;
- kernel status using the same rule as `docs/finder-engine.js`: patched at
  `6.1.175`, `6.6.140`, `6.12.86`, `6.18.27`, `7.0.4`; below those fixes it is
  "likely" only when `CONFIG_FUTEX_PI=y`; branches without a documented fix
  stay "unknown" (possibly vulnerable, port required); kernels older than
  2.6.39 are out of range;
- best-effort Exynos evidence from `Build.SOC_*` (API 31+), hardware/board
  names, `ro.board.platform`, `ro.hardware`, `ro.soc.*` and `/proc/cpuinfo`;
  no signal is not proof of another SoC;
- `CONFIG_FUTEX_PI` read directly from `/proc/config.gz` when the kernel
  exposes it and SELinux allows the read. Missing/unreadable config is
  reported as unknown (`/proc/config.gz` absent, blocked or without the
  option);
- `/dev/ashmem` presence (informational only), an existing root manager,
  whether the canonical `org.lsposed.lsprivilege` app, the fork
  `com.ghostlock.app` and the BakaSU manager `com.resukisu.resukisu` are
  installed, and whether this build contains the fork or BakaSU APK asset.
  When BakaSU is installed the output notes that the manager alone grants no
  root.

The check never proves device support. The output explicitly says when the
exact port is missing and that a payload from another device must not be used.

Other controls:

- **פתיחת GhostLock App** opens the canonical upstream package
  `org.lsposed.lsprivilege` (LSPrivilege, formerly YuKongA/ghostlock-app) only
  when it is already installed. If it is not installed, a dialog explains the
  requirement and offers **דף ההורדות** (the upstream releases page). The
  package is declared in the manifest's `<queries>` block so the lookup works
  on Android 11+.
- **התקנת פורק Android 11** appears in the same section. When the opt-in build
  contains the fork APK it checks Android 11+ (API 30+, the fork's `minSdk`)
  and first shows the warning dialog. After **המשך להתקנה** it checks the
  "install unknown apps" permission on API 26+; if the permission is missing it
  explains why and opens `ACTION_MANAGE_UNKNOWN_APP_SOURCES` for this app. When
  the user returns with the permission granted, it continues automatically to
  stage the APK into a `PackageInstaller.Session` on a background thread and
  commits it with an explicit mutable `PendingIntent` on API 31+ to the
  non-exported `ApkInstallReceiver`. That receiver opens the package
  installer's confirmation intent (`STATUS_PENDING_USER_ACTION`), and records
  the final success/cancellation/failure in preferences for the activity to
  show in `onResume`. The app never installs silently, never starts the fork
  after installation, and never runs the exploit itself. The warning names the
  fork source, pinned commit, package, checksum, license, arm64-only/minSdk 30
  constraints, Shizuku / KernelSU-family dependencies, unverified status,
  missing Exynos/Android 11 profile and kernel-panic/bootloop risk. In a build
  without the asset, the button explains that and links to the fork release and
  repo.
- **פתיחת פורק Android 11** opens `com.ghostlock.app` only when it is already
  installed. Otherwise it explains that the fork is unverified and offers to
  install the bundled APK (or open the release page when it is not bundled).
  This package is also in the manifest's `<queries>` block.
- **התקנת BakaSU** installs the opt-in bundled BakaSU manager APK
  (`com.resukisu.resukisu`, `arm64-v8a`, `minSdk 26`/Android 8.0+). If the
  build does not contain the asset, the button says so and offers the BakaSU
  release page and repository. Otherwise it checks the Android version, shows
  a warning naming the source, release/commit, package, SHA-256, license,
  signature, KMI limits and the fact that the manager provides `ksud` but grants
  no root, and after **המשך להתקנה** uses the same unknown-sources permission
  retry and `PackageInstaller` hand-off as the fork (no silent install, no
  automatic launch). **פתיחת BakaSU** opens `com.resukisu.resukisu` only when it
  is already installed; otherwise it explains the manager's role and offers to
  install the bundled APK or open the release page. The package is declared in
  the manifest's `<queries>` block.
- **בחירת מודול kernelsu.ko חיצוני** allows selecting a custom-compiled
  KernelSU module from the device's storage and copies it to
  `/sdcard/kernelsu.ko`. This is the recommended path for Android 11/pre-GKI
  devices where bundled KMIs do not match. Triage reports when a module is
  staged, and **העתקת פקודות ADB** includes the `insmod` lines. Selecting a
  mismatched module causes an immediate kernel panic.
- **מדריך הרצה** shows the steps and limits in-app. **העתקת פקודות ADB** copies
  read-only diagnostics:
  `uname -r`, `getprop ro.build.version.security_patch`,
  `getprop ro.product.device`, `getprop ro.board.platform`,
  `getprop ro.hardware`, `zcat /proc/config.gz | grep CONFIG_FUTEX_PI` and
  `ls -l /dev/ashmem`.
- **חיפוש פורט ב-Finder** opens the Finder with this device's known build
  fields; **דף ההורדות** opens upstream releases.
- Output is shown in a selectable monospace area with the shared copy/clear
  buttons, and the relevant buttons are disabled while triage or APK staging
  runs.

### Opt-in bundled fork and BakaSU manager APKs

The default debug APK and the `-PbundleMtkSu=true` offline APK contain **no
GhostLock APK, BakaSU APK or other GhostLock payload**. A separate opt-in build
fetches and stages the community fork and/or the BakaSU manager:

```bash
gradle assembleDebug -PbundleGhostLockFork=true
gradle assembleDebug -PbundleKernelSuManager=true
gradle assembleDebug -PbundleGhostLockFork=true -PbundleKernelSuManager=true
```

The Gradle task `fetchGhostLockFork` downloads the pinned fork release, verifies
its SHA-256, and writes it to the generated asset directory (never to
`src/main`, never to git). `fetchKernelSuManager` does the same for the pinned
BakaSU release as asset `kernelsu-manager.apk`. CI builds the combined variant
as `root-toolkit-companion-debug-ghostlock-fork` and re-checks both asset
hashes inside the APK.

| Field | Value |
|---|---|
| Source | `https://github.com/markyogi585-bot/ghostlock-app` (Apache-2.0) |
| Release / commit | `v1.2-android11` / `9da68bb938af158d8b3f1a67ba7b3445267e748d` |
| Asset | `GhostLock-release.apk` (staged as asset `ghostlock-fork.apk`) |
| SHA-256 | `a7659bcfda4a88bcefe59330f42aa8cd5b28e3ebcb0154d82a1cd928a7d0e88e` |
| Package / version | `com.ghostlock.app` / versionName `1.2`, versionCode `1` |
| APK metadata | `minSdk = 30` (Android 11+), `targetSdk = 37`, `arm64-v8a` only |
| Signature | v3-only, self-signed (`CN=GhostLock`); not our signature |

#### BakaSU (KernelSU-family manager)

| Field | Value |
|---|---|
| Source | `https://github.com/Baka-SU/BakaSU` (GPL-3.0; formerly ReSukiSU) |
| Release / commit | `v1.0.0` (published 2026-12-19) / `5a0e8dd6cbfe62690d8060a3c3e98d35fe686eac` |
| Asset | `BakaSU_v1.0.0_35341-arm64-v8a-release.apk` (staged as asset `kernelsu-manager.apk`) |
| SHA-256 | `5c6bcda2f965bdefbdbb80ed4e9ebe0999c8619985beef4aee1c37bc4932a8da` |
| Package / version | `com.resukisu.resukisu` / versionName `v1.0.0`, versionCode `35341` |
| APK metadata | `minSdk = 26` (Android 8.0+), `targetSdk = 37`, `arm64-v8a` only, `extractNativeLibs=true` |
| Signature | v2, certificate `CN=ReSukiSU`; not our signature |

Why BakaSU: the official KernelSU manager (`tiann/KernelSU` release `v3.3.2`,
package `me.weishu.kernelsu`) declares `minSdk = 31` (Android 12+) and therefore
cannot be installed on Android 11. BakaSU `v1.0.0` publishes an `arm64-v8a` APK
with `minSdk = 26`, and its package is one the community GhostLock fork already
looks for: `prepareKsud` checks `com.resukisu.resukisu` and copies its
`libksud.so` to `ksud`, and the fork root script also searches `/data/app` for
`com.resukisu.resukisu*/lib/arm64/libksud.so` before running
`ksud late-load --kmi "$KMI" --allow-shell`. The fork still needs its own
successful exploit and a matching profile/KMI.

BakaSU is a manager app only: התקנת BakaSU לבדה אינה מעניקה root. Installing it
does **not** grant root, does not install a driver or `kernelsu.ko`, and does
not load KernelSU by itself. Its upstream manifest also requests broad
permissions beyond handing `ksud` to the fork: `INTERNET`,
`ACCESS_NETWORK_STATE`, `REQUEST_INSTALL_PACKAGES`, `RECEIVE_BOOT_COMPLETED`,
notifications, location (capped at API 32), Bluetooth/nearby Wi-Fi
(`NEARBY_WIFI_DEVICES`, `BLUETOOTH_CONNECT`), and companion background-service
permissions. Those belong to BakaSU's APK, not to this companion. Strings
inside its `libksud.so` reference late-load KMIs `android12-5.10`,
`android13-5.10`, `android13-5.15`, `android14-5.15`, `android14-6.1`,
`android15-6.6`, `android16-6.12` and `android17-6.18`; no `android11-5.4`
KMI or 4.14/4.19 KMI was found. The fork's built-in profiles cover kernels
5.15, 6.1, 6.6 and 6.12 (Android 13–16) with no Exynos, Samsung/Galaxy or
Android 11 profile. Bundling BakaSU therefore does not make the fork work on
an Android 11 Exynos tablet.

Limits worth knowing:

- **Android 11**: the official LSPrivilege app declares `minSdk = 31`
  (Android 12+), so it cannot be installed on Android 11. The catalog/docs here
  contain **no verified Exynos port for Android 11 or Galaxy tablets**; a
  matching build-specific port/profile must be found or built before running
  anything.
- **The fork is unverified.** It is a community repository created in October
  2026 with a single commit and its release has no project review here. Its
  `SUPPORTED_DEVICES.md` has no Exynos, Samsung/Galaxy, SM-, or Android 11
  entry; its built-in profiles cover kernels 5.15, 6.1, 6.6, and 6.12 and
  Android 13–16. Its manifest requests the Shizuku
  `moe.shizuku.manager.permission.API_V23` permission and queries several
  KernelSU-family packages. A mismatched profile can cause a kernel panic or
  bootloop. Installing it is a user choice made after the warning dialog; it
  does not make the fork compatible with a Galaxy tablet.
- **No silent install is possible.** An ordinary Android app cannot install an
  APK without user confirmation unless it is Device Owner or has root. The
  manifest's `REQUEST_INSTALL_PACKAGES` permission only allows this app to ask
  Android to show its installer; Android still requires the unknown-sources
  grant and the system confirmation screen. The app does not use root or
  Device Owner to bypass that screen.
- **Nothing runs automatically.** The APK is stored as a non-compressed asset
  and copied only into a `PackageInstaller` session when the user confirms the
  dialog. This app never extracts it as executable code, never loads it into
  its process and never invokes GhostLock; opening the installed fork is a
  separate button press. The upstream NebuSec build/ADB path stays a documented
  manual workflow in
  [`docs/cve-2026-43499-ghostlock.md`](../../docs/cve-2026-43499-ghostlock.md).
- Installing or updating the fork requires its own self-signed certificate to
  match any existing `com.ghostlock.app` install; a signature conflict is
  reported as an installation failure. The same applies to BakaSU
  (`com.resukisu.resukisu`, signed by `CN=ReSukiSU`).
- Newer Samsung devices need a port matched to their own build; existing
  community ports (e.g. Galaxy A17, A55, S26, Z Fold6) do not transfer between
  kernels/builds.
- The triage runs read-only and never requests root by itself.

## Tool catalog

`app/src/main/assets/tools.json` (schema 1) is descriptive metadata only: it
contains no exploit code, APK, binary, or kernel module. Each entry records:

| Field | Meaning |
|---|---|
| `mode` | `apk`, `shizuku`, `mixed`, `terminal`, or `pc` |
| `channel` | How the tool is run: `app` (no ADB/shell needed), `adb` (requires ADB or Shizuku shell), `bootloader` (requires an unlocked bootloader), or `none` (research/PoC only, not a root path). `channel` is about access, not compatibility: `app` does not mean the device is vulnerable |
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
gradle assembleDebug                                    # default: no GhostLock/BakaSU APK
gradle assembleDebug -PbundleMtkSu=true                 # offline APK with bundled mtk-su
gradle assembleDebug -PbundleGhostLockFork=true         # opt-in unverified GhostLock fork APK
gradle assembleDebug -PbundleKernelSuManager=true       # opt-in BakaSU manager APK
gradle assembleDebug -PbundleGhostLockFork=true -PbundleKernelSuManager=true  # both
```

Each opt-in Gradle task downloads its pinned artifact, verifies its SHA-256,
and stages it only in `build/generated/`; build artifacts and `.apk` files stay
untracked. If you use Android Studio with a newer AGP, update the version in
`build.gradle.kts`; the module has no third-party dependencies.

## Older Android releases (API 17+)

The module runs from **Android 4.2 (API 17)**. Framework fields that appeared
later are guarded and fall back to an explicit `unknown` instead of crashing:

- `Build.VERSION.SECURITY_PATCH` (API 23) — older releases report `unknown`.
- `Build.SUPPORTED_ABIS` (API 21) — older releases use the legacy
  `Build.CPU_ABI`.
- `Build.SOC_MANUFACTURER` / `Build.SOC_MODEL` (API 31) — omitted below
  Android 12.
- `PackageInstaller.Session` (API 21), `canRequestPackageInstalls` /
  `REQUEST_INSTALL_PACKAGES` (API 26) and `PendingIntent.FLAG_MUTABLE` (API 31)
  are guarded; the fork install path is only offered on API 30+ because the
  fork APK declares `minSdk = 30`, and the BakaSU install path is only offered
  on API 26+ because BakaSU declares `minSdk = 26`. Older devices still get
  read-only triage.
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

An ordinary Android application cannot grant itself root unless a matching flaw
or exposed privileged interface is present. The diagnostics report never
requests root. The MTK-SU and Unisoc-SU sections request it only when you press
their buttons: mtk-su runs on MediaTek hardware it recognises (Android 9 or
older), and the Unisoc-SU section only talks to a reverse shell you started
yourself in EngineerMode (Android 13 or older). Root lasts until the process or
connection ends and disappears on reboot. The GhostLock section never obtains
root itself: it inspects build/kernel facts, opens an already installed
canonical upstream app, and in the opt-in build may hand the bundled community
fork APK and/or BakaSU manager APK to Android's package installer after the
user accepts the warning and the system confirmation screen. Installing BakaSU
grants no root by itself. Other documented workflows (the Qualcomm/Mali
drivers, PC-assisted chains) remain catalog entries only.

A catalog entry is not proof of compatibility. Always confirm the exact build
(`uname -r`, model, SPL) in the Finder and the upstream README before running
anything, and only on hardware you own.
