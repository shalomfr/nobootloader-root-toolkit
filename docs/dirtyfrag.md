# DirtyFrag / DFRoot — CVE-2026-43284

| שדה | ערך |
|---|---|
| **אפליקציה (Samsung-first)** | https://github.com/mitschud/DirtyFrag |
| **מחקר / upstream** | https://github.com/diabl0w/DFRoot · https://github.com/V4bel/dirtyfrag |
| **CVE** | CVE-2026-43284 (DirtyFrag) |
| **סוג** | page-cache write דרך XFRM/ESP (AES-CBC) → shellcode ב-`libc++.so` → טעינת LKM |
| **קטגוריה** | אקספלויט קרנל / page-cache write |
| **שורד reboot?** | **לא** — root זמני. reboot מנקה את ה-page cache, המודול ו-`su` |
| **דורש Shizuku / מחשב?** | לא עבור DirtyFrag; חלק מהכלים במשפחה דורשים ADB |

> ⚠️ **למחקר ובדיקה על מכשירים בבעלותך בלבד.** הטעינה של מודול קרנל לא חתום ושחרור SELinux עלולים לגרום ל-panic, ל-bootloop או לאובדן נתונים. גבה לפני כל ניסיון.

## מה זה

DirtyFrag הוא אקספלויט page-cache write בקרנל אנדרואיד. הקרנל מפענח חבילות AES-CBC ESP ישירות ל-page cache של קבצים שפתוחים ל-`splice()`. על ידי בחירת `IV` מתאימה:

```
IV = AES_ECB_DEC(key, current_content) XOR desired_content
```

אפשר לדרוס כל בלוק מיושר ל-16 בייטים בקובץ ממופה (shared library) **בלי הרשאת כתיבה ובלי copy-on-write**. האקספלויט משתמש בפרימיטיב הזה כדי להזריק shellcode ל-`libc++.so` ב-page cache; הקריאה הבאה של פונקציה מה-hook מתבצעת בהקשר privileged וטוענת מודול קרנל דרך `insmod`.

### שרשרת הניצול (לפי DFRoot / DirtyFrag)

1. **IpSec transform** — האפליקציה מקצה `UdpEncapsulationSocket` + SPI ובונה transform של AES-CBC/HMAC-SHA256 ESP דרך `IpSecManager`.
2. **`splicehelper` → `crash_dump64`** — דריסת `crash_dump64` כדי לעבור ל-SELinux domain בשם `crash_dump`, שיש לו הרשאה לפתוח קבצי `vendor_file` שאפליקציה רגילה לא יכולה לקרוא.
3. **`dfroot.ko` → `vendor_file`** — כתיבת מודול הקרנל דרך ה-bridge לתוך קובץ מתויג `vendor_file`.
4. **`libc++.so` hook** — shellcode ב-`std::ostream::sentry::sentry()` (init, uid=0, tid=1). הוא יוצר `/dev/df` כנעילה חד-פעמית, ממפה מחדש ל-`vendor_modprobe` ומריץ `insmod`.
5. **`dfroot.ko` init** — `dfroot.ko` רץ ב-`vendor_modprobe`, שם `selinux_state` ל-permissive, עוקף DEFEX דרך kprobes אם קיים, ומריץ bootstrap דרך `call_usermodehelper`.
6. **Bootstrap** — קורא את הגדרות האפליקציה, מאמץ את סביבת ה-zygote, מגדיר מחיצות ל-read-only, וכך הלאה — ומפעיל את `ksud` של מנהל ה-SU המותקן.

## התקנה ושימוש (DirtyFrag)

1. התקן את APK של DirtyFrag מ-[Releases](https://github.com/mitschud/DirtyFrag/releases/latest).
2. התקן מנהל SU שתואם:
   - **Samsung (חובה):** [diabl0w's KernelSU](https://github.com/diabl0w/KernelSU/releases)
   - **אחרים:** [KernelSU](https://github.com/tiann/KernelSU/releases/latest), [KernelSU-Next](https://github.com/KernelSU-Next/KernelSU-Next/releases/latest), [KowSU](https://github.com/KOWX712/KernelSU/releases/latest), [BakaSU](https://github.com/Baka-SU/BakaSU/releases/latest)
3. פתח את DirtyFrag, בחר את מנהל ה-SU בכרטיס **SU Manager**, ולחץ **Run exploit**.
4. אם ה-run נכשל —reboot הוא תמיד מסלול ההתאוששות (הכל ב-memory).

> **חשוב:** מגרסה 1.10 (upstream 3.2) DirtyFrag לא אורז `ksud` בעצמו — הוא שולף `libksud.so` מה-manager שנבחר. manager בלי `libksud.so` לא ייתן root.

### דגשים מעדכוני DirtyFrag

- **Autorun** (הפעלה ב-boot) נמצא מאחורי Expert mode, עם failed-run interlock שמכבה את עצמו אחרי כשל.
- **Auto reboot (soft reboot)** עובד עם כל נגזרות KernelSU (מ-1.11 / upstream 4.1) — `dfroot.ko` נפרק אחרי late-load ו-`ksud soft-reboot` רץ.
- **KernelSU Modules on/off** עובד גם בלי root (מאפשר התאוששות ממודול שבור).
- **Odin / Recovery Writer** (מ-1.17) — מאחורי Expert mode ודורש root; מאשר/מנקה גישת download-mode ל-boot הנוכחי בכתיבת בייט ב-Samsung vault.
- תמיכת UI: אנגלית, סינית מפושטת, וייטנאמית.
- ה-README מציג תגית **Android 12+** ואזכור ל-One UI 9.

## אילו קרנלים פגיעים?

ה-README של DirtyFrag מפנה ל-[dirtyfrag write-up](https://github.com/V4bel/dirtyfrag/blob/master/assets/write-up.md) ול-issues. בקצרה:

- אם ה-log אומר "patching failed / device isn't vulnerable" — או שהקרנל חדש מדי, או שהיצרן שילב את המיטיגציה, או שקיימת "accidental mitigation" (נפוצה ב-kernel 6.1).
- **אין תיקון צד-משתמש**: הפגיעוּת תלויה בקרנל וב-security patch level של המכשיר.

### מודולי קרנל ב-DirtyFrag (KMI)

ה-fork של mitschud כולל 8 מודולי קרנל מוכנים מראש (נבנים מ-`lkm/dfroot.c`):

| KMI | סטטוס ב-README |
|---|---|
| `android12-5.10` | נכלל |
| `android13-5.10` | נכלל |
| `android13-5.15` | נכלל |
| `android14-5.15` | נכלל |
| `android14-6.1` | נכלל |
| `android15-6.6` | נכלל |
| `android16-6.12` | נכלל |
| `android17-6.18` | נכלל |

## המשפחה והנגזרות

| כלי / פרויקט | מה זה | סטטוס / הערות |
|---|---|---|
| **[diabl0w/DFRoot](https://github.com/diabl0w/DFRoot)** | ה-upstream של השרשרת; manager-agnostic (KernelSU, KernelSU-Next, KowSU) | Start on Boot, auto soft reboot, RO partition protection, ביטול מודולים, ללא Shizuku |
| **[polygraphene/DFReroot](https://github.com/polygraphene/DFReroot)** | שלב שני קבוע (persistent second stage) מעל DirtyFrag | דורש temp-root ראשוני (למשל GhostLock). `DFInstaller` מזריק מפתח ל-`packages.xml`, ואז `DFReroot` רץ כ-`android.uid.system` ומפעיל DirtyFrag מחדש בכל boot. נבדק על Galaxy S26 One UI 8.5; המחבר ממליץ על DFRoot כפתרון פשוט יותר |
| **[combeng6th/DirtyInit](https://github.com/combeng6th/DirtyInit)** | DirtyFrag שמדריס את `LogMessage` ב-`libbase.so` של init כדי לפתוח unix socket מה-namespace של init | לא נותן `su`/KernelSU; `init` לא יכול להריץ בינאריים חיצוניים, ולכן נדרש ADB relay ל-`dirtyinit`. נבדק מ-Galaxy Note 20 Ultra ועד S26 Ultra (לפי ה-README) |
| **[LSPosed/LSPromise](https://github.com/LSPosed/LSPromise)** | שרשרת מלאה: CVE-2026-49881 (Telecom) → `system_server` → `network_stack` → DirtyFrag → KernelSU | נבדק ב-Pixel 10 עם Android 17 initial release. לא עובד ב-Pixel 6a / קרנלי `6.1.xxx-android14` מסוימים. דורש KernelSU app. תוקן ב-SPL 2026-09-01 |
| **[DONGDERS/DirtyFalg-vr](https://github.com/DONGDERS/DirtyFalg-vr)** | fork מוקשח ל-vivo/iQOO | `vr.ko`, tracepoint disarm דרך BTF / Rust `libvrext.so`, אימות `W1c`, 8 LKMs |
| **[Diabl0w / mitschud forks](https://github.com/mitschud/DirtyFrag)** | GalaxyCrash, UniRoot, Samsung Root Kit, Root My Galaxy Next/Ultra וכו' | פורטים לא רשמיים — לא כולם מאומתים |

### LSPromise — למה זה מעניין

`CVE-2026-49881` הוא באג לוגי ב-`InCallController.java` (Telecom) שמאפשר טעינת קוד של אפליקציה שרירותית בתוך `system_server` (בגלל `CONTEXT_INCLUDE_CODE | CONTEXT_IGNORE_SECURITY`). משם השרשרת עוברת ל-`com.android.networkstack` (שיכול לטעון ספריות native מתוך APK), ושם מפעילה את DirtyFrag. התיקון ל-`CVE-2026-49881` נכנס ב-SPL 2026-09-01.

### DirtyFalg-vr — התאמה ל-vivo / iQOO

הפורק של DONGDERS נבנה סביב CVE-2026-43284 ומוסיף שכבת התאמה ל-ROM-ים של vivo/iQOO, שבהם `vr.ko` (מודול ההגנה של vivo) חוסם או מנטר את השרשרת:

| רכיב | מה הוא עושה |
|---|---|
| **כיבוי `vr.ko` (W1c)** | אימות `W1c` ואז disarm של ה-hook דרך `__tracepoint_sys_exit->funcs` — קודם מכבים את הניטור, ורק אחר כך מריצים את DirtyFrag |
| **BTF אוטומטי** | פתרון סמלים/אופסטים מה-BTF של הקרנל בזמן ריצה במקום טבלה ידנית |
| **מחלץ offsets מ-boot image** | `libvrext.so` (Rust) שולף offsets מתוך boot image של המכשיר; משמש לבניית פרופיל ל-build |
| **`kmsglog` עם fsync** | לוג קרנל נכתב ונשמר ל-disk (fsync) כדי לשרוד panic/reboot ולאפשר ניתוח כשל |
| **8 KMI-ים** | מודולים מחויבים ל-`android12-5.10` … `android17-6.18` |

> גם כאן ה-root זמני, וההתאמה היא פר-build. אין להעביר פרופיל או offsets בין מכשירי vivo/iQOO שונים.

## מגבלות וסיכונים

- **temp-root בלבד** — reboot מנקה הכל. לקביעות צריך כלי נוסף (כמו DFReroot) או שימוש חוזר בכל boot.
- **תלות במנהל SU** — חייב `libksud.so`; ב-Samsung רק ה-build של diabl0w נתמך.
- **מודולים שבורים** — מודול KernelSU תקול עלול לגרום ל-bootloop; ה-README ממליץ Safe Mode / Vol Down, כיבוי Autorun ו-KernelSU Modules, או `adb uninstall df.root`.
- **סיכון panic** — כתיבה שגויה ל-page cache או מודול לא מתאים עלולים להפיל את הקרנל.
- **אין לנהל `setenforce` ידנית** — ה-chain מטפל ב-SELinux בעצמו.
- **לא להשתמש ב-flash / patch boot image** במכשיר נעול.

## מקורות

- https://github.com/mitschud/DirtyFrag
- https://github.com/diabl0w/DFRoot
- https://github.com/V4bel/dirtyfrag
- https://github.com/polygraphene/DFReroot
- https://github.com/combeng6th/DirtyInit
- https://github.com/LSPosed/LSPromise
- https://github.com/DONGDERS/DirtyFalg-vr
- [`kernel-build-samsung.md`](kernel-build-samsung.md) — מקור GPL של Samsung, config, vermagic ו-MODVERSIONS.
- [`no-adb-paths.md`](no-adb-paths.md) — מה אפשר בלי ADB, ומה הפער ל-4.14/5.4.
