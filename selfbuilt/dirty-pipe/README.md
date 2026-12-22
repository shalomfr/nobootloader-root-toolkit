# DeepPipe — dirty-pipe/ — CVE-2022-0847 (Dirty Pipe) — בינארים שאנחנו בנינו

> **ריפו קנוני + APK (כפתור אחד: "הקנה SU לכל האפליקציות"):**
> https://github.com/unisocsu/deeppipe — שם גם ה-Releases (`v1.0.0`).

> **שם הקוד: DeepPipe** — מחווה ל-**DeepSeek V4.1 Flash**, ה-LLM שעבד על הפיתוח:
> לקח את ה-PoC הבסיסי של Dirty Pipe (CVE-2022-0847) — סקריפט שמוכיח את הבאג במערכת
> ההפעלה — והפך אותו לכלי שימושי שמאפשר **su לכל אפליקציה** במכשיר.
> שם חלופי שהוצע (ונפסל): **SU-pernova**.

> ⚠️ **לקריאה לפני הרצה.** הכלים כאן מיועדים למחקר/בדיקה על מכשירים בבעלותך.
> טווח הקרנלים הוא 5.8–5.16 **לא מתוקן** (התיקון נכנס ב-5.16.11/5.15.25/5.10.102
> ובאנדרואיד ב-SPL של אפריל 2022 — כלומר ברוב המוחלט של המכשירים הקיימים הכלי פשוט
> לא יעבוד). פורט שגוי או הרצה על קרנל מתוקן לא יזיקו — הפרימיטיב פשוט לא יופעל.

## מה יש כאן

| קובץ | מה זה |
|---|---|
| `runas-su/` | **הבינארי שלנו** — שרשרת "su לכל אפליקציה" (Dirty Pipe → run-as → daemon root על socket) למכשירים עם SELinux כבוי/permissive מראש |
| `LICENSE` | GPL-2.0 (כולל הקרדיט ל-PoC המקורי של Max Kellermann ול-`dirtypipez` של blasty) |

הבינארים (לא ב-git, רק ב-Releases): `runas-su-aarch64-static`,
`dirtypipe-fullroot-aarch64-static`, `dirtypipe-fullroot-x86_64-static`.

## HASHS (לבדוק לפני הרצה!)

```
runas-su-aarch64-static
  492E61FBC2257630B73513D68774901C1FF9B5297575E058322C4AE662D93D5A
dirtypipe-fullroot-aarch64-static
  C18D1DC160A4D9576E3C268C4AA9446140D7509CAF6A2EB16F806E75ABFD4F41
dirtypipe-fullroot-x86_64-static
  1AB32882032389B9DAECF9A9A6132773ED2DF146B9F6A1C78D3C7ADE040F378D
```

## runas-su — איך משתמשים

**הנחות יסוד (שלושתן יחד):**
1. קרנל 5.8–5.16 **לא מתוקן** (Dirty Pipe).
2. SELinux **Disabled/Permissive** מראש (נפוץ במכשירים סיניים תקציביים:
   `ro.build.selinux=0` או builds של userdebug/permissive — head units, TV boxes, דגמים זולים).
3. `run-as` קיים ו-setuid (בדיקה: `adb shell ls -l /system/bin/run-as`).

**שימוש:**
```bash
adb push runas-su-aarch64-static /data/local/tmp/
adb shell chmod 755 /data/local/tmp/runas-su-aarch64-static
adb shell /data/local/tmp/runas-su-aarch64-static /system/bin/run-as 5557
# הצלחה: ה-daemon מאזין על 127.0.0.1:5557
adb shell /data/local/tmp/runas-su-aarch64-static --client 5557   # root shell
# כל אפליקציה יכולה להתחבר ל-127.0.0.1:5557 (שום sepolicy לא חוסם כש-SELinux כבוי)
```

**מה זה עושה:** כותב daemon ל-`/data/local/tmp/ssrv`, מזריק stub (<4KB, מגבלת
העמוד של Dirty Pipe) ל-`/system/bin/run-as`, מריץ אותו (euid 0, SELinux כבוי),
ה-stub מקפיץ את ה-daemon שמאזין על 127.0.0.1, ומשחזר את run-as.

**מגבלות (אל תדלג):**
- **לא עובד על אנדרואיד עם SELinux enforcing** — ה-domain `runas` לא יכול לכבות
  SELinux (`security:setenforce` חסום), ואין R/W של קרנל מ-Dirty Pipe.
- **לא עובד על קרנל < 5.8** או מתוקן.
- **זמני** — אחרי reboot הכול נעלם (הכתיבה ל-page cache בלבד).
- בעצם בכל מכשיר שמקיים את התנאים — ה-root הוא **של ה-daemon**: כל אפליקציה
  שמתחברת ל-127.0.0.1:5557 מקבלת root shell. זה גם סיכון: מי שלא מכיר את הפתח
  לא ינצל, אבל מי שכן — מנצל. נקה אחרי השימוש (`killall ssrv` / reboot).
- כלים אלה **לא מסירים FRP**, לא פותחים bootloader, ולא קשורים לעקיפת נעילות חשבון.

## dirtypipe-fullroot — גרסת root מלא (לינוקס)

עבור **לינוקס** (לא אנדרואיד) עם קרנל 5.8–5.16 לא מתוקן: חוטף בינאירי setuid
ומריץ root shell מלא. דורש בינאירי setuid קיים במערכת:
```bash
./dirtypipe-fullroot-x86_64-static /usr/bin/mount   # x86_64 לינוקס
./dirtypipe-fullroot-aarch64-static /usr/bin/mount  # aarch64 לינוקס
rm -f /tmp/sh                                       # ניקוי
```

## בנייה מקומית

נדרש [zig](https://ziglang.org/) 0.13+ (צולב). מתוך `runas-su/`:
```bash
python build_runasu.py <נתיב-ל-zig.exe> .
```
פירוט בנייה נוסף ב-`docs/dirty-pipe.md`.

## רישיון וקרדיט

- פרימיטיב Dirty Pipe: PoC של **Max Kellermann** (GPL-2.0), dirtypipe.cm4all.com.
- גרסת ה-SUID-hijack (`dirtypipez`): **blasty** (GPL-2.0), 2022-03-07;
  fork: EagleTube/CVE-2022-0847.
- `stub.c`, `ssrv.c`, `runas_su.c` — שלנו (GPL-2.0, ר' `LICENSE`).
