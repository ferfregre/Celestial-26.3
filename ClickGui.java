package dev.iney;

import static dev.iney.Draw.*;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class ClickGui extends Screen {
	private static final int W = 440, H = 270, COL = 159, TOP = 38, BOTTOM = 262;
	private static final int BG = 0xF4131621, SIDE = 0xFF0E1119, CARD = 0xFF1A1E2B, HOVER = 0xFF232839;
	private static final int TEXT = 0xFFE8ECF6, MUTED = 0xFF7D849B, OFF = 0xFF2E3347, WHITE = 0xFFFFFFFF;
	private static Module.Category current = Module.Category.PLAYER;

	private record Hit(float x, float y, float w, float h, IntConsumer action) { }

	private final List<Hit> hits = new ArrayList<>();
	private final float[][] flakes = new float[70][3];
	private float k = 1, px, py, open, dt, enter, scroll, scrollTarget, maxScroll, selY = -1, focus, lastX, dragX;
	private long last = System.nanoTime();
	private boolean closing, searching;
	private String query = "";
	private Module.Setting dragging;
	private int accent = Module.accent();

	public ClickGui() {
		super(Component.literal("Iney"));
		var random = new Random();
		for (float[] f : flakes) {
			for (int i = 0; i < 3; i++) f[i] = random.nextFloat();
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		// свой фон с плавным затемнением рисуется ниже
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		long now = System.nanoTime();
		float raw = Math.min((now - last) / 1e9f, 0.05f); // анимации не зависят от FPS
		last = now;
		dt = raw * (float) Module.SPEED.value;
		open = Math.clamp(open + (closing ? -dt * 6 : dt * 3.5f), 0f, 1f);
		enter = Math.min(enter + dt * 2.2f, 3f);
		if (closing && open == 0) {
			minecraft.gui.setScreen(null);
			return;
		}
		accent = mix(accent, Module.accent(), 1 - (float) Math.exp(-8 * dt));

		var window = minecraft.getWindow();
		float fitScale = Math.min(window.getWidth() / 460f, window.getHeight() / 290f);
		float pixels = Math.min(Math.clamp(Math.round(window.getHeight() / 540f), 2, 4), fitScale);
		fontScale = Math.clamp(Math.round(pixels), 2, 4);
		k = pixels / (float) window.getGuiScale(); // размер меню не зависит от GUI Scale
		float vw = width / k, vh = height / k;
		px = (vw - W) / 2;
		py = (vh - H) / 2;
		float mx = mouseX / k - px, my = mouseY / k - py;

		alpha = open;
		g.fill(0, 0, width, height, fade(withAlpha(0x05070D, (float) Module.DIM.value)));
		var pose = g.pose();
		pose.pushMatrix();
		pose.scale(k, k);
		if (Module.SNOW.value > 0) snow(g, vw, vh, raw);

		float scale = closing ? 0.92f + 0.08f * open : 0.85f + 0.15f * easeOutBack(open);
		pose.translate(px + W / 2f, py + H / 2f);
		pose.scale(scale, scale);
		pose.translate(-W / 2f, -H / 2f);

		hits.clear();
		shadow(g, 0, 4, W, H, 22, 0xB0000000);
		round(g, 0, 0, W, H, 12, BG);
		sidebar(g, mx, my);
		searchBox(g);
		content(g, mx, my);
		pose.popMatrix();
		alpha = 1;
	}

	private void sidebar(GuiGraphicsExtractor g, float mx, float my) {
		round(g, 0, 0, 100, H, 12, SIDE);
		g.fill(88, 0, 100, H, fade(SIDE));
		var categories = Module.Category.values();
		int[] ys = new int[categories.length];
		int y = 10;
		String section = "";
		for (int i = 0; i < categories.length; i++) {
			if (!categories[i].section.equals(section)) {
				section = categories[i].section;
				if (i > 0) y += 6;
				text(g, section, 14, y, 0xFF565D74, true);
				y += 13;
			}
			ys[i] = y;
			y += 22;
		}

		selY = selY < 0 ? ys[current.ordinal()] : approach(selY, ys[current.ordinal()], 16, dt);
		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(0, selY);
		round(g, 8, 0, 84, 20, 7, withAlpha(accent, 0.16f));
		round(g, 10, 5, 2, 10, 1, accent);
		pose.popMatrix();

		for (int i = 0; i < categories.length; i++) {
			var c = categories[i];
			boolean active = c == current;
			c.glow = approach(c.glow, active ? 1 : inside(mx, my, 8, ys[i], 84, 20) ? 0.6f : 0, 14, dt);
			int color = mix(MUTED, TEXT, c.glow);
			icon(g, c.icon, 17, ys[i] + 5, 10, active ? accent : color);
			text(g, c.title, 32, ys[i] + 6, color, false);
			hits.add(new Hit(8, ys[i], 84, 20, button -> {
				current = c;
				setQuery("");
			}));
		}
	}

	private void searchBox(GuiGraphicsExtractor g) {
		focus = approach(focus, searching ? 1 : 0, 14, dt);
		round(g, 105, 9, 142, 22, 8, mix(CARD, accent, focus));
		round(g, 106, 10, 140, 20, 7, CARD);
		icon(g, "search", 112, 15, 10, mix(MUTED, accent, focus));
		String typed = fit(query, 108, false);
		text(g, query.isEmpty() && !searching ? "Поиск…" : typed, 127, 16, query.isEmpty() ? MUTED : TEXT, false);
		if (searching && System.currentTimeMillis() / 500 % 2 == 0) {
			int caret = 128 + width(typed, false);
			g.fill(caret, 15, caret + 1, 25, fade(accent));
		}
		hits.add(new Hit(105, 9, 142, 22, button -> setSearching(true)));
	}

	private void content(GuiGraphicsExtractor g, float mx, float my) {
		String q = query.toLowerCase(Locale.ROOT);
		var list = Module.ALL.stream().filter(m -> q.isEmpty() ? m.category == current
				: (m.name + " " + m.desc).toLowerCase(Locale.ROOT).contains(q)).toList();
		if (list.isEmpty()) {
			String empty = !q.isEmpty() ? "Ничего не найдено. Попробуйте другое название."
					: current == Module.Category.CONFIGS ? "Настройки сохраняются при закрытии меню." : "Список друзей пока пуст.";
			text(g, empty, 108, 44, MUTED, true);
			maxScroll = scrollTarget = 0;
			return;
		}
		scroll = approach(scroll, scrollTarget, 14, dt);
		boolean inView = inside(mx, my, 106, TOP, 326, BOTTOM - TOP);
		g.enableScissor(106, TOP, W, BOTTOM);
		float[] heights = new float[2];
		float base = alpha;
		for (int i = 0; i < list.size(); i++) {
			var m = list.get(i);
			int column = i % 2;
			m.open = approach(m.open, m.expanded ? 1 : 0, 14, dt);
			float h = 28 + m.open * (m.settings.size() * 16 + 4);
			float e = easeOutCubic(Math.clamp(enter * 1.6f - i * 0.08f, 0f, 1f)); // карточки влетают по очереди
			float x = 106 + column * (COL + 8) + (1 - e) * 24, y = 40 + heights[column] - scroll;
			heights[column] += h + 6;
			if (y > BOTTOM || y + h < TOP) continue;
			alpha = base * e;
			card(g, m, x, y, Math.round(h), inView && inside(mx, my, x, y, COL, 28));
		}
		alpha = base;
		g.disableScissor();
		maxScroll = Math.max(0, Math.max(heights[0], heights[1]) - 6 - (BOTTOM - 40));
		scrollTarget = Math.min(scrollTarget, maxScroll);
	}

	private void card(GuiGraphicsExtractor g, Module m, float x, float y, int h, boolean hovered) {
		m.hover = approach(m.hover, hovered ? 1 : 0, 14, dt);
		m.on = approach(m.on, m.enabled ? 1 : 0, 12, dt);
		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(x, y);
		round(g, 0, 0, COL, h, 8, mix(CARD, HOVER, m.hover));
		if (m.on > 0.01f) round(g, 0, 8, 2, 12, 1, withAlpha(accent, m.on));
		text(g, m.name, 9, 5, mix(TEXT, accent, m.on), false);
		text(g, fit(m.desc, COL - 48, true), 9, 17, MUTED, true);
		toggle(g, COL - 26, 9, m.on);
		if (!m.settings.isEmpty()) {
			for (int d = 0; d < 3; d++) g.fill(COL - 40 + d * 4, 13, COL - 38 + d * 4, 15, fade(MUTED));
		}
		clickable(x, y, COL, 28, button -> {
			if (button == InputConstants.MOUSE_BUTTON_LEFT) m.enabled = !m.enabled;
			if (button == InputConstants.MOUSE_BUTTON_RIGHT && !m.settings.isEmpty()) m.expanded = !m.expanded;
		});
		if (m.open > 0.01f) {
			float base = alpha;
			alpha = base * m.open;
			g.enableScissor(0, 28, COL, h);
			int row = 30;
			for (var s : m.settings) {
				setting(g, s, row);
				if (row + 16 <= h) clickable(x, y + row, COL, 16, button -> press(s, button, x + 96));
				row += 16;
			}
			g.disableScissor();
			alpha = base;
		}
		pose.popMatrix();
	}

	private void setting(GuiGraphicsExtractor g, Module.Setting s, int row) {
		text(g, s.name, 9, row + 3, MUTED, true);
		s.anim = approach(s.anim, s.fraction(), 18, dt);
		switch (s.type) {
			case BOOL -> toggle(g, COL - 26, row + 2, s.anim);
			case MODE -> {
				String mode = s.modes[(int) s.value];
				text(g, mode, COL - 8 - width(mode, true), row + 3, accent, true);
			}
			case SLIDER -> {
				String value = String.format(Locale.ROOT, "%.2f", s.value);
				text(g, value, 90 - width(value, true), row + 3, TEXT, true);
				int filled = Math.round(55 * s.anim);
				round(g, 96, row + 6, 55, 3, 1, OFF);
				if (filled > 0) round(g, 96, row + 6, filled, 3, 1, accent);
				round(g, 93 + filled, row + 4, 7, 7, 3, WHITE);
			}
		}
	}

	private void toggle(GuiGraphicsExtractor g, int x, int y, float t) {
		round(g, x, y, 18, 10, 5, mix(OFF, accent, t));
		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(x + 2 + 8 * t, y + 2);
		round(g, 0, 0, 6, 6, 3, WHITE);
		pose.popMatrix();
	}

	private void snow(GuiGraphicsExtractor g, float vw, float vh, float raw) {
		var pose = g.pose();
		for (float[] f : flakes) {
			f[1] = (f[1] + raw * (0.02f + 0.05f * f[2])) % 1;
			pose.pushMatrix();
			pose.translate(f[0] * vw + (float) Math.sin(f[1] * 12 + f[2] * 6) * 8, f[1] * vh);
			int d = 2 + (int) (f[2] * 3);
			round(g, 0, 0, d, d, d / 2, withAlpha(WHITE, 0.2f + 0.5f * f[2]));
			pose.popMatrix();
		}
	}

	private void press(Module.Setting s, int button, float sliderX) {
		switch (s.type) {
			case BOOL -> s.set(1 - s.value);
			case MODE -> {
				int step = button == InputConstants.MOUSE_BUTTON_RIGHT ? -1 : 1;
				s.set(Math.floorMod((int) s.value + step, s.modes.length));
			}
			case SLIDER -> {
				dragging = s;
				dragX = sliderX;
				slide(lastX);
			}
		}
	}

	private void slide(float mouse) {
		dragging.set(dragging.min + (dragging.max - dragging.min) * Math.clamp((mouse - dragX) / 55f, 0f, 1f));
	}

	private void clickable(float x, float y, float w, float h, IntConsumer action) {
		float top = Math.max(y, TOP), bottom = Math.min(y + h, BOTTOM);
		if (bottom > top) hits.add(new Hit(x, top, w, bottom - top, action));
	}

	private static boolean inside(float mx, float my, float x, float y, float w, float h) {
		return mx >= x && my >= y && mx < x + w && my < y + h;
	}

	private void setQuery(String value) {
		query = value;
		scroll = scrollTarget = enter = 0;
	}

	private void setSearching(boolean value) {
		if (searching == value) return;
		searching = value;
		minecraft.onTextInputFocusChange(this, value); // без этого SDL в 26.3 не шлёт символы
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (closing) return true;
		lastX = (float) event.x() / k - px;
		float y = (float) event.y() / k - py;
		setSearching(false);
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit hit = hits.get(i);
			if (inside(lastX, y, hit.x, hit.y, hit.w, hit.h)) {
				hit.action.accept(event.button());
				break;
			}
		}
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragging != null) slide((float) event.x() / k - px);
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragging = null;
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		scrollTarget = Math.clamp(scrollTarget - (float) scrollY * 28, 0f, maxScroll);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (searching) {
			if (event.key() == InputConstants.KEY_BACKSPACE && !query.isEmpty()) {
				setQuery(query.substring(0, query.offsetByCodePoints(query.length(), -1)));
			}
			if (event.key() == InputConstants.KEY_ESCAPE) setSearching(false);
		} else if (event.key() == InputConstants.KEY_ESCAPE || IneyClient.open.matches(event)) {
			onClose();
		}
		return true;
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (searching && query.length() < 24) setQuery(query + event.codepointAsString());
		return true;
	}

	@Override
	public void onClose() {
		setSearching(false);
		dragging = null;
		closing = true; // экран закроется после анимации
	}

	@Override
	public void removed() {
		setSearching(false);
		Module.save();
	}

	@Override
	public boolean shouldCloseOnEsc() { return false; }

	@Override
	public boolean isPauseScreen() { return false; }
}
