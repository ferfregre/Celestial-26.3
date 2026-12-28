package dev.iney;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

public final class Module {
	enum Category {
		COMBAT("Combat", "Combat", "bolt"), ESP("ESP", "3D Render", "eye"), RENDER("Render", "3D Render", "eye"), INTERFACE("Interface", "2D Render", "monitor"), CLICKGUI("Click GUI", "2D Render", "bolt"),
		PLAYER("Player", "3D Render", "person"), WORLD("World", "3D Render", "eye"),
		UTILS("Utils", "Other", "dots"), CONFIGS("Configs", "Other", "grid"),
		FRIENDS("Friends", "Other", "people"), THEMES("Themes", "Other", "brush");

		final String title, section, icon;
		float glow;

		Category(String title, String section, String icon) {
			this.title = title;
			this.section = section;
			this.icon = icon;
		}
	}

	static final class Setting {
		enum Type { BOOL, SLIDER, MODE }

		final String name;
		final Type type;
		final double min, max;
		final String[] modes;
		double value;
		float anim;

		private Setting(String name, Type type, double value, double min, double max, String... modes) {
			this.name = name;
			this.type = type;
			this.value = value;
			this.min = min;
			this.max = max;
			this.modes = modes;
		}

		static Setting bool(String n, boolean v) { return new Setting(n, Type.BOOL, v ? 1 : 0, 0, 1); }
		static Setting slider(String n, double v, double min, double max) { return new Setting(n, Type.SLIDER, v, min, max); }
		static Setting mode(String n, String... m) { return new Setting(n, Type.MODE, 0, 0, m.length - 1, m); }

		void set(double v) { value = Math.clamp(v, min, max); }
		float fraction() { return (float) ((value - min) / Math.max(max - min, 1e-6)); }
	}

	static final Setting SPEED = Setting.slider("Скорость", 1, 0.5, 2);
	static final Setting SNOW = Setting.bool("Снег", true);
	static final Setting DIM = Setting.slider("Затемнение", 0.45, 0, 0.8);
	static final Setting COLOR = Setting.mode("Цвет", "Лёд", "Сакура", "Мята", "Янтарь");
	private static final int[] ACCENTS = {0xFF7FA8FF, 0xFFFF8FC0, 0xFF5EE0B0, 0xFFFFBC5C};

	static int accent() { return ACCENTS[(int) COLOR.value]; }

	static Module find(String name) {
		return ALL.stream().filter(module -> module.name.equalsIgnoreCase(name)).findFirst().orElse(null);
	}

	static boolean enabled(String name) {
		Module module = find(name);
		return module != null && module.enabled;
	}

	final String name, desc;
	final Category category;
	final List<Setting> settings;
	boolean enabled, expanded;
	float hover, on, open;

	private Module(Category category, String name, String desc, Setting... settings) {
		this.category = category;
		this.name = name;
		this.desc = desc;
		this.settings = List.of(settings);
	}

	private static Module m(Category c, String n, String d, Setting... s) { return new Module(c, n, d, s); }

	static final List<Module> ALL = List.of(
			// Imported combat module catalogue. Behaviour is ported separately; these entries
			// make the source modules discoverable without pretending the foreign framework runs here.
			m(Category.COMBAT, "AimAssist", "Перенесён из Midle; логика требует адаптации"),
			m(Category.COMBAT, "AimBot", "Перенесён из Midle; логика требует адаптации"),
			m(Category.COMBAT, "AnchorAura", "Перенесён из Midle; логика требует адаптации"),
			m(Category.COMBAT, "AntiBot", "Перенесён из Midle; логика требует адаптации"),
			m(Category.COMBAT, "AntiCrystal", "Перенесён из Midle; логика требует адаптации"),
			m(Category.COMBAT, "AttackAura", "Перенесён из Midle; логика требует адаптации"),
			m(Category.COMBAT, "AutoCart", "Перенесён из Midle; логика требует адаптации"),
			m(Category.COMBAT, "AutoCrystal", "Перенесён из Midle; логика требует адаптации"),
			m(Category.COMBAT, "AutoEC", "Перенесён из Midle; логика требует адаптации"),
			m(Category.COMBAT, "AutoExplosion", "Перенесён из Midle; логика требует адаптации"),
			m(Category.COMBAT, "AutoExtinguish", "Перенесён из Midle; логика требует адаптации"),
			m(Category.COMBAT, "AutoGApple", "Автоеда золотым яблоком из второй руки",
				Setting.slider("Здоровье", 15, 1, 36),
				Setting.slider("Задержка", 0, 0, 2000),
				Setting.bool("Учитывать поглощение", false)),
			m(Category.COMBAT, "AutoMace", "Перенесён из Midle; логика требует адаптации"),
			m(Category.COMBAT, "AutoPotion", "Перенесён из Midle; логика требует адаптации"),
			m(Category.COMBAT, "AutoSwap", "Перенесён из Midle; логика требует адаптации"),
			m(Category.COMBAT, "AutoTotem", "Перенесён из Midle; логика требует адаптации"),
			m(Category.COMBAT, "AutoTrap", "Перенесён из Midle; логика требует адаптации"),
			m(Category.COMBAT, "AutoWeapon", "Перенесён из Midle; логика требует адаптации"),
			m(Category.COMBAT, "AutoWebTrap", "Перенесён из Midle; логика требует адаптации"),
			m(Category.COMBAT, "BackTrack", "Перенесён из Midle; логика требует адаптации"),
			m(Category.COMBAT, "Blocker", "Перенесён из Midle; логика требует адаптации"),
			m(Category.COMBAT, "CpvpHelper", "Перенесён из Midle; логика требует адаптации"),
			m(Category.COMBAT, "Criticals", "Перенесён из Midle; логика требует адаптации"),
			m(Category.COMBAT, "CrystalOptimizer", "Перенесён из Midle; логика требует адаптации"),
			m(Category.COMBAT, "Hitbox", "Перенесён из Midle; логика требует адаптации"),
			m(Category.COMBAT, "KillAura", "Полный перенос основной логики KillAura из Midle",
				Setting.mode("Наведение", "Плавное", "Мгновенное"),
				Setting.slider("Дистанция атаки", 3, 1, 6),
				Setting.slider("Дополнительный радиус поиска", 0, 0, 10),
				Setting.slider("Скорость наведения", 90, 5, 180),
				Setting.slider("Угол поиска", 360, 10, 360),
				Setting.mode("Приоритет цели", "Дистанция", "Здоровье", "Броня", "Наводка", "Элитры"),
				Setting.bool("Игроки", true), Setting.bool("Голые", true),
				Setting.bool("Невидимые", true), Setting.bool("Тиммейты", false),
				Setting.bool("Мобы", false), Setting.bool("Животные", false),
				Setting.bool("Жители", false), Setting.bool("Удерживать цель", true),
				Setting.bool("Через стены", false), Setting.bool("Проверка наведения", true),
				Setting.bool("Только криты", false), Setting.bool("Умные криты", true),
				Setting.bool("Не бить при использовании предмета", true),
				Setting.bool("Только с оружием", false), Setting.bool("Отпускать щит перед ударом", true),
				Setting.bool("Сброс спринта", true), Setting.bool("Выключать после смерти", true),
				Setting.slider("Задержка после перезарядки, мс", 0, 0, 500),
				Setting.bool("Разброс задержки", false)),
			m(Category.COMBAT, "killMEGADUPER", "Расширенная KillAura с реакцией, фильтрами, ротациями и щит-брейкером",
				Setting.slider("Скорость наведения", 1.0, 0.1, 3.0),
				Setting.mode("Режим ротации", "Human", "Fast", "Smooth", "Legit", "Matrix", "Vulcan", "Grim", "Spartan", "NCP", "Off"),
				Setting.bool("GCD выравнивание", true), Setting.slider("Чувствительность", 1.0, 0.1, 1.0),
				Setting.slider("Jitter", 0.08, 0, 0.3), Setting.bool("Anti-pattern", true),
				Setting.mode("Тип целей", "Players", "All", "Mobs"),
				Setting.mode("Броня цели", "All", "Armored", "Naked"),
				Setting.mode("Точка наведения", "Eyes", "Body", "Legs"),
				Setting.bool("Проверка видимости", true), Setting.bool("Игнорировать невидимых", true),
				Setting.bool("Игнорировать креатив", true), Setting.bool("Игнорировать спектаторов", true),
				Setting.bool("Игнорировать ботов", true), Setting.bool("Игнорировать именных", true),
				Setting.bool("Игнорировать тиммейтов", true),
				Setting.slider("Минимум HP", 0, 0, 20), Setting.slider("Максимум HP", 20, 0, 20),
				Setting.slider("FOV", 180, 10, 180),
				Setting.mode("Сортировка", "Distance", "Health", "FOV", "Threat", "Armor", "All"),
				Setting.slider("Реакция от, мс", 120, 0, 1000), Setting.slider("Реакция до, мс", 250, 0, 1000),
				Setting.slider("Смена цели от, мс", 0, 0, 1000), Setting.slider("Смена цели до, мс", 500, 0, 1000),
				Setting.slider("Задержка атаки от, мс", 100, 0, 1000), Setting.slider("Задержка атаки до, мс", 150, 0, 1000),
				Setting.slider("Случайная задержка от, мс", 20, 0, 500), Setting.slider("Случайная задержка до, мс", 40, 0, 500),
				Setting.slider("Шанс промаха", 0.04, 0, 0.2),
				Setting.bool("Только криты", false), Setting.bool("Криты в воде", false),
				Setting.bool("Отложенный крит", false), Setting.bool("Щит-брейкер", true),
				Setting.bool("Держать топор", true),
				Setting.slider("Дистанция атаки", 3, 1, 6),
				Setting.slider("Дополнительный радиус поиска", 0, 0, 10),
				Setting.slider("Скорость наведения (град/с)", 90, 5, 180),
				Setting.slider("Угол поиска", 360, 10, 360),
				Setting.mode("Приоритет цели", "Дистанция", "Здоровье", "Броня", "Наводка", "Элитры"),
				Setting.bool("Игроки", true), Setting.bool("Голые", true), Setting.bool("Невидимые", false),
				Setting.bool("Тиммейты", false), Setting.bool("Мобы", false), Setting.bool("Животные", false),
				Setting.bool("Жители", false), Setting.bool("Удерживать цель", true),
				Setting.bool("Через стены", false), Setting.bool("Проверка наведения", true),
				Setting.bool("Не бить при использовании предмета", true), Setting.bool("Только с оружием", false),
				Setting.bool("Отпускать щит перед ударом", true), Setting.bool("Сброс спринта", true),
				Setting.bool("Выключать после смерти", true),
				Setting.slider("Задержка после перезарядки, мс", 0, 0, 500),
				Setting.bool("Разброс задержки", false)),
			m(Category.COMBAT, "ShieldBreaker", "Перенесён из Midle; логика требует адаптации"),
			m(Category.COMBAT, "TriggerBot", "Атака сущности под прицелом", Setting.slider("Дистанция", 4.5, 1, 6)),
			m(Category.COMBAT, "VelocityControl", "Перенесён из Midle; логика требует адаптации"),
			m(Category.ESP, "AncientESP", "Импортирован из Midle; требуется адаптация"),
			m(Category.ESP, "BoxEsp", "Импортирован из Midle; требуется адаптация"),
			m(Category.ESP, "Esp", "Импортирован из Midle; требуется адаптация"),
			m(Category.ESP, "HoleEsp", "Импортирован из Midle; требуется адаптация"),
			m(Category.ESP, "WardenESP", "Импортирован из Midle; требуется адаптация"),
			m(Category.ESP, "TrapIndicator", "Импортирован из Midle; требуется адаптация"),
			m(Category.ESP, "Arrows", "Импортирован из Midle; требуется адаптация"),
			m(Category.ESP, "Prediction", "Импортирован из Midle; требуется адаптация"),
			m(Category.ESP, "TNTTimer", "Импортирован из Midle; требуется адаптация"),
			m(Category.ESP, "TransparentPlayers", "Импортирован из Midle; требуется адаптация"),
			m(Category.ESP, "SeeInvisibles", "Импортирован из Midle; требуется адаптация"),
			m(Category.RENDER, "Animations", "Импортирован из Midle; требуется адаптация"),
			m(Category.RENDER, "AspectRatio", "Импортирован из Midle; требуется адаптация"),
			m(Category.RENDER, "AuctionHelper", "Импортирован из Midle; требуется адаптация"),
			m(Category.RENDER, "CameraTweaks", "Импортирован из Midle; требуется адаптация"),
			m(Category.RENDER, "ChinaHat", "Импортирован из Midle; требуется адаптация"),
			m(Category.RENDER, "Cosmetics", "Импортирован из Midle; требуется адаптация"),
			m(Category.RENDER, "Crosshair", "Импортирован из Midle; требуется адаптация"),
			m(Category.RENDER, "CustomCrystal", "Импортирован из Midle; требуется адаптация"),
			m(Category.RENDER, "FreeLook", "Импортирован из Midle; требуется адаптация"),
			m(Category.RENDER, "FullBright", "Импортирован из Midle; требуется адаптация"),
			m(Category.RENDER, "HitColor", "Импортирован из Midle; требуется адаптация"),
			m(Category.RENDER, "HitMarker", "Импортирован из Midle; требуется адаптация"),
			m(Category.RENDER, "ItemPhysics", "Импортирован из Midle; требуется адаптация"),
			m(Category.RENDER, "JumpCircle", "Импортирован из Midle; требуется адаптация"),
			m(Category.RENDER, "MotionBlur", "Импортирован из Midle; требуется адаптация"),
			m(Category.RENDER, "Particles", "Импортирован из Midle; требуется адаптация"),
			m(Category.RENDER, "Previews", "Импортирован из Midle; требуется адаптация"),
			m(Category.RENDER, "Removals", "Настройки отключения визуальных эффектов",
					Setting.bool("Огонь", true), Setting.bool("Туман", false),
					Setting.bool("Лава", false), Setting.bool("Вода", false),
					Setting.bool("Тряска камеры", true), Setting.bool("Полоса босса", false),
					Setting.bool("Свечение игроков", true), Setting.bool("Блеск зачарований", false),
					Setting.bool("Негативные эффекты", true), Setting.bool("Чёрные сердца", true),
					Setting.bool("Таблица счёта", false), Setting.bool("Анимация тотема", false),
					Setting.bool("Анимация руки", true), Setting.bool("Частицы блоков", false),
					Setting.bool("Частицы удара булавой", false), Setting.bool("Частицы взрыва", false),
					Setting.bool("Растительность", false), Setting.bool("Скалк", false),
					Setting.bool("Скалк-сенсоры", false), Setting.bool("Частицы скалка", false),
					Setting.bool("Покачивание при еде", false), Setting.bool("Отключение звуков", false),
					Setting.bool("Скрывать сущности", false),
					Setting.bool("Скрывать предметы", true), Setting.bool("Скрывать игроков", false),
					Setting.mode("Условие скрытия", "Всегда", "Ближе", "Дальше", "За стеной"),
					Setting.slider("Дистанция скрытия", 16, 1, 128)),
			m(Category.RENDER, "Ambience", "Импортирован из Midle; требуется адаптация"),
			m(Category.RENDER, "HandGlow", "Импортирован из Midle; требуется адаптация"),
			m(Category.RENDER, "HandOffset", "Импортирован из Midle; требуется адаптация"),
			m(Category.PLAYER, "Socials", "Показывает игроков с Iney"),
			m(Category.PLAYER, "SelfNametag", "Ваш ник в третьем лице"),
			m(Category.PLAYER, "Hat", "Шляпа над головой игрока",
					Setting.mode("Режим", "Конус", "Нимб"), Setting.bool("На друзьях", false),
					Setting.slider("Размер", 1, 0.5, 2), Setting.slider("Высота", 0.3, 0, 1),
					Setting.slider("Прозрачность", 0.8, 0, 1)),
			m(Category.PLAYER, "NoRender", "Скрывает оверлеи экрана",
					Setting.bool("Огонь", true), Setting.bool("Тыква", true)),
			m(Category.PLAYER, "AppleSkin", "Показывает насыщение и истощение"),
			m(Category.PLAYER, "ViewModel", "Положение рук и предметов",
					Setting.slider("X", 0, -1, 1), Setting.slider("Y", 0, -1, 1), Setting.slider("Z", 0, -1, 1)),
			m(Category.PLAYER, "SwingAnimations", "Меняет анимацию взмаха руки",
					Setting.mode("Режим", "Плавный", "Круговой"), Setting.slider("Темп", 1, 0.3, 2)),
			m(Category.PLAYER, "ShaderHands", "Эффекты для рук и предметов"),
			m(Category.PLAYER, "AspectRatio", "Растягивает экран", Setting.slider("Ширина", 1.78, 1, 2.4)),
			m(Category.PLAYER, "HoldMyItems", "Анимации предметов и рук"),
			m(Category.INTERFACE, "Watermark", "Ник и FPS в углу экрана"),
			m(Category.INTERFACE, "Coordinates", "Координаты и скорость"),
			m(Category.INTERFACE, "Keybinds", "Список назначенных клавиш"),
			m(Category.INTERFACE, "MediaPlayer", "Виджет текущего трека"),
			m(Category.CLICKGUI, "Меню", "Вид и анимации меню", SPEED, SNOW, DIM),
			m(Category.WORLD, "TimeChanger", "Своё время суток", Setting.slider("Время", 0.5, 0, 1)),
			m(Category.WORLD, "CustomFog", "Цвет и дальность тумана"),
			m(Category.UTILS, "AutoSprint", "Бег без лишней клавиши"),
			m(Category.UTILS, "BetterChat", "Удобный чат"),
			m(Category.THEMES, "Тема", "Акцентный цвет клиента", COLOR));

	static {
		for (Module module : ALL) {
			module.expanded = module.category == Category.CLICKGUI || module.category == Category.THEMES;
		}
	}

	private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("iney.properties"); }

	static void load() {
		var p = new Properties();
		try (var reader = Files.newBufferedReader(file())) {
			p.load(reader);
		} catch (IOException e) {
			return; // первого запуска файла ещё нет
		}
		for (Module module : ALL) {
			module.enabled = Boolean.parseBoolean(p.getProperty(module.name, "false"));
			module.on = module.enabled ? 1 : 0;
			for (Setting s : module.settings) {
				String v = p.getProperty(module.name + "." + s.name);
				if (v == null) continue;
				try { s.set(Double.parseDouble(v)); } catch (NumberFormatException ignored) { }
			}
		}
	}

	static void save() {
		var p = new Properties();
		for (Module module : ALL) {
			p.setProperty(module.name, String.valueOf(module.enabled));
			for (Setting s : module.settings) p.setProperty(module.name + "." + s.name, String.valueOf(s.value));
		}
		try (var writer = Files.newBufferedWriter(file())) {
			p.store(writer, "Iney");
		} catch (IOException e) {
			System.err.println("[Iney] config not saved: " + e);
		}
	}
}
