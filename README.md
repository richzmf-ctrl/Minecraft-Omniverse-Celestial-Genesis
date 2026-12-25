# RealityCraft 0.1.1: Big Brother Update

A ZMF Technologies production. Fabric mod for Minecraft Java Edition 26.4.1.

RealityCraft gives Minecraft realistic materials, human player characters made from your Minecraft skin, and a full Christmas: decoratable trees, presents, decorations, furniture, food, winter atmosphere and a photo mode, and a reality show with computer-played houseguests. It works offline and needs no shader pack.

## Install

1. Install Fabric Loader 0.20.1 or newer for Minecraft 26.4.1 from fabricmc.net.
2. Download Fabric API 0.170.1+26.4.1 or newer (a 26.4.1 build).
3. Put the Fabric API file and `realitycraft-0.1.1-big-brother-update-mc26.4.1.jar` in the `mods` folder. Remove the 0.1.0 file. On Windows: press Win+R and type `%appdata%\.minecraft\mods`.
4. Start the Fabric profile in the Minecraft Launcher.

Back up a world before you open it with a new mod for the first time.

## Keys

| Key | Action |
|---|---|
| K | RealityCraft menu |
| J | Reality show |
| H | Photo mode |
| F9 | Performance dashboard |

## First steps

* Search "Christmas" in the creative inventory, or use the recipe book.
* Place a tree and right-click it to choose a design, lights and size. Hold an ornament and right-click a branch to hang it. Sneak and right-click with an empty hand to take one off.
* Place a gift box, fill it, then sneak and right-click to wrap it. Presents can wait for Christmas Eve or Christmas Day.
* Menu > Character: make your avatar, or let it follow your skin.
* Menu > Performance > Start test finds the best profile for your computer.

## The reality show

Press J, name your series, and choose to compete or host.

* The house and its competition yard are built in a small world of their own. Nothing in your world changes. "Leave the set" takes you back to where you were.
* Six to sixteen houseguests, each with a personality, friends, enemies and secret alliances, nominate, compete for the veto and vote.
* Six competitions: Hang Tight, Yard Dash and Token Hunt in the yard; House History, Signal and Buzz In on a screen.
* Compete: right-click houseguests to talk, make alliances, campaign or spread rumours.
* Host: read the cue cards, pick competitions, trigger twists and send people on secret missions.
* Every finished season is kept in the series history, and its best players can return for an all-stars season.

## Servers

* The server has RealityCraft and Fabric API: everything works, and avatars, trees and presents are shared.
* The server does not have it: textures, avatars and photo mode still work on your side. The mod's blocks are not available there. This mode has not been tested yet.

Server rules are in `config/realitycraft/server.properties`.

## Build it yourself

You need JDK 25. On Windows run `gradlew.bat clean build`. The JAR appears in `build/libs`.

* `gradlew coreTest`: plain Java tests
* `gradlew runGameTest`: server tests
* `gradlew runClientGameTest`: starts a client, builds a Christmas scene and takes screenshots
* `generate_assets.sh`: rebuilds all textures, models and sounds (Python and ffmpeg needed)

More: [known issues](documentation/KNOWN_ISSUES.md), [performance](documentation/PERFORMANCE.md), [compatibility](documentation/COMPATIBILITY.md), [test results](documentation/TEST_RESULTS.md), [asset coverage](asset-coverage/COVERAGE.md).

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.
