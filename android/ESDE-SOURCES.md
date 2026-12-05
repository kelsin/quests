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
