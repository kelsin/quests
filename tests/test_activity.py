import json

from quests.core.activity import Interval, read_intervals

A = "Roms/SFC/a.sfc"


def write(tmp_path, *lines):
    p = tmp_path / "activity.jsonl"
    out = b""
    for line in lines:
        if isinstance(line, dict):
            line = json.dumps(line)
        if isinstance(line, str):
            line = line.encode()
        out += line + b"\n"
    p.write_bytes(out)
    return p


def ev(ts, event, app=A):
    return {"ts": ts, "event": event, "app": app, "pid": 1}


def test_missing_file_returns_empty(tmp_path):
    assert read_intervals(tmp_path / "nope.jsonl") == []


def test_pairs_start_stop(tmp_path):
    p = write(tmp_path, ev(100, "START"), ev(160, "STOP"))
    assert read_intervals(p) == [Interval(A, 100, 160)]


def test_unmatched_start_dropped_later_session_kept(tmp_path):
    p = write(tmp_path, ev(100, "START"), ev(200, "START"), ev(260, "STOP"))
    assert read_intervals(p) == [Interval(A, 200, 260)]


def test_stop_without_start_ignored(tmp_path):
    p = write(tmp_path, ev(50, "STOP"), ev(100, "START"), ev(130, "STOP"))
    assert read_intervals(p) == [Interval(A, 100, 130)]


def test_sleep_wake_gives_two_intervals(tmp_path):
    p = write(
        tmp_path, ev(100, "START"), ev(150, "STOP"), ev(400, "START"), ev(460, "STOP")
    )
    assert read_intervals(p) == [Interval(A, 100, 150), Interval(A, 400, 460)]


def test_bad_lines_skipped(tmp_path):
    p = write(
        tmp_path,
        "",
        "not json",
        "[1]",
        '{"ts":"x","event":"START","app":"a"}',
        b"\xff\xfe",
        ev(10, "START"),
        ev(20, "STOP"),
        '{"ts":30,"ev',
    )
    assert read_intervals(p) == [Interval(A, 10, 20)]


def test_out_of_order_lines_sorted_by_ts(tmp_path):
    p = write(tmp_path, ev(160, "STOP"), ev(100, "START"))
    assert read_intervals(p) == [Interval(A, 100, 160)]


def test_zero_length_interval_dropped(tmp_path):
    p = write(tmp_path, ev(100, "START"), ev(100, "STOP"))
    assert read_intervals(p) == []


def test_apps_interleaved(tmp_path):
    g = "Roms/GBA/g.gba"
    p = write(
        tmp_path,
        ev(0, "START", "PyUI"),
        ev(10, "START", g),
        ev(70, "STOP", g),
        ev(80, "STOP", "PyUI"),
    )
    assert sorted(read_intervals(p)) == sorted(
        [Interval("PyUI", 0, 80), Interval(g, 10, 70)]
    )


def test_unreadable_path_returns_empty(tmp_path):
    assert read_intervals(tmp_path) == []  # a directory: IsADirectoryError
    p = write(tmp_path, ev(100, "START"), ev(160, "STOP"))
    p.chmod(0)
    try:
        assert read_intervals(p) == []
    finally:
        p.chmod(0o644)
