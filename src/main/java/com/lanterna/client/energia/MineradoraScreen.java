package com.lanterna.client.energia;

import com.lanterna.client.ui.EstiloOa;
import com.lanterna.energia.MineradoraAlvos;
import com.lanterna.energia.MineradoraPackets;
import com.lanterna.guilda.GuildaItems;
import com.lanterna.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 2.14.0: o menu da Mineradora da guilda, no estilo Cidadela de Oa. À esquerda, o estado da máquina e o que ela já
 * juntou (com o botão de coletar); à direita, a busca e a grade com tudo o que ela pode farmar.
 */
public class MineradoraScreen extends Screen {
    private static final int W = 372, H = 232, COL = 8, LIN = 7, T = 20;
    private MineradoraPackets.Abrir d;
    private Component onde = Component.empty();
    private EditBox busca;
    private final List<Item> todos = MineradoraAlvos.lista();
    private final List<Item> filtrados = new ArrayList<>();   // null = Essência de Poder
    private int rolagem;
    private String textoBusca = "";

    private MineradoraScreen(MineradoraPackets.Abrir d) {
        super(Component.translatable("energia.lanterna.mineradora.menu.titulo"));
        receber(d);
    }

    private void receber(MineradoraPackets.Abrir d) {
        this.d = d;
        Component c;
        try { c = Component.Serializer.fromJson(d.ondeJson()); } catch (Exception e) { c = null; }
        onde = c == null ? Component.empty() : c;
    }

    public static void abrir(MineradoraPackets.Abrir d) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof MineradoraScreen s && s.d.pos().equals(d.pos())) { s.receber(d); return; }
        mc.setScreen(new MineradoraScreen(d));
    }

    private int x0() { return width / 2 - W / 2; }
    private int y0() { return height / 2 - H / 2; }
    private int gx() { return x0() + 196; }
    private int gy() { return y0() + 52; }

    @Override
    protected void init() {
        busca = new EditBox(font, gx(), y0() + 30, COL * T, 16, Component.translatable("energia.lanterna.mineradora.menu.buscar"));
        busca.setHint(Component.translatable("energia.lanterna.mineradora.menu.buscar").withStyle(ChatFormatting.DARK_GRAY));
        busca.setValue(textoBusca);
        busca.setResponder(s -> { textoBusca = s; rolagem = 0; filtrar(); });
        addRenderableWidget(busca);
        addRenderableWidget(Button.builder(Component.translatable("energia.lanterna.mineradora.menu.coletar"),
                b -> ModNetwork.CHANNEL.sendToServer(new MineradoraPackets.Acao(d.pos(), "coletar", "")))
                .bounds(x0() + 12, y0() + H - 30, 168, 20).build());
        filtrar();
    }

    private void filtrar() {
        filtrados.clear();
        String q = textoBusca.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty() || nome(null).getString().toLowerCase(Locale.ROOT).contains(q)) filtrados.add(null);
        for (Item i : todos) {
            if (q.isEmpty()) { filtrados.add(i); continue; }
            var id = ForgeRegistries.ITEMS.getKey(i);
            if (nome(i).getString().toLowerCase(Locale.ROOT).contains(q) || (id != null && id.toString().contains(q))) filtrados.add(i);
        }
    }

    private static Component nome(Item i) {
        return i == null ? GuildaItems.ESSENCIA.get().getDescription() : i.getDescription();
    }

    private ItemStack icone(Item i) { return new ItemStack(i == null ? GuildaItems.ESSENCIA.get() : i); }

    private double porHora(Item i) {
        if (d.ciclo() <= 0) return 0;
        return 72_000.0 / d.ciclo() * d.porLeva() * (i == null ? 1 : MineradoraAlvos.fator(i));
    }

    private boolean escolhido(Item i) {
        if (i == null) return d.alvo().isEmpty();
        var id = ForgeRegistries.ITEMS.getKey(i);
        return id != null && id.toString().equals(d.alvo());
    }

    private int linhas() { return (filtrados.size() + COL - 1) / COL; }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        rolagem = Mth.clamp(rolagem - (int) Math.signum(delta), 0, Math.max(0, linhas() - LIN));
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        Item i = itemEm(mx, my);
        if (i != null || (dentroGrade(mx, my) && indiceEm(mx, my) >= 0 && indiceEm(mx, my) < filtrados.size())) {
            if (d.pode()) {
                var id = i == null ? null : ForgeRegistries.ITEMS.getKey(i);
                ModNetwork.CHANNEL.sendToServer(new MineradoraPackets.Acao(d.pos(), "escolher", id == null ? "" : id.toString()));
                Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                        net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1f));
            }
            return true;
        }
        return super.mouseClicked(mx, my, b);
    }

    private boolean dentroGrade(double mx, double my) {
        return mx >= gx() && mx < gx() + COL * T && my >= gy() && my < gy() + LIN * T;
    }

    private int indiceEm(double mx, double my) {
        if (!dentroGrade(mx, my)) return -1;
        int c = (int) ((mx - gx()) / T), l = (int) ((my - gy()) / T);
        return (l + rolagem) * COL + c;
    }

    private Item itemEm(double mx, double my) {
        int k = indiceEm(mx, my);
        return k >= 0 && k < filtrados.size() ? filtrados.get(k) : null;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int x = x0(), y = y0(), cor = EstiloOa.cor();
        EstiloOa.painel(g, x, y, W, H, cor, 1f);
        g.drawString(font, title, x + 12, y + 10, 0xFFFFFF);
        g.drawString(font, onde.copy().append(Component.literal(" · " + d.dono()).withStyle(ChatFormatting.GRAY)), x + 12, y + 22, 0xB8D8C8);
        g.fill(x + 186, y + 8, x + 187, y + H - 8, 0x30FFFFFF);

        // ---- estado ----
        int ly = y + 38;
        boolean ok = d.estado() == 1;
        g.drawString(font, Component.translatable("energia.lanterna.mineradora.estado." + d.estado()), x + 12, ly, ok ? 0x7CFF9C : 0xFF7A6A);
        ly += 14;
        barra(g, x + 12, ly, 168, Component.translatable("energia.lanterna.mineradora.menu.energia", fe(d.energia()), fe(d.capacidade())),
                d.capacidade() <= 0 ? 0 : (float) d.energia() / d.capacidade(), 0x3FA0FF);
        ly += 24;
        barra(g, x + 12, ly, 168, Component.translatable("energia.lanterna.mineradora.menu.progresso", d.progresso()), d.progresso() / 100f, cor);
        ly += 24;
        barra(g, x + 12, ly, 168, Component.translatable("energia.lanterna.mineradora.menu.integridade", d.integridade()), d.integridade() / 100f,
                d.integridade() > 40 ? 0x7CFF9C : 0xFF7A6A);
        ly += 26;
        Item atual = itemAtual();
        g.drawString(font, Component.translatable("energia.lanterna.mineradora.menu.farmando").withStyle(ChatFormatting.GRAY), x + 12, ly, 0xFFFFFF);
        g.renderItem(icone(atual), x + 12, ly + 10);
        g.drawString(font, nome(atual), x + 32, ly + 11, 0xFFFFFF);
        g.drawString(font, Component.translatable("energia.lanterna.mineradora.menu.ritmo", d.nivel(), taxa(porHora(atual))), x + 32, ly + 21, 0x9FB8AC);
        ly += 36;

        // ---- o que já juntou (9 espaços) ----
        g.drawString(font, Component.translatable("energia.lanterna.mineradora.menu.saida").withStyle(ChatFormatting.GRAY), x + 12, ly, 0xFFFFFF);
        for (int k = 0; k < 9; k++) {
            int sx = x + 12 + k * 19, sy = ly + 11;
            g.fill(sx, sy, sx + 18, sy + 18, 0x40000000);
            g.renderOutline(sx, sy, 18, 18, 0x30FFFFFF);
            if (k < d.saida().size() && !d.saida().get(k).isEmpty()) {
                g.renderItem(d.saida().get(k), sx + 1, sy + 1);
                g.renderItemDecorations(font, d.saida().get(k), sx + 1, sy + 1);
            }
        }

        // ---- o que farmar ----
        g.drawString(font, Component.translatable("energia.lanterna.mineradora.menu.escolher").withStyle(ChatFormatting.GRAY), gx(), y + 12, 0xFFFFFF);
        for (int l = 0; l < LIN; l++) for (int c = 0; c < COL; c++) {
            int k = (l + rolagem) * COL + c;
            int tx = gx() + c * T, ty = gy() + l * T;
            g.fill(tx + 1, ty + 1, tx + T - 1, ty + T - 1, 0x38000000);
            if (k >= filtrados.size()) continue;
            Item i = filtrados.get(k);
            boolean sel = escolhido(i);
            boolean sobre = mx >= tx && mx < tx + T && my >= ty && my < ty + T;
            if (sel) { g.fill(tx + 1, ty + 1, tx + T - 1, ty + T - 1, 0x60000000 | (cor & 0xFFFFFF)); g.renderOutline(tx, ty, T, T, 0xFF000000 | cor); }
            else if (sobre) g.renderOutline(tx, ty, T, T, 0x80FFFFFF);
            g.renderItem(icone(i), tx + 2, ty + 2);
        }
        if (linhas() > LIN) {
            int bx = gx() + COL * T + 3, alto = LIN * T;
            int barra = Math.max(10, alto * LIN / linhas());
            int by = gy() + (alto - barra) * rolagem / Math.max(1, linhas() - LIN);
            g.fill(bx, gy(), bx + 2, gy() + alto, 0x30FFFFFF);
            g.fill(bx, by, bx + 2, by + barra, 0xFF000000 | cor);
        }
        g.drawString(font, Component.translatable(d.pode() ? "energia.lanterna.mineradora.menu.dica" : "energia.lanterna.mineradora.menu.so_guilda"),
                gx(), gy() + LIN * T + 6, d.pode() ? 0x8FA89C : 0xFFB070);
        g.drawString(font, Component.translatable("energia.lanterna.mineradora.menu.total", filtrados.size()), gx(), gy() + LIN * T + 18, 0x6F8A7C);

        super.render(g, mx, my, pt);

        int k = indiceEm(mx, my);
        if (k >= 0 && k < filtrados.size()) {
            Item i = filtrados.get(k);
            g.renderComponentTooltip(font, List.of(nome(i),
                    Component.translatable("energia.lanterna.mineradora.menu.por_hora", taxa(porHora(i))).withStyle(ChatFormatting.GRAY)), mx, my);
        }
    }

    private Item itemAtual() {
        if (d.alvo().isEmpty()) return null;
        var rl = net.minecraft.resources.ResourceLocation.tryParse(d.alvo());
        Item i = rl == null ? null : ForgeRegistries.ITEMS.getValue(rl);
        return i == net.minecraft.world.item.Items.AIR ? null : i;
    }

    private void barra(GuiGraphics g, int x, int y, int w, Component rotulo, float f, int cor) {
        g.drawString(font, rotulo, x, y, 0xC8D8D0);
        g.fill(x, y + 10, x + w, y + 15, 0x50000000);
        g.fill(x, y + 10, x + (int) (w * Mth.clamp(f, 0, 1)), y + 15, 0xFF000000 | cor);
    }

    private static String fe(int v) {
        if (v >= 1_000_000) return String.format(Locale.ROOT, "%.1fM", v / 1_000_000.0);
        if (v >= 1_000) return String.format(Locale.ROOT, "%.0fk", v / 1_000.0);
        return String.valueOf(v);
    }

    private static String taxa(double h) {
        return h >= 10 ? String.valueOf(Math.round(h)) : String.format(Locale.ROOT, "%.1f", h);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
