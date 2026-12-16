# Geographic dataset manifest — v0.1.0

**Honesty note:** v0.1.0 is **not** pinned to a single reproducible 2026 snapshot. Elevation comes
from a static tiled dataset. OpenStreetMap is queried live, so each tile reflects OSM on the day it
was downloaded (the cache file's modification time). Pinning is planned (see the bottom of this
file).

| Dataset | Used for | Release / date | Source URL | Coverage | Resolution | Licence | Checksum | CRS / vertical datum | Confidence |
|---|---|---|---|---|---|---|---|---|---|
| AWS Open Data **Terrain Tiles** (Terrarium PNG, zoom 13) | Land elevation + ocean bathymetry | Static set maintained by Mapzen/Tilezen (Linux Foundation); merges sources of different dates (ETOPO1 2009, SRTM 2000, GMTED2010, 3DEP, EU-DEM …). **Not a 2026 observation.** | https://registry.opendata.aws/terrain-tiles/ (s3://elevation-tiles-prod) | Global to ±85.05° (Web Mercator) | ~19 m/px at equator, ~14 m at 43°N; bathymetry mostly ETOPO1 (~1.8 km) | Multiple; attribution required (see SOURCE_LICENSES.md) | Per tile; not recorded in v0.1 | EPSG:3857 tiles; metres relative to the source's mean sea level (mixed vertical datums) | High for land shape, medium for absolute height, low for fine bathymetry |
| **OpenStreetMap** via Overpass API (z15 tiles) | Buildings, roads, rail, runways, parking, lakes, rivers, land cover | Live at download time (2026-12+) | https://overpass-api.de/api/interpreter | Global | Vector (mapped geometry) | ODbL 1.0 | Per tile; not recorded in v0.1 | WGS84 | High geometry; heights mostly estimated |
| OSM **Nominatim** | Atlas search only | Live | https://nominatim.openstreetmap.org | Global | – | ODbL 1.0 | – | WGS84 | – |
| NOAA **GLOBE** via `global-land-mask` 1.0.0 | Cinematic globe only (720×360 land fraction) | GLOBE 1999; package 2019 | https://github.com/toddkarin/global-land-mask | Global | 0.5° (from 1 km) | Package MIT; GLOBE public domain (NOAA) | `landmask_720x360.png` SHA-256 `6d6b82c07369453a95454d4469fdf4ae9f37d2bb769bc36770269e05c878cb4a` | Equirectangular | Visual only |

## Required sources from the spec that are NOT integrated in v0.1.0

Copernicus DEM GLO-30, USGS 3DEP 1 m / LiDAR (direct), GEBCO 2026, NOAA ETOPO 2022 (direct),
OSM planet/Geofabrik PBF (offline packs), OSM land polygons, Overture Maps 2026-11-18.0,
Microsoft Global ML Building Footprints, ESA WorldCover, Google Dynamic World, HydroRIVERS,
HydroLAKES, UNESCO list, NY State GIS/LiDAR.

**Pinning plan (v0.2):** switch features to Overture `2026-11-18.0` (or newer) GeoParquet with
spatial filtering, elevation to Copernicus GLO-30 COG range reads plus GEBCO 2026, and record
SHA-256 for every cached tile in a world-level manifest.

## Bundled original assets

* `sounds/music/celestial_genesis.ogg`: original synthesized score (tools/make_score.py). SHA-256 `608862401dd5587ec9a5e88b794c87590535c588a93d606b9b66a0bfd148a96e`.
