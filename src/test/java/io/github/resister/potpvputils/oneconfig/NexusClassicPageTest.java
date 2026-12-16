package io.github.resister.potpvputils.oneconfig;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Map;
import java.util.TreeMap;

import io.github.resister.potpvputils.PotPvPUtilsConfig;
import org.junit.jupiter.api.Test;

// The OneConfig page only shows the store's settings: same names, same types, nothing missing, nothing extra.
// (The page class is only read here, never created: that would need a running OneConfig.)
class NexusClassicPageTest {

	static Map<String, Class<?>> fields(Class<?> c, boolean store) {
		Map<String, Class<?>> map = new TreeMap<>();
		for (Field f : c.getDeclaredFields()) {
			if (Modifier.isStatic(f.getModifiers()) || !Modifier.isPublic(f.getModifiers())) continue;
			if (store && !OneConfigSupport.shared(f)) continue;
			map.put(f.getName(), f.getType());
		}
		return map;
	}

	@Test
	void pageHasExactlyTheStoresSharedSettings() throws Exception {
		Class<?> page = Class.forName("io.github.resister.potpvputils.oneconfig.NexusClassicPage", false, getClass().getClassLoader());
		assertEquals(fields(PotPvPUtilsConfig.class, true), fields(page, false));
	}

	@Test
	void oneClientDefaultsAreSwitchesOnThePage() throws Exception {
		Class<?> page = Class.forName("io.github.resister.potpvputils.oneconfig.NexusClassicPage", false, getClass().getClassLoader());
		for (String name : PotPvPUtilsConfig.ONECONFIG_DEFAULTS_ON) {
			assertTrue(page.getField(name).getType() == boolean.class, name);
			assertTrue(PotPvPUtilsConfig.class.getField(name).getType() == boolean.class, name);
		}
	}

	@Test
	void valuesFromThePageAreConverted() {
		assertEquals(80, OneConfigSupport.convert(int.class, 80.0f));
		assertEquals(3.5f, OneConfigSupport.convert(float.class, 3.5));
		assertEquals(Boolean.TRUE, OneConfigSupport.convert(boolean.class, true));
		assertEquals("All", OneConfigSupport.convert(String.class, "All"));
		assertNull(OneConfigSupport.convert(boolean.class, "yes"));
		assertNull(OneConfigSupport.convert(int.class, "5"));
	}
}
