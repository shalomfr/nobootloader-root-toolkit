# DirtyWrap / DWRoot — CVE-2026-145930

| שדה | ערך |
|---|---|
| **מחקר מקורי** | https://agus.red/DirtyWrap — Juan Agustín Niccolini (@agusnicco) |
| **מימוש מחקרי (Android)** | https://github.com/HoneyWhiteCloud/DirtyWrap-Android |
| **אפליקציה + CLI (dual-engine)** | https://github.com/VoidInTheShell/DWRoot |
| **CVE** | CVE-2026-145930 |
| **סוג** | page-cache write דרך kTLS (`sk_msg_clone()` cursor-wrap) → LKM |
| **שורד reboot?** | **לא** — page cache, LKM ו-SELinux מוחזרים למצב המקורי ב-reboot |
| **נבדק על** | OnePlus CPH2653 (Android 16, 6.6.144-android15-8) · OPPO PKB110 (Android 17, 6.6.118-android15-8) |

> ⚠️ **מחקר בלבד.** השרשרת משנה זיכרון קרנל, מורידה SELinux ל-Permissive וטוענת מודול לא חתום. יש להשתמש בה רק במכשיר בבעלותך או בהרשאה מפורשת. סיכון ל-panic/reboot.

## מה זה

DirtyWrap הוא פרימיטיב כתיבה ל-page cache דרך באג ב-kTLS: פונקציית `sk_msg_clone()` (או מסלול ה-cursor wrap שלה) מאפשרת לדרוס דפים של קבצים ב-page cache. הביצוע בפועל דומה ל-DFRoot: דריסת shellcode בספריות משותפות וטעינת מודול קרנל שמרים root זמני.

שני מימושים עיקריים:

1. **`HoneyWhiteCloud/DirtyWrap-Android`** — כלי מחקרי בקובץ בינארי אחד סטטי (`dw_netd_root_full`, ~13MB) שמוביל מ-`adb shell` (uid 2000, `u:r:shell:s0`, SELinux Enforcing) ל-root shell מלא.
2. **`VoidInTheShell/DWRoot`** — אפליקציית Android + CLI ל-Windows + GUI, שתומכת גם ב-DirtyWrap וגם ב-DirtyFrag ובוחרת אוטומטית לפי המכשיר.

## 1. DirtyWrap-Android — השרשרת המלאה

### שני שלבים

| שלב | מה קורה |
|---|---|
| **Stage 0 — netd root shell** | DirtyWrap דורס את ה-entry point של `/system/bin/iptables` (ה-offset מפוענח מ-ELF header בזמן ריצה) עם payload של 1028 בייט. הפעלת wifi / airplane-mode גורמת ל-netd לעשות שוב `fork+exec` ל-`iptables-restore`; התהליך החדש רץ כ-`u:r:netd:s0`, uid 0, ופותח shell מתמיד על `127.0.0.1:45678`. ה-payload עונה ל-keep-alive של netd ומנקה supplementary groups. |
| **Stage 1 — root מלא (DWRoot chain)** | דריסת `crash_dump64` עם `splicehelper` כדי לקבל bridge ל-`vendor_file`; כתיבת `dfroot.ko` לתוך קובץ vendor; hook על `std::ostream::sentry` ב-`libc++.so`; double-fork של יתום כדי ש-init (tid=1) יאסוף אותו ויפעיל את ה-hook; ה-shellcode ממפה `u:r:vendor_modprobe:s0` ומריץ `insmod`; `dfroot.ko` שם `selinux_state = false` ומפעיל bootstrap; optionally `ksud late-load` (KernelSU / SukiSU). |

### דרישות (לפי ה-README)

- קרנל בטווח הפגיע של DirtyWrap, עם מודול `tls` (kTLS) זמין/טעון (`CONFIG_TLS=y` או `m`).
- גישת `adb shell` (uid 2000 מספיק).
- למסלול המלא: מדיניות SELinux שמאפשרת `crash_dump_exec`, `init -> vendor_modprobe` ו-`vendor_modprobe` `sys_module` (ברירת מחדל ב-AOSP/GKI).
- **Log buffer size** בהגדרות מפתחים לא יכול להיות Off (`persist.log.tag=S` עוצר את ה-hook).
- אין צורך ב-KernelSU/su עבור ה-chain; אם אין ksud, שלב ה-late-load מדולג והשרשרת מסתיימת ב-SELinux Permissive + root shell.

### שימוש

```bash
adb push files/dw_netd_root_full /data/local/tmp/dw_netd_root_full
adb shell
chmod 755 /data/local/tmp/dw_netd_root_full
/data/local/tmp/dw_netd_root_full full
```

תתי-פקודות:

```bash
# שלב 0 בלבד: netd-domain root shell על 127.0.0.1:45678
/data/local/tmp/dw_netd_root_full setup

# הרצת פקודה / shell ב-netd domain
/data/local/tmp/dw_netd_root_full shell "id"
/data/local/tmp/dw_netd_root_full shell

# שחזור snapshot של iptables + סגירת ה-shell על 45678
/data/local/tmp/dw_netd_root_full restore
```

### מצב בדיקה ותמיכה

- נבדק בפועל רק על **OnePlus CPH2653** (Android 16, build `CPH2653_16.0.7.201(EX01)`, קרנל `6.6.144-android15-8-g93e223c276e7-abogki500782043-4k`, KMI `android15-6.6`).
- שאר ה-KMI-genids (android12-5.10 עד android17-6.18) נבנו ומוטמעים, אבל **לא נבדקו על חומרה**.
- ה-entry offset של iptables, ה-KMI וה-hook של `libc++.so` מזוהים דינמית; עדיין ייתכנו הבדלים בין OEM-ים (למשל hooks של OPPO/OnePlus כמו `oplus_exe_block_ret_handler`).

### מגבלות ידועות

- **הסתברותי** — כתיבות page cache מנסות עד 400 פעמים לדף; שורות `retry` הן נורמליות.
- **אם `full` נכשל עם `changed=0`:** ייתכן שה-page cache מכיל payload קודם או שהדף נאסף — reboot ונסה שוב.
- **אסור `setenforce 1` בתוך ה-shell `u:r:su:s0`** — אין ל-`su` כללי allow במדיניות, וכתיבה חזרה ל-Enforcing תהרוג את ה-shell. reboot משחזר.
- **`restore`** משחזר את snapshot של bytes המקוריים של iptables; אם אין snapshot, יש reboot.

## 2. DWRoot — אפליקציית Android עם שני מנועים

`VoidInTheShell/DWRoot` אורז את השרשרת ככלי נוח:

| רכיב | תיאור |
|---|---|
| **אפליקציה (`dw.root`)** | זיהוי מנוע אוטומטי (DirtyWrap / DirtyFrag) → root → `ksud late-load` → התקנת manager |
| **CLI ל-Windows** (`tools/dwroot-cli.ps1`) | אותו תהליך דרך adb USB או wireless |
| **GUI ל-Windows** (`win/DWRoot.Win`, .NET 9) | בחירת מכשיר, `--probe`, בחירת SU, re-root אוטומטי בחיבור מחדש |
| **מנועים** | DirtyWrap (CVE-2026-145930) כש-`CONFIG_TLS` זמין; DirtyFrag (CVE-2026-43284) כ-fallback |
| **מנהלי SU** | **SukiSU Nova v3.0.0** (ברירת מחדל) או KernelSU v3.3.x |

נבדק על **OPPO PKB110** (Android 17, `6.6.118-android15-8`, KMI `android15-6.6`, bootloader נעול, SELinux Enforcing): DirtyWrap → `insmod dfroot.ko` → `ksud late-load` → `/system/bin/su` → SukiSU Nova.

```powershell
# USB, ברירת מחדל SukiSU Nova
.\tools\dwroot-cli.ps1

# wired/wireless
.\tools\dwroot-cli.ps1 -Wireless 10.1.1.4:36305
.\tools\dwroot-cli.ps1 -Framework kernelsu

# בדיקת מנוע זמין
.\tools\dwroot-cli.ps1 --probe    # מדפיס dw / df / none
```

> ה-README של DWRoot מציין בדיקת KPM ניסיונית (KernelPatch) ושהמכשיר חייב לתמוך ב-`CONFIG_TLS` או במסלול DirtyFrag. חלק מהמכשירים נראים פגיעים אך היצרן שילב מיטיגציה או `CONFIG_TLS=n`.

### LSPrivilege / GhostLock App

גם **`YuKongA/ghostlock-app`** (שמו ב-README: LSPrivilege) כולל backend נפרד ל-DirtyWrap (clean-room, ללא קוד של DirtyWrap), לצד backend של GhostLock. לפי ה-README שלו ה-DirtyWrap backend **ניסיוני ולא נבדק על מכשיר קר**; טווח KMI/sublevel הוא רק מועמד לבדיקה.

## מגבלות וסיכונים כלליים

- **זמני בלבד** — reboot משחזר את המצב; אין אפשרות ל-root קבוע בלי כלי שלב-שני.
- **תלות ב-kTLS** — קרנלים בלי `CONFIG_TLS` או עם המיטיגציה לא פגיעים.
- **פגיעות ל-panic** — כתיבה שגויה ל-page cache, מודול לא מתאים או offsets לא נכונים.
- **לא להשתמש ב-`full` על מכשיר יומיומי** — ה-README מזהיר במפורש.

## מקורות

- https://agus.red/DirtyWrap
- https://github.com/HoneyWhiteCloud/DirtyWrap-Android
- https://github.com/VoidInTheShell/DWRoot
- https://github.com/YuKongA/ghostlock-app
- https://github.com/diabl0w/DFRoot
