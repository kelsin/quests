"""Timing logs: `Quests: time <label> <ms>ms` in the PyUI log.

Logged as warnings: PyUI runs at WARNING on device, so INFO lines never reach the file.
"""

import time
from contextlib import contextmanager

from utils.logger import PyUiLogger


@contextmanager
def timed(label):
    start = time.monotonic()
    try:
        yield
    finally:
        PyUiLogger.get_logger().warning(f"Quests: time {label} {(time.monotonic() - start) * 1000:.0f}ms")
