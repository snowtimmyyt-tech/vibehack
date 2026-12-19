# VIBEHACK

A purple-and-black Fabric client for Minecraft **1.21.1**, built on **VIBECLIENT** with
[Meteor Client](https://github.com/MeteorDevelopment/meteor-client) modules and
[Baritone](https://github.com/cabaletta/baritone) pathing.

![Main menu](docs/img/02-menu-all.jpg)

## Features
- Glass-style, animated, searchable module menu. Open it with **Right Shift**.
- All **171 Meteor modules** as cards in a Meteor tab, with a category filter. Toggles stay in sync both ways, and an "Open Meteor settings" button opens Meteor's own settings page.
- **Baritone** tab and `/vh <command>` (for example `/vh goto 100 70 100`, `/vh cancel`).
- **Baritone `#build`** comes with a ready schematic, the Skullgate Spire Citadel (109 x 126 x 109). Stand where you want the origin and run `#build skullgate-spire-citadel.schem` (or `/vh build skullgate-spire-citadel.schem`). The installer puts it in `.vibehack/schematics`.
- Customizable HUD with HUD Studio, plus an Active-modules list.
- Keybind manager, config profiles, favorites, recents, cosmetics.

| Meteor tab | HUD |
|---|---|
| ![Meteor tab](docs/img/04-meteor-tab.jpg) | ![HUD](docs/img/03-hud-active.jpg) |

## Install (Windows)
1. Download **VIBEHACK-Setup.exe** from the [Releases](../../releases) page.
2. Run it. It is unsigned, so SmartScreen warns: click *More info*, then *Run anyway*.
3. Pick the VIBEHACK profile in the Minecraft launcher (or use the VIBEHACK launcher).

Only Minecraft 1.21.1 is supported right now.

## Build from source
Needs JDK 21. `./gradlew build` builds the mod. Meteor is built from source by
`third_party/meteor/build.sh`; CI does everything (see `.github/workflows/build.yml`).

## What is tested
CI builds everything, runs unit tests, starts Minecraft headless and runs an in-game self-test
(menu, keybinds, Baritone pathing, Meteor toggles), and silently installs the .exe on Windows.
See [PROGRESS.md](PROGRESS.md) for the exact checklist of what is verified and what is not.

## Licenses
VIBEHACK is **GPL-3.0** because it distributes Meteor Client (GPL-3.0). Baritone is LGPL-3.0.
See [LICENSE](LICENSE) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). The Meteor build recipe is
in `third_party/meteor/`.

Not affiliated with Mojang, Microsoft, Meteor Development or the Baritone authors.
