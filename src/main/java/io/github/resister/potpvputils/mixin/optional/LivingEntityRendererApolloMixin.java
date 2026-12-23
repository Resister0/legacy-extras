package io.github.resister.potpvputils.mixin.optional;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.resister.potpvputils.apollo.PlayerLooks;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.scores.Team;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Apollo's nametag visibility: as if the scoreboard team said "always" or "never"
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererApolloMixin {

	@WrapOperation(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/scores/Team;getNameTagVisibility()Lnet/minecraft/world/scores/Team$Visibility;"))
	private Team.Visibility potpvputils$shown(Team team, Operation<Team.Visibility> original, LivingEntity entity, double distance) {
		return PlayerLooks.visibility(entity, original.call(team));
	}

	@Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z", at = @At("HEAD"), cancellable = true)
	private void potpvputils$hidden(LivingEntity entity, double distance, CallbackInfoReturnable<Boolean> cir) {
		if (PlayerLooks.hidden(entity)) cir.setReturnValue(false);
	}
}
