# Test results — v0.1.0 (2026-12-16)

Nothing here is fabricated. **NOT RUN** means it was not executed.

## Where the tests ran

* **Here (Linux, Java 21, no Minecraft, no access to geographic servers):** the EarthDNA core suite ran (27/27 pass). An offline render of the cinematic's real drawing code also ran.
* **Not run yet:** anything that needs Minecraft 26.4, real downloads or a GPU. The CI `smoke-test` job (`.github/workflows/build.yml`) is designed to cover criteria 1, 2, 6, 8–13 and 22–28 (real data, real chunk pipeline) and 32/39 (restart). It needs the GitHub repository to exist.

## The 41 acceptance criteria (Section 32)

| # | Criterion | Result | Evidence / reason |
|---|---|---|---|
| 1 | Independent Minecraft mod startup | **NOT RUN** | Needs Minecraft 26.4; blocked here. CI smoke-test job records it. |
| 2 | Omniverse Earth 2026 world creation | **NOT RUN** | CI smoke-test job (dedicated server, level-type zmf_omniverse:earth_williamson). |
| 3 | Celestial opening cinematic | **NOT RUN (in game)** | Offline render of the REAL drawing code via a stub harness: all 5 scenes render (preview video). Not run inside Minecraft. |
| 4 | Cinematic skipping | **NOT RUN** | Skip button + Esc implemented; untested in game. |
| 5 | Celestial model rendering | **FAIL** | No 3D Celestial model exists in v0.1. The Celestial is a 2D animated figure inside the cinematic. |
| 6 | Actual geographic terrain generation | **PASS (fixtures) / NOT RUN (real data)** | Core integration tests run the real loading + planning code on synthetic tiles. Real downloads were blocked here. |
| 7 | Worldwide geographic addressing | **PASS** | Round trip at 100,000 random points, poles, date line; quadkey addresses. |
| 8 | Real elevation outside the initial region | **NOT RUN** | Needs real downloads (CI smoke test covers 13 regions). |
| 9 | Mountain generation | **NOT RUN** | Vertical mapping tested (Everest -> Y 1990). Real terrain: CI. |
| 10 | Hills and valleys | **NOT RUN** | Needs real data. |
| 11 | Solid 32-block terrain | **PASS (fixtures)** | 64 solid blocks + bedrock floor verified in the plan. In-game: CI. |
| 12 | Ocean water | **PASS (fixtures)** | Water to sea level over a solid seabed. |
| 13 | Actual bathymetric terrain | **PASS (fixtures) / NOT RUN (real)** | Synthetic -40 m seabed placed at the right Y. Real bathymetry: CI. |
| 14 | Connected rivers | **NOT RUN** | River rasterisation implemented; continuity not tested. |
| 15 | Geographic coastlines | **NOT RUN** | Coast = elevation <= 0 m (no OSM land polygons). |
| 16 | Real building footprints | **PASS (fixtures)** | Footprint walls, roof, entrance, interior air verified. |
| 17 | Height-aware buildings | **PASS (fixtures)** | building:levels -> height verified. |
| 18 | Connected roads | **PASS (fixtures, single chunk)** | Width + material verified; cross-chunk continuity not explicitly tested. |
| 19 | Geographic landmark placement | **NOT RUN** | Directory only; landmarks come from OSM footprints. |
| 20 | Vegetation | **PASS (fixtures)** | Forest yields trees, all inside chunk bounds. |
| 21 | Safe geographic travel | **NOT RUN** | Implemented (destination pre-planned, slow falling). |
| 22 | New York regional generation | **NOT RUN** | CI smoke test: Williamson, Rochester, Webster, Brockport, Manhattan. |
| 23 | European regional generation | **NOT RUN** | CI smoke test: Paris. |
| 24 | Asian regional generation | **NOT RUN** | CI smoke test: Tokyo. |
| 25 | African regional generation | **NOT RUN** | CI smoke test: Giza. |
| 26 | South American regional generation | **NOT RUN** | CI smoke test: Rio de Janeiro. |
| 27 | Australian regional generation | **NOT RUN** | CI smoke test: Sydney. |
| 28 | Antarctic regional generation | **NOT RUN** | CI smoke test: McMurdo. South of 85 S the elevation source has no data (documented). |
| 29 | Chunk unloading | **NOT RUN** | Vanilla chunk unloading; nothing in the mod forces chunks. |
| 30 | Geographic cache eviction | **PASS** | Disk LRU eviction under the cap (unit test); RAM caches are bounded LRUs. |
| 31 | No unintended distant downloads | **PASS (offline, partial)** | OFFLINE mode made 0 network requests. Per-chunk tile selection by design; not measured with real traffic. |
| 32 | Preservation of modified chunks | **NOT RUN** | CI smoke test phase 2. |
| 33 | Distant human records without chunk loading | **FAIL** | LivingHumanDNA not implemented in v0.1. |
| 34 | NPC identity restoration | **FAIL** | Not implemented. |
| 35 | Autonomous family persistence | **FAIL** | Not implemented. |
| 36 | CPU-only core AI | **FAIL** | No AI implemented. (Everything that exists runs on the CPU.) |
| 37 | Performance with advanced shaders disabled | **NOT RUN** | No in-game benchmark. Planner benchmark only (see PERFORMANCE_REPORT.md). |
| 38 | Celestial Speed Controller | **PASS (core) / NOT RUN (GUI)** | PAUSE holds generation, NORMAL resumes (unit test). |
| 39 | Save and restart persistence | **NOT RUN** | CI smoke test phase 1 + 2. |
| 40 | Minecraft Java 26.4 Fabric compilation | **NOT RUN** | Blocked here (no access to Mojang/Fabric servers). CI workflow compiles it. |
| 41 | Windows graphical startup | **NOT RUN** | No Windows machine/GPU available. |

Totals: **12 PASS** (all core-level or fixture-level), **5 FAIL** (features not implemented), **24 NOT RUN**.

## Core suite output (`./gradlew coreTest`, run here)

```
PASS  projection: origin maps to block 0,0
PASS  projection: round trip lat/lon <-> block (1e-7 deg) worldwide
PASS  projection: east-west scale is exactly 1 block = 1 m
PASS  projection: north-south scale 1:1 on central meridian, <0.1% error at 100 km
PASS  projection: entire planet fits inside the Minecraft world border
PASS  projection: seam / beyond-pole positions are reported off-planet
PASS  vertical: 1:1 between -200 m and 1200 m, monotonic, Everest & Challenger Deep in range
PASS  address: persistent quadkey address round trip incl. poles & date line
PASS  webmercator: tile math matches reference values
PASS  json: parse + write round trip
PASS  terrarium: PNG decode (R*256+G+B/256-32768) exact
PASS  osm: Overpass way + relation parsing, multipolygon ring assembly
PASS  osm: classification of tags
PASS  buildings: height from tags and documented defaults
PASS  integration (fixtures, OFFLINE): terrain, 64-block crust, bedrock floor
PASS  integration (fixtures, OFFLINE): building footprint walls/roof/door/lights
PASS  integration (fixtures, OFFLINE): road paved at ground level
PASS  integration (fixtures, OFFLINE): lake water level + solid bed
PASS  integration (fixtures, OFFLINE): ocean below sea level with seabed
PASS  integration (fixtures, OFFLINE): forest trees inside chunk bounds
PASS  integration: identical plans across runs (deterministic regeneration)
PASS  offline mode: missing data -> clearly-flagged approximate chunk, no network
PASS  speed controller: PAUSE holds generation, NORMAL resumes it
PASS  disk cache: LRU eviction respects cap
PASS  atlas: coordinate parsing (decimal + N/S/E/W) and Nominatim response parsing
PASS  omniverse hierarchy: stable ids, Earth implemented, others flagged not implemented
PASS  landmarks: every directory entry has id + coordinates or a geocode query
CORE TESTS: 27 passed, 0 failed
```

Test categories are kept separate, as requested:
* **Coordinate tests:** projection, vertical scale, addresses, tile math.
* **Synthetic fixtures:** Terrarium PNGs and Overpass JSON generated in-test and written into the source cache, then loaded by the real code in OFFLINE mode.
* **Actual terrain generation:** ChunkPlanner end to end (fixtures).
* **Real geographic downloads:** NOT RUN here (CI smoke test).
* **Graphical client tests:** NOT RUN.
