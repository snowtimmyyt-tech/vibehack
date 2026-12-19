# VIBEHACK progress

## Phase 1: Foundation (branch `foundation`)
- [x] Imported VIBECLIENT 2.8.0 unmodified as the baseline commit on `main` (this is the backup)
- [x] Compatibility and licensing report: `docs/COMPATIBILITY.md`
- [x] Branding: mod name, menu wordmark, keybind category, watermark, log name, jar name
- [x] Baritone bridge (`core/BaritoneBridge.java`), no compile-time dependency
- [x] Baritone tab in the mod menu: break, place, sprint, parkour; turning it off cancels the current task
- [x] `/vh <command>` client command, e.g. `/vh goto 100 64 200`, `/vh stop`
- [x] Core tests: 22/22 passing locally
- [ ] **Compile against Minecraft 1.21.1** (blocked: GitHub Actions won't start, account billing error)
- [ ] **In-game self-test** (blocked by the same)
- [ ] Manual test with Baritone 1.11.2 actually installed

## Deliberate notes
- Mod ID is `vibehack` and settings live in `config/vibehack/`, separate from VIBECLIENT. Settings are not migrated. Still use separate instances: both mods contain the same classes and default keybind.
- The CI workflow was replaced with a 1.21.1-only build + self-test. The original 19-version workflow is in the baseline history's source repo.
- Launcher and installer are untouched: they still say VIBECLIENT and point at `.vibeclient`. Rebranding them needs new install paths so they don't overwrite a VIBECLIENT install.
- Baritone's own `#` chat commands work independently of the menu toggle.
- `versions/apply.py` was updated for the renamed string but not re-run for other versions.

## Roadmap
A phase is done only when its "done when" has actually been observed.

| Phase | Scope | Done when | Status |
|---|---|---|---|
| 1. Inspect | VIBECLIENT, Meteor, Baritone, licenses | Report in `docs/COMPATIBILITY.md` | Done |
| 2. Separate project | Own repo, mod ID, config folder, CI | 1.21.1 builds and the existing in-game self-test passes | Code written, never compiled |
| 3. Shared systems | Glass GUI polish, keybind manager, diagnostics, own launcher/installer identity and install path | Launcher installs next to VIBECLIENT without touching it | In progress: launcher + installer rebranded to `.vibehack`, 1.21.1 only; waiting on CI. Diagnostics not started |
| 4. Meteor | GPL-3.0 license, event bus + settings adapter, then one module end to end, then render/world info, movement, combat in groups | Each group builds and has in-game tests; conflicts in the report resolved | Not started |
| 5. Baritone | Test against the real 1.11.2 jar, expand settings and controls | CI pathfinds the player to a target in a test world | Bridge written, unit tested against stand-ins only |
| 6. Module GUI and HUD | Typed settings widgets, animated toggles for new modules, Meteor info in HUD Studio | Every module is searchable and configurable, persists per profile | Not started |
| 7. Versions | 1.21.11 next, then others where both upstreams exist | Each version has its own green build and self-test | Not started |
| 8. Release | Docs, third-party notices, source offer, installer | Clean install works; GPL/LGPL checklist complete | Not started |

Largest risks: Meteor's ~190 mixin files, and its typed settings needing new GUI widgets. Phase 4 will take many sessions.

## Phase 3 notes
- Launcher, installer and profiles use `.vibehack`, `vibehack-launcher.exe`, `VIBEHACK-Setup.exe` and profile key `vibehack`. Nothing shared with VIBECLIENT's install.
- Only Minecraft 1.21.1 is offered by the launcher and installer, because it is the only version with a verified VIBEHACK build.
- The launcher's update checker still points at a `version.txt` release asset that doesn't exist yet; it reports "couldn't check" until the first release is published.
- Installer/launcher CI (Windows) is unchanged from VIBECLIENT's apart from names and the single version. The release-upload job was removed until there is something to release.

## Meteor probe result (CI run 50210334043, Minecraft 1.21.1)
- Meteor v0.5.8 builds from source in CI only after two workarounds: upstream's Lithium maven mirror (maven.vram.io) is dead, so Lithium is pinned to 0.13.0 from Modrinth, and Meteor's two Lithium-compat mixins are removed.
- Meteor v0.5.8 and VIBEHACK 0.1.0 load together on 1.21.1: Meteor initializes, no mixin conflicts, and VIBEHACK's whole in-game self-test passes with Meteor loaded (failures=0).
- NOT tested: Meteor modules themselves, Meteor together with Baritone (Meteor targets its own Baritone fork), the shared Right Shift keybind, Meteor's update check/network behavior.
- No Meteor code is in this repository. Meteor runs as a separate jar built in CI.

## Meteor module test (CI run 8174784, Minecraft 1.21.1, singleplayer test world)
- 171 Meteor modules found. auto-log and auto-reconnect skipped (they disconnect). 169 switched on, left running for a moment, switched off.
- 164 stayed on, 5 switched themselves off (quiver, burrow, chest-swap, auto-wasp, auto-city: they need items or targets that the test world lacks). 0 threw errors, no crash, no mixin errors, all VIBEHACK tests still pass with Meteor and Baritone loaded.
- This proves the modules load and toggle. It does NOT prove each does its job: most need a target, items, or a server, and none were exercised.

## Meteor in the VIBEHACK menu, HUD, Right Shift (0.1.0, Minecraft 1.21.1)
- All Meteor modules (171 found in CI) appear as cards in a Meteor tab of the VIBEHACK menu, with a category cycler and an "Open Meteor settings" button. Toggle state is mirrored both ways.
- Meteor's own GUI key is unbound; VIBEHACK menu opens with Right Shift.
- New HUD element "Active modules" (hud.arraylist), draggable in HUD Studio.
- Sidebar tabs now scale to fit.
- Verified in CI (in-game self-test, failures=0): Meteor module count, Meteor key unbound, Right Shift default, Fullbright toggled from VIBEHACK and back, Meteor-side toggle updating the card. 169 Meteor modules toggled without exceptions (5 switched themselves off, likely missing items/targets).
- NOT verified: that each Meteor module actually does its job; Meteor's own Baritone commands; other Minecraft versions; the installer on a real Windows machine; the launcher splash inside the real Tauri app (browser render only).


## Checklist (edit the boxes as work lands)
Only items verified by a CI run are ticked. Everything else is open.

### Done and verified (Minecraft 1.21.1)
- [x] Separate repo `snowtimmyyt-tech/vibehack`; VIBECLIENT untouched
- [x] VIBECLIENT 3.0 imported as the base (menu, HUD, cosmetics, config, profiles, keybinds)
- [x] Rebrand: name, wordmark, purple/black glass menu, own config folder, logger name
- [x] Baritone 1.11.2 bridge, own settings and `/vh` command; real pathing test passes
- [x] Meteor v0.5.8 built from source, loads beside VIBEHACK with no mixin conflicts
- [x] 171 Meteor modules in the VIBEHACK menu, state mirrored both ways
- [x] 169 Meteor modules toggled in-game with no exceptions
- [x] Right Shift opens the menu; Meteor's own GUI key unbound
- [x] "Active modules" HUD element; sidebar fits all tabs
- [x] GPL-3.0 licence, third-party notices, Baritone LGPL text, reproducible Meteor build script
- [x] Windows launcher + installer built in CI, silent-install check passes, launcher stays alive 10 s
- [x] Hacker splash (scrolling purple glyphs, then big VIBEHACK), browser render only
- [x] Core tests 34/34; in-game self-test failures=0
- [x] Cleanup: leftover VIBECLIENT log string, probe workflow removed

### Done since
- [x] README with screenshots and install steps
- [x] GitHub Release v0.1.0 with VIBEHACK-Setup.exe (built, tested and install-checked by CI)
- [x] Baritone self-test made robust against the random test world (it failed once when the goal was unreachable)

- [x] Hacker title screen (falling code, glitching wordmark, black buttons with purple text) and a purple "breach sequence" terminal over world/server loading screens; CI renders both (cosmetic only, no real progress bar)

- [x] Skullgate Spire Citadel schematic bundled for Baritone `build` (converted from the legacy .schematic to Sponge .schem because Baritone could not load the legacy file; CI log shows "Successfully loaded schematic for building"; actually building it out is not tested)

### Open
- [x] Active-modules HUD new position checked in a screenshot
- [x] `foundation-3.0` is the default branch (old VIBECLIENT copy kept on `main`)
- [ ] Meteor modules verified to really work (Fullbright, a combat module, Zoom overlap)
- [ ] Meteor's Baritone commands vs VIBEHACK's
- [x] Meteor module settings (on/off, numbers, choices) editable in the VIBEHACK menu, paged; other types via "All Meteor settings" (CI: Fullbright's one setting changes when pressed)
- [x] HUD Studio: purple/black style, arrow-key nudging (Shift = 10 px), live x/y/size readout (CI-tested)
- [x] Loading overlay confirmed on LevelLoadingScreen (80 frames), DownloadingTerrainScreen and ProgressScreen in CI; multiplayer ConnectScreen not exercised
- [x] Diagnostics: `/vhreport` copies a report (versions, mods, Meteor/Baritone state, recent log warnings) to the clipboard and saves `vibehack/diagnostics.txt`; self-test builds it in CI
- [ ] Splash checked inside the real Tauri app
- [ ] Installer tried on a real Windows machine
- [ ] Code signing (SmartScreen warns)
- [ ] Minecraft 1.21.11 and other versions, each built and tested
- [ ] GitHub Release of the .exe (only when you say so)
