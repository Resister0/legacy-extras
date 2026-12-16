package io.github.resister.potpvputils;

import io.github.resister.potpvputils.visuals.NexusAddress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;

// Block-hit sprint reset, only on Nexus Players (nexusplayers.net, mc.nexusplayers.net) and only while the server
// says the player's current combat profile has blockingEndsSprint on (the "combat" part of the nexusclassic:visuals
// message; without it, e.g. an older server, this stays off). Modern ladders send false, so they stay pure vanilla.
//
// What 1.7 did: the moment you blocked with a sword your client stopped sprinting and sent STOP_SPRINTING; it couldn't
// sprint again while blocking; after letting go it started sprinting again by its normal rules (sprint key held or toggle
// sprint = at once, START_SPRINTING sent; W only = after the next W tap). The 26.3 client keeps sprinting until the
// server's "you are using an item" comes back a ping later, so the server stops the sprint (blockingEndsSprint) before
// the client knows. Here the client does it itself, at the click: the same STOP the server would cause, without the ping.
// Letting go is left to vanilla's own sprint rules, which match 1.7's.
public final class BlockHitSprint {

	// What the server last said about the player's combat profile (reset when leaving a server or switching)
	private static boolean serverSays;
	// The use key went down with a blocking sword and is still held
	private static boolean holding;

	private BlockHitSprint() {
	}

	public static void setServerFlag(Boolean on) {
		serverSays = Boolean.TRUE.equals(on);
		if (!serverSays) holding = false;
	}

	public static void reset() {
		serverSays = false;
		holding = false;
	}

	public static boolean active(Minecraft mc) {
		if (!serverSays || PotPvPUtils.config == null || !PotPvPUtils.config.blockHitSprintReset) return false;
		ServerData server = mc.getCurrentServer();
		return server != null && NexusAddress.is(server.ip);
	}

	// A sword that blocks on this server (the server gives legacy swords a use animation of its own)
	private static boolean blockingSword(ItemStack stack) {
		return !stack.isEmpty() && stack.is(ItemTags.SWORDS)
			&& (stack.getUseAnimation() == ItemUseAnimation.BLOCK || stack.has(DataComponents.CONSUMABLE));
	}

	// Minecraft.startUseItem (right click, also its repeats while held): the block starts, the sprint stops
	public static void onUseStart(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (player == null || !active(mc) || !blockingSword(player.getMainHandItem())) return;
		holding = true;
		if (player.isSprinting()) player.setSprinting(false); // sent as STOP_SPRINTING with this tick's movement
	}

	// End of LocalPlayer.aiStep, before the tick's movement and sprint state are sent: no sprint while blocking
	public static void afterAiStep(LocalPlayer player) {
		if (!holding) return;
		Minecraft mc = Minecraft.getInstance();
		if (player != mc.player || !active(mc) || !mc.options.keyUse.isDown() || !blockingSword(player.getMainHandItem())) {
			holding = false; // let go (or the sword is gone): vanilla's sprint rules from here, as in 1.7
			return;
		}
		if (player.isSprinting()) player.setSprinting(false);
	}
}
