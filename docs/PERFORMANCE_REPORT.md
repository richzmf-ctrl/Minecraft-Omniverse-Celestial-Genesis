# Performance report (v0.1.0)

## Measured (this environment: 2-core Linux container, Java 21, no GPU)
EarthDNA chunk planner benchmark (`tools/bench/PlanBench.java`, synthetic Williamson fixtures):

    planned 400 chunks in 0.21s -> 1900.0 chunks/s wall, avg CPU 0.49 ms/chunk, cores=2

This measures geographic planning only (data already cached, light fixture). It does **not**
include writing blocks into Minecraft chunks, lighting, rendering or network time.

Offline cinematic render of the real drawing code: 1,441 frames at 1280x720 in 21 s (Java2D,
CPU). This says nothing about in-game FPS.

## Not measured
* In-game FPS / TPS / ms per tick on any PC, including the GT 1030 target. **No FPS is guaranteed.**
* Real-world download sizes per city (typical z15 OSM tile: hundreds of KB in suburbs, several MB in dense downtowns; elevation tile: ~50–150 KB). These are estimates, not measurements.
* The dashboard (Controller → Performance) shows live measured values once the mod runs.

## Design choices for low-end hardware
* Generation never runs on the server thread. Network and CPU work happen on bounded worker pools, and Adaptive MAX backs off when the measured tick time goes above 45 ms.
* RAM caches are bounded (48 elevation tiles ≈ 12 MB, 32 OSM tiles). The disk cache has a cap with LRU eviction.
* Empty sky above the terrain costs almost nothing (empty chunk sections). Deep-ocean columns are the most expensive to write.
* The cinematic's lightweight mode (Low / Ultra low) halves the star, particle and planet resolution.
