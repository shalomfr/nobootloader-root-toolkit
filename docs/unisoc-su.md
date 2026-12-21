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

## באפליקציית ה-companion

האפליקציה (`app/android`, גרסה 0.5.0) מספקת סעיף **Root access (Unisoc-SU)**:

- **בדיקת תאימות** — גרסת Android (חייבת להיות 13 ומטה), נוכחות `com.sprd.engineermode`, נוכחות אפליקציית העזר `com.sammy.systools` (שממנה מגיע `cli-pie`), מחרוזות חומרה, מצב `init.svc.cmd_services` וזיהוי root קיים.
- **קיצורי דרך ידניים** — פתיחת EngineerMode ("Open EngineerMode" מנסה במפורש את `com.sprd.engineermode/.EngineerModeActivity` עם `MAIN`/`DEFAULT`, ואם אי-אפשר — לפי launch intent של החבילה), חיוג קודי הדיאלר מ-`shells/UnisocEngSyshell_Enabler_Script.sh`: `*#*#83781#*#*` (EngineerMode), `*#*#983#*#*` (EMode Keypad) ו-`*983*673636#` (הפעלת EMode; אחרי `setprop persist.sys.snd.level.pwd 1` ו-`setprop persist.sys.emode.enable 1` ב-adb/Shizuku), והעתקת הפקודות: `am start -n com.sprd.engineermode/com.sprd.engineermode.EngineerModeActivity` (לפתיחה ידנית דרך `adb shell` או `rish` של Shizuku, וגם בתוספת `adb shell` להרצה מהמחשב), `nc -s 127.0.0.1 -p 1234 -L sh -l` (או `toybox nc ...` לפי ה-Enabler), `setprop persist.sys.cmdservice.enable enable`, ושני ה-`setprop` של שחרור EMode. אפליקציה רגילה יכולה רק למלא מראש את החייגן (`ACTION_DIAL`) — אי אפשר לחייג קוד סודי בשמה. את מסך ה-"Adb shell" פותחים מתוך EngineerMode עצמו; שם המחלקה משתנה בין גרסאות ולכן אינו מוצמד באפליקציה.
- **שלבי ההפעלה ב-EngineerMode נשארים ידניים** — הרצת `UnisocEngSyshell_Enabler_Script.sh` ב-adb/Shizuku (נדרשת בדגמים חדשים), קודי החיוג ו-`*983*673636#`, ופתיחת ה-listener מתוך Adb shell activity אינם ניתנים לביצוע מאפליקציה רגילה, ולכן הם מוצגים כהוראות וכפתורי העתקה בלבד.
- **חיבור ל-system shell** — האפליקציה מתחברת ב-TCP ישירות ל-`127.0.0.1:1234` (ללא `nc` או אפליקציית טרמינל), ומאמתת שהפלט של `id -Z` מכיל את הדומיין `u:r:sprd_engineermode_app` לפני שהיא מריצה פקודות.
- **כניסה ל-root** — מורידה את `unisoc-su.sh` מ-commit מוצמד, בודקת SHA-256, כותבת אותו ל-`/sdcard/unisoc-su.sh` דרך ה-system shell ומריצה `sh /sdcard/unisoc-su.sh`. הסקריפט מריץ `cli-pie` מתוך `com.sammy.systools`; האפליקציה שולחת כל פקודה כשורה אחת ל-`cli-pie` ומציגה את גוש ה-`Server response:` שמוחזר מ-`cmd_skt`.
- **מגבלות** — כל פקודה ל-`cli-pie` היא שורה אחת עד 255 בתים (`fgets`), SELinux נשאר enforcing, ה-root זמני ונעלם בסיום החיבור או ב-reboot, ו-`com.sammy.systools` אינו נארז ב-APK (יש להתקין אותו ממאגר המקור).

```
https://raw.githubusercontent.com/Skorpion96/unisoc-su/d862639979134b76a93248afe98f301a4b61e1d4/unisoc-su%20shell%20scripts/unisoc-su.sh
SHA-256 f0085dd58feec1cbf05a7be7ce924afbee757fe6bbe00967bacd2499377323d7
```

הסקריפט ב-GPL-3.0 ולכן אינו מועתק ל-repo; הוא נמשך מהכתובת המוצמדת בזמן ריצה ונבדק מול ה-SHA-256. אי-התאמה עוצרת הכול לפני הרצה.

## מקורות

- https://github.com/Skorpion96/unisoc-su
