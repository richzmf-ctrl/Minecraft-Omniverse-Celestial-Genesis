# Test results, version 0.1.1

The tests run on GitHub Actions (Ubuntu 24.04, Java 25) for every change. The JAR in `releases/` is only written when the build and all three test jobs succeed.

## Build

`gradlew build`: successful.

## Plain Java tests: 17 of 17 passed

* 600 full reality show seasons finish by the rules
* a saved season continues exactly the same
* damaged show files are rejected without a crash
* quiz questions have one right answer
* series history and all-stars
* avatar text round trip and rejection
* tree text round trip for every preset and size
* tree text rejects bad input
* random text never crashes the decoders
* tree attachment points
* tree meshes stay inside their budget
* skin analysis
* every avatar option builds a valid mesh and texture
* gift locks
* optimisation wizard picks the best profile that held the target
* frame statistics
* config survives damage

## Server tests in Minecraft 26.4.1: all passed

The game reports 16 required tests. 15 of them are RealityCraft's:

* Every block can be placed and drops something
* Every item has a recipe
* Seventy five christmas entries
* Tree fills its cells and comes down whole
* Decorations survive save and load
* Ornaments are neither created nor lost
* Bad tree requests are ignored
* Tree can be resized
* Present opens once for its recipient
* Broken present keeps its contents exactly once
* Open box spills once and rejects bad wrapping
* Hoppers cannot empty a wrapped present
* Furniture stores switches and seats
* Vanilla redstone still works next to decorations
* Avatars are validated and stored

## Client test in Minecraft 26.4.1: passed

A real client starts, builds the Christmas and reference scenes, then plays the show: it starts a season, competes on the wall, in the race and in the token hunt, opens the three screen competitions, finishes the season, hosts a second one with returning players, leaves the set, and closes and reopens the world in the middle of the season. It takes about 70 screenshots. The screenshots were checked by eye. The renderer was Vulkan with a software driver.

## Not tested

* Windows 10 and 11
* A GeForce GT 1030 or any other real graphics card, so there are no frame rate results
* Two or more real players on one server
* Joining a server that does not have the mod
* Sound playback (the test machine has no audio device)
* Sodium, Iris and other mods
* Long play sessions
