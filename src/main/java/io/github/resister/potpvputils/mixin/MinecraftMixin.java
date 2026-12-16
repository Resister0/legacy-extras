package io.github.resister.potpvputils.mixin;

import io.github.resister.potpvputils.HitDelayClick;
import io.github.resister.potpvputils.PotPvPUtils;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {

	// Set to 10 by vanilla when an attack misses (in survival/adventure); startAttack does nothing while it's above 0
	@Shadow
	private int missTime;

	// Hit Delay Fix (port of ghast/HitDelayFixMod): reset the miss delay on every real attack click.
	// Same idea as 1.8.9's attackCooldown reset in doAttack. Click only: startAttack calls without a click
	// (holding left click) keep vanilla's delay, so holding can't auto-hit after a miss.
	@Inject(method = "startAttack", at = @At("HEAD"))
	private void potpvputils$hitDelayFix(CallbackInfoReturnable<Boolean> cir) {
		boolean clicked = HitDelayClick.clicked;
		HitDelayClick.clicked = false;
		// Only the normal miss delay (10 ticks after a miss). Vanilla also sets missTime to 10000 while a menu is open
		// and when the mouse is grabbed again (closing a menu, clicking back into the window), so the click that
		// closes a menu or refocuses the game doesn't attack. Resetting that too made those clicks hit by themselves.
		if (clicked && this.missTime > 0 && this.missTime <= 10 && PotPvPUtils.config != null && PotPvPUtils.config.hitDelayFix) {
			this.missTime = 0;
		}
	}

	// Block-hit sprint reset: a right click with a blocking sword stops the sprint at once, like 1.7 (LegacyUse)
	@Inject(method = "startUseItem", at = @At("HEAD"))
	private void potpvputils$blockHitSprint(CallbackInfo ci) {
		io.github.resister.potpvputils.LegacyUse.onUseStart((Minecraft) (Object) this);
	}
}
