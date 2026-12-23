package io.github.resister.potpvputils.apollo;

import java.io.InputStream;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.resister.potpvputils.GameTextures;
import io.github.resister.potpvputils.PotPvPUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

// Colored Fire. Colouring the game's own flames only darkens them: they are orange, so blue comes out nearly black (that is
// how it looks in Lunar). So the pack's own two fire textures are copied in gray, brightest parts white, and those are
// coloured. Made the first time a player burns in a colour, again after a pack change (reset).
public final class FireTextures {

	private static final Identifier[] GAME = {Identifier.withDefaultNamespace("textures/block/fire_0.png"), Identifier.withDefaultNamespace("textures/block/fire_1.png")};
	private static final Identifier[] GRAY = {Identifier.fromNamespaceAndPath("potpvputils", "colored_fire_0"), Identifier.fromNamespaceAndPath("potpvputils", "colored_fire_1")};
	private static final int[] FRAMES = new int[2];
	private static final int[] TICKS = new int[2]; // per frame
	private static boolean ready, failed;

	private FireTextures() {
	}

	public static void reset() {
		ready = false;
		failed = false;
	}

	// false: no usable texture, the normal flames are drawn
	public static boolean ready() {
		if (ready || failed) return ready;
		try {
			for (int i = 0; i < 2; i++) load(i);
			ready = true;
		} catch (Throwable t) {
			failed = true;
			PotPvPUtils.LOGGER.warn("Colored fire: couldn't use the fire textures, flames keep their normal colour ({})", t.toString());
		}
		return ready;
	}

	private static void load(int i) throws Exception {
		var resource = Minecraft.getInstance().getResourceManager().getResourceOrThrow(GAME[i]);
		var animation = resource.metadata().getSection(AnimationMetadataSection.TYPE);
		NativeImage image;
		try (InputStream in = resource.open()) {
			image = NativeImage.read(in);
		}
		try {
			int w = image.getWidth(), h = image.getHeight(), brightest = 1;
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					int c = image.getPixel(x, y);
					if (c >>> 24 > 25) brightest = Math.max(brightest, light(c));
				}
			}
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					int c = image.getPixel(x, y);
					int v = Math.min(255, light(c) * 255 / brightest);
					image.setPixel(x, y, c & 0xFF000000 | v << 16 | v << 8 | v);
				}
			}
			// Frames are squares under each other
			FRAMES[i] = animation.isPresent() ? Math.max(1, h / Math.max(1, animation.get().frameHeight().orElse(w))) : 1;
			TICKS[i] = animation.isPresent() ? Math.max(1, animation.get().defaultFrameTime()) : 1;
		} catch (Throwable t) {
			image.close(); // nobody else will
			throw t;
		}
		GameTextures.register(GRAY[i], image);
	}

	// Red alone would make the whole flame equally bright; green is what separates the yellow core from the orange tips
	private static int light(int argb) {
		int r = argb >> 16 & 0xFF, g = argb >> 8 & 0xFF, b = argb & 0xFF;
		return (Math.max(r, Math.max(g, b)) * 55 + g * 45) / 100;
	}

	public static Identifier texture(int i) {
		return GRAY[i];
	}

	// One layer of flames, like FlameFeatureRenderer's
	public static void quad(PoseStack.Pose pose, VertexConsumer out, int i, boolean mirrored, float r, float yo, float zo, int color, int light) {
		int frame = (int) (Util.getMillis() / 50 / TICKS[i] % FRAMES[i]);
		float v0 = frame / (float) FRAMES[i], v1 = (frame + 1) / (float) FRAMES[i];
		float u0 = mirrored ? 1 : 0, u1 = mirrored ? 0 : 1;
		vertex(pose, out, -r, -yo, zo, u1, v1, color, light);
		vertex(pose, out, r, -yo, zo, u0, v1, color, light);
		vertex(pose, out, r, 1.4F - yo, zo, u0, v0, color, light);
		vertex(pose, out, -r, 1.4F - yo, zo, u1, v0, color, light);
	}

	private static void vertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float u, float v, int color, int light) {
		out.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setUv1(0, 10).setLight(light).setNormal(pose, 0.0F, 1.0F, 0.0F);
	}
}
