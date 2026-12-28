package dev.iney;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

/**
 * Native Celestial implementations for imported modules.
 * Only modules with a real handler should be advertised as functional.
 */
final class RuntimeFeatures {
	private static Double previousGamma;
	private static boolean fullBrightWasEnabled;

	private RuntimeFeatures() { }

	static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(RuntimeFeatures::tick);
	}

	private static void tick(Minecraft client) {
		// FullBright: use vanilla's gamma option and restore the user's value
		// when the module is disabled. This is client-side only.
		boolean fullBright = Module.enabled("FullBright");
		if (fullBright) {
			if (!fullBrightWasEnabled) {
				previousGamma = client.options.gamma().get();
				fullBrightWasEnabled = true;
			}
			client.options.gamma().set(1.0);
		} else if (fullBrightWasEnabled) {
			if (previousGamma != null) client.options.gamma().set(previousGamma);
			previousGamma = null;
			fullBrightWasEnabled = false;
		}

		if (client.player == null || client.level == null) return;

		// AutoSprint: only take control while enabled; never cancel vanilla
		// sprinting after the module is switched off.
		if (Module.enabled("AutoSprint")) {
			boolean shouldSprint = client.player.input != null
					&& client.player.input.hasForwardImpulse()
					&& !client.player.isShiftKeyDown()
					&& !client.player.isPassenger()
					&& client.player.getFoodData().getFoodLevel() > 6
					&& !client.player.isUsingItem();
			client.player.setSprinting(shouldSprint);
		}
	}
}
