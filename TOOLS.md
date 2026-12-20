# טבלת מאסטר — כלים ל-ROOT ללא bootloader

עודכן: 2026-12-20

## סקירה מהירה

| # | כלי | סוג | דורש מחשב? | דורש ADB? | שורד reboot? | קושי |
|---|---|---|---|---|---|---|
| 1 | mtk-su | אקספלויט דרייבר | לא | לא הכרחי | לא (temp-root) | בינוני |
| 2 | unisoc-su | ניצול שירות יצרן | לא (יש מסלול אופליין) | לא הכרחי | לא | גבוה |
| 3 | GhostLock | אקספלויט קרנל | כן (לבנייה) | כן | לא (דורש KSU להמשך) | גבוה מאוד |

## פירוט

### 1. mtk-su

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/pikpikcu/mtk-su |
| **קטגוריה** | אקספלויט דרייבר יצרן |
| **צ'יפסט** | MediaTek (MT67xx, MT816x, MT817x, MT8183, MT6580) |
| **מנגנון** | בינארי יחיד שמנצל חולשה בעיצוב התוכנה של MTK ומעלה את ה-shell ל-root זמני |
| **יתרון** | פשוט להפעלה, בינארי אחד, ללא unlock |
| **חיסרון** | תלוי בגרסת קרנל/פאץ'; רלוונטי בעיקר ל-2019 ומטה |
| **סטטוס** | תלוי מכשיר; מתוקן ב-FW חדשים |
| **תיעוד** | [docs/mtk-su.md](docs/mtk-su.md) |

### 2. unisoc-su

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/Skorpion96/unisoc-su |
| **CVE** | CVE-2025-31710 (+ השראה: CVE-2022-47339, CVE-2022-47341) |
| **קטגוריה** | ניצול שירות יצרן לא מאובטח |
| **צ'יפסט** | Unisoc / Spreadtrum |
| **מנגנון** | ניצול `com.sprd.engineermode` כדי להתחבר ל-socket `cmd_skt` של השירות `cmd_services` שרץ כ-root |
| **תאימות** | עד אנדרואיד 13. מאנדרואיד 14 הוסר `sharedUserId` → SELinux חוסם |
| **יתרון** | יש מסלול אופליין ללא adb/שיזוקו |
| **חיסרון** | תהליך רב-שלבי עם תזמון קריטי; SELinux נשאר enforcing |
| **סטטוס** | עובד על מכשירים לא מתוקנים |
| **תיעוד** | [docs/unisoc-su.md](docs/unisoc-su.md) |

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
| **תיעוד** | [docs/cve-2026-43499-ghostlock.md](docs/cve-2026-43499-ghostlock.md) |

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
| **CVE-2022-0847 "Dirty Pipe"** | pipe-buffer overflow | קרנל 5.8+ (אנדרואיד 12+) | מתוקן |
| **CVE-2023-0386** | overlayfs Escalation | קרנל 5.11+; דורש unprivileged userns (לרוב כבוי באנדרואיד) | מתוקן |

## מחקרי N-day פתוחים (NebuSec, 2026)

| מחקר | טווח | קוד |
|---|---|---|
| **CVE-2026-64560** | LPE על Linux ו-Android | [CyberMeowfia/Ndays/Android-CVE-2026-64560](https://github.com/NebuSec/CyberMeowfia/tree/main/security-research/Ndays/Android-CVE-2026-64560) |
| **CVE-2026-43074** | LPE על Linux ו-Android | [CyberMeowfia/Ndays/Android-CVE-2026-43074](https://github.com/NebuSec/CyberMeowfia/tree/main/security-research/Ndays/Android-CVE-2026-43074) |

> סטטוס: מחקרי N-day פתוחים של NebuSec. **לא נבדקו לעומק** עבור הפרויקט — לפני הסתמכות, בדוק את הריפו וה-README שלהם.
