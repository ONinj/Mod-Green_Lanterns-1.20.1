package com.lanterna.client.bau;

import com.lanterna.bau.BauAnel;
import com.lanterna.bau.BauMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/** A tela do Baú do Anel: o fundo do baú duplo, setas de página e os espaços ainda trancados escurecidos. */
public class BauScreen extends AbstractContainerScreen<BauMenu> {
    private static final ResourceLocation FUNDO = new ResourceLocation("minecraft", "textures/gui/container/generic_54.png");

    public BauScreen(BauMenu m, Inventory inv, Component t) {
        super(m, inv, t);
        imageHeight = 114 + BauMenu.LINHAS * 18;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(Button.builder(Component.literal("<"), b -> clicar(0)).bounds(leftPos + imageWidth + 2, topPos + 4, 16, 16).build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> clicar(1)).bounds(leftPos + imageWidth + 2, topPos + 22, 16, 16).build());
        for (int i = 0; i < BauAnel.PAGINAS; i++) {
            int id = 10 + i;
            addRenderableWidget(Button.builder(Component.literal(String.valueOf(i + 1)), b -> clicar(id))
                    .bounds(leftPos + imageWidth + 2, topPos + 44 + i * 18, 16, 16).build());
        }
    }

    private void clicar(int id) {
        if (menu.clickMenuButton(minecraft.player, id) && minecraft.gameMode != null)
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos;
        g.blit(FUNDO, x, y, 0, 0, imageWidth, BauMenu.LINHAS * 18 + 17);
        g.blit(FUNDO, x, y + BauMenu.LINHAS * 18 + 17, 0, 126, imageWidth, 96);
        int base = menu.pagina() * BauAnel.PAGINA;
        for (int i = 0; i < BauAnel.PAGINA; i++) {
            if (base + i < menu.liberados()) continue;
            Slot s = menu.slots.get(i);
            g.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, 0xC0101010);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, titleLabelX, titleLabelY, 0x404040, false);
        String info = Component.translatable("bau.lanterna.pagina", menu.pagina() + 1, BauAnel.PAGINAS, menu.liberados(), BauAnel.TOTAL).getString();
        g.drawString(font, info, imageWidth - 8 - font.width(info), titleLabelY, 0x2E7D32, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
        if (hoveredSlot != null && hoveredSlot.index < BauAnel.PAGINA && !hoveredSlot.hasItem()
                && menu.pagina() * BauAnel.PAGINA + hoveredSlot.index >= menu.liberados())
            g.renderTooltip(font, Component.translatable("bau.lanterna.trancado"), mx, my);
    }
}
