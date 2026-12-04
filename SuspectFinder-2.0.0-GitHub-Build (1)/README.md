# SuspectFinder 2.0.0

A small client-side Fabric source project inspired by chunk clue/radar tools.

## Controls
- **O**: scan a 13x13 area around you.
- **P**: list saved findings.
- Findings are stored at `config/suspectfinder/findings.json`.

## What it scores
- Chests, barrels and shulker boxes: 8 points each.
- Furnaces, smokers, blast furnaces, hoppers and brewing stands: 2 points each.
- A chunk is reported at 12 points or more.

## Limitations and fair-use
This is a heuristic, not a hidden-base detector. Shops, public builds and ordinary storage can score highly.
It only inspects block entities present in chunks already loaded by the client and never requests unloaded chunks.
It cannot reveal blocks or block entities the server has not sent to the client, and does not bypass server protections.
Check DonutSMP rules before using client-side scanning tools.

## Build
Requires JDK 25 and Gradle 9.6+.
Run `gradle build`. The jar should be generated under `build/libs/`.
This is source code, not a precompiled or tested jar. Confirm the Minecraft/Fabric versions used by your Dawn profile.


## Build automatically on GitHub (no local Java/Gradle setup)

1. Create a new empty repository on GitHub.
2. Upload **all files and folders** from this project, including the hidden `.github` folder.
3. Open the repository's **Actions** tab.
4. Select **Build SuspectFinder** and click **Run workflow** (or push to `main`/`master`).
5. When the run finishes successfully, open the run and download the artifact named `suspectfinder-fabric-1.0.0`.
6. Inside the downloaded artifact, use the main mod JAR (not the `-sources.jar`) in your Minecraft profile's `mods` folder.

GitHub Actions can only produce a usable JAR if the source compiles successfully. Check the Actions log for any build errors. This project has not been compiled or tested here.
