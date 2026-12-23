package io.github.resister.potpvputils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// One settings store on every client (#1338): defaults, OneClient defaults, taking over the old OneClient edition
class PotPvPUtilsConfigTest {

	@TempDir
	Path game;

	Path ours;

	// what the old OneClient edition (OneConfig) wrote: flat, field names as keys, key binds as objects
	static final String OLD = "{\"hitDelayFix\": false, \"shinyPotsStrength\": 50, \"packManager\": false, \"clearGlass\": \"All\","
		+ " \"hurtCamIntensity\": 3.5, \"apolloWaypoints\": false, \"serverListButton\": false,"
		+ " \"freelookKey\": {\"class\": \"org.polyfrost.oneconfig.api.ui.v1.keybind.BindNotInScreen\", \"keyCodes\": [\"key.keyboard.b\"]},"
		+ " \"apolloHideKey\": {\"class\": \"org.polyfrost.oneconfig.api.ui.v1.keybind.BindNotInScreen\"}}";

	@BeforeEach
	void setUp() {
		ours = game.resolve("config").resolve("potpvputils.json");
		PotPvPUtilsConfig.oldFreelookKey = null;
		PotPvPUtilsConfig.oldHideWaypointsKey = null;
	}

	void write(Path p, String text) throws Exception {
		Files.createDirectories(p.getParent());
		Files.writeString(p, text, StandardCharsets.UTF_8);
	}

	JsonObject saved() throws Exception {
		return JsonParser.parseString(Files.readString(ours)).getAsJsonObject();
	}

	// The same file is used by the builds for other Minecraft versions: a setting this one doesn't have keeps its value
	@Test
	void aSettingThisVersionDoesNotHaveKeepsItsSavedValue() throws Exception {
		write(ours, "{\"legacyCatchUp\": false, \"" + PotPvPUtilsConfig.IMPORTED_KEY + "\": true}");
		PotPvPUtilsConfig.load(ours, game, false);
		assertFalse(saved().get("legacyCatchUp").getAsBoolean());
		assertTrue(PotPvPUtilsConfig.notInThisVersion(PotPvPUtilsConfig.class.getField("legacyCatchUp")));
		assertFalse(PotPvPUtilsConfig.notInThisVersion(PotPvPUtilsConfig.class.getField("hitDelayFix")));
	}

	@Test
	void freshOnLunarOrFabricUsesTheCodeDefaults() throws Exception {
		PotPvPUtilsConfig c = PotPvPUtilsConfig.load(ours, game, false);
		assertTrue(c.hitDelayFix);
		assertTrue(c.legacyEatDrop, "Q While Eating is on by default (#1337)");
		assertFalse(c.packManager);
		assertFalse(c.serverListButton);
		assertFalse(c.apolloCooldowns);
		assertTrue(saved().get(PotPvPUtilsConfig.IMPORTED_KEY).getAsBoolean());
		assertTrue(saved().has("legacyEatDrop"));
	}

	@Test
	void freshWithOneConfigGetsTheOneClientDefaults() throws Exception {
		PotPvPUtilsConfig c = PotPvPUtilsConfig.load(ours, game, true);
		assertTrue(c.packManager);
		assertTrue(c.serverListButton);
		assertTrue(c.apolloWaypoints);
		assertTrue(c.apolloNotifications);
		assertTrue(c.apolloCooldowns);
	}

	@Test
	void savedValuesWinOverTheOneClientDefaults() throws Exception {
		write(ours, "{\"packManager\": false, \"apolloCooldowns\": false, \"importedOldSettings\": true}");
		PotPvPUtilsConfig c = PotPvPUtilsConfig.load(ours, game, true);
		assertFalse(c.packManager, "a player coming from Lunar keeps their own choice");
		assertFalse(c.apolloCooldowns);
		assertTrue(c.apolloWaypoints, "missing from the file: OneClient default");
	}

	@Test
	void takesOverTheOldEditionFromTheActiveOneConfigProfileOnce() throws Exception {
		write(game.resolve("oneconfig").resolve("profiles.json"), "{\"activeProfile\": \"Main\", \"ownedProfileSubdirs\": []}");
		write(game.resolve("profiles").resolve("Main").resolve("potpvputils.json"), OLD);
		PotPvPUtilsConfig c = PotPvPUtilsConfig.load(ours, game, true);
		assertFalse(c.hitDelayFix);
		assertEquals(50, c.shinyPotsStrength);
		assertFalse(c.packManager, "an old saved value beats the OneClient default");
		assertEquals("All", c.clearGlass);
		assertEquals(3.5f, c.hurtCamIntensity, 0.0001f);
		assertFalse(c.apolloWaypoints);
		assertTrue(c.apolloCooldowns, "not in the old file: OneClient default");
		assertEquals("key.keyboard.b", PotPvPUtilsConfig.oldFreelookKey);
		assertNull(PotPvPUtilsConfig.oldHideWaypointsKey, "an unbound OneConfig key moves nothing");
		// the store doesn't keep OneConfig's key objects
		assertFalse(saved().has("freelookKey"));

		// next start: the store is the only source, a later change to the old file is not read again
		write(game.resolve("profiles").resolve("Main").resolve("potpvputils.json"), "{\"hitDelayFix\": true}");
		PotPvPUtilsConfig.oldFreelookKey = null;
		PotPvPUtilsConfig again = PotPvPUtilsConfig.load(ours, game, true);
		assertFalse(again.hitDelayFix);
		assertNull(PotPvPUtilsConfig.oldFreelookKey);
	}

	@Test
	void oldEditionWithoutAProfileWroteOurOwnFile() throws Exception {
		// OneConfig without a profile saves to config/potpvputils.json: the same file, read as it is
		write(ours, OLD);
		PotPvPUtilsConfig c = PotPvPUtilsConfig.load(ours, game, true);
		assertFalse(c.hitDelayFix);
		assertEquals("key.keyboard.b", PotPvPUtilsConfig.oldFreelookKey);
		assertFalse(saved().has("freelookKey"));
	}

	@Test
	void aLunar1025FileKeepsEverything() throws Exception {
		write(ours, "{\"hitDelayFix\": false, \"packManager\": true, \"blockHitSprintReset\": false, \"serverSuggestions\": false}");
		PotPvPUtilsConfig c = PotPvPUtilsConfig.load(ours, game, false);
		assertFalse(c.hitDelayFix);
		assertTrue(c.packManager);
		assertFalse(c.blockHitSprintReset);
		assertFalse(c.serverSuggestions);
		assertTrue(c.legacyEatDrop, "new setting: default");
		assertNull(PotPvPUtilsConfig.oldFreelookKey);
	}

	@Test
	void badValuesKeepTheDefault() throws Exception {
		write(ours, "{\"clearGlass\": \"Everything\", \"shinyPotsStrength\": \"lots\", \"hitDelayFix\": null}");
		PotPvPUtilsConfig c = PotPvPUtilsConfig.load(ours, game, false);
		assertEquals("Off", c.clearGlass, "not one of the dropdown's options");
		assertEquals(80, c.shinyPotsStrength);
		assertTrue(c.hitDelayFix);
	}

	@Test
	void profileNamesThatLeaveTheFolderAreIgnored() throws Exception {
		write(game.resolve("oneconfig").resolve("profiles.json"), "{\"activeProfile\": \"../config\"}");
		assertNull(PotPvPUtilsConfig.oldOneClientFile(game));
		write(game.resolve("oneconfig").resolve("profiles.json"), "{\"activeProfile\": \"\"}");
		assertNull(PotPvPUtilsConfig.oldOneClientFile(game));
	}

	@Test
	void oneConfigKeysOnlyTakeOnePlainKey() {
		JsonObject json = JsonParser.parseString("{\"a\": {\"keyCodes\": [\"key.keyboard.left.alt\"]}, \"b\": {\"keyCodes\": [\"key.keyboard.left.control\", \"key.keyboard.b\"]},"
			+ " \"c\": {\"keyCodes\": [\"key.mouse.4\"]}, \"d\": true, \"e\": {\"keyCodes\": [\"rm -rf\"]}}").getAsJsonObject();
		assertEquals("key.keyboard.left.alt", PotPvPUtilsConfig.oneConfigKey(json, "a"));
		assertNull(PotPvPUtilsConfig.oneConfigKey(json, "b"), "combinations aren't moved");
		assertEquals("key.mouse.4", PotPvPUtilsConfig.oneConfigKey(json, "c"));
		assertNull(PotPvPUtilsConfig.oneConfigKey(json, "d"));
		assertNull(PotPvPUtilsConfig.oneConfigKey(json, "e"));
		assertNull(PotPvPUtilsConfig.oneConfigKey(json, "missing"));
	}
}
