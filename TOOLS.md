# טבלת מאסטר — כלים ל-ROOT ללא bootloader

עודכן: 2026-12-20

## סקירה מהירה

| # | כלי | סוג | דורש מחשב? | דורש ADB? | שורד reboot? | קושי |
|---|---|---|---|---|---|---|
| 1 | mtk-su | אקספלויט דרייבר | לא | כן (או app) | לא (temp-root) | בינוני |
| 2 | unisoc-su | ניצול שירות יצרן | לא (יש מסלול אופליין) | לא הכרחי | לא | גבוה |
| 3 | GhostLock | אקספלויט קרנל | כן (לבנייה) | כן | לא (דורש KSU להמשך) | גבוה מאוד |

## פירוט

### 1. mtk-su

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/pikpikcu/mtk-su |
| **קטגוריה** | אקספלויט דרייבר יצרן |
| **צ'יפסט** | MediaTek (MTK) |
| **מנגנון** | בינארי יחיד שמנצל חולשה בדרייברים של MTK ומעלה את ה-shell ל-root |
| **יתרון** | פשוט להפעלה, בינארי אחד, ללא unlock |
| **חיסרון** | תלוי בגרסת קרנל/פאץ'; לא עובד על מכשירים עדכניים |
| **סטטוס** | תלוי מכשיר |

### 2. unisoc-su

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/Skorpion96/unisoc-su |
| **CVE** | CVE-2025-31710 (+ השראה מ-CVE-2022-47339) |
| **קטגוריה** | ניצול שירות יצרן לא מאובטח |
| **צ'יפסט** | Unisoc / Spreadtrum |
| **מנגנון** | ניצול `com.sprd.engineermode` כדי להתחבר ל-socket `cmd_skt` של השירות `cmd_services` שרץ כ-root |
| **תאימות** | עד אנדרואיד 13. מאנדרואיד 14 הוסר `sharedUserId` → SELinux חוסם |
| **יתרון** | יש מסלול אופליין ללא adb/שיזוקו |
| **חיסרון** | תהליך רב-שלבי עם תזמון קריטי; SELinux נשאר enforcing |
| **סטטוס** | עובד על מכשירים לא מתוקנים |

### 3. GhostLock (CVE-2026-43499)

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/NebuSec/CyberMeowfia/tree/main/IonStack/CVE-2026-43499 |
| **CVE** | CVE-2026-43499 (CVSS 7.8) |
| **קטגוריה** | אקספלויט קרנל לינוקס (futex-PI UAF) |
| **טווח פגיע** | Linux 2.6.39 – 7.1, עם `CONFIG_FUTEX_PI=y` |
| **תוקן ב** | 6.1.175, 6.6.140, 6.12.86, 6.18.27, 7.0.4 |
| **מנגנון** | UAF ב-`remove_waiter()` → dangling `rt_mutex_waiter` → stack reclaim → arbitrary R/W → patch `cred` + SELinux |
| **יתרון** | עובד גם על אנדרואיד 17; פורטים לקהילה להרבה מכשירים |
| **חיסרון** | הסתברותי, דורש offsets מדויקים לכל מכשיר, סיכון panic |
| **סטטוס** | exploit מלא פומבי |

## טבלת תאימות קרנל ל-GhostLock

| ענף | גרסה מתוקנת |
|---|---|
| 6.1.x | 6.1.175 |
| 6.6.x | 6.6.140 |
| 6.12.x | 6.12.86 |
| 6.18.x | 6.18.27 |
| 7.0.x | 7.0.4 |

## פורטים קהילתיים ל-GhostLock

| מכשיר | ריפו |
|---|---|
| Galaxy A17 (SM-A175F) | https://github.com/mobilehackinglab/ghostlock-a17 |
| Samsung (מגוון) — APK | https://github.com/BuSung-dev/Root-My-Galaxy |
| Galaxy S25 Ultra | https://github.com/BuSung-dev/CVE-2026-43499-S25U |
| OnePlus | https://github.com/JoinChang/ghostlock-oneplus |
| Redmi K40 (4.19) | https://github.com/alltechdev/ghostlock-cve-2026-43499-4.19-k40 |
| Amazon Fire TV 4K Max | https://github.com/R0rt1z2/GhostLock |
| Chromecast (sabrina) | https://github.com/k-o-n-t-o-r/ghostlock-sabrina |
| Honor 90 | https://github.com/anVzdGFtb25/GhostLock-Honor90-REA-AN00 |

> ⚠️ פורטים לא רשמיים — לא כולם מאומתים. העדף מקורות עם הוכחות root וקהילה פעילה.
