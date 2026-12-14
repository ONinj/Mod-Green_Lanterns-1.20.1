package com.lanterna.client.rede;

import com.lanterna.network.ModNetwork;
import com.lanterna.rede.RedePackets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Tela dos blocos da Rede de Luz: nome da rede, papel do baú (Central/Ponto) e manter o chunk carregado. */
public class LigacaoScreen extends Screen {
    private RedePackets.Abrir dados;
    private EditBox nome;
    private boolean central, carregar;
    private Component info;

    private LigacaoScreen(RedePackets.Abrir d) {
        super(Component.translatable(switch (d.tipo()) {
            case 0 -> "block.lanterna.roteador_luz";
            case 1 -> "block.lanterna.receptor_luz";
            default -> "block.lanterna.bau_interligado";
        }));
        receber(d);
    }

    private void receber(RedePackets.Abrir d) {
        dados = d;
        central = d.central();
        carregar = d.carregar();
        Component c;
        try { c = Component.Serializer.fromJson(d.infoJson()); } catch (Exception e) { c = null; }
        info = c == null ? Component.empty() : c;
    }

    public static void abrir(RedePackets.Abrir d) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof LigacaoScreen s && s.dados.pos().equals(d.pos())) {
            s.receber(d);
            s.rebuildWidgets();
            return;
        }
        mc.setScreen(new LigacaoScreen(d));
    }

    @Override
    protected void init() {
        int x = width / 2 - 100, y = height / 2 - 50;
        String antes = nome != null ? nome.getValue() : dados.nome();
        nome = new EditBox(font, x, y, 200, 20, Component.translatable("rede.lanterna.nome"));
        nome.setMaxLength(32);
        nome.setValue(antes);
        nome.setHint(Component.translatable("rede.lanterna.nome_dica"));
        addRenderableWidget(nome);
        y += 26;
        if (dados.tipo() == 2) {
            addRenderableWidget(Button.builder(Component.translatable(central ? "rede.lanterna.papel.central" : "rede.lanterna.papel.ponto"), b -> {
                central = !central;
                b.setMessage(Component.translatable(central ? "rede.lanterna.papel.central" : "rede.lanterna.papel.ponto"));
            }).bounds(x, y, 200, 20).build());
            y += 24;
        }
        addRenderableWidget(Button.builder(Component.translatable(carregar ? "rede.lanterna.chunk.sim" : "rede.lanterna.chunk.nao"), b -> {
            carregar = !carregar;
            b.setMessage(Component.translatable(carregar ? "rede.lanterna.chunk.sim" : "rede.lanterna.chunk.nao"));
        }).bounds(x, y, 200, 20).build());
        y += 24;
        addRenderableWidget(Button.builder(Component.translatable("rede.lanterna.salvar"), b ->
                ModNetwork.CHANNEL.sendToServer(new RedePackets.Salvar(dados.pos(), nome.getValue(), central, carregar))).bounds(x, y, 98, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(x + 102, y, 98, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        g.drawCenteredString(font, title, width / 2, height / 2 - 78, 0xFFE070);
        g.drawCenteredString(font, Component.translatable("rede.lanterna.nome"), width / 2, height / 2 - 62, 0xAAAAAA);
        int y = height / 2 + 52 + (dados.tipo() == 2 ? 24 : 0);
        for (var linha : font.split(info, 260)) {
            g.drawCenteredString(font, linha, width / 2, y, 0xDDDDDD);
            y += 10;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
