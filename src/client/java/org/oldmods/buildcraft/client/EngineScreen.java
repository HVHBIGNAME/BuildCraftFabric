package org.oldmods.buildcraft.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import org.oldmods.buildcraft.energy.EngineMenu;

public final class EngineScreen extends AbstractContainerScreen<EngineMenu> {
    private static final Identifier BACKGROUND = Identifier.withDefaultNamespace("textures/gui/container/dispenser.png");

    public EngineScreen(EngineMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, 176, 166); }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);
        int x = leftPos;
        int y = topPos;
        graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, x, y, 0, 0, imageWidth, imageHeight, 256, 256);
        graphics.fill(x + 40, y + 16, x + 139, y + 76, 0xffc6c6c6);
        graphics.fill(x + 43, y + 34, x + 61, y + 52, 0xff373737);
        graphics.fill(x + 44, y + 35, x + 60, y + 51, 0xff8b8b8b);
        graphics.fill(x + 70, y + 58, x + 158, y + 64, 0xff373737);
        graphics.fill(x + 71, y + 59, x + 71 + 86 * menu.fuelPercent() / 100, y + 63, 0xffff9c32);
        graphics.text(font, menu.energyMj() + " MJ", x + 70, y + 27, 0xff404040, false);
        graphics.text(font, menu.temperature() + " °C", x + 70, y + 41, 0xff404040, false);
    }
}
