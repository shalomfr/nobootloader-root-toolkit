# Sesame — GhostLock + InfinityCore Timer עם מחולל פרופילים

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/Haoyu-UT/sesame-root (ענף ברירת מחדל: `document`) |
| **בסיס** | fork של [YuKongA/ghostlock-app](https://github.com/YuKongA/ghostlock-app); נתיב DirtyFrag אופציונלי מ‑[diabl0w/DFRoot](https://github.com/diabl0w/DFRoot); Timer מ‑[YuKongA/CVE-2026-98260](https://github.com/YuKongA/CVE-2026-98260) |
| **CVE** | CVE-2026-43499 (GhostLock) + CVE-2026-98260 (InfinityCore Timer) |
| **טווח** | קרנלים 5.10 · 5.15 · 6.1 · 6.6 · 6.12 |
| **קדם‑תנאי** | Android 12+; מנהל KernelSU‑family מותקן; קרנל **לא** מתוקן לאחד משני ה‑CVE |
| **תוצאה** | `su` זמני עד reboot; SELinux מוחזר ל‑Enforcing |
| **רישיון** | Apache-2.0 |

> ⚠️ הסיכון כולו עליך. root זמני והסתברותי: כל ריצה מתחילה מ‑boot נקי, ו‑"success rate" הוא מדידה, לא הבטחה.

## מה זה מוסיף

Sesame הוא **כלי-על**: אפליקציה אחת שמריצה שני אקספלויטים שונים ובוחרת ביניהם לפי הקרנל.

- **מחולל פרופילים מובנה** — בונה פרופיל מה‑**kernel image** עצמו (boot.img / payload.bin / OTA) במקום להסתמך על רשימת offsets ידנית. הפלט מושווה לפרופיל קיים או נבדק על המכשיר; אין להניח שהפלט נכון בלי בדיקה.
- **פרופילים מובנים** — 77 פרופילים ל‑38 דגמים (הרשימה המלאה ב‑`docs/kernel_profiles/BUNDLED_PROFILES.md`).
- **מספר מסלולים ל‑GhostLock** — כולל מסלולים "page‑free" שאינם תלויים בדף מרוסס, ומסלול 32‑bit compat לקרנלי 5.10.43 / 5.10.81 / 5.10.101.
- **עקיפות אבטחת יצרן** — OPPO/OnePlus SecureGuard (`oplus_secure_guard`, `oplus_secure_guard_new`, `oplus_security_guard`), MediaTek MKP, ו‑Samsung KDP (`CONFIG_KDP`, נבדק על 6.12.23 Galaxy A16 SM‑A165M). תמיכת vivo/iQOO `vr.ko` עדיין ניסיונית.

## שיעורי הצלחה (מתוך ה‑README, boot נקי לכל ריצה)

### GhostLock

| מסלול | Carrier | דגם | קרנל | הצלחה | זמן שרשרת |
|---|---|---|---|---|---|
| `select_stack` | 64‑bit native | OnePlus 13T (`CPH2723`) | 6.6.66 | **10/10** | 14.7s |
| `tcp_zerocopy` | 64‑bit native | POCO X6 Pro 5G (`duchamp`) | 6.1.138 | **8/10** | 23.3s |
| `multicast_waiter` | 64‑bit native | Redmi K50 Ultra (`diting`) | 5.10.236 | **8/10** | 25.8s |
| `sigreturn` | 64‑bit native | Redmi K50 Ultra (`diting`) | 5.10.236 | **7/10** | 5.6s |
| `select_stack` | 32‑bit compat | POCO X6 Pro 5G (`duchamp`) | 6.1.138 | **10/10** | 15.0s |
| `multicast_waiter` | 32‑bit compat | POCO X6 Pro 5G (`duchamp`) | 6.1.138 | **9/10** | 13.5s |

### InfinityCore Timer

לשימוש בקרנלים חדשים שבהם מסלול GhostLock כבר מתוקן (למשל Redmi K50 Ultra 5.10.246, Redmi K90 Pro Max 6.12.69).

| דגם | קרנל | Trigger | הצלחה | זמן |
|---|---|---|---|---|
| Redmi K50 Ultra (`diting`) | 5.10.236 | `core_state` | 10/10 | 1s |
| POCO X6 Pro 5G (`duchamp`) | 6.1.138 | `killable` | 10/10 | 12.5s |
| OnePlus 13T | 6.6.66 | `killable` | 10/10 | 2s |

## שימוש מהיר (אפליקציה)

1. התקן את ה‑APK ופתח אותו.
2. מסך הבית בודק את הקרנל. אם מוצג **Supported / Profile ready** — השאר את האפליקציה בחזית ולחץ **Run**.
3. המתן ל‑`KernelSU ready`. `su` עובד עד ה‑reboot הבא.
4. אם מוצג **Reboot recommended** — **עשה reboot**: הריצה שינתה יכולות של מדיניות SELinux שהתיקון שאחרי ה‑root לא הצליח להחזיר, והרשת עלולה לא לעבוד עד ה‑reboot.

## יצירת פרופיל (כשאין פרופיל מובנה)

1. רשום את גרסת ה‑OS המדויקת.
2. Qualcomm: השג `boot.img`, `xbl_config.img`, `uefi.img` **מאותו build**. MediaTek: `boot.img`, `vendor_boot.img`, `dtbo.img`. אפשר מתוך `payload.bin` של OTA מלא או מחבילת fastboot.
3. באפליקציה: **Generate profile** → **Parse local image** → בחר `boot.img` (או `payload.bin`).
4. צרף את תמונת הפלטפורמה שהאפליקציה מבקשת (לא מומלץ לדלג — הכתובת הפיזית עלולה להיות שגויה): Qualcomm `xbl_config.img` (ואם חסר — `uefi.img`); MediaTek `vendor_boot.img` (ואם חסר — `dtbo.img`).
5. אם מוצגת בחירת "page‑free plan" — בחר לפי תיאורי השורות (כל שורה מציינת מאיפה מגיעים ה‑lock וה‑value).
6. אם מופיע **Slab stride** — בחר ערך המסומן **Confirmed** או **Consistent**.
7. **Export** לפרופיל ואז בחר אותו. פרופיל שלא יוצא (export) הולך לאיבוד ביציאה מהמסך.
8. בחר מסלול במסך הבית: syscall, carrier (64‑bit native / 32‑bit compat) ומקור lock.

> ⚠️ חלק מהשדות בפרופיל **נמדדים על המכשיר עצמו**. אין ליצור פרופיל לקרנל אחר מזה שהמכשיר מריץ.

## הרצה דרך ADB (ממשק CLI בתוך ה‑APK)

```bash
adb push "Sesame-arm64-v8a.apk" /data/local/tmp/sesame.apk
adb shell 'rm -rf /data/local/tmp/sesame && mkdir -p /data/local/tmp/sesame && cd /data/local/tmp/sesame && unzip -q /data/local/tmp/sesame.apk'
```

יש לשמור על `lib/arm64-v8a/` ו‑`assets/cli/` יחד. לאחר מכן:

```bash
adb shell
cd /data/local/tmp/sesame
sh assets/cli/generate_profile.sh /sdcard/Download/boot.img \
  --out /data/local/tmp/sesame/profile.conf --lang en
sh assets/cli/execute.sh /data/local/tmp/sesame/profile.conf
```

הצלחה: `handoff: ok` ו‑`GhostLock exited code=0`. לוגים ב‑`work/execute.log` ופלט קרנל ב‑`work/debug/`.

> השאר את המסך דלוק ופתוח במהלך שתי הפקודות (`adb shell svc power stayon usb`), והחזר את ההגדרה אחר כך.

## אם ריצה נכשלה

- **Reboot ונסה שוב.** boot נקי הוא המנוף החזק ביותר; ניסיון אחד ל‑boot.
- אם האפליקציה אומרת **Reboot recommended** — עשה reboot (ראו למעלה).
- בדוק plan, מסלול ובחירת 64/32‑bit — לכל אפשרות שיעור הצלחה שונה.
- ייצא את הלוג וצרף ל‑issue יחד עם לוג יצירת הפרופיל ולוג הריצה.

## מגבלות

- **5.4** — רק פרופילים ניסיוניים מובנים ל‑Xiaomi 11 / 11 Pro; המחולל לא תומך בהן.
- **Samsung** — חייב להשתמש במנהל [diabl0w/KernelSU](https://github.com/diabl0w/KernelSU).
- **vivo/iQOO** — תמיכת `vr.ko` ניסיונית.
- **temp root** — reboot מנקה; אין התמדה.

## מקורות

- https://github.com/Haoyu-UT/sesame-root
- https://github.com/YuKongA/ghostlock-app
- https://github.com/YuKongA/CVE-2026-98260
- https://github.com/diabl0w/DFRoot
