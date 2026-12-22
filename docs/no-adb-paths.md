# ערוצי root: אפליקציה, ADB/Shizuku, bootloader — ומה אפשר בלי ADB

המסמך מסביר את ההבדל בין דרכי ההרצה של כלי root בפרויקט, מה באמת אפשרי בלי כבל ADB, ואיפה הפערים. הוא לא מדריך לפריצת מכשיר נעול או לעקיפת FRP: כל הדברים כאן מיועדים למכשיר עובד שכבר הוגדר.

> **אזהרה.** כל ניצול root עלול להיכשל באמצע, לגרום ל-kernel panic, ל-bootloop או לאובדן נתונים. root זמני נעלם ב-reboot. אין כאן הבטחת תאימות — צריך build/offsets מדויקים ומנהל SU תואם.

---

## 1. ארבעת הערוצים

השדה `channel` בקטלוג (`tools.json`) ובמנוע ה-Finder מתאר **מה נדרש כדי להריץ את הכלי**, לא אם המכשיר פגיע:

| `channel` | משמעות | דוגמאות בפרויקט | הערות |
|---|---|---|---|
| `app` | אפליקציה בלבד, בלי ADB/Shizuku/מחשב | DirtyFrag/DFRoot, Sesame, unisoc-su, mtk-su | root בדרך כלל זמני; דורש התאמת KMI/build |
| `adb` | נדרש shell: ADB בכבל, ADB אלחוטי או Shizuku | GhostLock, DirtyWrap, RebirthRoot, CVE-2026-98260/99491/64560, FFWheel, Shark-en, Oplus Multi Root, MiTV4 | לרוב uid 2000 (`shell`), לא root |
| `bootloader` | נדרש bootloader פתוח (Odin/fastboot + Magisk או קרנל מותאם) | Magisk/Odin (מחוץ לקטלוג הכלים) | הנתיב העמיד ביותר, אבל מוחק נתונים ומפעיל Knox |
| `none` | לא ערוץ root: מחקר, PoC חלקי או כלי עזר | Bad Epoll, Adreno PoC, ניתוחי CVE-2026-64560, RIPMaliUtgard | לא מניב root בפני עצמו |

ה-Finder מסנן לפי הערוץ (`docs/finder.html` → "ערוץ root"), וגם האפליקציה מציגה את הערוץ בכל כלי. סינון `app` מציג רק כלים שלא דורשים shell — אבל **לא** מבטיח שאחד מהם תומך בקרנל שלכם.

---

## 2. מה נחשב "בלי ADB"?

"בלי ADB" יכול להתכוון לשלוש רמות שונות:

1. **בלי כבל ובלי מחשב** — אין USB ואין `adb` על מחשב. ADB אלחוטי (Wireless debugging, Android 11+) או אפליקציות כמו LADB יכולות לפתוח shell על המכשיר עצמו, אבל הן עדיין דורשות הפעלה ידנית של אפשרויות מפתחים והתאמה מחדש לאחר כל reboot (לרוב).
2. **בלי shell בכלל (uid 2000)** — הכל רץ מתוך אפליקציה רגילה (`untrusted_app`). זה מה ש-`channel: app` מתאר. גם Shizuku לא נחשב כאן, כי הוא מספק ללקוח את ה-shell של uid 2000.
3. **בלי OEM unlock / bootloader** — לא נוגעים ב-bootloader. זה המצב של רוב המכשירים עם אחריות/Knox/FRP.

הבחנה חשובה: **אפליקציה לא יכולה לפתוח shell בעצמה.** אפליקציה יכולה רק להריץ קוד בתוך ה-UID שלה (`untrusted_app`, SELinux domain נפרד). לכן "פורט לאפליקציה" של שרשרת שדורשת shell משמעו לרוב שמישהו כתב מחדש את ה-exploit שירוץ ללא shell — לא שפשוט עוטפים את הבינארי ב-APK.

---

## 3. GhostLock — למה הוא דורש ADB

GhostLock (CVE-2026-43499) מותקן כך שהשרשרת הרשמית מתחילה מ-`adb shell`:

- ה-`su` מותקן תחת `/apex/com.android.virt/bin/su`,
- הלקוח נמצא ב-`/data/local/tmp/su`,
- הדמון מאזין ל-`/data/local/tmp/temp_su.sock` **בתוך ה-mount namespace של `adbd`**,
- `RootDetector` ממשיך לדווח "אין root" כי הוא לא רואה את המיקום הזה.

מכאן שאי אפשר "להמיר" את זה לאפליקציה פשוט על ידי העתקת קבצים: אפליקציה לא יכולה לכתוב ל-`/data/local/tmp`, `/data` הוא `nosuid`, ו-`untrusted_app` נדחה על `shell_data_file`. גם `su` סטטי לא עובד — פירוט מלא ב-[`cve-2026-43499-ghostlock.md`](cve-2026-43499-ghostlock.md) ובבדיקות הפרויקט (`test_no_static_setuid_su_is_packaged_or_claimed`).

מה כן קיים בערוץ `app` תחת אותה משפחה: פורטים כאפליקציה כמו Root-My-Galaxy או UniRoot. הם לא "GhostLock הרגיל" — הם מימוש/עטיפה שונים, וכל אחד מהם דורש אימות מול ה-build המדויק.

---

## 4. DirtyFrag / DFRoot — הניצול היחיד בפרויקט שרץ מאפליקציה בלבד

DirtyFrag (CVE-2026-43284) הוא המשפחה המרכזית של `channel: app`:

1. page-cache write דרך XFRM/ESP (AES-CBC) מ-page-cache,
2. shellcode ב-`libc++.so` שהופך ל-root זמני,
3. `dfroot.ko` (מודול קרנל) → `selinux_state` ל-permissive,
4. `ksud` late-load של מנהל ה-SU.

מה שצריך כדי שזה יעבוד:

- קרנל פגיע ל-CVE-2026-43284,
- מנהל SU עם `libksud.so` (ב-Samsung: [`diabl0w/KernelSU`](https://github.com/diabl0w/KernelSU)),
- `dfroot.ko` תואם ל-KMI ול-build (טבלת ה-KMI ב-`docs/dirtyfrag.md`),
- מזל: כשל באמצע → reboot.

**הפער ל-Android 11 Exynos (קרנל 4.14 / 5.4):** טבלת ה-KMI המתועדת של DirtyFrag מתחילה ב-`android12-5.10` ועד `android17-6.18`. קרנלי 4.14 ו-5.4 של Exynos (Android 11) אינם מכוסים ישירות, ואין בפרויקט פורט מוכן לאפליקציה שמריץ את המשפחה הזו עליהם. מי שרוצה לנסות בכל זאת צריך פורט ייעודי (offsets, מודול, התאמה ל-RKP/KDP/DEFEX של Samsung) — וזה מחקר, לא "התקנה".

---

## 5. ADB אלחוטי / Shizuku — "בלי כבל" אבל לא "בלי shell"

אם המכשיר עובד ואפשר להפעיל אפשרויות מפתחים:

- **Wireless debugging** (Android 11+): מפעילים במסך אפשרויות מפתחים, מזינים קוד שיוך; אחרי reboot לרוב צריך לחדש.
- **LADB / אפליקציות דומות**: מריצות `adb` מקומית על המכשיר ומאפשרות פקודות shell בלי מחשב.
- **Shizuku**: אפליקציות שצורכות הרשאת shell (uid 2000) דרך ממשק Shizuku. הוא עצמו צריך להתחיל דרך ADB/אלחוטי (או root) אחרי כל reboot.

כל אלה מספקים uid 2000 (`shell`) — לא root. הם כן פותחים את שער ה-`adb` של GhostLock, DirtyWrap, CVE-2026-98260/99491/64560, FFWheel, Shark-en, Oplus Multi Root וכו'. לכן בקטלוג הם מסומנים `channel: adb`, גם אם אין צורך בכבל USB.

הערה: ב-Samsung חלק מהגדרות המפתחים/מצב Knox עלולות להיות מוגבלות, והתחברות אלחוטית דורשת את אותו Wi-Fi. זה לא פתרון קסם למכשיר בלי אפשרויות מפתחים.

---

## 6. bootloader + Magisk/Odin — הנתיב העמיד, ולמה הוא מחוץ לתמונה כאן

זה הנתיב היחיד שמניב root קבוע (עד הסרה ידנית):

1. פתיחת OEM unlock (מאפסת את המכשיר; Knox נדלק),
2. Odin/flash של boot/AP עם Magisk (או קרנל מותאם),
3. Magisk manager מתקין את ה-root.

מגבלות:

- **מוחק את כל הנתונים** בפתיחה,
- מפעיל Knox (0x1) ולעיתים מבטל תכונות (Samsung Pay, Secure Folder, חלק מהבנקאות),
- במכשיר עם FRP/חשבון מחובר, איפוס כפוי עלול להציב מסך FRP — ולכן זה **לא** מסלול למי שמנסה לפתוח מכשיר נעול; הפרויקט לא עוסק בכך,
- מכשירים מסוימים (לא מעט דגמי Exynos/Android 11) לא מאפשרים OEM unlock בפועל.

לכן `bootloader` מופיע בטבלת הערוצים, אבל אינו מומלץ כברירת מחדל ואינו נכלל כ"פתרון" למכשיר עם FRP.

---

## 7. איך להחליט

- **יש לך מחשב/ADB או Shizuku פועל?** ← ערוץ `adb`: GhostLock, DirtyWrap, RebirthRoot, CVE-2026-98260/99491/64560 לפי build. עדיין זמני, עדיין דורש offsets מדויקים.
- **אין כבל ואין אפשרויות מפתחים, bootloader נעול?** ← רק ערוץ `app`: DirtyFrag/DFRoot/Sesame ופורטים תואמים. בדקו קודם שה-KMI וה-build בטבלה; אם הקרנל 4.14/5.4 ואין פורט מתועד — **אין פתרון מוכן בפרויקט**. אפשר להישאר בלי root, או לבדוק ADB אלחוטי אם אפשרויות מפתחים זמינות.
- **צריך root קבוע ומקבל איפוס/Knox?** ← bootloader + Magisk/Odin (אם OEM unlock זמין). זה לא נוגע ל-FRP; מכשיר עם FRP לא נפתח בדרך הזו.
- **כלי שמשויך ל-`none`?** ← מחקר/PoC, לא ערוץ root. אפשר לקרוא, לא להסתמך עליו כ"root לאנדרואיד".

---

## 8. קישורים

- [`cve-2026-43499-ghostlock.md`](cve-2026-43499-ghostlock.md) — GhostLock, ADB, ולמה `su` סטטי לא עובד.
- [`dirtyfrag.md`](dirtyfrag.md) — DirtyFrag/DFRoot, טבלת KMI ודרישת Samsung.
- [`kernel-build-samsung.md`](kernel-build-samsung.md) — איתור מקור GPL, חילוץ config, vermagic/MODVERSIONS.
- [`finder.html`](finder.html) — סינון לפי ערוץ root.
