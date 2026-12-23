package io.github.resister.potpvputils.respack;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Optional;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.GpuTexture;
import io.github.resister.potpvputils.PotPvPUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

// String Colour: tripwire string in flat red, or flashing red -> white -> blue (250 ms each, hard snaps, like old
// CheatBreaker). Works by writing a recoloured copy of the tripwire texture straight into the block atlas on the
// GPU (all mip levels), only when the colour changes. Off writes the original back.
// The original comes from the current resource packs (textures/block/tripwire.png), so pack strings keep their shape.
public final class StringColour {

	private static final Identifier SPRITE = Identifier.withDefaultNamespace("block/tripwire");
	private static final Identifier TEXTURE = Identifier.withDefaultNamespace("textures/block/tripwire.png");
	private static final long FLASH_STEP_MS = 250;
	private static final int[] FLASH = {0xFF0000, 0xFFFFFF, 0x0000FF};
	private static final int ORIGINAL = -1;
	private static final int UNKNOWN = -2;

	private static TextureAtlasSprite sprite;
	private static int[] originalPixels;
	private static int width;
	private static int height;
	private static int applied = UNKNOWN;
	private static boolean failed;
	private static String failedMode;

	private StringColour() {
	}

	private static int wanted() {
		String mode = PotPvPUtils.config == null ? "Off" : PotPvPUtils.config.stringMode;
		if ("Red".equals(mode)) return 0xFF0000;
		if ("Flashing".equals(mode)) return FLASH[(int) ((System.currentTimeMillis() / FLASH_STEP_MS) % FLASH.length)];
		return ORIGINAL;
	}

	// Called every client tick (render thread)
	public static void tick() {
		String mode = PotPvPUtils.config == null ? "Off" : PotPvPUtils.config.stringMode;
		if (failed) {
			if (mode.equals(failedMode)) return;
			failed = false; // setting changed: try again
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		int want = wanted();
		try {
			TextureAtlas atlas = mc.getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
			TextureAtlasSprite current = atlas.getSprite(SPRITE);
			if (current != sprite) {
				// Atlas rebuilt (pack change): it holds the pack's original texture again
				sprite = current;
				originalPixels = null;
				applied = ORIGINAL;
			}
			if (want == applied) return;
			if (originalPixels == null && !readOriginal(mc)) {
				fail(mode, "couldn't read " + TEXTURE);
				return;
			}
			upload(want == ORIGINAL ? originalPixels : tint(originalPixels, want));
			applied = want;
		} catch (Throwable t) {
			PotPvPUtils.LOGGER.warn("String colour: couldn't change the tripwire texture", t);
			fail(mode, null);
		}
	}

	private static void fail(String mode, String message) {
		if (message != null) PotPvPUtils.LOGGER.warn("String colour: {}", message);
		failed = true;
		failedMode = mode;
	}

	private static boolean readOriginal(Minecraft mc) throws Exception {
		width = sprite.contents().width();
		height = sprite.contents().height();
		Optional<Resource> resource = mc.getResourceManager().getResource(TEXTURE);
		if (resource.isEmpty()) return false;
		try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
			if (image.getWidth() < width || image.getHeight() < height) return false;
			int[] pixels = new int[width * height];
			for (int y = 0; y < height; y++) {
				for (int x = 0; x < width; x++) {
					pixels[y * width + x] = image.getPixel(x, y); // ARGB
				}
			}
			originalPixels = pixels;
			return true;
		}
	}

	private static int[] tint(int[] pixels, int rgb) {
		int[] out = new int[pixels.length];
		for (int i = 0; i < pixels.length; i++) {
			int alpha = pixels[i] >>> 24;
			out[i] = alpha == 0 ? 0 : (alpha << 24) | rgb;
		}
		return out;
	}

	private static void upload(int[] base) {
		Minecraft mc = Minecraft.getInstance();
		GpuTexture texture = mc.getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).textureView().texture();
		int atlasWidth = texture.getWidth(0);
		int atlasHeight = texture.getHeight(0);
		int x0 = Math.round(sprite.getU0() * atlasWidth);
		int y0 = Math.round(sprite.getV0() * atlasHeight);

		int[] level = base;
		int w = width;
		int h = height;
		for (int mip = 0; mip < texture.getMipLevels() && w >= 1 && h >= 1; mip++) {
			ByteBuffer buffer = buffer(mip, w * h * 4);
			for (int argb : level) {
				buffer.put((byte) (argb >> 16)).put((byte) (argb >> 8)).put((byte) argb).put((byte) (argb >>> 24));
			}
			buffer.flip();
			RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, buffer, mip, 0, x0 >> mip, y0 >> mip, w, h);
			level = halve(level, w, h);
			w /= 2;
			h /= 2;
		}
	}

	// One reusable buffer per mip level (Flashing uploads 4 times a second; before, every upload made new
	// off-heap buffers that only went away when Java's garbage collector got round to them)
	private static ByteBuffer[] buffers = new ByteBuffer[0];

	private static ByteBuffer buffer(int mip, int bytes) {
		if (mip >= buffers.length) buffers = java.util.Arrays.copyOf(buffers, mip + 1);
		ByteBuffer buffer = buffers[mip];
		if (buffer == null || buffer.capacity() != bytes) {
			buffer = ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder());
			buffers[mip] = buffer;
		}
		buffer.clear();
		return buffer;
	}

	// Next mip level: average of each 2x2 block (colour averaged over the visible pixels only)
	private static int[] halve(int[] pixels, int w, int h) {
		int nw = Math.max(1, w / 2);
		int nh = Math.max(1, h / 2);
		int[] out = new int[nw * nh];
		for (int y = 0; y < nh; y++) {
			for (int x = 0; x < nw; x++) {
				int a = 0, r = 0, g = 0, b = 0, visible = 0;
				for (int dy = 0; dy < 2; dy++) {
					for (int dx = 0; dx < 2; dx++) {
						int px = Math.min(w - 1, x * 2 + dx);
						int py = Math.min(h - 1, y * 2 + dy);
						int c = pixels[py * w + px];
						int ca = c >>> 24;
						a += ca;
						if (ca > 0) {
							r += (c >> 16) & 0xFF;
							g += (c >> 8) & 0xFF;
							b += c & 0xFF;
							visible++;
						}
					}
				}
				out[y * nw + x] = visible == 0 ? 0 : ((a / 4) << 24) | ((r / visible) << 16) | ((g / visible) << 8) | (b / visible);
			}
		}
		return out;
	}
}
