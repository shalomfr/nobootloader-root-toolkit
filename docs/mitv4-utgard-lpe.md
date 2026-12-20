# MiTV4 / Amlogic Mali-400 Utgard LPE (ללא CVE)

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/Yeuoly/mitv4-utgard-lpe (MIT) |
| **מחקר קודם (prior art)** | https://github.com/lr-m/RIPMaliUtgard (Luke / lr-m, פברואר 2026) |
| **מכשיר שנבדק** | Xiaomi MiTV4-ANSM0 / L50M5-AD (product `xmen`), Amlogic S905L2, Mali-400, Utgard DDK r6p1 |
| **מערכת** | Android 6.0.1, build `21.11.13.2897`, קרנל Linux 3.14.29 arm64 |
| **סוג** | חוסר אימות כתובת פיזית ב-`mali_mem_validation_check()` (נבנה כ-`return OK` ב-Amlogic) → GPU DMA לכל דף פיזי → כתיבה שרירותית |
| **CVE** | אין. המחקר טוען ש-`RIPMaliUtgard` כבר פרסם את אותו נתיב; זו דוגמה מאומתת + הרחבות |
| **שורד reboot?** | הפרימיטיב לא; אבל ה-`roothelper.sh` של הפורט **מתקין `su` עם setuid ב-`/system`** ומשנה properties, ולכן root נשאר עד הסרה ידנית |

> ⚠️ **מכשיר עתיק (Android 6, 2015–2016) בלבד.** הכתובות ספציפיות ל-firmware אחד; הרצה על build אחר עלולה לגרום ל-panic (`panic_on_oops=1`). אין CVE, וזה לא כלי למכשירים מודרניים. השתמש בזה רק על מכשיר בבעלותך.

## מה זה

זהו ניצול של דרייבר Mali-400 "Utgard" כפי שפורסם על ידי Amlogic. הפונקציה `mali_mem_validation_check()` בקוד של Amlogic נבנתה כ-`return _MALI_OSK_ERR_OK` (בגלל `#if 0`), כלומר **כל כתובת פיזית שהמשתמש מספק מתקבלת**. דרך `ioctl(MALI_IOC_MEM_BIND)` עם `BACKEND_EXTERNAL_MEMORY` מקבל המשתמש מיפוי GPU לכל דף פיזי, ומפעיל את מנוע הציור (PP) לכתיבה מבוקרת לזיכרון הקרנל.

האבחנה בין Amlogic ל-Arm: המאגר המקורי של Arm (למשל `superna9999/meson_gx_mali_450`) שומר על הבדיקה; ההרגרסה היא ב-driver של Amlogic ל-Utgard (r5p1/r6p1/r7p0/r10p0).

### פרימיטיב הכתיבה

- `/dev/mali` ו-`/dev/ion` הם `0666` במכשיר — כל אפליקציה יכולה לגשת.
- `src/gpu_arb_write.c` (32-bit helper) מקצה command buffer מ-ion דרך `MALI_IOC_MEM_BIND`, בונה fragment shader של 5 הוראות ו-render target descriptor, ומגיש `MALI_IOC_PP_START_JOB` (408 בייטים).
- השדה `pixel_format` קובע את רוחב הכתיבה. נמדד על חומרה:

| `pixel_format` | בתים שנכתבים | תוכן |
|---|---|---|
| `0x06` | **128** | אותו ערך 8-בייטי, חוזר על עצמו 16 פעמים (exact placement) |
| `0x09` | 16 | אפסים |
| `0x08` | 64 | 32-bit מוכפל |
| אחרים | 16–64 | דפוסי dither / קבועים |

- **Cache coherency:** כתיבת GPU למשתנים "קרים" (`selinux_enforcing`, `core_pattern`, `sys_call_table`) פועלת מיד, אבל משתנים "חמים" שנקראים בכל בדיקת הרשאה נשארים ב-cache של ה-CPU — לכן השלב האחרון חייב להיות כתיבת CPU דרך `memcpy` שהוסב.

### מ-GPU write ל-root

1. **16 מקומות פנויים ב-`sys_call_table`** — ב-arm64 כל entry הוא 8 בייטים. אינדקסים `[244..259]` הם `sys_ni_syscall` רצופים שאיש לא קורא; כתיבה אחת של 128 בייטים (`pixel_format 0x06`) ממלאת בדיוק את 16 המקומות.
2. **בוחרים את הטבלה לפי bitness** — תהליך 64-bit משתמש ב-`sys_call_table` ב-`.data`; תהליך 32-bit משתמש ב-`compat_sys_call_table` ב-`.text`. ה-helper שקורא לפונקציות הוא לכן בינארי aarch64.
3. **Bootstrap resolver** — כותבים ל-slots את `kallsyms_lookup_name`; `syscall(244, "name")` מחזיר כל סמל. כך `memcpy` (וגם `commit_creds` / `prepare_kernel_cred`) נפתרים בזמן ריצה, ורק קבוע אחד ספציפי ל-firmware נדרש: `kallsyms_lookup_name` + כתובת פיזית של `sys_call_table[244]`.
4. **Arbitrary read/write** — מחליפים את ה-slots ב-`memcpy`; `syscall` הופך ל-`memcpy(user, kernel, n)` או `memcpy(kernel, user, n)`.
5. **SELinux** — מאופסים 4 בייטים ב-`selinux_enforcing` (במכשיר: `0xffffffc0021697bc`), ואז `getenforce` → `Permissive`.
6. **Root** — כותבים ל-`core_pattern` את `|/data/local/tmp/roothelper.sh` וגורמים ל-crash של תהליך עם `RLIMIT_CORE` מתאים; הקרנל מריץ את ה-helper כ-uid 0 (`u:r:kernel:s0`). ה-helper מתקין `su` עם setuid ומאפשר adb over TCP. חלופה שנבדקה: `prepare_kernel_cred` → `commit_creds` דרך אותם slots.

## בנייה והרצה

```sh
# 32-bit helper (ion + מנוע כתיבה Mali)
arm-linux-gnueabihf-gcc -O1 -static -o gpu_arb_write src/gpu_arb_write.c

# 64-bit helper (syscall-table abuse)
aarch64-linux-gnu-gcc -O1 -static -o kfunc src/kfunc.c

# או עם zig
make zig
```

```sh
adb push gpu_arb_write kfunc run.sh roothelper.sh /data/local/tmp/
adb shell 'cd /data/local/tmp && chmod 755 gpu_arb_write kfunc run.sh roothelper.sh && ./run.sh'
```

אם ה-firmware שונה, אפשר לעקוף את שני הקבועים:

```sh
KLN_ADDR=ffffffc00...   # kallsyms_lookup_name בקרנל שלך
SLOT_PHYS=1f6f7a0       # הכתובת הפיזית של sys_call_table[244]
```

### שחזור (אם הרצת)

לפי ה-README, ה-helper משנה את `/system` ומגדיר properties:

```sh
setprop persist.adb.tcp.port ""
# אם הותקן su:
mount -o rw,remount /system && rm /system/xbin/su
```
(יש לבדוק את הנתיב המדויק לפני מחיקה.)

## מה נבדק ומה לא

- **נבדק:** Xiaomi MiTV4 `xmen` עם build `21.11.13.2897` (Android 6.0.1, kernel 3.14.29, S905L2) — uid 0 ו-SELinux permissive.
- **תנאי התאמה למכשיר אחר:** (1) דרייבר Utgard של Amlogic עם `mali_mem_validation_check()` מבוטל; (2) `/dev/mali` נגיש לתוקף; (3) אין TZASC/IOMMU שמבודד את הקרנל מ-DMA של ה-GPU.
- **לא נבדק:** מכשירים מודרניים עם Mali (Valhall/Bifrost/Immortalis) — זה דרייבר שונה לחלוטין.

## מגבלות וסיכונים

- **ללא CVE** — לא ידוע על CVE שתואם לשורש הבעיה; המחקר עצמו מציין ש-`RIPMaliUtgard` פורסם קודם. ייתכנו CVEs קשורים אחרים (CVE-2022-36449, CVE-2022-34830) שאינם אותו באג.
- **ספציפי ל-firmware** — כתובת שגויה של `kallsyms_lookup_name` או `sys_call_table[244]` תגרום כמעט בוודאות ל-panic.
- **שינוי מתמשך** — ה-`roothelper.sh` כותב ל-`/system` ומגדיר properties; זה לא temp-root טהור.
- **חומרה עתיקה** — לא רלוונטי לטלפונים מודרניים.

## מקורות

- https://github.com/Yeuoly/mitv4-utgard-lpe
- https://github.com/lr-m/RIPMaliUtgard
- https://android.googlesource.com/kernel/amlogic-tv-modules/mali-driver/+/7c6e2c22d0cb0e39e969e39bdc0398a2c2f205d9
- https://github.com/superna9999/meson_gx_mali_450
