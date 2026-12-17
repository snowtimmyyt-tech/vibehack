# VIBECLIENT implementation plan

## Decisions
- **Minecraft 1.21.1, Fabric, Java 21, Yarn mappings.** Mature APIs and broad mod support. Porting comes after the feature set is stable.
- **`core/` never imports Minecraft.** Config and registry logic is testable in plain Java and survives version ports. Only `fabric/` touches the game.
- **HUD positions are screen fractions**, so layouts survive resolution and window changes.
- **Launcher comes late.** The mod runs fine from Prism Launcher during development, and Microsoft auth is the riskiest piece. Third-party apps need their own Azure app ID approved by Mojang for the Minecraft API, so apply for that early.
- **Optimization integrates with Sodium/Lithium** where possible instead of rewriting a renderer.

## Phases
| # | Scope | Done when |
|---|---|---|
| 1 | Project skeleton, feature registry, config manager, FPS widget, HUD toggle | Core tests pass; jar builds; FPS shows in game |
| 2 | Widget engine + first 10: CPS, keystrokes, ping, coords, armor, potions, durability, clock, compass, memory | Each verified in singleplayer and on a server |
| 3 | HUD Studio: drag, resize, style, presets, import/export | Edits persist across restart; bad imports rejected |
| 4 | Remaining widgets to 30, zoom, crosshair editor, keybind manager, profiles | Profile switch changes all settings live |
| 5 | Visuals: menu, themes, skies, particles, animations, notifications, screenshots | Tested with and without Sodium/Iris |
| 6 | Performance presets, monitoring, compatibility checker | Before/after frametimes recorded on low-end hardware |
| 7 | Tauri launcher: versions, Fabric install, mods, resource packs, crash handling, backups | Clean Windows machine can install and launch |
| 8 | Microsoft auth, secure token storage (Windows Credential Manager), accounts, servers | Login, refresh and logout tested; no tokens on disk in plaintext |
| 9 | Cosmetics, 50 presets, updater with signature verification | Tampered update is refused |
| 10 | Installer, docs, changelog, full test matrix | Every item in the spec's Step 9 checked |

## Scope notes
- Cosmetics are only visible to other VIBECLIENT users and need a backend for that. Local-only first.
- 50 "genuinely distinct" presets is mostly design work; it waits until the style system is final.
- Some servers restrict certain HUD info or mods. Every feature stays individually disableable.
