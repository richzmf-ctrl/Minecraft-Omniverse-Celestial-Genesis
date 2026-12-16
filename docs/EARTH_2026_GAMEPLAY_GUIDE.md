# Earth 2026: gameplay guide

## Starting
1. **Create New World → World Type**, then pick *Omniverse - Earth 2026 (Williamson, NY)* or another start city.
2. Survival works as normal. The first join plays the Celestial cinematic. Press **Skip >** or Esc to skip it; skipping never interrupts world preparation. You can replay it from Controller → Graphics.
3. You spawn at the real coordinate of your chosen city. F3 shows latitude, longitude, real elevation and your geographic address.

## Items (creative tab "ZMF Omniverse")
* **Earth Atlas:** right-click. Pick a landmark, or copy a place or "lat, lon" anywhere (for example from a web map) and press *Search clipboard*. Fine-tune with the dial, then **TRAVEL**. Only the destination is prepared. You arrive on the real surface with slow falling.
* **Celestial Speed Controller:** Pause stops generation. Normal, Accelerated and Celestial use more CPU and network. Instant local preloads the area around you. Adaptive MAX scales with your server's measured tick time. It also has feature toggles and tree density.
* **Geographic Data Manager:** Offline / On-demand / Low-storage modes, fallback policy, cache cap, request limits, *Download region around me* (for offline play) and *Clear source cache*. Clearing the cache never touches your worlds.

## What is real and what is generated
Real: terrain shape and height, seabed, coastlines, lakes, rivers, building footprints and mapped
heights, roads, rail and runways, parks, forests and farmland.
Generated: exact building looks, roofs, windows, interiors, tree positions, flowers, ores and
caves (none yet). Chunks marked APPROXIMATE (F3 and HUD) were generated without source data.

## Offline play
Download a region first, then switch to Offline. Places that aren't cached can only be generated
as flagged approximate chunks (or wait, if the fallback is Pause).

## Performance tips for a GT 1030-class PC
Controller → Graphics → **Ultra low** (render 4, simulation 3) or **Low** (6/4). Keep the
Controller on *Normal*. The first visit to a city is slower while its tiles download; later
visits come from the cache.
