#!/usr/bin/env bash
# Pushes a small fake ES-DE setup to an emulator or test device for trying the app without ES-DE:
#
#   android/scripts/fake-esde.sh        # set ANDROID_SERIAL to pick the device when several are connected
#
# Writes /storage/emulated/0/ES-DE/{settings/es_settings.xml,gamelists,downloaded_media} and
# /storage/emulated/0/ROMs (a few empty "ROMs" for gba, snes and genesis). It overwrites es_settings.xml, so never
# run it against a device with a real ES-DE setup.
set -euo pipefail

root="$(cd "$(dirname "$0")/../.." && pwd)"
storage=/storage/emulated/0

tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT

esde="$tmp/ES-DE"
mkdir -p "$esde/settings" "$tmp/ROMs"
cat > "$esde/settings/es_settings.xml" <<XML
<?xml version="1.0"?>
<string name="ROMDirectory" value="$storage/ROMs" />
<string name="MediaDirectory" value="" />
<bool name="CustomEventScripts" value="true" />
XML

# system, ROM file, gamelist title
games=(
  "gba|Advance Quest (USA).gba|Advance Quest"
  "gba|Pocket Racer (Europe).gba|Pocket Racer"
  "gba|Tiny Tactics (Japan).gba|Tiny Tactics"
  "snes|Super Sample World (USA).sfc|Super Sample World"
  "snes|Mode Seven Kart (USA).sfc|Mode Seven Kart"
  "snes|Chrono Example (USA).sfc|Chrono Example"
  "genesis|Blast Processing (USA).md|Blast Processing"
  "genesis|Sonic Sample (USA).md|Sonic Sample"
  "genesis|Streets of Example (USA).md|Streets of Example"
)
for entry in "${games[@]}"; do
  IFS='|' read -r system file title <<<"$entry"
  mkdir -p "$tmp/ROMs/$system" "$esde/gamelists/$system" "$esde/downloaded_media/$system/miximages"
  printf 'fake\n' > "$tmp/ROMs/$system/$file"
  printf '  <game><path>./%s</path><name>%s</name></game>\n' "$file" "$title" >> "$esde/gamelists/$system/body"
  # Any PNG will do as scraped art.
  cp "$root/App/Quests/quests.png" "$esde/downloaded_media/$system/miximages/${file%.*}.png"
done
for dir in "$esde"/gamelists/*/; do
  { echo '<?xml version="1.0"?>'; echo '<gameList>'; cat "$dir/body"; echo '</gameList>'; } > "$dir/gamelist.xml"
  rm "$dir/body"
done

adb push "$esde" "$tmp/ROMs" "$storage/"
echo "Pushed a fake ES-DE folder and ROMs to $storage"
