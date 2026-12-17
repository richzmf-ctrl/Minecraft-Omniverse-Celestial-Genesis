# Changelog — Minecraft Omniverse: Celestial Genesis (ZMF Technologies)

## 0.1.2 — Architecture of Humanity (branch `dev/0.1.2`)
- ArchitectureDNA V2: building use from real mapped places inside each footprint (school, church, hospital, shop, restaurant, cinema, government, hotel ...), size-based estimates clearly tagged `zmf:estimated`; procedurally furnished interiors (bedrooms, kitchens, bathrooms, living/dining rooms, offices, classrooms, retail floors, restaurants, wards, storage).
- Fix: OpenMapTiles multipolygon buildings shared one tag map, so one mapped place could relabel a whole group of buildings.
- BotanicalDNA V1: 30 garden plants (27 new crops + basil, mint, garlic), compact persistent planting records, four growth modes (real time / Minecraft / accelerated / Celestial), moisture, sunlight, health, compost, watering can, garden soil, gardening journal; unloaded gardens catch up from elapsed time.
- Herbal preparation: drying rack (30 dried herbs), mortar and pestle (8 symbolic blends), witchcraft workstation (spell bottle, sachet, herb bundle, herb-dressed candle), 5 herbal teas for the tea kettle.
- WitchcraftDNA V1 + SpellCreator V1: Spell Creation Table, Book of Shadows (spells, folders, journal, history, herbs), 5 starter spells, 14 fictional effects, ingredients/tools/place/moon/cooldown/ritual time, cast by spoken or typed incantation (fuzzy matching) or button, AI companions join rituals. Tarot, oracle, pendulum (entertainment only), crystal folklore, Ritual Calendar (real Moon phases, solstices, equinoxes).
- LivingStores V1: real OpenStreetMap shops near you, fictional stores anywhere, 11 store types, virtual wallet ($500 start), stock with daily restock, atomic purchases, receipts, AI employees told only the real stock.
- Homes: Earth Property Deed (claim, go home, named rooms, household, invite AI humans, fictional families).
- HumanCreator V2: 20+ appearance/life traits, locally generated original skins, reference-photo colour hints, templates, duplicates, households, "inspired by" labelling.
- VoiceDNA V1 + ProximityConnect V1: push-to-talk (hold V or tap the device), local speech-to-text (Windows built-in or whisper.cpp server), local text-to-speech (Windows built-in voices or Piper), per-character voice profiles, pronunciation dictionary, spatial volume/pan, one speaker at a time, optional subtitles. Microphone audio is never kept.
- Population tiers: bodies near you, abstract records elsewhere, activity by time of day, elapsed-time memories.
- Storage and Performance Manager: measured FPS/tick/RAM/chunks/humans/AI latency/downloads, cache presets (128 MB to 2 GB), priority profiles, auto-adapt.
- RealitySkin V1.1: 38 original textures per pack; Classic, Potato, Lite, Balanced, Ultra, Cinematic presets.
- Fixes: World Kitchen appliance loot tables used a pre-26.4 condition format (appliances dropped nothing when broken).
- More precise lunar phase times (main perturbation terms).

## 0.1.1 — Genesis Refined (branch `dev/0.1.1`)
OpenFreeMap vector tiles (real towns instead of flat chunks), 1:1 travel realism, Observatory sky, Celestial model, LivingHuman AI, RealitySkin V1.

## 0.1.0 — The Creation of Earth (`main`)
Earth 2026 world type, Celestial cinematic, streaming, atlas, World Kitchen, vehicles.
