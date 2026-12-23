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
// it only changes what this player's own screen shows.
//
// Sprint Crit Particles (setting, flag sprintCrits): 1.8 showed a critical hit's particles the moment you clicked, also
// while sprinting. 26.x never shows a crit while sprinting on your own screen, so on a server that counts sprint crits
// (1.7/1.8 rules) they appeared only when the server's answer came back, one ping later. Shown at once here, with the
// same conditions 1.8 used (falling, not on the ground, not on a ladder, not in water, not blind, not riding).
//
// 1.8 Movement Catch-up (setting legacyCatchUp, flag lerpCatchUp) isn't in the builds for 26.4. It skipped a waiting step
// when 26.3 kept showing another player one tick late; 26.4 has no such queue: whatever is waiting is played within three
// ticks after every update (SteppedInterpolationHandler). The flag is ignored and nexusclassic:catchup is never listened
// on, so a server never counts on this client drawing players that way.
public final class LegacyHits {

	private static boolean sprintCrits;
	// The attack that is running (MultiPlayerGameMode.attack): a 1.8 sprint crit that 26.x won't show
	private static Entity pendingCrit;

	private LegacyHits() {
	}

	public static void setServerFlags(Boolean crits) {
		sprintCrits = Boolean.TRUE.equals(crits);
	}

	public static void reset() {
		sprintCrits = false;
		pendingCrit = null;
	}

	private static boolean onNexus(Minecraft mc) {
		ServerData server = mc.getCurrentServer();
		return server != null && NexusAddress.is(server.ip);
	}

	public static boolean sprintCritsActive(Minecraft mc) {
		return sprintCrits && PotPvPUtils.config != null && PotPvPUtils.config.legacySprintCrits && onNexus(mc);
	}

	// ---------- Sprint crit particles ----------

	// MultiPlayerGameMode.attack HEAD: the sprint and the charge are still as they were at the click
	public static void beforeAttack(Player player, Entity target) {
		pendingCrit = null;
		Minecraft mc = Minecraft.getInstance();
		if (!(player instanceof LocalPlayer) || player != mc.player || !(target instanceof RemotePlayer)) return;
		if (!sprintCritsActive(mc) || !player.isSprinting()) return; // not sprinting: vanilla shows it itself
		if (player.getAttackStrengthScale(0.5F) <= 0.9F) return; // 26.x's own rule for a crit (the server's 1.7 profiles keep it full)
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
}
