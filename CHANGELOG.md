# Changelog

## [0.3.2](https://github.com/kelsin/quests/compare/v0.3.1...v0.3.2) (2026-12-09)


### :zap: Performance Improvements

* cache the game catalog per system ([#25](https://github.com/kelsin/quests/issues/25)) ([6a6156b](https://github.com/kelsin/quests/commit/6a6156bc898d442527e68959cc8dc633bb82d18c))
* launch a game_time quest's game without scanning the library ([#23](https://github.com/kelsin/quests/issues/23)) ([0b9ce27](https://github.com/kelsin/quests/commit/0b9ce273530f18dfa553553fe24932a9b11f635a))

## [0.3.1](https://github.com/kelsin/quests/compare/v0.3.0...v0.3.1) (2026-12-09)


### :bug: Bug Fixes

* show the loading screen before the game search on launch ([#21](https://github.com/kelsin/quests/issues/21)) ([dc4430d](https://github.com/kelsin/quests/commit/dc4430d4757ce483ae9732ea4ae1f5a0137b8c9d))

## [0.3.0](https://github.com/kelsin/quests/compare/v0.2.0...v0.3.0) (2026-12-08)


### :video_game: Features

* loading and launching screens ([#16](https://github.com/kelsin/quests/issues/16)) ([ba6f28a](https://github.com/kelsin/quests/commit/ba6f28a858f53f911473c8b33b94dd0dd8f2defd))
* quest History screen and mergeable export ([#20](https://github.com/kelsin/quests/issues/20)) ([72fb45c](https://github.com/kelsin/quests/commit/72fb45c350a535bc82c7eb6aca3d3ec0067a92ca))


### :broom: Chores

* log launch timings ([#17](https://github.com/kelsin/quests/issues/17)) ([5b75d07](https://github.com/kelsin/quests/commit/5b75d07bbd9ad7585d26d8f4ad1fad1394d6b7e8))


### :gear: Continuous Integration

* run the android build in ci.yml as a parallel job ([#19](https://github.com/kelsin/quests/issues/19)) ([5951c5a](https://github.com/kelsin/quests/commit/5951c5a10c66dc4f6284fa1e72d324b31dc68cc0))

## [0.2.0](https://github.com/kelsin/quests/compare/v0.1.3...v0.2.0) (2026-12-06)


### :video_game: Features

* **android:** catalog, board, strings, art and setup ([#15](https://github.com/kelsin/quests/issues/15)) ([d28131a](https://github.com/kelsin/quests/commit/d28131a0dcb1a5d1fe58fb7f82d6abace2d281c1))
* **android:** foundation, rules core and Phase 0 probe ([#11](https://github.com/kelsin/quests/issues/11)) ([dc7e336](https://github.com/kelsin/quests/commit/dc7e33679b543ccbba3358945c280ef86e354dd0))


### :gear: Continuous Integration

* one version and release for spruce and Android ([#13](https://github.com/kelsin/quests/issues/13)) ([6967983](https://github.com/kelsin/quests/commit/696798347a4d83ef391d4dfa6805aace70e5914a))

## [0.1.3](https://github.com/kelsin/quests/compare/v0.1.2...v0.1.3) (2026-12-05)


### :broom: Chores

* rename repo to quests ([#8](https://github.com/kelsin/quests/issues/8)) ([1a9b329](https://github.com/kelsin/quests/commit/1a9b329281605ccf0df5ddba56ed9b6458dbb114))


### :hammer_and_wrench: Code Refactoring

* drop the spruce- prefix from state and marker files ([#10](https://github.com/kelsin/quests/issues/10)) ([fd320d3](https://github.com/kelsin/quests/commit/fd320d3f5f890f155a46299fefd40ab8d38e5e6d))

## [0.1.2](https://github.com/kelsin/spruce-quests/compare/v0.1.1...v0.1.2) (2026-12-05)


### :hammer_and_wrench: Code Refactoring

* single definition of quest rules in rules/ ([#6](https://github.com/kelsin/spruce-quests/issues/6)) ([be3cee7](https://github.com/kelsin/spruce-quests/commit/be3cee75e23183d364a1bc1792a7ac5bbde18c02))

## [0.1.1](https://github.com/kelsin/spruce-quests/compare/v0.1.0...v0.1.1) (2026-12-04)


### :bug: Bug Fixes

* suggestion hints, translations, folder-launched games ([#4](https://github.com/kelsin/spruce-quests/issues/4)) ([ed94180](https://github.com/kelsin/spruce-quests/commit/ed941808afe970123d8eeac8bf9c5a2411560c47))

## 0.1.0 (2026-12-04)


### :video_game: Features

* add empty Quests app and icon ([d0b8859](https://github.com/kelsin/spruce-quests/commit/d0b885927e589b39e4d6e68e78618c7f28aae6f7))
* add sdcard builder, smoke test and dev runner ([213ccbd](https://github.com/kelsin/spruce-quests/commit/213ccbd4af21d92f0040452cac445535225cf828))
* scaffold repo and activity.jsonl reader ([9fb3f30](https://github.com/kelsin/spruce-quests/commit/9fb3f309e267ddbde312a4230ee3806c78476598))


### :bug: Bug Fixes

* guard destructive paths and harden CI/docs ([aaec387](https://github.com/kelsin/spruce-quests/commit/aaec387fd210d5b8a07f7ac5d1c2cde4eb4e357c))
* resolve symlinks before sdcard guards ([b6a7a24](https://github.com/kelsin/spruce-quests/commit/b6a7a24293fa2d4d231fc53b0027e4b48089fc5e))


### :book: Documentation

* README, CLAUDE.md and spruce notes ([d8248c2](https://github.com/kelsin/spruce-quests/commit/d8248c253a6253b69527324ae841af2afa588c9e))


### :traffic_light: Tests

* compare icon pixels, not PNG bytes ([5678588](https://github.com/kelsin/spruce-quests/commit/56785889ee766e8020f7855b0b7b5f36eea3a5d1))


### :gear: Continuous Integration

* daily smoke test against spruceOS Development ([7b9a2f5](https://github.com/kelsin/spruce-quests/commit/7b9a2f5f92ac302d387e4cfc64c8f194e28e4ebf))
* release with release-please and attach quests.zip ([#2](https://github.com/kelsin/spruce-quests/issues/2)) ([90da603](https://github.com/kelsin/spruce-quests/commit/90da6039c70b6565b424fa1a30ea41f9fcf9a112))
