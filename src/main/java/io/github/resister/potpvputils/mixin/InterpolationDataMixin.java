package io.github.resister.potpvputils.mixin;

import java.util.LinkedList;

import io.github.resister.potpvputils.CatchUp;
import io.github.resister.potpvputils.LegacyHits;
import net.minecraft.core.PositionAndRotation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 1.8 Movement Catch-up (#1432), the rule in CatchUp: at the start of a tick's interpolation, skip the oldest waiting
// 1-tick step once the queue has been a tick behind for the server's number of ticks. Only while LegacyHits says this body
// qualifies (another player, on Nexus, the server's flag and the setting on); otherwise the count stays 0 and nothing changes.
@Mixin(targets = "net.minecraft.world.entity.SteppedInterpolationHandler$InterpolationData")
public abstract class InterpolationDataMixin {

	@Shadow
	@Final
	private LinkedList<Object> remainingSteps;
	@Shadow
	@Final
	private PositionAndRotation.Mutable lastStepPosRot;
	@Shadow
	private float currentStepTicks;
	@Shadow
	private float remainingTicks;

	@Unique
	private int potpvputils$backlog;

	@Inject(method = "getNewPositionAndRotation", at = @At("HEAD"))
	private void potpvputils$catchUp(CallbackInfoReturnable<PositionAndRotation> cir) {
		int k = LegacyHits.currentCatchUp();
		if (k <= 0) {
			this.potpvputils$backlog = 0;
			return;
		}
		boolean allOneTick = true;
		for (Object step : this.remainingSteps) {
			if (((StepAccessor) step).potpvputils$tickOffset() != 1) {
				allOneTick = false;
				break;
			}
		}
		boolean behind = CatchUp.behind(this.remainingSteps.size(), allOneTick, this.remainingTicks, this.currentStepTicks);
		this.potpvputils$backlog = CatchUp.backlog(this.potpvputils$backlog, k, behind);
		if (CatchUp.skip(this.potpvputils$backlog, k)) {
			Object oldest = this.remainingSteps.removeFirst();
			PositionAndRotation.Mutable step = (PositionAndRotation.Mutable) oldest;
			this.lastStepPosRot.set(step.position(), step.yRot(), step.xRot());
			this.remainingTicks -= ((StepAccessor) oldest).potpvputils$tickOffset();
			this.potpvputils$backlog = 0;
		}
	}
}
