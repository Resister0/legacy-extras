package io.github.resister.potpvputils.respack;

import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;
import java.util.zip.*;
import javax.imageio.ImageIO;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// 1.7 / 1.8 -> 26.4 pack converter, on the player's own PC (same code as the PackConverter tool and the web page).
// Used by PackConverterScreen: scan(folder) lists the old packs (pack.mcmeta pack_format 1-3, zips and pack folders),
// start(packs, target) writes "<name> (26.4).zip" for each into target on its own low-priority thread. Old packs are
// never changed; outputs that already exist are skipped. A toast says when it's done.
public final class PackConverter {

	private static final Logger LOG = LoggerFactory.getLogger("NexusClassic");
	// The Minecraft version in the names of converted packs, and the pack formats they're good for: everything the converter
	// writes has the same place in 26.3 (format 97) and 26.4 (104), so a converted pack works in both without a warning.
	public static final String VERSION = "26.4";
	private static final int FORMAT_MIN = 97, FORMAT_MAX = 104;
	private static final Pattern OURS = Pattern.compile("(?i).*\\(26\\.[34]\\)(\\.zip)?");

	static final String MC = "assets/minecraft/", T = MC + "textures/";

	public static volatile boolean running;
	public static volatile String progress = "";
	public static volatile int doneCount, totalCount;
	private static volatile String finished;

	private PackConverter() {
	}

	// The result message once, or null
	public static String takeFinished() {
		String f = finished;
		finished = null;
		return f;
	}

	public record Scan(List<Path> old, int newer) {
	}

	// Packs in a folder (and its folders if subfolders): old ones to convert, and how many newer ones are left out
	public static Scan scan(Path dir, boolean subfolders) {
		List<Path> old = new ArrayList<>();
		int[] newer = {0};
		scan(dir, subfolders, old, newer, 0);
		return new Scan(old, newer[0]);
	}

	// The file a pack is converted to
	public static Path output(Path pack, Path target) {
		return target.resolve(pack.getFileName().toString().replaceAll("(?i)\\.zip$", "") + " (" + VERSION + ").zip");
	}

	// false = already converting
	public static synchronized boolean start(List<Path> packs, Path target) {
		if (running) return false;
		running = true;
		doneCount = 0;
		totalCount = packs.size();
		progress = "Starting...";
		List<Path> list = new ArrayList<>(packs);
		Thread thread = new Thread(() -> {
			String result;
			try {
				Files.createDirectories(target);
				int done = 0, skipped = 0, failed = 0;
				for (Path pack : list) {
					Path out = output(pack, target);
					String base = pack.getFileName().toString();
					progress = "Converting " + (doneCount + 1) + "/" + list.size() + ": " + base;
					if (Files.exists(out)) {
						skipped++;
					} else {
						try {
							Map<String, byte[]> files = Files.isDirectory(pack) ? readFolder(pack) : readZip(pack);
							writeZip(out, convert(files));
							done++;
						} catch (Throwable e) {
							failed++;
							LOG.warn("Pack converter: {} failed: {}", base, e.toString());
						}
					}
					doneCount++;
				}
				result = "Converted " + done + (done == 1 ? " pack" : " packs") + (skipped > 0 ? ", " + skipped + " were already done" : "")
					+ (failed > 0 ? ", " + failed + " failed (see the log)" : "");
				LOG.info("Pack converter: {} (into {})", result, target);
			} catch (Throwable e) {
				result = "Converting failed: " + e.getMessage();
				LOG.warn("Pack converter failed", e);
			}
			finished = result;
			running = false;
			String message = result;
			Minecraft mc = Minecraft.getInstance();
			mc.execute(() -> SystemToast.add(mc.gui.toastManager(), SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
				Component.literal("Pack Converter"), Component.literal(message)));
		}, "PackConverter");
		thread.setDaemon(true);
		thread.setPriority(Thread.MIN_PRIORITY);
		thread.start();
		return true;
	}

	private static final Pattern FORMAT = Pattern.compile("\"pack_format\"\\s*:\\s*(\\d+)");

	// Old pack = pack.mcmeta with pack_format 1-3 (1.6.1 - 1.12.2). null = no readable pack.mcmeta.
	private static Boolean isOld(byte[] meta) {
		if (meta == null) return null;
		Matcher m = FORMAT.matcher(new String(meta, StandardCharsets.UTF_8));
		if (!m.find()) return null;
		try {
			int f = Integer.parseInt(m.group(1));
			return f >= 1 && f <= 3;
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static void scan(Path dir, boolean subfolders, List<Path> old, int[] newer, int depth) {
		if (depth > 8) return;
		List<Path> entries;
		try (Stream<Path> s = Files.list(dir)) {
			entries = s.sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT))).collect(Collectors.toList());
		} catch (IOException e) {
			return;
		}
		for (Path p : entries) {
			String name = p.getFileName().toString();
			if (OURS.matcher(name).matches()) continue; // our own output
			try {
				Boolean o = null;
				if (Files.isDirectory(p)) {
					Path meta = p.resolve("pack.mcmeta");
					if (Files.isRegularFile(meta)) o = isOld(Files.readAllBytes(meta));
					else if (subfolders) scan(p, true, old, newer, depth + 1);
				} else if (name.toLowerCase(Locale.ROOT).endsWith(".zip")) {
					o = isOld(zipMeta(p));
				}
				if (o == null) continue;
				if (o) old.add(p);
				else newer[0]++;
			} catch (Exception ignored) {
				// Unreadable file, not a pack
			}
		}
	}

	// pack.mcmeta at the top of the zip, or inside one folder
	private static byte[] zipMeta(Path zip) throws IOException {
		try (ZipFile z = new ZipFile(zip.toFile())) {
			ZipEntry best = null;
			for (Enumeration<? extends ZipEntry> e = z.entries(); e.hasMoreElements();) {
				ZipEntry entry = e.nextElement();
				String n = entry.getName();
				if (n.equals("pack.mcmeta") || (n.endsWith("/pack.mcmeta") && n.indexOf('/') == n.length() - 12 && !n.startsWith("__MACOSX"))) {
					if (best == null || n.length() < best.getName().length()) best = entry;
				}
			}
			if (best == null) return null;
			try (InputStream is = z.getInputStream(best)) {
				return is.readAllBytes();
			}
		}
	}

	// ------------------------------------------------------------ reading / writing

	static Map<String, byte[]> readZip(Path zip) throws IOException {
		Map<String, byte[]> m = new LinkedHashMap<>();
		try (ZipFile z = new ZipFile(zip.toFile())) {
			for (Enumeration<? extends ZipEntry> e = z.entries(); e.hasMoreElements();) {
				ZipEntry entry = e.nextElement();
				if (entry.isDirectory()) continue;
				try (InputStream is = z.getInputStream(entry)) { m.put(entry.getName(), is.readAllBytes()); }
			}
		}
		return m;
	}

	static Map<String, byte[]> readFolder(Path dir) throws IOException {
		Map<String, byte[]> m = new LinkedHashMap<>();
		try (Stream<Path> s = Files.walk(dir)) {
			for (Path p : (Iterable<Path>) s.filter(Files::isRegularFile)::iterator) {
				m.put(dir.relativize(p).toString().replace('\\', '/'), Files.readAllBytes(p));
			}
		}
		return m;
	}

	static void writeZip(Path target, Map<String, byte[]> files) throws IOException {
		Path tmp = target.resolveSibling(target.getFileName() + ".part");
		try (ZipOutputStream zo = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp)))) {
			for (Map.Entry<String, byte[]> e : new TreeMap<>(files).entrySet()) {
				zo.putNextEntry(new ZipEntry(e.getKey()));
				zo.write(e.getValue());
				zo.closeEntry();
			}
		}
		Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
	}

	// ------------------------------------------------------------ images

	static BufferedImage image(byte[] data) throws IOException {
		BufferedImage img = ImageIO.read(new ByteArrayInputStream(data));
		if (img == null) throw new IOException("unreadable image");
		BufferedImage argb = new BufferedImage(img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_ARGB);
		argb.getGraphics().drawImage(img, 0, 0, null);
		return argb;
	}

	static byte[] png(BufferedImage img) throws IOException {
		ByteArrayOutputStream bo = new ByteArrayOutputStream();
		ImageIO.write(img, "png", bo);
		return bo.toByteArray();
	}

	// Crop (x, y, w, h) in vanilla pixels; s = how many times bigger than vanilla the sheet is (HD packs)
	static byte[] crop(BufferedImage b, double s, int x, int y, int w, int h) throws IOException {
		return compose(b, s, w, h, new int[][] { { x, y, w, h, 0 } });
	}

	// Pieces side by side: {x, y, w, h, destX}
	static byte[] compose(BufferedImage b, double s, int w, int h, int[][] pieces) throws IOException {
		BufferedImage c = new BufferedImage(Math.max(1, (int) Math.round(w * s)), Math.max(1, (int) Math.round(h * s)), BufferedImage.TYPE_INT_ARGB);
		var g = c.createGraphics();
		for (int[] p : pieces) {
			int sx = (int) Math.round(p[0] * s), sy = (int) Math.round(p[1] * s), sw = (int) Math.round(p[2] * s), sh = (int) Math.round(p[3] * s);
			int dx = (int) Math.round(p[4] * s);
			g.drawImage(b, dx, 0, dx + sw, sh, sx, sy, sx + sw, sy + sh, null);
		}
		g.dispose();
		return png(c);
	}

	// ------------------------------------------------------------ name tables (same as the web page)

	static final List<String> COLORS = List.of("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "silver", "cyan", "purple", "blue", "brown", "green", "red", "black");
	static String color(String c) { return c.equals("silver") ? "light_gray" : c; }
	static final Map<String, String> WOODS = Map.of("oak", "oak", "spruce", "spruce", "birch", "birch", "jungle", "jungle", "acacia", "acacia", "big_oak", "dark_oak", "roofed_oak", "dark_oak", "dark_oak", "dark_oak");

	static Map<String, String> table(String... kv) {
		Map<String, String> m = new HashMap<>();
		for (int i = 0; i < kv.length; i += 2) m.put(kv[i], kv[i + 1]);
		return m;
	}

	static final Map<String, String> BLOCKS = table(
		"grass_top", "grass_block_top", "grass_side", "grass_block_side", "grass_side_overlay", "grass_block_side_overlay", "grass_side_snowed", "grass_block_snow",
		"dirt_podzol_top", "podzol_top", "dirt_podzol_side", "podzol_side", "stone_granite", "granite", "stone_granite_smooth", "polished_granite",
		"stone_diorite", "diorite", "stone_diorite_smooth", "polished_diorite", "stone_andesite", "andesite", "stone_andesite_smooth", "polished_andesite",
		"stonebrick", "stone_bricks", "stonebrick_mossy", "mossy_stone_bricks", "stonebrick_cracked", "cracked_stone_bricks", "stonebrick_carved", "chiseled_stone_bricks",
		"cobblestone_mossy", "mossy_cobblestone", "brick", "bricks", "nether_brick", "nether_bricks", "hardened_clay", "terracotta",
		"quartz_block_chiseled", "chiseled_quartz_block", "quartz_block_chiseled_top", "chiseled_quartz_block_top", "quartz_block_lines", "quartz_pillar_side",
		"quartz_block_lines_top", "quartz_pillar_top", "quartz_ore", "nether_quartz_ore",
		"sandstone_normal", "sandstone", "sandstone_carved", "chiseled_sandstone", "sandstone_smooth", "cut_sandstone",
		"red_sandstone_normal", "red_sandstone", "red_sandstone_carved", "chiseled_red_sandstone", "red_sandstone_smooth", "cut_red_sandstone",
		"stone_slab_side", "smooth_stone_slab_side", "stone_slab_top", "smooth_stone", "ice_packed", "packed_ice",
		"pumpkin_face_off", "carved_pumpkin", "pumpkin_face_on", "jack_o_lantern", "furnace_front_off", "furnace_front",
		"door_wood_upper", "oak_door_top", "door_wood_lower", "oak_door_bottom", "door_iron_upper", "iron_door_top", "door_iron_lower", "iron_door_bottom",
		"trapdoor", "oak_trapdoor", "web", "cobweb", "torch_on", "torch", "redstone_torch_on", "redstone_torch", "rail_normal", "rail", "rail_normal_turned", "rail_corner",
		"rail_golden", "powered_rail", "rail_golden_powered", "powered_rail_on", "rail_activator", "activator_rail", "rail_activator_powered", "activator_rail_on",
		"rail_detector", "detector_rail", "rail_detector_powered", "detector_rail_on",
		"noteblock", "note_block", "mob_spawner", "spawner", "portal", "nether_portal", "reeds", "sugar_cane", "tallgrass", "short_grass", "deadbush", "dead_bush",
		"flower_rose", "poppy", "flower_dandelion", "dandelion", "flower_blue_orchid", "blue_orchid", "flower_allium", "allium", "flower_houstonia", "azure_bluet",
		"flower_tulip_red", "red_tulip", "flower_tulip_orange", "orange_tulip", "flower_tulip_white", "white_tulip", "flower_tulip_pink", "pink_tulip",
		"flower_oxeye_daisy", "oxeye_daisy", "mushroom_red", "red_mushroom", "mushroom_brown", "brown_mushroom", "waterlily", "lily_pad",
		"slime", "slime_block", "sponge_wet", "wet_sponge", "anvil_base", "anvil", "anvil_top_damaged_0", "anvil_top", "anvil_top_damaged_1", "chipped_anvil_top",
		"anvil_top_damaged_2", "damaged_anvil_top", "farmland_dry", "farmland", "farmland_wet", "farmland_moist", "prismarine_rough", "prismarine",
		"prismarine_dark", "dark_prismarine", "trip_wire", "tripwire", "trip_wire_source", "tripwire_hook", "itemframe_background", "item_frame",
		"dropper_front_horizontal", "dropper_front", "dropper_front_vertical", "dropper_front_vertical", "dispenser_front_horizontal", "dispenser_front",
		"piston_top_normal", "piston_top", "comparator_off", "comparator", "repeater_off", "repeater", "fire_layer_0", "fire_0", "fire_layer_1", "fire_1",
		"endframe_top", "end_portal_frame_top", "endframe_side", "end_portal_frame_side", "endframe_eye", "end_portal_frame_eye",
		"melon_stem_disconnected", "melon_stem", "pumpkin_stem_disconnected", "pumpkin_stem", "melon_stem_connected", "attached_melon_stem",
		"pumpkin_stem_connected", "attached_pumpkin_stem", "mushroom_block_skin_red", "red_mushroom_block", "mushroom_block_skin_brown", "brown_mushroom_block",
		"mushroom_block_skin_stem", "mushroom_stem", "command_block", "command_block_back",
		"double_plant_grass_bottom", "tall_grass_bottom", "double_plant_grass_top", "tall_grass_top", "double_plant_fern_bottom", "large_fern_bottom",
		"double_plant_fern_top", "large_fern_top", "double_plant_rose_bottom", "rose_bush_bottom", "double_plant_rose_top", "rose_bush_top",
		"double_plant_paeonia_bottom", "peony_bottom", "double_plant_paeonia_top", "peony_top", "double_plant_syringa_bottom", "lilac_bottom",
		"double_plant_syringa_top", "lilac_top", "double_plant_sunflower_bottom", "sunflower_bottom", "double_plant_sunflower_top", "sunflower_top",
		"double_plant_sunflower_front", "sunflower_front", "double_plant_sunflower_back", "sunflower_back",
		"redstone_lamp_off", "redstone_lamp", "redstone_lamp_on", "redstone_lamp_on",
		"redstone_dust_cross", "redstone_dust_dot", "redstone_dust_line", "redstone_dust_line0", "redstone_dust_cross_overlay", "redstone_dust_overlay");

	static final Pattern P_WOOL = Pattern.compile("wool_colored_(\\w+)"), P_PANE = Pattern.compile("glass_pane_top_(\\w+)"),
		P_GLASS = Pattern.compile("glass_(\\w+)"), P_CLAY = Pattern.compile("hardened_clay_stained_(\\w+)"), P_PLANKS = Pattern.compile("planks_(\\w+)"),
		P_LOG = Pattern.compile("log_(\\w+?)(_top)?"), P_LEAVES = Pattern.compile("leaves_(\\w+)"), P_SAPLING = Pattern.compile("sapling_(\\w+)"),
		P_DOOR = Pattern.compile("door_(\\w+)_(upper|lower)"), P_STAGE = Pattern.compile("(wheat|carrots|potatoes|nether_wart|cocoa)_stage_(\\d+)");

	static String blockName(String n) {
		if (BLOCKS.containsKey(n)) return BLOCKS.get(n);
		Matcher m;
		if ((m = P_WOOL.matcher(n)).matches() && COLORS.contains(m.group(1))) return color(m.group(1)) + "_wool";
		if ((m = P_PANE.matcher(n)).matches() && COLORS.contains(m.group(1))) return color(m.group(1)) + "_stained_glass_pane_top";
		if ((m = P_GLASS.matcher(n)).matches() && COLORS.contains(m.group(1))) return color(m.group(1)) + "_stained_glass";
		if ((m = P_CLAY.matcher(n)).matches() && COLORS.contains(m.group(1))) return color(m.group(1)) + "_terracotta";
		if ((m = P_PLANKS.matcher(n)).matches() && WOODS.containsKey(m.group(1))) return WOODS.get(m.group(1)) + "_planks";
		if ((m = P_LOG.matcher(n)).matches() && WOODS.containsKey(m.group(1))) return WOODS.get(m.group(1)) + "_log" + (m.group(2) == null ? "" : m.group(2));
		if ((m = P_LEAVES.matcher(n)).matches() && WOODS.containsKey(m.group(1))) return WOODS.get(m.group(1)) + "_leaves";
		if ((m = P_SAPLING.matcher(n)).matches() && WOODS.containsKey(m.group(1))) return WOODS.get(m.group(1)) + "_sapling";
		if ((m = P_DOOR.matcher(n)).matches() && WOODS.containsKey(m.group(1))) return WOODS.get(m.group(1)) + "_door_" + (m.group(2).equals("upper") ? "top" : "bottom");
		if ((m = P_STAGE.matcher(n)).matches()) return m.group(1) + "_stage" + m.group(2);
		return n;
	}

	static final Map<String, String> DYES = Map.of("black", "ink_sac", "blue", "lapis_lazuli", "brown", "cocoa_beans", "white", "bone_meal");
	static final Map<String, String> ITEMS = table(
		"apple_golden", "golden_apple", "bow_standby", "bow", "fishing_rod_uncast", "fishing_rod", "potion_bottle_drinkable", "potion",
		"potion_bottle_splash", "splash_potion", "potion_bottle_empty", "glass_bottle", "beef_raw", "beef", "beef_cooked", "cooked_beef",
		"porkchop_raw", "porkchop", "porkchop_cooked", "cooked_porkchop", "chicken_raw", "chicken", "chicken_cooked", "cooked_chicken",
		"fish_cod_raw", "cod", "fish_cod_cooked", "cooked_cod", "fish_salmon_raw", "salmon", "fish_salmon_cooked", "cooked_salmon",
		"fish_clownfish_raw", "tropical_fish", "fish_pufferfish_raw", "pufferfish", "mutton_raw", "mutton", "mutton_cooked", "cooked_mutton",
		"rabbit_raw", "rabbit", "rabbit_cooked", "cooked_rabbit", "carrot_golden", "golden_carrot", "melon", "melon_slice", "melon_speckled", "glistering_melon_slice",
		"book_normal", "book", "book_enchanted", "enchanted_book", "book_writable", "writable_book", "book_written", "written_book",
		"bucket_empty", "bucket", "bucket_water", "water_bucket", "bucket_lava", "lava_bucket", "bucket_milk", "milk_bucket",
		"fireball", "fire_charge", "redstone_dust", "redstone", "slimeball", "slime_ball", "netherbrick", "nether_brick", "reeds", "sugar_cane",
		"seeds_wheat", "wheat_seeds", "seeds_pumpkin", "pumpkin_seeds", "seeds_melon", "melon_seeds", "potato_baked", "baked_potato",
		"potato_poisonous", "poisonous_potato", "spider_eye_fermented", "fermented_spider_eye", "boat", "oak_boat", "minecart_normal", "minecart",
		"minecart_chest", "chest_minecart", "minecart_furnace", "furnace_minecart", "minecart_tnt", "tnt_minecart", "minecart_hopper", "hopper_minecart",
		"minecart_command_block", "command_block_minecart", "sign", "oak_sign", "map_empty", "map", "map_filled", "filled_map",
		"map_filled_markings", "filled_map_markings", "firework_charge", "firework_star", "firework_charge_overlay", "firework_star_overlay",
		"fireworks", "firework_rocket", "gold_horse_armor", "golden_horse_armor", "door_wood", "oak_door", "door_iron", "iron_door",
		"expbottle", "experience_bottle", "fireworks_charge", "firework_star", "fireworks_charge_overlay", "firework_star_overlay", "skull_steve", "player_head", "wooden_armorstand", "armor_stand");

	static final Pattern P_DYE = Pattern.compile("dye_powder_(\\w+)"), P_RECORD = Pattern.compile("record_(\\w+)"),
		P_TOOL = Pattern.compile("(gold|wood)_(sword|axe|pickaxe|shovel|hoe)"), P_ARMOR = Pattern.compile("gold_(helmet|chestplate|leggings|boots)"),
		P_IDOOR = Pattern.compile("door_(\\w+)");

	static String itemName(String n) {
		if (ITEMS.containsKey(n)) return ITEMS.get(n);
		Matcher m;
		if ((m = P_DYE.matcher(n)).matches() && COLORS.contains(m.group(1))) return DYES.getOrDefault(m.group(1), color(m.group(1)) + "_dye");
		if ((m = P_RECORD.matcher(n)).matches()) return "music_disc_" + m.group(1);
		if ((m = P_TOOL.matcher(n)).matches()) return (m.group(1).equals("gold") ? "golden_" : "wooden_") + m.group(2);
		if ((m = P_ARMOR.matcher(n)).matches()) return "golden_" + m.group(1);
		if ((m = P_IDOOR.matcher(n)).matches() && WOODS.containsKey(m.group(1))) return WOODS.get(m.group(1)) + "_door";
		return n;
	}

	// Potion effect icons in 1.8's inventory.png: name, column, row (18x18 grid from (0, 198))
	static final Object[][] EFFECTS = {
		{ "speed", 0, 0 }, { "slowness", 1, 0 }, { "haste", 2, 0 }, { "mining_fatigue", 3, 0 }, { "strength", 4, 0 }, { "weakness", 5, 0 },
		{ "poison", 6, 0 }, { "regeneration", 7, 0 }, { "invisibility", 0, 1 }, { "hunger", 1, 1 }, { "jump_boost", 2, 1 }, { "nausea", 3, 1 },
		{ "night_vision", 4, 1 }, { "blindness", 5, 1 }, { "resistance", 6, 1 }, { "fire_resistance", 7, 1 }, { "water_breathing", 0, 2 },
		{ "wither", 1, 2 }, { "absorption", 2, 2 }, { "health_boost", 7, 2 } };

	static Map<Integer, String> particles() {
		Map<Integer, String> p = new TreeMap<>();
		for (int i = 0; i < 8; i++) { p.put(i, "generic_" + i); p.put(128 + i, "effect_" + i); p.put(144 + i, "spell_" + i); p.put(160 + i, "spark_" + i); }
		for (int i = 0; i < 4; i++) p.put(19 + i, "splash_" + i);
		p.putAll(Map.ofEntries(Map.entry(32, "bubble"), Map.entry(48, "flame"), Map.entry(49, "lava"), Map.entry(64, "note"), Map.entry(65, "critical_hit"),
			Map.entry(66, "enchanted_hit"), Map.entry(80, "heart"), Map.entry(81, "angry"), Map.entry(82, "glint"),
			Map.entry(112, "drip_hang"), Map.entry(113, "drip_fall"), Map.entry(114, "drip_land")));
		for (int i = 0; i < 26; i++) p.put(225 + i, "sga_" + (char) ('a' + i));
		return p;
	}

	// Sprite scaling metadata, same as vanilla 26.x's (a pack's own sprite doesn't use vanilla's .mcmeta)
	static byte[] nineSlice(int w, int h, String border) {
		return ("{\n  \"gui\": {\n    \"scaling\": {\n      \"type\": \"nine_slice\",\n      \"width\": " + w + ",\n      \"height\": " + h
			+ ",\n      \"border\": " + border + "\n    }\n  }\n}\n").getBytes(StandardCharsets.UTF_8);
	}

	static final String HANDLE_BORDER = "{ \"left\": 2, \"top\": 2, \"right\": 2, \"bottom\": 3 }";

	// ------------------------------------------------------------ conversion

	static final Pattern P_TEX = Pattern.compile("(blocks|items)/(.+?)(\\.png(?:\\.mcmeta)?)"), P_SLOT = Pattern.compile("empty_armor_slot_(helmet|chestplate|leggings|boots)"),
		P_ARMOR_TEX = Pattern.compile("models/armor/(\\w+?)_layer_([12])(_overlay)?\\.png");

	static String mapPath(String p) {
		if (!p.startsWith(MC)) return p.startsWith("assets/") ? p : null;
		String rest = p.substring(MC.length());
		if (rest.matches("(models|blockstates|lang)/.*") || rest.equals("sounds.json")) return null;
		if (rest.startsWith("texts/")) return rest.equals("texts/splashes.txt") ? p : null;
		if (!rest.startsWith("textures/")) return p;
		String tex = rest.substring(9);
		Matcher m = P_TEX.matcher(tex);
		if (m.matches()) {
			if (m.group(1).equals("blocks")) return T + "block/" + blockName(m.group(2)) + m.group(3);
			Matcher slot = P_SLOT.matcher(m.group(2));
			if (slot.matches()) return m.group(3).equals(".png") ? T + "gui/sprites/container/slot/" + slot.group(1) + ".png" : null;
			return T + "item/" + itemName(m.group(2)) + m.group(3);
		}
		m = P_ARMOR_TEX.matcher(tex);
		if (m.matches()) return T + "entity/equipment/" + (m.group(2).equals("1") ? "humanoid" : "humanoid_leggings") + "/" + m.group(1) + (m.group(3) != null ? "_overlay" : "") + ".png";
		if (tex.startsWith("models/armor/") || tex.startsWith("entity/chest/")) return null;
		String plain = tex.endsWith(".mcmeta") ? tex.substring(0, tex.length() - 7) : tex;
		if (SKIP.contains(plain) || plain.startsWith("entity/horse/") || SQUARE.containsKey(plain) || plain.equals("gui/title/minecraft.png")) return null;
		if (MOVES.containsKey(tex)) return T + MOVES.get(tex);
		if (tex.equals("entity/steve.png")) return T + "entity/player/wide/steve.png";
		if (tex.equals("entity/alex.png")) return T + "entity/player/slim/alex.png";
		return p;
	}

	static final Map<String, String> MOVES = table("entity/arrow.png", "entity/projectiles/arrow.png",
		"entity/experience_orb.png", "entity/experience/experience_orb.png", "entity/enchanting_table_book.png", "entity/enchantment/enchanting_table_book.png",
		"entity/beacon_beam.png", "entity/beacon/beacon_beam.png", "entity/end_portal.png", "entity/end_portal/end_portal.png",
		"environment/sun.png", "environment/celestial/sun.png",
		// only moved since 1.8
		"entity/armorstand/wood.png", "entity/armorstand/armorstand.png", "entity/banner_base.png", "entity/banner/banner_base.png",
		"entity/blaze.png", "entity/blaze/blaze.png", "entity/cat/black.png", "entity/cat/cat_black.png", "entity/cat/red.png", "entity/cat/cat_red.png",
		"entity/cat/siamese.png", "entity/cat/cat_siamese.png", "entity/chicken.png", "entity/chicken/chicken_temperate.png",
		"entity/endercrystal/endercrystal.png", "entity/end_crystal/end_crystal.png",
		"entity/endercrystal/endercrystal_beam.png", "entity/end_crystal/end_crystal_beam.png", "entity/endermite.png", "entity/endermite/endermite.png",
		"entity/guardian.png", "entity/guardian/guardian.png", "entity/guardian_beam.png", "entity/guardian/guardian_beam.png",
		"entity/guardian_elder.png", "entity/guardian/guardian_elder.png", "entity/iron_golem.png", "entity/iron_golem/iron_golem.png",
		"entity/lead_knot.png", "entity/lead_knot/lead_knot.png", "entity/minecart.png", "entity/minecart/minecart.png",
		"entity/sheep/sheep_fur.png", "entity/sheep/sheep_wool.png", "entity/silverfish.png", "entity/silverfish/silverfish.png",
		"entity/snowman.png", "entity/snow_golem/snow_golem.png", "entity/spider_eyes.png", "entity/spider/spider_eyes.png",
		"entity/squid.png", "entity/squid/squid.png", "entity/witch.png", "entity/witch/witch.png");

	// Moved and the picture is square now (old 64 x 32 goes at the top of an empty 64 x 64)
	static final Map<String, String> SQUARE = table("entity/cow/cow.png", "entity/cow/cow_temperate.png",
		"entity/cow/mooshroom.png", "entity/cow/mooshroom_red.png", "entity/pig/pig.png", "entity/pig/pig_temperate.png",
		"entity/pig/pig_saddle.png", "entity/equipment/pig_saddle/saddle.png");

	// Layout changed since 1.8 but the name didn't: leave out so the game uses its own instead of a scrambled one
	static final Set<String> SKIP = Set.of("entity/slime/magmacube.png", "entity/villager/villager.png", "gui/container/villager.png");

	static final Set<String> SPLIT = Set.of(T + "gui/widgets.png", T + "gui/icons.png", T + "particle/particles.png", T + "entity/explosion.png",
		T + "misc/enchanted_item_glint.png", T + "items/compass.png", T + "items/clock.png", T + "environment/moon_phases.png");

	static Map<String, byte[]> convert(Map<String, byte[]> files) throws IOException {
		String root = null;
		for (String name : files.keySet()) {
			if (name.endsWith("pack.mcmeta") && !name.contains("__MACOSX")) {
				String r = name.substring(0, name.length() - "pack.mcmeta".length());
				if (root == null || r.length() < root.length()) root = r;
			}
		}
		if (root == null) throw new IOException("no pack.mcmeta");

		Map<String, byte[]> src = new HashMap<>();
		for (var e : files.entrySet()) {
			String n = e.getKey();
			if (!n.startsWith(root) || n.contains("__MACOSX") || n.endsWith(".DS_Store") || n.toLowerCase().endsWith("thumbs.db")) continue;
			src.put(n.substring(root.length()).toLowerCase(Locale.ROOT).replace(' ', '_'), e.getValue());
		}

		Map<String, byte[]> out = new HashMap<>();
		String description = "\"Converted to " + VERSION + "\"";
		try {
			String meta = new String(src.get("pack.mcmeta"), StandardCharsets.UTF_8).replace("﻿", "");
			String d = jsonValue(meta, "description");
			if (d != null) description = d;
		} catch (Exception ignored) {
		}
		out.put("pack.mcmeta", ("{\n  \"pack\": {\n    \"description\": " + description + ",\n    \"pack_format\": " + FORMAT_MAX + ",\n    \"min_format\": " + FORMAT_MIN + ",\n    \"max_format\": " + FORMAT_MAX + "\n  }\n}\n").getBytes(StandardCharsets.UTF_8));
		if (src.containsKey("pack.png")) out.put("pack.png", src.get("pack.png"));

		for (var e : src.entrySet()) {
			String p = e.getKey();
			if (p.equals("pack.mcmeta") || p.equals("pack.png")) continue;
			if (SPLIT.contains(p) || (p.endsWith(".mcmeta") && SPLIT.contains(p.substring(0, p.length() - 7)))) continue;
			String np = mapPath(p);
			if (np != null) out.put(np, e.getValue());
			// 26.x has ink sac / lapis / cocoa / bone meal separate from black / blue / brown / white dye: give it to both
			Matcher dye = P_OLD_DYE.matcher(p);
			if (dye.matches()) out.put(T + "item/" + dye.group(1) + "_dye" + dye.group(2), e.getValue());
		}

		safe(() -> widgets(src, out));
		safe(() -> icons(src, out));
		safe(() -> inventory(src, out));
		safe(() -> particleSheets(src, out));
		if (src.containsKey(T + "misc/enchanted_item_glint.png")) {
			// 1.8 drew the glint tinted purple in code (colour 0.5, 0.25, 0.8); 26.x uses the texture's own colours
			byte[] glint = safeTint(src.get(T + "misc/enchanted_item_glint.png"));
			out.put(T + "misc/enchanted_glint_item.png", glint);
			out.put(T + "misc/enchanted_glint_armor.png", glint);
			byte[] blur = "{\n  \"texture\": {\n    \"blur\": true\n  }\n}".getBytes(StandardCharsets.UTF_8);
			out.put(T + "misc/enchanted_glint_item.png.mcmeta", blur);
			out.put(T + "misc/enchanted_glint_armor.png.mcmeta", blur);
		}
		safe(() -> moon(src, out));
		safe(() -> frames(src, out, "compass", 32));
		safe(() -> frames(src, out, "clock", 64));
		safe(() -> square(src, out));
		safe(() -> titleLogo(src, out));
		safe(() -> cuts(src, out));
		safe(() -> offhand(src, out));
		safe(() -> creativeTabs(src, out));
		safe(() -> mapIcons(src, out));
		safe(() -> chests(src, out));
		safe(() -> water(out));
		safe(() -> redstone(src, out));
		safe(() -> banners(out));
		if (!netherite.equals("off")) netherite(out);
		return out;
	}

	// ------------------------------------------------------------ netherite, from the pack's diamond

	// darker, brighter, same, off or a colour like #c0392b (set by the Pack Converter screen before converting)
	public static volatile String netherite = "darker";

	// 1.7 and 1.8 packs have no netherite, so the game would show its own next to the pack's diamond
	static void netherite(Map<String, byte[]> out) {
		for (String item : List.of("sword", "pickaxe", "axe", "shovel", "hoe", "helmet", "chestplate", "leggings", "boots")) {
			String from = T + "item/diamond_" + item + ".png", to = T + "item/netherite_" + item + ".png";
			if (!out.containsKey(from) || out.containsKey(to)) continue;
			safe(() -> out.put(to, recolour(out.get(from), true)));
			if (out.containsKey(from + ".mcmeta")) out.put(to + ".mcmeta", out.get(from + ".mcmeta"));
		}
		for (String layer : List.of("humanoid", "humanoid_leggings")) {
			String from = T + "entity/equipment/" + layer + "/diamond.png", to = T + "entity/equipment/" + layer + "/netherite.png";
			if (out.containsKey(from) && !out.containsKey(to)) safe(() -> out.put(to, recolour(out.get(from), false)));
		}
	}

	// Darker and brighter change the light; a colour of your own keeps the shading of the pack and only swaps the colour.
	// The wooden handle of a tool stays as it is. (The web page does the same: tint() in ui.js.)
	static byte[] recolour(byte[] data, boolean item) throws IOException {
		if (netherite.equals("same")) return data;
		BufferedImage img = image(data);
		int w = img.getWidth(), h = img.getHeight();
		int[] px = img.getRGB(0, 0, w, h, null, 0, w);
		boolean own = !netherite.equals("darker") && !netherite.equals("brighter");
		int colour = own ? Integer.parseInt(netherite.replace("#", ""), 16) : 0;
		double wood = 0, seen = 0, light = 0;
		for (int p : px) {
			double v = (p >>> 24) / 255.0; // hardly visible pixels hardly count
			seen += v;
			if (item && wood(p)) wood += v;
			else light += v * light(p);
		}
		if (seen == 0) return data;
		boolean keep = wood > 0 && wood < seen * 0.7; // all brown: a pack with brown "diamond", then everything changes
		double middle = keep || wood == 0 ? Math.max(0.05, light / (seen - wood)) : 0.5;
		for (int i = 0; i < px.length; i++) {
			int p = px[i];
			if (p >>> 24 == 0 || keep && wood(p)) continue;
			if (own) {
				double l = light(p);
				px[i] = p & 0xFF000000 | tint(colour >> 16 & 255, l, middle) << 16 | tint(colour >> 8 & 255, l, middle) << 8 | tint(colour & 255, l, middle);
			} else {
				double f = netherite.equals("darker") ? 0.55 : 1.35;
				px[i] = p & 0xFF000000 | clamp((p >> 16 & 255) * f) << 16 | clamp((p >> 8 & 255) * f) << 8 | clamp((p & 255) * f);
			}
		}
		img.setRGB(0, 0, w, h, px, 0, w);
		return png(img);
	}

	static double light(int p) { return (0.299 * (p >> 16 & 255) + 0.587 * (p >> 8 & 255) + 0.114 * (p & 255)) / 255; }

	// The pack's middle tone becomes the colour, darker tones go to black and lighter ones towards white
	static int tint(int c, double light, double middle) {
		return clamp(light <= middle ? c * light / middle : c + (255 - c) * 0.8 * (light - middle) / (1 - middle));
	}

	static int clamp(double v) { return v < 0 ? 0 : v > 255 ? 255 : (int) Math.round(v); }

	// Brown: the stick of a tool
	static boolean wood(int p) {
		int r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255;
		return r > g && g >= b && r < 190 && r - b > 18 && (g - b) * 4 >= r - b;
	}

	static final Pattern P_OLD_DYE = Pattern.compile(Pattern.quote(T) + "items/dye_powder_(black|blue|brown|white)(\\.png(?:\\.mcmeta)?)");

	interface Step { void run() throws IOException; }

	// A broken sheet in one pack shouldn't stop the whole pack
	static void safe(Step s) {
		try { s.run(); } catch (Exception e) { LOG.warn("Pack converter: skipped a sheet: {}", e.toString()); }
	}

	// Pulls "key": <value> out of a small JSON file without a JSON library (value kept as JSON text)
	static String jsonValue(String json, String key) {
		int i = json.indexOf("\"" + key + "\"");
		if (i < 0) return null;
		i = json.indexOf(':', i) + 1;
		while (Character.isWhitespace(json.charAt(i))) i++;
		char c = json.charAt(i);
		if (c == '"') {
			int j = i + 1;
			while (json.charAt(j) != '"') j += json.charAt(j) == '\\' ? 2 : 1;
			return json.substring(i, j + 1);
		}
		if (c == '{' || c == '[') {
			int depth = 0, j = i;
			boolean str = false;
			for (; j < json.length(); j++) {
				char ch = json.charAt(j);
				if (str) { if (ch == '\\') j++; else if (ch == '"') str = false; continue; }
				if (ch == '"') str = true;
				else if (ch == '{' || ch == '[') depth++;
				else if ((ch == '}' || ch == ']') && --depth == 0) break;
			}
			return json.substring(i, j + 1);
		}
		return null;
	}

	// The 1.8 glint tint baked into the texture (multiply by 0.5, 0.25, 0.8); the original if it can't be read
	static byte[] safeTint(byte[] data) {
		try {
			BufferedImage img = image(data);
			for (int y = 0; y < img.getHeight(); y++) {
				for (int x = 0; x < img.getWidth(); x++) {
					int argb = img.getRGB(x, y);
					int r = (argb >> 16 & 0xFF) * 128 / 255, g = (argb >> 8 & 0xFF) * 64 / 255, b = (argb & 0xFF) * 204 / 255;
					img.setRGB(x, y, (argb & 0xFF000000) | r << 16 | g << 8 | b);
				}
			}
			return png(img);
		} catch (IOException e) {
			return data;
		}
	}

	static void sprite(Map<String, byte[]> out, String path, byte[] png) { out.put(T + "gui/sprites/" + path + ".png", png); }

	static void widgets(Map<String, byte[]> src, Map<String, byte[]> out) throws IOException {
		byte[] d = src.get(T + "gui/widgets.png");
		if (d == null) return;
		BufferedImage b = image(d);
		double s = b.getWidth() / 256.0;
		String[][] buttons = { { "button", "66", "3" }, { "button_highlighted", "86", "3" }, { "button_disabled", "46", "3" }, { "slider", "46", "1" }, { "slider_highlighted", "46", "1" } };
		for (String[] btn : buttons) {
			sprite(out, "widget/" + btn[0], crop(b, s, 0, Integer.parseInt(btn[1]), 200, 20));
			out.put(T + "gui/sprites/widget/" + btn[0] + ".png.mcmeta", nineSlice(200, 20, btn[2]));
		}
		sprite(out, "widget/slider_handle", compose(b, s, 8, 20, new int[][] { { 0, 66, 4, 20, 0 }, { 196, 66, 4, 20, 4 } }));
		sprite(out, "widget/slider_handle_highlighted", compose(b, s, 8, 20, new int[][] { { 0, 86, 4, 20, 0 }, { 196, 86, 4, 20, 4 } }));
		out.put(T + "gui/sprites/widget/slider_handle.png.mcmeta", nineSlice(8, 20, HANDLE_BORDER));
		out.put(T + "gui/sprites/widget/slider_handle_highlighted.png.mcmeta", nineSlice(8, 20, HANDLE_BORDER));
		sprite(out, "hud/hotbar", crop(b, s, 0, 0, 182, 22));
		sprite(out, "hud/hotbar_selection", crop(b, s, 0, 22, 24, 23));
	}

	// Crosshair tidy-up (1.0.30). 26.x draws the crosshair with the invert blend (ONE_MINUS_DST_COLOR, ONE_MINUS_SRC_COLOR),
	// the same as 1.8 did: the colour is used at full strength whatever the alpha, black changes nothing, anything else inverts
	// what is behind it. Many 1.7/1.8 packs keep an opaque black background in the crosshair (invisible in that blend) and
	// faint anti-aliasing pixels that 1.8's alpha test (below 10 %) dropped. Both are turned into plain transparent pixels, so
	// nothing is left on the sprite's edges for a filter to smear and the crosshair is what 1.8 drew. Visible art is not touched.
	static byte[] cleanCrosshair(byte[] data) {
		try {
			BufferedImage img = image(data);
			for (int y = 0; y < img.getHeight(); y++) {
				for (int x = 0; x < img.getWidth(); x++) {
					int argb = img.getRGB(x, y);
					int a = argb >>> 24;
					boolean faint = a <= 25;
					boolean black = a > 0 && Math.max(argb >> 16 & 0xFF, Math.max(argb >> 8 & 0xFF, argb & 0xFF)) <= 8;
					if (faint || black) img.setRGB(x, y, 0);
				}
			}
			return png(img);
		} catch (IOException e) {
			return data;
		}
	}

	static void icons(Map<String, byte[]> src, Map<String, byte[]> out) throws IOException {
		byte[] d = src.get(T + "gui/icons.png");
		if (d == null) return;
		BufferedImage b = image(d);
		double s = b.getWidth() / 256.0;
		sprite(out, "hud/crosshair", cleanCrosshair(crop(b, s, 0, 0, 15, 15)));
		for (Object[] row : new Object[][] { { "", 0 }, { "hardcore_", 45 } }) {
			String hc = (String) row[0];
			int y = (Integer) row[1];
			String cont = "hud/heart/container" + (hc.isEmpty() ? "" : "_hardcore");
			sprite(out, cont, crop(b, s, 16, y, 9, 9));
			sprite(out, cont + "_blinking", crop(b, s, 25, y, 9, 9));
			for (Object[] t : new Object[][] { { "", 16 }, { "poisoned_", 52 }, { "withered_", 88 } }) {
				String type = (String) t[0];
				int base = (Integer) t[1];
				sprite(out, "hud/heart/" + type + hc + "full", crop(b, s, base + 36, y, 9, 9));
				sprite(out, "hud/heart/" + type + hc + "half", crop(b, s, base + 45, y, 9, 9));
				sprite(out, "hud/heart/" + type + hc + "full_blinking", crop(b, s, base + 54, y, 9, 9));
				sprite(out, "hud/heart/" + type + hc + "half_blinking", crop(b, s, base + 63, y, 9, 9));
			}
			for (String blink : new String[] { "", "_blinking" }) {
				sprite(out, "hud/heart/absorbing_" + hc + "full" + blink, crop(b, s, 160, y, 9, 9));
				sprite(out, "hud/heart/absorbing_" + hc + "half" + blink, crop(b, s, 169, y, 9, 9));
			}
		}
		Object[][] small = { { "hud/armor_empty", 16, 9 }, { "hud/armor_half", 25, 9 }, { "hud/armor_full", 34, 9 }, { "hud/air", 16, 18 }, { "hud/air_bursting", 25, 18 },
			{ "hud/food_empty", 16, 27 }, { "hud/food_full", 52, 27 }, { "hud/food_half", 61, 27 }, { "hud/food_empty_hunger", 133, 27 },
			{ "hud/food_full_hunger", 88, 27 }, { "hud/food_half_hunger", 97, 27 } };
		for (Object[] i : small) sprite(out, (String) i[0], crop(b, s, (Integer) i[1], (Integer) i[2], 9, 9));
		sprite(out, "hud/experience_bar_background", crop(b, s, 0, 64, 182, 5));
		sprite(out, "hud/experience_bar_progress", crop(b, s, 0, 69, 182, 5));
		sprite(out, "hud/jump_bar_background", crop(b, s, 0, 84, 182, 5));
		sprite(out, "hud/jump_bar_progress", crop(b, s, 0, 89, 182, 5));
		for (int i = 0; i < 5; i++) sprite(out, "icon/ping_" + (5 - i), crop(b, s, 0, 176 + i * 8, 10, 8));
		for (int i = 0; i < 5; i++) {
			sprite(out, "server_list/ping_" + (5 - i), crop(b, s, 0, 176 + i * 8, 10, 8));
			sprite(out, "server_list/pinging_" + (i + 1), crop(b, s, 10, 176 + i * 8, 10, 8));
		}
		sprite(out, "icon/ping_unknown", crop(b, s, 0, 216, 10, 8));
	}

	static void inventory(Map<String, byte[]> src, Map<String, byte[]> out) throws IOException {
		byte[] d = src.get(T + "gui/container/inventory.png");
		if (d == null) return;
		BufferedImage b = image(d);
		double s = b.getWidth() / 256.0;
		for (Object[] e : EFFECTS) out.put(T + "mob_effect/" + e[0] + ".png", crop(b, s, (Integer) e[1] * 18, 198 + (Integer) e[2] * 18, 18, 18));
		byte[] bg = compose(b, s, 32, 32, new int[][] { { 0, 166, 16, 32, 0 }, { 104, 166, 16, 32, 16 } });
		for (String n : new String[] { "effect_background", "effect_background_ambient" }) {
			sprite(out, "container/inventory/" + n, bg);
			out.put(T + "gui/sprites/container/inventory/" + n + ".png.mcmeta", nineSlice(32, 32, "4"));
		}
	}

	static void particleSheets(Map<String, byte[]> src, Map<String, byte[]> out) throws IOException {
		byte[] d = src.get(T + "particle/particles.png");
		if (d != null) {
			BufferedImage b = image(d);
			double s = b.getWidth() / 128.0;
			for (var e : particles().entrySet()) out.put(T + "particle/" + e.getValue() + ".png", crop(b, s, (e.getKey() % 16) * 8, (e.getKey() / 16) * 8, 8, 8));
		}
		d = src.get(T + "entity/explosion.png");
		if (d != null) {
			BufferedImage b = image(d);
			double s = b.getWidth() / 128.0;
			for (int i = 0; i < 16; i++) out.put(T + "particle/explosion_" + i + ".png", crop(b, s, (i % 4) * 32, (i / 4) * 32, 32, 32));
		}
	}

	// 1.8 moon_phases.png: 4 x 2 grid -> one file per phase
	static void moon(Map<String, byte[]> src, Map<String, byte[]> out) throws IOException {
		byte[] d = src.get(T + "environment/moon_phases.png");
		if (d == null) return;
		BufferedImage b = image(d);
		double s = b.getWidth() / 128.0;
		String[] names = { "full_moon", "waning_gibbous", "third_quarter", "waning_crescent", "new_moon", "waxing_crescent", "first_quarter", "waxing_gibbous" };
		for (int i = 0; i < 8; i++) out.put(T + "environment/celestial/moon/" + names[i] + ".png", crop(b, s, (i % 4) * 32, (i / 4) * 32, 32, 32));
	}

	static void frames(Map<String, byte[]> src, Map<String, byte[]> out, String name, int max) throws IOException {
		byte[] d = src.get(T + "items/" + name + ".png");
		if (d == null) return;
		BufferedImage b = image(d);
		int n = b.getHeight() / b.getWidth();
		if (n < 2) { out.put(T + "item/" + name + "_00.png", d); return; }
		double s = b.getWidth() / 16.0;
		for (int i = 0; i < Math.min(n, max); i++) out.put(T + "item/" + name + "_" + String.format("%02d", i) + ".png", crop(b, s, 0, i * 16, 16, 16));
	}

	// ------------------------------------------------------------ more sheets (pieces with flips, cut lists, fixes)

	static BufferedImage canvas(double s, int w, int h) {
		return new BufferedImage(Math.max(1, (int) Math.round(w * s)), Math.max(1, (int) Math.round(h * s)), BufferedImage.TYPE_INT_ARGB);
	}

	// Copy (x, y, w, h) from b to (dx, dy) on c; mode '-' as it is, 'V' upside down, 'R' turned half a circle
	static void piece(BufferedImage c, BufferedImage b, double s, int x, int y, int w, int h, int dx, int dy, char mode) {
		int sx = (int) Math.round(x * s), sy = (int) Math.round(y * s), sw = (int) Math.round(w * s), sh = (int) Math.round(h * s);
		int ox = (int) Math.round(dx * s), oy = (int) Math.round(dy * s);
		var g = c.createGraphics();
		if (mode == 'V') g.drawImage(b, ox, oy + sh, ox + sw, oy, sx, sy, sx + sw, sy + sh, null);
		else if (mode == 'R') g.drawImage(b, ox + sw, oy + sh, ox, oy, sx, sy, sx + sw, sy + sh, null);
		else g.drawImage(b, ox, oy, ox + sw, oy + sh, sx, sy, sx + sw, sy + sh, null);
		g.dispose();
	}

	static boolean empty(BufferedImage b, double s, int x, int y, int w, int h) {
		int x0 = (int) Math.round(x * s), y0 = (int) Math.round(y * s), x1 = (int) Math.round((x + w) * s), y1 = (int) Math.round((y + h) * s);
		for (int yy = y0; yy < Math.min(y1, b.getHeight()); yy++)
			for (int xx = x0; xx < Math.min(x1, b.getWidth()); xx++)
				if ((b.getRGB(xx, yy) >>> 24) != 0) return false;
		return true;
	}

	// Old 64 x 32 mob pictures that are 64 x 64 now: old one at the top
	static void square(Map<String, byte[]> src, Map<String, byte[]> out) throws IOException {
		for (var e : SQUARE.entrySet()) {
			byte[] d = src.get(T + e.getKey());
			if (d == null) continue;
			BufferedImage b = image(d);
			BufferedImage c = new BufferedImage(b.getWidth(), b.getWidth(), BufferedImage.TYPE_INT_ARGB);
			var g = c.createGraphics();
			g.drawImage(b, 0, 0, null);
			g.dispose();
			out.put(T + e.getValue(), png(c));
		}
	}

	// 1.8: 256 x 256 sheet with the logo in two halves; 26.x: one 274 x 64 picture
	static void titleLogo(Map<String, byte[]> src, Map<String, byte[]> out) throws IOException {
		byte[] d = src.get(T + "gui/title/minecraft.png");
		if (d == null) return;
		BufferedImage b = image(d);
		double s = b.getWidth() / 256.0;
		BufferedImage c = canvas(s, 274, 64);
		piece(c, b, s, 0, 0, 156, 44, 0, 0, '-');
		piece(c, b, s, 0, 45, 119, 45, 155, 0, '-');
		out.put(T + "gui/title/minecraft.png", png(c));
	}

	// Sheet, its normal width, then rows: path to write (below textures/), x, y, w, h. Only written if 1.8 had that picture.
	static final Object[][] CUTS = {
		{ "gui/widgets.png", 256, new Object[][] { { "gui/sprites/icon/draft_report", 182, 24, 15, 15 },
			{ "gui/sprites/widget/locked_button", 0, 146, 20, 20 }, { "gui/sprites/widget/locked_button_highlighted", 0, 166, 20, 20 },
			{ "gui/sprites/widget/locked_button_disabled", 0, 186, 20, 20 }, { "gui/sprites/widget/unlocked_button", 20, 146, 20, 20 },
			{ "gui/sprites/widget/unlocked_button_highlighted", 20, 166, 20, 20 }, { "gui/sprites/widget/unlocked_button_disabled", 20, 186, 20, 20 } } },
		{ "gui/icons.png", 256, new Object[][] { { "gui/sprites/hud/heart/vehicle_container", 52, 9, 9, 9 },
			{ "gui/sprites/hud/heart/vehicle_full", 88, 9, 9, 9 }, { "gui/sprites/hud/heart/vehicle_half", 97, 9, 9, 9 },
			{ "gui/sprites/hud/jump_bar_cooldown", 0, 74, 182, 5 } } },
		{ "gui/spectator_widgets.png", 256, new Object[][] { { "gui/sprites/spectator/teleport_to_player", 0, 0, 16, 16 },
			{ "gui/sprites/spectator/teleport_to_team", 16, 0, 16, 16 }, { "gui/sprites/spectator/close", 128, 0, 16, 16 },
			{ "gui/sprites/spectator/scroll_left", 144, 0, 16, 16 }, { "gui/sprites/spectator/scroll_right", 160, 0, 16, 16 } } },
		{ "gui/resource_packs.png", 256, new Object[][] { { "gui/sprites/transferable_list/select", 0, 0, 32, 32 },
			{ "gui/sprites/transferable_list/select_highlighted", 0, 32, 32, 32 }, { "gui/sprites/transferable_list/unselect", 32, 0, 32, 32 },
			{ "gui/sprites/transferable_list/unselect_highlighted", 32, 32, 32, 32 }, { "gui/sprites/transferable_list/move_down", 64, 0, 32, 32 },
			{ "gui/sprites/transferable_list/move_down_highlighted", 64, 32, 32, 32 }, { "gui/sprites/transferable_list/move_up", 96, 0, 32, 32 },
			{ "gui/sprites/transferable_list/move_up_highlighted", 96, 32, 32, 32 } } },
		{ "gui/server_selection.png", 256, new Object[][] { { "gui/sprites/server_list/join", 0, 0, 32, 32 },
			{ "gui/sprites/server_list/join_highlighted", 0, 32, 32, 32 }, { "gui/sprites/server_list/move_down", 64, 0, 32, 32 },
			{ "gui/sprites/server_list/move_down_highlighted", 64, 32, 32, 32 }, { "gui/sprites/server_list/move_up", 96, 0, 32, 32 },
			{ "gui/sprites/server_list/move_up_highlighted", 96, 32, 32, 32 } } },
		{ "gui/book.png", 256, new Object[][] { { "gui/sprites/widget/page_forward", 0, 192, 23, 13 },
			{ "gui/sprites/widget/page_forward_highlighted", 23, 192, 23, 13 }, { "gui/sprites/widget/page_backward", 0, 205, 23, 13 },
			{ "gui/sprites/widget/page_backward_highlighted", 23, 205, 23, 13 } } },
		{ "gui/container/anvil.png", 256, new Object[][] { { "gui/sprites/container/anvil/error", 176, 0, 28, 21 },
			{ "gui/sprites/container/anvil/text_field", 0, 166, 110, 16 }, { "gui/sprites/container/anvil/text_field_disabled", 0, 182, 110, 16 } } },
		{ "gui/container/beacon.png", 256, new Object[][] { { "gui/sprites/container/beacon/button", 0, 219, 22, 22 },
			{ "gui/sprites/container/beacon/button_selected", 22, 219, 22, 22 }, { "gui/sprites/container/beacon/button_disabled", 44, 219, 22, 22 },
			{ "gui/sprites/container/beacon/button_highlighted", 66, 219, 22, 22 }, { "gui/sprites/container/beacon/confirm", 90, 220, 18, 18 },
			{ "gui/sprites/container/beacon/cancel", 112, 220, 18, 18 } } },
		{ "gui/container/brewing_stand.png", 256, new Object[][] { { "gui/sprites/container/brewing_stand/brew_progress", 176, 0, 9, 28 },
			{ "gui/sprites/container/brewing_stand/bubbles", 185, 0, 12, 29 } } },
		{ "gui/container/enchanting_table.png", 256, new Object[][] {
			{ "gui/sprites/container/enchanting_table/enchantment_slot", 0, 166, 108, 19 },
			{ "gui/sprites/container/enchanting_table/enchantment_slot_disabled", 0, 185, 108, 19 },
			{ "gui/sprites/container/enchanting_table/enchantment_slot_highlighted", 0, 204, 108, 19 },
			{ "gui/sprites/container/enchanting_table/level_1", 0, 223, 16, 16 }, { "gui/sprites/container/enchanting_table/level_2", 16, 223, 16, 16 },
			{ "gui/sprites/container/enchanting_table/level_3", 32, 223, 16, 16 },
			{ "gui/sprites/container/enchanting_table/level_1_disabled", 0, 239, 16, 16 },
			{ "gui/sprites/container/enchanting_table/level_2_disabled", 16, 239, 16, 16 },
			{ "gui/sprites/container/enchanting_table/level_3_disabled", 32, 239, 16, 16 } } },
		{ "gui/container/furnace.png", 256, new Object[][] { { "gui/sprites/container/furnace/lit_progress", 176, 0, 14, 14 },
			{ "gui/sprites/container/furnace/burn_progress", 176, 14, 24, 16 } } },
		{ "gui/container/horse.png", 256, new Object[][] { { "gui/sprites/container/horse/chest_slots", 0, 166, 90, 54 },
			{ "gui/sprites/container/slot/horse_armor", 1, 221, 16, 16 } } },
		{ "gui/container/stats_icons.png", 128, new Object[][] { { "gui/sprites/container/slot", 0, 0, 18, 18 },
			{ "gui/sprites/statistics/sort_down", 18, 0, 18, 18 }, { "gui/sprites/statistics/sort_up", 36, 0, 18, 18 },
			{ "gui/sprites/statistics/header", 0, 18, 18, 18 }, { "gui/sprites/statistics/item_crafted", 18, 18, 18, 18 },
			{ "gui/sprites/statistics/item_used", 36, 18, 18, 18 }, { "gui/sprites/statistics/block_mined", 54, 18, 18, 18 },
			{ "gui/sprites/statistics/item_broken", 72, 18, 18, 18 } } },
		{ "painting/paintings_kristoffer_zetterstrand.png", 256, new Object[][] { { "painting/back", 240, 0, 16, 16 },
			{ "painting/kebab", 0, 0, 16, 16 }, { "painting/aztec", 16, 0, 16, 16 }, { "painting/alban", 32, 0, 16, 16 },
			{ "painting/aztec2", 48, 0, 16, 16 }, { "painting/bomb", 64, 0, 16, 16 }, { "painting/plant", 80, 0, 16, 16 },
			{ "painting/wasteland", 96, 0, 16, 16 }, { "painting/pool", 0, 32, 32, 16 }, { "painting/courbet", 32, 32, 32, 16 },
			{ "painting/sea", 64, 32, 32, 16 }, { "painting/sunset", 96, 32, 32, 16 }, { "painting/creebet", 128, 32, 32, 16 },
			{ "painting/wanderer", 0, 64, 16, 32 }, { "painting/graham", 16, 64, 16, 32 }, { "painting/match", 0, 128, 32, 32 },
			{ "painting/bust", 32, 128, 32, 32 }, { "painting/stage", 64, 128, 32, 32 }, { "painting/void", 96, 128, 32, 32 },
			{ "painting/skull_and_roses", 128, 128, 32, 32 }, { "painting/wither", 160, 128, 32, 32 }, { "painting/fighters", 0, 96, 64, 32 },
			{ "painting/pointer", 0, 192, 64, 64 }, { "painting/pigscene", 64, 192, 64, 64 }, { "painting/burning_skull", 128, 192, 64, 64 },
			{ "painting/skeleton", 192, 64, 64, 48 }, { "painting/donkey_kong", 192, 112, 64, 48 } } },
		{ "particle/particles.png", 128, new Object[][] { { "particle/flash", 32, 16, 32, 32 }, { "entity/fishing/fishing_hook", 8, 16, 8, 8 } } } };

	// Didn't exist as such in 1.8: only written when that spot of the sheet has something in it
	static final Set<String> ONLY_IF_DRAWN = Set.of("gui/sprites/icon/draft_report", "gui/sprites/hud/jump_bar_cooldown");

	static void cuts(Map<String, byte[]> src, Map<String, byte[]> out) throws IOException {
		for (Object[] sheet : CUTS) {
			byte[] d = src.get(T + sheet[0]);
			if (d == null) continue;
			BufferedImage b = image(d);
			double s = b.getWidth() / (double) (Integer) sheet[1];
			for (Object[] r : (Object[][]) sheet[2]) {
				int x = (Integer) r[1], y = (Integer) r[2], w = (Integer) r[3], h = (Integer) r[4];
				if (ONLY_IF_DRAWN.contains(r[0]) && empty(b, s, x, y, w, h)) continue;
				out.put(T + r[0] + ".png", crop(b, s, x, y, w, h));
			}
		}
	}

	// Off-hand slot (not in 1.8): the hotbar's two ends side by side make a 22 x 22 slot
	static void offhand(Map<String, byte[]> src, Map<String, byte[]> out) throws IOException {
		byte[] d = src.get(T + "gui/widgets.png");
		if (d == null) return;
		BufferedImage b = image(d);
		double s = b.getWidth() / 256.0;
		for (Object[] side : new Object[][] { { "left", 0 }, { "right", 7 } }) {
			BufferedImage c = canvas(s, 29, 24);
			int x = (Integer) side[1];
			piece(c, b, s, 0, 0, 11, 22, x, 1, '-');
			piece(c, b, s, 171, 0, 11, 22, x + 11, 1, '-');
			sprite(out, "hud/hotbar_offhand_" + side[0], png(c));
		}
	}

	// 1.8 tabs are 28 wide, 26.x's 26: new tab n from old column 0,1,2,3,4,4,5; left 14 px, then the right 14 px at x 12
	static void creativeTabs(Map<String, byte[]> src, Map<String, byte[]> out) throws IOException {
		byte[] d = src.get(T + "gui/container/creative_inventory/tabs.png");
		if (d == null) return;
		BufferedImage b = image(d);
		double s = b.getWidth() / 256.0;
		int[] cols = { 0, 1, 2, 3, 4, 4, 5 };
		String[] rows = { "tab_top_unselected_", "tab_top_selected_", "tab_bottom_unselected_", "tab_bottom_selected_" };
		for (int r = 0; r < 4; r++) {
			for (int n = 0; n < 7; n++) {
				BufferedImage c = canvas(s, 26, 32);
				int ox = cols[n] * 28;
				piece(c, b, s, ox, r * 32, 14, 32, 0, 0, '-');
				piece(c, b, s, ox + 14, r * 32, 14, 32, 12, 0, '-');
				sprite(out, "container/creative_inventory/" + rows[r] + (n + 1), png(c));
			}
		}
		sprite(out, "container/creative_inventory/scroller", crop(b, s, 232, 0, 12, 15));
		sprite(out, "container/creative_inventory/scroller_disabled", crop(b, s, 244, 0, 12, 15));
	}

	// 1.8 map_icons.png: 32 x 32, four 8 x 8 icons in a row; only the first seven are real
	static void mapIcons(Map<String, byte[]> src, Map<String, byte[]> out) throws IOException {
		byte[] d = src.get(T + "map/map_icons.png");
		if (d == null) return;
		BufferedImage b = image(d);
		double s = b.getWidth() / 32.0;
		String[] names = { "player", "frame", "red_marker", "blue_marker", "target_x", "target_point", "player_off_map" };
		for (int i = 0; i < names.length; i++) out.put(T + "map/decorations/" + names[i] + ".png", crop(b, s, (i % 4) * 8, (i / 4) * 8, 8, 8));
	}

	// Chest pieces: x1, y1, x2, y2 (old), x, y (new), mode
	static final Object[][] CHEST_SINGLE = { { 14, 0, 28, 14, 28, 0, 'V' }, { 28, 0, 42, 14, 14, 0, 'V' }, { 28, 19, 42, 33, 14, 19, 'V' },
		{ 14, 19, 28, 33, 28, 19, 'V' }, { 28, 14, 42, 19, 28, 14, 'R' }, { 42, 14, 56, 19, 14, 14, 'R' }, { 14, 14, 28, 19, 42, 14, 'R' },
		{ 0, 14, 14, 19, 0, 14, 'R' }, { 0, 33, 14, 43, 0, 33, 'R' }, { 42, 33, 56, 43, 14, 33, 'R' }, { 28, 33, 42, 43, 28, 33, 'R' },
		{ 14, 33, 28, 43, 42, 33, 'R' }, { 0, 1, 1, 5, 0, 1, 'V' }, { 3, 0, 5, 1, 1, 0, '-' }, { 1, 0, 3, 1, 3, 0, '-' },
		{ 1, 1, 3, 5, 4, 1, 'R' }, { 3, 1, 6, 5, 1, 1, 'R' } };
	static final Object[][] CHEST_LEFT = { { 59, 19, 74, 33, 14, 19, 'V' }, { 59, 0, 74, 14, 14, 0, 'V' }, { 29, 19, 44, 33, 29, 19, 'V' },
		{ 29, 14, 44, 19, 43, 14, 'R' }, { 29, 0, 44, 14, 29, 0, 'V' }, { 44, 33, 58, 43, 29, 33, 'R' }, { 29, 33, 44, 43, 43, 33, 'R' },
		{ 58, 33, 73, 43, 14, 33, 'R' }, { 44, 14, 58, 19, 29, 14, 'R' }, { 58, 14, 73, 19, 14, 14, 'R' }, { 4, 0, 5, 1, 1, 0, '-' },
		{ 2, 0, 3, 1, 2, 0, '-' }, { 2, 1, 5, 5, 1, 1, 'R' } };
	static final Object[][] CHEST_RIGHT = { { 44, 0, 59, 14, 14, 0, 'V' }, { 14, 0, 29, 14, 29, 0, 'V' }, { 14, 19, 29, 33, 29, 19, 'V' },
		{ 0, 14, 14, 19, 0, 14, 'R' }, { 73, 14, 88, 19, 14, 14, 'R' }, { 14, 14, 29, 19, 43, 14, 'R' }, { 44, 19, 59, 33, 14, 19, 'V' },
		{ 14, 33, 29, 43, 43, 33, 'R' }, { 0, 33, 14, 43, 0, 33, 'R' }, { 73, 33, 88, 43, 14, 33, 'R' }, { 3, 0, 4, 1, 1, 0, '-' },
		{ 1, 0, 2, 1, 2, 0, '-' }, { 0, 1, 1, 5, 0, 1, 'V' }, { 5, 1, 6, 5, 1, 1, 'V' }, { 1, 1, 2, 5, 3, 1, 'V' } };

	static byte[] chest(BufferedImage b, double s, Object[][] pieces) throws IOException {
		BufferedImage c = canvas(s, 64, 64);
		for (Object[] p : pieces) {
			int x1 = (Integer) p[0], y1 = (Integer) p[1], x2 = (Integer) p[2], y2 = (Integer) p[3];
			piece(c, b, s, x1, y1, x2 - x1, y2 - y1, (Integer) p[4], (Integer) p[5], (Character) p[6]);
		}
		return png(c);
	}

	static void chests(Map<String, byte[]> src, Map<String, byte[]> out) throws IOException {
		for (String n : new String[] { "normal", "trapped", "christmas", "ender" }) {
			byte[] d = src.get(T + "entity/chest/" + n + ".png");
			if (d == null) continue;
			BufferedImage b = image(d);
			out.put(T + "entity/chest/" + n + ".png", chest(b, b.getWidth() / 64.0, CHEST_SINGLE));
		}
		for (String n : new String[] { "normal", "trapped", "christmas" }) {
			byte[] d = src.get(T + "entity/chest/" + n + "_double.png");
			if (d == null) continue;
			BufferedImage b = image(d);
			double s = b.getWidth() / 128.0;
			out.put(T + "entity/chest/" + n + "_left.png", chest(b, s, CHEST_LEFT));
			out.put(T + "entity/chest/" + n + "_right.png", chest(b, s, CHEST_RIGHT));
		}
	}

	// 26.x colours water itself: the picture has to be gray
	static void water(Map<String, byte[]> out) throws IOException {
		for (String n : new String[] { "water_still", "water_flow", "water_overlay" }) {
			byte[] d = out.get(T + "block/" + n + ".png");
			if (d == null) continue;
			BufferedImage b = image(d);
			for (int y = 0; y < b.getHeight(); y++) {
				for (int x = 0; x < b.getWidth(); x++) {
					int argb = b.getRGB(x, y);
					int g = (int) Math.round(0.299 * (argb >> 16 & 0xFF) + 0.587 * (argb >> 8 & 0xFF) + 0.114 * (argb & 0xFF));
					b.setRGB(x, y, (argb & 0xFF000000) | g << 16 | g << 8 | g);
				}
			}
			out.put(T + "block/" + n + ".png", png(b));
		}
	}

	// The line lies down in 1.8 and stands up in 26.x (line0 and line1); the dot is only the middle of the cross
	static void redstone(Map<String, byte[]> src, Map<String, byte[]> out) throws IOException {
		byte[] d = src.get(T + "blocks/redstone_dust_line.png");
		if (d != null) {
			BufferedImage b = image(d);
			int w = b.getWidth(), h = b.getHeight();
			BufferedImage r = new BufferedImage(h, w, BufferedImage.TYPE_INT_ARGB);
			for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) r.setRGB(h - 1 - y, x, b.getRGB(x, y));
			byte[] p = png(r);
			out.put(T + "block/redstone_dust_line0.png", p);
			out.put(T + "block/redstone_dust_line1.png", p);
		}
		d = src.get(T + "blocks/redstone_dust_cross.png");
		if (d != null) {
			BufferedImage b = image(d);
			int w = b.getWidth(), h = b.getHeight();
			BufferedImage c = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
			for (int y = h * 5 / 16; y < h * 11 / 16; y++) for (int x = w * 5 / 16; x < w * 11 / 16; x++) c.setRGB(x, y, b.getRGB(x, y));
			out.put(T + "block/redstone_dust_dot.png", png(c));
		}
	}

	// 1.8 patterns are white on black and red = how much shows; 26.x uses alpha, coloured like the pack's banner_base
	static void banners(Map<String, byte[]> out) throws IOException {
		String dir = T + "entity/banner/";
		byte[] baseData = out.get(dir + "banner_base.png");
		BufferedImage base = baseData != null ? image(baseData) : null;
		for (String p : new ArrayList<>(out.keySet())) {
			if (!p.startsWith(dir) || !p.endsWith(".png") || p.equals(dir + "banner_base.png") || p.indexOf('/', dir.length()) >= 0) continue;
			BufferedImage b = image(out.get(p));
			int w = b.getWidth(), h = b.getHeight();
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					int argb = b.getRGB(x, y);
					int a = (argb >>> 24) == 0 ? 0 : argb >> 16 & 0xFF;
					int rgb = 0xFFFFFF;
					if (base != null) rgb = base.getRGB(x * base.getWidth() / w, y * base.getHeight() / h) & 0xFFFFFF;
					b.setRGB(x, y, a << 24 | rgb);
				}
			}
			out.put(p, png(b));
		}
	}
}
