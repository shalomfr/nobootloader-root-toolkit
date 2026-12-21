"""Unit tests for the desktop companion's pure helpers.

These tests never call ADB, touch a device, or need PySide6:

    python -m unittest discover -s app/desktop/tests -v
"""
from __future__ import annotations

import json
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import main  # noqa: E402

SAMPLE_PROPS_OUTPUT = """[
[ro.product.manufacturer]: [Google]
[ro.product.brand]: [google]
[ro.product.model]: [Pixel 9]
[ro.product.device]: [tokay]
[ro.product.name]: [tokay]
[ro.product.board]: [tokay]
[ro.soc.manufacturer]: [Google]
[ro.soc.model]: [Tensor G4]
[ro.board.platform]: [zumapro]
[ro.build.version.release]: [16]
[ro.build.version.sdk]: [36]
[ro.build.version.security_patch]: [2026-07-05]
[ro.build.id]: [BP2A.250705.008]
[ro.build.version.incremental]: [12345678]
[ro.build.fingerprint]: [google/tokay/tokay:16/BP2A.250705.008/12345678:user/release-keys]
[ro.product.cpu.abi]: [arm64-v8a]
[ro.product.cpu.abilist]: [arm64-v8a,armeabi-v7a,armeabi]
]
"""


def sample_report() -> dict[str, object]:
    return main.build_report(
        "ABC123",
        main.parse_getprop(SAMPLE_PROPS_OUTPUT),
        "6.1.99-android14-11-gabc123",
        adb="adb 35.0.2",
    )


class ParseGetpropTests(unittest.TestCase):
    def test_parses_keys_and_values(self) -> None:
        props = main.parse_getprop(SAMPLE_PROPS_OUTPUT)
        self.assertEqual(props["ro.product.model"], "Pixel 9")
        self.assertEqual(props["ro.build.version.security_patch"], "2026-07-05")
        self.assertEqual(len(props), 17)

    def test_ignores_noise_and_handles_crlf(self) -> None:
        output = "garbage line\r\n[ro.product.model]: [Pixel 9]\r\n"
        self.assertEqual(main.parse_getprop(output), {"ro.product.model": "Pixel 9"})

    def test_empty_value_is_kept(self) -> None:
        self.assertEqual(main.parse_getprop("[ro.foo]: []"), {"ro.foo": ""})


class ParseKernelTests(unittest.TestCase):
    def test_android_suffix(self) -> None:
        kernel = main.parse_kernel("6.1.99-android14-11-gabc123")
        self.assertEqual(kernel["version"], "6.1.99")
        self.assertEqual(kernel["branch"], "6.1")
        self.assertIsNone(kernel["rc"])
        self.assertEqual(kernel["kmi"], "android14-6.1")

    def test_rc_suffix(self) -> None:
        kernel = main.parse_kernel("6.12.0-rc3")
        self.assertEqual(kernel["version"], "6.12.0")
        self.assertEqual(kernel["rc"], 3)

    def test_unknown_kernel_is_not_guessed(self) -> None:
        kernel = main.parse_kernel("custom-build")
        self.assertEqual(kernel["version"], "")
        self.assertEqual(kernel["branch"], "")
        self.assertEqual(kernel["raw"], "custom-build")


class ManufacturerAndChipsetTests(unittest.TestCase):
    def test_manufacturer_normalization(self) -> None:
        self.assertEqual(main.normalize_manufacturer("OnePlus"), "oneplus")
        self.assertEqual(main.normalize_manufacturer("  OPPO "), "oppo")
        self.assertEqual(main.normalize_manufacturer("iQOO"), "vivo")
        self.assertEqual(main.normalize_manufacturer("Redmi"), "xiaomi")
        self.assertEqual(main.normalize_manufacturer("Unknown Vendor"), "")

    def test_chipset_from_soc(self) -> None:
        self.assertEqual(main.infer_chipset("Qualcomm", ""), "snapdragon")
        self.assertEqual(main.infer_chipset("MediaTek", ""), "mediatek")
        self.assertEqual(main.infer_chipset("Google", ""), "tensor")

    def test_chipset_from_platform(self) -> None:
        self.assertEqual(main.infer_chipset("", "mt6989"), "mediatek")
        self.assertEqual(main.infer_chipset("", "s905l2"), "amlogic")
        self.assertEqual(main.infer_chipset("", "zumapro"), "")


class BuildReportTests(unittest.TestCase):
    def test_report_shape(self) -> None:
        report = sample_report()
        self.assertTrue(report["read_only"])
        self.assertEqual(report["schema"], main.SCHEMA)
        self.assertEqual(report["serial"], "ABC123")
        self.assertEqual(report["adb"], "adb 35.0.2")

        device = report["device"]
        self.assertEqual(device["manufacturer"], "google")
        self.assertEqual(device["model"], "Pixel 9")
        self.assertEqual(device["device"], "tokay")
        self.assertEqual(device["chipset"], "tensor")

        android = report["android"]
        self.assertEqual(android["release"], "16")
        self.assertEqual(android["major"], "16")
        self.assertEqual(android["security_patch"], "2026-07-05")

        kernel = report["kernel"]
        self.assertEqual(kernel["version"], "6.1.99")

    def test_missing_properties_become_empty_strings(self) -> None:
        report = main.build_report("X", {}, "")
        device = report["device"]
        self.assertEqual(device["model"], "")
        self.assertEqual(device["manufacturer"], "")
        self.assertEqual(report["android"]["major"], "")
        self.assertEqual(report["kernel"]["version"], "")


class FinderUrlTests(unittest.TestCase):
    def test_url_contains_documented_fields_only(self) -> None:
        url = main.build_finder_url(sample_report())
        self.assertTrue(url.startswith(main.FINDER_BASE + "?"))
        query = url.split("?", 1)[1]
        self.assertIn("mfr=google", query)
        self.assertIn("model=Pixel+9+tokay", query)
        self.assertIn("android=16", query)
        self.assertIn("kernel=6.1.99-android14-11-gabc123", query)
        self.assertIn("chipset=tensor", query)
        self.assertIn("spl=2026-07-05", query)

    def test_empty_report_returns_bare_base(self) -> None:
        report = main.build_report("X", {}, "")
        self.assertEqual(main.build_finder_url(report), main.FINDER_BASE)

    def test_model_not_duplicated_when_codename_present(self) -> None:
        report = main.build_report(
            "X", {"ro.product.model": "Pixel 9 tokay", "ro.product.device": "tokay"}, ""
        )
        self.assertIn("model=Pixel+9+tokay", main.build_finder_url(report))
        self.assertNotIn("tokay+tokay", main.build_finder_url(report))


class CollectReportTests(unittest.TestCase):
    def test_collect_report_uses_single_getprop_round_trip(self) -> None:
        calls: list[tuple[str, ...]] = []

        def fake_adb(*args: str, timeout: int = 15) -> str:
            calls.append(args)
            if args == ("-s", "ABC123", "shell", "uname", "-r"):
                return "6.1.99-android14-11-gabc123\n"
            if args == ("version",):
                return "Android Debug Bridge version 1.0.41\n"
            raise AssertionError(f"unexpected adb call: {args}")

        with mock.patch.object(main, "get_properties", return_value=main.parse_getprop(SAMPLE_PROPS_OUTPUT)) as getter:
            with mock.patch.object(main, "run_adb", side_effect=fake_adb):
                report = main.collect_report("ABC123")

        getter.assert_called_once_with("ABC123")
        self.assertEqual(report["adb"], "adb version 1.0.41")
        self.assertEqual(report["kernel"]["version"], "6.1.99")
        self.assertEqual(report["device"]["model"], "Pixel 9")
        self.assertIn(("version",), calls)
        # Without deep=True no partition or security commands are run.
        self.assertEqual(report["partitions"], {})
        self.assertEqual(report["security"], {})

    def test_deep_collect_is_still_read_only(self) -> None:
        calls: list[tuple[str, ...]] = []

        def fake_adb(*args: str, timeout: int = 15) -> str:
            calls.append(args)
            if args == ("-s", "ABC123", "shell", "uname", "-r"):
                return "6.1.99-android14-11-gabc123\n"
            if args == ("version",):
                return "Android Debug Bridge version 1.0.41\n"
            if args == ("-s", "ABC123", "shell", "ls", "-l", "/dev/block/by-name/"):
                return SAMPLE_BY_NAME_LISTING
            if args == ("-s", "ABC123", "shell", "getenforce"):
                return "Enforcing\n"
            if args == ("-s", "ABC123", "shell", "cat", "/proc/partitions"):
                return SAMPLE_PROC_PARTITIONS
            raise AssertionError(f"unexpected adb call: {args}")

        props = main.parse_getprop(
            SAMPLE_PROPS_OUTPUT
            + "[ro.boot.verifiedbootstate]: [green]\n"
            + "[ro.boot.flash.locked]: [1]\n"
            + "[ro.boot.avb_version]: [1.3]\n"
        )
        with mock.patch.object(main, "get_properties", return_value=props):
            with mock.patch.object(main, "run_adb", side_effect=fake_adb):
                report = main.collect_report("ABC123", deep=True)

        partition_names = report["partitions"]["entries"]
        self.assertIn("boot_a", partition_names)
        self.assertEqual(report["partitions"]["ab_slots"], ["a", "b"])
        self.assertEqual(report["security"]["selinux"], "Enforcing")
        self.assertEqual(report["security"]["verified_boot_state"], "green")
        # Every command issued is an ADB read: getprop, uname, version, ls, getenforce.
        allowed = {
            ("version",),
            ("-s", "ABC123", "shell", "uname", "-r"),
            ("-s", "ABC123", "shell", "ls", "-l", "/dev/block/by-name/"),
            ("-s", "ABC123", "shell", "getenforce"),
            ("-s", "ABC123", "shell", "cat", "/proc/partitions"),
        }
        self.assertTrue(set(calls) <= allowed, calls)
        self.assertEqual(report["partitions"]["sizes"]["boot_a"], 98304 * 1024)


SAMPLE_BY_NAME_LISTING = """total 0
lrwxrwxrwx 1 root root 21 2026-01-01 00:00 boot_a -> /dev/block/sda12
lrwxrwxrwx 1 root root 21 2026-01-01 00:00 boot_b -> /dev/block/sda13
lrwxrwxrwx 1 root root 21 2026-01-01 00:00 init_boot_a -> /dev/block/sda14
lrwxrwxrwx 1 root root 21 2026-01-01 00:00 init_boot_b -> /dev/block/sda15
lrwxrwxrwx 1 root root 21 2026-01-01 00:00 vbmeta_a -> /dev/block/sda16
lrwxrwxrwx 1 root root 21 2026-01-01 00:00 vbmeta_b -> /dev/block/sda17
lrwxrwxrwx 1 root root 21 2026-01-01 00:00 super -> /dev/block/sda18
lrwxrwxrwx 1 root root 21 2026-01-01 00:00 userdata -> /dev/block/sda19
"""


SAMPLE_PROC_PARTITIONS = """major minor  #blocks  name

   8        0  117220824 sda
   8        1       8192 sda1
   8       12      98304 sda12
   8       13      98304 sda13
   8       14      65536 sda14
   8       15      65536 sda15
   8       16       8192 sda16
   8       17       8192 sda17
   8       18    4194304 sda18
   8       19  104857600 sda19
"""


class PartitionDiscoveryTests(unittest.TestCase):
    def test_parses_ls_listing(self) -> None:
        links = main.parse_by_name_listing(SAMPLE_BY_NAME_LISTING)
        self.assertEqual(links["boot_a"], "/dev/block/sda12")
        self.assertEqual(links["super"], "/dev/block/sda18")
        self.assertEqual(len(links), 8)

    def test_parses_proc_partitions_sizes(self) -> None:
        table = main.parse_proc_partitions(SAMPLE_PROC_PARTITIONS)
        self.assertEqual(table["sda12"]["blocks"], 98304)
        self.assertEqual(table["sda12"]["bytes"], 98304 * 1024)
        self.assertEqual(table["sda18"]["major"], 8)
        self.assertNotIn("#blocks", table)

    def test_sizes_attach_to_partition_entries(self) -> None:
        links = main.parse_by_name_listing(SAMPLE_BY_NAME_LISTING)
        table = main.parse_proc_partitions(SAMPLE_PROC_PARTITIONS)
        result = main.classify_partitions(links, table)
        self.assertEqual(result["sizes"]["boot_a"], 98304 * 1024)
        self.assertEqual(result["sizes"]["boot_b"], 98304 * 1024)
        # boot_a + boot_b + init_boot_a + init_boot_b + vbmeta_a + vbmeta_b + super
        expected = (98304 * 2 + 65536 * 2 + 8192 * 2 + 4194304) * 1024
        self.assertEqual(result["boot_related_bytes"], expected)

    def test_missing_size_info_is_simply_absent(self) -> None:
        result = main.classify_partitions({"boot": "/dev/block/sda99"})
        self.assertEqual(result["sizes"], {})
        self.assertEqual(result["boot_related_bytes"], 0)

    def test_human_bytes(self) -> None:
        self.assertEqual(main.human_bytes(512), "512 B")
        self.assertEqual(main.human_bytes(1024), "1.0 KiB")
        self.assertEqual(main.human_bytes(96 * 1024 * 1024), "96.0 MiB")
        self.assertEqual(main.human_bytes(0), "0 B")

    def test_ignores_non_symlink_noise(self) -> None:
        output = "total 0\nnot a link\nlrwxrwxrwx 1 root root 1 x boot_a -> /dev/block/sda1\n"
        self.assertEqual(main.parse_by_name_listing(output), {"boot_a": "/dev/block/sda1"})

    def test_classifies_ab_and_boot_related(self) -> None:
        links = main.parse_by_name_listing(SAMPLE_BY_NAME_LISTING)
        result = main.classify_partitions(links)
        self.assertEqual(result["ab_slots"], ["a", "b"])
        self.assertEqual(result["count"], 8)
        for base in ("boot", "init_boot", "vbmeta", "super"):
            self.assertIn(base, result["boot_related"])
        self.assertIn("userdata", result["other"])
        self.assertNotIn("userdata", result["boot_related"])

    def test_a_only_device_has_no_slots(self) -> None:
        result = main.classify_partitions({"boot": "/dev/block/mmcblk0p20", "recovery": "/dev/block/mmcblk0p21"})
        self.assertEqual(result["ab_slots"], [])
        self.assertEqual(result["boot_related"], ["boot", "recovery"])

    def test_empty_listing_is_safe(self) -> None:
        result = main.classify_partitions({})
        self.assertEqual(result["count"], 0)
        self.assertEqual(result["boot_related"], [])
        self.assertEqual(result["entries"], {})


class DeviceIntelligenceTests(unittest.TestCase):
    def test_maps_documented_properties(self) -> None:
        props = main.parse_getprop(
            "[ro.build.characteristics]: [default]\n"
            "[ro.treble.enabled]: [true]\n"
            "[ro.boot.dynamic_partitions]: [true]\n"
            "[ro.virtual_ab.enabled]: [true]\n"
            "[ro.boot.slot_suffix]: [_b]\n"
            "[ro.product.first_api_level]: [34]\n"
            "[ro.build.type]: [user]\n"
            "[ro.build.tags]: [release-keys]\n"
        )
        info = main.build_intelligence(props)
        self.assertEqual(info["device_class"], "default")
        self.assertEqual(info["treble"], "true")
        self.assertEqual(info["dynamic_partitions"], "true")
        self.assertEqual(info["virtual_ab"], "true")
        self.assertEqual(info["current_slot"], "_b")
        self.assertEqual(info["first_api_level"], "34")
        self.assertEqual(info["build_tags"], "release-keys")

    def test_missing_properties_stay_empty(self) -> None:
        info = main.build_intelligence({})
        self.assertEqual(info["device_class"], "")
        self.assertEqual(info["dynamic_partitions"], "")
        self.assertEqual(info["current_slot"], "")

    def test_report_includes_intelligence_section(self) -> None:
        report = main.build_report(
            "X", {"ro.boot.dynamic_partitions": "true"}, ""
        )
        self.assertEqual(report["intelligence"]["dynamic_partitions"], "true")
        text = main.human_summary(report)
        self.assertIn("סוג מכשיר:", text)
        self.assertIn("דינמיות/VAB:", text)


class SecurityPostureTests(unittest.TestCase):
    def test_maps_documented_properties(self) -> None:
        props = main.parse_getprop(
            "[ro.boot.verifiedbootstate]: [orange]\n"
            "[ro.boot.flash.locked]: [0]\n"
            "[ro.boot.avb_version]: [1.3]\n"
            "[ro.debuggable]: [0]\n"
            "[ro.secure]: [1]\n"
        )
        posture = main.build_security_posture(props, "Permissive")
        self.assertEqual(posture["selinux"], "Permissive")
        self.assertEqual(posture["verified_boot_state"], "orange")
        self.assertEqual(posture["bootloader_locked"], "0")
        self.assertEqual(posture["avb_version"], "1.3")
        self.assertEqual(posture["secure"], "1")

    def test_unknown_values_stay_empty_not_guessed(self) -> None:
        posture = main.build_security_posture({}, "")
        self.assertEqual(posture["selinux"], "unknown")
        self.assertEqual(posture["verified_boot_state"], "")
        self.assertEqual(posture["bootloader_locked"], "")


class HumanSummaryTests(unittest.TestCase):
    def test_includes_core_fields(self) -> None:
        text = main.human_summary(sample_report())
        self.assertIn("Pixel 9", text)
        self.assertIn("6.1.99", text)

    def test_missing_values_are_reported_as_unknown(self) -> None:
        text = main.human_summary(main.build_report("X", {}, ""))
        self.assertIn("לא ידוע", text)
        self.assertNotIn("unknown", text)
        self.assertNotIn("מחיצות:", text)

    def test_includes_partitions_when_present(self) -> None:
        report = main.build_report(
            "X",
            main.parse_getprop(SAMPLE_PROPS_OUTPUT),
            "6.1.99",
            partitions=main.classify_partitions(main.parse_by_name_listing(SAMPLE_BY_NAME_LISTING)),
            security=main.build_security_posture({}, "Enforcing"),
        )
        text = main.human_summary(report)
        self.assertIn("מחיצות:", text)
        self.assertIn("מחיצות boot:", text)
        self.assertIn("SELinux:", text)
        self.assertIn("אתחול מאומת:", text)
        self.assertNotIn("unknown", text)

    def test_raw_unknown_security_is_localized_for_display(self) -> None:
        posture = main.build_security_posture({}, "")
        self.assertEqual(posture["selinux"], "unknown")
        report = main.build_report("X", {}, "", security=posture)
        self.assertIn("SELinux: לא ידוע", main.human_summary(report))
        self.assertNotIn("unknown", main.human_summary(report))


class DesktopUiLocalizationTests(unittest.TestCase):
    def test_gui_is_hebrew_and_rtl(self) -> None:
        source = (Path(__file__).resolve().parents[1] / "main.py").read_text(encoding="utf-8")
        self.assertIn("Qt.LayoutDirection.RightToLeft", source)
        for label in (
            "זיהוי מכשירים",
            "בדיקת המכשיר הנבחר",
            "ייצוא דוח JSON",
            "פתיחה ב-Finder",
            "העתקת קישור ל-Finder",
            "סריקה עמוקה",
            "מאפיין",
            "ערך",
        ):
            with self.subTest(label=label):
                self.assertIn(label, source)
        for old_english in (
            "Detect devices",
            "Inspect selected device",
            "Export JSON report",
            "Open in Finder",
            "Copy Finder link",
            "Deep scan (partitions + security, read-only)",
        ):
            with self.subTest(label=old_english):
                self.assertNotIn(old_english, source)


class WriteReportTests(unittest.TestCase):
    def test_writes_utf8_json(self) -> None:
        report = sample_report()
        report["note"] = "בדיקה"
        with tempfile.TemporaryDirectory() as tmp:
            destination = Path(tmp) / "nested" / "report.json"
            main.write_report(report, destination)
            loaded = json.loads(destination.read_text(encoding="utf-8"))
        self.assertEqual(loaded["note"], "בדיקה")
        self.assertEqual(loaded["device"]["model"], "Pixel 9")


if __name__ == "__main__":
    unittest.main()
