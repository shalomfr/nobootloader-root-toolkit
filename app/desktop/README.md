# Desktop companion (Python)

The desktop app is the main control center. It uses Python 3.11+ and PySide6 for
the UI, and it only performs read-only ADB inspection.

## What it does

- Lists authorized devices from `adb devices -l` and lets you pick one.
- Reads all system properties in a single `adb shell getprop` round-trip.
- Reads the kernel with `adb shell uname -r` and parses version/branch/KMI.
- Normalizes manufacturer and chipset to the Finder's documented values.
- Shows the report in a table and exports versioned JSON.
- Opens or copies a Finder deep link for the selected device.

## Run

```bash
cd app/desktop
python -m venv .venv
# Windows: .venv\Scripts\activate
# Linux/macOS: source .venv/bin/activate
pip install -r requirements.txt
python main.py
```

ADB must be installed and available on PATH. No device changes are performed.

## CLI

```bash
python main.py --cli                     # JSON to stdout
python main.py --cli --export report.json
python main.py --cli --finder            # Finder URL only
python main.py --cli --open-finder       # open the Finder in a browser
python main.py --cli --serial ABC123
```

The CLI path does not import PySide6, so it works on servers and in CI.

## Tests

```bash
python -m unittest discover -s app/desktop/tests -v
```

The tests cover property parsing, kernel parsing, manufacturer/chipset
normalization, report construction, Finder URLs, and file export. They never
call ADB and never need a device.

## Safety

- Read-only: no `push`, `pull` of protected partitions, `dd`, `flash`, `reboot`,
  or shell command that changes state.
- Unknown values stay empty; the app never invents a model, chipset, or kernel.
- The Finder link is a diagnostic aid, not an authorization to run an exploit.
