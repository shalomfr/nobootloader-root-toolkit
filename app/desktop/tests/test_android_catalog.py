import json
import unittest
from pathlib import Path


APP_DIR = Path(__file__).resolve().parents[2]
REPO_DIR = APP_DIR.parent
CATALOG = APP_DIR / "android" / "app" / "src" / "main" / "assets" / "tools.json"
DOCS_DIR = REPO_DIR / "docs"

VALID_MODES = {"apk", "shizuku", "mixed", "terminal", "pc"}
VALID_ON_DEVICE = {"yes", "partial", "no"}
VALID_PERSISTENCE = {"temp", "persistent", "unknown"}
REQUIRED_FIELDS = (
    "id",
    "name",
    "category",
    "mode",
    "on_device",
    "run",
    "summary",
    "requires",
    "manager",
    "persistence",
    "docs",
    "repo",
)

ANDROID_APP = APP_DIR / "android" / "app"
BUILD_GRADLE = ANDROID_APP / "build.gradle.kts"
MANIFEST = ANDROID_APP / "src" / "main" / "AndroidManifest.xml"
JAVA_DIR = ANDROID_APP / "src" / "main" / "java" / "org" / "nobootloader" / "roottoolkit"


class AndroidCatalogTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.raw = CATALOG.read_text(encoding="utf-8")
        cls.catalog = json.loads(cls.raw)
        cls.tools = cls.catalog["tools"]

    def test_catalog_is_valid_json_with_schema(self):
        self.assertEqual(self.catalog["schema"], 1)
        self.assertIn("note", self.catalog)

    def test_catalog_documents_all_fourteen_tools(self):
        self.assertEqual(len(self.tools), 14)
        self.assertEqual(len({tool["id"] for tool in self.tools}), 14)

    def test_required_fields_are_present(self):
        for tool in self.tools:
            with self.subTest(tool=tool.get("id")):
                for field in REQUIRED_FIELDS:
                    self.assertIn(field, tool)
                for field in ("id", "name", "category", "run", "summary", "manager"):
                    self.assertTrue(tool[field].strip(), field)

    def test_enumerations_are_valid(self):
        for tool in self.tools:
            with self.subTest(tool=tool["id"]):
                self.assertIn(tool["mode"], VALID_MODES)
                self.assertIn(tool["on_device"], VALID_ON_DEVICE)
                self.assertIn(tool["persistence"], VALID_PERSISTENCE)

    def test_requires_is_a_non_empty_list_of_strings(self):
        for tool in self.tools:
            with self.subTest(tool=tool["id"]):
                self.assertIsInstance(tool["requires"], list)
                self.assertTrue(tool["requires"])
                self.assertTrue(all(isinstance(item, str) and item.strip()
                                    for item in tool["requires"]))

    def test_docs_point_to_existing_documentation(self):
        for tool in self.tools:
            with self.subTest(tool=tool["id"]):
                doc = tool["doc"]
                self.assertTrue((DOCS_DIR / doc).is_file(), doc)
                self.assertTrue(tool["docs"].endswith("/docs/" + doc), tool["docs"])
                self.assertTrue(tool["docs"].startswith("https://"), tool["docs"])

    def test_repository_links_are_https(self):
        for tool in self.tools:
            with self.subTest(tool=tool["id"]):
                self.assertTrue(tool["repo"].startswith("https://"), tool["repo"])

    def test_optional_package_names_are_explicit(self):
        packages = {tool["id"]: tool["package"] for tool in self.tools
                    if "package" in tool}
        self.assertEqual(packages, {"oplus-multi-root": "com.littlecodesauce.oplusroot"})

    def test_device_state_sums_to_documented_total(self):
        counts = {state: 0 for state in VALID_ON_DEVICE}
        for tool in self.tools:
            counts[tool["on_device"]] += 1
        self.assertEqual(sum(counts.values()), 14)
        self.assertEqual(counts["no"], 2)
        self.assertEqual(counts["yes"] + counts["partial"], 12)


class AndroidCompatibilityTests(unittest.TestCase):
    def test_min_sdk_is_17(self):
        gradle = BUILD_GRADLE.read_text(encoding="utf-8")
        self.assertIn("minSdk = 17", gradle)
        self.assertIn("targetSdk = 35", gradle)

    def test_theme_exists_on_api_17(self):
        manifest = MANIFEST.read_text(encoding="utf-8")
        self.assertIn("Theme.DeviceDefault.Light.NoActionBar", manifest)
        self.assertNotIn("Theme.Material", manifest)

    def test_sources_avoid_java_helpers_added_in_api_19(self):
        for java in JAVA_DIR.glob("*.java"):
            source = java.read_text(encoding="utf-8")
            with self.subTest(file=java.name):
                self.assertNotIn("StandardCharsets", source)
                self.assertNotIn("Integer.compare", source)


class AndroidRootFeatureTests(unittest.TestCase):
    def test_manifest_requests_internet_for_the_on_demand_download(self):
        manifest = MANIFEST.read_text(encoding="utf-8")
        self.assertIn("android.permission.INTERNET", manifest)

    def test_mtk_su_archive_is_pinned_by_sha256(self):
        source = (JAVA_DIR / "MtkSuProvider.java").read_text(encoding="utf-8")
        self.assertIn("mtk-su_r20.zip", source)
        self.assertIn(
            "35074de50087b7f34dffb1252bd271eee5b59401933e757855bc89e473505b37", source)

    def test_root_section_is_wired_into_the_activity(self):
        source = (JAVA_DIR / "MainActivity.java").read_text(encoding="utf-8")
        self.assertIn("addRootSection", source)
        self.assertIn("MtkSuRunner.run", source)

    def test_no_exploit_binary_is_shipped_in_the_apk(self):
        main = ANDROID_APP / "src" / "main"
        for folder in ("assets", "jniLibs", "res/raw"):
            path = main / folder
            if not path.exists():
                continue
            for item in path.rglob("*"):
                if item.is_file():
                    with self.subTest(file=str(item.relative_to(main))):
                        self.assertNotIn(item.suffix.lower(),
                                         {".apk", ".so", ".elf", ".bin", ".sh"})

    def test_uncommitted_unisoc_script_is_not_in_the_tree(self):
        main = ANDROID_APP / "src" / "main"
        scripts = [item for item in main.rglob("*.sh") if item.is_file()]
        self.assertEqual(scripts, [])
        source = (JAVA_DIR / "UnisocSuRunner.java").read_text(encoding="utf-8")
        self.assertNotIn("Welcome to the Unisoc-SU Shell", source)
        self.assertNotIn("Unisoc-SU Shell provided by", source)
        self.assertNotIn("export PATH=", source)

    def test_unisoc_section_is_wired_into_the_activity(self):
        source = (JAVA_DIR / "MainActivity.java").read_text(encoding="utf-8")
        self.assertIn("addUnisocSection", source)
        self.assertIn("UnisocShell", source)
        self.assertIn("UnisocSuRunner.loadScript", source)

    def test_unisoc_script_is_pinned_to_a_commit_and_sha256(self):
        source = (JAVA_DIR / "UnisocSuRunner.java").read_text(encoding="utf-8")
        self.assertIn("d862639979134b76a93248afe98f301a4b61e1d4", source)
        self.assertIn("Skorpion96/unisoc-su", source)
        self.assertIn(
            "f0085dd58feec1cbf05a7be7ce924afbee757fe6bbe00967bacd2499377323d7", source)

    def test_unisoc_manifest_queries_engineermode_and_systools(self):
        manifest = MANIFEST.read_text(encoding="utf-8")
        self.assertIn('android:name="com.sprd.engineermode"', manifest)
        self.assertIn('android:name="com.sammy.systools"', manifest)

    def test_unisoc_shell_checks_the_engineermode_domain(self):
        source = (JAVA_DIR / "UnisocShell.java").read_text(encoding="utf-8")
        self.assertIn("u:r:sprd_engineermode_app", source)
        self.assertIn("127.0.0.1", source)
        self.assertIn("Enter command (type 'exit' to quit):", source)
        self.assertIn("MAX_ROOT_COMMAND_BYTES", source)

    def test_unisoc_am_start_and_explicit_activity_are_wired(self):
        runner = (JAVA_DIR / "UnisocSuRunner.java").read_text(encoding="utf-8")
        self.assertIn('"com.sprd.engineermode.EngineerModeActivity"', runner)
        self.assertIn(
            '"am start -n com.sprd.engineermode/com.sprd.engineermode.EngineerModeActivity"',
            runner)
        self.assertIn('"adb shell " + AM_START_COMMAND', runner)
        activity = (JAVA_DIR / "MainActivity.java").read_text(encoding="utf-8")
        self.assertIn("ComponentName(UnisocSuRunner.ENGINEERMODE_PACKAGE", activity)
        self.assertIn("getLaunchIntentForPackage", activity)
        self.assertIn("ADB_AM_START_COMMAND", activity)
        self.assertIn("AM_START_COMMAND", activity)

    def test_unisoc_dialer_codes_and_enabler_props_are_exposed(self):
        runner = (JAVA_DIR / "UnisocSuRunner.java").read_text(encoding="utf-8")
        for token in ("*#*#83781#*#*", "*#*#983#*#*", "*983*673636#",
                      "setprop persist.sys.snd.level.pwd 1",
                      "setprop persist.sys.emode.enable 1"):
            self.assertIn(token, runner)
        activity = (JAVA_DIR / "MainActivity.java").read_text(encoding="utf-8")
        self.assertIn("EMODE_KEYPAD_CODE", activity)
        self.assertIn("EMODE_ENABLE_CODE", activity)
        self.assertIn("EMODE_UNLOCK_PROP", activity)
        self.assertIn("EMODE_ENABLE_PROP", activity)
        self.assertIn('Uri.fromParts("tel", code, null)', activity)

    def test_unisoc_docs_match_pinned_provenance(self):
        doc = (DOCS_DIR / "unisoc-su.md").read_text(encoding="utf-8")
        self.assertIn("f0085dd58feec1cbf05a7be7ce924afbee757fe6bbe00967bacd2499377323d7", doc)
        self.assertIn("d862639979134b76a93248afe98f301a4b61e1d4", doc)
        self.assertIn("com.sammy.systools", doc)

    def test_android_ui_is_hebrew_and_rtl(self):
        manifest = MANIFEST.read_text(encoding="utf-8")
        self.assertIn('android:supportsRtl="true"', manifest)
        self.assertIn('android:label="ערכת כלי Root"', manifest)
        activity = (JAVA_DIR / "MainActivity.java").read_text(encoding="utf-8")
        self.assertIn("View.LAYOUT_DIRECTION_RTL", activity)
        for label in ("גישת root (MTK-SU)", "גישת root (Unisoc-SU)", "בדיקת תאימות",
                      "שיתוף דוח JSON", "פתיחת EngineerMode", "יציאה מ-root shell"):
            self.assertIn(label, activity)
        self.assertIn("קטלוג בלבד", CATALOG.read_text(encoding="utf-8"))

    def test_root_sections_expose_copy_clear_and_quick_commands(self):
        activity = (JAVA_DIR / "MainActivity.java").read_text(encoding="utf-8")
        for label in ("העתקת פלט", "ניקוי פלט", "פקודות מהירות", "אודות"):
            self.assertIn(label, activity)
        self.assertIn("addOutputButtons(layout, rootOutput)", activity)
        self.assertIn("addOutputButtons(layout, unisocOutput)", activity)
        self.assertIn("addPresetButtons(layout, rootCommand", activity)
        self.assertIn("addPresetButtons(layout, unisocCommand", activity)
        self.assertIn('{"id", "getprop", "uname -r"}', activity)

    def test_explicit_source_status_busy_guards_and_about(self):
        activity = (JAVA_DIR / "MainActivity.java").read_text(encoding="utf-8")
        provider = (JAVA_DIR / "MtkSuProvider.java").read_text(encoding="utf-8")
        runner = (JAVA_DIR / "UnisocSuRunner.java").read_text(encoding="utf-8")
        self.assertIn("static boolean isBundled", provider)
        self.assertIn("static boolean isPrepared", provider)
        self.assertIn("static boolean isScriptLoaded", runner)
        for token in (
            "refreshRootSource",
            "refreshUnisocSource",
            "setRootBusy",
            "setUnisocBusy",
            "מוצמד בתוך ה-APK",
            "יורד לפי דרישה",
            "showAbout",
            "getPackageInfo(getPackageName(), 0)",
        ):
            with self.subTest(token=token):
                self.assertIn(token, activity)
        self.assertIn('about.setText("אודות")', activity)

    def test_offline_bundling_is_opt_in_and_checksummed(self):
        gradle = BUILD_GRADLE.read_text(encoding="utf-8")
        self.assertIn("bundleMtkSu", gradle)
        self.assertIn(
            "35074de50087b7f34dffb1252bd271eee5b59401933e757855bc89e473505b37", gradle)


GHOSTLOCK_JAVA = JAVA_DIR / "GhostLock.java"


class GhostLockFeatureTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.activity = (JAVA_DIR / "MainActivity.java").read_text(encoding="utf-8")
        cls.ghost = GHOSTLOCK_JAVA.read_text(encoding="utf-8")
        cls.manifest = MANIFEST.read_text(encoding="utf-8")
        cls.android_readme = (ANDROID_APP.parent / "README.md").read_text(encoding="utf-8")
        cls.app_readme = (APP_DIR / "README.md").read_text(encoding="utf-8")
        cls.root_readme = (REPO_DIR / "README.md").read_text(encoding="utf-8")
        cls.doc = (DOCS_DIR / "cve-2026-43499-ghostlock.md").read_text(encoding="utf-8")

    def test_ghostlock_section_is_wired_into_the_activity(self):
        for token in (
            "addGhostLockSection",
            "GhostLock.probe",
            "GhostLock.checkKernel",
            "GhostLock.guide",
            "GhostLock.DIAGNOSTIC_COMMANDS",
            "GhostLock.APP_RELEASES_URL",
            "GhostLock.APP_PACKAGE",
            "בדיקת התאמה מלאה",
            "פתיחת GhostLock App",
            "מדריך הרצה",
            "העתקת פקודות ADB",
            "חיפוש פורט ב-Finder",
            "דף ההורדות",
            "addOutputButtons(layout, ghostLockOutput)",
            "refreshGhostLockSource",
            "setGhostLockBusy",
            "if (ghostLockBusy)",
        ):
            with self.subTest(token=token):
                self.assertIn(token, self.activity)

    def test_ghostlock_manifest_queries_only_the_canonical_upstream_package(self):
        self.assertIn('<package android:name="org.lsposed.lsprivilege" />', self.manifest)
        self.assertIn('static final String APP_PACKAGE = "org.lsposed.lsprivilege";', self.ghost)
        self.assertNotIn("com.ghostlock.app", self.manifest)
        self.assertNotIn("com.ghostlock.app", self.ghost)
        self.assertNotIn("dev.busung.s25uroot", self.manifest)

    def test_ghostlock_uses_documented_range_fixes_and_finder_status_tokens(self):
        for token in (
            "2.6.39",
            "7.1",
            'if ("6.1".equals(branch)) return 175;',
            'if ("6.6".equals(branch)) return 140;',
            'if ("6.12".equals(branch)) return 86;',
            'if ("6.18".equals(branch)) return 27;',
            'if ("7.0".equals(branch)) return 4;',
            'new KernelVerdict("likely"',
            'new KernelVerdict("patched"',
            'new KernelVerdict("unknown"',
            'new KernelVerdict("na"',
            "CONFIG_FUTEX_PI=y",
            "offsets",
        ):
            with self.subTest(token=token):
                self.assertIn(token, self.ghost)

    def test_ghostlock_reads_futex_pi_read_only_and_keeps_unknown_explicit(self):
        for token in (
            "/proc/config.gz",
            "CONFIG_FUTEX_PI",
            "CONFIG_FUTEX_PI is not set",
            "new GZIPInputStream",
            '"enabled"',
            '"disabled"',
            '"unknown"',
            "SELinux",
            "אין להריץ",
            "kernel panic",
            "bootloop",
        ):
            with self.subTest(token=token):
                self.assertIn(token, self.ghost)

    def test_ghostlock_section_has_no_payload_download_writer_or_runner(self):
        for forbidden in (
            "HttpURLConnection",
            "java.net",
            "FileOutputStream",
            "setExecutable",
            "chmod ",
            "DexClassLoader",
            "Runtime.getRuntime",
            "GhostLock.run",
            "GhostLock.execute",
        ):
            with self.subTest(forbidden=forbidden):
                self.assertNotIn(forbidden, self.ghost)
        self.assertIn('Shell.run(new String[]{"getprop", name}, 3)', self.ghost)

    def test_ghostlock_docs_record_upstream_and_android_11_limits(self):
        for token in (
            "org.lsposed.lsprivilege",
            "minSdk = 31",
            "Android 12+",
            "no verified Exynos port for Android 11",
            "No exploit payload is bundled or downloaded",
        ):
            with self.subTest(doc=token):
                self.assertIn(token, self.android_readme)
        for text in (self.app_readme, self.root_readme, self.doc):
            with self.subTest(text=text[:40]):
                self.assertIn("CVE-2026-43499", text)
        self.assertIn("org.lsposed.lsprivilege", self.doc)
        self.assertIn("אין פורט Exynos מאומת ל-Android 11", self.doc)
        self.assertIn("אין פורט Exynos מאומת ל-Android 11", self.root_readme)

    def test_ghostlock_guide_does_not_claim_universal_support(self):
        for token in (
            "אין בתיעוד פורט Exynos מאומת",
            "minSdk 31",
            "bootloop",
            "אינו נבנה כאן",
            "root זמני בלבד",
        ):
            with self.subTest(token=token):
                self.assertIn(token, self.ghost)


if __name__ == "__main__":
    unittest.main()
