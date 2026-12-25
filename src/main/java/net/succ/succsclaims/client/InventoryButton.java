package net.succ.succsclaims.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * The team button in the top-left corner of the inventory screen (survival and creative), like FTB
 * Teams'. Buttons from other mods in that corner (Succs Quests' book button) are left alone: each
 * takes the next free spot in the row. Succs Quests keeps EMI's panels clear of every button with
 * this class name, so keep the name.
 */
public class InventoryButton extends AbstractButton {
    public static final int SIZE = 20, GAP = 2, MARGIN = 4;

    private final java.util.function.Supplier<ItemStack> icon;
    private final Runnable action;

    public InventoryButton(int x, int y, java.util.function.Supplier<ItemStack> icon, Component tooltip, Runnable action) {
        super(x, y, SIZE, SIZE, tooltip);
        this.icon = icon;
        this.action = action;
        setTooltip(Tooltip.create(tooltip));
    }

    /** Adds a button at the next free spot in the top-left row of an inventory screen. */
    public static void add(ScreenEvent.Init.Post event, java.util.function.Supplier<ItemStack> icon, Component tooltip, Runnable action) {
        if (!(event.getScreen() instanceof EffectRenderingInventoryScreen<?>)) return;
        event.addListener(new InventoryButton(nextFreeX(event.getScreen()), MARGIN, icon, tooltip, action));
    }

    private static int nextFreeX(Screen screen) {
        int x = MARGIN;
        boolean moved = true;
        while (moved) {
            moved = false;
            for (var child : screen.children()) {
                if (child instanceof AbstractWidget w && w.getY() < MARGIN + SIZE && w.getY() + w.getHeight() > MARGIN
                        && w.getX() < x + SIZE && w.getX() + w.getWidth() > x) {
                    x = w.getX() + w.getWidth() + GAP;
                    moved = true;
                }
            }
        }
        return x;
    }

    @Override
    public void onPress() {
        action.run();
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int x = getX(), y = getY();
        boolean hover = isHoveredOrFocused();
        g.fill(x, y, x + width, y + height, hover ? 0xE0303438 : 0xC0181A1D);
        g.renderOutline(x, y, width, height, hover ? 0xFFE8C468 : 0xFF3A3D42);
        g.renderFakeItem(icon.get(), x + 2, y + 2);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
