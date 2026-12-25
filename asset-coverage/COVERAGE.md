# Asset coverage, version 0.1.0

Counted from the texture files in the Minecraft 26.4.1 client. Regenerate with `generate_assets.sh`.

| Vanilla asset group | Total | RealityCraft | Vanilla fallback |
|---|---|---|---|
| Block textures | 1322 | 394 (29.8%) | 928 |
| Item icons | 836 | 0 | 836 |
| Entity textures | 746 | 0 (players use a new 3D model instead) | 746 |

How the 394 block textures were made:

| Kind | Count | Meaning |
|---|---|---|
| Fully customised | 174 | Designed individually for that block |
| Procedurally generated | 192 | Made by a shared material recipe with its own colours and seed |
| Shared material | 28 | Reuses another RealityCraft texture |

Items that show a block (planks, stone and so on) use the new block texture automatically.

No texture is missing: everything not listed above keeps its original Minecraft texture.

## RealityCraft content

* Christmas blocks and items: 135
* Furniture blocks: 42

## Largest groups still using vanilla textures

`*` stands for a colour, wood type or copper stage.

* `*_bed_foot_east`: 16
* `*_bed_foot_south`: 16
* `*_bed_foot_up`: 16
* `*_bed_foot_west`: 16
* `*_bed_head_east`: 16
* `*_bed_head_up`: 16
* `*_bed_head_west`: 16
* `*_candle`: 16
* `*_candle_lit`: 16
* `*_glazed_terracotta`: 16
* `*_shulker_box`: 16
* `*_door_bottom`: 13
* `*_door_top`: 13
* `*_hanging_sign`: 13
* `*_shelf`: 13
* `*_sign`: 13
* `*_trapdoor`: 13
* `*_sapling`: 9
* `*_chiseled_copper`: 3
* `*_copper_bars`: 3
* `*_copper_bulb`: 3
* `*_copper_bulb_lit`: 3
* `*_copper_bulb_lit_powered`: 3
* `*_copper_bulb_powered`: 3
* `*_copper_chain`: 3
* `*_copper_door_bottom`: 3
* `*_copper_door_top`: 3
* `*_copper_grate`: 3

The full lists are in `vanilla_block_textures.txt` and `block_texture_kinds.json`.
