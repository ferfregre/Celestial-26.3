# Iney: ClickGUI для Minecraft 26.3 (Fabric)

Нужны: JDK 25, Fabric Loader 0.20.1+, Fabric API для 26.3.

- Запуск из исходников: `./gradlew runClient` (Windows: `gradlew.bat runClient`)
- Сборка jar: `./gradlew build`, готовый файл лежит в `build/libs/`
- Меню: правый Shift (меняется в настройках управления)

ЛКМ по карточке включает модуль, ПКМ раскрывает настройки. Колесо листает, клик по полю включает поиск.

Где что менять:
- `ClickGui.java`: раскладка и анимации
- `Module.java`: список модулей, настройки, акцентные цвета
- `Draw.java`: скругления, тени, шрифт

Модули пока только пункты меню: их настройки сохраняются, но в игре они ничего не делают.
Реально работают настройки самого меню (скорость, снег, затемнение) и цвет темы.

Шрифт Onest распространяется по лицензии OFL (assets/iney/font/OFL.txt).


## Combat modules import

The project now lists the 29 combat modules found in `Midle-Combat-Modules.zip` under the **Combat** category in ClickGUI. The source archive targets a different client framework and uses Mojang mappings, so its implementation classes are not drop-in compatible with this Fabric 26.3 client. The current entries are catalogue/UI registrations only; enabling them does not yet execute combat behaviour. Each module must be ported to this project's Minecraft 26.3 APIs and lifecycle before it can be considered functional.


## ESP and visual modules import

The `Midle-ESP-Modules.zip` archive contains 32 feature modules that are now listed in the **ESP** and **Render** ClickGUI categories. As with the combat import, these are catalogue registrations only: the original classes depend on the Midle client framework and are not executable in this project without porting their event hooks, rendering pipeline, settings, and Minecraft 26.3 APIs. Enabling these entries does not yet activate ESP or visual effects.
