package io.github.resister.potpvputils;

import io.github.resister.potpvputils.visuals.NexusAddress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

// How hits look on Nexus Players' 1.7 ladders, like on a 1.8 client (#1432). Only on nexusplayers.net /
// mc.nexusplayers.net and only while the server says the player's combat profile wants it (the "combat" part of the
// nexusclassic:visuals message; a missing flag, e.g. an older server, = off). Nothing here sends anything to the server:
// both only change what this player's own screen shows.
//
// Sprint Crit Particles (setting, flag sprintCrits): 1.8 showed a critical hit's particles the moment you clicked, also
// while sprinting. 26.3 never shows a crit while sprinting on your own screen, so on a server that counts sprint crits
// (1.7/1.8 rules) they appeared only when the server's answer came back, one ping later. Shown at once here, with the
// same conditions 1.8 used (falling, not on the ground, not on a ladder, not in water, not blind, not riding).
//
// 1.8 Movement Catch-up (setting, flag lerpCatchUp = ticks): see CatchUp.
public final class LegacyHits {

	private static boolean sprintCrits;
	private static int lerpCatchUp;
	// The attack that is running (MultiPlayerGameMode.attack): a 1.8 sprint crit that 26.3 won't show
	private static Entity pendingCrit;
	// The body being moved right now (SteppedInterpolationHandler.doInterpolate, main thread): its catch-up ticks, or 0
	private static int currentCatchUp;

	private LegacyHits() {
	}

	public static void setServerFlags(Boolean crits, int catchUp) {
		sprintCrits = Boolean.TRUE.equals(crits);
		lerpCatchUp = Math.max(0, catchUp);
	}

	public static void reset() {
		sprintCrits = false;
		lerpCatchUp = 0;
		pendingCrit = null;
		currentCatchUp = 0;
	}

	private static boolean onNexus(Minecraft mc) {
		ServerData server = mc.getCurrentServer();
		return server != null && NexusAddress.is(server.ip);
	}

	public static boolean sprintCritsActive(Minecraft mc) {
		return sprintCrits && PotPvPUtils.config != null && PotPvPUtils.config.legacySprintCrits && onNexus(mc);
	}

	// Catch-up ticks for other players right now, or 0 = vanilla. Uses the setting as announced when the game started
	// (ServerVisuals.catchUpListening), never the live value: the server relies on the announcement for as long as it stands, so the client must not stop on its own while connected.
	public static int catchUpTicks(Minecraft mc) {
		return lerpCatchUp > 0 && io.github.resister.potpvputils.visuals.ServerVisuals.catchUpListening() && onNexus(mc) ? lerpCatchUp : 0;
	}

	// ---------- Sprint crit particles ----------

	// MultiPlayerGameMode.attack HEAD: the sprint and the charge are still as they were at the click
	public static void beforeAttack(Player player, Entity target) {
		pendingCrit = null;
		Minecraft mc = Minecraft.getInstance();
		if (!(player instanceof LocalPlayer) || player != mc.player || !(target instanceof RemotePlayer)) return;
		if (!sprintCritsActive(mc) || !player.isSprinting()) return; // not sprinting: vanilla shows it itself
		if (player.getAttackStrengthScale(0.5F) <= 0.9F) return; // 26.3's own rule for a crit (the server's 1.7 profiles keep it full)
		if (player.fallDistance > 0.0 && !player.onGround() && !player.onClimbable() && !player.isInWater()
			&& !player.hasEffect(MobEffects.BLINDNESS) && !player.isPassenger() && target.isAttackable()
			&& !target.skipAttackInteraction(player)) {
			pendingCrit = target;
		}
	}

	// MultiPlayerGameMode.attack TAIL: the particles, where vanilla would have put them
	public static void afterAttack(Player player) {
		Entity target = pendingCrit;
		pendingCrit = null;
		if (target != null && player instanceof LocalPlayer local && !target.isRemoved()) local.crit(target);
	}

	// ---------- Movement catch-up (the interpolation mixins) ----------

	public static void beginInterpolate(Entity entity) {
		Minecraft mc = Minecraft.getInstance();
		currentCatchUp = entity instanceof RemotePlayer && entity.level().isClientSide() ? catchUpTicks(mc) : 0;
	}

	public static void endInterpolate() {
		currentCatchUp = 0;
	}

	public static int currentCatchUp() {
		return currentCatchUp;
	}
}
