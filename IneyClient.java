package dev.iney;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;

public class IneyClient implements ClientModInitializer {
	static KeyMapping open;

	@Override
	public void onInitializeClient() {
		Module.load();
		RuntimeFeatures.register();
		var category = KeyMapping.Category.register(Draw.id("main"));
		open = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.iney.clickgui",
				InputConstants.Type.KEYBOARD, InputConstants.KEY_RSHIFT, category));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (open.consumeClick()) {
				if (client.gui.screen() == null) client.gui.setScreen(new ClickGui());
			}
		});
	}
}
