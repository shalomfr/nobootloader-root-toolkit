# Android companion (Java)

A companion for on-device, user-authorized diagnostics and for browsing the
repository's documented tool catalog from the phone itself.

## Scope (v0.6)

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
- Drive the **unisoc-su** flow on compatible Unisoc devices up to Android 13:
  compatibility checks, EngineerMode/dialer shortcuts, a direct TCP client for
  the EngineerMode reverse shell, and the pinned `unisoc-su.sh` + `cli-pie`
  root client (see below).
- Run read-only **GhostLock (CVE-2026-43499)** triage (kernel range/fixed
  releases, Exynos signal, `CONFIG_FUTEX_PI` when `/proc/config.gz` is
  readable, ABI/root/upstream-app status) and open the canonical installed
  GhostLock/LSPrivilege app. It does not bundle, download, or run an exploit
  payload (see below).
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
- `/dev/ashmem` presence (informational only), an existing root manager, and
  whether the canonical app package is installed.

The check never proves device support. The output explicitly says when the
exact port is missing and that a payload from another device must not be used.

Other controls:

- **פתיחת GhostLock App** opens the canonical upstream package
  `org.lsposed.lsprivilege` (LSPrivilege, formerly YuKongA/ghostlock-app) only
  when it is already installed. If it is not installed, a dialog explains the
  requirement and offers **דף ההורדות** (the upstream releases page). The
  package is declared in the manifest's `<queries>` block so the lookup works
  on Android 11+. No other package name is launched.
- **מדריך הרצה** shows the steps and limits in-app. **העתקת פקודות ADB** copies
  read-only diagnostics:
  `uname -r`, `getprop ro.build.version.security_patch`,
  `getprop ro.product.device`, `getprop ro.board.platform`,
  `getprop ro.hardware`, `zcat /proc/config.gz | grep CONFIG_FUTEX_PI` and
  `ls -l /dev/ashmem`.
- **חיפוש פורט ב-Finder** opens the Finder with this device's known build
  fields; **דף ההורדות** opens upstream releases.
- Output is shown in a selectable monospace area with the shared copy/clear
  buttons, and the relevant buttons are disabled while the check runs.

Limits worth knowing:

- **Android 11**: the official LSPrivilege app declares `minSdk = 31`
  (Android 12+), so it cannot be installed on Android 11. The catalog/docs here
  contain **no verified Exynos port for Android 11 or Galaxy tablets**; a
  matching build-specific port/profile must be found or built before running
  anything. Community forks are not treated as verified and are not launched.
- **No exploit payload is bundled or downloaded.** The section adds no `.so`,
  ELF, APK, shell script or download URL for a GhostLock payload; its only
  source/status line states that triage is read-only and the upstream app is
  optional. The upstream NebuSec build/ADB path stays a documented manual
  workflow in [`docs/cve-2026-43499-ghostlock.md`](../../docs/cve-2026-43499-ghostlock.md).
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

An ordinary Android application cannot grant itself root unless a matching flaw
or exposed privileged interface is present. The diagnostics report never
requests root. The MTK-SU and Unisoc-SU sections request it only when you press
their buttons: mtk-su runs on MediaTek hardware it recognises (Android 9 or
older), and the Unisoc-SU section only talks to a reverse shell you started
yourself in EngineerMode (Android 13 or older). Root lasts until the process or
connection ends and disappears on reboot. The GhostLock section never obtains
root itself: it only inspects build/kernel facts and opens an already installed
canonical upstream app. Other documented workflows (the Qualcomm/Mali drivers,
PC-assisted chains) remain catalog entries only.

A catalog entry is not proof of compatibility. Always confirm the exact build
(`uname -r`, model, SPL) in the Finder and the upstream README before running
anything, and only on hardware you own.
