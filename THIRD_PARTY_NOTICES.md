# Third-party software and licenses

VIBEHACK is released under the **GNU GPL v3** (see `LICENSE`).

| Project | How it is used | License | Source |
|---|---|---|---|
| Meteor Client v0.5.8 | Shipped as a separate mod jar (`meteor-client.jar`) next to VIBEHACK, built from Meteor's unmodified public source plus two build-fix changes. The exact recipe is `third_party/meteor/build.sh`. | GPL-3.0 | https://github.com/MeteorDevelopment/meteor-client (tag v0.5.8) |
| Baritone 1.11.2 | Official, unmodified jar, shipped separately and replaceable. VIBEHACK calls its public API by reflection. | LGPL-3.0 (`third_party/baritone/LICENSE`, installed as `BARITONE-LICENSE`) | https://github.com/cabaletta/baritone (tag v1.11.2) |
| Fabric Loader / Fabric API | Mod loader and API | Apache-2.0 | https://github.com/FabricMC |

## Source for anything you receive
- VIBEHACK: https://github.com/snowtimmyyt-tech/vibehack
- Meteor: tag v0.5.8 of the repository above, built with `third_party/meteor/build.sh`. The only differences from upstream are listed at the top of that script.
- Baritone: tag v1.11.2 of the repository above, unmodified.

Meteor Client is (c) its authors (MineGame159, squidoodly, seasnail and contributors). Baritone is (c) leijurv, Brady and contributors.
