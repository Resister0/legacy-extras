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
import io.github.resister.potpvputils.config.Slider;
import io.github.resister.potpvputils.config.Switch;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;

// Lunar Client edition: no OneConfig. Everything here shows up in Nexus Classic' own settings screen (PotPvPConfigScreen,
// opened from Mod Menu or the "Open Nexus Classic Settings" key) and is saved to config/potpvputils.json.
// Same fields and annotation attributes as the OneClient edition (own annotations in .config), so features are shared.
public class PotPvPUtilsConfig {

	// Vanilla Minecraft's hurt camera strength
	public static final float VANILLA_HURT_CAM = 14.0F;

	// ---------- Hit Delay Fix ----------

	@Switch(title = "Hit Delay Fix", description = "Removes the delay after missing a hit (useful on servers with 1.7/1.8 combat).", subcategory = "Hit Delay Fix")
	public boolean hitDelayFix = true;

	@Switch(title = "Block-hit Sprint Reset", description = "On Nexus Players only (nexusplayers.net), on ladders with 1.7 combat: blocking with your sword stops your sprint at once, like on 1.7, instead of a ping later. Letting go sprints again by the normal rules. The server tells the mod when this applies; elsewhere nothing changes.",
		subcategory = "Hit Delay Fix")
	public boolean blockHitSprintReset = true;

	// ---------- Server Suggestions ----------

	@Switch(title = "Server Suggestions", description = "Servers can recommend visual settings (for example to turn off the old tooltip style when their resource pack has its own tooltips). You're always asked first: Apply, Not now or Never. Your own settings come back when you leave. Restart the game after turning this on.",
		subcategory = "Server Suggestions")
	public boolean serverSuggestions = true;

	// ---------- Server List ----------

	@Switch(title = "Hide Pause Menu Icons", description = "Hides the row of small icon buttons in the pause menu (Report Bugs, Feedback, Player Reporting, mod buttons). The gap they leave is closed.",
		subcategory = "Server List")
	public boolean hidePauseIcons = true;

	@Switch(title = "Move Server Links Button", description = "On servers that have links, the Server Links button moves to the bottom-left corner of the pause menu, so the other buttons stay where they always are.",
		subcategory = "Server List")
	public boolean moveServerLinks = true;

	@Switch(title = "Keep Menus Open on World Change", description = "When a server moves you to another world (lobby to game etc.), the menu you had open (pause menu, Options...) comes back after the loading screen. Chat already stays open in 26.3. Inventories and chests still close.",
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

	@Switch(title = "Pack Manager", description = "Use Nexus Classic's resource pack screen (folders, search, drag and drop, shift-delete, transparent background). Off by default because Lunar Client has its own pack organizer; turn it on if you prefer this one (it replaces the pack screen) or don't play on Lunar.",
		subcategory = "Resource Packs")
	public boolean packManager = false;

	@Button(title = "Pack Converter", description = "Turns 1.7 / 1.8 resource packs into 26.3 packs on your PC. Pick the folder with the old packs and the folder the new ones go to. Your old packs stay as they are.",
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

	@Switch(title = "Freelook", description = "Turn freelook on or off. The key is in Options > Controls > Key Binds (default Left Alt). If you use Lunar Client's own Freelook mod, turn one of them off so they don't fight.", subcategory = "Freelook")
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

	// Lunar Features: off by default (Lunar Client has these itself), for using this edition on other clients
	@Switch(title = "Server Waypoints", description = "Shows waypoints from servers that use Lunar's Apollo (box on the block, name and distance), like on Lunar Client. Off by default since Lunar Client already shows them; turn on if you use this mod on another client. Restart the game after turning it on.",
		subcategory = "Lunar Features")
	public boolean apolloWaypoints = false;

	@Switch(title = "Hide Spawn Waypoint", description = "Don't show the server's \"Spawn\" waypoint.", subcategory = "Lunar Features")
	public boolean apolloHideSpawn = false;

	@Switch(title = "Server Notifications", description = "Shows Apollo notifications from the server as pop-ups (top right). Off by default since Lunar Client already shows them. Restart the game after turning it on.",
		subcategory = "Lunar Features")
	public boolean apolloNotifications = false;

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

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("potpvputils.json");
	}

	// Every setting field (the ones with a settings annotation)
	public static boolean isSetting(Field f) {
		return !Modifier.isStatic(f.getModifiers())
			&& (f.isAnnotationPresent(Switch.class) || f.isAnnotationPresent(Slider.class) || f.isAnnotationPresent(Dropdown.class));
	}

	public static PotPvPUtilsConfig load() {
		PotPvPUtilsConfig config = new PotPvPUtilsConfig();
		Path path = file();
		if (Files.exists(path)) {
			try (Reader reader = Files.newBufferedReader(path)) {
				JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
				for (Field f : PotPvPUtilsConfig.class.getFields()) {
					if (!isSetting(f) || !json.has(f.getName())) continue;
					JsonElement value = json.get(f.getName());
					try {
						f.set(config, GSON.fromJson(value, f.getType()));
					} catch (Exception e) {
						// Wrong type in the file: keep the default
					}
				}
			} catch (Exception e) {
				PotPvPUtils.LOGGER.warn("Nexus Classic: couldn't read {}, using defaults ({})", path, e.toString());
			}
		}
		config.save();
		return config;
	}

	public void save() {
		JsonObject json = new JsonObject();
		for (Field f : PotPvPUtilsConfig.class.getFields()) {
			if (!isSetting(f)) continue;
			try {
				json.add(f.getName(), GSON.toJsonTree(f.get(this)));
			} catch (IllegalAccessException ignored) {
			}
		}
		Path path = file();
		try {
			Files.createDirectories(path.getParent());
			try (Writer writer = Files.newBufferedWriter(path)) {
				GSON.toJson(json, writer);
			}
		} catch (Exception e) {
			PotPvPUtils.LOGGER.warn("Nexus Classic: couldn't save {} ({})", path, e.toString());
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
