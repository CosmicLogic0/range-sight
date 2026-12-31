#!/bin/bash
# Usage: ci/bds-test.sh <bedrock server version> <release|selftest>
# Starts the real Bedrock server with the add-on. release: the exact released packs, no experiments. selftest: with the in-game tests.
set -euo pipefail
trap "" PIPE
cd "$(dirname "$0")/.."
VER=$1; MODE=$2; S=run/$VER-$MODE
rm -rf "$S"; mkdir -p "$S" run
ZIP=run/bds-$VER.zip
[ -f "$ZIP" ] || curl -fsSL --http1.1 --retry 3 -A "Mozilla/5.0" -o "$ZIP" "https://www.minecraft.net/bedrockdedicatedserver/bin-linux/bedrock-server-$VER.zip"
unzip -q "$ZIP" -d "$S"
W="$S/worlds/Test"; mkdir -p "$W/behavior_packs" "$W/resource_packs"
if [ "$MODE" = release ]; then
  mkdir -p run/unz; rm -rf "run/unz/$VER"; unzip -q dist/*.mcaddon -d "run/unz/$VER"
  cp -r "run/unz/$VER/RangeSight_BP" "$W/behavior_packs/"; cp -r "run/unz/$VER/RangeSight_RP" "$W/resource_packs/"
else
  cp -r build/test-BP "$W/behavior_packs/RangeSight_BP"; cp -r packs/RP "$W/resource_packs/RangeSight_RP"
fi
python3 - "$W" <<'P'
import json, sys
w = sys.argv[1]
for kind, pack in (("behavior", "BP"), ("resource", "RP")):
    h = json.load(open(f"{w}/{kind}_packs/RangeSight_{pack}/manifest.json"))["header"]
    json.dump([{"pack_id": h["uuid"], "version": h["version"]}], open(f"{w}/world_{kind}_packs.json", "w"))
P
sed -i 's/^level-name=.*/level-name=Test/; s/^online-mode=.*/online-mode=false/; s/^allow-list=.*/allow-list=false/; s/^level-seed=.*/level-seed=1/; s/^content-log-console-output-enabled=.*/content-log-console-output-enabled=true/' "$S/server.properties"
grep -q content-log-console-output-enabled "$S/server.properties" || echo "content-log-console-output-enabled=true" >> "$S/server.properties"
chmod +x "$S/bedrock_server"
run() { # until <pattern> or timeout
  local LOG=$1 PAT=$2 T=$3
  mkfifo "$S/in" 2>/dev/null || true
  (cd "$S" && LD_LIBRARY_PATH=. ./bedrock_server < in > "log-$LOG.txt" 2>&1) &
  local PID=$!
  exec 3> "$S/in"
  for _ in $(seq "$T"); do grep -qE "$PAT" "$S/log-$LOG.txt" 2>/dev/null && break; kill -0 $PID 2>/dev/null || break; sleep 1; done
  sleep 2; { echo stop >&3; } 2>/dev/null || true; exec 3>&-
  for _ in $(seq 30); do kill -0 $PID 2>/dev/null || break; sleep 1; done
  kill $PID 2>/dev/null || true; wait $PID 2>/dev/null || true
}
if [ "$MODE" = selftest ]; then
  run first "Server started" 90
  tail -3 "$S/log-first.txt"
  python3 ci/enable-beta.py "$W/level.dat"
  run test "SELFTEST\] DONE" 240
  grep -E "SELFTEST|ERROR" "$S/log-test.txt" || true
  grep -q "SELFTEST\] DONE all passed" "$S/log-test.txt" || { tail -60 "$S/log-test.txt"; exit 1; }
else
  run test "\[Range Sight\] .* loaded" 90
  cat "$S/log-test.txt"
  grep -q "\[Range Sight\] .* loaded" "$S/log-test.txt"
  ! grep -E " ERROR\]|\[Scripting\].*([Ee]rror|[Ee]xception)" "$S/log-test.txt"
fi
