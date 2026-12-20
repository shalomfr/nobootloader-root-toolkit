# No-Bootloader Root Toolkit

אוסף מתועד של כלים, אקספלויטים ומחקרים להשגת **ROOT באנדרואיד ללא פתיחת bootloader**.

- 🌐 **אתר הפרויקט:** https://unisocsu.github.io/nobootloader-root-toolkit/
- 💻 **ריפו:** https://github.com/unisocsu/nobootloader-root-toolkit

> **סטטוס הפרויקט:** עבודה בתהליך. הרשימה נבנית בהדרגה; כל ערך מתועד בקובץ נפרד עם מקור, תנאי תאימות ומדריך שימוש.

---

## ⚠️ הצהרה

התוכן כאן הוא למטרות **מחקר אבטחה, למידה ובדיקה על מכשירים בבעלותך בלבד**.
- שימוש בכלי root עלול לגרום ל-**אובדן נתונים, bootloop, Brick מלא**.
- שימוש על מכשיר שאינו שלך מהווה עבירה פלילית.
- אין אחריות לכל נזק. גבה לפני שאתה נוגע במשהו.

---

## מה זה "root ללא bootloader"?

רוב שיטות ה-root המודרניות דורשות `fastboot oem unlock` — פעולה שמוחקת את המכשיר, מבטלת אחריות, ולעיתים קרובות חסומה על ידי היצרן או המפעיל.

השיטות ברשימה הזו **עוקפות** את הצורך הזה, בדרך כלל באחת מאלה:

| גישה | תיאור |
|---|---|
| **אקספלויט בקרנל** | ניצול חולשת UAF / OOB בקרנל כדי להשיג קריאה/כתיבה ולשנות `cred` |
| **אקספלויט בדרייבר יצרן** | ניצול דרייברים ספציפיים ל-MediaTek / Unisoc / Qualcomm |
| **ממשק יצרן לא מאובטח** | שירות או socket שרץ כ-root וחושף הרצת פקודות |
| **temp-root → Magisk/KernelSU** | root זמני שמשמש להתקנת פתרון קבוע בלי unlock |

---

## רשימת הכלים

| # | כלי | קטגוריה | צ'יפסט / טווח | סטטוס | תיעוד |
|---|---|---|---|---|---|
| 1 | **mtk-su** | אקספלויט דרייבר יצרן | MediaTek | תלוי פאץ' בטחוני | [docs/mtk-su.md](docs/mtk-su.md) |
| 2 | **unisoc-su** | ממשק יצרן לא מאובטח (CVE-2025-31710) | Unisoc, עד אנדרואיד 13 | חסום מאנדרואיד 14 | [docs/unisoc-su.md](docs/unisoc-su.md) |
| 3 | **GhostLock (CVE-2026-43499)** | אקספלויט בקרנל (futex-PI UAF) | כל קרנל 2.6.39–7.1 עם `CONFIG_FUTEX_PI=y` | exploit פומבי מלא; תוקן בקרנלים עדכניים | [docs/cve-2026-43499-ghostlock.md](docs/cve-2026-43499-ghostlock.md) |

בנוסף ב-[TOOLS.md](TOOLS.md): **7 אקספלויטים היסטוריים** (Towelroot, Dirty COW, Dirty Pipe, CVE-2019-2215 ועוד) ושני **מחקרי N-day פתוחים** של NebuSec (CVE-2026-64560, CVE-2026-43074).

---

## מבנה הפרויקט

```
.
├── README.md              ← אתה כאן
├── TOOLS.md               ← טבלת מאסטר מלאה + היסטוריה + פורטים
└── docs/
    ├── index.html         ← אתר GitHub Pages
    ├── style.css
    ├── mtk-su.md
    ├── unisoc-su.md
    └── cve-2026-43499-ghostlock.md
```

---

## איך לקרוא ערך

כל קובץ תיעוד בנוי לפי אותו מבנה:

1. **מזהה** — שם, מקור, קטגוריה
2. **תאימות** — צ'יפסט, גרסאות אנדרואיד/קרנל, תנאי סף
3. **איך זה עובד** — מנגנון הניצול ברמה טכנית
4. **מדריך שימוש** — שלבים מדויקים
5. **מגבלות וסיכונים**
6. **סטטוס** — עובד / מיושן / מתוקן

---

## מקורות

- [NebuSec — IonStack Part II / III](https://nebusec.ai/research/ionstack-part-3/)
- [NebuSec/CyberMeowfia](https://github.com/NebuSec/CyberMeowfia)
- [Skorpion96/unisoc-su](https://github.com/Skorpion96/unisoc-su)
- [pikpikcu/mtk-su](https://github.com/pikpikcu/mtk-su)
