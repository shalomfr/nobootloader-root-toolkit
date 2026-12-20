# Root Toolkit App

A desktop-first companion application for inspecting Android devices you own or
are authorized to service, collecting read-only build metadata, exporting a
diagnostic report, and matching the device against the repository's documented
tool database through the Finder.

## Project status

**v0.2 — read-only diagnostics.** No rooting or exploit execution is implemented,
and the app does not write to any device. The first milestone from the original
plan (device detection + information collection + report export) is complete in
the desktop app; the Android companion mirrors it with public build data.

## Initial goals

- [x] Detect attached devices through ADB.
- [x] Collect model, manufacturer, Android release, build fingerprint, ABI, SoC,
      security patch, and kernel version.
- [x] Export a versioned JSON diagnostic report.
- [x] Hand the metadata to the Finder with a documented deep link.
- [ ] Identify available boot-related partitions without modifying them.
- [ ] Export a boot image only through an explicitly selected, supported,
      read-only method, with verified metadata and hashes.
- [ ] Match reports against a bundled copy of the tool database (today the
      matching happens in the browser Finder).
- [ ] Require clear user confirmation before any operation that writes to a device.

## Safety and reliability

- Never run an exploit just because a model recommends it.
- Never write to boot, vendor_boot, vbmeta, or other partitions without explicit
  user confirmation and a verified recovery plan.
- Prefer documented, device-owner-authorized procedures and read-only diagnostics.
- Keep tool binaries versioned, checksummed, and accompanied by license and
  provenance information.
- Show compatibility confidence and known risks; do not claim a method works
  without evidence.
- Do not guess: unknown properties stay empty and are reported as unknown.

## Actual layout

```
app/
  README.md
  desktop/                 # Python 3.11+ / PySide6 control center
    main.py                # ADB inspection, JSON report, Finder deep link, CLI
    requirements.txt
    tests/                 # pure unit tests (no ADB, no PySide6)
  android/                 # Java companion for on-device public build info
    settings.gradle.kts
    build.gradle.kts
    app/
      build.gradle.kts
      src/main/AndroidManifest.xml
      src/main/java/org/nobootloader/roottoolkit/MainActivity.java
```

## Quick start (desktop)

```bash
cd app/desktop
python -m venv .venv
# Windows: .venv\Scripts\activate
# Linux/macOS: source .venv/bin/activate
pip install -r requirements.txt
python main.py
```

Headless, for automation or a machine without a GUI:

```bash
python main.py --cli --export report.json
python main.py --cli --finder
python main.py --cli --open-finder --serial <adb-serial>
```

Tests:

```bash
python -m unittest discover -s app/desktop/tests -v
```

## Report schema (v0.2, schema 1)

The JSON report is intentionally explicit about provenance and unknowns:

```json
{
  "schema": 1,
  "tool": { "name": "Root Toolkit", "version": "0.2.0" },
  "read_only": true,
  "serial": "…",
  "collected_at": "…",
  "adb": "adb version …",
  "device": { "manufacturer", "manufacturer_raw", "model", "device", "soc_manufacturer", "chipset", … },
  "android": { "release", "major", "sdk", "security_patch", "build_id", "fingerprint", … },
  "kernel": { "raw", "version", "branch", "rc", "kmi" }
}
```

The Finder link uses `mfr`, `model`, `android`, `kernel`, `chipset` and `spl`
only when the values are known, so the Finder can answer "unknown" honestly
instead of receiving a guessed value.

## Roadmap

1. **Boot partition discovery** — list block devices and sizes read-only
   (`adb shell ls -l /dev/block/by-name`), mapped to documented partition names.
2. **Read-only image export** — only through an explicit method (for example
   `adb exec-out dd` from a user-selected partition), with SHA-256 + size and a
   preview before saving.
3. **Local matching** — load the Finder dataset from a generated JSON export and
   show the same statuses offline; keep the browser Finder as the source of truth.
4. **Android companion parity** — share the same JSON schema and Finder link.
5. **Audit log** — append every action (timestamp, serial, command shape) to a
   local log without secrets, to make support reports reproducible.

## Important

An ordinary Android application cannot silently grant itself root or access
protected partitions. MTK-specific service or diagnostic operations depend on
the exact chipset, firmware, permissions, and vendor interfaces. Support will be
added only for documented, compatible workflows; unverified exploit chains are
not bundled or triggered automatically.
