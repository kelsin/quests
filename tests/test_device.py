from quests import device


def _script(tmp_path, body):
    p = tmp_path / "host.sh"
    p.write_text(body)
    return str(p)


def test_first_line_used(tmp_path):
    assert device.device_name("X", _script(tmp_path, "echo; echo Brick\necho other\n")) == "brick"


def test_missing_script_falls_back_to_name(tmp_path):
    assert device.device_name("My Card", str(tmp_path / "none.sh")) == "my card"


def test_empty_output_falls_back(tmp_path):
    assert device.device_name("Card", _script(tmp_path, "true\n")) == "card"


def test_hang_times_out(tmp_path, monkeypatch):
    monkeypatch.setattr(device, "TIMEOUT_S", 0.2)
    assert device.device_name("Card", _script(tmp_path, "sleep 10\n")) == "card"


def test_nothing_available_is_empty(tmp_path):
    assert device.device_name("", str(tmp_path / "none.sh")) == ""


def test_script_line_is_lowercased(tmp_path):
    assert device.device_name("X", _script(tmp_path, "echo Brick-Pro\n")) == "brick-pro"
