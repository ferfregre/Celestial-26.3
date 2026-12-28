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
	private static boolean autoGAppleWasHoldingUse;
	private static long autoGAppleNextUse;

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

		// AutoGApple follows Midle's offhand-based behavior: it does not
		// steal the hotbar selection or consume an apple while food is low.
		boolean autoGApple = Module.enabled("AutoGApple")
				&& client.player.getHealth() + client.player.getAbsorptionAmount() <= 15.0F
				&& (client.player.getOffhandItem().is(net.minecraft.world.item.Items.GOLDEN_APPLE)
					|| client.player.getOffhandItem().is(net.minecraft.world.item.Items.ENCHANTED_GOLDEN_APPLE));
		if (autoGApple && !client.player.isUsingItem() && System.currentTimeMillis() >= autoGAppleNextUse) {
			client.options.keyUse.setDown(true);
			autoGAppleWasHoldingUse = true;
			autoGAppleNextUse = System.currentTimeMillis() + 250L;
		} else if (!autoGApple && autoGAppleWasHoldingUse) {
			client.options.keyUse.setDown(false);
			autoGAppleWasHoldingUse = false;
		}

		// TriggerBot attacks only the living entity currently under the crosshair.
		if (Module.enabled("TriggerBot") && client.gameMode != null
				&& client.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit) {
			net.minecraft.world.entity.Entity entity = hit.getEntity();
			if (entity instanceof net.minecraft.world.entity.LivingEntity target
					&& target.isAlive() && target != client.player
					&& client.player.distanceTo(target) <= 4.5F
					&& client.player.hasLineOfSight(target)
					&& client.player.getAttackStrengthScale(0.5F) >= 1.0F) {
				client.gameMode.attack(client.player, target);
			}
		}

		// KillAura selects the nearest visible living target in melee range.
		// The vanilla attack cooldown and game-mode interaction are respected.
		if (Module.enabled("KillAura") && client.gameMode != null
				&& client.player.getAttackStrengthScale(0.5F) >= 1.0F) {
			net.minecraft.world.entity.LivingEntity target = client.level.getEntitiesOfClass(
					net.minecraft.world.entity.LivingEntity.class,
					client.player.getBoundingBox().inflate(4.0D),
					entity -> entity != client.player && entity.isAlive()
							&& !entity.isSpectator() && client.player.hasLineOfSight(entity))
					.stream()
					.min(java.util.Comparator.comparingDouble(client.player::distanceTo))
					.orElse(null);
			if (target != null && client.player.distanceTo(target) <= 4.0F) {
				client.gameMode.attack(client.player, target);
			}
		}
	}
}
