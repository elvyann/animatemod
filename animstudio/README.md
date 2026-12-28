# Anim Studio (Fabric, Minecraft Java 26.2)

## Build
Needs JDK 25 and internet: `./gradlew build` (Windows: `gradlew.bat build`).
Use `build/libs/animstudio-0.1.0.jar`. Or push this folder to a GitHub repo and download the jar from the Actions tab.
Put the jar and Fabric API in your `mods` folder.

## Use (world with cheats on)
1. Press K, type a player name (for the skin), click Summon, close the screen.
2. Aim at the mannequin (or a mob) from close up, press K, click Add aimed. Add near adds everything within 12 blocks.
3. Pick an actor, then a part.
4. Click the timeline to set the time, then drag a value on the right. A keyframe is made automatically.
5. Drag orange keyframes to move them. Scroll to see more parts or tracks.
6. Space plays in the editor, J plays with the editor closed.
7. Group: click the o beside actors to make them *. Editing one * actor's part edits that part on all * actors.

## Limits in this version
- The animation is visual and only on your screen (hitboxes don't move). Fine for singleplayer videos.
- Vanilla models have no elbows or knees.
- One scene, saved to config/animstudio/scene.json.
