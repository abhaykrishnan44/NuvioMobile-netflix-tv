# local-rec-addon (Alpine Linux / Samsung A23 Ready)

Zero-dependency Stremio catalog addon that serves per-profile rows from your local Netflix CSV seeds (`tools/profile_seeds/*.json`).

## Run Locally (Mac)
```bash
node tools/local-rec-addon/server.js
```
Test:
- Manifest: http://localhost:7001/manifest.json
- Health: http://localhost:7001/health
- Series row (`aa1`): http://localhost:7001/catalog/series/nf-series-aa1.json

## Run on Samsung A23 (Alpine Linux Bare Metal)
```sh
apk add nodejs
# Copy tools/local-rec-addon/ and tools/profile_seeds/ to /opt/local-rec-addon/
cd /opt/local-rec-addon
SEEDS_DIR=/opt/local-rec-addon/profile_seeds PORT=7001 node server.js
```
Then install `http://192.168.1.5:7001/manifest.json` directly in Nuvio (already set as `DefaultRecommendationAddons.DEFAULT_NAS_ADDON_HOST`).
