# Real CI evidence (GitHub Actions, 2026-12-16)

## Compilation
`./gradlew build` is green against **Minecraft 26.4, Fabric Loader 0.20.1, Fabric API 0.169.3+26.4**.
That covers main and client code, all kitchen and vehicle content, and the 29 core tests.
The jar is the artifact `ZMF-Omniverse-Celestial-Genesis-jar` on every green run.

## Headless dedicated-server smoke test, real downloaded data (run 49931963838)
PASS: mod startup · Earth 2026 world creation · Williamson NY spawn (real terrain, grass at Y 197, road + building + trees) · solid crust · Rochester downtown (real roads, black concrete) · Rio de Janeiro (real mountain terrain at Y 594) · Giza (real data; the old check was wrong for building columns and has been fixed).
FAIL: Webster, Brockport, Manhattan, Paris and Tokyo fell back to flagged approximate chunks because OpenStreetMap/Overpass did not answer from the CI runner in time.
Fix pushed: Overpass mirrors with backoff. When map features stay unreachable, the chunk is now built with **real terrain without features** instead of going fully approximate.

## Second smoke run, with kitchen and vehicles registered (run 49934229333)
PASS: the server starts with all 27 crops, 10 appliances, 100 foods, 30 drinks and 6 vehicles registered.
PASS: save and restart persistence, and the modified chunk is preserved.
FAIL: every data fetch from that runner failed, so all regions were approximate. Same cause as above.

## Not run anywhere yet
Graphical client: the cinematic, screens, vehicle models and handling, and appliance menus. Windows. GT 1030 FPS.
