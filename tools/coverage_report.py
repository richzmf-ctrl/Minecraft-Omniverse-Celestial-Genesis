"""Writes asset-coverage/COVERAGE.md from the lists of vanilla textures and what the generator made."""
import collections, json, os, re
R = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../asset-coverage/'); L = lambda f: open(R + f).read().split()
B, I, E = L('vanilla_block_textures.txt'), L('vanilla_item_textures.txt'), L('vanilla_entity_textures.txt'); K = json.load(open(R + 'block_texture_kinds.json')); D = json.load(open(R + 'item_textures_done.json')); C = json.load(open(R + 'content.json')); n = collections.Counter(K.values()); miss = [x for x in B if x not in K]
strip = lambda x: re.sub(r'^(white|orange|magenta|light_blue|yellow|lime|pink|gray|light_gray|cyan|purple|blue|brown|green|red|black|acacia|oak|birch|spruce|jungle|dark_oak|mangrove|cherry|pale_oak|poplar|bamboo|crimson|warped|exposed|weathered|oxidized)_', '*_', x)
top = lambda l: '\n'.join(f'* `{k}`: {v}' for k, v in collections.Counter(map(strip, l)).most_common(24))
itm = [('*_spawn_egg' if x.endswith('spawn_egg') else '*_pottery_sherd' if 'sherd' in x else 'clock_* and compass_*' if re.match(r'(clock|compass|recovery_compass)_\d', x) else 'music_disc_*' if x.startswith('music_disc') else '*_smithing_template' if 'template' in x else strip(x)) for x in I if x not in D]
open(R + 'COVERAGE.md', 'w').write(f'''# Asset coverage, version 0.1.1

Counted from the texture files in the Minecraft 26.4.1 client. `generate_assets.sh` rebuilds this report.

| Vanilla asset group | Total | RealityCraft | Vanilla fallback |
|---|---|---|---|
| Block textures | {len(B)} | {len(K)} ({len(K) * 100 / len(B):.1f}%) | {len(miss)} |
| Item icons | {len(I)} | {len(D)} ({len(D) * 100 / len(I):.1f}%) | {len(I) - len(D)} |
| Entity textures | {len(E)} | 0 (players and houseguests use a new 3D model) | {len(E)} |

Version 0.1.0 had 394 block textures and no item icons.

How the {len(K)} block textures were made:

| Kind | Count | Meaning |
|---|---|---|
| Fully customised | {n['custom']} | Designed for that block or block family |
| Procedurally generated | {n['procedural']} | Made by a shared material recipe with its own colours and seed |
| Shared material | {n['shared']} | Reuses another RealityCraft texture |

Items that show a block use the new block texture automatically. No texture is missing: everything else keeps its original Minecraft texture.

## RealityCraft content

* Christmas blocks and items: {len(C['christmas_entries'])}
* Furniture blocks: {len(C['furniture'])}
* Reality show props: {C.get('show', 0)}

## Largest block groups still vanilla

`*` stands for a colour, wood type or copper stage.

{top(miss)}

## Largest item groups still vanilla

{chr(10).join(f"* `{k}`: {v}" for k, v in collections.Counter(itm).most_common(16))}
''')
print('coverage', len(K), len(B), len(D), len(I))
