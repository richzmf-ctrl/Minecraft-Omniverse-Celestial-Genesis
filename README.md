# Minecraft Omniverse: Celestial Genesis — v0.1.0 "The Creation of Earth"

**ZMF Technologies · Founder: Zachary Froelicher · Fabric mod for Minecraft Java 26.4**

> **Status: DEVELOPMENT PREVIEW.** It compiles against Minecraft 26.4 + Fabric API 0.169.3 on GitHub
> Actions and the core tests pass there. It has **not been play-tested in a game client yet**. Get the
> jar from the latest green run: Actions → build → Artifacts → `ZMF-Omniverse-Celestial-Genesis-jar`.

## What it does

* Adds 12 new world types, called **"Omniverse - Earth 2026 (…)"**, one for each starting location.
  The default is Williamson, NY. Others: Rochester, New York City, London, Paris, Athens, Giza,
  Tokyo, Sydney, Rio, Dubai and McMurdo. Use the *World Type* button on the Create World screen.
* **ZMF EarthDNA Infinity:** the whole Earth is one continuous Minecraft overworld. It uses a
  sinusoidal projection centred on your start: 1 block = 1 m east-west everywhere, and 1:1
  north-south near the start. Height is true 1:1 from −200 m to +1,200 m and compressed above and
  below that. Details are in [`docs/PROJECTION_AND_TOLERANCES.md`](docs/PROJECTION_AND_TOLERANCES.md).
* **Real data, on demand, per chunk.** Elevation and bathymetry come from AWS Terrain Tiles
  (USGS 3DEP, SRTM, GMTED, ETOPO1, EU-DEM and others). Buildings, roads, rail, runways, lakes,
  rivers, parks, forests and farmland come from **OpenStreetMap** through Overpass. Only the tiles
  under chunks you actually load are fetched. They are cached on disk with a size cap, and the RAM
  cache is bounded too.
* **Terrain:** solid ground with at least 64 blocks of crust and a bedrock floor. Soil, stone,
  deepslate and procedural ores (labelled procedural). Snow lines by latitude. Rocky steep slopes.
  Beaches. Oceans fill to sea level over a real seabed.
* **Buildings:** every mapped footprint in a generated chunk is built. They have walls, windows,
  floors every storey, a door on the longest wall, lit interiors (so no mob spawns) and roofs.
  Heights come from `height` or `building:levels` tags, otherwise from documented per-type
  defaults. These are reconstruction levels 1–2: not architectural replicas.
* **Roads and other transport:** road width comes from tags, lanes or road class. There are
  bridges with decks, tunnels are skipped, plus rail beds, runways and parking areas.
* **Vegetation:** trees are deterministic and placed by land cover and latitude. Trees are not at
  their exact real-world positions. There is also grass, flowers and ferns.
* **Opening cinematic:** about 2 minutes in 5 scenes. An original six-eyed Celestial forms the
  real Earth (drawn from a NOAA GLOBE land mask) and the camera descends to your start
  coordinates. It plays with an original synthesized score and subtitles, and can be skipped.
  It only hands over control once your arrival chunk is loaded. There is a lightweight mode for
  the Low and Ultra-low presets. Preview: `Celestial Genesis cinematic preview.mp4` (rendered
  from the real drawing code).
* **Earth Atlas item:** a landmark directory (31 entries) and a coordinate dial. *Search
  clipboard* takes any place name or coordinates (OSM Nominatim). Fast travel prepares only
  the destination.
* **Celestial Speed Controller item:** Pause, Normal, Accelerated, Celestial, Instant local and
  Adaptive MAX (which adapts to the measured tick time). It also has feature toggles and
  graphics presets (Ultra low 4/3, Low 6/4, Balanced, Cinematic).
* **Geographic Data Manager item:** Offline, On-demand and Low-storage modes. It also sets the
  fallback policy, cache cap, request concurrency, session download limit, explicit regional
  download and a cache clear (worlds are never touched). The performance dashboard shows real
  measured numbers only.
* **F3 debug screen** shows latitude, longitude, real elevation and the persistent geographic
  address. A small HUD shows where you are on Earth.

## New: vehicles and World Kitchen
4 cars and 2 planes with real-scale 3D models, passengers, and flights between cities (e.g. Rochester → Paris).
27 crops, 10 kitchen appliances, 17 prepared ingredients, **100 foods** and **30 drinks** from around the world.
See [`docs/KITCHEN_AND_VEHICLES.md`](docs/KITCHEN_AND_VEHICLES.md).

## Install

1. Install Fabric Loader 0.20.1+ for Minecraft 26.4 and **Fabric API** (0.169.3+26.4).
2. Put `ZMF-Omniverse-Celestial-Genesis-0.1.0-fabric-26.4.jar` into `.minecraft/mods`.
3. Create a world, press **World Type** until you see *Omniverse - Earth 2026 (Williamson, NY)*,
   and play Survival. An internet connection is needed for places that aren't cached yet.

## Build

```
./gradlew build        # compiles against MC 26.4 and runs the EarthDNA core tests (coreTest)
./gradlew coreTest     # core tests only (no Minecraft needed)
./gradlew runClient    # dev client
```

CI (`.github/workflows/build.yml`) builds the jar and then runs a **headless end-to-end smoke
test**. A real dedicated server generates real chunks on every continent from downloaded data,
checks the placed blocks, restarts and verifies persistence. It uploads a PASS/FAIL JSON report.

## Repository map

| Path | What |
|---|---|
| `src/main/java/.../core` | EarthDNA engine: pure Java, testable without Minecraft (projection, data, planner) |
| `src/main/java/.../mc` | Minecraft 26.4 layer: chunk generator, biome source, items, travel, smoke test |
| `src/client/java/...` | Cinematic, Atlas, Controller and Data Manager screens, HUD |
| `src/test/java/...` | 27 core tests (run with `./gradlew coreTest`) |
| `tools/` | Resource generators, Earth mask builder, score synthesizer, cinematic preview harness, benchmark |
| `docs/` | Implementation report, test results, dataset manifest, licences, limitations, future architecture, gameplay guide |

Map data © OpenStreetMap contributors (ODbL). See [`docs/SOURCE_LICENSES.md`](docs/SOURCE_LICENSES.md).
