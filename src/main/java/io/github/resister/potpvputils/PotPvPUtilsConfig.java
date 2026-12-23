package io.github.resister.potpvputils;

import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.resister.potpvputils.config.Button;
import io.github.resister.potpvputils.config.Dropdown;
import io.github.resister.potpvputils.config.NotInThisVersion;
import io.github.resister.potpvputils.config.Slider;
import io.github.resister.potpvputils.config.Switch;
import io.github.resister.potpvputils.config.WithoutOneConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;

// Every Nexus Classic setting, saved to config/potpvputils.json: the one settings store on every client. Shown in Nexus
// Classic's own settings screen (PotPvPConfigScreen: Mod Menu or the "Open Nexus Classic Settings" key) everywhere, and
// on OneClient also on the right shift (OneConfig) page, which reads and writes these same fields (oneconfig package).
// Field names are the same as in the old OneClient edition (1.0.21), so its saved values carry over (importOldSettings).
public class PotPvPUtilsConfig {

	// Vanilla Minecraft's hurt camera strength
	public static final float VANILLA_HURT_CAM = 14.0F;

	// ---------- Hit Delay Fix ----------

	@Switch(title = "Hit Delay Fix", description = "Removes the delay after missing a hit (useful on servers with 1.7/1.8 combat).", subcategory = "Hit Delay Fix")
	public boolean hitDelayFix = true;

	@Switch(title = "Block-hit Sprint Reset", description = "On Nexus Players only (nexusplayers.net), on ladders with 1.7 combat: blocking with your sword stops your sprint at once, like on 1.7, instead of a ping later. Letting go sprints again by the normal rules. The server tells the mod when this applies; elsewhere nothing changes.",
		subcategory = "Hit Delay Fix")
	public boolean blockHitSprintReset = true;

	@Switch(title = "Q While Eating (1.7)", description = "On Nexus Players only (nexusplayers.net), on ladders with 1.7 combat: dropping one item (Q) while eating or drinking gives one step at full walking speed, like on 1.7/1.8; keep right click held and you eat on. Let go after a Q and the eating ends without the food, like 1.7/1.8. No sprinting while eating or drinking there. The server tells the mod when this applies; elsewhere nothing changes.",
		subcategory = "Hit Delay Fix")
	public boolean legacyEatDrop = true;

	@Switch(title = "Sprint Crit Particles (1.8)", description = "On Nexus Players only (nexusplayers.net), on ladders with 1.7 combat: a critical hit while sprinting shows its particles the moment you hit, like on 1.8, instead of a ping later. Only what your own screen shows changes. The server tells the mod when this applies; elsewhere nothing changes.",
		subcategory = "Hit Delay Fix")
	public boolean legacySprintCrits = true;

	@NotInThisVersion("Not on Minecraft 26.4: the game changed how it draws other players and no longer keeps them a step behind, so there is nothing to catch up. Your choice is kept for the 26.3 version.")
	@Switch(title = "1.8 Movement Catch-up", description = "On Nexus Players only (nexusplayers.net), on ladders with 1.7 combat: other players are never drawn a step behind for long, so their movement and knockback show as soon as on a 1.8 client (about one tick, 50 ms, sooner after a bit of lag). Only how others are drawn changes. The server tells the mod when this applies; elsewhere nothing changes. A change takes effect after restarting the game.",
		subcategory = "Hit Delay Fix")
	public boolean legacyCatchUp = true;

	@Switch(title = "Low Latency Mode", description = "Like NVIDIA Reflex on: the game waits for your graphics card to finish each frame before it starts the next, so no finished frames queue up between your mouse and the screen. Helps when your graphics card is the slow side (shaders, high resolution); costs some frames per second and changes nothing when your processor is the slow side. Works on every server: only your own screen changes, nothing is sent differently.",
		subcategory = "Hit Delay Fix")
	public boolean lowLatencyMode = false;

	// ---------- Server Suggestions ----------

	@Switch(title = "Server Suggestions", description = "Servers can recommend visual settings (for example to turn off the old tooltip style when their resource pack has its own tooltips). You're always asked first: Apply, Not now or Never. Your own settings come back when you leave. Restart the game after turning this on.",
		subcategory = "Server Suggestions")
	public boolean serverSuggestions = true;

	// ---------- Server List ----------

	@Switch(title = "Server List Button", description = "Adds a Server List button to the pause menu on servers, to switch servers without going to the title screen. Lunar Client's pause menu has its own, so it's off there by default; on OneClient it's on.",
		subcategory = "Server List")
	public boolean serverListButton = false;

	@Switch(title = "Hide Pause Menu Icons", description = "Hides the row of small icon buttons in the pause menu (Report Bugs, Feedback, Player Reporting, mod buttons). The Server List button takes their place on servers; otherwise the gap they leave is closed.",
		subcategory = "Server List")
	public boolean hidePauseIcons = true;

	@Switch(title = "Move Server Links Button", description = "On servers that have links, the Server Links button moves to the bottom-left corner of the pause menu, so the other buttons stay where they always are.",
		subcategory = "Server List")
	public boolean moveServerLinks = true;

	@Switch(title = "Keep Menus Open on World Change", description = "When a server moves you to another world (lobby to game etc.), the menu you had open (pause menu, Options...) comes back after the loading screen. Chat already stays open by itself. Inventories and chests still close.",
		subcategory = "Server List")
	public boolean keepScreensOnWorldChange = true;

	@Switch(title = "OptiFine 1.7 Options Menu", description = "Options screen laid out like OptiFine 1.7 / 1.8 (same button spots as the 1.8.9 version), so your clicks land where they always did. Telemetry and Credits are hidden. Off = the normal Options screen. Turns itself off automatically if another mod's button is in the way.",
		subcategory = "Options Menu")
	public boolean cbOptionsLayout = true;

	@Switch(title = "Drag to Reorder Servers", description = "Drag servers by their name up and down in the multiplayer server list to reorder them.",
		subcategory = "Server List")
	public boolean serverDragReorder = true;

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

	@Switch(title = "Pack Manager", description = "Use Nexus Classic's resource pack screen (folders, search, drag and drop, shift-delete, transparent background). Off by default because Lunar Client has its own pack organizer (on by default on OneClient); turn it on if you prefer this one (it replaces the pack screen).",
		subcategory = "Resource Packs")
	public boolean packManager = false;

	@Button(title = "Pack Converter", description = "Turns 1.7 / 1.8 resource packs into 26.4 packs on your PC. Pick the folder with the old packs and the folder the new ones go to. Your old packs stay as they are.",
		subcategory = "Resource Packs", text = "Open")
	public void openPackConverter() {
		io.github.resister.potpvputils.respack.PackConverterScreen.open();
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

	@Switch(title = "Freelook", description = "Turn freelook on or off. The key is in Options > Controls > Key Binds (default Left Alt). If you use Lunar Client's or OneClient's own Freelook mod, turn one of them off so they don't fight.", subcategory = "Freelook")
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

	// Lunar Features: what servers send Lunar Client (Apollo), for players on other clients. Off by default (Lunar Client
	// shows these itself); on by default when OneConfig is there (OneClient), like the old OneClient edition.
	@Switch(title = "Server Waypoints", description = "Shows waypoints from servers that use Lunar's Apollo (box on the block, name and distance), like on Lunar Client. Lunar Client shows them itself, so it's off there by default; on OneClient it's on. Restart the game after turning it on.",
		subcategory = "Lunar Features")
	public boolean apolloWaypoints = false;

	@Switch(title = "Hide Spawn Waypoint", description = "Don't show the server's \"Spawn\" waypoint.", subcategory = "Lunar Features")
	public boolean apolloHideSpawn = false;

	@Switch(title = "Server Notifications", description = "Shows Apollo notifications from the server as pop-ups (top right). Lunar Client shows them itself, so it's off there by default; on OneClient it's on. Restart the game after turning it on.",
		subcategory = "Lunar Features")
	public boolean apolloNotifications = false;

	@Switch(title = "Server Cooldowns", description = "Shows ability cooldowns servers send for Lunar Client (item icon and time left). On OneClient, move it in Edit HUD (Cooldowns); elsewhere with the two Cooldowns position sliders. Lunar Client shows them itself, so it's off there by default; on OneClient it's on. Restart the game after turning it on.",
		subcategory = "Lunar Features")
	public boolean apolloCooldowns = false;

	@WithoutOneConfig
	@Slider(title = "Cooldowns Left/Right", description = "Where the cooldowns sit across the screen, in percent (50 = centre).",
		subcategory = "Lunar Features", min = 0, max = 100, step = 1)
	public int cooldownsX = 50;

	@WithoutOneConfig
	@Slider(title = "Cooldowns Up/Down", description = "Where the cooldowns sit down the screen, in percent (0 = top, 100 = bottom).",
		subcategory = "Lunar Features", min = 0, max = 100, step = 1)
	public int cooldownsY = 65;

	@Switch(title = "Team Markers", description = "Like Lunar Client's Team View: an arrow over the heads of your teammates, through walls, in the colour the server picked for them. Look at a far away one to see who it is. Lunar Client shows them itself, so it's off there by default; on OneClient it's on. Restart the game after turning it on.",
		subcategory = "Lunar Features")
	public boolean apolloTeams = false;

	@Slider(title = "Team Marker Size", description = "In percent (100 = the size in Lunar Client).",
		subcategory = "Lunar Features", min = 50, max = 200, step = 5)
	public int apolloTeamSize = 100;

	@Switch(title = "Glow", description = "Colours the outline of players a server marks with Lunar Client's Glow: visible through walls, like a spectral arrow. Lunar Client shows them itself, so it's off there by default; on OneClient it's on. Restart the game after turning it on.",
		subcategory = "Lunar Features")
	public boolean apolloGlow = false;

	@Switch(title = "Colored Fire", description = "Flames on burning players in the colour the server picked for them (Lunar Client's Colored Fire). Lunar Client shows them itself, so it's off there by default; on OneClient it's on. Restart the game after turning it on.",
		subcategory = "Lunar Features")
	public boolean apolloFire = false;

	@Switch(title = "Nametags", description = "The lines servers send for over players' heads (Lunar Client's Nametags): clan or rank lines, or a different name. Lunar Client shows them itself, so it's off there by default; on OneClient it's on. Restart the game after turning it on.",
		subcategory = "Lunar Features")
	public boolean apolloNametags = false;

	// ---------- Hurt Camera ----------

	@Slider(title = "Hurt Camera Intensity", description = "How much the screen shakes when you take damage. Vanilla is 14, 0 turns it off. (Minecraft's own Damage Tilt setting still multiplies this.)",
		subcategory = "Hurt Camera", min = 0, max = 100, step = 0.1f)
	public float hurtCamIntensity = VANILLA_HURT_CAM;

	@Button(title = "Reset Hurt Camera", description = "Set the hurt camera back to vanilla Minecraft's value (14).",
		subcategory = "Hurt Camera", text = "Reset")
	public void resetHurtCam() {
		setOption("hurtCamIntensity", VANILLA_HURT_CAM);
	}

	// Change a setting from code and save it
	public void setOption(String id, Object value) {
		try {
			Field f = PotPvPUtilsConfig.class.getField(id);
			f.set(this, value);
		} catch (ReflectiveOperationException e) {
			PotPvPUtils.LOGGER.warn("Nexus Classic: can't set {} ({})", id, e.toString());
		}
		save();
	}

	// ---------- Saving and loading (config/potpvputils.json) ----------

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	// Set by OneConfigSupport on OneClient: after every save, so the right shift page shows the same values
	public static volatile Runnable onSaved;

	// Saved alongside the settings: the old OneClient edition's settings were looked for once (importOldSettings)
	static final String IMPORTED_KEY = "importedOldSettings";
	private boolean importedOldSettings;

	// Settings that are on by default when OneConfig is there (OneClient), as in the old OneClient edition (1.0.21).
	// Lunar Client has its own pause menu Multiplayer button, pack organizer and Apollo, so they're off there.
	public static final String[] ONECONFIG_DEFAULTS_ON = {"serverListButton", "packManager", "apolloWaypoints", "apolloNotifications", "apolloCooldowns", "apolloTeams", "apolloGlow", "apolloFire", "apolloNametags"};

	// The old OneClient edition's key binds (OneConfig binds, "keyCodes" like "key.keyboard.b"), moved to the normal
	// key binds on the first tick (Keys.importOldKeys). Null = nothing to move.
	public static String oldFreelookKey;
	public static String oldHideWaypointsKey;

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("potpvputils.json");
	}

	// Every setting field (the ones with a settings annotation)
	public static boolean isSetting(Field f) {
		return !Modifier.isStatic(f.getModifiers())
			&& (f.isAnnotationPresent(Switch.class) || f.isAnnotationPresent(Slider.class) || f.isAnnotationPresent(Dropdown.class));
	}

	// A setting that only matters without OneConfig (hidden on OneClient)
	public static boolean withoutOneConfigOnly(Field f) {
		return f.isAnnotationPresent(WithoutOneConfig.class);
	}

	// A setting that does nothing on this Minecraft version (greyed out, its value only kept)
	public static boolean notInThisVersion(Field f) {
		return f.isAnnotationPresent(NotInThisVersion.class);
	}

	public static PotPvPUtilsConfig load(boolean oneConfig) {
		FabricLoader loader = FabricLoader.getInstance();
		return load(file(), loader.getGameDir(), oneConfig);
	}

	// path = our file; gameDir = where OneConfig keeps its profiles (the old OneClient edition's file may be there)
	static PotPvPUtilsConfig load(Path path, Path gameDir, boolean oneConfig) {
		PotPvPUtilsConfig config = new PotPvPUtilsConfig();
		JsonObject ours = read(path);
		JsonObject old = null;
		boolean imported = ours != null && ours.has(IMPORTED_KEY) && ours.get(IMPORTED_KEY).isJsonPrimitive()
			&& ours.get(IMPORTED_KEY).getAsBoolean();
		if (!imported) {
			Path oldFile = oldOneClientFile(gameDir);
			if (oldFile != null && !sameFile(oldFile, path)) old = read(oldFile);
			if (old != null) PotPvPUtils.LOGGER.info("Nexus Classic: taking over the settings of the old OneClient edition from {}", oldFile);
		}
		if (oneConfig) {
			for (String name : ONECONFIG_DEFAULTS_ON) {
				if ((ours == null || !ours.has(name)) && (old == null || !old.has(name))) config.setField(name, true);
			}
		}
		if (ours != null) config.apply(ours);
		if (old != null) config.apply(old); // the file the player last used on OneClient wins, once
		if (!imported) {
			// The old edition kept its key binds in the same file (on OneClient without a profile it IS our file)
			JsonObject keys = old != null ? old : ours;
			if (keys != null) {
				oldFreelookKey = oneConfigKey(keys, "freelookKey");
				oldHideWaypointsKey = oneConfigKey(keys, "apolloHideKey");
			}
		}
		config.importedOldSettings = true;
		config.save(path);
		return config;
	}

	// The old OneClient edition saved with OneConfig: to config/potpvputils.json without a OneConfig profile (the same
	// file as ours, same field names, so nothing to do), or to profiles/<active profile>/potpvputils.json with one.
	static Path oldOneClientFile(Path gameDir) {
		if (gameDir == null) return null;
		JsonObject profiles = read(gameDir.resolve("oneconfig").resolve("profiles.json"));
		if (profiles == null || !profiles.has("activeProfile") || !profiles.get("activeProfile").isJsonPrimitive()) return null;
		String profile = profiles.get("activeProfile").getAsString().trim();
		if (profile.isEmpty() || profile.contains("/") || profile.contains("\\") || profile.contains("..")) return null;
		Path file = gameDir.resolve("profiles").resolve(profile).resolve("potpvputils.json");
		return Files.isRegularFile(file) ? file : null;
	}

	// A OneConfig key bind as saved by OneConfig: {"class": "...", "keyCodes": ["key.keyboard.b"]}. One plain key only.
	static String oneConfigKey(JsonObject json, String name) {
		try {
			JsonElement e = json.get(name);
			if (e == null || !e.isJsonObject()) return null;
			JsonElement codes = e.getAsJsonObject().get("keyCodes");
			if (codes == null || !codes.isJsonArray() || codes.getAsJsonArray().size() != 1) return null;
			String key = codes.getAsJsonArray().get(0).getAsString();
			return key.startsWith("key.keyboard.") || key.startsWith("key.mouse.") ? key : null;
		} catch (RuntimeException ex) {
			return null;
		}
	}

	private static boolean sameFile(Path a, Path b) {
		try {
			return Files.exists(a) && Files.exists(b) && Files.isSameFile(a, b);
		} catch (Exception e) {
			return a.toAbsolutePath().normalize().equals(b.toAbsolutePath().normalize());
		}
	}

	private static JsonObject read(Path path) {
		if (path == null || !Files.isRegularFile(path)) return null;
		try (Reader reader = Files.newBufferedReader(path)) {
			JsonElement root = JsonParser.parseReader(reader);
			return root.isJsonObject() ? root.getAsJsonObject() : null;
		} catch (Exception e) {
			PotPvPUtils.LOGGER.warn("Nexus Classic: couldn't read {}, using defaults ({})", path, e.toString());
			return null;
		}
	}

	// Every setting the file has with the right type; anything else keeps its current value
	void apply(JsonObject json) {
		for (Field f : PotPvPUtilsConfig.class.getFields()) {
			if (!isSetting(f) || !json.has(f.getName())) continue;
			JsonElement value = json.get(f.getName());
			try {
				Object v = GSON.fromJson(value, f.getType());
				if (v == null) continue;
				if (f.getType() == String.class && !allowed(f, (String) v)) continue;
				f.set(this, v);
			} catch (Exception e) {
				// Wrong type in the file: keep the value
			}
		}
	}

	// A dropdown only takes one of its options
	private static boolean allowed(Field f, String value) {
		Dropdown d = f.getAnnotation(Dropdown.class);
		if (d == null) return true;
		for (String option : d.options()) if (option.equals(value)) return true;
		return false;
	}

	private void setField(String name, Object value) {
		try {
			PotPvPUtilsConfig.class.getField(name).set(this, value);
		} catch (ReflectiveOperationException ignored) {
		}
	}

	JsonObject toJson() {
		JsonObject json = new JsonObject();
		for (Field f : PotPvPUtilsConfig.class.getFields()) {
			if (!isSetting(f)) continue;
			try {
				json.add(f.getName(), GSON.toJsonTree(f.get(this)));
			} catch (IllegalAccessException ignored) {
			}
		}
		json.addProperty(IMPORTED_KEY, importedOldSettings);
		return json;
	}

	public void save() {
		save(file());
	}

	private void save(Path path) {
		try {
			Files.createDirectories(path.getParent());
			try (Writer writer = Files.newBufferedWriter(path)) {
				GSON.toJson(toJson(), writer);
			}
		} catch (Exception e) {
			PotPvPUtils.LOGGER.warn("Nexus Classic: couldn't save {} ({})", path, e.toString());
		}
		Runnable listener = onSaved;
		if (listener != null) {
			try {
				listener.run();
			} catch (Throwable t) {
				PotPvPUtils.LOGGER.warn("Nexus Classic: couldn't update the OneConfig page ({})", t.toString());
			}
		}
	}

	boolean isToggleMode() {
		return "Toggle".equals(keyBehaviour);
	}

	CameraType freelookCameraType() {
		if ("Third Person (Front)".equals(perspective)) return CameraType.THIRD_PERSON_FRONT;
		if ("First Person".equals(perspective)) return CameraType.FIRST_PERSON;
		return CameraType.THIRD_PERSON_BACK;
	}
}
