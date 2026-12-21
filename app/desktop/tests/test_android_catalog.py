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
                        self.assertNotIn(item.suffix.lower(), {".apk", ".so", ".elf", ".bin"})

    def test_offline_bundling_is_opt_in_and_checksummed(self):
        gradle = BUILD_GRADLE.read_text(encoding="utf-8")
        self.assertIn("bundleMtkSu", gradle)
        self.assertIn(
            "35074de50087b7f34dffb1252bd271eee5b59401933e757855bc89e473505b37", gradle)


if __name__ == "__main__":
    unittest.main()
