# Source licences and attribution

## Mod code and original assets
Code, the Celestial design, textures, the cinematic and the synthesized score are original works
for ZMF Technologies. No Marvel or other third-party models, dialogue, music or sound effects are
used. The code licence is the owner's choice (currently "All Rights Reserved"; see LICENSE).

## OpenStreetMap: ODbL 1.0
Map data © OpenStreetMap contributors, available under the Open Database License:
https://www.openstreetmap.org/copyright. The attribution is shown in the Earth Atlas and the mod
description. Chunks generated from OSM data are a "Produced Work". If you distribute a database
extracted from the cache (`zmf_omniverse_cache/osm`), it stays under ODbL (share-alike).
Overpass and Nominatim are volunteer-run services: the mod uses one request per z15 tile (cached),
a max of 2 concurrent requests by default, a real User-Agent, and search only on explicit user
action.

## Terrain Tiles (required attribution, from tilezen/joerd docs/attribution.md)
* ArcticDEM terrain data DEM(s) were created from DigitalGlobe, Inc., imagery and funded under National Science Foundation awards 1043681, 1559691, and 1542736;
* Australia terrain data © Commonwealth of Australia (Geoscience Australia) 2017;
* Austria terrain data © offene Daten Österreichs – Digitales Geländemodell (DGM) Österreich;
* Canada terrain data contains information licensed under the Open Government Licence – Canada;
* Europe terrain data produced using Copernicus data and information funded by the European Union - EU-DEM layers;
* Global ETOPO1 terrain data U.S. National Oceanic and Atmospheric Administration;
* Mexico terrain data source: INEGI, Continental relief, 2016;
* New Zealand terrain data Copyright 2011 Crown copyright (c) Land Information New Zealand and the New Zealand Government (All rights reserved);
* Norway terrain data © Kartverket;
* United Kingdom terrain data © Environment Agency copyright and/or database right 2015. All rights reserved;
* United States 3DEP (formerly NED) and global GMTED2010 and SRTM terrain data courtesy of the U.S. Geological Survey.

Citation: "Terrain Tiles was accessed on [date] from https://registry.opendata.aws/terrain-tiles."

## global-land-mask (cinematic globe)
MIT License © 2019 Todd Karin. Data: NOAA GLOBE (public domain).

## Minecraft / Fabric
Minecraft is © Mojang/Microsoft. The derived biome/dimension JSON in `data/zmf_omniverse` is built
from vanilla 26.4 data by `tools/gen_resources.py`. Fabric Loader and Fabric API are Apache-2.0.
The CI smoke test writes `eula=true` for a throwaway server; running that job means you accept the
Minecraft EULA.
