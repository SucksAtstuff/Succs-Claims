package net.succ.succsclaims.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/** Client-only setup. Only called on the client (see SuccsClaims), so it may use client classes. */
public final class ClientSetup {
    public static final KeyMapping OPEN_TEAM_SCREEN = new KeyMapping("key.succsclaims.team",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.succsclaims");

    private ClientSetup() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> e.register(OPEN_TEAM_SCREEN));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> onTick());
        NeoForge.EVENT_BUS.addListener(ClientChatReceivedEvent.System.class, e -> {
            // Show command replies inside the team screen, where chat is hidden
            if (!e.isOverlay() && Minecraft.getInstance().screen instanceof TeamScreen) TeamScreen.onSystemMessage(e.getMessage());
        });
    }

    private static void onTick() {
        Minecraft mc = Minecraft.getInstance();
        while (OPEN_TEAM_SCREEN.consumeClick()) {
            if (mc.player == null || mc.screen != null) continue;
            if (ClientClaims.team() == null) {
                mc.player.displayClientMessage(Component.literal("This server doesn't have Succs Claims.").withStyle(ChatFormatting.RED), true);
            } else {
                openTeamScreen();
            }
        }
    }

    public static void openTeamScreen() {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(new TeamScreen(mc.screen));
    }
}
