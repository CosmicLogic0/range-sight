#!/usr/bin/env python3
"""Makes dist/RangeSight-Bedrock-<version>.mcaddon, and the test build of the behavior pack in build/test-BP."""
import json, os, shutil, sys, zipfile
root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
os.chdir(root)
bp = json.load(open("packs/BP/manifest.json"))
rp = json.load(open("packs/RP/manifest.json"))
version = ".".join(map(str, bp["header"]["version"]))
assert rp["header"]["version"] == bp["header"]["version"], "pack versions differ"
assert f'VERSION = "{version}"' in open("packs/BP/scripts/main.js").read(), "main.js has another version"
shutil.rmtree("dist", ignore_errors=True); shutil.rmtree("build", ignore_errors=True); os.makedirs("dist")
name = f"dist/RangeSight-Bedrock-{version}.mcaddon"
with zipfile.ZipFile(name, "w", zipfile.ZIP_DEFLATED) as z:
    for pack, folder in (("BP", "RangeSight_BP"), ("RP", "RangeSight_RP")):
        for d, _, files in sorted(os.walk(f"packs/{pack}")):
            for f in sorted(files):
                p = os.path.join(d, f)
                z.write(p, folder + p[len(f"packs/{pack}"):])
shutil.copytree("packs/BP", "build/test-BP")
shutil.copy("test/selftest/selftest.js", "build/test-BP/scripts/selftest.js")
bp["modules"][1]["entry"] = "scripts/selftest.js"
gametest = sys.argv[1] if len(sys.argv) > 1 else "1.0.0-beta"
bp["dependencies"].insert(2, {"module_name": "@minecraft/server-gametest", "version": gametest})
json.dump(bp, open("build/test-BP/manifest.json", "w"), indent=2)
print(name, os.path.getsize(name))
