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
	private static long autoGAppleLastReset;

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

		// AutoGApple ported from the Midle tick handler: health threshold,
		// optional absorption, configurable delay, and offhand-only eating.
		Module appleModule = Module.find("AutoGApple");
		boolean appleEnabled = appleModule != null && appleModule.enabled;
		boolean hasOffhandApple = client.player.getOffhandItem().is(net.minecraft.world.item.Items.GOLDEN_APPLE)
				|| client.player.getOffhandItem().is(net.minecraft.world.item.Items.ENCHANTED_GOLDEN_APPLE);
		double appleHealth = client.player.getHealth();
		if (appleModule != null && appleModule.settings.size() >= 3
				&& appleModule.settings.get(2).value >= 0.5) {
			appleHealth += client.player.getAbsorptionAmount();
		}
		double appleThreshold = appleModule != null && !appleModule.settings.isEmpty()
				? appleModule.settings.get(0).value : 15.0;
		long appleDelay = appleModule != null && appleModule.settings.size() >= 2
				? (long) appleModule.settings.get(1).value : 0L;
		boolean shouldEatApple = appleEnabled && hasOffhandApple && appleHealth <= appleThreshold;
		long now = System.currentTimeMillis();
		if (!shouldEatApple) {
			if (autoGAppleWasHoldingUse) {
				client.options.keyUse.setDown(false);
				autoGAppleWasHoldingUse = false;
				autoGAppleLastReset = now;
			}
		} else if (now - autoGAppleLastReset >= appleDelay) {
			if (!client.player.isUsingItem() && client.gameMode != null) {
				client.gameMode.useItem(client.player, net.minecraft.world.InteractionHand.OFF_HAND);
			}
			client.options.keyUse.setDown(client.player.isUsingItem());
			autoGAppleWasHoldingUse = client.player.isUsingItem();
		}

		// TriggerBot attacks only the living entity currently under the crosshair.
		Module triggerModule = Module.find("TriggerBot");
		double triggerRange = triggerModule != null && !triggerModule.settings.isEmpty()
				? triggerModule.settings.get(0).value : 4.5D;
		if (Module.enabled("TriggerBot") && client.gameMode != null
				&& client.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit) {
			net.minecraft.world.entity.Entity entity = hit.getEntity();
			if (entity instanceof net.minecraft.world.entity.LivingEntity target
					&& target.isAlive() && target != client.player
					&& client.player.distanceTo(target) <= triggerRange
					&& client.player.hasLineOfSight(target)
					&& client.player.getAttackStrengthScale(0.5F) >= 1.0F) {
				client.gameMode.attack(client.player, target);
			}
		}

		// KillAura selects the nearest visible living target in melee range.
		// The vanilla attack cooldown and game-mode interaction are respected.
		Module auraModule = Module.find("KillAura");
		double auraRange = auraModule != null && !auraModule.settings.isEmpty()
				? auraModule.settings.get(0).value : 4.0D;
		if (Module.enabled("KillAura") && client.gameMode != null
				&& client.player.getAttackStrengthScale(0.5F) >= 1.0F) {
			net.minecraft.world.entity.LivingEntity target = client.level.getEntitiesOfClass(
					net.minecraft.world.entity.LivingEntity.class,
					client.player.getBoundingBox().inflate(auraRange),
					entity -> entity != client.player && entity.isAlive()
							&& !entity.isSpectator() && client.player.hasLineOfSight(entity))
					.stream()
					.min(java.util.Comparator.comparingDouble(client.player::distanceTo))
					.orElse(null);
			if (target != null && client.player.distanceTo(target) <= auraRange) {
				client.gameMode.attack(client.player, target);
			}
		}
	}
}
