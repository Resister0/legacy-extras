package io.github.resister.potpvputils.visuals;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ServerMemoryTest {

	@TempDir
	Path dir;

	static Suggestion tooltipsOff() throws Exception {
		return SuggestionTest.parse("{\"v\":1,\"name\":\"Lifesteal\",\"scope\":\"lifesteal\",\"settings\":{\"overflowanimations:tooltipStyleRendering\":false}}");
	}

	@Test
	void keysIgnoreCasePortAndTrailingDot() {
		assertEquals("play.example.net#lifesteal", ServerMemory.key("Play.Example.NET:25565", "lifesteal"));
		assertEquals("play.example.net", ServerMemory.key("play.example.net.", ""));
		assertEquals("play.example.net:25570", ServerMemory.key("play.example.net:25570", null));
	}

	@Test
	void firstTimeAsksOnlyForWhatWouldChange() throws Exception {
		ServerMemory.Plan plan = ServerMemory.plan(tooltipsOff(), null, Map.of("overflowanimations:tooltipStyleRendering", true), false);
		assertEquals(ServerMemory.Action.ASK, plan.action());
		assertEquals(Map.of("overflowanimations:tooltipStyleRendering", false), plan.changes());
		assertFalse(plan.changed());
		// already as suggested: no question at all
		assertEquals(ServerMemory.Action.NOTHING, ServerMemory.plan(tooltipsOff(), null, Map.of("overflowanimations:tooltipStyleRendering", false), false).action());
		// Not now this session: no question
		assertEquals(ServerMemory.Action.NOTHING, ServerMemory.plan(tooltipsOff(), null, Map.of("overflowanimations:tooltipStyleRendering", true), true).action());
	}

	@Test
	void applyIsRememberedAndUsedWithoutAsking() throws Exception {
		ServerMemory m = ServerMemory.load(dir.resolve("servers.json"));
		Suggestion s = tooltipsOff();
		m.remember("a#lifesteal", "Lifesteal", ServerMemory.Decision.APPLY, s.settings(), "2026-12-16");
		m.save();
		ServerMemory again = ServerMemory.load(dir.resolve("servers.json"));
		ServerMemory.Entry e = again.get("a#lifesteal");
		assertEquals(ServerMemory.Decision.APPLY, e.decision());
		assertEquals(s.fingerprint(), e.fingerprint());
		assertEquals(Map.of("overflowanimations:tooltipStyleRendering", false), e.settings());
		ServerMemory.Plan plan = ServerMemory.plan(s, e, Map.of("overflowanimations:tooltipStyleRendering", true), false);
		assertEquals(ServerMemory.Action.APPLY, plan.action());
	}

	@Test
	void aChangedListAsksAgain() throws Exception {
		ServerMemory m = ServerMemory.load(null);
		m.remember("a", "A", ServerMemory.Decision.APPLY, tooltipsOff().settings(), null);
		Suggestion more = SuggestionTest.parse("{\"v\":1,\"settings\":{\"overflowanimations:tooltipStyleRendering\":false,\"nexusclassic:legacyPotionColors\":true}}");
		ServerMemory.Plan plan = ServerMemory.plan(more, m.get("a"), Map.of("overflowanimations:tooltipStyleRendering", true, "nexusclassic:legacyPotionColors", false), false);
		assertEquals(ServerMemory.Action.ASK, plan.action());
		assertTrue(plan.changed());
	}

	@Test
	void neverMeansNever() throws Exception {
		ServerMemory m = ServerMemory.load(dir.resolve("s.json"));
		m.remember("a", "A", ServerMemory.Decision.NEVER, tooltipsOff().settings(), null);
		m.save();
		ServerMemory.Entry e = ServerMemory.load(dir.resolve("s.json")).get("a");
		assertEquals(ServerMemory.Decision.NEVER, e.decision());
		assertTrue(e.settings().isEmpty()); // nothing of the server's kept
		assertEquals(ServerMemory.Action.NEVER, ServerMemory.plan(tooltipsOff(), e, Map.of("overflowanimations:tooltipStyleRendering", true), false).action());
	}

	@Test
	void forgetAsksAgain() throws Exception {
		ServerMemory m = ServerMemory.load(null);
		m.remember("a", "A", ServerMemory.Decision.NEVER, Map.of(), null);
		assertTrue(m.forget("a"));
		assertFalse(m.forget("a"));
		assertNull(m.get("a"));
		assertEquals(ServerMemory.Action.ASK, ServerMemory.plan(tooltipsOff(), m.get("a"), Map.of("overflowanimations:tooltipStyleRendering", true), false).action());
	}

	@Test
	void restoreGivesBackOnlyWhatThePlayerDidntChangeThemselves() {
		Map<String, Object> previous = new LinkedHashMap<>();
		previous.put("overflowanimations:tooltipStyleRendering", true);
		previous.put("nexusclassic:legacyPotionColors", false);
		previous.put("overflowanimations:itemGlint", "V1_7");
		Map<String, Object> applied = new LinkedHashMap<>();
		applied.put("overflowanimations:tooltipStyleRendering", false);
		applied.put("nexusclassic:legacyPotionColors", true);
		applied.put("overflowanimations:itemGlint", "V1_8");
		ServerMemory.Active a = new ServerMemory.Active("a", "A", previous, applied);
		Map<String, Object> current = new HashMap<>();
		current.put("overflowanimations:tooltipStyleRendering", false); // still the server's: back to the player's
		current.put("nexusclassic:legacyPotionColors", false);          // the player changed it meanwhile: kept
		// itemGlint can't be read right now (mod gone): left alone
		Map<String, Object> back = ServerMemory.restore(a, current);
		assertEquals(Map.of("overflowanimations:tooltipStyleRendering", true), back);
	}

	@Test
	void activeSurvivesARestart() throws Exception {
		Path file = dir.resolve("servers.json");
		ServerMemory m = ServerMemory.load(file);
		m.setActive(new ServerMemory.Active("a#x", "X", Map.of("nexusclassic:shinyPotsStrength", 80), Map.of("nexusclassic:shinyPotsStrength", 40)));
		m.save();
		ServerMemory.Active a = ServerMemory.load(file).active();
		assertEquals("a#x", a.key());
		assertEquals(80, a.previous().get("nexusclassic:shinyPotsStrength"));
		assertEquals(Integer.class, a.previous().get("nexusclassic:shinyPotsStrength").getClass());
		m.setActive(null);
		m.save();
		assertNull(ServerMemory.load(file).active());
	}

	@Test
	void aBrokenFileStartsEmpty() throws Exception {
		Path file = dir.resolve("servers.json");
		Files.writeString(file, "{broken", StandardCharsets.UTF_8);
		ServerMemory m = ServerMemory.load(file);
		assertTrue(m.entries().isEmpty());
		assertNull(m.active());
		Files.writeString(file, "{\"servers\":{\"a\":{\"decision\":\"maybe\"},\"b\":{\"decision\":\"never\",\"name\":\"B\"}}}", StandardCharsets.UTF_8);
		m = ServerMemory.load(file);
		assertEquals(1, m.entries().size());
		assertEquals("B", m.get("b").name());
	}

	@Test
	void numbersCompareByValue() {
		assertTrue(ServerMemory.same(80, 80.0));
		assertFalse(ServerMemory.same(null, false));
		assertFalse(ServerMemory.same("V1_7", "V1_8"));
	}
}
