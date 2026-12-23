package io.github.resister.potpvputils.mixin.optional;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.resister.potpvputils.apollo.ApolloState;
import io.github.resister.potpvputils.apollo.PlayerLooks;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Apollo's Glow, Colored Fire and Nametags (PlayerLooks)
@Mixin(EntityRenderer.class)
public abstract class EntityRendererApolloMixin {

	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;F)V", at = @At("RETURN"))
	private void potpvputils$looks(Entity entity, EntityRenderState state, float partialTicks, CallbackInfo ci) {
		state.outlineColor = PlayerLooks.outline(entity, state.outlineColor);
		// Another optional hook adds ApolloState: without it the names and flames stay normal
		if (!(state instanceof ApolloState looks)) return;
		looks.potpvputils$setFire(PlayerLooks.fire(entity));
		List<Component> lines = state.nameTag == null ? null : PlayerLooks.nametag(entity, state.nameTag);
		if (lines != null) state.nameTag = lines.getFirst();
		looks.potpvputils$setLines(lines == null || lines.size() < 2 ? null : lines.subList(1, lines.size()));
	}

	// The other lines, each one row higher than the last (the pose is still at the name's row)
	@Inject(method = "submitNameDisplay(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;I)V",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"))
	private void potpvputils$lines(EntityRenderState state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera, int offset, CallbackInfo ci) {
		List<Component> lines = state instanceof ApolloState looks ? looks.potpvputils$getLines() : null;
		if (lines == null || state.nameTag == null) return;
		for (Component line : lines) {
			pose.translate(0.0F, 9.0F * 1.15F * 0.025F, 0.0F);
			out.submitNameTag(pose, state.nameTagAttachment, offset, line, !state.isDiscrete, state.lightCoords, camera);
		}
	}
}
