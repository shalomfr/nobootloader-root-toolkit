# mtk-su

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/pikpikcu/mtk-su |
| **גרסה אחרונה** | r20 (28.12.2019) |
| **קטגוריה** | אקספלויט דרייבר יצרן |
| **צ'יפסט** | MediaTek (MT67xx, MT816x, MT817x, MT8183, MT6580 ועוד) |
| **סוג** | בינארי יחיד (arm / arm64) |
| **סטטוס** | עובד על מכשירים ישנים שתוקנו ב-FW חדש — לא רלוונטי למכשירים מודרניים |

## מה זה

כלי שיצא ב-2019 (במקור עבור Amazon Fire HD) ומנצל חולשה בעיצוב התוכנה של MediaTek כדי להשיג **root זמני** — shell עם uid 0, بدون צורך ב-unlock bootloader או בסוללת root שהותקנה מראש.

ה-README מתאר אותו כ"כמו להריץ `su`, אבל בלי להתקין `su`". במכשירים מסוימים אפשר להשתמש בו כנקודת קפיצה להתקנת מנהל root קבוע.

## דרישות (לפי ה-README)

- מכשיר מבוסס MediaTek MT67xx / MT816x / MT817x (ולפי הרשימה המאושרת גם נוספים)
- או **מחשב עם ADB** או **אפליקציית טרמינל** במכשיר
- הקרנל לא מוקשח נגד החולשה (יצרנים מסוימים מוסיפים הגנות)

## מדריך שימוש (ADB)

1. הורד את ה-zip של `mtk-su` וחלץ — יש תיקיות `arm` ו-`arm64`.
   - `arm64`: קרנל 64-bit ו-userspace 64-bit
   - `arm`: userspace 32-bit על קרנל 64-bit או 32-bit
2. דחוף את הבינארי:
   ```bash
   adb push mtk-su /data/local/tmp/
   adb shell
   cd /data/local/tmp
   chmod 755 mtk-su
   ```
3. הרץ:
   ```bash
   ./mtk-su
   ```
   אמור לקחת שנייה-שתיים. אם נתקע — `Ctrl+C`.
4. אם הצליח — תקבל shell עם `UID: 0` ו-`selinux: permissive` (פרומפט `#`).

### אפשרויות שימושיות

| דגל | משמעות |
|---|---|
| `-c <command>` | הרץ פקודה כ-root (ברירת מחדל: `/system/bin/sh`) |
| `-v` | פלט מפורט לדיבאג |
| `-s` | הדפס את טבלת הסמלים של הקרנל |
| `-Z <context>` | הרץ shell ב-SELinux context אחר (למשל `u:r:logd:s0`) |

> אם לא מגיעים ל-`UID: 0` — הקלד `exit` ונסה שוב; לפעמים נדרשים כמה ניסיונות.

## אזהרות

- **Android 6+:** `dm-verity` כנראה פעיל. `remount` של `/system` ייכשל, וכפייה תגרום ל-`dm-verity` — המכשיר עלול להפוך לבלתי שמיש עד שחזור המחיצה.
- **root זמני** — נעלם בריסטארט.
- מכשירים מסוימים (Vivo, Huawei/Honor מ-Android 8+, חלק מ-Oppo, Samsung MTK) דווחו כבעייתיים.

## מקורות

- https://github.com/pikpikcu/mtk-su
- XDA: https://forum.xda-developers.com/android/development/amazing-temp-root-mediatek-armv8-t3922213
