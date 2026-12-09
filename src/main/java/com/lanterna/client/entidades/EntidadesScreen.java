package com.lanterna.client.entidades;

import com.lanterna.arauto.EscolhaArauto;
import com.lanterna.baterias.Tropa;
import com.lanterna.client.hud.Hud;
import com.lanterna.network.ModNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/**
 * 1.8.1: a escolha da entidade (Alt+B): um cartão para cada entidade do jogador (clicar escolhe; os poderes do Alt+X,
 * Alt+C e a transformação do Alt+V passam a ser os dela) e o tamanho da forma de energia, de pequenininha (0,25x) a
 * gigante (8x).
 */
public class EntidadesScreen extends Screen {
    private static final int CW = 64, CH = 84, GAP = 8;
    private Tamanho slider;

    public EntidadesScreen() { super(Component.translatable("arauto.lanterna.escolha_titulo")); }

    @Override
    public boolean isPauseScreen() { return false; }

    private int x0() { return width / 2 - (ArautoHud.ids.length * (CW + GAP) - GAP) / 2; }
    private int y0() { return height / 2 - 70; }

    @Override
    protected void init() {
        slider = new Tamanho(width / 2 - 110, y0() + CH + 34, 220, 20, ArautoHud.tamanho);
        addRenderableWidget(slider);
        // 1.9.9: a Forma Cósmica (só vale no espaço): a criatura do tamanho de 3 ou 4 planetas
        addRenderableWidget(net.minecraft.client.gui.components.Button.builder(textoCosmico(), b -> {
            ArautoHud.cosmico = !ArautoHud.cosmico;
            b.setMessage(textoCosmico());
            ModNetwork.sendToServer(new EscolhaArauto.Pedido("!cosmico", 0));
        }).bounds(width / 2 - 110, y0() + CH + 58, 220, 20).tooltip(net.minecraft.client.gui.components.Tooltip.create(
                Component.translatable("arauto.lanterna.cosmico_dica"))).build());
        // 2.7.0: a altura dos olhos acesos da aura do Arauto (como a altura da máscara do uniforme)
        int oy = y0() + CH + 82;
        addRenderableWidget(net.minecraft.client.gui.components.Button.builder(Component.literal("▲"), b -> olhos(1))
                .bounds(width / 2 + 20, oy, 26, 20).build());
        addRenderableWidget(net.minecraft.client.gui.components.Button.builder(Component.literal("▼"), b -> olhos(-1))
                .bounds(width / 2 + 48, oy, 26, 20).build());
        addRenderableWidget(net.minecraft.client.gui.components.Button.builder(Component.translatable("perfil.lanterna.zerar"), b -> olhos(0))
                .bounds(width / 2 + 76, oy, 34, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        var font = Hud.font();
        int x = x0(), y = y0();
        g.drawCenteredString(font, title, width / 2, y - 22, 0xFFFFFFFF);
        if (ArautoHud.ids.length == 0) {
            g.drawCenteredString(font, Component.translatable("arauto.lanterna.nao_arauto"), width / 2, y + 30, 0xFFA0A0A0);
            super.render(g, mx, my, pt);
            return;
        }
        for (int i = 0; i < ArautoHud.ids.length; i++) {
            int tr = ArautoHud.ids[i], modo = ArautoHud.modos[i];
            Tropa t = Tropa.values()[tr];
            int cx = x + i * (CW + GAP);
            boolean sel = tr == ArautoHud.escolhida, sobre = mx >= cx && mx < cx + CW && my >= y && my < y + CH;
            Hud.panel(g, cx, y, CW, CH, t.cor, sel ? 1f : sobre ? 0.85f : 0.6f);
            if (sel) {
                g.fill(cx, y + CH - 2, cx + CW, y + CH, Hud.argb(t.cor, 255));
                g.fill(cx, y, cx + CW, y + 1, Hud.argb(t.cor, 255));
            }
            // o ícone grande
            g.pose().pushPose();
            g.pose().translate(cx + CW / 2f - 16, y + 8, 0);
            g.pose().scale(2f, 2f, 1f);
            g.renderItem(ArautoHud.icone(tr), 0, 0);
            g.pose().popPose();
            Component nome = Component.translatable("prisao.lanterna." + t.nome + ".nome");
            g.pose().pushPose();
            float s = Math.min(1f, (CW - 6f) / Math.max(1, font.width(nome)));
            g.pose().translate(cx + CW / 2f, y + 46, 0);
            g.pose().scale(s, s, 1f);
            g.drawCenteredString(font, nome, 0, 0, Hud.argb(t.cor, 255));
            g.pose().popPose();
            Component m = Component.translatable("arauto.lanterna.modo_curto." + modo).copy()
                    .append(i < ArautoHud.pcts.length ? " · " + ArautoHud.pcts[i] + "%" : "");
            g.pose().pushPose();
            g.pose().translate(cx + CW / 2f, y + 60, 0);
            float sm = Math.min(0.75f, (CW - 6f) / Math.max(1, font.width(m)));
            g.pose().scale(sm, sm, 1f);
            g.drawCenteredString(font, m, 0, 0, 0xFFC0C0C0);
            g.pose().popPose();
            if (ArautoHud.forma == tr) {
                g.pose().pushPose();
                g.pose().translate(cx + CW / 2f, y + 71, 0);
                g.pose().scale(0.75f, 0.75f, 1f);
                g.drawCenteredString(font, Component.translatable("arauto.lanterna.transformado"), 0, 0, Hud.argb(t.cor, 255));
                g.pose().popPose();
            }
        }
        g.drawCenteredString(font, Component.translatable("arauto.lanterna.escolha_dica"), width / 2, y + CH + 10, 0xFF9AA0A8);
        g.drawCenteredString(font, Component.translatable("arauto.lanterna.tamanho_dica"), width / 2, y + CH + 60, 0xFF9AA0A8);
        g.drawString(font, Component.translatable("arauto.lanterna.olhos", String.format(java.util.Locale.ROOT, "%+.2f", olhosAtual() / 4f).replace('.', ',')),
                width / 2 - 110, y + CH + 88, 0xFFD8E0E4, false);
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        int x = x0(), y = y0();
        for (int i = 0; i < ArautoHud.ids.length; i++) {
            int cx = x + i * (CW + GAP);
            if (mx >= cx && mx < cx + CW && my >= y && my < y + CH) {
                ModNetwork.sendToServer(new EscolhaArauto.Pedido(Tropa.values()[ArautoHud.ids[i]].nome, 0));
                ArautoHud.escolhida = ArautoHud.ids[i];
                if (minecraft != null && minecraft.player != null) minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.5f, 1.2f);
                return true;
            }
        }
        return super.mouseClicked(mx, my, b);
    }

    private static int olhosAtual() {
        var mc = net.minecraft.client.Minecraft.getInstance();
        return mc.player == null ? 0 : com.lanterna.visual.Visual.olhosArauto(com.lanterna.client.visual.ClientVisual.of(mc.player.getId()).flags());
    }

    /** +1 / -1 quarto de pixel, ou 0 para zerar. */
    private static void olhos(int passo) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null) return;
        var look = com.lanterna.client.visual.ClientVisual.of(mc.player.getId());
        int novo = passo == 0 ? 0 : olhosAtual() + passo;
        int fl = com.lanterna.visual.Visual.comOlhosArauto(look.flags(), novo);
        com.lanterna.client.visual.ClientVisual.set(mc.player.getId(), look.traje(), look.mascara(), fl);
        ModNetwork.sendToServer(new com.lanterna.visual.VisualPackets.Pedido(look.traje(), look.mascara(), fl));
    }

    private static Component textoCosmico() {
        return Component.translatable(ArautoHud.cosmico ? "arauto.lanterna.cosmico_on" : "arauto.lanterna.cosmico_off");
    }

    @Override
    public void onClose() {
        slider.mandar();
        super.onClose();
    }

    /** O tamanho em escala logarítmica: 0,25x ... 1x ... 8x. */
    private static final class Tamanho extends AbstractSliderButton {
        private float enviado;

        Tamanho(int x, int y, int w, int h, float tam) {
            super(x, y, w, h, Component.empty(), valor(tam));
            enviado = tam;
            updateMessage();
        }

        private static double valor(float tam) { return Math.log(Mth.clamp(tam, EscolhaArauto.TAM_MIN, EscolhaArauto.TAM_MAX) / EscolhaArauto.TAM_MIN) / Math.log(32); }

        float tam() {
            float t = (float) (EscolhaArauto.TAM_MIN * Math.pow(32, value));
            // gruda no 1x
            if (Math.abs(t - 1f) < 0.06f) t = 1f;
            return Math.round(t * 100) / 100f;
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.translatable("arauto.lanterna.tamanho", String.format(java.util.Locale.ROOT, "%.2f", tam())));
        }

        @Override
        protected void applyValue() { ArautoHud.tamanho = tam(); }

        @Override
        public void onRelease(double mx, double my) { super.onRelease(mx, my); mandar(); }

        void mandar() {
            float t = tam();
            if (Math.abs(t - enviado) < 0.001f) return;
            enviado = t;
            ModNetwork.sendToServer(new EscolhaArauto.Pedido("", t));
        }
    }
}
