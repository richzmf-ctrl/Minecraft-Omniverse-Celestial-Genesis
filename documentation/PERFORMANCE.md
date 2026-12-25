# Performance

## What has been measured

Nothing on a real graphics card yet. The mod was tested on a build server without a GPU, where the processor draws every pixel. Frame rates from there say nothing about your computer, so none are listed here.

**A GeForce GT 1030 has not been tested.** Use Menu > Performance > Start test to get real numbers for your own computer.

## Profiles

These are chosen budgets, not promises.

| Profile | Render distance | Materials | Avatar detail | Particles | Colour look |
|---|---|---|---|---|---|
| Potato | 5 chunks | 64x | medium | minimal | off |
| Low (default) | 7 chunks | 64x | medium | reduced | off |
| Balanced | 10 chunks | 128x | full | full | on |
| High | 14 chunks | 128x | full, longer range | full | on |
| Cinematic | 16 chunks | 128x | full, longest range | full | on |

## Starting point for a GT 1030

1. Give Minecraft 4 GB of memory.
2. Start with Low and run the test with a 30 FPS target.
3. If you need more speed: turn off the colour look first, then lower render distance, then choose Potato.

## The show set

A full cast of sixteen houseguests is the heaviest scene in the mod. On a small graphics card start with 8 to 10 houseguests and the Low profile.

## How it stays light

* Trees draw a few shared meshes. Ornaments are not entities and never tick.
* Avatars use three detail levels and one small texture each. They are made in the background, once.
* The blur used by colour looks runs at 480x270.
* Decorations are ordinary blocks. Only trees, presents, plates and storage use block entities, and none of them tick.
