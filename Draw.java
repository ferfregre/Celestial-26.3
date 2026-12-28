package dev.iney;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/** Скругления, тени, иконки, гладкий шрифт и easing. */
final class Draw {
	static float alpha = 1;
	static int fontScale = 2;

	static Identifier id(String path) { return Identifier.fromNamespaceAndPath("iney", path); }

	private static final Identifier CIRCLE = id("textures/gui/circle.png");
	private static final Identifier SHADOW = id("textures/gui/shadow.png");

	static int withAlpha(int color, float a) {
		return Math.round(Math.clamp(a, 0f, 1f) * 255) << 24 | color & 0xFFFFFF;
	}

	static int fade(int color) { return withAlpha(color, (color >>> 24) / 255f * alpha); }

	static int mix(int a, int b, float t) {
		int out = 0;
		for (int shift = 0; shift < 32; shift += 8) {
			int x = a >>> shift & 255, y = b >>> shift & 255;
			out |= Math.round(x + (y - x) * Math.clamp(t, 0f, 1f)) << shift;
		}
		return out;
	}

	static float approach(float value, float target, float speed, float dt) {
		return value + (target - value) * (1 - (float) Math.exp(-speed * dt));
	}

	static float easeOutCubic(float t) { return 1 - (1 - t) * (1 - t) * (1 - t); }

	static float easeOutBack(float t) {
		float u = t - 1;
		return 1 + 2.4f * u * u * u + 1.4f * u * u;
	}

	static void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int color) {
		nine(g, CIRCLE, x, y, w, h, r, color);
	}

	static void shadow(GuiGraphicsExtractor g, int x, int y, int w, int h, int spread, int color) {
		nine(g, SHADOW, x - spread, y - spread, w + spread * 2, h + spread * 2, spread * 2, color);
	}

	// 9-slice: углы не растягиваются, поэтому скругление остаётся ровным
	private static void nine(GuiGraphicsExtractor g, Identifier tex, int x, int y, int w, int h, int c, int color) {
		c = Math.min(c, Math.min(w, h) / 2);
		int[] xs = {x, x + c, x + w - c, x + w}, ys = {y, y + c, y + h - c, y + h};
		float[] uv = {0, 31.5f, 32};
		int[] size = {32, 1, 32};
		int tint = fade(color);
		for (int i = 0; i < 3; i++) {
			for (int j = 0; j < 3; j++) {
				int dw = xs[i + 1] - xs[i], dh = ys[j + 1] - ys[j];
				if (dw > 0 && dh > 0) {
					g.blit(RenderPipelines.GUI_TEXTURED, tex, xs[i], ys[j], uv[i], uv[j], dw, dh, size[i], size[j], 64, 64, tint);
				}
			}
		}
	}

	static void icon(GuiGraphicsExtractor g, String name, int x, int y, int size, int color) {
		g.blit(RenderPipelines.GUI_TEXTURED, id("textures/gui/icon_" + name + ".png"),
				x, y, 0, 0, size, size, 32, 32, 32, 32, fade(color));
	}

	private static Component styled(String s, boolean small) {
		var font = new FontDescription.Resource(id((small ? "small" : "ui") + fontScale));
		return Component.literal(s).withStyle(Style.EMPTY.withFont(font));
	}

	static int width(String s, boolean small) { return Minecraft.getInstance().font.width(styled(s, small)); }

	static void text(GuiGraphicsExtractor g, String s, int x, int y, int color, boolean small) {
		g.text(Minecraft.getInstance().font, styled(s, small), x, y, fade(color), false);
	}

	static String fit(String s, int max, boolean small) {
		if (width(s, small) <= max) return s;
		while (!s.isEmpty() && width(s + "…", small) > max) s = s.substring(0, s.length() - 1);
		return s + "…";
	}
}
