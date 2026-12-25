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
            InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), "key.categories.succsclaims"); // the inventory button opens it too

    private ClientSetup() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> e.register(OPEN_TEAM_SCREEN));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> onTick());
        // Team button in the inventory's top-left corner: a banner in the team's color
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.ScreenEvent.Init.Post.class,
                e -> InventoryButton.add(e, ClientSetup::teamBanner, Component.literal("Team"), ClientSetup::tryOpenTeamScreen));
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

    /** Opens the team screen, or says the server doesn't have the mod. */
    public static void tryOpenTeamScreen() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (ClientClaims.team() == null) {
            mc.player.displayClientMessage(Component.literal("This server doesn't have Succs Claims.").withStyle(ChatFormatting.RED), true);
        } else {
            openTeamScreen();
        }
    }

    /** A banner in the dye color closest to the player's team color. */
    private static net.minecraft.world.item.ItemStack teamBanner() {
        var team = ClientClaims.team();
        int rgb = team == null ? 0xFFFFFF : team.color() & 0xFFFFFF;
        net.minecraft.world.item.DyeColor best = net.minecraft.world.item.DyeColor.WHITE;
        long bestDist = Long.MAX_VALUE;
        for (var dye : net.minecraft.world.item.DyeColor.values()) {
            int d = dye.getTextureDiffuseColor() & 0xFFFFFF;
            long dr = ((d >> 16) & 255) - ((rgb >> 16) & 255), dg = ((d >> 8) & 255) - ((rgb >> 8) & 255), db = (d & 255) - (rgb & 255);
            long dist = dr * dr + dg * dg + db * db;
            if (dist < bestDist) {
                bestDist = dist;
                best = dye;
            }
        }
        return new net.minecraft.world.item.ItemStack(net.minecraft.world.level.block.BannerBlock.byColor(best));
    }

    public static void openTeamScreen() {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(new TeamScreen(mc.screen));
    }
}
