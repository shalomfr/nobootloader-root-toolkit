# unisoc-su

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/Skorpion96/unisoc-su |
| **CVE** | CVE-2025-31710 (עיקרי); השראה: CVE-2022-47339, CVE-2022-47341 |
| **קטגוריה** | ניצול שירות יצרן לא מאובטח |
| **צ'יפסט** | Unisoc / Spreadtrum |
| **תאימות** | עד אנדרואיד 13 (כולל) |
| **סטטוס** | עובד על מכשירים לא מתוקנים |

## מה זה

שיטה שמנצלת את אפליקציית `com.sprd.engineermode` (EngineerMode) — שהיא לקוח מהימן של ה-socket `cmd_skt` — כדי להתחבר לשירות `cmd_services` שרץ כ-root. התוצאה: **root shell** ללא פתיחת bootloader וללא ביטול הגנות.

זה **לא** אקספלויט דרייבר גנרי. זהו ניצול של ממשק יצרן לא מאובטח:
- `com.sprd.engineermode` חושפת system shell (CVE-2025-31710).
- משם מתחברים ל-`cmd_skt` — abstract socket של השירות `cmd_services` שרץ כשורש.

## למה זה נעצר באנדרואיד 14

מאנדרואיד 14 הוסר ה-`sharedUserId` מאפליקציית EngineerMode, ולכן SELinux חוסם את הרצת הכלי `cli-pie`. במילים אחרות: **השיטה עובדת עד אנדרואיד 13**.

## הרכיבים

| רכיב | תפקיד |
|---|---|
| `com.sammy.systools` | אפליקציית עזר (מאת pascua28) |
| `cli-pie` (`cmd_services_client`) | לקוח שמתחבר ל-`cmd_skt` (מאת TomKing062) |
| `unisoc-su.sh` | סקריפט להרצת ה-shell |

## איך זה עובד — התהליך המדויק (לפי ה-README)

1. **הפעלת EngineerMode:** דרך `adb` או `shizuku rish` הרץ את `UnisocEngSyshell_Enabler_Script.sh` (נדרש רק במכשירים חדשים יותר).
2. **פתיחת האפליקציה:** בחייגן חייג `*#*#83781#*#*` כדי להפעיל את ה-Main Activity, ומשם היכנס ל-`Adb shell activity`.
3. **שתי שורות:** הזן:
   - בשורה אחת — הנתיב המלא ל-`cli-pie` (כולל ה-applet)
   - בשנייה — `setprop persist.sys.cmdservice.enable enable`
4. **תזמון:** לחץ "Start" **מהר ככל האפשר** — קודם על ה-`setprop`, ואז מיד על שורת ה-`cli-pie`. אם יצליח תראה `connected`.
5. **סגירה:** לחץ "End" על ה-`setprop`, מחק את הטקסט.
6. **מאזין:** הזן פקודת netcat להאזנה, למשל:
   ```
   nc -s 127.0.0.1 -p 1234 -L sh -l
   ```
7. **התחברות:** מהטרמינל (במכשיר או מהמחשב) התחבר חזרה:
   ```
   nc 127.0.0.1 1234
   ```
8. **הרצת הסקריפט:** לאחר החיבור, הרץ `source unisoc-su.sh` (מהמיקום בו שמרת אותו — חייב להיות נגיש ל-system shell). אם הכל נכון — תקבל **root shell**.

בנוסף קיימות גרסאות:
- **אופליין / system shell בלבד** (`unisoc-su-syshell-only-tut.sh`) — ללא adb/שיזוקו.
- **אפליקציית POC** עם כפתורים ואפשרות להתחברות אוטומטית.

## מגבלות חשובות

- **SELinux נשאר enforcing** — ה-root מוגבל להרצה ב-PATH של המערכת; לא ניתן לכבות SELinux.
- **השירות נכבה** אם אין לקוח מחובר (במכשירים חדשים) — לכן התזמון קריטי.
- **מקרה מיוחד:** CVE-2025-67264 — תיקון גרוע במכשירי Doogee חדשים שמאפשר את אותו הדבר.
- **ZTE חדשים:** Activity נעולה ל-userdebug/eng, או מוסתרת ב-build של user.
- **GhostRoot:** רכיב נלווה — ערוץ שליטה חשאי שנשאר ב-RAM ומקבל קלט מאפליקציה לא מיוחסת.

## שימוש

```bash
# דוגמה (בהתאם למדריך בריפו):
adb push unisoc-su.sh /sdcard/Documents/
adb shell sh /sdcard/Documents/unisoc-su.sh
```
> הפקודות המדויקות משתנות בין גרסאות; עקוב אחרי הסקריפט בריפו עצמו.

## מקורות

- https://github.com/Skorpion96/unisoc-su
