package dev.animstudio;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public class AnimStudio implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyMapping open = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.animstudio.open", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, KeyMapping.Category.MISC));
        KeyMapping play = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.animstudio.play", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, KeyMapping.Category.MISC));
        Scene.load();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (play.consumeClick()) Scene.togglePlay();
            while (open.consumeClick()) client.gui.setScreen(new EditorScreen(client.crosshairPickEntity));
        });
    }
}
