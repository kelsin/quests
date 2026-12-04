import json
import subprocess
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent


def test_config():
    cfg = json.load(open(ROOT / "App/Quests/config.json"))
    assert cfg == {"label": "Quests", "icon": "quests.png", "pyuiEntry": "quests.app:run",
                   "description": "Quests from your play history", "hideInSimpleMode": False}


def test_icon_format():
    im = Image.open(ROOT / "App/Quests/quests.png")
    assert im.size == (70, 70) and im.mode == "RGBA"
    assert im.getpixel((0, 0))[3] == 0
    data = im.tobytes()
    px = [tuple(data[i:i + 4]) for i in range(0, len(data), 4)]
    opaque = {p[:3] for p in px if p[3] == 255}
    assert opaque == {(0xd7, 0xb4, 0x5f)}
    assert {p[:3] for p in px if p[3] > 0} == {(0xd7, 0xb4, 0x5f)}
    l, t, r, b = im.getchannel("A").getbbox()
    assert r - l <= 58 and b - t <= 58


def test_icon_is_reproducible(tmp_path):
    subprocess.run([sys.executable, str(ROOT / "scripts/render_icon.py"), str(tmp_path / "i.png")], check=True, cwd=ROOT)
    new = Image.open(tmp_path / "i.png")
    old = Image.open(ROOT / "App/Quests/quests.png")
    assert new.size == old.size and new.mode == old.mode
    assert new.tobytes() == old.tobytes()
