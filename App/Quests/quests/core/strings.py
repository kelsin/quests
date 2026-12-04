"""Translated UI strings with per-key English fallback. Stdlib only."""

import json
import os
import string

ENGLISH = "English"


def _fields(text: str) -> "frozenset | None":
    try:
        parsed = list(string.Formatter().parse(text))
    except ValueError:
        return None
    if any("{" in (spec or "") for _, _, spec, _ in parsed):
        return None
    return frozenset(f for _, f, _, _ in parsed if f is not None)


def _read(lang_dir: str, name: str) -> dict:
    if "/" in name or "\\" in name or ".." in name or os.path.isabs(name):
        return {}
    try:
        with open(os.path.join(lang_dir, name + ".json"), encoding="utf-8") as f:
            data = json.load(f)
    except (OSError, ValueError):
        return {}
    if not isinstance(data, dict):
        return {}
    return {k: v for k, v in data.items() if isinstance(k, str) and isinstance(v, str)}


class Strings:
    DEFAULT_DIR = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "res", "lang")

    def __init__(self, english: dict, translated: "dict | None" = None):
        self._english = english
        self._translated = {}
        for key, value in (translated or {}).items():
            base = english.get(key)
            fields = _fields(value)
            if base is not None and fields is not None and fields == _fields(base):
                self._translated[key] = value

    @classmethod
    def load(cls, lang_dir: str, language: "str | None") -> "Strings":
        english = _read(lang_dir, ENGLISH)
        translated = _read(lang_dir, language) if language and language != ENGLISH else {}
        return cls(english, translated)

    @classmethod
    def english(cls, lang_dir: str) -> "Strings":
        return cls.load(lang_dir, None)

    def get(self, key: str, **kw) -> str:
        text = self._translated.get(key)
        if text is not None:
            try:
                return text.format(**kw)
            except (KeyError, IndexError, ValueError):
                pass
        text = self._english.get(key)
        if text is None:
            return key
        return text.format(**kw)
