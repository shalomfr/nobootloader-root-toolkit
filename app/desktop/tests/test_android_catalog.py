import json
import unittest
from pathlib import Path


APP_DIR = Path(__file__).resolve().parents[2]
REPO_DIR = APP_DIR.parent
CATALOG = APP_DIR / "android" / "app" / "src" / "main" / "assets" / "tools.json"
DOCS_DIR = REPO_DIR / "docs"

VALID_MODES = {"apk", "shizuku", "mixed", "terminal", "pc"}
VALID_CHANNELS = {"app", "adb", "bootloader", "none"}
VALID_ON_DEVICE = {"yes", "partial", "no"}
VALID_PERSISTENCE = {"temp", "persistent", "unknown"}
REQUIRED_FIELDS = (
    "id",
    "name",
    "category",
    "mode",
    "channel",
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
                self.assertIn(tool["channel"], VALID_CHANNELS)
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

    def test_channel_is_honest_about_required_shell(self):
        # A pc/shizuku/mixed chain always needs a shell; only pure on-device
        # app/terminal tools may claim the no-ADB channel.
        for tool in self.tools:
            with self.subTest(tool=tool["id"]):
                if tool["mode"] in ("pc", "shizuku", "mixed"):
                    self.assertEqual(tool["channel"], "adb")
                if tool["channel"] == "app":
                    self.assertIn(tool["mode"], ("apk", "terminal"))

    def test_catalog_channel_vocabulary_matches_finder(self):
        data = (DOCS_DIR / "finder-data.js").read_text(encoding="utf-8")
        for channel in ("app", "adb", "none"):
            self.assertIn("channel: '" + channel + "'", data)
        self.assertIn("bootloader:", data)
        engine = (DOCS_DIR / "finder-engine.js").read_text(encoding="utf-8")
        self.assertIn("channel: 'none'", engine)


class FinderChannelTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.data = (DOCS_DIR / "finder-data.js").read_text(encoding="utf-8")
        cls.engine = (DOCS_DIR / "finder-engine.js").read_text(encoding="utf-8")
        cls.ui = (DOCS_DIR / "finder-ui.js").read_text(encoding="utf-8")
        cls.html = (DOCS_DIR / "finder.html").read_text(encoding="utf-8")

    def _block(self, source, start, end):
        return source.split(start, 1)[1].split(end, 1)[0]

    def test_every_exploit_declares_a_channel(self):
        block = self._block(self.data, "var EXPLOITS = [", "\n  ];")
        self.assertEqual(block.count("id: '"), block.count("channel: '"))

    def test_every_port_declares_a_channel(self):
        block = self._block(self.data, "var PORTS = [", "\n  ];")
        records = [line for line in block.splitlines() if "family: '" in line]
        declared = [line for line in records if "channel: '" in line]
        self.assertEqual(len(records), 72)
        self.assertEqual(len(records), len(declared))

    def test_every_research_row_declares_a_channel(self):
        block = self._block(self.engine, "var RESEARCH = [", "\n  ];")
        self.assertEqual(block.count("{ id: '"), block.count("channel: '"))

    def test_channel_table_covers_every_declared_value(self):
        table = self._block(self.data, "var CHANNEL = {", "\n  };")
        for channel in VALID_CHANNELS:
            self.assertIn(channel + ":", table)
        self.assertIn("CHANNEL: CHANNEL", self.data)

    def test_form_exposes_channel_select_and_url_round_trip(self):
        self.assertIn('id="f-channel"', self.html)
        self.assertIn('name="channel"', self.html)
        for value in VALID_CHANNELS:
            self.assertIn('value="' + value + '"', self.html)
        self.assertIn("el.channel = $('f-channel')", self.ui)
        self.assertIn("channel: el.channel.value", self.ui)
        self.assertIn("p.set('channel', inp.channel)", self.ui)
        self.assertIn("channel: p.get('channel') || ''", self.ui)

    def test_engine_filters_nothing_when_channel_is_empty(self):
        self.assertIn("channel: input.channel || ''", self.engine)
        self.assertIn("d.channel", self.engine)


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
        cls.manager = (JAVA_DIR / "KernelSuManager.java").read_text(encoding="utf-8")
        cls.installer = (JAVA_DIR / "ApkInstaller.java").read_text(encoding="utf-8")
        cls.receiver = (JAVA_DIR / "ApkInstallReceiver.java").read_text(encoding="utf-8")
        cls.gradle = BUILD_GRADLE.read_text(encoding="utf-8")
        cls.workflow = (
            REPO_DIR / ".github" / "workflows" / "android-build.yml"
        ).read_text(encoding="utf-8")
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
            "GhostLock.FORK_PACKAGE",
            "GhostLock.FORK_RELEASE_URL",
            "GhostLock.FORK_REPO_URL",
            "GhostLock.forkWarning()",
            "ApkInstaller.isBundled",
            "ApkInstaller.isBundled(this, GhostLock.FORK_ASSET_NAME)",
            "ApkInstaller.isBundled(this, KernelSuManager.ASSET_NAME)",
            "ApkInstaller.canInstall",
            "ApkInstaller.openInstallPermissionSettings",
            "ApkInstaller.installBundledFork",
            "ApkInstaller.installBundledKernelSuManager",
            "ApkInstaller.takeResult",
            "startGhostLockForkInstall",
            "continueGhostLockForkInstall",
            "installGhostLockFork",
            "openGhostLockFork",
            "KernelSuManager.installWarning()",
            "KernelSuManager.PACKAGE",
            "installKernelSuManager",
            "continueKernelSuManagerInstall",
            "startKernelSuManagerInstall",
            "openKernelSuManager",
            "ghostLockRetryInstall",
            "RETRY_KERNELSU",
            "onResume",
            "בדיקת התאמה מלאה",
            "פתיחת GhostLock App",
            "נדרש ADB (USB או אלחוטי)",
            "אין root בלחיצה אחת",
            "התקנת פורק Android 11",
            "פתיחת פורק Android 11",
            "התקנת BakaSU",
            "פתיחת BakaSU",
            "בחירת מודול kernelsu.ko חיצוני",
            "טעינת מודול kernelsu.ko חיצוני",
            "Intent.ACTION_GET_CONTENT",
            "REQUEST_CHOOSE_KO",
            "handleKoResult",
            "onActivityResult",
            "Environment.getExternalStorageDirectory()",
            "kernelsu.ko",
            "המודול הועתק בהצלחה",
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

    def test_ghostlock_manifest_declares_upstream_fork_installer_and_receiver(self):
        self.assertIn('<package android:name="org.lsposed.lsprivilege" />', self.manifest)
        self.assertIn('<package android:name="com.ghostlock.app" />', self.manifest)
        self.assertIn('<package android:name="com.resukisu.resukisu" />', self.manifest)
        self.assertIn('android.permission.REQUEST_INSTALL_PACKAGES', self.manifest)
        self.assertIn('android.permission.READ_EXTERNAL_STORAGE', self.manifest)
        self.assertIn('android:name=".ApkInstallReceiver"', self.manifest)
        self.assertIn('static final String APP_PACKAGE = "org.lsposed.lsprivilege";', self.ghost)
        self.assertIn('static final String FORK_PACKAGE = "com.ghostlock.app";', self.ghost)
        self.assertIn('static final String PACKAGE = "com.resukisu.resukisu";', self.manager)
        self.assertNotIn("dev.busung.s25uroot", self.manifest)

    def test_ghostlock_fork_is_opt_in_checksummed_and_never_committed(self):
        for token in (
            "val bundleGhostLockFork =",
            "?: false",
            "fetchGhostLockFork",
            "https://github.com/markyogi585-bot/ghostlock-app/releases/download/"
            "v1.2-android11/GhostLock-release.apk",
            "a7659bcfda4a88bcefe59330f42aa8cd5b28e3ebcb0154d82a1cd928a7d0e88e",
            "ghostlock-fork.apk",
            'noCompress += "apk"',
            'sourceSets.getByName("main").assets.srcDir(ghostLockForkAssets)',
            "dependsOn(fetchGhostLockFork)",
        ):
            with self.subTest(gradle=token):
                self.assertIn(token, self.gradle)
        for token in (
            "-PbundleGhostLockFork=true",
            "root-toolkit-companion-debug-ghostlock-fork",
            "a7659bcfda4a88bcefe59330f42aa8cd5b28e3ebcb0154d82a1cd928a7d0e88e",
            "assets/ghostlock-fork.apk",
        ):
            with self.subTest(workflow=token):
                self.assertIn(token, self.workflow)
        self.assertIn("*.apk", (REPO_DIR / ".gitignore").read_text(encoding="utf-8"))
        staged_apks = list((ANDROID_APP / "src" / "main").rglob("*.apk"))
        self.assertEqual(staged_apks, [])

    def test_bakasu_manager_is_opt_in_checksummed_and_never_committed(self):
        for token in (
            "val bundleKernelSuManager =",
            "?: false",
            "fetchKernelSuManager",
            "https://github.com/Baka-SU/BakaSU/releases/download/v1.0.0/"
            "BakaSU_v1.0.0_35341-arm64-v8a-release.apk",
            "5c6bcda2f965bdefbdbb80ed4e9ebe0999c8619985beef4aee1c37bc4932a8da",
            "kernelsu-manager.apk",
            'sourceSets.getByName("main").assets.srcDir(kernelSuManagerAssets)',
            "dependsOn(fetchKernelSuManager)",
        ):
            with self.subTest(gradle=token):
                self.assertIn(token, self.gradle)
        for token in (
            "-PbundleKernelSuManager=true",
            "-PbundleGhostLockFork=true -PbundleKernelSuManager=true",
            "root-toolkit-companion-debug-ghostlock-fork",
            "assets/kernelsu-manager.apk",
            "5c6bcda2f965bdefbdbb80ed4e9ebe0999c8619985beef4aee1c37bc4932a8da",
        ):
            with self.subTest(workflow=token):
                self.assertIn(token, self.workflow)
        for token in (
            'static final String DISPLAY_NAME = "BakaSU";',
            'static final String VERSION_NAME = "v1.0.0";',
            'static final String PACKAGE = "com.resukisu.resukisu";',
            'static final String ASSET_NAME = "kernelsu-manager.apk";',
            "https://github.com/Baka-SU/BakaSU",
            "5c6bcda2f965bdefbdbb80ed4e9ebe0999c8619985beef4aee1c37bc4932a8da",
            "static final int MIN_SDK = 26;",
            "arm64-v8a",
            "GPL-3.0",
        ):
            with self.subTest(manager=token):
                self.assertIn(token, self.manager)
        self.assertIn("*.apk", (REPO_DIR / ".gitignore").read_text(encoding="utf-8"))
        self.assertEqual(list((ANDROID_APP / "src" / "main").rglob("*.apk")), [])

    def test_apk_installer_uses_system_installer_without_silent_or_auto_run(self):
        for token in (
            "getPackageInstaller()",
            "PackageInstaller.SessionParams.MODE_FULL_INSTALL",
            "installer.createSession(params)",
            "installer.openSession(sessionId)",
            "session.openWrite(sessionName, 0, size)",
            "session.fsync(output)",
            "session.commit(pending.getIntentSender())",
            "PendingIntent.FLAG_MUTABLE",
            "Build.VERSION.SDK_INT >= 31",
            "canRequestPackageInstalls()",
            "Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES",
            "new Intent(activity, ApkInstallReceiver.class)",
            "installBundledFork",
            "installBundledKernelSuManager",
            "KernelSuManager.ASSET_NAME",
            "KEY_PENDING_NAME",
            "KEY_PENDING_PACKAGE",
            "setPending(activity, target.displayName, target.packageName)",
            "target.minSdk",
            "STATUS_SUCCESS",
            "STATUS_FAILURE_ABORTED",
            "STATUS_FAILURE_INCOMPATIBLE",
            "לא הופעל אוטומטית",
        ):
            with self.subTest(installer=token):
                self.assertIn(token, self.installer)
        for forbidden in (
            "DevicePolicyManager",
            "Runtime.getRuntime",
            "DexClassLoader",
            "setExecutable",
            "getLaunchIntentForPackage",
            "ACTION_VIEW",
            "FileOutputStream",
            "HttpURLConnection",
            "java.net",
        ):
            with self.subTest(installer_forbidden=forbidden):
                self.assertNotIn(forbidden, self.installer)
        for token in (
            "PackageInstaller.STATUS_PENDING_USER_ACTION",
            "Intent.EXTRA_INTENT",
            "Intent.FLAG_ACTIVITY_NEW_TASK",
            "context.startActivity(confirm)",
            "ApkInstaller.recordResult",
        ):
            with self.subTest(receiver=token):
                self.assertIn(token, self.receiver)
        self.assertIn("STATUS_PENDING_USER_ACTION", self.receiver)
        self.assertIn("android:exported=\"false\"", self.manifest)

    def test_ghostlock_fork_warning_states_provenance_and_risks(self):
        for token in (
            "com.ghostlock.app",
            "FORK_VERSION",
            "FORK_COMMIT",
            "FORK_REPO_URL",
            "FORK_SHA256",
            "Apache-2.0",
            "arm64-v8a",
            "minSdk 30",
            "Shizuku",
            "KernelSU",
            "Exynos",
            "Android 11",
            "Android 13–16",
            "kernel panic",
            "bootloop",
            "מסך המערכת",
            "לא תופעל",
            "לא תריץ ניצול אוטומטית",
        ):
            with self.subTest(token=token):
                self.assertIn(token, self.ghost)
        for token in (
            "GhostLock.forkWarning()",
            "continueGhostLockForkInstall()",
            "startGhostLockForkInstall()",
            "installGhostLockFork()",
            "ApkInstaller.installBundledFork(this)",
            "new Thread(() ->",
            "setGhostLockBusy(true)",
            "setGhostLockBusy(false)",
        ):
            with self.subTest(activity=token):
                self.assertIn(token, self.activity)

    def test_bakasu_manager_warning_and_install_flow_are_honest(self):
        for token in (
            "com.resukisu.resukisu",
            "BakaSU",
            "v1.0.0",
            "Baka-SU/BakaSU",
            "5c6bcda2f965bdefbdbb80ed4e9ebe0999c8619985beef4aee1c37bc4932a8da",
            "GPL-3.0",
            "arm64-v8a",
            "minSdk 26",
            "CN=ReSukiSU",
            "אינה מעניקה root",
            "ksud late-load",
            "android12-5.10",
            "android17-6.18",
            "אין בו android11-5.4",
            "4.14/4.19",
            "Exynos",
            "Android 11",
            "מסך המערכת",
            "לא תופעל אוטומטית",
        ):
            with self.subTest(warning=token):
                self.assertIn(token, self.manager)
        for forbidden in (
            "HttpURLConnection",
            "java.net",
            "FileOutputStream",
            "setExecutable",
            "DexClassLoader",
            "Runtime.getRuntime",
            "PackageInstaller",
            "getLaunchIntentForPackage",
            "Shell.run",
        ):
            with self.subTest(manager_forbidden=forbidden):
                self.assertNotIn(forbidden, self.manager)
        for token in (
            "KernelSuManager.installWarning()",
            "continueKernelSuManagerInstall()",
            "startKernelSuManagerInstall()",
            "installKernelSuManager()",
            "openKernelSuManager()",
            "ApkInstaller.installBundledKernelSuManager(this)",
            "RETRY_KERNELSU",
            "startKernelSuManagerInstall();",
            "KernelSuManager.MIN_SDK",
            "Build.VERSION.SDK_INT < KernelSuManager.MIN_SDK",
            "isExternalModuleStaged()",
            "chooseExternalModule()",
            "handleKoResult(data.getData())",
        ):
            with self.subTest(activity=token):
                self.assertIn(token, self.activity)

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

    def test_ghostlock_docs_record_upstream_android_11_and_opt_in_fork_limits(self):
        for token in (
            "org.lsposed.lsprivilege",
            "minSdk = 31",
            "minSdk = 30",
            "Android 12+",
            "no verified Exynos port for Android 11",
            "markyogi585-bot/ghostlock-app",
            "v1.2-android11",
            "a7659bcfda4a88bcefe59330f42aa8cd5b28e3ebcb0154d82a1cd928a7d0e88e",
            "bundleGhostLockFork",
            "REQUEST_INSTALL_PACKAGES",
            "PackageInstaller.Session",
            "No silent install is possible",
            "continues automatically",
            "arm64-v8a",
            "Shizuku",
            "KernelSU",
            "Android 13–16",
            "never starts the fork",
            "BakaSU",
            "com.resukisu.resukisu",
            "Baka-SU/BakaSU",
            "5c6bcda2f965bdefbdbb80ed4e9ebe0999c8619985beef4aee1c37bc4932a8da",
            "-PbundleKernelSuManager=true",
            "אינה מעניקה root",
            "android12-5.10",
            "android17-6.18",
            "Requires ADB",
            "no one-tap root",
        ):
            with self.subTest(doc=token):
                self.assertIn(token, self.android_readme)
        self.assertNotIn("No exploit payload is bundled or downloaded", self.android_readme)
        for token in (
            "markyogi585-bot/ghostlock-app",
            "v1.2-android11",
            "9da68bb938af158d8b3f1a67ba7b3445267e748d",
            "a7659bcfda4a88bcefe59330f42aa8cd5b28e3ebcb0154d82a1cd928a7d0e88e",
            "com.ghostlock.app",
            "minSdk = 30",
            "arm64-v8a",
            "Shizuku",
            "KernelSU",
            "PackageInstaller.Session",
            "Device Owner",
            "אינה יכולה להתקין APK בשקט",
            "אין פורט Exynos מאומת ל-Android 11",
            "Baka-SU/BakaSU",
            "v1.0.0",
            "5a0e8dd6cbfe62690d8060a3c3e98d35fe686eac",
            "BakaSU_v1.0.0_35341-arm64-v8a-release.apk",
            "5c6bcda2f965bdefbdbb80ed4e9ebe0999c8619985beef4aee1c37bc4932a8da",
            "com.resukisu.resukisu",
            "minSdk = 26",
            "-PbundleKernelSuManager=true",
            "אינה מעניקה root",
            "ksud late-load",
            "android12-5.10",
            "android17-6.18",
            "נדרש ADB (USB או Wireless debugging)",
            "אין root בלחיצה אחת",
        ):
            with self.subTest(doc_file=token):
                self.assertIn(token, self.doc)
        for text in (self.app_readme, self.root_readme, self.doc):
            with self.subTest(text=text[:40]):
                self.assertIn("CVE-2026-43499", text)
        self.assertIn("org.lsposed.lsprivilege", self.doc)
        self.assertIn("אין פורט Exynos מאומת ל-Android 11", self.root_readme)
        self.assertIn("-PbundleGhostLockFork=true", self.root_readme)
        self.assertIn("-PbundleKernelSuManager=true", self.root_readme)
        self.assertIn("BakaSU", self.root_readme)
        self.assertIn("com.resukisu.resukisu", self.root_readme)
        self.assertIn("אין התקנה שקטה", self.root_readme)
        self.assertIn("v0.8.0", self.app_readme)

    def test_no_static_setuid_su_is_packaged_or_claimed(self):
        # The app cannot write /data/local/tmp (shell:shell 0771 + SELinux),
        # and /data is nosuid, so a bundled setuid su could never grant root.
        self.assertNotIn("bundleStaticSu", self.gradle)
        self.assertNotIn("libmagisk", self.gradle)
        for text, label in ((self.activity, "activity"), (self.ghost, "ghostlock")):
            with self.subTest(code=label):
                self.assertNotIn("StaticSu", text)
                self.assertNotIn("6755", text)
                self.assertNotIn("setExecutable", text)
        self.assertIn("data/local/tmp/su -c", self.ghost)
        for token in ("/data/local/tmp", "nosuid", "0771", "EACCES", "libmagisk.so"):
            with self.subTest(doc=token):
                self.assertIn(token, self.doc)

    def test_ghostlock_guide_does_not_claim_universal_support(self):
        for token in (
            "אין בתיעוד פורט Exynos מאומת",
            "נדרש ADB (USB או אלחוטי)",
            "אין root בלחיצה אחת",
            "minSdk 31",
            "bootloop",
            "אינו נבנה כאן",
            "root זמני בלבד",
            "Shizuku",
            "KernelSU",
            "התקנת פורק Android 11",
            "ההפעלה ידנית בלבד",
        ):
            with self.subTest(token=token):
                self.assertIn(token, self.ghost)


if __name__ == "__main__":
    unittest.main()
