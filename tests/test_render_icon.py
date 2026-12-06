import subprocess
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
GOLD = (0xd7, 0xb4, 0x5f)


def render_android(out: Path):
    subprocess.run([sys.executable, str(ROOT / "scripts/render_icon.py"), "--android", str(out)], check=True, cwd=ROOT)


def test_render_android_sizes(tmp_path):
    render_android(tmp_path)
    for name, scale in DENSITIES.items():
        fg = Image.open(tmp_path / f"mipmap-{name}" / "ic_launcher_foreground.png")
        assert fg.mode == "RGBA" and fg.size == (int(108 * scale),) * 2
        legacy = Image.open(tmp_path / f"mipmap-{name}" / "ic_launcher.png")
        assert legacy.size == (int(48 * scale),) * 2

    fg = Image.open(tmp_path / "mipmap-xxxhdpi" / "ic_launcher_foreground.png")
    assert fg.size == (432, 432)
    for corner in ((0, 0), (431, 0), (0, 431), (431, 431)):
        assert fg.getpixel(corner)[3] == 0
    # The artwork stays inside the central 66 dp (264 px at xxxhdpi), in gold only.
    l, t, r, b = fg.getchannel("A").getbbox()
    assert l >= 84 and t >= 84 and r <= 348 and b <= 348
    assert {p[:3] for p in fg.getdata() if p[3] > 0} == {GOLD}

    legacy = Image.open(tmp_path / "mipmap-xxxhdpi" / "ic_launcher.png")
    assert legacy.getpixel((0, 0))[3] == 0  # rounded corners
    assert legacy.getpixel((12, 96)) == (0x1E, 0x1E, 0x1E, 255)

    xml = (tmp_path / "mipmap-anydpi" / "ic_launcher.xml").read_text()
    assert '<background android:drawable="@color/ic_launcher_background" />' in xml
    assert '<foreground android:drawable="@mipmap/ic_launcher_foreground" />' in xml
    colors = (tmp_path / "values" / "ic_launcher_background.xml").read_text()
    assert '<color name="ic_launcher_background">#1E1E1E</color>' in colors


def test_android_output_is_committed(tmp_path):
    render_android(tmp_path)
    res = ROOT / "android" / "app" / "src" / "main" / "res"
    files = sorted(p for p in tmp_path.rglob("*") if p.is_file())
    assert len(files) == 12
    for f in files:
        committed = res / f.relative_to(tmp_path)
        if f.suffix == ".png":
            new, old = Image.open(f), Image.open(committed)
            assert (new.size, new.mode, new.tobytes()) == (old.size, old.mode, old.tobytes()), f
        else:
            assert f.read_text() == committed.read_text(), f
