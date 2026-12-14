package com.lanterna.client.guilda;

import com.lanterna.client.hud.Hud;
import com.lanterna.guilda.GuildaMenu;
import com.lanterna.guilda.Guilda;
import com.lanterna.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** 2.10.0: o menu da guilda: Membros, Ranking das guildas e o Baú compartilhado. */
public class GuildaMenuScreen extends Screen {
    private static final int W = 340, H = 250, ROW = 20, LINHAS = 8;
    private final GuildaMenu.Pacote d;
    private final int aba;
    private int rolagem;

    public GuildaMenuScreen(GuildaMenu.Pacote d) {
        super(Component.translatable("guilda.lanterna.menu.titulo"));
        this.d = d;
        this.aba = d.aba();
    }

    public static void abrir(GuildaMenu.Pacote m) {
        Minecraft.getInstance().setScreen(new GuildaMenuScreen(m));
    }

    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2; }
    private int cor() { return d.nome().isEmpty() ? 0x7FC8FF : d.cor(); }

    @Override
    protected void init() {
        int l = left(), t = top();
        Button m = Button.builder(Component.translatable("guilda.lanterna.menu.membros"), b -> ModNetwork.sendToServer(new GuildaMenu.Pedido(0)))
                .bounds(l + 10, t + 24, 100, 16).build();
        Button r = Button.builder(Component.translatable("guilda.lanterna.menu.ranking"), b -> ModNetwork.sendToServer(new GuildaMenu.Pedido(1)))
                .bounds(l + 114, t + 24, 100, 16).build();
        Button c = Button.builder(Component.translatable("guilda.lanterna.menu.bau"), b -> ModNetwork.sendToServer(new GuildaMenu.Pedido(2)))
                .bounds(l + 218, t + 24, 112, 16).build();
        m.active = aba != 0;
        r.active = aba != 1;
        c.active = !d.nome().isEmpty();
        addRenderableWidget(m);
        addRenderableWidget(r);
        addRenderableWidget(c);
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(l + W / 2 - 40, t + H - 24, 80, 18).build());
    }

    private static String pontos(long p) {
        return String.format(java.util.Locale.ROOT, "%,d", p).replace(',', '.');
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int l = left(), t = top(), cor = cor();
        Hud.panel(g, l, t, W, H, cor, 0.95f);
        Component titulo = d.nome().isEmpty() ? Component.translatable("guilda.lanterna.menu.sem_guilda") : Guilda.exibir(d.nome());
        g.drawString(font, Hud.title(titulo), l + 10, t + 8, Hud.argb(cor, 255), false);
        if (!d.nome().isEmpty()) {
            int pos = 0;
            for (int i = 0; i < d.ranking().size(); i++) if (d.ranking().get(i).minha()) pos = i + 1;
            Hud.textRight(g, Hud.body(Component.translatable("guilda.lanterna.menu.resumo", pos, pontos(d.pontos()))), l + W - 10, t + 9, 0xFFE8E0A0);
        }
        int y0 = t + 46;
        if (aba == 0) membros(g, l, y0);
        else ranking(g, l, y0);
        super.render(g, mx, my, pt);
    }

    private void membros(GuiGraphics g, int l, int y0) {
        if (d.nome().isEmpty()) {
            g.drawString(font, Hud.body(Component.translatable("guilda.lanterna.menu.sem_guilda_dica")), l + 14, y0 + 4, 0xFF8A98A4, false);
            return;
        }
        Hud.textRight(g, Hud.body(Component.translatable("guilda.lanterna.menu.info", d.membros().size(), d.planetas(), d.ataque(), d.maxAtaque())),
                l + W - 12, y0, 0xFFB8C4CC);
        if (!d.bonusJson().isEmpty()) {
            Component bonus = Component.Serializer.fromJson(d.bonusJson());
            if (bonus != null) g.drawString(font, Hud.body(bonus), l + 12, y0, 0xFF7CFFB0, false);
        }
        int y = y0 + 14;
        var lista = d.membros();
        for (int i = rolagem; i < Math.min(lista.size(), rolagem + LINHAS); i++) {
            var m = lista.get(i);
            g.fill(l + 8, y, l + W - 8, y + ROW - 2, 0x30000000);
            g.fill(l + 14, y + 6, l + 20, y + 12, m.online() ? 0xFF46E66E : 0xFF5A5A5A);
            Component nome = Component.literal(m.nome() + (m.dono() ? " ★" : ""));
            g.drawString(font, Hud.bold(nome), l + 26, y + 5, m.online() ? 0xFFFFFFFF : 0xFFA8B0B8, false);
            Component info;
            if (m.online()) {
                Component onde = GuildaScreen.texto(m.ondeJson());
                info = Component.translatable("guilda.lanterna.menu.online", com.lanterna.guilda.Invasao.tempo(m.tempo()), onde);
            } else info = m.tempo() < 0 ? Component.translatable("guilda.lanterna.menu.nunca")
                    : Component.translatable("guilda.lanterna.menu.visto", com.lanterna.guilda.Invasao.tempo(m.tempo()));
            Hud.textRight(g, Hud.body(info), l + W - 14, y + 5, m.online() ? 0xFF9BE8B0 : 0xFF8A98A4);
            y += ROW;
        }
    }

    private void ranking(GuiGraphics g, int l, int y0) {
        var lista = d.ranking();
        if (lista.isEmpty()) {
            g.drawString(font, Hud.body(Component.translatable("guilda.lanterna.menu.ranking_vazio")), l + 14, y0 + 4, 0xFF8A98A4, false);
            return;
        }
        Hud.textRight(g, Hud.body(Component.translatable("guilda.lanterna.menu.ranking_total", lista.size())), l + W - 12, y0, 0xFFB8C4CC);
        int y = y0 + 14;
        for (int i = rolagem; i < Math.min(lista.size(), rolagem + LINHAS); i++) {
            var x = lista.get(i);
            g.fill(l + 8, y, l + W - 8, y + ROW - 2, x.minha() ? Hud.argb(x.cor(), 70) : 0x30000000);
            int medalha = i == 0 ? 0xFFFFD24A : i == 1 ? 0xFFD8E0E8 : i == 2 ? 0xFFE0A060 : 0xFF8A98A4;
            g.drawString(font, Hud.bold(Component.literal("#" + (i + 1))), l + 14, y + 5, medalha, false);
            g.fill(l + 40, y + 5, l + 48, y + 13, 0xFF000000 | x.cor());
            g.drawString(font, Hud.bold(Guilda.exibir(x.nome())), l + 54, y + 5, 0xFFFFFFFF, false);
            Component info = Component.translatable("guilda.lanterna.menu.ranking_linha", pontos(x.pontos()), x.online(), x.membros());
            Hud.textRight(g, Hud.body(info), l + W - 14, y + 5, 0xFFE8E0A0);
            y += ROW;
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dd) {
        int n = aba == 0 ? d.membros().size() : d.ranking().size();
        rolagem = Mth.clamp(rolagem - (int) Math.signum(dd), 0, Math.max(0, n - LINHAS));
        return true;
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
