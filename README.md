# Rareity

Rareity is a client-side Minecraft mod that plays custom animations for rare drops in Hypixel SkyBlock. Each supported event has its own reveal, from a Scatha loot reel to a full-screen Tarantula animation.

## Supported events

| Event | Animation |
| --- | --- |
| Fishing Festival | A fishing rod reels in a shark tooth or Megalodon pet. |
| Vanguard Corpses | A pickaxe cracks open a frozen corpse to reveal the loot. |
| Scatha | A horizontal loot reel celebrates Rare, Epic, and Legendary pet drops. |
| Ghosts | A katana slices through a charged creeper to reveal Sorrow, Plasma, Volta, or Ghostly Boots. |
| Revenant Horror | A full-screen sniper sequence reveals the reward through green smoke. |
| Tarantula Broodfather | Steve stomps a spider egg in a full-screen sequence before white smoke reveals the reward. |

## Install

1. Create a **Minecraft 26.2** instance with **Fabric Loader 0.19.5 or later** and **Java 25**.
2. Install **Fabric API** for Minecraft 26.2. This project builds against `0.161.0+26.2`.
3. Build the mod using the steps below and place `rareity-0.3.0-alpha.jar` in the instance’s `mods` folder.

## Settings and previews

Run `/rareity settings` in a loaded world. You can also assign **Open Rareity Settings** in Minecraft’s Controls menu.

- Toggle all animations or any of the six events.
- Adjust playback speed and reward display time per event.
- Control master sound and adjust Revenant and Tarantula volume separately.
- Drag and resize the four above-hotbar overlays in **HUD & Sound**. Both Slayer sequences stay full-screen.

Select an event and click **Preview**, or try `/rareity test ghost plasma` in a local world.

## Build from source

With JDK 25, run:

```sh
./gradlew build
```

On Windows, use `.\gradlew.bat build`. The mod JAR is in `build/libs/`. To start the development client, run `./gradlew runClient` or `.\gradlew.bat runClient` on Windows.

## Design document and license

The [game design document](MOD%20GDD.docx) includes in-game screenshots, supported rewards, and an overview of the settings menu.

Rareity is licensed under [CC0 1.0](LICENSE).
