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

		// Keep a totem in the offhand whenever AutoTotem is enabled.
		if (Module.enabled("AutoTotem") && client.gameMode != null) {
			var inventory = client.player.getInventory();
			boolean hasTotem = inventory.offhand.getItem() == net.minecraft.world.item.Items.TOTEM_OF_UNDYING;
			if (!hasTotem) {
				for (int slot = 0; slot < 9; slot++) {
					if (inventory.getItem(slot).getItem() == net.minecraft.world.item.Items.TOTEM_OF_UNDYING) {
						client.gameMode.handleInventoryMouseClick(client.player.inventoryMenu.containerId, 45, slot, net.minecraft.world.inventory.ClickType.SWAP, client.player);
						break;
					}
				}
			}
		}

		// AutoGApple consumes a golden apple when health is low and one is
		// available in the hotbar. It never opens or rearranges the inventory.
		if (Module.enabled("AutoGApple") && client.gameMode != null
				&& client.player.getHealth() <= 15.0F && !client.player.getFoodData().needsFood()
				&& !client.player.isUsingItem()) {
			int appleSlot = -1;
			for (int slot = 0; slot < 9; slot++) {
				var stack = client.player.getInventory().getItem(slot);
				if (stack.is(net.minecraft.world.item.Items.ENCHANTED_GOLDEN_APPLE)
						|| stack.is(net.minecraft.world.item.Items.GOLDEN_APPLE)) { appleSlot = slot; break; }
			}
			if (appleSlot >= 0) {
				int previousSlot = client.player.getInventory().getSelectedSlot();
				client.player.getInventory().setSelectedSlot(appleSlot);
				client.gameMode.useItem(client.player, net.minecraft.world.InteractionHand.MAIN_HAND);
				client.player.getInventory().setSelectedSlot(previousSlot);
			}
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
