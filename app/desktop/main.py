"""Root Toolkit desktop prototype.

This first version performs read-only ADB inspection only.
It does not unlock, root, flash, or modify connected devices.
"""
from __future__ import annotations

import json
import shutil
import subprocess
import sys
from datetime import datetime, timezone
from pathlib import Path

from PySide6.QtWidgets import (
    QApplication, QFileDialog, QLabel, QMainWindow, QMessageBox,
    QPushButton, QTableWidget, QTableWidgetItem, QVBoxLayout, QWidget,
)


def adb_path() -> str | None:
    return shutil.which("adb")


def run_adb(*args: str, timeout: int = 12) -> str:
    binary = adb_path()
    if not binary:
        raise RuntimeError("ADB was not found. Install Android Platform Tools and add adb to PATH.")
    result = subprocess.run(
        [binary, *args], capture_output=True, text=True,
        encoding="utf-8", errors="replace", timeout=timeout, check=False,
    )
    if result.returncode != 0:
        detail = result.stderr.strip() or result.stdout.strip() or f"adb exited with {result.returncode}"
        raise RuntimeError(detail)
    return result.stdout.strip()


def connected_devices() -> list[str]:
    output = run_adb("devices")
    return [
        line.split()[0]
        for line in output.splitlines()[1:]
        if line.strip() and len(line.split()) >= 2 and line.split()[1] == "device"
    ]


def collect_properties(serial: str) -> dict[str, str]:
    keys = {
        "manufacturer": "ro.product.manufacturer",
        "model": "ro.product.model",
        "device": "ro.product.device",
        "android_release": "ro.build.version.release",
        "sdk": "ro.build.version.sdk",
        "build_fingerprint": "ro.build.fingerprint",
        "abi": "ro.product.cpu.abi",
        "kernel": "os.version",
    }
    report: dict[str, str] = {"serial": serial}
    for label, prop in keys.items():
        report[label] = run_adb("-s", serial, "shell", "getprop", prop)
    report["collected_at"] = datetime.now(timezone.utc).isoformat()
    return report


class MainWindow(QMainWindow):
    def __init__(self) -> None:
        super().__init__()
        self.setWindowTitle("Root Toolkit — Device Inspector")
        self.resize(760, 480)

        self.status = QLabel("Ready. Connect an Android device with USB debugging enabled.")
        self.table = QTableWidget(0, 2)
        self.table.setHorizontalHeaderLabels(["Property", "Value"])
        self.table.horizontalHeader().setStretchLastSection(True)

        self.refresh_button = QPushButton("Detect devices")
        self.inspect_button = QPushButton("Inspect selected device")
        self.export_button = QPushButton("Export JSON report")
        self.inspect_button.setEnabled(False)
        self.export_button.setEnabled(False)

        self.devices: list[str] = []
        self.current_report: dict[str, str] | None = None

        layout = QVBoxLayout()
        layout.addWidget(self.status)
        layout.addWidget(self.refresh_button)
        layout.addWidget(self.table)
        layout.addWidget(self.inspect_button)
        layout.addWidget(self.export_button)

        root = QWidget()
        root.setLayout(layout)
        self.setCentralWidget(root)

        self.refresh_button.clicked.connect(self.refresh_devices)
        self.inspect_button.clicked.connect(self.inspect_selected)
        self.export_button.clicked.connect(self.export_report)
        self.refresh_devices()

    def refresh_devices(self) -> None:
        try:
            self.devices = connected_devices()
            self.table.setRowCount(0)
            for serial in self.devices:
                row = self.table.rowCount()
                self.table.insertRow(row)
                self.table.setItem(row, 0, QTableWidgetItem("Device"))
                self.table.setItem(row, 1, QTableWidgetItem(serial))
            self.status.setText(
                f"Found {len(self.devices)} authorized device(s)." if self.devices
                else "No authorized devices found. Check USB debugging and the ADB authorization prompt."
            )
            self.inspect_button.setEnabled(bool(self.devices))
        except Exception as exc:
            self.status.setText(str(exc))
            self.inspect_button.setEnabled(False)

    def inspect_selected(self) -> None:
        if not self.devices:
            return
        serial = self.devices[0]
        try:
            self.current_report = collect_properties(serial)
            self.table.setRowCount(0)
            for key, value in self.current_report.items():
                row = self.table.rowCount()
                self.table.insertRow(row)
                self.table.setItem(row, 0, QTableWidgetItem(key))
                self.table.setItem(row, 1, QTableWidgetItem(value or "(empty)"))
            self.status.setText(f"Read-only inspection complete: {serial}")
            self.export_button.setEnabled(True)
        except Exception as exc:
            QMessageBox.critical(self, "Inspection failed", str(exc))

    def export_report(self) -> None:
        if not self.current_report:
            return
        path, _ = QFileDialog.getSaveFileName(
            self, "Save diagnostic report", "device-report.json", "JSON files (*.json)"
        )
        if not path:
            return
        try:
            Path(path).write_text(
                json.dumps(self.current_report, indent=2, ensure_ascii=False),
                encoding="utf-8",
            )
            self.status.setText(f"Report saved: {path}")
        except OSError as exc:
            QMessageBox.critical(self, "Export failed", str(exc))


def main() -> int:
    app = QApplication(sys.argv)
    window = MainWindow()
    window.show()
    return app.exec()


if __name__ == "__main__":
    raise SystemExit(main())
