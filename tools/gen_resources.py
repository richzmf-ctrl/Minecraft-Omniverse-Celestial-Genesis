#!/usr/bin/env python3
"""Generates the data/asset JSON for ZMF Omniverse from vanilla 26.4 data (misode/mcmeta 26.4-data branch).
Usage: python3 tools/gen_resources.py <dir-with-vanilla-json>
"""
import json, os, sys, copy
VAN = sys.argv[1]
ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources')
NS = 'zmf_omniverse'

def w(path, obj):
    p = os.path.join(ROOT, path); os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w') as f: json.dump(obj, f, indent=2); f.write('\n')

def van(name): return json.load(open(os.path.join(VAN, name)))

# --- biomes: vanilla climate/colours/spawns, but NO features, carvers or structures
for ours, src in [('earth_polar', 'snowy_plains'), ('earth_boreal', 'taiga'), ('earth_temperate', 'plains'),
                  ('earth_subtropical', 'savanna'), ('earth_tropical', 'jungle')]:
    b = van(f'biome/{src}.json'); b['features'] = []; b['carvers'] = []
    w(f'data/{NS}/worldgen/biome/{ours}.json', b)

# --- dimension type: vanilla overworld, maximum height range -2032..2031
dt = van('dimension_type/overworld.json')
dt['min_y'] = -2032; dt['height'] = 4064; dt['logical_height'] = 4064
dt.setdefault('attributes', {})['minecraft:visual/cloud_height'] = 1260.33
w(f'data/{NS}/dimension_type/earth_2026.json', dt)

# --- world presets: one per starting location (block 0,0 = this coordinate)
PRESETS = [
 ('earth_williamson', 'Williamson, NY', 43.2237, -77.1864),
 ('earth_rochester', 'Rochester, NY', 43.1566, -77.6088),
 ('earth_new_york', 'New York City', 40.7580, -73.9855),
 ('earth_london', 'London', 51.5074, -0.1278),
 ('earth_paris', 'Paris', 48.8566, 2.3522),
 ('earth_athens', 'Athens', 37.9715, 23.7257),
 ('earth_giza', 'Giza, Egypt', 29.9792, 31.1342),
 ('earth_tokyo', 'Tokyo', 35.6812, 139.7671),
 ('earth_sydney', 'Sydney', -33.8568, 151.2153),
 ('earth_rio', 'Rio de Janeiro', -22.9711, -43.1822),
 ('earth_dubai', 'Dubai', 25.1972, 55.2744),
 ('earth_mcmurdo', 'McMurdo, Antarctica', -77.8463, 166.6682),
]
normal = van('world_preset/normal.json')
lang = {}
tag = []
for pid, name, lat, lon in PRESETS:
    p = copy.deepcopy(normal)
    p['dimensions']['minecraft:overworld'] = {
        'type': f'{NS}:earth_2026',
        'generator': {
            'type': f'{NS}:earth',
            'origin_latitude': lat, 'origin_longitude': lon, 'origin_name': name,
            'biome_source': {'type': f'{NS}:earth_latitude', 'origin_latitude': lat,
                             'polar': f'{NS}:earth_polar', 'boreal': f'{NS}:earth_boreal',
                             'temperate': f'{NS}:earth_temperate', 'subtropical': f'{NS}:earth_subtropical',
                             'tropical': f'{NS}:earth_tropical'}}}
    w(f'data/{NS}/worldgen/world_preset/{pid}.json', p)
    tag.append(f'{NS}:{pid}')
    lang[f'generator.{NS}.{pid}'] = f'Omniverse - Earth 2026 ({name})'
    lang[f'generator.{NS}.{pid}.info'] = f'Real-world Earth. You start at {name} ({lat}, {lon}).'
w('data/minecraft/tags/worldgen/world_preset/normal.json', {'replace': False, 'values': tag})

lang.update({
 'itemGroup.zmf_omniverse': 'ZMF Omniverse',
 f'item.{NS}.earth_atlas': 'Earth Atlas',
 f'item.{NS}.celestial_controller': 'Celestial Speed Controller',
 f'item.{NS}.geographic_data_manager': 'Geographic Data Manager',
 f'subtitles.{NS}.celestial_genesis_score': 'Celestial Genesis score',
 f'biome.{NS}.earth_polar': 'Earth - Polar', f'biome.{NS}.earth_boreal': 'Earth - Boreal',
 f'biome.{NS}.earth_temperate': 'Earth - Temperate', f'biome.{NS}.earth_subtropical': 'Earth - Subtropical',
 f'biome.{NS}.earth_tropical': 'Earth - Tropical',
})
w(f'assets/{NS}/lang/en_us.json', lang)

for item in ['earth_atlas', 'celestial_controller', 'geographic_data_manager']:
    w(f'assets/{NS}/items/{item}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:item/{item}'}})
    w(f'assets/{NS}/models/item/{item}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{item}'}})

w(f'assets/{NS}/sounds.json', {'celestial_genesis_score': {'sounds': [{'name': f'{NS}:music/celestial_genesis', 'stream': True}], 'subtitle': f'subtitles.{NS}.celestial_genesis_score'}})
print('resources generated:', len(PRESETS), 'presets')
