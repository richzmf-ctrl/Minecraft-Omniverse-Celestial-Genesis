# Known limitations (v0.1.0)

1. **Not compiled yet against Minecraft 26.4.** The first CI build may show API mismatches that need fixing.
2. Single-player first: Atlas travel, the Controller and the HUD talk to the integrated server directly. On a dedicated server, world generation works but the GUIs only show local data (no networking packets yet).
3. No custom create-world settings screen. The start location is chosen by picking a world type; other settings are in-game or in `config/zmf_omniverse.json`.
4. Data is not pinned to a 2026 snapshot (live OSM). Several required datasets are not integrated (see DATASET_MANIFEST.md).
5. Below-sea-level land with no mapped OSM land use is generated as ocean.
6. No caves. Ores are procedural.
7. Buildings are footprint extrusions (Levels 1–2): flat or simple roofs, no real interiors, no custom landmark blueprints.
8. Roads drape over terrain. No intersections, markings or traffic signals. Rail beds have no rails. Tunnels are omitted.
9. Wildlife comes from vanilla periodic spawning (no spawning at chunk generation).
10. Huge OSM relations larger than 1° (6° for water) are skipped.
11. The cinematic is 2D screen-space. There is no 3D Celestial entity, shaders or voice acting. Subtitles carry the dialogue.
12. No humans, families, AI dialogue, character creator, Eternal Soul, space, realms or multiverse.
13. Overpass and Nominatim are shared public services: heavy exploration can be rate limited. After the fallback timeout (60 s by default), chunks become **flagged approximate flat chunks**, or generation waits if the fallback is set to Pause. Approximate chunks stay as generated once saved.
14. Feature toggles affect only newly generated chunks.
15. FPS and TPS on a GT 1030-class PC have not been measured.

## V0.1.2
See `docs/V0.1.2_ARCHITECTURE_OF_HUMANITY.md` → "Known limitations".
