package com.lanterna.client.fonte;

import com.lanterna.client.hud.Hud;
import com.lanterna.fonte.Desafios;
import com.lanterna.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * 0.60.3: o Altar dos Desafios, no Salão das Memórias da Fonte. Lista os quatro Lanternas lendários das histórias da
 * Tropa, com a história de cada um, se já foi vencido e quanta Essência dá; "Desafiar" chama o Eco dele.
 */
public class DesafiosScreen extends Screen {
    private final Desafios.Abrir d;

    public static void abrir(Desafios.Abrir d) { Minecraft.getInstance().setScreen(new DesafiosScreen(d)); }

    private DesafiosScreen(Desafios.Abrir d) {
        super(Component.translatable("desafio.lanterna.titulo"));
        this.d = d;
    }

    // 0.62: a tela se ajusta à altura disponível (com a interface grande ela passava do fim da tela)
    private int rodape() { return d.atividade() ? 72 : 50; }
    private int rh() { return Math.max(28, Math.min(48, (height - 8 - 34 - rodape() - 6) / Desafios.N)); }
    private int alt() { return 34 + Desafios.N * rh() + rodape() + 6; }
    private int x0() { return width / 2 - 210; }
    private int y0() { return Math.max(4, height / 2 - alt() / 2); }

    @Override
    protected void init() {
        int rh = rh();
        for (int i = 0; i < Desafios.N; i++) {
            int ii = i;
            boolean espera = d.espera()[i] > 0 && (d.vencidos() & (1 << i)) != 0;
            Button b = Button.builder(Component.translatable(espera ? "desafio.lanterna.botao_espera" : "desafio.lanterna.botao", d.espera()[i] / 60 + 1),
                    x -> { ModNetwork.sendToServer(new Desafios.Desafiar(d.tropa(), ii)); onClose(); })
                    .bounds(x0() + 420 - 96, y0() + 34 + i * rh + Math.max(10, (rh - 4) / 2 - 4), 88, 18).build();
            b.active = !espera;
            addRenderableWidget(b);
        }
        // as atividades
        int ay = y0() + 34 + Desafios.N * rh + 2;
        addRenderableWidget(Button.builder(Component.translatable("atividade.lanterna.corrida_botao"),
                x -> { ModNetwork.sendToServer(new com.lanterna.fonte.AtividadesFonte.Pedido("corrida")); onClose(); }).bounds(x0() + 8, ay + 11, 130, 18).build());
        if (d.atividade()) addRenderableWidget(Button.builder(Component.translatable("atividade.lanterna." + d.tropa() + ".titulo"),
                x -> { ModNetwork.sendToServer(new com.lanterna.fonte.AtividadesFonte.Pedido("tropa")); onClose(); }).bounds(x0() + 8, ay + 44, 130, 18).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int x = x0(), y = y0(), w = 420, h = alt(), rh = rh();
        Hud.panel(g, x, y, w, h, d.cor(), 0.95f);
        Hud.textCenter(g, Hud.title(title.copy()), width / 2, y + 8, Hud.argb(d.cor(), 255));
        Hud.textCenter(g, Hud.body(Component.translatable("desafio.lanterna.essencia", d.essencia())), width / 2, y + 20, 0xFFB8C4CC);
        for (int i = 0; i < Desafios.N; i++) {
            int ly = y + 34 + i * rh;
            boolean ven = (d.vencidos() & (1 << i)) != 0;
            g.fill(x + 8, ly, x + w - 8, ly + rh - 4, ven ? 0x30FFFFFF : 0x18FFFFFF);
            for (int k = 0; k <= i; k++) g.fill(x + 14 + k * 6, ly + 6, x + 18 + k * 6, ly + 10, Hud.argb(d.cor(), 255));   // nível
            g.drawString(font, Component.translatable("desafio.lanterna." + d.tropa() + "." + i + ".nome"), x + 14 + 4 * 6 + 6, ly + 4, Hud.argb(d.cor(), 255), true);
            Component hist = Hud.body(Component.translatable("desafio.lanterna." + d.tropa() + "." + i + ".historia"));
            if (rh >= 42) Hud.wrapped(g, hist, x + 14, ly + 15, w - 130, 0xFFC8D0D8, 9);
            else g.drawString(font, Hud.fit(hist, w - 130), x + 14, ly + 15, 0xFFC8D0D8, false);
            Component pr = ven ? Component.translatable("desafio.lanterna.vencido", 3) : Component.translatable("desafio.lanterna.premio", new int[]{8, 12, 18, 25}[i]);
            g.drawString(font, pr, x + w - 96, ly + 3, ven ? 0xFF9BE7A0 : 0xFFFFD070, false);
        }
        // a corrida (melhor tempo e recorde) à esquerda, as tarefas de hoje à direita
        int ay = y + 34 + Desafios.N * rh + 2;
        g.drawString(font, Component.translatable("atividade.lanterna.titulo"), x + 10, ay, Hud.argb(d.cor(), 255), true);
        Component rec = d.recorde() > 0 ? Component.translatable("atividade.lanterna.recorde", String.format("%.1f", d.melhor() / 20f), String.format("%.1f", d.recorde() / 20f), d.recordista())
                : Component.translatable("atividade.lanterna.sem_recorde");
        g.drawString(font, Hud.fit(rec.copy(), 196), x + 10, ay + 32, 0xFFC8D0D8, false);
        if (d.atividade()) g.drawString(font, Hud.fit(Component.translatable("atividade.lanterna." + d.tropa() + ".resumo"), 196), x + 10, ay + 64, 0xFFC8D0D8, false);
        int tx = x + 214;
        g.drawString(font, Component.translatable("tarefa.lanterna.hoje"), tx, ay, Hud.argb(d.cor(), 255), true);
        for (int k = 0; k < 3; k++) {
            int idx = d.tarefas()[k * 3], feito = d.tarefas()[k * 3 + 1], meta = d.tarefas()[k * 3 + 2];
            boolean ok = feito >= meta;
            g.drawString(font, Hud.fit(Component.translatable("tarefa.lanterna." + com.lanterna.fonte.Tarefas.tipo(idx), meta).append(" (" + feito + "/" + meta + ")"), 196),
                    tx + 4, ay + 12 + k * 11, ok ? 0xFF9BE7A0 : 0xFFC8D0D8, false);
        }
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
