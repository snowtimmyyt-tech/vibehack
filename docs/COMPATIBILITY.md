# VIBEHACK integration compatibility report
Inspected 16 Dec 2026.

## Sources
| Project | Version inspected | Minecraft | Mappings | Java | License |
|---|---|---|---|---|---|
| VIBECLIENT | 2.8.0 (`4b8adb6`) | 1.21.1 checked in; CI matrix 1.20-1.21.11 via `versions/apply.py` | Yarn 1.21.1+build.3 | 21 (17 below 1.20.5) | none declared |
| Meteor, current master | `46e18de` | 26.3 | - | 25 | GPL-3.0 |
| Meteor v0.5.8 | `37c5c5c` | 1.21 / 1.21.1 | Yarn 1.21.1+build.3 | 21 | GPL-3.0 |
| Baritone v1.11.2 | official `baritone-api-fabric` jar | 1.21, 1.21.1 | ships remapped; `baritone.api.*` names kept | 21 | LGPL-3.0 |

**Base for integration: 1.21.1, Meteor v0.5.8, Baritone 1.11.2.** Meteor v0.5.8 uses the exact mappings VIBECLIENT uses.
Do not use Meteor master (different Minecraft and Java) or Baritone 1.11.1 (that jar declares 1.21.2/1.21.3).

SHA-256 of the inspected Baritone 1.11.2 jar: `4e9280be5ad5d1901026c4cca7cbdb76ccfedaea093f4d81625dbc36612cbc5c`

## Architecture differences
| | VIBECLIENT | Meteor 0.5.8 | Plan |
|---|---|---|---|
| Modules | records in a `FeatureRegistry` | classes + `Systems`/`Modules` singletons | adapter exposing Meteor modules as VIBECLIENT modules |
| Events | Fabric API callbacks | Orbit event bus, fed by mixins | keep both; Orbit stays internal to ported code |
| Settings | numeric/choice `Option` | typed (block lists, colors, strings, keybinds...) | extend the menu with new widgets; largest UI job |
| Config | JSON + 5 profiles | NBT + own profiles | VIBEHACK profiles own all state |
| Mixins | 2 | ~190 files, plus access widener and ASM transformers | import per module group, only what that group needs |
| Menu | `ModMenuScreen` | own ClickGUI | keep VIBEHACK's, do not ship Meteor's |
| HUD | HUD Studio | own HUD system | render Meteor HUD data through HUD Studio |

## Known conflicts
1. `ClientWorld#getSkyColor`: VIBECLIENT injects at RETURN, Meteor's Ambience cancels at HEAD. Merge into one mixin with explicit priority.
2. Right Shift: both open their menu on it. Resolved by not registering Meteor's GUI keybind.
3. Zoom: both have a zoom feature touching the game renderer. Keep VIBECLIENT's, skip Meteor's.
4. Overlapping features (crosshair, HUD text, auto tool, profiles): VIBECLIENT's version wins unless replaced deliberately. Note VIBECLIENT's Auto Tool is deliberately singleplayer-only.
5. Meteor ships optional mixin sets for Sodium, Lithium, Indigo, ViaFabricPlus and Baritone. Each must be ported with its conditional plugin or left out.

## Version outlook
Nothing here is claimed to work until it builds and passes in-game tests.
| Minecraft | Baritone upstream | Meteor upstream | Status |
|---|---|---|---|
| 1.21.1 | v1.11.2 | v0.5.8 | first target |
| 1.21.10, 1.21.11 | branches exist | branches exist | good later candidates; Meteor's build uses its own Baritone fork |
| 1.21.3 | v1.11.1 | v0.5.9 | candidate |
| 1.20.6 | branch 1.20.5, needs checking | v0.5.7 | needs investigation |
| 1.20.1, 1.20.2, 1.20.4, 1.21.4, 1.21.5, 1.21.8 | branches exist | not yet matched to a commit | needs investigation |
| other 1.20/1.21 patch releases | not verified | not verified | VIBEHACK core features only until proven otherwise |

## Licensing
Not legal advice.
- **Meteor is GPL-3.0.** Once Meteor code is compiled into VIBEHACK, the combined mod is a derivative work. Private use and a private repo are fine. If the jar or installer is given to *anyone else*, they must be offered the complete corresponding source under GPL-3.0, with copyright notices kept and changes marked. Closed-source or source-withheld distribution (free or paid) is not allowed. Selling is allowed, but buyers get the same rights.
- That includes VIBECLIENT's own code when it ships as part of the combined jar, so it would be released under GPL-3.0 there. You can still license standalone VIBECLIENT however you like, assuming you own all of it.
- **Baritone is LGPL-3.0.** VIBEHACK calls it by reflection and it stays a separate jar the user installs, which is the simplest arrangement. If a future installer bundles it, include the license text, credit it, point to its source, and keep it replaceable.
- **Current state: this repo contains no Meteor or Baritone code.** The GPL obligations begin with the first Meteor import; add the GPL-3.0 `LICENSE` in that commit.
- **Minecraft EULA / server rules** are separate from both licenses. Automation and many Meteor modules are bannable on most public servers.
