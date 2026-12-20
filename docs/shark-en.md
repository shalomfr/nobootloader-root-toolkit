# Shark‑en — כלי‑על ל‑OnePlus / OPPO / realme עם שני מסלולי CVE

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/kpgc10kai/Shark-en (fork אנגלי) · upstream releases: https://github.com/Yunnijian/Shark-Releases |
| **גרסה** | 2.6.4 (stable בעת הבדיקה) |
| **CVE** | CVE-2026-99491 (WACOM / uhidroot, "WACOM chain") + CVE-2026-98260 (Shark runner / Timer) |
| **מכשירים** | OnePlus, OPPO, realme (הרשימה המדויקת לפי `uname -r` ב‑README) |
| **קדם‑תנאי** | `adb shell`; ערוץ הרשאה — Stellar או Shizuku |
| **מנהלי SU** | KernelSU, KernelSU Next, BakaSU, SukiSU Ultra, SukiSU Nova, YukiSU, FinaSU |
| **תוצאה** | LKM של המנהל נטען (late‑load) → root זמני עד reboot |
| **רישיון** | GPL‑3.0 |

> ⚠️ הכלי מצהיר במפורש על אי‑יציבות בחלק מהפרופילים: Find X9 Ultra (CPH2841, 6.12.69) — reboot אקראי במסלול 99491; vivo X300 Pro (V2502W, 6.12.81) — 25/28 ריצות boot קרות בלבד, וניסיון אחד panic‑ed. **אין לנסות שוב באותו boot — קודם cold reboot.** רק על חומרה שבבעלותך.

## מה זה

Shark‑en הוא fork אנגלי של Shark (upstream הסיר את מאגר המקור בנובמבר 2026 ומפרסם בינאריים בלבד ב‑`Shark-Releases`). ה‑fork ממשיך מהמקור האחרון שסונכרן (v2.5.1) ומעביר תכונות ופרופילים חדשים מתוך ה‑APK‑ים המפורסמים.

הזרימה: דרך **Stellar** או **Shizuku** האפליקציה מריצה את האקספלויט על המכשיר, משיגה הרשאות קרנל זמניות, וטוענת את ה‑LKM של המנהל שנבחר.

### שני מסלולי ה‑CVE

- **CVE-2026-99491** (WACOM / uhidroot) — למשל `6.12.69` (`g5fd…`, `g242…`, `gb1d…`), `6.6.118`, `6.1.157`, `6.18.21`. ה‑KCFI typeid ל‑6.1 נמדד: `0xc9803d90` (`handler->events`) ו‑`0xf756b983` (`handler->event`) — זהים ל‑6.6.
- **CVE-2026-98260** — runner מקורי לפי `uname -r` מלא, או מימוש Timer עצמאי ל‑6.6.118 / 6.12.69 / 6.18.21 / 6.1.157. בחלק מהדגמים קיים רק אחד מהשניים — מה שמוצג במסך הוא הקובע.

כל ההתאמות לפי **`uname -r` מלא**. קרנל שלא נכלל עדיין מוצג כ"לא נכלל ולא ירוץ".

## התקנה ושימוש

1. התקן מנהל SU תואם (ראה טבלה למעלה) — האפליקציה לא טוענת מודול בעצמה בלי מנהל.
2. התקן את `Shark-en_2.6.4` מ‑[Releases](https://github.com/kpgc10kai/Shark-en/releases/tag/Shark-en_2.6.4).
3. הפעל ערוץ הרשאה: **Shizuku** פעיל, או **Stellar** דרך האפליקציה.
4. במסך הבית בחר **מנהל** (root manager) ואת מסלול ה‑CVE הזמין.
5. הרץ, והמתן — לאחר טעינת המודול האפליקציה מפעילה את המנהל וממתינה ל‑`su`.

> אין להשתמש ב‑runner או ב‑offsets של מכשיר אחד עבור קרנל אחר. פרופיל הוא פר‑build.

## פרופילים שאינם stable

לפי ה‑README, **אין** להתייחס כ‑stable ל: Xiaomi Pad 8, POCO X8 Pro Max, OnePlus Pad Go 2 (ניסיוני 1/3).

## מגבלות

- **בקשות התקן חדשות סגורות** — ה‑fork לא מקבל פרופילים חדשים; עדכוני קרנל עתידיים רק ל: OnePlus 12, OnePlus 13, OnePlus 15, OnePlus 16, Find X9 Ultra.
- **תלוי מנהל** — זמינות שונה בין מנהלים; SukiSU Nova v3.0.0+ משתמש ב‑`ksud` בשם אקראי (`lib*.so`), BakaSU/ReSukiSU נושא `libksud.so` מובנה.
- **temp root** — reboot מנקה; אין התמדה, ואין הבטחת יציבות בקרנלים "ניסיוניים".

## מקורות

- https://github.com/kpgc10kai/Shark-en
- https://github.com/Yunnijian/Shark-Releases
- https://github.com/aapplle/uhidroot
- https://github.com/YuKongA/CVE-2026-98260
