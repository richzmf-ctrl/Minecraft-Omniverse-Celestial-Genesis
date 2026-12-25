# Compatibility

| Item | State |
|---|---|
| Minecraft 26.4.1 | Built and tested |
| Fabric Loader 0.20.1, Fabric API 0.170.1+26.4.1 | Built and tested |
| Java 25 | Required |
| Minecraft 26.4 and other versions | Not supported |
| Fabric server | Common code and server tests pass on a game test server. A real multiplayer session has not been tested. |
| Vanilla or other servers, visual features only | Designed for, not tested |
| Sodium and Iris | Not tested |
| Windows 10 and 11 | Not tested. The tests ran on Linux. |
| Vulkan renderer | Tested with a software driver |
| OpenGL renderer | Not tested |

RealityCraft adds blocks and items of its own and changes no vanilla block, mob or recipe. If you remove the mod, its blocks and items disappear from the world, so keep a backup.

Version 0.1.1 adds one dimension, `realitycraft:show_set`. It was tested in a new world, also after closing and reopening it. Adding the mod to a world made without it has not been tested, so make a backup first.

If something looks wrong with another graphics mod, switch off Human avatars, Colour look or Materials one at a time in Menu > Graphics.
