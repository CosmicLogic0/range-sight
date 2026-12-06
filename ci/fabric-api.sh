#!/usr/bin/env bash
# Downloads the full Fabric API jar (with all its modules inside) into a mods folder.
# Old versions on maven.fabricmc.net (1.16, 1.18) are tiny jars that only list the modules as Maven dependencies, so
# GitHub releases come first; a jar without META-INF/jars/ is refused.
# Usage: ci/fabric-api.sh <fabric-api version, like 0.42.0+1.16> <mods dir>
set -euo pipefail
v="$1"; out="$2/fabric-api-$v.jar"; mkdir -p "$2"
enc="${v//+/%2B}"
for url in "https://github.com/FabricMC/fabric/releases/download/$enc/fabric-api-$enc.jar" \
           "https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/$enc/fabric-api-$enc.jar"; do
  if curl -fsSL --retry 5 --retry-delay 5 --retry-all-errors -o "$out" "$url" && unzip -l "$out" | grep -q "META-INF/jars/"; then
    echo "Fabric API $v from $url ($(stat -c %s "$out") bytes, $(unzip -l "$out" | grep -c 'META-INF/jars/.*\.jar') modules)"
    exit 0
  fi
  echo "not a full Fabric API jar: $url"
done
rm -f "$out"; echo "::error::no full Fabric API jar for $v"; exit 1
