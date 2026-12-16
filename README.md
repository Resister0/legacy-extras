# Nexus Classic

The classic 1.7/1.8 PvP feel on modern Minecraft, by [Nexus Players](https://nexusplayers.net).

Old-animation mods like [Animatium](https://modrinth.com/mod/animatium) bring back how the game *looks*. Nexus Classic
fills in the rest of what PvP players miss from 1.7/1.8, until those mods cover it themselves. Every part can be turned
off on its own.

**Minecraft 26.3 · Fabric · client only**

## What it does

**Combat**
- **Hit Delay Fix:** no delay after missing a hit, like on 1.7/1.8 servers.
- **Hurt Camera slider:** how much the screen shakes when you take damage (vanilla is 14, 0 turns it off).

**Potions**
- **Shiny Pots:** potions shine over their whole slot, like the 1.7 ShinyPots mod. Strength and size adjustable.
- **Legacy Potion Colors:** the potion colours from before 1.19.4, on bottles, splash and lingering potions, tipped arrows
  and the particles around players.

**Screens and menus**
- **OptiFine 1.7 Options Menu:** the options screen laid out like OptiFine 1.7/1.8, so your clicks land where they always did.
- **1.8 Escape:** Escape inside Options goes straight back to the game.
- **Keep Menus Open on World Change:** the menu you had open comes back after a server moves you to another world.
- **Tidier pause menu:** hides the row of small icon buttons, and can move the Server Links button out of the way.
- **Clear Inventory:** see-through inventory and chest backgrounds, whatever pack you use.
- **Drag to Reorder Servers** in the multiplayer list.

**Freelook**
- Look around without turning (default key Left Alt): hold or toggle, perspective, sensitivity, invert or lock up/down.

**Resource packs** (the pack manager is off by default, since Lunar Client has its own)
- Pack Manager with folders, search, drag and drop, dropping pack files in, shift-click to delete, and the 1.8 pack freeze.
- Pack Converter: turns 1.7/1.8 packs into 26.3 packs on your PC (your old packs stay as they are).
- Clear Glass, bright String Colour for tripwire traps.

**Server features (Lunar's Apollo)**
- Shows waypoints and notifications from servers that use Lunar's Apollo, for players who aren't on Lunar Client.
  Off by default, since Lunar Client already shows them.

## Install

You need **Minecraft 26.3**, the **Fabric Loader** and **[Fabric API](https://modrinth.com/mod/fabric-api)**.
[Mod Menu](https://modrinth.com/mod/modmenu) is optional (it adds the Configure button).

- **Fabric launcher or any Fabric instance:** put the jar from [Releases](https://github.com/Resister0/legacy-extras/releases)
  and Fabric API into your `mods` folder.
- **Lunar Client:** version selector → 26.3 → Fabric add-on → add this jar and Fabric API.

**Settings:** Mod Menu → Nexus Classic → Configure, or bind **Open Nexus Classic Settings** in Options → Controls.

If you also use your client's own Freelook or pack organizer, turn one of the two off so they don't fight.

## Build it yourself

Java 25 is needed.

```
./gradlew build
```

The jar is in `build/libs/`.

## Licence and credits

MIT, see [LICENSE](LICENSE). The Hit Delay Fix is based on HitDelayFix by AuraSide, Inc. (MIT, see
[LICENSE-HitDelayFixMod](LICENSE-HitDelayFixMod)); both licences are packed into the jar.

Not affiliated with Mojang, Microsoft, Lunar Client or Animatium.
