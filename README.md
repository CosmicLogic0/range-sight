# Range Sight for Minecraft Bedrock

The Bedrock Edition add-on of Range Sight (the Java mod and Paper plugin live on `main`).

- `packs/BP`: behavior pack (scripts, stable script API only, no experiments)
- `packs/RP`: resource pack (the line and dot particles)
- `test/`: unit tests, and `selftest/` which runs inside a real Bedrock server with a simulated player
- `ci/build.py` makes `dist/RangeSight-Bedrock-<version>.mcaddon`; `ci/bds-test.sh` runs the real server
