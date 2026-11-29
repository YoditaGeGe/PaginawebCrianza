package dev.crianza;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public final class CrianzaClient implements ClientModInitializer {
    public static KeyMapping exportKey;
    public static KeyMapping socialKey;

    @Override
    public void onInitializeClient() {
        exportKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.crianza.export_box",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_K,
            "key.categories.crianza"
        ));
        socialKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.crianza.social",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_J,
            "key.categories.crianza"
        ));

        NetworkWorlds.register();
        FriendLookup.register();
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> keep(message.getString(), overlay));
        ClientReceiveMessageEvents.ALLOW_CHAT.register((message, signed, sender, params, time) -> keep(message.getString(), false));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (exportKey.consumeClick()) {
                boolean allBoxes = client.player != null && client.player.isShiftKeyDown();
                CrianzaExporter.exportOpenPc(allBoxes);
            }
            while (socialKey.consumeClick()) {
                if (client.screen instanceof SocialScreen) client.setScreen(null);
                else if (client.screen == null) client.setScreen(new SocialScreen());
            }
            NetworkWorlds.tick(client);
            FriendLookup.tick(client);
            GroupMail.tick(client);
        });
    }

    private static boolean keep(String text, boolean overlay) {
        if (overlay) return true;
        if (GroupMail.marked(text)) {
            ChatLog.add(text);
            return false;
        }
        ChatLog.add(text);
        return true;
    }
}
