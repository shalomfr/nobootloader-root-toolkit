# Oplus Multi Root — APK אחד ל‑CVE‑2026‑99491 ו‑CVE‑2026‑98260

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/touchscale/Oplus-Multi-Root |
| **גרסה** | `2.52-multi` (minSdk 31, targetSdk 35) |
| **חבילה** | `com.littlecodesauce.oplusroot` |
| **CVE** | CVE-2026-99491 (WACOM / uhidroot) + CVE-2026-98260 (Shark‑en runner / Timer) |
| **מכשירים** | OPPO / OnePlus / realme (לפי `uname -r` מלא) |
| **ערוץ הרשאה** | Shizuku **או** ADB אלחוטי מובנה באפליקציה (ללא Shizuku) |
| **תוצאה** | LKM של המנהל הנבחר נטען → root זמני עד reboot |
| **רישיון** | GPL‑2.0-only (חלקים GPL‑3.0) |

> ⚠️ **ריצה אחת ל‑boot.** קרנל פגיע עלול לגרום למסך צהוב, reboot או panic. השתמש רק במכשיר עם גיבוי. אחרי כשל או reboot באמצע — הפעל מחדש והאפליקציה תעבור אוטומטית למסלול ה‑CVE האחר הזמין.

## מה זה

APK שמריץ את שרשרות ה‑99491 או ה‑98260 כ‑`shell` (דרך Shizuku או ADB אלחוטי פנימי), ואז טוען את ה‑LKM של המנהל שנבחר. האפליקציה **לא** אורזת מנהל — צריך להתקין אחד מראש.

## שימוש

1. התקן מנהל SU נתמך (טבלה למטה).
2. הכן ערוץ הרשאה:
   - **Shizuku** — הפעל את השירות ואשר לאפליקציה.
   - **ADB אלחוטי** — לחץ "无线调试" (Wireless debugging) ובצע את תהליך קוד ההתאמה (ראה למטה).
3. בכרטיס הסטטוס לחץ "מנהל" — זיהוי אוטומטי או בחירה ידנית.
4. תחת "内核漏洞" בחר מסלול זמין ולחץ "一键提权" (הרשאה בלחיצה).
5. אמת: `su -c id`. בהצלחה האפליקציה פותחת את המנהל אוטומטית.

### ADB אלחוטי עם קוד התאמה (ללא Shizuku)

1. לחץ "无线调试", אשר הרשאות התראות ומכשירים סמוכים (ב‑Android 16+ גם "רשת מקומית").
2. האפליקציה פותחת את אפשרויות המפתחים ומפרסמת התראת "ממתין לקוד התאמה", וברקע מגלה את `_adb-tls-pairing._tcp` ו‑`_adb-tls-connect._tcp` ב‑mDNS.
3. באפשרויות מפתחים הפעל "Wireless debugging" → "Pair device with pairing code" — **השאר את הדיאלוג פתוח**.
4. הזן את קוד 6 הספרות בהתראה ושלח.
5. האפליקציה משלימה SPAKE2, מאתרת מחדש את פורט החיבור ומקימה ADB over TLS.

> פורט ההתאמה משודר רק כשהדיאלוג פתוח. לאחר ההתאמה שירות החיבור מופעל מחדש והפורט הישן מתבטל — האפליקציה מאתרת אותו מחדש. לחיצה ארוכה על הכפתור מאפשרת מילוי ידני של פורט התאמה, קוד ופורט חיבור.

## מנהלי SU נתמכים

| מנהל | חבילה |
|---|---|
| KernelSU | `me.weishu.kernelsu` |
| KernelSU Next | `com.rifsxd.ksunext` |
| BakaSU (לשעבר ReSukiSU) | `com.resukisu.resukisu` |
| SukiSU Ultra | `com.sukisu.ultra` |
| YukiSU | `org.rouyashiki.yukisu` |
| SukiSU Nova | `com.sukisu.nova` |
| FinaSU | `me.yuki.fina` |

הבחירה מועברת ל‑Shark runner, לשרשרת uhidroot/WACOM של 99491 ולמנוע ה‑Timer. זמינות בפועל תלויה ב‑runner של הדגם ובגרסת המנהל המותקנת. אם המודול נטען אבל `su` עדיין לא נוצר, האפליקציה מפעילה את המנהל וממתינה — היא **לא** מריצה `ksud install`.

## לוגים

"导出" (ייצוא) כותב לוג מלא ל‑`Download/OplusRootLogs/oplus-root-<time>.txt`. הכותרת כוללת גרסת אפליקציה, קרנל, מנהל, שם קוד דגם, שם מכשיר, Android/SDK וגרסת מערכת, יחד עם פלט Timer, 99491, שרשרת Shark ו‑`wadb.log`. המסך מקצר לוגים ארוכים — לתחקור יש להשתמש בייצוא.

## מגבלות

- **תלוי build** — כל ההתאמות לפי `uname -r` מלא; קרנל לא נכלל מוצג כ"לא נכלל" ולא ירוץ.
- **SPL/גרסת קרנל** — פרופילים חדשים דורשים יצירה מחדש (98260 דרך `bootprofile.rs`; 99491 דרך `WacomCalib`).
- **temp root** — reboot מנקה.
- **הפצה** — ההורדות מופנות דרך לוחות ביניים (lanzouq / mirrors); לאימות שלמות יש להשוות SHA‑256 של ה‑APK מול ה‑Release.

## מקורות

- https://github.com/touchscale/Oplus-Multi-Root
- https://github.com/kpgc10kai/Shark-en
- https://github.com/aapplle/uhidroot
- https://github.com/Zjns/CVE-2026-98260
- https://github.com/woshigenm/CVE-2026-99491
