# בניית מודול קרנל ל-Samsung ממקור GPL

מדריך זה מסביר איך לאתר את קוד המקור הרשמי של Samsung, לזהות את הקרנל שרץ בפועל על המכשיר, ולהתחיל לבנות מודול חיצוני (למשל `dfroot.ko`) תואם. הוא לא מהווה ניצול root ואינו מבטיח שמודול ייטען: רוב מה שקובע את זה הוא הקונפיגורציה המדויקת של הקרנל, החתימה וההגנות של Samsung.

> **אזהרה.** בנייה שגויה, קונפיגורציה לא תואמת או טעינת מודול לא מתאים עלולות לגרום ל-kernel panic, bootloop או אובדן נתונים. בצעו גיבוי מלא, עבדו על מכשיר ייעודי, ואל תטענו מודול על מכשיר יומיומי. המדריך נכתב עבור מכשיר שעובד ומוגדר כראוי — לא עבור מכשיר נעול עם FRP.

---

## 1. מה בדיוק מריצים על המכשיר

לפני שמחפשים מקור, אספו את הזהות המדויקת של ה-build. שני builds של אותו דגם יכולים להשתמש בקרנל שונה לגמרי.

```bash
adb shell getprop ro.product.model
adb shell getprop ro.product.board
adb shell getprop ro.board.platform
adb shell getprop ro.build.display.id
adb shell getprop ro.build.version.incremental
adb shell getprop ro.build.version.release
adb shell getprop ro.build.version.sdk
adb shell getprop ro.build.version.security_patch
adb shell getprop ro.boot.bootloader
adb shell uname -r
adb shell cat /proc/version
```

מה חשוב מכל זה:

| שדה | למה זה חשוב |
|---|---|
| `ro.product.model` | מפתח החיפוש ב-Opensource Samsung (למשל `SM-G975F`). לפעמים נדרש קידומת דגם בלי סיומת אזורית |
| `ro.build.display.id` | מזהה ה-build המלא (למשל `RP1A.200720.012.G975FXXS...`). קובע איזו גרסת קוד מקור ומתי |
| `ro.build.version.incremental` | המספר הסידורי של ה-build. מופיע גם בשמות קבצי קושחה של Samsung |
| `ro.board.platform` | שם ה-SoC/פלטפורמה (למשל `exynos9820`, `exynos2100`, `trinket`) ועוזר לבחור defconfig |
| `uname -r` | ה-`vermagic` חייב להתאים **בדיוק** למחרוזת הזו. כל תו, כולל הסיומת המקומית, משנה |
| `ro.build.version.security_patch` | קרנל המקור עלול להיות ישן מה-build הבינארי; פערי patch משנים offsets וסמלים |

`uname -r` לדוגמה: `4.14.190-24951288` או `5.4.210-qgki-...`. החלק שאחרי ה-`-` הוא `CONFIG_LOCALVERSION` / `scripts/setlocalversion` של הבנייה של Samsung, לא בהכרח משהו שמופיע ב-Makefile של המקור.

---

## 2. מציאת קוד המקור ב-Opensource Samsung

Samsung מפרסמת קוד מקור קרנל תחת GPLv2 בכתובת:

- https://opensource.samsung.com — מדור Search / Downloads.

איך לחפש:

1. הקלידו את קוד הדגם (`SM-G975F` או `G975F`). אם אין תוצאה, נסו את שם הדגם המסחרי או את שם הפלטפורמה.
2. סננו לפי Android/One UI. שמות החבילות בדרך כלל כוללים את קוד הדגם, גרסת Android באות בודדת (למשל `_R_` ל-Android 11, `_S_` ל-Android 12, `_T_` ל-13, `_U_` ל-14 — לא תמיד עקבי), ותאריך.
3. הורידו את החבילה המתאימה ביותר ל-`ro.build.display.id`. אם יש כמה, העדיפו את זו שתאריכה הקרוב ביותר ל-build שלכם; קוד המקור אינו בהכרח זהה ב-commit ל-build הבינארי.
4. Reservations: החבילות גדולות (מאות MB עד כמה GB) וההורדה איטית. בדקו SHA-256 או לפחות שהקובץ נפתח.

מה בדרך כלל יש בחבילה:

```
Kernel.tar.gz        ← עץ הקרנל (לפעמים תחת תת-תיקייה Kernel/)
README_Kernel.txt    ← הוראות בנייה כלליות של Samsung (לרוב לא מעודכן)
Platform.tar.gz      ← רכיבי פלטפורמה נוספים (לא תמיד קיים / לא תמיד נחוץ)
```

מה **בדרך כלל אין**:

- `Module.symvers` של הבנייה של Samsung — זו הבעיה הגדולה (ראו סעיף 5).
- מפתחות החתימה הפרטיים של Samsung (`CONFIG_MODULE_SIG_KEY`).
- ה-build script המדויק, ה-toolchain המדויק או ה-`.config` ששימש בפועל, בוודאות.
- קוד של מודולים קנייניים (vendor) שחלקם לא נכללים, או שנכללים חלקית.

---

## 3. חילוץ ה-`.config` האמיתי מהמכשיר

אל תסתמכו על `defconfig` מהמקור לבדו. נסו קודם את הקונפיגורציה החיה:

```bash
adb shell "zcat /proc/config.gz" > device.config
```

אם `/proc/config.gz` לא קיים (`CONFIG_IKCONFIG_PROC` כבוי), אפשר לנסות לחלץ מתוך `boot.img`:

```bash
# AP של סמסונג מכיל boot.img (או init_boot.img במכשירי GKI). חלצו רק אותו.
unzip -j AP_*.tar.md5 boot.img -d boot_extract/ 2>/dev/null || true
# או: tar -xf AP_*.tar.md5 boot.img

# פירוק תמונת boot (דורש כלים תואמים; magiskboot מגיע עם Magisk)
magiskboot unpack boot_extract/boot.img
# או ב-AOSP:
unpack_bootimg --boot_img boot_extract/boot.img --out boot_out

# חילוץ IKCONFIG מגרעין התמונה
scripts/extract-ikconfig boot_extract/kernel > device.config 2>/dev/null || \
  extract-ikconfig boot_extract/kernel > device.config
```

אם גם זה נכשל, אפשר לבדוק אילו אפשרויות קיימות ב-`boot_out/kernel` באמצעות:

```bash
# vmlinux-to-elf משחזר ELF עם kallsyms מ-Image גולמי (לא את ה-config)
vmlinux-to-elf boot_extract/kernel vmlinux.elf
strings boot_extract/kernel | grep -m1 "Linux version"
```

`vmlinux-to-elf` שימושי מאוד ל-offsets ולסמלים, אבל הוא **לא** משחזר `.config` ולא `Module.symvers`. אם אין config, נאלצים להסתמך על `defconfig` מהמקור — וזה מגדיל את הסיכוי לאי-התאמה.

שדות שכדאי לתעד מה-config:

```bash
grep -E 'CONFIG_(LOCALVERSION|MODVERSIONS|MODULE_SIG|MODULE_SIG_FORCE|MODULE_FORCE_LOAD|KPROBES|STRICT_KERNEL_RWX|STRICT_MODULE_RWX|DEBUG_RODATA|IKCONFIG|IKCONFIG_PROC|SECURITY_SELINUX|KASAN|TRIM_UNUSED_KSYMS|RANDSTRUCT)' device.config
```

---

## 4. הכנת עץ הבנייה

דרישות טיפוסיות: Linux (WSL2 או מכונה נפרדת; ב-Windows המקומי הבנייה לא נוחה), `make`, `gcc`/`clang`, `binutils`, `flex`, `bison`, `bc`, `libssl-dev`, `python3`, `cpio`. לקרנלים ישנים (4.14/5.4) Samsung בנתה לרוב עם מחרוזת כלים שלה; ב-4.19+ ו-GKI נפוץ `clang`/`LLVM=1`. ה-`README_Kernel.txt` מציין את מה שנדרש לאותה חבילה — אבל בדקו גם את גרסת הקומפיילר ב-`/proc/version`.

```bash
tar xzf Kernel.tar.gz
cd Kernel            # או התיקייה שנוצרה
export ARCH=arm64

# אפשרות א: toolchain של GCC
export CROSS_COMPILE=aarch64-linux-gnu-

# אפשרות ב: Clang/LLVM (נפוץ בקרנלים חדשים יותר)
# export LLVM=1
```

### בחירת defconfig

```bash
ls arch/arm64/configs/ | grep -iE 'exynos|trinket|universal|defconfig'
```

בחרו את ה-defconfig של הפלטפורמה (`ro.board.platform`) — לדוגמה קובץ בשם `exynos9820_defconfig` או דומה. אל תנחשו בין כמה דגמים באותה פלטפורמה; עדיף להשוות ל-`device.config` שחולץ.

### שימוש בקונפיגורציה שחולצה

```bash
mkdir -p out
cp ../device.config out/.config
make O=out olddefconfig
```

אם `olddefconfig` שואל שאלות או משמיט אפשרויות שהיו ב-build של Samsung, זה סימן שהמקור לא זהה ל-build הבינארי. תעדו כל פער.

### בנייה

```bash
make O=out -j"$(nproc)" Image
# או לבנייה מלאה שמייצרת גם מודולים ו-Module.symvers:
make O=out -j"$(nproc)" Image modules
```

היעד `Image` לבדו **לא** מייצר את `Module.symvers` המלא שדרוש למודולים חיצוניים; צריך גם `modules` (ובמערכות מסוימות `vmlinux`). בסוף בנייה מלאה חפשו:

```bash
ls -l out/Module.symvers
head -3 out/Module.symvers
```

אם `out/Module.symvers` ריק או חסר, אין לנו את ה-CRC-ים הדרושים תחת `CONFIG_MODVERSIONS=y`.

---

## 5. מלכודת ה-vermagic וה-MODVERSIONS

אלו שתי הבדיקות שהורגות הכי הרבה מודולים חיצוניים.

### vermagic

הקרנל בודק שהמחרוזת `vermagic` שבתוך ה-`.ko` תואמת את שלו. היא מורכבת מ:

```
<שם שחרור הקרנל><SMP/ PREEMPT><MODULE_UNLOAD><MODVERSIONS...>
```

כלומר, אם `uname -r` הוא `4.14.190-24951288`, המודול חייב להיות עם `vermagic=4.14.190-24951288 SMP preempt mod_unload aarch64` (או דומה, בדיוק לפי ה-config). הבדיקה:

```bash
modinfo dfroot.ko | grep vermagic
adb shell uname -r
```

אם אינם תואמים — אל תנסו "לתקן" את המחרוזת ידנית; המשמעות היא שהמקור/הקונפיגורציה לא תואמים, והמשך טעינה עלול להתרסק. ודאו:

- `CONFIG_LOCALVERSION` ואופן יצירת localversion (`scripts/setlocalversion`, קובץ `.scmversion` אם קיים),
- `CONFIG_SMP`, `CONFIG_PREEMPT`, `CONFIG_MODULE_UNLOAD`, `CONFIG_MODVERSIONS`,
- גרסת ה-patchlevel/sublevel ב-`Makefile` מול `uname -r`.

### MODVERSIONS ו-Module.symvers

אם `CONFIG_MODVERSIONS=y` בקרנל (ברירת מחדל נפוצה ב-Android), כל סמל מיוצא מקבל CRC, והקרנל דורש שלמודול יהיה רשומת `__versions` תואמת לכל סמל שהוא משתמש בו. את ה-CRC-ים מייצר `genksyms` בזמן בניית הקרנל והם נכתבים ל-`Module.symvers`.

מאחר ש-Samsung לא מספקת `Module.symvers`, נוצרות שתי אפשרויות:

1. **לבנות את הקרנל המלא** מה-source עם אותו config וכלי בנייה כמה שיותר דומים. אם ה-config, ה-`genksyms` והגדרות הטיפוסים תואמים, ה-CRC-ים צפויים להתאים. אם ה-build הבינארי נבנה עם שינוי/קוד שלא קיים במקור, ה-CRC-ים ייפלו בהודעות כמו:
   ```
   disagrees about version of symbol module_layout
   no symbol version for module_layout
   ```
   או `Unknown symbol ... (err -2)` / `invalid module format`.
2. **טעינה עם `KBUILD_MODPOST_WARN=1`** בזמן בניית המודול: היא רק מנמיכה שגיאות "undefined!" לאזהרות ובונה `.ko` בלי רשומות CRC לאותם סמלים. זה **לא** עוקף את בדיקת הקרנל בעת הטעינה; במצב `MODVERSIONS` צפויה שגיאה `no symbol version for ...`. אל תסתמכו על זה.

בדיקות שימושיות:

```bash
# אילו סמלים המודול צריך
nm -u dfroot.ko
modinfo dfroot.ko

# האם קיימת טבלת __versions ובאילו סמלים
readelf -S dfroot.ko | grep -i versions
readelf -x __versions dfroot.ko | head

# האם הקרנל מריץ MODVERSIONS
adb shell "zcat /proc/config.gz | grep CONFIG_MODVERSIONS" 2>/dev/null || true
grep CONFIG_MODVERSIONS device.config 2>/dev/null || true
```

אם אין `Module.symvers` ואין דרך לבנות אותו מחדש באופן מהימן, הדרך הכנה היחידה לטעון מודול חיצוני היא לדלג על `MODVERSIONS` — כלומר קרנל מותאם שנבנה מה-source, מה שדורש bootloader פתוח/Knox מרוקן. זה בדרך כלל לא זמין במכשיר Samsung נעול, ולכן לא נכלל במסלול של "ללא פתיחת bootloader". ראו גם `docs/dirtyfrag.md` על הדרישה של `dfroot.ko` וטבלת ה-KMI.

---

## 6. הגנות Samsung שצריך להכיר

גם אם ה-`.ko` נבנה ונחתם כראוי, במכשירי Samsung יש שכבות הגנה נוספות שיכולות לחסום טעינה או שינוי:

| מנגנון | מה עושה | למה זה משנה לבניית מודול |
|---|---|---|
| **RKP** (Real-time Kernel Protection) | מנטר זיכרון קרנל, מונע שינויים ב-page tables/קוד ומגביל kprobes | מודול שמנסה לעקוף בדיקות או לשנות זיכרון קרנל עלול להיחסם או להפעיל reboot |
| **KDP** (Kernel Data Protection) | מגן על מבני נתונים רגישים (`cred`, `selinux_state` וכדומה) | גם אם המודול נטען, כתיבה ישירה לשדות אלה עלולה להיחסם |
| **DEFEX / FIVE / Knox** | אימות שלמות קוד, מניעת הרצה מזיכרון כתיב, בדיקות חתימה | משפיע על טעינת מודולים ועל הרצת קוד לאחר ה-exploit |
| **`CONFIG_MODULE_SIG_FORCE`** | אם דלוק, הקרנל מסרב לכל מודול שלא נחתם במפתח של Samsung | מודול חיצוני לא ייטען גם אם ה-vermagic תואם. בדקו ב-`device.config` |
| **Verified boot / vbmeta** | הקרנל וה-boot מחייבים חתימה; bootloader נעול מסרב ל-boot.img מותאם | בניית קרנל מלא לא תעלה במכשיר נעול (ונעילה מחדש מוחקת נתונים) |
| **SELinux Enforcing** | גם מודול שנטען לא בהכרח יקבל הרשאות | בדיקות ה-root בצד userspace ייכשלו אם ה-domain לא מתאים |

אין כאן "עקיפת" RKP/KDP או Knox — התיעוד נועד כדי שתדעו מראש מה צפוי להיכשל, ולא תפיצו מודול שמפעיל bootloop.

---

## 7. מה אפשר לדעת בלי מכשיר פיזי

ללא מכשיר זמין אי אפשר לאמת:

- את ה-offsets וה-symbol addresses המדויקים (KASLR, build שונה),
- את ה-KMI/`vermagic` בפועל,
- אם `RKP`/`KDP`/`DEFEX` חוסמים את הפעולה,
- אם ה-config שחילצתם באמת תואם ל-build הבינארי.

לכן כל תיעוד בפרויקט שמציין "דורש build/offsets מדויקים" אינו אומר "עובד". הוא אומר: בדקו את ה-build, בנו מודול תואם, ואשרו על מכשיר ייעודי עם גיבוי.

---

## 8. כלים מומלצים

- [`extract-ikconfig`](https://github.com/torvalds/linux/blob/master/scripts/extract-ikconfig) מתוך עץ הקרנל — חילוץ `.config` מ-Image.
- [`vmlinux-to-elf`](https://github.com/marin-m/vmlinux-to-elf) — שחזור ELF, סמלים ו-kallsyms מ-Image גולמי.
- `magiskboot unpack` / [`unpack_bootimg`](https://android.googlesource.com/platform/system/tools/mkbootimg/) — פירוק `boot.img`/`init_boot.img`.
- `modinfo`, `nm`, `readelf`, `objdump` מ-`binutils`.
- `adb`, `python3`, `git`.

---

## 9. קישורים בתוך הפרויקט

- [`dirtyfrag.md`](dirtyfrag.md) — הדרישה ל-`dfroot.ko`, טבלת ה-KMI והסתייגות ה-Samsung (`diabl0w/KernelSU`).
- [`no-adb-paths.md`](no-adb-paths.md) — השוואת ערוצי root: אפליקציה, ADB/Shizuku, bootloader.
- [`cve-2026-43499-ghostlock.md`](cve-2026-43499-ghostlock.md) — למה `su` סטטי לא עובד ולמה נדרש ADB.
