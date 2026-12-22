# טבלת מאסטר — כלים ל-ROOT ללא bootloader

עודכן: 2026-12-20

> 🧭 **מנוע התאמה:** באתר יש דף [מנוע התאמה](https://unisocsu.github.io/nobootloader-root-toolkit/finder.html) שמתאים מכשיר (יצרן, דגם, Android, קרנל, צ'יפסט, SPL) לכלים, לפורטים ולמחקרים שבדף הזה. ה-dataset מוטמע ב-[docs/finder-data.js](docs/finder-data.js) והלוגיקה ב-[docs/finder-engine.js](docs/finder-engine.js); כשמוסיפים כלי או פורט מתועד — יש להוסיף אותו גם ל-dataset.

## סקירה מהירה — כלים מודרניים (2026)

| # | כלי | סוג / CVE | טווח / מכשירים | דורש Shizuku? | שורד reboot? | קושי | תיעוד |
|---|---|---|---|---|---|---|---|
| 1 | **DirtyFrag / DFRoot** | CVE-2026-43284 — page-cache write (XFRM/ESP) | קרנלים פגיעים; Samsung-first + פורטים | לא | לא | בינוני-גבוה | [docs/dirtyfrag.md](docs/dirtyfrag.md) |
| 2 | **DirtyWrap / DWRoot** | CVE-2026-145930 — page-cache write · kTLS | דורש `CONFIG_TLS`; OnePlus/OPPO נבדקו | לא | לא | גבוה | [docs/dirtywrap.md](docs/dirtywrap.md) |
| 3 | **GhostLock** | CVE-2026-43499 — futex-PI UAF (`remove_waiter`) | Linux 2.6.39–7.1 עם `CONFIG_FUTEX_PI=y` | בחלק מהפורטים | לא | גבוה מאוד | [docs/cve-2026-43499-ghostlock.md](docs/cve-2026-43499-ghostlock.md) |
| 4 | **CVE-2026-98260** | POSIX CPU timer UAF → `rb_erase` zero-write | GKI 5.10–6.18, build-specific | בחלק מהפורטים | לא | גבוה מאוד | [docs/cve-2026-98260.md](docs/cve-2026-98260.md) |
| 5 | **CVE-2026-99491** (+CVE-2026-98499) | wacom HID sibling `touch_input` UAF דרך `/dev/uhid` | GKI 5.15–6.18, build-specific | בחלק מהפורטים | לא | גבוה מאוד | [docs/cve-2026-99491.md](docs/cve-2026-99491.md) |
| 6 | **CVE-2026-64560** | POSIX CPU timer — non-leader exec race | Linux 5.7+ עד התיקונים (2026-08) | בחלק מהפורטים | לא | גבוה מאוד | [docs/cve-2026-64560.md](docs/cve-2026-64560.md) |
| 7 | **RebirthRoot** | CVE-2026-143204 — Use-After-Rebirth (TCP OOO UAF) | Nothing Phone 2 / TCP/IP stack | **כן** | לא | גבוה מאוד | [docs/rebirthroot.md](docs/rebirthroot.md) |
| 8 | **FFWheel** | CVE-2026-43049 — HID / `hidpp_probe` use-after-free | GKI Pixel (build‑specific); מאומת על חומרה | לא (דרך shell) | לא | גבוה מאוד | [docs/cve-2026-43049-ffwheel.md](docs/cve-2026-43049-ffwheel.md) |
| 9 | **Sesame** | כלי-על: GhostLock (43499) + InfinityCore Timer (98260) + מחולל פרופילים | קרנלים 5.10–6.12; 77 פרופילים / 38 דגמים | לא | לא | גבוה | [docs/sesame.md](docs/sesame.md) |
| 10 | **Shark-en** | כלי-על: 99491 (WACOM) + 98260 (runner/Timer) | OnePlus / OPPO / realme, לפי `uname -r` מלא | Stellar או Shizuku | לא | גבוה | [docs/shark-en.md](docs/shark-en.md) |
| 11 | **Oplus Multi Root** | כלי-על: 99491 + 98260, עם ADB אלחוטי מובנה | OPPO / OnePlus / realme | אופציונלי (יש ADB פנימי) | לא | גבוה | [docs/oplus-multi-root.md](docs/oplus-multi-root.md) |

## סקירה מהירה — מכשירים ישנים / צ'יפסטים ספציפיים

| # | כלי | סוג / CVE | טווח / מכשירים | שורד reboot? | קושי | תיעוד |
|---|---|---|---|---|---|---|
| 12 | **mtk-su** | אקספלויט דרייבר MediaTek | MediaTek MT67xx/MT81xx, ~2019 | לא | בינוני | [docs/mtk-su.md](docs/mtk-su.md) |
| 13 | **unisoc-su** | CVE-2025-31710 — שירות `cmd_services` לא מאובטח | Unisoc / Spreadtrum, עד Android 13 | לא | גבוה | [docs/unisoc-su.md](docs/unisoc-su.md) |
| 14 | **MiTV4 Utgard LPE** | Mali-400 GPU DMA (ללא CVE) | Xiaomi MiTV4 / Amlogic S905L2, Android 6 / kernel 3.14 | **כן** (הפורט מתקין `su` ב-`/system`) | בינוני-גבוה | [docs/mitv4-utgard-lpe.md](docs/mitv4-utgard-lpe.md) |
| 15 | **Adreno KGSL (CVE-2025-21479)** | GPU micronode / SMMU → arbitrary physical R/W | Qualcomm Adreno 7xx (Quest 3/3S, iQOO Neo8, Y700 וכו') | לא | גבוה | [docs/research-and-limited.md](docs/research-and-limited.md) |

> שאר המחקרים והאקספלויטים ללא כלי root מלא (Bad Epoll, CVE-2026-49881, Zygote, Magica, CVE-2026-21385, CVE-2026-43074, RIPMaliUtgard) מרוכזים ב-[docs/research-and-limited.md](docs/research-and-limited.md).

---

## פירוט — כלים מודרניים

### 1. DirtyFrag / DFRoot (CVE-2026-43284)

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/mitschud/DirtyFrag · upstream: https://github.com/diabl0w/DFRoot · מחקר: https://github.com/V4bel/dirtyfrag |
| **קטגוריה** | page-cache write (AES-CBC ESP) → shellcode ב-`libc++.so` → LKM |
| **מנגנון** | הקרנל מפענח חבילות ESP ישירות ל-page cache; `IV = AES_ECB_DEC(key, current) XOR desired` דורס בלוק 16 בייטים בלי הרשאת כתיבה. משם: `crash_dump64` → `vendor_file` → `dfroot.ko` → `vendor_modprobe` → SELinux permissive → `bootstrap` → `ksud late-load` |
| **מנהלי SU** | Samsung: diabl0w KernelSU (חובה). אחרים: KernelSU, KernelSU-Next, KowSU, BakaSU |
| **יתרון** | אחד האקספלויטים הנפוצים והמתועדים ביותר ל-2026; קהילה גדולה, 8 מודולי KMI, אינטגרציית KernelSU |
| **חיסרון** | root זמני; תלוי ב-KMI ובמיטיגציה של היצרן; משתנה בין מכשירים |
| **סטטוס** | אפליקציה פעילה (DirtyFrag v1.19 בעת הבדיקה); upstream DFRoot manager-agnostic |
| **במשפחה** | DFRoot, DFReroot (persistent second stage), DirtyInit (init namespace), LSPromise (CVE-2026-49881 + DirtyFrag), DirtyFalg-vr (vivo/iQOO) |
| **תיעוד** | [docs/dirtyfrag.md](docs/dirtyfrag.md) |

### 2. DirtyWrap / DWRoot (CVE-2026-145930)

| שדה | ערך |
|---|---|
| **מקור** | https://agus.red/DirtyWrap (מחקר) · https://github.com/HoneyWhiteCloud/DirtyWrap-Android · https://github.com/VoidInTheShell/DWRoot |
| **קטגוריה** | page-cache write דרך kTLS (`sk_msg_clone()` cursor-wrap) |
| **מנגנון** | כתיבה ל-page cache של `/system/bin/iptables` ← payload שפותח netd-domain root shell; או השרשרת המלאה: `crash_dump64` → `vendor_file` → `libc++.so` hook → `vendor_modprobe` → `dfroot.ko` → SELinux permissive → `ksud` |
| **יתרון** | DWRoot בוחר אוטומטית בין DirtyWrap ל-DirtyFrag; אפליקציה + CLI + GUI ל-Windows |
| **חיסרון** | דורש `CONFIG_TLS` וקרנל לא מתוקן; רוב ה-KMI-ים ב-DirtyWrap-Android לא נבדקו על חומרה |
| **סטטוס** | נבדק על OnePlus CPH2653 (A16, 6.6.144) ועל OPPO PKB110 (A17, 6.6.118) |
| **תיעוד** | [docs/dirtywrap.md](docs/dirtywrap.md) |

### 3. GhostLock (CVE-2026-43499)

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/NebuSec/CyberMeowfia/tree/main/IonStack/CVE-2026-43499 |
| **CVE** | CVE-2026-43499 (CVSS 7.8) |
| **קטגוריה** | UAF ב-`kernel/locking/rtmutex.c` (`remove_waiter()`) |
| **טווח פגיע** | Linux 2.6.39 – 7.1, עם `CONFIG_FUTEX_PI=y` |
| **תוקן ב** | 6.1.175, 6.6.140, 6.12.86, 6.18.27, 7.0.4 |
| **מנגנון** | dangling `rt_mutex_waiter` → stack reclaim → KASLR leak דרך `boot_id` → `ashmem` fops → pipe_buffer arbitrary R/W → patch `cred` + SELinux |
| **יתרון** | עובד גם על Android 17; פורטים להמון מכשירים; אפליקציות כמו LSPrivilege/GhostLock App |
| **חיסרון** | הסתברותי; offsets פר-מכשיר; סיכון panic; חלק מהפורטים דורשים ADB |
| **סטטוס** | exploit פומבי מלא; פורטים קהילתיים פעילים |
| **תיעוד** | [docs/cve-2026-43499-ghostlock.md](docs/cve-2026-43499-ghostlock.md) |

### 4. CVE-2026-98260

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/YuKongA/CVE-2026-98260 · https://github.com/Dream-Rainy/CVE-2026-98260 · https://github.com/okk30721-cell/cve-2026-98260-ksu |
| **CVE** | CVE-2026-98260 |
| **קטגוריה** | POSIX CPU timer UAF (exec race) |
| **מנגנון** | tracefs leak (KASLR + linear map) → order-1 slab reclaim עם 8KiB AF_UNIX → `rb_erase()` 8-byte zero-write ל-`cred` / `selinux_state` → `setuid(0)` או forged cred + `ksud late-load` |
| **יתרון** | שרשראות מוכחות על Xiaomi 17, iQOO Z9 Turbo, Honor MagicPad3 Pro, OnePlus ועוד; הרבה פורטים ואפליקציות |
| **חיסרון** | דורש `readtracefs` + `/proc/slabinfo`; הסתברותי; כשל משאיר תהליך parked שאסור להרוג — reboot בלבד |
| **סטטוס** | פורטים מאומתים על חומרה (ר' תיעוד) |
| **תוקן** | upstream `d9ae467e617c` (ראשון ב-6.12.112); build-ים ישנים פגיעים |
| **תיעוד** | [docs/cve-2026-98260.md](docs/cve-2026-98260.md) |

### 5. CVE-2026-99491 (+ CVE-2026-98499)

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/Yunnijian/CVE-2026-99491 · https://github.com/woshigenm/CVE-2026-99491 · https://github.com/aapplle/uhidroot |
| **CVE** | CVE-2026-99491 (UAF) + CVE-2026-98499 (ToolSerial OOB read ל-KASLR) |
| **קטגוריה** | wacom HID sibling-removal UAF דרך `/dev/uhid` |
| **מנגנון** | הסרת sibling משחררת `input_dev` בלי לאפס `touch_input`; skb spray משתלט עם fake `input_dev`; דיווח MUTE/SYN כותב 8 בייטים קבועים לכתובת שרירותית → patch `cred`/SELinux → `finit_module` של KO המנהל → `ksud late-load` |
| **יתרון** | לא דורש unlock; פועל מ-`shell` domain (uid 2000); אפליקציית uhidroot עם כיול boot.img offline |
| **חיסרון** | תלוי KMI ומדיניות OEM; דורש tracefs; ב-ColorOS חייב `rmmod oplus_secure_guard_new` בחלון של 60ms |
| **סטטוס** | נבדק על OnePlus 16 PYB110 (6.18.21), iQOO 15 (6.12.58), Redmi K70 (5.15.178); 1Root-S26 ל-Samsung |
| **תוקן** | upstream `ef32877368a7` / backport `1178927ffa54` |
| **תיעוד** | [docs/cve-2026-99491.md](docs/cve-2026-99491.md) |

### 6. CVE-2026-64560

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/villager1314/CVE-2026-64560-Analysis · https://github.com/NebuSec/CyberMeowfia/tree/main/security-research/Ndays/Android-CVE-2026-64560 |
| **CVE** | CVE-2026-64560 (CVSS 7.8; CWE-416) |
| **קטגוריה** | POSIX CPU timer UAF — non-leader `exec()` race |
| **מנגנון** | `de_thread()` → `switch_leader()` משאיר leader ישן עם `sighand == NULL`; `posix_cpu_timer_del()` מדלג על הסרת ה-node מה-rbtree ומשחרר `k_itimer` בעודו מקושר → UAF ב-`run_posix_cpu_timers()` |
| **תוקן ב** | 5.10.262, 5.15.213, 6.1.180, 6.6.147, 6.12.100, 6.18.41, 7.1.5, 7.2-rc3 (mainline `920f893f735e`, 2026-07-29) |
| **יתרון** | משפיע על כמעט כל GKI 5.10–6.18 לפני אוגוסט 2026; קיימים פורטים רבים |
| **חיסרון** | ה-PoC הציבורי הוא trigger בלבד; פורטים מלאים דורשים התאמה מדויקת; panic סביר |
| **סטטוס** | N-day של NebuSec + פורטים קהילתיים; שרשראות מלאות ל-Xiaomi 18 Pro, OnePlus 15T/Ace 6/13, Xiaomi 15, realme ועוד |
| **תיעוד** | [docs/cve-2026-64560.md](docs/cve-2026-64560.md) |

### 7. RebirthRoot (CVE-2026-143204 — UAR)

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/xplicit-dev/RebirthRoot · תבנית: https://github.com/xplicit-dev/CVE-2026-143204-UAR-Android |
| **CVE** | CVE-2026-143204 — Use-After-Rebirth (TCP OOO queue UAF); variant נפרד: CVE-2026-143466 |
| **קטגוריה** | TCP/IP stack UAF (role transitions) |
| **מנגנון** | מרוץ UAR → Stage A: leak KASLR + cred (order-3 sk_buff, pipe buffers, io_uring) → Stage B: fake fclone/sock/proto, fake rb-tree קורא ל-`sock_rfree`/`__sock_wfree` ומוריד `cap_effective` ל-`0xffffffffffffff00` ומאפס `selinux_state.enforcing` → ptrace injection ל-`ueventd` → root shell על `127.0.0.1:14444` → `libksud.so late-load` |
| **יתרון** | לא מבוסס על chipset — TCP/IP stack של לינוקס; תוקן ב-`8cc3aef0cb19` |
| **חיסרון** | נבדק רק על Nothing Phone 2 (Android 16, 5.10.252); דורש Shizuku; מרוץ מורכב; דורש offsets מדויקים |
| **סטטוס** | v1.1; תבנית פורטינג עם `kernel_params.h` אפסי |
| **תיעוד** | [docs/rebirthroot.md](docs/rebirthroot.md) |

### 8. FFWheel (CVE-2026-43049)

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/JingMatrix/pixel-ksu-root |
| **CVE** | CVE-2026-43049 (HID / `hidpp_probe()`) |
| **קטגוריה** | UAF בדרייבר HID (`drivers/hid/hid-logitech-hidpp.c`) |
| **מנגנון** | `/dev/uhid` יוצר sibling כוזב; `hidpp_probe()` משאיר reference ל-`hdev` שנהרס → UAF; משם KASLR + linear-map leak (Pixel KernelSnitch / maple-tree read) → fake pipe_buffer → patch `cred` + `selinux_state` → `finit_module` |
| **מכשירים** | Pixel (GKI) — מסלול `ffwheel` מובנה ב-`cves/` של `pixel-ksu-root` |
| **תוקן ב** | `f7a4c78bfeb3`; backports ב-ACK: `20130e92480a`, `0e9b1ff406b1` (Bulletin 2026-09) |
| **יתרון** | מאומת על חומרה (shell → root); משתלב עם תשתית Pixel הקיימת של הפרויקט |
| **חיסרון** | build-specific; הסתברותי; panic אפשרי; Pixel-first |
| **סטטוס** | recipe פעיל ב-`pixel-ksu-root`; כלים נלווים: GhostLock (ברירת מחדל), Joyride (CVE-2026-93189, מועמד), BadEpoll (CVE-2026-46242) |
| **תיעוד** | [docs/cve-2026-43049-ffwheel.md](docs/cve-2026-43049-ffwheel.md) |

### 9. Sesame

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/Haoyu-UT/sesame-root (ענף `document`) |
| **בסיס** | fork של ghostlock-app + Timer של CVE-2026-98260 |
| **CVE** | CVE-2026-43499 + CVE-2026-98260 |
| **טווח** | קרנלים 5.10 / 5.15 / 6.1 / 6.6 / 6.12; 77 פרופילים ל-38 דגמים |
| **ייחוד** | מחולל פרופילים מה-kernel image; מסלולי page-free; עקיפות OPPO SecureGuard, MediaTek MKP, Samsung KDP |
| **יתרון** | כלי-על אחד לשני CVE-ים; שיעורי הצלחה מדודים (למשל `select_stack` 10/10) |
| **חיסרון** | root זמני; פרופיל פר-build; Samsung דורש diabl0w KernelSU |
| **תיעוד** | [docs/sesame.md](docs/sesame.md) |

### 10. Shark-en

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/kpgc10kai/Shark-en · upstream releases: https://github.com/Yunnijian/Shark-Releases |
| **CVE** | CVE-2026-99491 (WACOM) + CVE-2026-98260 (runner / Timer) |
| **מכשירים** | OnePlus / OPPO / realme (התאמה לפי `uname -r` מלא) |
| **מנהלי SU** | KernelSU, KernelSU Next, BakaSU, SukiSU Ultra, SukiSU Nova, YukiSU, FinaSU |
| **יתרון** | one-tap; כמה מסלולי CVE לבחירה; תמיכה במנהלים חדשים |
| **חיסרון** | פרופילים לא stable (CPH2841, V2502W); בקשות התקן חדשות סגורות |
| **תיעוד** | [docs/shark-en.md](docs/shark-en.md) |

### 11. Oplus Multi Root

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/touchscale/Oplus-Multi-Root (`com.littlecodesauce.oplusroot`) |
| **CVE** | CVE-2026-99491 + CVE-2026-98260 |
| **מכשירים** | OPPO / OnePlus / realme |
| **ערוץ הרשאה** | Shizuku **או** ADB אלחוטי מובנה (mDNS + קוד התאמה) |
| **יתרון** | ללא Shizuku; מעבר אוטומטי למסלול ה-CVE האחרון אחרי reboot; ייצוא לוג מלא |
| **חיסרון** | פר-build; הפצה דרך mirrors; root זמני |
| **תיעוד** | [docs/oplus-multi-root.md](docs/oplus-multi-root.md) |

---

## פירוט — מכשירים ישנים / צ'יפסטים ספציפיים

### 12. mtk-su

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/pikpikcu/mtk-su |
| **קטגוריה** | אקספלויט דרייבר יצרן (2019) |
| **צ'יפסט** | MediaTek (MT67xx, MT816x, MT817x, MT8183, MT6580) |
| **מנגנון** | בינארי יחיד (arm / arm64) שמנצל חולשה בעיצוב התוכנה של MTK ומעלה shell ל-root זמני; דגלים `-c`, `-v`, `-s`, `-Z` |
| **יתרון** | פשוט להפעלה, בינארי אחד, ללא unlock |
| **חיסרון** | תלוי גרסת קרנל/פאץ'; מתוקן ב-FW חדשים; Android 6+ · dm-verity |
| **תיעוד** | [docs/mtk-su.md](docs/mtk-su.md) |
| **באפליקציה** | נתמך — הסעיף **Root access (MTK-SU)** מריץ את הבינארי המאומת (לפי SHA-256 של הארכיון) מתוך ה-APK או בהורדה, ומריץ פקודות עם `-c`. root זמני בלבד. |

### 13. unisoc-su

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/Skorpion96/unisoc-su |
| **CVE** | CVE-2025-31710 (+ השראה: CVE-2022-47339, CVE-2022-47341) |
| **קטגוריה** | ניצול שירות יצרן לא מאובטח |
| **צ'יפסט** | Unisoc / Spreadtrum |
| **מנגנון** | ניצול `com.sprd.engineermode` כדי להתחבר ל-socket `cmd_skt` של `cmd_services` שרץ כ-root |
| **תאימות** | עד Android 13; מאנדרואיד 14 הוסר `sharedUserId` → SELinux חוסם |
| **יתרון** | מסלול אופליין ללא adb/שיזוקו |
| **חיסרון** | תהליך רב-שלבי עם תזמון קריטי; SELinux נשאר enforcing |
| **תיעוד** | [docs/unisoc-su.md](docs/unisoc-su.md) |
| **באפליקציה** | נתמך חלקית — הסעיף **Root access (Unisoc-SU)** בודק תאימות (Android ≤13, `com.sprd.engineermode`, `com.sammy.systools`), פותח את EngineerMode (פעילות ראשית מפורשת, קוד חייגן `*#*#83781#*#*`, או העתקת `am start` ל-ADB/shell), כולל קודי ה-Enabler (`*#*#983#*#*`, `*983*673636#`) וה-`setprop` שלהם, מתחבר ל-system shell ש-EngineerMode חושף ב-`127.0.0.1:1234` (מאמת דומיין `u:r:sprd_engineermode_app`), מריץ את `unisoc-su.sh` המוצמד לפי commit ו-SHA-256 ומעביר פקודות ל-`cli-pie` (`cmd_skt`). שלבי ההפעלה ב-EngineerMode נשארים ידניים. root זמני בלבד. |

### 14. MiTV4 / Amlogic Mali-400 Utgard LPE (ללא CVE)

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/Yeuoly/mitv4-utgard-lpe · prior art: https://github.com/lr-m/RIPMaliUtgard |
| **מכשיר** | Xiaomi MiTV4 (`xmen`, Amlogic S905L2), Android 6.0.1, Linux 3.14.29 |
| **מנגנון** | `mali_mem_validation_check()` של Amlogic נבנה כ-`return OK` → `MALI_IOC_MEM_BIND` EVERY כתובת פיזית → GPU DMA write → 16 מקומות פנויים ב-`sys_call_table` → `kallsyms_lookup_name` → `memcpy` → SELinux permissive → `core_pattern` |
| **יתרון** | לא דורש KASLR bypass או spray; נבדק על חומרה |
| **חיסרון** | מכשיר עתיק וספציפי ל-firmware; משנה `/system` (מתקין `su`); לא לרלוונטי למודרני |
| **סטטוס** | מאומת על MiTV4; ללא CVE |
| **תיעוד** | [docs/mitv4-utgard-lpe.md](docs/mitv4-utgard-lpe.md) |

### 15. Adreno KGSL (CVE-2025-21479)

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/zhuowei/cheese · פורטים: Qingizi7, longg66, xjoker, dametria, CamsShaft |
| **CVE** | CVE-2025-21479 — Qualcomm Adreno GPU micronode incorrect authorization |
| **קטגוריה** | GPU / KGSL SMMU → arbitrary physical R/W |
| **צ'יפסט** | Qualcomm Adreno 7xx (Snapdragon 8-class, Quest 3/3S, iQOO Neo8, Lenovo Y700, REVVL 7 Pro) |
| **תוקן** | Qualcomm Security Bulletin, יוני 2025 |
| **סטטוס** | פורטים קהילתיים; לא רלוונטי ל-Dimensity/Exynos/Unisoc |
| **תיעוד** | [docs/research-and-limited.md](docs/research-and-limited.md) |

---

## טבלאות תאימות מהירות

### GhostLock (CVE-2026-43499) — תוקן ב

| ענף | גרסה מתוקנת |
|---|---|
| 6.1.x | 6.1.175 |
| 6.6.x | 6.6.140 |
| 6.12.x | 6.12.86 |
| 6.18.x | 6.18.27 |
| 7.0.x | 7.0.4 |

### CVE-2026-64560 — תוקן ב

| ענף | גרסה מתוקנת (≥) |
|---|---|
| 5.10 LTS | 5.10.262 |
| 5.15 LTS | 5.15.213 |
| 6.1 LTS | 6.1.180 |
| 6.6 LTS | 6.6.147 |
| 6.12 LTS | 6.12.100 |
| 6.18 | 6.18.41 |
| 7.1 | 7.1.5 |
| mainline | 7.2-rc3 (`920f893f735e`) |

### DirtyFrag — KMI-ים עם מודול מובנה (DirtyFrag v1.19)

`android12-5.10` · `android13-5.10` · `android13-5.15` · `android14-5.15` · `android14-6.1` · `android15-6.6` · `android16-6.12` · `android17-6.18`

> בנוסף: DirtyFrag / DFRoot בודקים את הקרנל בזמן ריצה ומדווחים אם המיטיגציה קיימת. DirtyWrap דורש `CONFIG_TLS` וקרנל לא מתוקן.

### Bad Epoll (CVE-2026-46242) — תוקן ב

`6.18.33` · `7.0.10` · `7.1-rc1+`

---

## פורטים ואפליקציות קהילתיות נבחרות

> ⚠️ **פורטים לא רשמיים.** רובם לא נבדקו על ידי הפרויקט הזה; חלקם מדווחים על הצלחות בחומרה, חלקם "unverified". לפני שימוש — בדוק את ה-README, את גרסת ה-`uname -r` המדויקת, ואת דיווחי המשתמשים. פורט לא מתאים עלול לגרום ל-panic.
>
> 🔎 **סינון אוטומטי:** כל הפורטים והכלים שלמטה (וגם כלים כלליים ומחקרים נלווים) נמצאים ב-dataset של [מנוע ההתאמה](https://unisocsu.github.io/nobootloader-root-toolkit/finder.html) — אפשר להזין דגם/שם קוד/גרסת קרנל ולקבל רק את מה שרלוונטי.

### כלי-על ומאגדים (2026)

| כלי / פרויקט | בסיס | מכשירים / הערות |
|---|---|---|
| [Haoyu-UT/sesame-root](https://github.com/Haoyu-UT/sesame-root) | GhostLock (43499) + InfinityCore Timer (98260) | 77 פרופילים / 38 דגמים, 5.10–6.12, מחולל פרופילים מ-kernel image |
| [kpgc10kai/Shark-en](https://github.com/kpgc10kai/Shark-en) | 99491 + 98260 | OnePlus / OPPO / realme, 7 מנהלי SU, פרופיל לפי `uname -r` |
| [touchscale/Oplus-Multi-Root](https://github.com/touchscale/Oplus-Multi-Root) | 99491 + 98260 | OPPO / OnePlus / realme, Shizuku או ADB אלחוטי מובנה |
| [MVN123123123123123/chillets-laboratory](https://github.com/MVN123123123123123/chillets-laboratory) | TimerRoot fork (98260) | פרופילים מ-`uname -r` + page size, Shizuku, שרשרת Samsung DEFEX/KDP, auto-root ב-boot |
| [qq2070006042-create/yuehong-privilege-assistant](https://github.com/qq2070006042-create/yuehong-privilege-assistant) | מאגד (`roro.stellar.yuehong`) | Stellar / DirtyFrag-vr / GhostLock / GhostKey (98260) / uhidroot (99491) / vivo wired |
| [jonrazta89/1Root-S26](https://github.com/jonrazta89/1Root-S26) | 98260 + 99491 | Samsung S26 / S25 / S24 / S23 / A-series / tablets, Shizuku + OneSU |

### סביב DirtyFrag / DirtyWrap / GhostLock

| כלי / פרויקט | בסיס | מכשירים / הערות |
|---|---|---|
| [mitschud/DirtyFrag](https://github.com/mitschud/DirtyFrag) | DirtyFrag | Samsung-first, KernelSU integration, UI |
| [diabl0w/DFRoot](https://github.com/diabl0w/DFRoot) | DirtyFrag | upstream, manager-agnostic |
| [polygraphene/DFReroot](https://github.com/polygraphene/DFReroot) | DirtyFrag | persistent second stage אחרי temp-root |
| [combeng6th/DirtyInit](https://github.com/combeng6th/DirtyInit) | DirtyFrag | init namespace socket + ADB relay |
| [HoneyWhiteCloud/DirtyWrap-Android](https://github.com/HoneyWhiteCloud/DirtyWrap-Android) | DirtyWrap | בינארי יחיד + שרשרת netd→init |
| [VoidInTheShell/DWRoot](https://github.com/VoidInTheShell/DWRoot) | DirtyWrap + DirtyFrag | אפליקציה + CLI + GUI; SukiSU Nova / KernelSU |
| [LSPosed/LSPromise](https://github.com/LSPosed/LSPromise) | CVE-2026-49881 + DirtyFrag | Pixel 10 Android 17 initial release |
| [DONGDERS/DirtyFalg-vr](https://github.com/DONGDERS/DirtyFalg-vr) | DirtyFrag (CVE-2026-43284) | vivo/iQOO: כיבוי `vr.ko` דרך `__tracepoint_sys_exit->funcs` (W1c), אתחול BTF אוטומטי, מחלץ offsets מ-boot image (`libvrext.so`, Rust), לוג `kmsglog` עם fsync; 8 KMI‑ים של GKI |
| [RemiPelloux/GalaxyCrash](https://github.com/RemiPelloux/GalaxyCrash) | DirtyFrag | Galaxy stability fork |
| [kuuky29/UniRoot](https://github.com/kuuky29/UniRoot) | DirtyFrag + GhostLock | Samsung Galaxy |
| [shangu2003/SamsungRootKit](https://github.com/shangu2003/SamsungRootKit) | DirtyFrag + GhostLock | ארגז כלים אופליין ל-Samsung + DFReroot |
| [YuKongA/ghostlock-app (LSPrivilege)](https://github.com/YuKongA/ghostlock-app) | GhostLock + DirtyWrap | מודולרי, פרופילים מ-OTA/boot.img, ~3.6k stars |
| [mobilehackinglab/ghostlock-a17](https://github.com/mobilehackinglab/ghostlock-a17) | GhostLock | Galaxy A17 (SM-A175F), 6.12 |
| [BuSung-dev/Root-My-Galaxy](https://github.com/BuSung-dev/Root-My-Galaxy) | GhostLock | Samsung מרובה מכשירים |
| [BuSung-dev/CVE-2026-43499-S25U](https://github.com/BuSung-dev/CVE-2026-43499-S25U) | GhostLock | Galaxy S25 Ultra |
| [JoinChang/ghostlock-oneplus](https://github.com/JoinChang/ghostlock-oneplus) | GhostLock | OnePlus, Xiaomi, OPPO |
| [alltechdev/ghostlock-cve-2026-43499-4.19-k40](https://github.com/alltechdev/ghostlock-cve-2026-43499-4.19-k40) | GhostLock | Redmi K40 (4.19) |
| [R0rt1z2/GhostLock](https://github.com/R0rt1z2/GhostLock) | GhostLock | Amazon Fire TV 4K Max, TCL |
| [k-o-n-t-o-r/ghostlock-sabrina](https://github.com/k-o-n-t-o-r/ghostlock-sabrina) | GhostLock | Chromecast (sabrina) |
| [anVzdGFtb25/GhostLock-Honor90-REA-AN00](https://github.com/anVzdGFtb25/GhostLock-Honor90-REA-AN00) | GhostLock | Honor 90 |
| [zxsos/root-my-s23](https://github.com/zxsos/root-my-s23) | GhostLock | Galaxy S23 (SM-S9110) boot-time re-arm |
| [tw0m8/oppo-jailbreak](https://github.com/tw0m8/oppo-jailbreak) | GhostLock | OPPO Find X8s (PKT110) |
| [xiaohj233/ghostlock-x200-root](https://github.com/xiaohj233/ghostlock-x200-root) | GhostLock | vivo X200 (PD2415) |
| [alex193a/Root-My-Pixel](https://github.com/alex193a/Root-My-Pixel) | GhostLock | Pixel 6–11, Shizuku |
| [F-19-F/IonStackQuest3](https://github.com/F-19-F/IonStackQuest3) | GhostLock | Meta Quest 3 |
| [snothin/GhostSam](https://github.com/snothin/GhostSam) | GhostLock + DirtyFrag | Galaxy S22/S26/Z Fold8, ADB |

### סביב CVE-2026-98260

| פרויקט | מכשיר / קרנל | הערות |
|---|---|---|
| [YuKongA/CVE-2026-98260](https://github.com/YuKongA/CVE-2026-98260) | 6.1.138 / 6.6.118 / 6.12.69 (×2) | CLI + extractor (Rust) |
| [Dream-Rainy/CVE-2026-98260](https://github.com/Dream-Rainy/CVE-2026-98260) | Xiaomi 17 (`pudding`, 6.12.69) | מאומת על חומרה; `pudding-global` נגזר סטטית |
| [woshigenm/CVE-2026-98260](https://github.com/woshigenm/CVE-2026-98260) | Honor MagicPad3 Pro (YLP-W00, 6.12.38) | PoC/EXP + KernelSU |
| [okk30721-cell/cve-2026-98260-ksu](https://github.com/okk30721-cell/cve-2026-98260-ksu) | iQOO Z9 Turbo (V2352A, 6.1.145) | אפליקציה עם Shizuku |
| [kpgc10kai/Shark](https://github.com/kpgc10kai/Shark) | OnePlus/OPPO/Realme/Xiaomi | one-tap + החלפת 7 מנהלים; ה-fork האנגלי הפעיל: [Shark-en](https://github.com/kpgc10kai/Shark-en) |
| [MocLG/Time-My-Galaxy](https://github.com/MocLG/Time-My-Galaxy) | Samsung per-build | signed bundle + DirtyFrag fallback |
| [yoro1836/SamTimer](https://github.com/yoro1836/SamTimer) | Samsung (למשל SM-S921N, 6.1.162) | KernelSU-Next |
| [NanoTurtle1145/root-my-s24](https://github.com/NanoTurtle1145/root-my-s24) | Galaxy S24 / Z Flip6 / Fold6 | GhostLock + 98260 |
| [starriv/CVE-2026-98260-Xiaomi-17-Pro-Max](https://github.com/starriv/CVE-2026-98260-Xiaomi-17-Pro-Max) | Xiaomi 17 Pro Max (`popsicle`) | HyperOS 4.0.4–4.0.6 |
| [ChaYeWuu/prague-CVE-2026-98260-OS4.0](https://github.com/ChaYeWuu/prague-CVE-2026-98260-OS4.0) | REDMI K90 Max (`prague`) | OS 4.0.5.0 |
| [AzirX1337/CVE-2026-98260-OnePlus16-PYB110-Jailbreak](https://github.com/AzirX1337/CVE-2026-98260-OnePlus16-PYB110-Jailbreak) | OnePlus 16 PYB110 (6.18.21) | KernelSU / FinaSU |
| [feiman55/CVE-2026-98260-GhostKey](https://github.com/feiman55/CVE-2026-98260-GhostKey) | Samsung | Shizuku + NDK app |
| [aoxzh/cve-2026-98260-tb710fu](https://github.com/aoxzh/cve-2026-98260-tb710fu) | Lenovo Tab Pro GT (6.1.128) | |
| [armyja/tb320fc-temp-root](https://github.com/armyja/tb320fc-temp-root) | Lenovo Legion Y700 (5.10.209) | |
| [kailashrs/infinitylock-app](https://github.com/kailashrs/infinitylock-app) | vivo X200 Ultra (V2454A) | Shizuku launcher |
| [mlsplays/ROOTBEER-Lantern](https://github.com/mlsplays/ROOTBEER-Lantern) | Meta Quest 3 / 3S | פורט timer chain |

### סביב CVE-2026-99491

| פרויקט | מכשיר / קרנל | הערות |
|---|---|---|
| [Yunnijian/CVE-2026-99491](https://github.com/Yunnijian/CVE-2026-99491) | OnePlus 16 (6.18.21), iQOO 15 (6.12.58) | מאומת על OnePlus 16; `k61821w` — בינארי יחיד |
| [woshigenm/CVE-2026-99491](https://github.com/woshigenm/CVE-2026-99491) | Redmi K70 `vermeer` (5.15.178) | הפורט המקורי |
| [aapplle/uhidroot](https://github.com/aapplle/uhidroot) | OPPO / OnePlus / realme (35 builds) | אפליקציית Compose + כיול boot.img offline |

### סביב CVE-2026-64560

| פרויקט | מכשיר / קרנל | הערות |
|---|---|---|
| [Feng1586/CVE-2026-64560-public](https://github.com/Feng1586/CVE-2026-64560-public) | Xiaomi 18 Pro (6.18.21) | שרשרת מחקרית staged, לא one-click |
| [feiguang-ai/plz110-6.12.69-cve-2026-64560-ksu](https://github.com/feiguang-ai/plz110-6.12.69-cve-2026-64560-ksu) | OnePlus 15T PLZ110 (6.12.69) | temp root + KernelSU |
| [qingle009/opace6-cve-2026-64560](https://github.com/qingle009/opace6-cve-2026-64560) | OnePlus Ace 6 | פורט מאומת |
| [quyicheng03-boop/xiaomi15-dada-cve-2026-64560](https://github.com/quyicheng03-boop/xiaomi15-dada-cve-2026-64560) | Xiaomi 15 (OS 4.0.0.8) | התאמה ל-build |
| [a23bc/op13-cve-2026-64560](https://github.com/a23bc/op13-cve-2026-64560) | OnePlus 13 | |
| [Become-ILLUSORY/cve-2026-64560-a16](https://github.com/Become-ILLUSORY/cve-2026-64560-a16) | realme RMX5010 (SM8750) | כלי Go |
| [youssefnoser/opd2415-6.6.118-cve-2026-64560-ksu](https://github.com/youssefnoser/opd2415-6.6.118-cve-2026-64560-ksu) | OnePlus Pad 3 OPD2415 | ניסיוני |
| [totsiaw/cve-2026-64560-rmx6699](https://github.com/totsiaw/cve-2026-64560-rmx6699) | realme RMX6699 (6.6.118) | |

### סביב Adreno (CVE-2025-21479)

| פרויקט | מכשיר | הערות |
|---|---|---|
| [zhuowei/cheese](https://github.com/zhuowei/cheese) | Meta Quest 3 / 3S | PoC מקורי, עד אוגוסט 2025 |
| [Qingizi7/cve-2025-21479_iqooneo8](https://github.com/Qingizi7/cve-2025-21479_iqooneo8) | iQOO Neo8 (SM8475, 5.10.198) | arbitrary physical R/W → root shell |
| [longg66/cve-2025-21479_iqooneo7speed](https://github.com/longg66/cve-2025-21479_iqooneo7speed) | iQOO Neo7 竞速版 | |
| [xjoker/lenovo_y700_tb320fc_on_CVE-2025-21479](https://github.com/xjoker/lenovo_y700_tb320fc_on_CVE-2025-21479) | Lenovo Legion Y700 (TB320FC) | |
| [dametria/revvl7pro5g-root](https://github.com/dametria/revvl7pro5g-root) | T-Mobile REVVL 7 Pro 5G (SM6450) | |
| [CamsShaft/SELinux-Permissive-Only-CVE-2025-21479](https://github.com/CamsShaft/SELinux-Permissive-Only-CVE-2025-21479) | Samsung Snapdragon | גרסת SELinux-permissive |

---

## כלים משלימים ותשתית

| כלי | מה זה | הערה |
|---|---|---|
| [Shizuku](https://github.com/RikkaApps/Shizuku) | גשר API עם הרשאות shell (uid 2000) | לא root; נדרש להרבה אפליקציות פורט |
| [KernelSU](https://github.com/tiann/KernelSU) · [KernelSU-Next](https://github.com/KernelSU-Next/KernelSU-Next) · [SukiSU Nova](https://github.com/SukiSU-Nova/SukiSU-Nova) · [BakaSU](https://github.com/Baka-SU/BakaSU) · [KowSU](https://github.com/KOWX712/KernelSU) | מנהלי SU מבוססי קרנל | `ksud late-load` הוא מה שרוב השרשראות מפעילות; חייב `libksud.so` |
| [diabl0w/KernelSU](https://github.com/diabl0w/KernelSU) | KernelSU מותאם ל-Samsung | נדרש עבור DirtyFrag ב-Samsung |
| [APatch](https://github.com/bmax121/APatch) | manager מבוסס KernelPatch | נתמך חלקית (למשל LSPrivilege); `libapd.so` |
| [Termux](https://github.com/termux/termux-app) | טרמינל אנדרואיד | לבדיקות `uname -r`, `su`, הרצת בינאריים |
| [Obtainium](https://github.com/ImranR98/Obtainium) | עדכוני APK מ-GitHub Releases | לעדכון כלים |

---

## כלים ואקספלויטים היסטוריים (מכשירים ישנים בלבד)

> ⚠️ **לא רלוונטי למכשירים מודרניים.** רוב הכלים כאן מתוקנים שנים רבות. הם מופיעים כאן כמידע היסטורי/מחקרי.

| כלי / CVE | סוג | טווח | סטטוס |
|---|---|---|---|
| **Towelroot** (CVE-2014-3153) | אקספלויט futex | אנדרואיד 4.4 ומטה, קרנל < ~3.14.5 | היסטורי, מתוקן |
| **Framaroot** | אפליקציה עם כמה אקספלויטים | אנדרואיד 4.x | היסטורי |
| **KingoRoot / KingRoot / iRoot** | כלים סגורים חד-פעמיים | אנדרואיד ישן | היסטורי; לא מומלץ (קוד סגור, פרטיות) |
| **Dirty COW** (CVE-2016-5195) | אקספלויט COW | קרנל 2.6.22–4.8 (כולל אנדרואיד) | מתוקן |
| **CVE-2019-2215** | binder UAF | קרנל 4.4–4.14 (למשל Pixel 2) | מתוקן |
| **CVE-2022-0847 "Dirty Pipe"** | pipe-buffer overflow | קרנל 5.8+ (אנדרואיד 12+) | מתוקן · [תיעוד](docs/dirty-pipe.md) · בינארים שתארנו: [`selfbuilt/dirty-pipe`](selfbuilt/dirty-pipe/) |
| **CVE-2023-0386** | overlayfs escalation | קרנל 5.11+; דורש unprivileged userns (לרוב כבוי באנדרואיד) | מתוקן |

---

## מחקרים ואקספלויטים ללא כלי root מלא

| מחקר / CVE | סוג | טווח | קוד / הערות |
|---|---|---|---|
| **CVE-2026-46242 "Bad Epoll"** | UAF ב-`eventpoll` (`ep_remove` מול `__fput`) | תוקן ב-6.18.33, 7.0.10, 7.1-rc1+ | אין exploit ציבורי מלא; [docs/research-and-limited.md](docs/research-and-limited.md) |
| **CVE-2026-49881 (TLPE)** | באג לוגי ב-Telecom → קוד Java ב-`system_server` | תוקן ב-SPL 2026-09-01 | שלב 1 ב-LSPromise; לא root בעצמו |
| **CVE-2024-31317** | Zygote command injection | Android 14 ומטה, SPL ≤ 2024-05-01 | [rabits/zygote-CVE-2024-31317](https://github.com/rabits/zygote-CVE-2024-31317); uid 1000, לא root |
| **Magica** | עקיפת seccomp כש-SELinux permissive | Android 10–16 | [vvb2060/Magica](https://github.com/vvb2060/Magica); כלי המשך, לא אקספלויט |
| **CVE-2026-21385** | Qualcomm graphics memory corruption | תוקן ב-SPL 2026-03-05+ | נוצל in-the-wild; אין כלי root פומבי מאומת |
| **CVE-2026-143466** | UAR variant (`IPV6_ADDRFORM`) | תוקן ב-`31c5ea8a3296` | לא בשימוש ב-RebirthRoot |
| **CVE-2026-43074** | N-day של NebuSec | — | [CyberMeowfia/Ndays/Android-CVE-2026-43074](https://github.com/NebuSec/CyberMeowfia/tree/main/security-research/Ndays/Android-CVE-2026-43074) |
| **RIPMaliUtgard** | Mali Utgard GPU LPE (prior art) | דרייבר Amlogic/ARM Mali | [lr-m/RIPMaliUtgard](https://github.com/lr-m/RIPMaliUtgard) |
| **CVE-2026-98499** | ToolSerial OOB read (KASLR leak) | משמש בשרשרת 99491 | אין בו לבדו root |

---

## הערות בדיקה

- כל הריפוים בטבלאות אומתו דרך GitHub API (קיום, תיאור, README) בזמן העדכון; פרטי המנגנון נלקחו מה-README/מקור של כל פרויקט.
- "פורטים קהילתיים" הם מידע שנאסף מ-README-ים ומרשימות קהילתיות (כמו `fynks/awesome-temporary-root`); **לא כולם נבדקו על ידי הפרויקט**.
- אם אתה נתקל ב-`uname -r` או build שלא מופיע בפורט — אל תערבב offsets. השתמש בכלי כיול (למשל ה-extractor של LSPrivilege/GhostLock App או `boot.img` parser של uhidroot).
