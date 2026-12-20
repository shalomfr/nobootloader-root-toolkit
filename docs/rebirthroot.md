# RebirthRoot — CVE-2026-143204 (Use-After-Rebirth)

| שדה | ערך |
|---|---|
| **אפליקציה** | https://github.com/xplicit-dev/RebirthRoot |
| **תבנית פורטינג** | https://github.com/xplicit-dev/CVE-2026-143204-UAR-Android |
| **מחקר מקורי + PoC** | https://github.com/V4bel/UAR (Hyunwoo Kim, @v4bel) |
| **CVE** | CVE-2026-143204 — Use-After-Rebirth (UAR) ב-TCP; שרשור גם עם UAR variant CVE-2026-143466 |
| **סוג** | UAF ב-TCP out-of-order queue → leak + rb-tree / fclone nuke → root |
| **גרסה** | RebirthRoot v1.1 (versionCode 9), minSdk 30 |
| **נבדק על** | Nothing Phone 2 (Pong), Android 16 / Nothing OS 4.1, build `B4.1-261014-1615` |

> ⚠️ **מחקר בלבד.** השרשרת מנצלת UAF בקרנל, מזהמת זיכרון ויכולה לגרום ל-panic, אובדן נתונים או brick. יש להשתמש בה רק במכשיר בבעלותך. כשל בניסיון דורש reboot.

## מה זה UAR?

**Use-After-Rebirth** היא מחלקת באגים ב-TCP/IP stack של לינוקס, שדווחה על ידי Hyunwoo Kim ופורסמה ב-oss-security בדצמבר 2026. הרעיון: socket עובר "לידה מחדש" (שינוי תפקיד או משפחת כתובות) בעוד state מהתפקיד הקודם נשאר נגיש.

ב-CVE-2026-143204, מעברי התפקידים:

- `listen() + shutdown() + connect()`
- `connect() + connect(AF_UNSPEC) + listen()`

משאירים stale request-child state, שמוביל ל-**use-after-free ב-out-of-order queue**. ה-PoC הציבורי של אובונטו מנצל תוצאה אחת של זה. ה-upstream fix (commit `8cc3aef0cb19`) חוסם את מעברי התפקידים האלה.

ה-UAR מכסה שבע חולשות LPE שונות; CVE-2026-143204 הוא הווריאנט של ה-OOO queue. הווריאנט השני, **CVE-2026-143466** (`IPV6_ADDRFORM` / `pinet6`), לא משמש את RebirthRoot.

### שרשרת הניצול של RebirthRoot (Android 16, arm64, Linux 5.10)

1. **טריגר UAR** — `exploit/uar_ubuntu_race.c` (מבוסס על ה-PoC של V4bel) מותאם ל-Android; `pwn_stage.c` מריץ מרוץ עם שני lanes ומסנן BPF קלאסי להרחבת החלון. ב-`net.core.optmem_max` של המכשיר המסנן מוגבל ל-~616 הוראות, ולכן מנסים שוב ושוב עד לתנאי הסף (`victim_ooo=1`, `victim_rmem=0`, `victim_backlog=0`).
2. **Stage A — דליפת KASLR ו-cred** — ה-UAF משחרר דף `sk_buff` מסדר 3. החזרה לבעלות (reclaim) עם pipe buffers מדליפה `anon_pipe_buf_ops` ואת ה-KASLR slide. החזרה עם `io_ring_ctx` מדליפה את `sq_creds` של התהליך ב-offset `0x398`. (האפליקציה לא יכולה להשתמש ב-io_uring בגלל ה-sandbox, ולכן ה-chain רץ ב-Shizuku service עם uid 2000 וללא seccomp.)
3. **Stage B — כתיבת capabilities ו-SELinux** — מרוץ שני משחרר דף `skbuff_fclone_cache`. הודעות AF_UNIX מבוקרות משתלטות על הדף עם מבני fake של skb/fclone/sock/proto. עץ rb מזויף קורא ל-destructors תקפים ל-CFI (`sock_rfree`, `__sock_wfree`) כדי להחסיר מ-`cap_effective` (מגיע ל-`0xffffffffffffff00`) ולאפס את `selinux_state.enforcing`. (השלב הסופי של PoC האובונטו לא עובד כאן כי `msg_msg` של SysV לא זמין ו-`commit_creds` חסום על ידי CFI.)
4. **Root shell** — עם `CAP_SYS_PTRACE` ו-SELinux permissive, המנוע עושה ptrace-inject ל-`exploit/root_payload.c` לתוך `ueventd`. ה-payload מאזין על `127.0.0.1:14444` ומספק uid 0.
5. **מסירה למנהל SU** — אחרי `PWN_SUCCESS`, לחיצה על **Assign root** מריצה `libksud.so late-load` של המנהל הנבחר ל-KMI הנוכחי; `rebirth_su.c` מאפשר `su_compat`, והשירות מאמת `/system/bin/su` ומחזיר SELinux ל-permissive.

## התקנה ושימוש

1. הורד את `RebirthRoot.apk` מ-[Releases](https://github.com/xplicit-dev/RebirthRoot/releases) והתקן.
2. הפעל את **Shizuku** ואשר ל-RebirthRoot גישה (שלב 1).
3. המתן ש-**Device readiness** יגיע ל-**Ready to exploit** (שלב 2). יש boot-settle של 120 שניות ו-CPU-load gates; אפשר **Reduce CPU load** או **Exploit anyway** עם אזהרה.
4. לחץ **Exploit** (שלב 3). כשל מצריך reboot.
5. ב-**Assign root to a manager** (שלב 4) בחר מנהל SU (KernelSU Next, KernelSU, BakaSU, ReSukiSU או מנהל מותקן אחר) ולחץ **Assign root**.
6. אחרי שיש root, פתח את ה-**Root terminal** מהטאב התחתון והקלד פקודות ב-prompt `$` (כל פקודה רצה ב-root shell חדש).

> **דרישות:** Shizuku פועל; Android 11+ (minSdk 30). ה-exploit עצמו ספציפי לקרנל ולמכשיר — מאומת רק על Nothing Phone 2 עם הקרנל שלמעלה. אין לנסות על מכשיר אחר בלי פורט מותאם.

## תבנית הפורטינג — CVE-2026-143204-UAR-Android

`xplicit-dev/CVE-2026-143204-UAR-Android` היא תבנית מחקר/פורטינג נפרדת:

- כל הקבועים הספציפיים לקרנל (כתובות סמלים, KASLR, offsets) מוחלפים ב-**אפסים** ב-`exploit/kernel_params.h`.
- **לא רצה כמו שהיא** — ה-exploit מסרב להתחיל כל עוד הסמלים הנדרשים אפסיים.
- מכילה את שרשרת ה-exploit, `pwn_stage.c`, `root_payload.c`, `build.sh`, `docs/PORTING.md`, `docs/EXPLOIT_CHAIN.md`.
- דורשת uid 2000 (`u:r:shell:s0`, seccomp 0, log group); אפליקציה רגילה חסומה מ-`io_uring_setup` ומ-`/proc/slabinfo`.
- משתני סביבה אופציונליים: `REBIRTH_PASSES` (ברירת מחדל 4, 1–8), `REBIRTH_PAYLOAD_PATH`, `REBIRTH_MARKER_PATH`, `REBIRTH_EXIT_ON_FAIL`.

```bash
# אחרי מילוי exploit/kernel_params.h
ANDROID_NDK_HOME=/path/to/android-ndk ./exploit/build.sh
```

## מגבלות וסיכונים

- **הסתברותי** — המרוץ דורש מספר ניסיונות; כשל או quarantine דורשים reboot לפני ניסיון נוסף.
- **פורט פר-מכשיר** — offsets מ-`kernel_params.h` חייבים להתאים לקרנל המדויק; אחרת panic/קריסה.
- **zombie/PARKED** — אחרי כשל ייתכן שה-chain משאיר מצב PARKED; reboot הוא הדרך הנקייה.
- **SELinux permissive** — ה-chain מוריד את `selinux_state.enforcing` ל-0 והשירות מוודא ש-SELinux נשאר permissive לאחר ה-`late-load` (לפי ה-README: restores permissive SELinux). ה-chain נבדק על Nothing Phone 2 בלבד; באובונטו ה-PoC מכוון לקרנל 7.0.0-30-generic, אבל ב-Android ההתאמה שונה.
- **UAR כללי** — המחקר של V4bel מציין שניתן לנצל את UAR גם מול `untrusted_app` במכשירים מסוימים (למשל Galaxy S26 Ultra עם קרנל פגיע), אבל האקספלויט ל-Android לא בהכרח פומבי.

## מקורות

- https://github.com/xplicit-dev/RebirthRoot
- https://github.com/xplicit-dev/CVE-2026-143204-UAR-Android
- https://github.com/V4bel/UAR
- https://www.openwall.com/lists/oss-security/2026/12/09/12
- https://www.cve.org/CVERecord?id=CVE-2026-143204
- https://www.cve.org/CVERecord?id=CVE-2026-143466
