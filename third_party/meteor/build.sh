#!/bin/sh
# Builds the exact Meteor Client jar that VIBEHACK ships, from Meteor's own public source.
# This script is the complete recipe, so anyone can reproduce the jar (GPL-3.0 source requirement).
#   Source:  https://github.com/MeteorDevelopment/meteor-client  tag v0.5.8  (GPL-3.0)
#   Usage:   sh third_party/meteor/build.sh <work-dir>      -> <work-dir>/meteor/build/libs/meteor-client-0.5.8.jar
# Changes made to Meteor (all below): none to its features.
#  1. Lithium is pinned to the oldest 1.21.1 release on Modrinth, because Meteor's original Lithium
#     download server (maven.vram.io) no longer exists.
#  2. Meteor's two optional Lithium-compatibility mixins are removed, because they target a newer Lithium.
set -e
work="$1"; test -n "$work"
mkdir -p "$work"; cd "$work"
git clone --depth 1 --branch v0.5.8 https://github.com/MeteorDevelopment/meteor-client meteor
cd meteor
v=$(curl -fsSL 'https://api.modrinth.com/v2/project/lithium/version?game_versions=%5B%221.21.1%22%5D&loaders=%5B%22fabric%22%5D' \
  | python3 -c "import json,sys; d=json.load(sys.stdin); print(next(x for x in reversed(d) if x['version_type']=='release')['version_number'])")
echo "lithium -> $v"
sed -i "s/^lithium_version=.*/lithium_version=$v/" gradle.properties
rm -f src/main/java/meteordevelopment/meteorclient/mixin/lithium/*.java
python3 - <<'PY'
import json
p='src/main/resources/meteor-client-lithium.mixins.json'
d=json.load(open(p)); d['client']=[]
json.dump(d,open(p,'w'),indent=2)
PY
sh ./gradlew build -x test --no-daemon
ls -la build/libs
