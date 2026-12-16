# Future expansion architecture

`core/omni/OmniverseHierarchy` defines the spatial chain
OMNIVERSE › MULTIVERSE › UNIVERSE › GALAXY › STAR SYSTEM › PLANET/REALM › REGION › CHUNK › BUILDING › HOUSEHOLD › CHARACTER
with stable path ids (e.g. `omniverse:zmf/multiverse:prime/universe:local/galaxy:milky_way/star_system:sol/planet_or_realm:earth_2026`).

* **Bodies** (`Body`): planets, moons and realms carry `measured()` (science versus labelled design assumption), a radius, and a `FramePosition` in SI metres relative to a parent frame. Astronomical distances are never stored as block coordinates.
* **One body = one dimension + one generator.** Earth uses `zmf_omniverse:earth` with a `GeoProjection`. The Moon and Mars would reuse the same planner with a different radius and elevation source (NASA PDS/LOLA, MOLA). Their `GeoAddress` planet field already exists.
* **Space** (v0.3+): an orbital view or transfer layer driven by JPL Horizons/SPICE ephemerides. Travel between bodies is a `TravelLink`; no block-built light-years.
* **Realms** (`measured=false`): procedural or hand-authored generators. Any "1:1" claim is replaced by a stated design scale.
* **Multiverse:** a reality id prefixes every address (`GeoAddress.reality`). Realities stay unloaded until visited. Earth 2026 "prime" is never modified by forks.
* Status in v0.1.0: interfaces plus a registry only. Earth 2026 is the single implemented body.
