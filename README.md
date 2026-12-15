# Commando 2

A landscape Android game built with Java and libGDX. Play four missions offline with either character across three difficulty settings.

![Commando 2 title screen](screenshots/title.png)

## On the Pixel 8 emulator

| Mission 1 · Village | Mission 2 · City |
| --- | --- |
| ![Crossing the village below the mountain](screenshots/village.png) | ![A street encounter beside a red car](screenshots/city.png) |
| **Mission 3 · Temple** | **Mission 4 · Cliffs** |
| ![Jumping between temple statues](screenshots/temple.png) | ![Landing at the cliffside dock](screenshots/cliffs.png) |

| Mission 3 · Train ride | Mission 3 · Boss fight |
| --- | --- |
| ![Parachutists landing on the moving train](screenshots/train.png) | ![Facing the mechanical crab on the trestle](screenshots/trestle.png) |

| Mission 3 · Temple traps | Mission 4 · Forest village |
| --- | --- |
| ![Beams lighting up in sequence across the temple floor](screenshots/traps.png) | ![Villagers gathered around the cooking pot](screenshots/forest.png) |

### Mission 2 river crossing

Splashes push the floating barrel away from the impact. Aim just to its right to bring it close, then jump aboard. Aim into the acid just behind the barrel to move toward the far bank.

![Riding the barrel toward the far bank](screenshots/river.png)

### Mission 3 elephant ride

Jump onto the elephant when it kneels. You can move along its back, jump and fire as it carries you to the temple.

![Crossing the jungle on the elephant](screenshots/elephant.png)

### Mission 4 encounters

| Convoy | Fortress |
| --- | --- |
| ![Jumping from the truck bed to face the flying guard](screenshots/convoy.png) | ![Dodging the fortress miniboss as planes fly overhead](screenshots/fortress.png) |

### Final battle on Hard

![Second character dodging fire above the clouds in the last section of Mission 4](screenshots/final-battle.png)

## Controls

Tap **Play** and choose or create a profile. Enter a name with 2 to 12 characters or leave the field blank for a random name. The last unlocked mission is selected by default. Tap the top-left mission to start on Easy.

The first two inventory slots are fixed. Tap an item on the right to free a slot, then pick a replacement from the center tabs. **Start** fills all four optional slots with the default gear if you leave them all empty. You can change equipment again before tapping **Next Mission**.

| Character selection | Mission selection and inventory |
| --- | --- |
| ![Character profiles](screenshots/characters.png) | ![Mission selection and inventory](screenshots/missions.png) |

Hold the arrows to move or crouch. Drag on the playfield to aim and fire. Tap **Jump** to jump, **Swap** to cycle equipment, and the pause icon to resume later or change missions.

## Android build

Use JDK 25 and Android SDK 37. The Gradle wrapper builds a single ABI at a time. The optimized release uses local development signing.

| Target | Command |
| --- | --- |
| ARM64 phone | `./gradlew :app:assembleRelease` |
| x86_64 emulator | `./gradlew -Pabi=x86_64 :app:assembleRelease` |

On Windows use `gradlew.bat`. Both builds write `app/build/outputs/apk/release/app-release.apk`.
