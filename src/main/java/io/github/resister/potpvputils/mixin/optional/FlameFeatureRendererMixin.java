package io.github.resister.potpvputils.mixin.optional;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.resister.potpvputils.apollo.ApolloState;
import io.github.resister.potpvputils.apollo.FireTextures;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.FlameFeatureRenderer;
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.LightCoordsUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Apollo's Colored Fire: burning players with a colour are left out of the game's own flames and drawn after them, with the
// same shape but the gray textures (FireTextures)
@Mixin(FlameFeatureRenderer.class)
public abstract class FlameFeatureRendererMixin extends RenderTypeFeatureRenderer<FlameFeatureRenderer.Submit> {

	private static int potpvputils$color(FlameFeatureRenderer.Submit submit) {
		int color = submit.entityRenderState() instanceof ApolloState looks ? looks.potpvputils$getFire() : 0;
		return color != 0 && FireTextures.ready() ? color : 0;
	}

	@Inject(method = "prepare", at = @At("HEAD"), cancellable = true)
	private void potpvputils$skip(FlameFeatureRenderer.Submit submit, VertexConsumer buffer, TextureAtlasSprite fire1, TextureAtlasSprite fire2, CallbackInfo ci) {
		if (potpvputils$color(submit) != 0) ci.cancel();
	}

	@Inject(method = "buildGroup", at = @At("TAIL"))
	private void potpvputils$colored(FeatureFrameContext context, List<FlameFeatureRenderer.Submit> submits, CallbackInfo ci) {
		for (FlameFeatureRenderer.Submit submit : submits) {
			int color = potpvputils$color(submit);
			if (color == 0) continue;
			// The numbers are those of FlameFeatureRenderer.prepare
			PoseStack.Pose pose = submit.pose();
			EntityRenderState state = submit.entityRenderState();
			float s = state.boundingBoxWidth * 1.4F;
			pose.scale(s, s, s);
			float h = state.boundingBoxHeight / s;
			pose.rotate(submit.rotation());
			pose.translate(0.0F, 0.0F, 0.3F - (int) h * 0.02F);
			int light = LightCoordsUtil.withBlock(state.lightCoords, 15);
			float r = 0.5F, yo = 0.0F, zo = 0.0F;
			for (int layer = 0; h > 0.0F; layer++) {
				int texture = layer % 2;
				VertexConsumer out = this.getVertexBuilder(RenderTypes.entityCutoutCull(FireTextures.texture(texture)));
				FireTextures.quad(pose, out, texture, layer / 2 % 2 == 0, r, yo, zo, color, light);
				h -= 0.45F;
				yo -= 0.45F;
				r *= 0.9F;
				zo -= 0.03F;
			}
		}
	}
}
