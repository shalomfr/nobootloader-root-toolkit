# Android companion (Java)

This module is a companion for on-device, user-authorized diagnostics and simple operations that Android exposes to ordinary apps.

## Initial scope

- Display device/build information.
- Explain which diagnostics require ADB or elevated privileges.
- Export a diagnostic report chosen by the user.
- Clearly report unavailable permissions instead of attempting hidden privilege escalation.

## Important

An ordinary Android application cannot silently grant itself root or access protected partitions. MTK-specific service or diagnostic operations depend on the exact chipset, firmware, permissions, and vendor interfaces. We will add support only for documented, compatible workflows and will not bundle or automatically trigger unverified exploit chains.
