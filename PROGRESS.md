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
- Mod ID and config path stay `vibeclient` so existing settings and profiles carry over. Don't install both jars in one instance.
- The CI workflow was replaced with a 1.21.1-only build + self-test. The original 19-version workflow is in the baseline history's source repo.
- Launcher and installer are untouched: they still say VIBECLIENT and point at `.vibeclient`. Rebranding them needs new install paths so they don't overwrite a VIBECLIENT install.
- Baritone's own `#` chat commands work independently of the menu toggle.
- `versions/apply.py` was updated for the renamed string but not re-run for other versions.

## Next
- Phase 2: import Meteor v0.5.8 infrastructure (events, settings adapter) + GPL-3.0 license, with one simple module end to end
- Phase 3: port modules group by group, building and testing after each
- Phase 4: typed settings UI, HUD Studio integration, profiles
- Phase 5: launcher/installer rebrand
- Phase 6: additional Minecraft versions
