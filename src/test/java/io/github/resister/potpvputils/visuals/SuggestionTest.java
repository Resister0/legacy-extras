package io.github.resister.potpvputils.visuals;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

class SuggestionTest {

	// The whitelist as the game would have it with OverflowAnimations installed
	static final Map<String, OptionSpec> SPECS = Map.of(
		"overflowanimations:tooltipStyleRendering", OptionSpec.bool("overflowanimations:tooltipStyleRendering"),
		"overflowanimations:itemGlint", OptionSpec.choice("overflowanimations:itemGlint", List.of("V1_7", "V1_8", "VANILLA")),
		"nexusclassic:legacyPotionColors", OptionSpec.bool("nexusclassic:legacyPotionColors"),
		"nexusclassic:shinyPotsStrength", OptionSpec.number("nexusclassic:shinyPotsStrength", 0, 100));
	static final Function<String, OptionSpec> WHITELIST = SPECS::get;

	static Suggestion parse(String json) throws Suggestion.Invalid {
		return Suggestion.parse(json.getBytes(StandardCharsets.UTF_8), WHITELIST);
	}

	@Test
	void readsTheOwnersExample() throws Exception {
		Suggestion s = parse("{\"v\":1,\"name\":\"Nexus Lifesteal\",\"scope\":\"lifesteal\",\"note\":\"Our pack has its own tooltips.\","
			+ "\"settings\":{\"overflowanimations:tooltipStyleRendering\":false}}");
		assertEquals("Nexus Lifesteal", s.name());
		assertEquals("lifesteal", s.scope());
		assertEquals("Our pack has its own tooltips.", s.note());
		assertEquals(Map.of("overflowanimations:tooltipStyleRendering", false), s.settings());
		assertTrue(s.skipped().isEmpty());
		assertNull(s.blockingEndsSprint());
	}

	@Test
	void skipsWhatIsNotOnTheWhitelistOrHasTheWrongValue() throws Exception {
		Suggestion s = parse("{\"v\":1,\"settings\":{"
			+ "\"overflowanimations:tooltipStyleRendering\":\"no\","   // wrong type
			+ "\"overflowanimations:itemGlint\":\"V1_9\","               // not a choice
			+ "\"overflowanimations:disableHurtCamera\":true,"           // not on the whitelist
			+ "\"minecraft:key.attack\":\"key.mouse.right\","           // keybinds never
			+ "\"nexusclassic:shinyPotsStrength\":101,"                  // out of range
			+ "\"nexusclassic:legacyPotionColors\":true}}");
		assertEquals(Map.of("nexusclassic:legacyPotionColors", true), s.settings());
		assertEquals(5, s.skipped().size());
	}

	@Test
	void numbersMustBeWholeAndInRange() throws Exception {
		assertEquals(80, parse("{\"v\":1,\"settings\":{\"nexusclassic:shinyPotsStrength\":80}}").settings().get("nexusclassic:shinyPotsStrength"));
		assertTrue(parse("{\"v\":1,\"settings\":{\"nexusclassic:shinyPotsStrength\":80.5}}").isEmpty());
		assertTrue(parse("{\"v\":1,\"settings\":{\"nexusclassic:shinyPotsStrength\":-1}}").isEmpty());
	}

	@Test
	void emptySettingsMeansNothingSuggestedHere() throws Exception {
		Suggestion s = parse("{\"v\":1,\"settings\":{}}");
		assertTrue(s.isEmpty());
		assertEquals("", s.scope());
	}

	@Test
	void refusesBrokenPayloads() {
		assertThrows(Suggestion.Invalid.class, () -> Suggestion.parse(new byte[0], WHITELIST));
		assertThrows(Suggestion.Invalid.class, () -> parse("not json"));
		assertThrows(Suggestion.Invalid.class, () -> parse("[1,2]"));
		assertThrows(Suggestion.Invalid.class, () -> parse("{\"settings\":{}}")); // no version
		assertThrows(Suggestion.Invalid.class, () -> parse("{\"v\":0,\"settings\":{}}"));
		assertThrows(Suggestion.Invalid.class, () -> parse("{\"v\":1}")); // no settings
		assertThrows(Suggestion.Invalid.class, () -> parse("{\"v\":1,\"settings\":[]}"));
		assertThrows(Suggestion.Invalid.class, () -> parse("{\"v\":1,\"scope\":\"Bad Scope!\",\"settings\":{}}"));
		assertThrows(Suggestion.Invalid.class, () -> parse("{\"v\":1,\"name\":5,\"settings\":{}}"));
		assertThrows(Suggestion.Invalid.class, () -> Suggestion.parse(new byte[] {(byte) 0xC3, (byte) 0x28}, WHITELIST)); // not UTF-8
		byte[] big = new byte[Suggestion.MAX_BYTES + 1];
		assertThrows(Suggestion.Invalid.class, () -> Suggestion.parse(big, WHITELIST));
		StringBuilder many = new StringBuilder("{\"v\":1,\"settings\":{");
		for (int i = 0; i <= Suggestion.MAX_SETTINGS; i++) many.append(i == 0 ? "" : ",").append("\"a:b").append(i).append("\":true");
		assertThrows(Suggestion.Invalid.class, () -> parse(many.append("}}").toString()));
	}

	@Test
	void newerVersionsWithExtraFieldsStillWork() throws Exception {
		Suggestion s = parse("{\"v\":2,\"future\":{\"x\":1},\"settings\":{\"nexusclassic:legacyPotionColors\":false}}");
		assertEquals(Map.of("nexusclassic:legacyPotionColors", false), s.settings());
	}

	@Test
	void namesAndNotesArePlainShortText() throws Exception {
		Suggestion s = parse("{\"v\":1,\"name\":\"\u00a7cRed\u00a7r  Server\\n\\u202Eevil\",\"note\":\"" + "x".repeat(500) + "\",\"settings\":{}}");
		assertEquals("Red Server evil", s.name());
		assertEquals(Suggestion.MAX_NOTE, s.note().length());
		assertNull(parse("{\"v\":1,\"name\":\"   \",\"settings\":{}}").name());
		assertEquals("ABC", parse("{\"v\":1,\"scope\":\"ABC\",\"settings\":{}}").scope().toUpperCase());
	}

	@Test
	void fingerprintIgnoresOrderButNotValues() throws Exception {
		Suggestion a = parse("{\"v\":1,\"settings\":{\"overflowanimations:tooltipStyleRendering\":false,\"nexusclassic:legacyPotionColors\":true}}");
		Suggestion b = parse("{\"v\":1,\"settings\":{\"nexusclassic:legacyPotionColors\":true,\"overflowanimations:tooltipStyleRendering\":false}}");
		Suggestion c = parse("{\"v\":1,\"settings\":{\"nexusclassic:legacyPotionColors\":false,\"overflowanimations:tooltipStyleRendering\":false}}");
		assertEquals(a.fingerprint(), b.fingerprint());
		assertNotEquals(a.fingerprint(), c.fingerprint());
	}

	@Test
	void readsTheCombatFlag() throws Exception {
		assertEquals(Boolean.TRUE, parse("{\"v\":1,\"settings\":{},\"combat\":{\"blockingEndsSprint\":true}}").blockingEndsSprint());
		assertEquals(Boolean.FALSE, parse("{\"v\":1,\"settings\":{},\"combat\":{\"blockingEndsSprint\":false}}").blockingEndsSprint());
		assertNull(parse("{\"v\":1,\"settings\":{},\"combat\":{\"blockingEndsSprint\":\"yes\"}}").blockingEndsSprint());
		assertNull(parse("{\"v\":1,\"settings\":{},\"combat\":true}").blockingEndsSprint());
		// the flag doesn't change the visual fingerprint (a resend after a profile change asks nothing again)
		assertEquals(parse("{\"v\":1,\"settings\":{}}").fingerprint(),
			parse("{\"v\":1,\"settings\":{},\"combat\":{\"blockingEndsSprint\":true}}").fingerprint());
	}

	@Test
	void readsTheEatDropFlag() throws Exception {
		// #1337: next to blockingEndsSprint; missing or not a boolean = null (off)
		Suggestion both = parse("{\"v\":1,\"settings\":{},\"combat\":{\"blockingEndsSprint\":true,\"legacyEatDrop\":true}}");
		assertEquals(Boolean.TRUE, both.blockingEndsSprint());
		assertEquals(Boolean.TRUE, both.legacyEatDrop());
		assertEquals(Boolean.FALSE, parse("{\"v\":1,\"settings\":{},\"combat\":{\"legacyEatDrop\":false}}").legacyEatDrop());
		assertNull(parse("{\"v\":1,\"settings\":{},\"combat\":{\"blockingEndsSprint\":true}}").legacyEatDrop());
		assertNull(parse("{\"v\":1,\"settings\":{},\"combat\":{\"legacyEatDrop\":1}}").legacyEatDrop());
		assertNull(parse("{\"v\":1,\"settings\":{}}").legacyEatDrop());
		// it doesn't change the visual fingerprint either
		assertEquals(parse("{\"v\":1,\"settings\":{}}").fingerprint(), both.fingerprint());
	}

	@Test
	void badIdsAreSkippedNotLookedUp() throws Exception {
		Suggestion s = Suggestion.parse("{\"v\":1,\"settings\":{\"no-colon\":true,\"x:\":true}}".getBytes(StandardCharsets.UTF_8),
			id -> {
				throw new AssertionError("looked up " + id);
			});
		assertTrue(s.isEmpty());
		assertEquals(2, s.skipped().size());
		assertFalse(s.skipped().get(0).isEmpty());
	}

	@Test
	void readsWhatAServerPluginSentOnTheLane() throws Exception {
		// byte for byte what the Nexus network's server side sent to a scripted client in a lane test
		Suggestion s = parse("{\"v\":1,\"name\":\"Lane Hub\",\"scope\":\"lane-hub\",\"note\":\"Lane test: our pack has its own tooltips.\","
			+ "\"settings\":{\"overflowanimations:tooltipStyleRendering\":false,\"nexusclassic:legacyPotionColors\":true,"
			+ "\"nexusclassic:shinyPotsStrength\":60},\"combat\":{\"blockingEndsSprint\":true}}");
		assertEquals("Lane Hub", s.name());
		assertEquals("lane-hub", s.scope());
		assertEquals(3, s.settings().size());
		assertEquals(60, s.settings().get("nexusclassic:shinyPotsStrength"));
		assertEquals(Boolean.TRUE, s.blockingEndsSprint());
		assertTrue(s.skipped().isEmpty());
	}

	@Test
	void readsTheHitFlags() throws Exception { // #1432
		Suggestion s = parse("{\"v\":1,\"settings\":{},\"combat\":{\"blockingEndsSprint\":true,\"sprintCrits\":true,\"lerpCatchUp\":4}}");
		assertEquals(Boolean.TRUE, s.sprintCrits());
		assertEquals(4, s.lerpCatchUp());
		Suggestion none = parse("{\"v\":1,\"settings\":{}}");
		assertNull(none.sprintCrits());
		assertEquals(0, none.lerpCatchUp());
		for (String bad : new String[] {"0", "-1", "2.5", "17", "\"4\"", "true", "null"}) {
			assertEquals(0, parse("{\"v\":1,\"settings\":{},\"combat\":{\"lerpCatchUp\":" + bad + "}}").lerpCatchUp(), bad);
		}
		assertEquals(16, parse("{\"v\":1,\"settings\":{},\"combat\":{\"lerpCatchUp\":16}}").lerpCatchUp());
		assertNull(parse("{\"v\":1,\"settings\":{},\"combat\":{\"sprintCrits\":1}}").sprintCrits());
		// the flags don't change the visual fingerprint
		assertEquals(none.fingerprint(), s.fingerprint());
	}
}
