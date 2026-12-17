#!/usr/bin/env python3
"""Builds a synthetic OpenMapTiles-schema vector tile for the core tests (no real map data)."""
import mapbox_vector_tile as m, os
# Tile-local coords, extent 4096, y-up in the encoder's default (quantize_bounds unset -> geometry in tile space, y flipped by default).
layers = [
 {'name': 'building', 'features': [{'geometry': 'POLYGON((1000 1000, 1200 1000, 1200 1200, 1000 1200, 1000 1000))', 'properties': {'render_height': 30, 'render_min_height': 0}},
                                    {'geometry': 'POLYGON((2500 500, 2510 500, 2510 510, 2500 510, 2500 500))', 'properties': {'render_height': 6}},
                                    {'geometry': 'MULTIPOLYGON(((1500 1500, 1600 1500, 1600 1600, 1500 1600, 1500 1500)),((1700 1500, 1708 1500, 1708 1508, 1700 1508, 1700 1500)))', 'properties': {'render_height': 9}}]},
 {'name': 'transportation', 'features': [{'geometry': 'LINESTRING(0 2000, 4096 2000)', 'properties': {'class': 'primary', 'brunnel': 'bridge'}},
                                          {'geometry': 'LINESTRING(2000 0, 2000 4096)', 'properties': {'class': 'rail'}}]},
 {'name': 'water', 'features': [{'geometry': 'POLYGON((3000 3000, 4096 3000, 4096 4096, 3000 4096, 3000 3000))', 'properties': {'class': 'ocean'}}]},
 {'name': 'landcover', 'features': [{'geometry': 'POLYGON((100 3000, 900 3000, 900 3800, 100 3800, 100 3000),(300 3200, 500 3200, 500 3400, 300 3400, 300 3200))', 'properties': {'class': 'wood', 'subclass': 'forest'}}]},
 {'name': 'poi', 'features': [{'geometry': 'POINT(10 10)', 'properties': {'class': 'cafe', 'subclass': 'cafe', 'name': 'Corner Cafe'}},
                               {'geometry': 'POINT(1100 1100)', 'properties': {'class': 'school', 'subclass': 'school', 'name': 'Fixture High School'}},
                               {'geometry': 'POINT(1550 1550)', 'properties': {'class': 'place_of_worship', 'subclass': 'place_of_worship', 'name': 'Fixture Chapel'}},
                               {'geometry': 'POINT(3500 500)', 'properties': {'class': 'shop', 'subclass': 'garden_centre', 'name': 'Fixture Garden Centre'}}]},
]
data = m.encode(layers)
out = os.path.join(os.path.dirname(__file__), '..', 'src/coreTest/resources/fixtures/openmaptiles_z14.pbf')
open(out, 'wb').write(data)
print(len(data), 'bytes')
