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
