package com.lanterna.client.rede;

import com.lanterna.network.ModNetwork;
import com.lanterna.rede.RedePackets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/**
 * Tela dos blocos da Rede de Luz (Roteador, Receptor e Baú Interligado).
 * 2.13.0: à esquerda, as redes do servidor (com cadeado nas que têm senha); à direita, criar uma rede nova (nome e
 * senha opcional) ou conectar o bloco na rede escolhida. Embaixo, o papel do baú e manter o chunk carregado.
 */
public class LigacaoScreen extends Screen {
    private static final int W = 330, H = 214, LINHAS = 7;
    private RedePackets.Abrir dados;
    private EditBox nome, senha;
    private boolean central, carregar;
    private Component info;
    private int pagina;
    private String escolhida = "";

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

    private int x0() { return width / 2 - W / 2; }
    private int y0() { return height / 2 - H / 2; }

    private void enviar(String acao) {
        ModNetwork.CHANNEL.sendToServer(new RedePackets.Salvar(dados.pos(), acao, nome.getValue(), senha.getValue(), central, carregar));
    }

    @Override
    protected void init() {
        int x = x0(), y = y0();
        // ---- lista de redes (esquerda) ----
        int lx = x + 10, ly = y + 44, lw = 142;
        int paginas = Math.max(1, (dados.redes().size() + LINHAS - 1) / LINHAS);
        pagina = Math.min(pagina, paginas - 1);
        for (int i = 0; i < LINHAS; i++) {
            int k = pagina * LINHAS + i;
            if (k >= dados.redes().size()) break;
            RedePackets.Item it = dados.redes().get(k);
            String rot = (it.senha() ? "🔒 " : "") + it.nome() + (it.nome().equalsIgnoreCase(dados.nome()) && dados.global() ? "  ✔" : "");
            addRenderableWidget(Button.builder(Component.literal(rot), b -> {
                escolhida = it.nome();
                nome.setValue(it.nome());
                senha.setValue("");
                rebuildWidgets();
            }).bounds(lx, ly + i * 19, lw, 17).tooltip(net.minecraft.client.gui.components.Tooltip.create(
                    Component.translatable("rede.lanterna.dono", it.dono()))).build());
        }
        if (paginas > 1) {
            addRenderableWidget(Button.builder(Component.literal("◀"), b -> { pagina = (pagina + paginas - 1) % paginas; rebuildWidgets(); })
                    .bounds(lx, ly + LINHAS * 19 + 2, 20, 16).build());
            addRenderableWidget(Button.builder(Component.literal("▶"), b -> { pagina = (pagina + 1) % paginas; rebuildWidgets(); })
                    .bounds(lx + lw - 20, ly + LINHAS * 19 + 2, 20, 16).build());
        }

        // ---- criar / conectar (direita) ----
        int rx = x + 166, rw = 154;
        String antesNome = nome != null ? nome.getValue() : (dados.global() ? dados.nome() : "");
        String antesSenha = senha != null ? senha.getValue() : "";
        nome = new EditBox(font, rx, y + 54, rw, 18, Component.translatable("rede.lanterna.nome"));
        nome.setMaxLength(32);
        nome.setValue(antesNome);
        nome.setHint(Component.translatable("rede.lanterna.nome_dica"));
        addRenderableWidget(nome);
        senha = new EditBox(font, rx, y + 88, rw, 18, Component.translatable("rede.lanterna.senha"));
        senha.setMaxLength(32);
        senha.setValue(antesSenha);
        senha.setHint(Component.translatable("rede.lanterna.senha_dica"));
        senha.setFormatter((s, i) -> FormattedCharSequence.forward("•".repeat(s.length()), Style.EMPTY));
        addRenderableWidget(senha);
        addRenderableWidget(Button.builder(Component.translatable("rede.lanterna.criar"), b -> enviar("criar")).bounds(rx, y + 112, 75, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("rede.lanterna.conectar"), b -> enviar("conectar")).bounds(rx + 79, y + 112, 75, 18).build());
        Button des = Button.builder(Component.translatable("rede.lanterna.desligar"), b -> enviar("desligar")).bounds(rx, y + 134, 75, 18).build();
        des.active = !dados.nome().isEmpty();
        addRenderableWidget(des);
        boolean minha = dados.redes().stream().anyMatch(r -> r.minha() && r.nome().equalsIgnoreCase(nome.getValue().trim()));
        Button ap = Button.builder(Component.translatable("rede.lanterna.apagar"), b -> enviar("apagar")).bounds(rx + 79, y + 134, 75, 18).build();
        ap.active = minha;
        addRenderableWidget(ap);

        // ---- embaixo: papel, chunk, concluir ----
        int by = y + H - 30;
        int bx = x + 10;
        if (dados.tipo() == 2) {
            addRenderableWidget(Button.builder(Component.translatable(central ? "rede.lanterna.papel.central" : "rede.lanterna.papel.ponto"), b -> {
                central = !central;
                enviar("salvar");
            }).bounds(bx, by, 120, 20).build());
            bx += 124;
        }
        addRenderableWidget(Button.builder(Component.translatable(carregar ? "rede.lanterna.chunk.sim" : "rede.lanterna.chunk.nao"), b -> {
            carregar = !carregar;
            enviar("salvar");
        }).bounds(bx, by, dados.tipo() == 2 ? 120 : 244, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(x + W - 76, by, 66, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int x = x0(), y = y0();
        com.lanterna.client.ui.EstiloOa.painel(g, x, y, W, H, com.lanterna.client.ui.EstiloOa.cor(), 1f);
        g.drawCenteredString(font, title, width / 2, y + 8, 0xFFE070);
        Component atual = dados.nome().isEmpty() ? Component.translatable("rede.lanterna.atual_nenhuma")
                : Component.translatable("rede.lanterna.atual", dados.nome());
        g.drawCenteredString(font, atual, width / 2, y + 21, dados.nome().isEmpty() ? 0x9AA6A0 : 0x8CFFB8);
        g.drawString(font, Component.translatable("rede.lanterna.lista"), x + 12, y + 34, 0xBFD8CC);
        if (dados.redes().isEmpty()) g.drawString(font, Component.translatable("rede.lanterna.lista_vazia"), x + 12, y + 50, 0x7F8C86);
        g.drawString(font, Component.translatable("rede.lanterna.nome"), x + 166, y + 44, 0xBFD8CC);
        g.drawString(font, Component.translatable("rede.lanterna.senha"), x + 166, y + 78, 0xBFD8CC);
        g.fill(x + 160, y + 34, x + 161, y + H - 38, 0x40FFFFFF);
        super.render(g, mx, my, pt);
        int ty = y + 158;
        for (var linha : font.split(info, 154)) {
            g.drawString(font, linha, x + 166, ty, 0xDDDDDD);
            ty += 10;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
