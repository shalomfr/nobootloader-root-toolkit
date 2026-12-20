# מחקרים, כלים מוגבלים ואקספלויטים ללא כלי root מלא

קובץ זה מרכז כלים ומחקרים שלא הופכים לבדם ל-root מלא (uid 0 + עקיפת SELinux), או שאין להם עדיין exploit פומבי מלא ל-Android. הם מופיעים כאן כדי לתת תמונה שלמה — לא כמדריך הפעלה.

> ⚠️ **אין להשתמש בשום דבר כאן על מכשיר שאינו שלך.** חלק מהפריטים הם PoC-ים בלבד העלולים להפיל את הקרנל.

---

## CVE-2026-46242 — "Bad Epoll"

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/achrafzaryouh/CVE-2026-46242 (מידע/PoC כללי) |
| **סוג** | Use-After-Free (CWE-416) ב-`eventpoll` (`ep_remove()` מול `__fput()`) |
| **CVSS v3.1** | 7.8 HIGH |
| **טווחים פגיעים (לפי הריפו)** | 5.15.209 → <5.16 · 6.1.175 → <6.2 · 6.4 → <6.18.33 · 6.19 → <7.0.10 |
| **תוקן ב** | 6.18.33, 7.0.10, 7.1-rc1+ |
| **exploit ציבורי** | לא ידוע נכון לבדיקה (ה-README מצהיר "Public Exploit: None Known") |

הבאג: `ep_remove()` מנקה `file->f_ep`, ובמקביל thread אחר יכול להריץ `__fput()` ולשחרר את אובייקט ה-`eventpoll` בזמן שה-`ep_remove()` ממשיך להשתמש במצביעים. התיקון מצמיד את `struct file` עם `epi_fget()` לפני הקטע הקריטי.

**סטטוס ל-root ללא bootloader:** אין שרשרת Android פומבית מאומתת. זהו מחקר/מידע על חולשה, לא כלי root.

---

## CVE-2025-21479 — Qualcomm Adreno GPU (KGSL / SMMU)

| שדה | ערך |
|---|---|
| **מקור / PoC** | https://github.com/zhuowei/cheese (Quest 3/3S, עד אוגוסט 2025) |
| **פורטים** | [Qingizi7/cve-2025-21479_iqooneo8](https://github.com/Qingizi7/cve-2025-21479_iqooneo8) · [longg66/…iqooneo7speed](https://github.com/longg66/cve-2025-21479_iqooneo7speed) · [xjoker/lenovo_y700_tb320fc…](https://github.com/xjoker/lenovo_y700_tb320fc_on_CVE-2025-21479) · [dametria/revvl7pro5g-root](https://github.com/dametria/revvl7pro5g-root) · [CamsShaft/…SELinux-Permissive-Only](https://github.com/CamsShaft/SELinux-Permissive-Only-CVE-2025-21479) |
| **CVE** | CVE-2025-21479 — "Incorrect Authorization in Qualcomm Graphics GPU Micronode" (יוני 2025) |
| **סוג** | הרצת פקודות לא מורשית ב-GPU micronode → ניצול SMMU/GPMU → arbitrary physical R/W |

החולשה מאפשרת לפקודות GPU (למשל `CP_SMMU_TABLE_UPDATE` ב-KGSL) לגשת לזיכרון פיזי שאינו בשליטת האפליקציה. באמצעותה משיגים קריאה/כתיבה לזיכרון פיזי, מכבים SELinux, ומריצים payload של root (`prepare_kernel_cred(0)` → `commit_creds()`, או patch ל-`__do_sys_capset`).

- ה-chain עובד על **Qualcomm Adreno 7xx** (Quest 3/3S, Snapdragon 8-class, מכשירים מסוימים כמו iQOO Neo8, Lenovo Legion Y700, REVVL 7 Pro 5G).
- **לא פגיע ל-Dimensity/Exynos/Unisoc** — זה דרייבר Qualcomm.
- פורטים תלויים ב-KGSL וב-build הקרנל.
- תוקן ב-Qualcomm Security Bulletin של יוני 2025; מכשירים עם SPL מאוחר יותר בדרך כלל מתוקנים.

---

## CVE-2026-21385 — Qualcomm Graphics integer overflow (נוצל in-the-wild)

| שדה | ערך |
|---|---|
| **דיווח** | Google/Qualcomm — מרץ 2026; זוהה כנוצל במתקפות ממוקדות |
| **סוג** | Integer overflow / memory corruption ברכיב גרפי של Qualcomm |
| **CVSS** | 7.8 |
| **תיקון** | Android SPL 2026-03-05 ומעלה / bulletin של Qualcomm |

דווח כ"high-severity memory corruption flaw in an open-source Qualcomm component used in Android devices" והיה בשימוש בפועל (לפי דיווחים: קמפיינים ממוקדים, אולי spyware). **לא נמצא כלי root פומבי ללא bootloader** שמממש את זה ל-Android; זה מופיע כאן כמידע על חולשה שמומשה בפועל, לא ככלי.

---

## CVE-2026-49881 — Telecom `InCallController` (TLPE) — שלב ביניים

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/Supersonic/TLPE · https://github.com/LSPosed/LSPromise |
| **סוג** | באג לוגי ב-Telecom (Commons) — טעינת קוד אפליקציה שרירותית בתוך `system_server` |
| **תוקן ב** | Android SPL 2026-09-01 (commit `668eb07260ec…`) |
| **מה זה נותן** | קוד Java בתוך `system_server` — **לא** root, ולא הרצת native code ישירות |

הבאג נובע משימוש ב-`createPackageContextAsUser(..., CONTEXT_INCLUDE_CODE | CONTEXT_IGNORE_SECURITY)` בתוך `InCallController.serviceClassExists()` (נוסף ב-Android 17). אפליקציה יכולה להצהיר על `AppComponentFactory` משלה וכך להריץ קוד בתוך `system_server`.

זהו רק **שלב 1** ב-LSPromise: משם עוברים ל-`com.android.networkstack` (שיכול לטעון ספריות native), ושם מפעילים את DirtyFrag (CVE-2026-43284). לכן TLPE לבדו אינו root — הוא מקפיץ ל-`system_server` uid 1000.

---

## CVE-2024-31317 — Zygote command injection

| שדה | ערך |
|---|---|
| **כלי** | https://github.com/rabits/zygote-CVE-2024-31317 |
| **טווח** | Android 14 ומטה, עד SPL 2024-05-01; תוקן ב-2024-06-01 |
| **מה זה נותן** | הרצת פקודות ב-Zygote עם uid 1000 או uid של אפליקציה (לא uid 0 של קרנל) |

זהו באג ותיק שהיה נפוץ בפיתוח/מחקר; רלוונטי היום רק למכשירים ישנים מאוד. אינו עוקף SELinux ואינו נותן root מלא בעצמו.

---

## Magica — עקיפת seccomp כש-SELinux כבר permissive

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/vvb2060/Magica (ארכיון) |
| **טווח** | Android 10–16 |
| **מה זה נותן** | אם SELinux כבר permissive, ה-seccomp filter של setuid/gid לא מותקן, ואפשר לשנות UID ל-app zygote (uid שרירותי) |

Magica אינה אקספלויט בעצמה — היא **כלי המשך** שדורש כבר `setenforce 0` (למשל אחרי ש-root הושג בכלי אחר), ושימושית להבנת למה מיטיגציות כמו SafeSetID נכנסו ב-Android 17.

---

## CVE-2026-143466 — UAR variant (`IPV6_ADDRFORM` / `pinet6`)

הווריאנט השני של Use-After-Rebirth (ראו [rebirthroot.md](rebirthroot.md)). ב-`IPV6_ADDRFORM` על ילד IPv4-mapped TCPv6, ההמרה משנה את משפחת הכתובת אבל משאירה `pinet6` ו-IPv6 destructor. אחרי disconnect והפיכה מחדש ל-listener, הילד החדש יורש את ה-`pinet6` של האב; כשהאב משוחרר, מסלול ה-IPv6 cleanup קורא/כותב לזיכרון משוחרר. ה-upstream fix (commit `31c5ea8a3296`) הסיר את מנגנון `IPV6_ADDRFORM` כולו.

---

## CVE-2026-43074 — NebuSec N-day (לא נבדק)

| שדה | ערך |
|---|---|
| **מקור** | https://github.com/NebuSec/CyberMeowfia/tree/main/security-research/Ndays/Android-CVE-2026-43074 |
| **סטטוס** | מחקר N-day פתוח של NebuSec; **לא נבדק לעומק** עבור הפרויקט |

---

## RIPMaliUtgard — מחקר קודם ל-Utgard GPU

https://github.com/lr-m/RIPMaliUtgard — Luke / lr-m, פברואר 2026. אותו נתיב: external physical page bind + PP/write-back + דריסת function pointer בקרנל, בדגש על דרייבר Mali Utgard (r6p2+). זהו ה"prior art" של [mitv4-utgard-lpe.md](mitv4-utgard-lpe.md); שתי העבודות אינן טוענות ל-CVE.

---

## מחוץ להיקף (לשקיפות)

כלים כמו `gbl_root_canoe` (Qualcomm GBL/UEFI), `kaeru`/`fenrir` (MediaTek LK), `mtkclient` (BROM) ו-`oppo-mtk-fastboot-unlock` עוסקים ב-**עקיפת bootloader / שרשרת אתחול / AVB** — לא ב-root ללא פתיחת bootloader. הם לא נכללים במדריך הזה במכוון.
