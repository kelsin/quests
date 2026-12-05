# Quests for Android

Android port of the Quests app.

## Signing

Release APKs are signed in CI with a key held in four Actions secrets: `ANDROID_KEYSTORE_BASE64`,
`ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and `ANDROID_KEY_PASSWORD`. Create the key and the secrets once, on
your Mac, signed in to `op` and `gh`:

```bash
android/scripts/setup-signing.sh       # writes ~/Documents/quests-android-release.jks
```

The script finds Homebrew's `openjdk@17` itself, then:

- creates a 1Password Password item "Android Quest Keystore and Password" whose generated password is the store and key
  password. Its "Release signing" section holds the keystore file, the key alias (`quests-android`), the keystore type,
  the certificate SHA-256 and the GitHub repo and secret names;
- generates the keystore outside the repo and sets the four secrets in `kelsin/quests` (override with `REPO`; the vault
  defaults to `Private`, override with `OP_VAULT`);
- checks that the file attached in 1Password is byte-identical to the keystore.

No password appears on a command line or in the output. Keep that keystore: Android won't install an update signed with
a different key over an existing install.

To build a signed release locally, export the same four values (with `ANDROID_KEYSTORE_FILE` as the keystore's path
instead of base64) and run `./gradlew assembleRelease` in `android/`.

## Releases

Releases are made by [release-please](https://github.com/googleapis/release-please), as a second package next to the
spruce app:

- Use [Conventional Commits](https://www.conventionalcommits.org) for commits and PR titles. A commit that touches
  `android/` counts toward the Android release; one that only touches `android/` (or the Android-only workflow and
  notes) is left out of the spruce app's.
- Each push to `main` updates the one combined release PR (`chore: release main`) covering both packages. Merging it tags `android-v<version>`, creates the GitHub release and
  attaches the signed `quests-android-v<version>.apk`.
- Run `scripts/setup-signing.sh` before merging the first Android release PR, otherwise `release-apk` fails on missing
  secrets (re-run the job after setting them).
- Never edit `android/version.txt` or the manifest by hand. Gradle reads `versionName` from `version.txt`, and
  `versionCode` is computed from it (`1.2.3` gives `1002003`).

## Generated files and scripts

- `scripts/gen_android_strings.py`: string resources and `QuestStrings.kt` from `App/Quests/quests/res/lang` and `android/lang` (`--check` in CI).
- `scripts/gen_esde_systems.py`: the ES-DE system table asset, from ES-DE's Android `es_systems.xml`.
- `scripts/import_system_logos.py`: system logos in the assets, from an ES-DE checkout.
- `scripts/render_icon.py --android android/app/src/main/res`: the launcher icons.
- `android/scripts/fake-esde.sh`: pushes a small fake ES-DE setup to an emulator, for trying the app without ES-DE.
