# Desktop companion (Python)

The desktop app is the main control center. It will use Python 3.11+ and PySide6 for the UI.

## First milestone

- Detect connected devices with ADB.
- Collect read-only device properties.
- Export a diagnostic JSON report.
- Show clear status and errors.

## Run

```bash
python -m venv .venv
# Windows: .venv\\Scripts\\activate
# Linux/macOS: source .venv/bin/activate
pip install -r requirements.txt
python main.py
```

ADB must be installed and available on PATH. No device changes are performed by this initial scaffold.
