# Geographic coverage report

| Area | Elevation | Features (OSM) | Notes |
|---|---|---|---|
| All continents and islands between 85.05°S and 85.05°N | Yes (Terrain Tiles) | Yes (where mapped) | One continuous planet |
| Oceans (all five) | Yes (mostly ETOPO1, coarse) | n/a | Water to sea level, real-ish seabed, vertically compressed below −200 m |
| Arctic Ocean north of 85.05°N | Clamped to the 85.05° row | No | Documented gap |
| Antarctica south of 85.05°S | Clamped | No (OSM requests are limited to ±84°) | Documented gap |
| USA (incl. Williamson / Wayne County / Rochester / Webster / Brockport) | 3DEP-derived tiles at z13 (~14 m/px) | Yes | The NY LiDAR and 1 m 3DEP products are not used yet |
| Within ±84° latitude | – | Buildings, roads, rail, runways, parking, water, land cover | Relations > 1° (water > 6°) skipped |
| Seam (antimeridian of the start) | – | – | Bedrock edge beyond the projected planet |

Coverage was verified by the code paths and unit tests only. The real-data verification per
continent is the CI smoke test (not run yet).
