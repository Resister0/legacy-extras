package io.github.resister.potpvputils.respack;

import io.github.resister.potpvputils.PotPvPUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

// Clear Glass: Regular = glass + glass panes invisible, All = stained glass (and panes) too.
// BlockStateBaseMixin makes those blocks' render shape INVISIBLE (vanilla and Sodium both skip drawing them).
public final class ClearGlass {

	private static volatile String applied = "Off";
	private static final java.util.Map<Block, Boolean> STAINED = new java.util.concurrent.ConcurrentHashMap<>();

	private ClearGlass() {
	}

	public static boolean hides(Block block) {
		String mode = applied;
		if ("Off".equals(mode)) return false;
		if (block == Blocks.GLASS || block == Blocks.GLASS_PANE) return true;
		if (!"All".equals(mode)) return false;
		return STAINED.computeIfAbsent(block, b -> {
			String path = BuiltInRegistries.BLOCK.getKey(b).getPath();
			return path.endsWith("_stained_glass") || path.endsWith("_stained_glass_pane");
		});
	}

	// Every tick: when the setting changed, rebuild the chunks so glass appears / disappears
	public static void tick() {
		String mode = PotPvPUtils.config == null ? "Off" : PotPvPUtils.config.clearGlass;
		if (mode.equals(applied)) return;
		applied = mode;
		Minecraft mc = Minecraft.getInstance();
		if (mc.levelExtractor != null && mc.level != null) mc.levelExtractor.allChanged();
	}
}
