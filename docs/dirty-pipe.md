# Dirty Pipe (CVE-2022-0847) — תיעוד

| שדה | ערך |
|---|---|
| **CVE** | CVE-2022-0847 ("Dirty Pipe") |
| **מקור** | PoC: Max Kellermann · SUID-hijack (`dirtypipez`): blasty · fork: EagleTube/CVE-2022-0847 |
| **סוג** | pipe-buffer overflow → כתיבה ל-page cache של קבצים קריאה-בלבד |
| **טווח קרנלים** | 5.8 – 5.16.x |
| **סטטוס** | **מתוקן** — 5.16.11 / 5.15.25 / 5.10.102, ובאנדרואיד ב-SPL של אפריל 2022 |
| **קטגוריה** | אקספלויט קרנל / file-write primitive |

> ⚠️ **למחקר ובדיקה על מכשירים בבעלותך בלבד.** הפרימיטיב לא "מתפוצץ" על קרנל
> מתוקן (הוא פשוט לא מופעל), אבל כל שרשרת שמשתמשים בו צריכה להיבחן: הרצה לא נכונה
> עלולה לקרוס תהליכים. לא קשור לעקיפת FRP או נעילות חשבון.

## שם הקוד: DeepPipe

שם הקוד של הבינארים selfbuilt כאן הוא **DeepPipe** — מחווה ל-**DeepSeek V4.1 Flash**,
ה-LLM שעבד על הפיתוח: לקח את ה-PoC הבסיסי של Dirty Pipe (CVE-2022-0847) — סקריפט
ראשוני שמוכיח את הבאג במערכת ההפעלה — והפך אותו לכלי **שימושי** שמאפשר **su לכל
אפליקציה** במכשיר. שם חלופי שהוצע (ונפסל): **SU-pernova**.

## מה זה

באג ב-`pipe_buffer.flags` (לא מאותחל) שנעשה ניתן לניצול מ-`f6dd975583bd`
("pipe: merge anon_pipe_buf*_ops") ב-5.8. התוצאה: תהליך לא-מורשה יכול **לכתוב
לתוכן של קבצים** שהוא רשאי לקרוא — גם read-only, גם immutable, גם על מחיצה ro —
באמצעות השארת הדגל `PIPE_BUF_FLAG_CAN_MERGE` ב-pipe ריק:

1. ממלאים pipe ומרוקנים אותו (הדגלים נשארים).
2. `splice` בית אחד מהקובץ לפני ה-offset (מוסיף הפניה לדף, בלי לאתחל את ה-flags).
3. `write` מתמזג לתוך ה-page cache של הקובץ — **מבלי לעבור דרך הרשאות כתיבה**.

מגבלות הפרימיטיב: ה-offset לא יכול להיות על גבול עמוד (נדרש בית לפני), והכתיבה
לא יכולה לחצות גבול עמוד.

## מה זה נותן — ומה לא

- **נותן**: החלפת תוכן של קבצים (בזיכרון/פייג' קאש). לא שורד reboot.
- **לא נותן**: root, כתיבת זיכרון קרנל, שינוי הרשאות מדיניות, או `su`.

כדי להגיע מ"החלפת קבצים" ל-root צריך **שרשרת** — וזה תלוי בפלטפורמה:

### לינוקס (desktop/server) — root מלא, חד-שלב

| גרסה | מנגנון |
|---|---|
| `dirtypipe-fullroot-x86_64-static` | חוטף בינאירי setuid (בעזרת matroshka ELF), מטיל `/tmp/sh` (setuid 04755), מריץ → root shell |
| `dirtypipe-fullroot-aarch64-static` | אותו דבר — payload arm64 שנבנה על ידינו (המקור של blasty הוא x86_64) |

הרצה: `./dirtypipe-fullroot-x86_64-static /usr/bin/mount` (כל בינאירי setuid).
דורש בינאירי setuid קיים במערכת, קרנל 5.8–5.16 לא מתוקן.

### אנדרואיד (enforcing) — למה זה לא נותן root

שרשרת ה-SUID-hijack נשברת באנדרואיד בכל חוליה עצמאית:

1. **אין בינאירי setuid-root ב-user builds** — הרשאה באנדרואיד עוברת דרך services
   (`init` מרים process עם `user root` + domain), לא דרך ביטי setuid. היוצא-מן-הכלל
   היחיד הוא `/system/bin/run-as` (setuid, מוגבל ל-apps debuggable).
2. **`/data` מותקן `nosuid`** — גם `chmod 4755` על קובץ שם לא מרים כלום.
3. **אין `/tmp` בעולם-כתיבה** — ה-"drop setuid shell" נכשל ברמת הקובץ.
4. **`exec` קובע domain לפי תווית הקובץ, לא לפי ה-uid** — אפילו הדרסת run-as
   ממירה אותך ל-`u:r:runas:s0`, domain צר (setuid + transition לאפליקציות debuggable).
5. **כיבוי SELinux חסום**: `security:setenforce` לא ברשימת ה-allow של `runas`
   (`avc: denied { setenforce }`), ו-Dirty Pipe הוא פרימיטיב קבצים — אין R/W קרנל.
6. **הכתיבה היא page-cache בלבד** — לא שורדת reboot, ולכן אי-אפשר לבנות שרשרת
   "קובץ ש-init מריץ ב-boot".

### אנדרואיד עם SELinux כבוי/permissive — runas-su (מה שבנינו)

כשהמכשיר מגיע עם SELinux Disabled/Permissive (תופעה אמיתית ומוכרת במכשירים
סיניים תקציביים: `ro.build.selinux=0`, builds של userdebug/permissive — head units,
TV boxes, דגמים זולים), החומות 4–6 נופלות, ונשארת הדרך הבאה:

```
runas-su-aarch64-static /system/bin/run-as [port]
  1. כותב daemon root ל-/data/local/tmp/ssrv
  2. מזריק stub (<4KB) ל-run-as (מגבלת העמוד של Dirty Pipe)
  3. מריץ run-as → stub (euid 0) → execve ל-daemon → מאזין על 127.0.0.1:port
  4. משחזר את run-as
  5. כל אפליקציה מתחברת ל-127.0.0.1:port → root shell
```

מגבלות: דורש **גם** Dirty Pipe (5.8–5.16 לא מתוקן) **וגם** SELinux כבוי/פרומיסיב
— שניהם יחד; זמני (reboot מפסיק הכול); `run-as` חייב להתקיים כ-setuid.

## בינארים (Releases)

**ריפו נפרד של DeepPipe:** https://github.com/unisocsu/deeppipe
(Release `v1.0.2` — הבינארים + ה-APK.)

| קובץ | מה זה | SHA-256 |
|---|---|---|
| `DeepPipe-v1.0.2.apk` | **APK — כפתור אחד: "הקנה SU לכל האפליקציות"** (arm64-v8a + x86_64, debug-signed) | `9692870731...797` |
| `runas-su-aarch64-static` | "su לכל אפליקציה" למכשירי SELinux-off | `BA579F054F...0401` |
| `runas-su-x86_64-static` | אותה שרשרת ל-x86_64 (Android-x86/VM/לינוקס) | `C5F3110D4C...BB22` |
| `ssrv-aarch64-static` / `ssrv-x86_64-static` | ה-daemon (root TCP shell, מיישר uid/gid ל-0) | `BB58ECF982...D3AF` / `766C1CAEAF...5CB7` |
| `dirtypipe-fullroot-aarch64-static` | root מלא (לינוקס aarch64, SUID-hijack) | `C18D1DC160...FD4F41` |
| `dirtypipe-fullroot-x86_64-static` | root מלא (לינוקס x86_64, SUID-hijack) | `1AB3288203...0F378D` |

### אימות

`dirtypipe-fullroot-x86_64-static` **נבדק בהצלחה** ב-QEMU 11.2 (TCG) על Alpine 3.14.0 virt,
קרנל `5.10.43-0-virt` (לא מתוקן): הרצה מ-`nobody` (uid 65534) → shell עם `uid=0(root)`;
hash `/bin/bbsuid` לפני/אחרי זהה; `/tmp/sh` הוסר. `dirtypipe-fullroot-aarch64-static` וה-APK
טרם נבדקו על חומרה.

**בדיקת `runas-su` (Phase 2):** בסביבה זהה, כ-`nobody` מול SUID, השרשרת רצה (stub → euid 0 →
`ssrv` על `127.0.0.1:5557` → שחזור SUID זהה) אבל הלקוח קיבל `nobody`: `ssrv` השאיר את ה-**real
uid** של הקורא, ולכן shells/applets מזהים `ruid != euid` ומורידים הרשאות. ב-v1.0.2 `ssrv` מיישר
`setgroups(0)/setgid(0)/setuid(0)` לפני fork, וגם `--client` מטפל ב-EOF של stdin (`shutdown(SHUT_WR)`).
**התיקון טרם נבדק** (נדרשת הרצה חוזרת של אותו טסט קפדני).

### ה-APK — כפתור אחד

`DeepPipe-v1.0.2.apk` (debug-signed, arm64-v8a + x86_64): "בדיקת התאמה" (קרנל + SELinux),
"הקנה SU לכל האפליקציות" (מריץ `librunas.so` מ-`nativeLibraryDir`), "בדיקת חיבור (id)".
זרימה: Dirty Pipe → מזריק stub ל-`/system/bin/run-as` → מריץ (euid 0 כי SELinux כבוי) →
`execve` ל-daemon שנכתב ל-`filesDir/ssrv` → מאזין על `127.0.0.1:5557` → משחזר run-as.

למה זה עובד: אנדרואיד **לא** מציבה `PR_SET_NO_NEW_PRIVS` לתהליכי אפליקציה (AOSP
`com_android_internal_os_Zygote.cpp`: "breaks SELinux domain transition"), ולכן exec של
run-as מתוך אפליקציה כן יורש euid 0 — **אבל רק כש-SELinux לא אוכף**. על enforcing —
ה-APK יציג "לא יעבוד". אזהרה: כשה-daemon פועל, כל אפליקציה שמתחברת ל-`127.0.0.1:5557`
מקבלת root shell; נקה אחרי בדיקה (`killall ssrv` / reboot).

## מקורות ובנייה

- מקורות: [`selfbuilt/dirty-pipe/`](../selfbuilt/dirty-pipe/) — `runas-su/` (שלנו),
  `dirtypipez.c` (blasty/EagleTube), `build_runasu.py` (בנייה עם zig כצולב).
  **מקור קנוני + APK:** https://github.com/unisocsu/deeppipe (תיקיית `app/`).
- פרימיטיב: https://dirtypipe.cm4all.com/ · https://github.com/maxkellermann/dirtypipe
- רישיון: GPL-2.0 (ר' `selfbuilt/dirty-pipe/LICENSE`).
