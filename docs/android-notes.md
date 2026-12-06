# Android notes

Android counterpart of `docs/spruce-notes.md`: how ES-DE and Android usage stats behave on a device,
measured with the Phase 0 probe (see "Phase 0" in `docs/superpowers/specs/2026-12-04-android-app-design.md`).

## Phase 0 procedure

Run on the Retroid Pocket Duo. Everything is operable with the D-pad (arrows move focus, centre
presses).

1. Install the debug APK: the `quests-android-debug` artifact from CI, or `./gradlew assembleDebug`
   in `android/` (`android/app/build/outputs/apk/debug/`). Each CI debug APK is signed with that runner's own
   debug key, so installing a newer artifact over an older one needs an uninstall first (losing the
   permissions and markers): use one build for the whole run.
2. Open Quests. The first run shows Setup. On the **All files access** row press **Grant** and allow it,
   go back; on **Usage access** press **Grant**, allow Quests, go back. Both rows should read `Granted`.
3. On **Install ES-DE scripts** press **Grant**. This writes only `scripts/game-start/quests.sh`,
   `scripts/startup/quests.sh` and the `quests/` folder inside `/storage/emulated/0/ES-DE`. If your ES-DE folder
   is elsewhere, Setup can't install there: open **Diagnostics** (bottom of Setup), set the ES-DE folder field
   and press **Install scripts** instead (Setup then stays open; that's fine for this run).
4. In ES-DE, open *Other settings* and turn on *Enable custom event scripts*. Back in Quests the last Setup
   row should read `Granted` (it reads `settings/es_settings.xml`).
5. Make a copy of any ROM named `Test Game (USA) & Friends' Edition.<ext>` (keep the real extension), then restart ES-DE (or rescan) so it is listed.
6. The probe is the **Diagnostics** screen: from Setup, press **Diagnostics** at the bottom; once Setup is done
   (press **Done**) Quests opens the quest board instead, where **Select** or the **Diagnostics** item below the
   last quest (D-pad down, then A) opens it. B goes back. Check that "ES-DE app found" reads `yes` (this confirms
   the package name `org.es_de.frontend`). For each scenario 1 to 7: open Quests, open Diagnostics, press
   **Start scenario N**, then do the scenario.
7. Press **Export report**. It writes `/storage/emulated/0/Download/quests-probe-<time>.json` (the
   last 24 hours of usage events, the raw `activity.tsv`, and your scenario markers), then clears the
   markers. Send that file.

If usage access is not granted the report still exports, without usage events.

## Findings

(Filled in from the Phase 0 report.)
