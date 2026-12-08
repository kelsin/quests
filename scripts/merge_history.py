"""Merge Quests history files from many devices into one deduped JSONL.

Usage: uv run python scripts/merge_history.py OUT.jsonl IN1.jsonl IN2.jsonl ...

Rules (docs/history-export.md): v2 lines (with `id`) dedupe by `id`; v1 lines
(no `id`) dedupe by (assigned_at, completed_at, type, game, system). Blank and
corrupt lines are skipped. Output is sorted by completed_at, oldest first.
"""
import json
import sys


def key(rec: dict):
    if rec.get("id"):
        return ("id", rec["id"])
    return ("v1", rec.get("assigned_at"), rec.get("completed_at"),
            rec.get("type"), rec.get("game"), rec.get("system"))


def merge(paths: "list[str]") -> "list[dict]":
    seen, out = set(), []
    for path in paths:
        with open(path, encoding="utf-8", errors="replace") as f:
            for line in f:
                try:
                    rec = json.loads(line)
                except ValueError:
                    continue
                if not isinstance(rec, dict) or not isinstance(rec.get("completed_at"), int):
                    continue
                k = key(rec)
                if k not in seen:
                    seen.add(k)
                    out.append(rec)
    return sorted(out, key=lambda r: r["completed_at"])


if __name__ == "__main__":
    if len(sys.argv) < 3:
        sys.exit(__doc__)
    merged = merge(sys.argv[2:])
    with open(sys.argv[1], "w", encoding="utf-8") as f:
        for rec in merged:
            f.write(json.dumps(rec, separators=(",", ":")) + "\n")
    print(f"{len(merged)} records -> {sys.argv[1]}")
