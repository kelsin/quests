"""Generate the ES-DE system table from ES-DE's Android es_systems.xml.

Usage: gen_esde_systems.py <es_systems.xml> [--out PATH] [--source URL@COMMIT]
"""

import argparse
import json
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DEFAULT_OUT = ROOT / "android" / "app" / "src" / "main" / "assets" / "esde-systems.json"
REPO_URL = "https://gitlab.com/es-de/emulationstation-de"


def parse(xml_text: str, source: str = REPO_URL) -> dict:
    systems = {}
    for system in ET.fromstring(xml_text).iter("system"):
        folder = system.findtext("path", "").strip().rsplit("/", 1)[-1]
        extensions = list(
            dict.fromkeys(e.lower() for e in system.findtext("extension", "").split())
        )
        systems[folder] = {
            "name": system.findtext("name", "").strip(),
            "fullname": system.findtext("fullname", "").strip(),
            "extensions": extensions,
        }
    return {"source": source, "systems": systems}


def render(table: dict) -> str:
    return json.dumps(table, indent=2, sort_keys=True) + "\n"


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("xml", type=Path)
    ap.add_argument("--out", type=Path, default=DEFAULT_OUT)
    ap.add_argument("--source", default=REPO_URL, help="repo URL@commit recorded in the output")
    args = ap.parse_args()
    table = parse(args.xml.read_text(encoding="utf-8"), args.source)
    args.out.parent.mkdir(parents=True, exist_ok=True)
    args.out.write_text(render(table), encoding="utf-8")


if __name__ == "__main__":
    main()
