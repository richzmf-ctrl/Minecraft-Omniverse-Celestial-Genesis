# Projection, scale and tolerances

## Horizontal: sinusoidal (equal-area), centred on the start location
x = R · Δλ · cos φ, z = −R · (φ − φ₀), with R = 6,371,008.8 m. Block (0, 0) is the start; north = −Z.

| Property | Value |
|---|---|
| East–west scale | exactly 1 block = 1 m everywhere (tested) |
| North–south scale on the start's meridian | 1:1 (tested to 1e-6) |
| N–S scale error 100 km east/west of the start at 43°N | < 0.1 % (tested) |
| Far side of the planet | strong shear (e.g. 90° away at 43°N the N–S scale is ~1.47) |
| Whole planet inside the world border | yes: max \|x\| = πR ≈ 20,015 km < 29,999,984 (tested) |
| Seam | meridian opposite the start (λ₀ ± 180°); off-planet columns are a bedrock edge |
| Poles | reachable along the start's meridian; extreme distortion near the poles |
| One logical planet | yes: a single continuous overworld, no platforms or teleport partitions |

Because the projection is centred on the start, the start region is near-perfect, and every
world type (start location) is its own projection. Fast travel lands exactly on the requested
coordinate, but places far from the start are sheared. Regional re-centring is the v0.2 plan.

## Vertical
World height Y −2032 … 2031 (the 26.4 maximum of 4,064 blocks). Sea level is Y 63.

| Elevation | Mapping |
|---|---|
| −200 m … +1,200 m | **1 block = 1 m** |
| above +1,200 m | ×0.0950 (Everest 8,849 m → Y 1990) |
| below −200 m | ×0.1718 (Challenger Deep −10,935 m → Y −1981) |

## Source accuracy (not 1 m measurements)
* Elevation: ~19 m/px (z13) Terrain Tiles, bilinearly interpolated to 1 m blocks. Bathymetry is much coarser.
* Building heights: the OSM `height` tag when present; else `building:levels` × 3.2 m + 1; else per-type defaults (house 7.5 m, apartments 14 m, …). Reconstruction level 1–2.
* Lake levels: the OSM `ele` tag, else the minimum terrain height at up to 16 shore vertices. Lakes larger than 4 km use shore vertices near a 2 km grid cell, so levels can differ slightly between distant parts of a huge lake.
* Coastline: where interpolated elevation ≤ 0 m and no OSM land use is mapped.
* Trees, ores, plants and window patterns are procedural and deterministic, not real positions.
* Antarctica south of 85.05°S has no Terrain Tiles coverage: the edge row is clamped.
