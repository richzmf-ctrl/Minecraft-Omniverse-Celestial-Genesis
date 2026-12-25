# Asset coverage, version 0.1.1

Counted from the texture files in the Minecraft 26.4.1 client. `generate_assets.sh` rebuilds this report.

| Vanilla asset group | Total | RealityCraft | Vanilla fallback |
|---|---|---|---|
| Block textures | 1322 | 702 (53.1%) | 620 |
| Item icons | 836 | 222 (26.6%) | 614 |
| Entity textures | 746 | 0 (players and houseguests use a new 3D model) | 746 |

Version 0.1.0 had 394 block textures and no item icons.

How the 702 block textures were made:

| Kind | Count | Meaning |
|---|---|---|
| Fully customised | 471 | Designed for that block or block family |
| Procedurally generated | 198 | Made by a shared material recipe with its own colours and seed |
| Shared material | 33 | Reuses another RealityCraft texture |

Items that show a block use the new block texture automatically. No texture is missing: everything else keeps its original Minecraft texture.

## RealityCraft content

* Christmas blocks and items: 135
* Furniture blocks: 42
* Reality show props: 8

## Largest block groups still vanilla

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
* `*_shulker_box`: 16
* `*_hanging_sign`: 13
* `*_shelf`: 13
* `*_sign`: 13
* `*_copper_bars`: 3
* `*_copper_chain`: 3
* `*_copper_lantern`: 3
* `*_lightning_rod`: 3
* `*_roots_pot`: 2
* `anvil`: 1
* `anvil_top`: 1
* `attached_melon_stem`: 1
* `attached_pumpkin_stem`: 1
* `azalea_plant`: 1
* `azalea_side`: 1

## Largest item groups still vanilla

* `clock_* and compass_*`: 128
* `*_spawn_egg`: 89
* `*_pottery_sherd`: 23
* `music_disc_*`: 23
* `*_smithing_template`: 19
* `*_bundle`: 16
* `*_bundle_open_back`: 16
* `*_bundle_open_front`: 16
* `*_cushion`: 16
* `*_harness`: 16
* `*_door`: 13
* `*_hanging_sign`: 13
* `*_sign`: 13
* `*_boat`: 10
* `*_chest_boat`: 10
* `*_copper_chain`: 3
