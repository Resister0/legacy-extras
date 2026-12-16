# Nexus Classic

The classic 1.7/1.8 PvP feel on modern Minecraft, by [Nexus Players](https://nexusplayers.net).

Old-animation mods like [Animatium](https://modrinth.com/mod/animatium) bring back how the game *looks*. Nexus Classic
fills in the rest of what PvP players miss from 1.7/1.8, until those mods cover it themselves. Every part can be turned
off on its own.

**Minecraft 26.3 · Fabric · client only · one jar for Lunar Client, Fabric (+ Mod Menu) and OneClient**

## What it does

**Combat**
- **Hit Delay Fix:** no delay after missing a hit, like on 1.7/1.8 servers.
- **Block-hit Sprint Reset** (Nexus Players only): on ladders with 1.7 combat, blocking with your sword stops your sprint
  the moment you click, like on 1.7, instead of a ping later. Let go and you sprint again by the normal rules (sprint key
  or toggle sprint: at once; W only: after your next W tap). Only on `nexusplayers.net` and `mc.nexusplayers.net`, and
  only when the server says your current ladder uses 1.7 block-hitting; everywhere else nothing changes.
- **Q While Eating (1.7)** (Nexus Players only): on ladders with 1.7 combat, dropping one item (Q) while eating or
  drinking gives one step at full walking speed, like on 1.7/1.8: spam Q while eating to move a little faster (never
  sprint speed, every Q costs an item). Keep right click held and you eat on; let go after a Q and the eating ends
  without the food, like on 1.7/1.8. No sprinting while eating or drinking there. On by default; only on
  `nexusplayers.net` and `mc.nexusplayers.net`, and only when the server says your current ladder has it (a server
  without the flag = off); everywhere else nothing changes. Works next to OverflowAnimations' hit/mine while eating.
- **Hurt Camera slider:** how much the screen shakes when you take damage (vanilla is 14, 0 turns it off).

**Potions**
- **Shiny Pots:** potions shine over their whole slot, like the 1.7 ShinyPots mod. Strength and size adjustable.
- **Legacy Potion Colors:** the potion colours from before 1.19.4, on bottles, splash and lingering potions, tipped arrows
  and the particles around players.

**Screens and menus**
- **OptiFine 1.7 Options Menu:** the options screen laid out like OptiFine 1.7/1.8, so your clicks land where they always did.
- **1.8 Escape:** Escape inside Options goes straight back to the game.
- **Keep Menus Open on World Change:** the menu you had open comes back after a server moves you to another world.
- **Tidier pause menu:** hides the row of small icon buttons, can move the Server Links button out of the way, and can
  add a **Server List** button on servers (on by default on OneClient; Lunar Client's pause menu has its own).
- **Clear Inventory:** see-through inventory and chest backgrounds, whatever pack you use.
- **Drag to Reorder Servers** in the multiplayer list.

**Freelook**
- Look around without turning (default key Left Alt): hold or toggle, perspective, sensitivity, invert or lock up/down.

**Resource packs** (the pack manager is off by default, since Lunar Client has its own; on by default on OneClient)
- Pack Manager with folders, search, drag and drop, dropping pack files in, shift-click to delete, and the 1.8 pack freeze.
- Pack Converter: turns 1.7/1.8 packs into 26.3 packs on your PC (your old packs stay as they are).
- Clear Glass, bright String Colour for tripwire traps.

**Server suggestions**
- A server can recommend visual settings, for example to turn off OverflowAnimations' "[1.20] Old Tooltip Style" because
  its resource pack draws its own tooltips. The first time you see a short list in plain words: **Apply**, **Not now** or
  **Never**. Apply is remembered for that server and used every time you join it; your own settings come back when you
  leave (also if the game closes). Nothing is ever changed without your yes, and the server never learns what you chose.
- Only harmless looks can be suggested: no keys, no camera, fog or anything that changes what you can see or do.
- Nexus Classic settings, **Servers** page: every remembered server with **Forget**, and the switch to turn suggestions off.

**Server features (Lunar's Apollo)**
- Shows waypoints, notifications and ability cooldowns from servers that use Lunar's Apollo, for players who aren't on
  Lunar Client. Off by default, since Lunar Client already shows them; on by default on OneClient. The cooldowns are an
  element of OneClient's HUD editor there; elsewhere you place them with two sliders (Servers page).

## Install

You need **Minecraft 26.3**, the **Fabric Loader** and **[Fabric API](https://modrinth.com/mod/fabric-api)**.
[Mod Menu](https://modrinth.com/mod/modmenu) is optional (it adds the Configure button).

- **Fabric launcher or any Fabric instance:** put the jar from [Releases](https://github.com/Resister0/legacy-extras/releases)
  and Fabric API into your `mods` folder.
- **Lunar Client:** version selector → 26.3 → Fabric add-on → add this jar and Fabric API.

- **OneClient:** add the jar to your 26.3 Fabric instance's mods (OneClient already has Fabric API and OneConfig).

**Settings:** Mod Menu → Nexus Classic → Configure, or bind **Open Nexus Classic Settings** in Options → Controls.

**What you get on each client** (the same jar; it looks for OneConfig when the game starts):

| | Lunar Client | Fabric (+ Mod Menu) | OneClient |
|---|---|---|---|
| Settings | Nexus Classic's own screen (settings key) | own screen (Mod Menu's Configure, or the key) | the right shift menu → Nexus Classic, **and** the own screen (Mod Menu or the key) |
| Keys (Freelook, settings, hide waypoints) | Options → Controls | Options → Controls | Options → Controls |
| Server cooldowns | Lunar shows its own | drawn by the mod, placed with two sliders | an element in Edit HUD ("Cooldowns") |
| Defaults that differ | pack manager, Server List button and Apollo features off | the same as Lunar | pack manager, Server List button and Apollo features on |

All of them save to the same file, `config/potpvputils.json`, so a player who moves their settings file between
clients keeps everything. Coming from the old OneClient-only "PotPvP Utils" (1.0.21)? Its settings, including the
Freelook key, are taken over on the first start.

If you also use your client's own Freelook or pack organizer, turn one of the two off so they don't fight.

## For server owners: suggesting visual settings

Any server can use this, no plugin of ours needed. Send a plugin message on the channel **`nexusclassic:visuals`** to
players whose client registered it (Nexus Classic registers it on join, so on Paper/Spigot it is in
`player.getListeningPluginChannels()`; send nothing to anyone else). The message is UTF-8 JSON, nothing before it, at
most 8 KB:

```json
{
  "v": 1,
  "name": "My Server",
  "scope": "lifesteal",
  "note": "Our resource pack has its own item tooltips.",
  "settings": {
    "overflowanimations:tooltipStyleRendering": false,
    "nexusclassic:legacyPotionColors": true
  }
}
```

- `v` (required): 1. Newer clients ignore fields they don't know.
- `settings` (required): option id → value. `true`/`false` for switches, the value's name for choices (for
  OverflowAnimations its enum names, e.g. `"V1_7"`), a whole number for sliders. Settings that aren't on the list below,
  have a wrong value, or belong to a mod the player doesn't have are skipped. At most 48.
- An empty `settings` object means "nothing suggested here": the player's own settings come back. On a network (one
  address, several servers behind a proxy) send it from every server that suggests nothing, because the client can't
  always tell that it was moved to another server.
- `name` (optional, shown to the player, at most 48 characters, plain text), `note` (optional, why, at most 200),
  `scope` (optional, `a-z 0-9 _ . -`, at most 32): the player's choice is remembered per address and scope, so a lobby and
  a game on the same address can suggest different things.
- Send it after the player joined (a second or two later is fine). Sending the same message again does nothing; a
  changed list asks the player again. The client never answers.
- `combat` (optional): `{"blockingEndsSprint": true, "legacyEatDrop": true}`, the player's current ladder's 1.7 rules.
  Used only on Nexus Players' own addresses (Block-hit Sprint Reset, Q While Eating) and ignored everywhere else; a
  missing flag means off.

Sending it from a Paper plugin:

```java
getServer().getMessenger().registerOutgoingPluginChannel(this, "nexusclassic:visuals");
if (player.getListeningPluginChannels().contains("nexusclassic:visuals")) {
    player.sendPluginMessage(this, "nexusclassic:visuals", json.getBytes(StandardCharsets.UTF_8));
}
```

**What can be suggested.** Nexus Classic: `nexusclassic:legacyPotionColors`, `shinyPots`, `shinyPotsStrength` (0-100),
`shinyPotsSize` (0-4), `clearInventory`. OverflowAnimations (if the player has it; reached through its public settings
at runtime): `itemGlint`, `armorGlint`, `potionGlint`, `glintOnItemDrops2D`, `glintOnItemFramed2D`, `droppedItems2D`,
`itemFramed2D`, `firstPersonItemPositions`, `thirdPersonItemPositions`, `fishingRodVersion`,
`thinFishingRodLineThickness`, `punchingDuringUsage`, `punchingDuringUsageParticles`, `legacySwingAnimation`,
`swapSwingAnimation`, `equipAnimationVersion`, `durabilityBarColors`, `legacyItemRarities`, `legacyProjectiles`,
`fireballModel`, `potionColors`, `coloredPotionBottles`, `tooltipStyleRendering`, `slotHoverStyleRendering`,
`healthBarFlashing`, `inventoryEffects`, `tabListStyle`, `legacyWidgetHoverTextColor`, `listBackgroundGradient`,
`legacyLoadingScreen`, `hitColorArmor`, `damageTintStyle`, `damageTintHeldItems`, `damageTintCape`,
`glintAffectsArmorTint`, `sneakAnimation`, `capeMovement`, `deathLimbs`, `bowArmMovement`, `thirdPersonBlockAnimation`,
`heldItemArmLogic`, `flameDimensions`, `flameOffset`, `blueVoidSky`, `oldCloudRendering` (each as
`overflowanimations:<name>`). Never: keys, camera, crosshair, fog, sky or water visibility, item sizes and positions,
anything that changes input or what you can see of other players.

## Build it yourself

Java 25 is needed.

```
./gradlew build
```

The jar is in `build/libs/`.

## Licence and credits

MIT, see [LICENSE](LICENSE). The Hit Delay Fix is based on HitDelayFix by AuraSide, Inc. (MIT, see
[LICENSE-HitDelayFixMod](LICENSE-HitDelayFixMod)); both licences are packed into the jar.

Server suggestions can change OverflowAnimations' settings (Polyfrost, GPL-3.0 with a linking exception, configured
through OneConfig, LGPL-3.0) when it is installed: Nexus Classic finds its settings by reflection at runtime and contains
none of its or OneConfig's code; without it the feature simply leaves its options out. On OneClient, Nexus Classic uses
OneConfig's public API (LGPL-3.0) for its settings page and HUD element; OneConfig isn't packed into the jar, the mod
only uses it when the player's client already has it.

Not affiliated with Mojang, Microsoft, Lunar Client, Animatium, OverflowAnimations or Polyfrost.
