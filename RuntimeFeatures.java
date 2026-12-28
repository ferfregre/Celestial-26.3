package dev.iney;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

/**
 * Runtime implementations for modules that can be safely implemented using
 * stable Fabric client lifecycle hooks. Keep UI registration separate from
 * actual behaviour so an enabled module always has a real effect.
 */
final class RuntimeFeatures {
	private RuntimeFeatures() { }

	static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(RuntimeFeatures::tick);
	}

	private static void tick(Minecraft client) {
		if (client.player == null || client.level == null) return;

		// AutoSprint: sprint while the player intentionally moves forward,
		// provided vanilla's hunger/sneak/use-item rules allow sprinting.
		boolean shouldSprint = Module.enabled("AutoSprint")
				&& client.player.input != null
				&& client.player.input.hasForwardImpulse()
				&& !client.player.isShiftKeyDown()
				&& !client.player.isPassenger()
				&& client.player.getFoodData().getFoodLevel() > 6
				&& !client.player.isUsingItem();
		client.player.setSprinting(shouldSprint);
	}
}
