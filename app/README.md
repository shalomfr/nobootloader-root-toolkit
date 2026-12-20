# Root Toolkit App

A desktop-first companion application for inspecting Android devices, collecting boot images from devices the user owns or is authorized to service, and matching documented recovery/root methods to verified device metadata.

## Project status

Early scaffold. No rooting or exploit execution is implemented yet.

## Initial goals

- Detect an attached Android device through ADB.
- Collect model, manufacturer, Android release, build fingerprint, ABI, and kernel information.
- Identify available boot-related partitions without modifying them.
- Export a boot image only through an explicitly selected, supported, read-only method.
- Verify image metadata and record hashes.
- Match device/build information against the repository's documented tool database.
- Require clear user confirmation before any operation that writes to a device.

## Safety and reliability

- Never run an exploit just because a model recommends it.
- Never write to boot, vendor_boot, vbmeta, or other partitions without an explicit user confirmation and a verified recovery plan.
- Prefer documented, device-owner-authorized procedures and read-only diagnostics.
- Keep tool binaries versioned, checksummed, and accompanied by license and provenance information.
- Show compatibility confidence and known risks; do not claim a method works without evidence.

## Planned layout

```
app/
  README.md
  docs/          # architecture and supported workflows
  src/           # application source (to be selected)
  tools/         # verified helper binaries and manifests
  database/      # device and method metadata
  tests/
```

## First milestone

Build the device-detection and information-collection layer. The first release should inspect and export diagnostic reports only; it should not attempt root or modify device partitions.
