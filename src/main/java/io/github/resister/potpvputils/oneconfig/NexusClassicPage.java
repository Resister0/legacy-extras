package io.github.resister.potpvputils.oneconfig;

import io.github.resister.potpvputils.PotPvPUtils;
import io.github.resister.potpvputils.PotPvPUtilsConfig;
import io.github.resister.potpvputils.config.PotPvPConfigScreen;
import net.minecraft.client.Minecraft;
import org.polyfrost.oneconfig.api.config.v1.Config;
import org.polyfrost.oneconfig.api.config.v1.Tree;
import org.polyfrost.oneconfig.api.config.v1.annotations.Button;
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown;
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider;
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch;

// Only with OneConfig (OneClient): the "Nexus Classic" page in the right shift menu. It only shows the settings: every
// field here has the same name and type as in PotPvPUtilsConfig (the one settings store, config/potpvputils.json), and
// OneConfigSupport copies values both ways (a unit test checks the names match). OneConfig also writes its own copy
// (nexus-classic-oneconfig.json in its profile folder); that copy is never read back over the store.
// The defaults here are the OneClient defaults (PotPvPUtilsConfig.ONECONFIG_DEFAULTS_ON), so OneConfig's "reset"
// gives what a new OneClient player gets. Settings that only matter without OneConfig (the Cooldowns position) aren't
// here: the HUD editor places the Cooldowns element. Keys are Minecraft's own (Options > Controls), on every client.
public class NexusClassicPage extends Config {

	// ---------- Hit Delay Fix ----------

	@Switch(title = "Hit Delay Fix", description = "Removes the delay after missing a hit (useful on servers with 1.7/1.8 combat).", subcategory = "Hit Delay Fix")
	public boolean hitDelayFix = true;

	@Switch(title = "Block-hit Sprint Reset", description = "On Nexus Players only (nexusplayers.net), on ladders with 1.7 combat: blocking with your sword stops your sprint at once, like on 1.7, instead of a ping later. Letting go sprints again by the normal rules. The server tells the mod when this applies; elsewhere nothing changes.",
		subcategory = "Hit Delay Fix")
	public boolean blockHitSprintReset = true;

	@Switch(title = "Q While Eating (1.7)", description = "On Nexus Players only (nexusplayers.net), on ladders with 1.7 combat: dropping one item (Q) while eating or drinking gives one step at full walking speed, like on 1.7/1.8; keep right click held and you eat on. Let go after a Q and the eating ends without the food. No sprinting while eating or drinking there. The server tells the mod when this applies; elsewhere nothing changes.",
		subcategory = "Hit Delay Fix")
	public boolean legacyEatDrop = true;

	@Switch(title = "Sprint Crit Particles (1.8)", description = "On Nexus Players only (nexusplayers.net), on ladders with 1.7 combat: a critical hit while sprinting shows its particles the moment you hit, like on 1.8, instead of a ping later. Only what your own screen shows changes. The server tells the mod when this applies; elsewhere nothing changes.",
		subcategory = "Hit Delay Fix")
	public boolean legacySprintCrits = true;

	@Switch(title = "1.8 Movement Catch-up", description = "On Nexus Players only (nexusplayers.net), on ladders with 1.7 combat: other players are never drawn a step behind for long, so their movement and knockback show as soon as on a 1.8 client (about one tick, 50 ms, sooner after a bit of lag). Only how others are drawn changes. The server tells the mod when this applies; elsewhere nothing changes. A change takes effect after restarting the game.",
		subcategory = "Hit Delay Fix")
	public boolean legacyCatchUp = true;

	@Switch(title = "Low Latency Mode", description = "Like NVIDIA Reflex on: the game waits for your graphics card to finish each frame before it starts the next, so no finished frames queue up between your mouse and the screen. Helps when your graphics card is the slow side (shaders, high resolution); costs some frames per second and changes nothing when your processor is the slow side. Works on every server: only your own screen changes, nothing is sent differently.",
		subcategory = "Hit Delay Fix")
	public boolean lowLatencyMode = false;

	// ---------- Server List ----------

	@Switch(title = "Server List Button", description = "Adds a Server List button to the pause menu on servers, to switch servers without going to the title screen.",
		subcategory = "Server List")
	public boolean serverListButton = true;

	@Switch(title = "Hide Pause Menu Icons", description = "Hides the row of small icon buttons in the pause menu (Report Bugs, Feedback, Player Reporting, mod buttons). On servers the Server List button takes their place.",
		subcategory = "Server List")
	public boolean hidePauseIcons = true;

	@Switch(title = "Move Server Links Button", description = "On servers that have links, the Server Links button moves to the bottom-left corner of the pause menu, so the other buttons stay where they always are.",
		subcategory = "Server List")
	public boolean moveServerLinks = true;

	@Switch(title = "Keep Menus Open on World Change", description = "When a server moves you to another world (lobby to game etc.), the menu you had open (pause menu, Options...) comes back after the loading screen. Chat already stays open in 26.3. Inventories and chests still close.",
		subcategory = "Server List")
	public boolean keepScreensOnWorldChange = true;

	@Switch(title = "Drag to Reorder Servers", description = "Drag servers by their name up and down in the multiplayer server list to reorder them.",
		subcategory = "Server List")
	public boolean serverDragReorder = true;

	@Switch(title = "OptiFine 1.7 Options Menu", description = "Options screen laid out like OptiFine 1.7 / 1.8 (same button spots as the 1.8.9 version), so your clicks land where they always did. Telemetry and Credits are hidden. Off = the normal Options screen. Turns itself off automatically if another mod's button is in the way.",
		subcategory = "Options Menu")
	public boolean cbOptionsLayout = true;

	// ---------- Server Suggestions ----------

	@Switch(title = "Server Suggestions", description = "Servers can recommend visual settings (for example to turn off the old tooltip style when their resource pack has its own tooltips). You're always asked first: Apply, Not now or Never. Your own settings come back when you leave. Restart the game after turning this on.",
		subcategory = "Server Suggestions")
	public boolean serverSuggestions = true;

	@Button(title = "Remembered Servers", description = "The servers you answered (Apply or Never), with a Forget button for each. Opens Nexus Classic's own settings screen, which has every setting of this page too.",
		subcategory = "Server Suggestions", text = "Open")
	private void openServers() {
		Minecraft mc = Minecraft.getInstance();
		mc.execute(() -> mc.gui.setScreen(PotPvPConfigScreen.onPage(null, "Servers")));
	}

	// ---------- Legacy Potions ----------

	@Switch(title = "Legacy Potion Colors", description = "Potions use the colors from before 1.19.4 (Swiftness, Strength, Fire Resistance, Night Vision...): bottles, splash and lingering potions, tipped arrows, and the effect particles around players and from thrown potions.",
		subcategory = "Legacy Potions")
	public boolean legacyPotionColors = true;

	// ---------- Clear Inventory ----------

	@Switch(title = "Clear Inventory", description = "Makes inventory and chest backgrounds see-through (whatever texture pack you use), keeping thin dark lines around the inventory and each slot. Small parts like furnace arrows and enchanting buttons stay. Not in creative.",
		subcategory = "Clear Inventory")
	public boolean clearInventory = false;

	@Switch(title = "Reliable Shift Double-click", description = "Shift + double-click on an item in a chest, barrel, ender chest or shulker box moves every stack of that item into your inventory, every time. In vanilla Minecraft that only works while you hold another item on the cursor. Your own inventory, furnaces, hoppers, plain double-click (gather to the cursor) and single shift-clicks are unchanged.",
		subcategory = "Clear Inventory")
	public boolean reliableShiftDoubleClick = true;

	// ---------- Shiny Pots ----------

	@Switch(title = "Shiny Pots", description = "Potions in your hotbar and inventories shine over their whole slot square, like the 1.7 ShinyPots mod (CheatBreaker).",
		subcategory = "Shiny Pots")
	public boolean shinyPots = true;

	@Slider(title = "Shiny Pots Strength", description = "How bright the shine is. 0 = off.",
		subcategory = "Shiny Pots", min = 0, max = 100, step = 1)
	public int shinyPotsStrength = 80;

	@Slider(title = "Shiny Pots Size", description = "How many pixels the shine reaches past the item into the slot border (CheatBreaker: about 2).",
		subcategory = "Shiny Pots", min = 0, max = 4, step = 1)
	public int shinyPotsSize = 2;

	// ---------- Resource Packs ----------

	@Switch(title = "Pack Manager", description = "Use Nexus Classic's resource pack screen (folders, search, drag and drop, shift-delete, transparent background). Off = Minecraft's normal screen.",
		subcategory = "Resource Packs")
	public boolean packManager = true;

	@Button(title = "Pack Converter", description = "Turns 1.7 / 1.8 resource packs into 26.3 packs on your PC. Pick the folder with the old packs and the folder the new ones go to. Your old packs stay as they are.",
		subcategory = "Resource Packs", text = "Open")
	private void openPackConverter() {
		Minecraft.getInstance().execute(io.github.resister.potpvputils.respack.PackConverterScreen::open);
	}

	@Switch(title = "1.8 Escape", description = "Like 1.7/1.8: Escape on Options or any menu inside it (resource packs, video, controls...) or the in-game Server List saves and goes straight back to the game, instead of the menu behind it. Done still goes back like normal.",
		subcategory = "Resource Packs")
	public boolean packsEscapeToGame = true;

	@Dropdown(title = "Pack Screen Background", description = "Normal = Minecraft's usual blurred background. Transparent = see the world behind the pack screen.",
		subcategory = "Resource Packs", options = {"Normal", "Transparent"})
	public String packBackground = "Normal";

	@Dropdown(title = "Clear Glass", description = "Make glass invisible. Regular = glass and glass panes. All = stained glass too.",
		subcategory = "Resource Packs", options = {"Off", "Regular", "All"})
	public String clearGlass = "Off";

	@Dropdown(title = "String Colour", description = "Tripwire string in a bright colour so traps are easy to see. Flashing cycles red, white and blue.",
		subcategory = "Resource Packs", options = {"Off", "Red", "Flashing"})
	public String stringMode = "Off";

	@Switch(title = "Show Mod Packs", description = "Show packs added by mods in the pack screen. Off = only your own packs and Minecraft's. Hidden packs stay enabled.",
		subcategory = "Resource Packs")
	public boolean showModPacks = true;

	@Switch(title = "Hide Incompatible Warning", description = "Packs made for older Minecraft versions show their normal name and description instead of the red \"Broken or incompatible\" warning, and enabling them doesn't ask first. The packs themselves still show and work the same.",
		subcategory = "Resource Packs")
	public boolean hideIncompatibleWarning = true;

	@Switch(title = "Drag and Drop Packs", description = "Drag packs by their name (not the icon): up and down in the right list to reorder, from the left list into the right list to enable at that spot, and back to the left list to disable.",
		subcategory = "Resource Packs")
	public boolean packDragReorder = true;

	@Switch(title = "Shift-click to Delete Packs", description = "Hold Shift and hover a pack in the left list to show a red X. Click it to move the pack to your trash (it asks first).",
		subcategory = "Resource Packs")
	public boolean shiftDeletePacks = true;

	@Switch(title = "Drop Pack Files In", description = "Drag pack zips (or pack folders) from your file manager onto the pack screen to add them to the folder you're in.",
		subcategory = "Resource Packs")
	public boolean dropPackFiles = true;

	@Switch(title = "1.8 Pack Freeze", description = "Like 1.7/1.8: the game freezes on the last frame while packs are applied, then the world reloads its chunks, instead of showing scrambled textures for a moment. Only in a world.",
		subcategory = "Resource Packs")
	public boolean packSwitchFreeze = true;

	// ---------- Freelook ----------

	@Switch(title = "Freelook", description = "Turn freelook on or off. The key is in Options > Controls > Key Binds, Nexus Classic (default Left Alt). Turn off OneClient's own Freelook mod so they don't fight.", subcategory = "Freelook")
	public boolean freelookEnabled = true;

	@Dropdown(title = "Key Behaviour", description = "Hold the key, or press it once to turn freelook on and again to turn it off.",
		subcategory = "Freelook", options = {"Hold", "Toggle"})
	public String keyBehaviour = "Hold";

	@Dropdown(title = "Perspective", description = "Which view freelook switches to.",
		subcategory = "Freelook", options = {"Third Person (Back)", "Third Person (Front)", "First Person"})
	public String perspective = "Third Person (Back)";

	@Slider(title = "Sensitivity", description = "Mouse sensitivity while freelooking, in percent of your normal sensitivity.",
		subcategory = "Freelook", min = 10, max = 300, step = 5)
	public int sensitivity = 100;

	@Switch(title = "Invert Up/Down", description = "Flip vertical mouse movement while freelooking.", subcategory = "Freelook")
	public boolean invertPitch = false;

	@Switch(title = "Lock Up/Down", description = "Only look left and right while freelooking.", subcategory = "Freelook")
	public boolean lockPitch = false;

	// ---------- Hurt Camera ----------

	@Slider(title = "Hurt Camera Intensity", description = "How much the screen shakes when you take damage. Vanilla is 14, 0 turns it off. (Minecraft's own Damage Tilt setting still multiplies this.)",
		subcategory = "Hurt Camera", min = 0, max = 100, step = 0.1f)
	public float hurtCamIntensity = PotPvPUtilsConfig.VANILLA_HURT_CAM;

	@Button(title = "Reset Hurt Camera", description = "Set the hurt camera back to vanilla Minecraft's value (14).",
		subcategory = "Hurt Camera", text = "Reset")
	private void resetHurtCam() {
		if (PotPvPUtils.config != null) PotPvPUtils.config.setOption("hurtCamIntensity", PotPvPUtilsConfig.VANILLA_HURT_CAM);
	}

	// ---------- Lunar Features (Apollo), last in the list ----------

	@Switch(title = "Waypoints", description = "Shows the waypoints servers send for Lunar Client (KOTH hills, supply drops, feasts...): a marker with the name and distance. Restart the game after turning it on.",
		subcategory = "Lunar Features (Apollo)")
	public boolean apolloWaypoints = true;

	@Switch(title = "Hide Spawn Waypoint", description = "Hides the server's \"Spawn\" waypoint (only for you).",
		subcategory = "Lunar Features (Apollo)")
	public boolean apolloHideSpawn = false;

	@Switch(title = "Notifications", description = "Shows the pop-up messages servers send for Lunar Client (e.g. KOTH can now be captured!). Restart the game after turning it on.",
		subcategory = "Lunar Features (Apollo)")
	public boolean apolloNotifications = true;

	@Switch(title = "Cooldowns", description = "Shows ability cooldowns servers send for Lunar Client (item icon + time left). Move it in Edit HUD (Cooldowns). Restart the game after turning it on.",
		subcategory = "Lunar Features (Apollo)")
	public boolean apolloCooldowns = true;

	@Switch(title = "Team Markers", description = "Like Lunar Client's Team View: an arrow over the heads of your teammates, through walls, in the colour the server picked for them. Look at a far away one to see who it is. Restart the game after turning it on.",
		subcategory = "Lunar Features (Apollo)")
	public boolean apolloTeams = true;

	@Slider(title = "Team Marker Size (%)", description = "100 = the size in Lunar Client.",
		subcategory = "Lunar Features (Apollo)", min = 50, max = 200, step = 5)
	public int apolloTeamSize = 100;

	@Switch(title = "Glow", description = "Colours the outline of players a server marks with Lunar Client's Glow: visible through walls, like a spectral arrow. Restart the game after turning it on.",
		subcategory = "Lunar Features (Apollo)")
	public boolean apolloGlow = true;

	@Switch(title = "Colored Fire", description = "Flames on burning players in the colour the server picked for them (Lunar Client's Colored Fire). Restart the game after turning it on.",
		subcategory = "Lunar Features (Apollo)")
	public boolean apolloFire = true;

	@Switch(title = "Nametags", description = "The lines servers send for over players' heads (Lunar Client's Nametags): clan or rank lines, or a different name. Restart the game after turning it on.",
		subcategory = "Lunar Features (Apollo)")
	public boolean apolloNametags = true;

	public NexusClassicPage() {
		super("nexus-classic-oneconfig.json", "Nexus Classic", Category.QOL);
	}

	// After OneConfig built the page and loaded its own copy: put the store's values in and listen for changes
	@Override
	protected void onInitialized(Tree tree) {
		super.onInitialized(tree);
		OneConfigSupport.bind(tree);
	}
}
