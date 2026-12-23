package io.github.resister.potpvputils;

import io.github.resister.potpvputils.visuals.NexusAddress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;

// Using an item on a 1.7 ladder, only on Nexus Players (nexusplayers.net, mc.nexusplayers.net) and only while the server
// says the player's current combat profile wants it (the "combat" part of the nexusclassic:visuals message; a missing
// flag, e.g. an older server, = off). Modern ladders send false, so they stay pure vanilla. One rule for both:
// no sprint while using an item, like 1.7.
//
// Swords (#1336, setting Block-hit Sprint Reset, flag blockingEndsSprint): the moment you block, the client stops
// sprinting and sends STOP_SPRINTING (1.7 did that itself; the 26.x client keeps sprinting until the server's "you are
// using an item" comes back a ping later). It can't sprint while blocking; letting go is left to vanilla's sprint rules,
// which match 1.7's.
//
// Food and drinks (#1337, setting Q While Eating, flag legacyEatDrop): a Q while eating gives the 1.8 free tick and
// the release on letting go (EatDrop has the rules and why). No sprint while eating or drinking, free ticks included
// (vanilla would start a sprint there because it isn't "using" for that tick). 26.x keeps a running sprint while eating
// otherwise; OverflowAnimations' disable_sprint_item_use does the same for its users, so both together are harmless.
public final class LegacyUse {

	// What the server last said about the player's combat profile (reset when leaving a server or switching)
	private static boolean blockingEndsSprint;
	private static boolean legacyEatDrop;
	// The use key went down with a blocking sword and is still held
	private static boolean holdingSword;
	private static final EatDrop EAT_DROP = new EatDrop();

	private LegacyUse() {
	}

	public static void setServerFlags(Boolean blocking, Boolean eatDrop) {
		blockingEndsSprint = Boolean.TRUE.equals(blocking);
		legacyEatDrop = Boolean.TRUE.equals(eatDrop);
		if (!blockingEndsSprint) holdingSword = false;
		if (!legacyEatDrop) EAT_DROP.reset();
	}

	public static void reset() {
		blockingEndsSprint = false;
		legacyEatDrop = false;
		holdingSword = false;
		EAT_DROP.reset();
	}

	private static boolean onNexus(Minecraft mc) {
		ServerData server = mc.getCurrentServer();
		return server != null && NexusAddress.is(server.ip);
	}

	public static boolean blockHitActive(Minecraft mc) {
		return blockingEndsSprint && PotPvPUtils.config != null && PotPvPUtils.config.blockHitSprintReset && onNexus(mc);
	}

	public static boolean eatDropActive(Minecraft mc) {
		return legacyEatDrop && PotPvPUtils.config != null && PotPvPUtils.config.legacyEatDrop && onNexus(mc);
	}

	// A sword that blocks on this server (the server gives legacy swords a use animation of its own)
	private static boolean blockingSword(ItemStack stack) {
		return !stack.isEmpty() && stack.is(ItemTags.SWORDS)
			&& (stack.getUseAnimation() == ItemUseAnimation.BLOCK || stack.has(DataComponents.CONSUMABLE));
	}

	// Food or a drink (golden apples, steak, potions, milk...)
	private static boolean eatOrDrink(ItemStack stack) {
		if (stack.isEmpty()) return false;
		ItemUseAnimation a = stack.getUseAnimation();
		return a == ItemUseAnimation.EAT || a == ItemUseAnimation.DRINK;
	}

	private static boolean usingFood(LocalPlayer player) {
		return player.isUsingItem() && eatOrDrink(player.getUseItem());
	}

	// Minecraft.startUseItem (right click, also its repeats while held): the block starts, the sprint stops
	public static void onUseStart(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (player == null || !blockHitActive(mc) || !blockingSword(player.getMainHandItem())) return;
		holdingSword = true;
		if (player.isSprinting()) player.setSprinting(false); // sent as STOP_SPRINTING with this tick's movement
	}

	// MultiPlayerGameMode.dropItem, before the item leaves the hand (Q = one item, Ctrl+Q = fullStack)
	public static void onDrop(LocalPlayer player, boolean fullStack) {
		Minecraft mc = Minecraft.getInstance();
		if (player != mc.player) return;
		ItemStack main = player.getMainHandItem();
		EAT_DROP.onDrop(eatDropActive(mc), new EatDrop.DropInfo(fullStack, player.isUsingItem(),
			player.getUsedItemHand() == InteractionHand.MAIN_HAND, eatOrDrink(main), main.getCount()));
	}

	// Start of LocalPlayer.aiStep, before this tick's movement: the free tick after a Q, or the release on letting go
	public static void beforeAiStep(LocalPlayer player) {
		Minecraft mc = Minecraft.getInstance();
		if (player != mc.player) return;
		EatDrop.Action action = EAT_DROP.beforeAiStep(eatDropActive(mc), player.isUsingItem(), mc.options.keyUse.isDown(),
			eatOrDrink(player.getMainHandItem()));
		switch (action) {
			case CLEAR -> player.stopUsingItem(); // this side only, sends nothing (1.8's clearItemInUse)
			case RELEASE -> {
				if (mc.gameMode != null) mc.gameMode.releaseUsingItem(player); // the normal RELEASE_USE_ITEM packet
			}
			default -> {
			}
		}
		// #1418: a sprint that the 1.7 rule ends stops here, before this tick's movement (see noSprint)
		if (player.isSprinting() && noSprint(player)) player.setSprinting(false);
	}

	// The 1.7 "no sprint while using an item" rule says no sprint right now: blocking with a sword (block-hit reset on), or
	// eating / drinking, or the Q-while-eating free tick with right click held. Used before the movement (aiStep HEAD and
	// LocalPlayer.canStartSprinting), so the tick never moves at sprint speed: #1418, stopping it only at aiStep TAIL let
	// the free tick move at sprint speed while no START_SPRINTING was sent, so the server saw a move it couldn't explain.
	public static boolean noSprint(LocalPlayer player) {
		Minecraft mc = Minecraft.getInstance();
		if (player != mc.player) return false;
		if (holdingSword && blockHitActive(mc) && mc.options.keyUse.isDown() && blockingSword(player.getMainHandItem())) return true;
		return eatDropActive(mc) && (usingFood(player) || (EAT_DROP.inWindow() && mc.options.keyUse.isDown()));
	}

	// End of LocalPlayer.aiStep, after vanilla decided the sprint for this tick and before LocalPlayer.tick sends it
	public static void afterAiStep(LocalPlayer player) {
		Minecraft mc = Minecraft.getInstance();
		if (player != mc.player) return;
		if (holdingSword) {
			if (!blockHitActive(mc) || !mc.options.keyUse.isDown() || !blockingSword(player.getMainHandItem())) {
				holdingSword = false; // let go (or the sword is gone): vanilla's sprint rules from here, as in 1.7
			} else if (player.isSprinting()) {
				player.setSprinting(false);
			}
		}
		if (player.isSprinting() && eatDropActive(mc)
			&& (usingFood(player) || (EAT_DROP.inWindow() && mc.options.keyUse.isDown()))) {
			player.setSprinting(false);
		}
	}
}
