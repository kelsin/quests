"""The device's name, from spruce's hostname script. Stdlib only."""

import subprocess

TIMEOUT_S = 3


def device_name(card_name: str, script: str = "/mnt/SDCARD/App/PyUI/get-hostname.sh") -> str:
    try:
        out = subprocess.run(["sh", script], capture_output=True, text=True, timeout=TIMEOUT_S).stdout
        for line in out.splitlines():
            if line.strip():
                return line.strip().lower()
    except Exception:
        pass
    return card_name.strip().lower()
