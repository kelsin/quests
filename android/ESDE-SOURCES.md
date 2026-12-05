# ES-DE system table

`app/src/main/assets/esde-systems.json` is generated from ES-DE's Android system list.

- Repository: https://gitlab.com/es-de/emulationstation-de
- File: `resources/systems/android/es_systems.xml`
- Commit: `617fb5b0d3709b6eda67cfd6698bc4e2031092ce`
- License: MIT (Copyright Northwestern Software AB, Leon Styhre, Alec Lofquist); only
  system names, folder names and extensions are used.

Regenerate (from a checkout of the repo at the commit above):

```sh
uv run python scripts/gen_esde_systems.py <es-de>/resources/systems/android/es_systems.xml \
  --source https://gitlab.com/es-de/emulationstation-de@<commit>
```

# System logos

`app/src/main/assets/logos/` holds ES-DE's Linear theme system logos (white SVGs), one per system in the table above.

- Repository: https://gitlab.com/es-de/emulationstation-de
- Path: `themes/linear-es-de/system/logos` (the theme is vendored in the ES-DE repo)
- Commit: `617fb5b0d3709b6eda67cfd6698bc4e2031092ce`
- License: MIT (Copyright Northwestern Software AB, Leon Styhre, Weestuarty); CREDITS.md only credits the
  theme's ESonline base and its carousel icons, so no logo is excluded.

Regenerate (from a checkout of the repo at the commit above; `--check` verifies the committed copy):

```sh
uv run python scripts/import_system_logos.py <es-de> [--check]
```
