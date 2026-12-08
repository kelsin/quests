"""Timing logs: `Quests: time <label> <ms>ms` in the PyUI log."""

import time
from contextlib import contextmanager

from utils.logger import PyUiLogger


@contextmanager
def timed(label):
    start = time.monotonic()
    try:
        yield
    finally:
        PyUiLogger.get_logger().info(f"Quests: time {label} {(time.monotonic() - start) * 1000:.0f}ms")
