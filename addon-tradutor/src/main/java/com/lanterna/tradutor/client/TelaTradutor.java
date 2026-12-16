package com.lanterna.tradutor.client;

import com.lanterna.tradutor.Config;
import com.lanterna.tradutor.Idiomas;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * 1.5.0: a tela do Tradutor do Anel (tecla ~). Liga e desliga o tradutor e escolhe dois idiomas, entre os mesmos
 * da lista de idiomas do Minecraft: o que você FALA (o anel ouve nesse idioma) e o que você LÊ (os balões dos
 * outros chegam traduzidos para ele). A lista rola com a roda do mouse.
 */
public class TelaTradutor extends Screen {
    private static final int COLUNAS = 3, BW = 128, BH = 18, ESP = 4;
    /** true = escolhendo o idioma da fala; false = o da leitura. */
    private static boolean abaFala = true;
    private static int rolagem;

    private record Opcao(String codigo, Component nome) {}
    private final List<Opcao> opcoes = new ArrayList<>();
    private int topoLista, linhasVisiveis;

    /**
     * Com o New Lanterns instalado, a tela usa o estilo dele (Cidadela de Oa): o fundo animado e os botões de vidro
     * ele já aplica sozinho; aqui só pegamos o painel de vidro e a cor da Tropa. Sem ele, um painel simples.
     */
    private static java.lang.reflect.Method oaPainel, oaCor;
    private static boolean procurouOa;

    private static void procurarOa() {
        if (procurouOa) return;
        procurouOa = true;
        try {
            Class<?> c = Class.forName("com.lanterna.client.ui.EstiloOa");
            oaPainel = c.getMethod("painel", GuiGraphics.class, int.class, int.class, int.class, int.class, int.class, float.class);
            oaCor = c.getMethod("cor");
        } catch (Throwable ignored) { oaPainel = null; oaCor = null; }
    }

    private static int corTropa() {
        procurarOa();
        try { if (oaCor != null) return (int) oaCor.invoke(null); } catch (Throwable ignored) {}
        return 0x3FBF6A;
    }

    public TelaTradutor() { super(Component.translatable("tradutor.lanterna_tradutor.tela.titulo")); }

    private int largura() { return COLUNAS * BW + (COLUNAS - 1) * ESP; }

    private void montarOpcoes() {
        opcoes.clear();
        opcoes.add(new Opcao("auto", Component.translatable("tradutor.lanterna_tradutor.tela.auto")));
        var todos = Minecraft.getInstance().getLanguageManager().getLanguages();
        java.util.Map<String, Integer> repetidos = new java.util.HashMap<>();
        todos.values().forEach(i -> repetidos.merge(i.name(), 1, Integer::sum));
        todos.forEach((codigo, info) -> {
            if (abaFala && !Idiomas.podeFalar(codigo)) return;
            // só o nome do idioma; o país só quando o idioma aparece mais de uma vez (Português Brasil/Portugal...)
            String nome = repetidos.getOrDefault(info.name(), 1) > 1 ? info.name() + " (" + info.region() + ")" : info.name();
            int max = BW - 10 - (abaFala ? 0 : 8);
            if (font.width(nome) > max) nome = font.plainSubstrByWidth(nome, max - font.width("…")) + "…";
            Component n = Component.literal(nome);
            if (!abaFala && !Idiomas.temTraducao(codigo)) n = n.copy().append(Component.literal(" *").withStyle(ChatFormatting.GOLD));
            opcoes.add(new Opcao(codigo, n));
        });
    }

    @Override
    protected void init() {
        clearWidgets();
        montarOpcoes();
        int x0 = (width - largura()) / 2;
        int y = 30;
        boolean ligado = Config.ATIVO.get();
        addRenderableWidget(Button.builder(Component.translatable(ligado ? "tradutor.lanterna_tradutor.tela.ligado" : "tradutor.lanterna_tradutor.tela.desligado")
                        .withStyle(ligado ? ChatFormatting.GREEN : ChatFormatting.RED),
                b -> { Config.ATIVO.set(!Config.ATIVO.get()); init(); }).bounds(x0, y, largura(), 20).build());
        y += 26;
        int meia = (largura() - ESP) / 2;
        addRenderableWidget(Button.builder(aba(true), b -> { abaFala = true; rolagem = 0; init(); }).bounds(x0, y, meia, 20).build()).active = !abaFala;
        addRenderableWidget(Button.builder(aba(false), b -> { abaFala = false; rolagem = 0; init(); }).bounds(x0 + meia + ESP, y, meia, 20).build()).active = abaFala;
        y += 36;
        topoLista = y;

        int fim = height - 52;
        linhasVisiveis = Math.max(1, (fim - topoLista) / (BH + ESP));
        int linhas = (opcoes.size() + COLUNAS - 1) / COLUNAS;
        rolagem = Mth.clamp(rolagem, 0, Math.max(0, linhas - linhasVisiveis));

        String escolhido = abaFala ? Config.IDIOMA_FALA.get() : Config.IDIOMA_LEITURA.get();
        if (!"auto".equalsIgnoreCase(escolhido)) escolhido = Idiomas.normalizar(escolhido);
        for (int n = 0; n < opcoes.size(); n++) {
            int lin = n / COLUNAS - rolagem, col = n % COLUNAS;
            if (lin < 0 || lin >= linhasVisiveis) continue;
            Opcao o = opcoes.get(n);
            boolean sel = o.codigo.equalsIgnoreCase(escolhido);
            Button b = Button.builder(sel ? Component.literal("▶ ").append(o.nome) : o.nome, x -> escolher(o.codigo))
                    .bounds(x0 + col * (BW + ESP), topoLista + lin * (BH + ESP), BW, BH).build();
            b.active = !sel;
            addRenderableWidget(b);
        }

        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds((width - 120) / 2, height - 28, 120, 20).build());
    }

    private Component aba(boolean fala) {
        String atual = Teclas.nome(fala ? Teclas.idiomaFala() : Teclas.idiomaLeitura());
        return Component.translatable(fala ? "tradutor.lanterna_tradutor.tela.fala" : "tradutor.lanterna_tradutor.tela.leitura", atual);
    }

    private void escolher(String codigo) {
        if (abaFala) Teclas.definirFala(codigo);
        else Config.IDIOMA_LEITURA.set(codigo);
        init();
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double d) {
        int antes = rolagem;
        rolagem -= (int) Math.signum(d);
        int linhas = (opcoes.size() + COLUNAS - 1) / COLUNAS;
        rolagem = Mth.clamp(rolagem, 0, Math.max(0, linhas - linhasVisiveis));
        if (rolagem != antes) init();
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int x0 = (width - largura()) / 2;
        procurarOa();
        int cor = corTropa();
        boolean desenhou = false;
        if (oaPainel != null) try {
            oaPainel.invoke(null, g, x0 - 10, 8, largura() + 20, height - 42, cor, 1f);
            desenhou = true;
        } catch (Throwable ignored) {}
        if (!desenhou) {
            g.fill(x0 - 8, 8, x0 + largura() + 8, height - 34, 0xF2081410);
            g.renderOutline(x0 - 8, 8, largura() + 16, height - 42, 0xFF000000 | cor);
        }
        int claro = 0xFF000000 | mistura(cor, 0xFFFFFF, 0.45f);
        g.drawCenteredString(font, title, width / 2, 15, claro);
        g.fill(width / 2 - 60, 26, width / 2 + 60, 27, 0x60000000 | (cor & 0xFFFFFF));
        g.drawCenteredString(font, Component.translatable(abaFala ? "tradutor.lanterna_tradutor.tela.dica_fala" : "tradutor.lanterna_tradutor.tela.dica_leitura"),
                width / 2, topoLista - 13, 0xA0B8AC);
        super.render(g, mx, my, pt);
        // barra de rolagem
        int linhas = (opcoes.size() + COLUNAS - 1) / COLUNAS;
        if (linhas > linhasVisiveis) {
            int corBarra = 0xFF000000 | corTropa();
            int xb = x0 + largura() + 3, alto = linhasVisiveis * (BH + ESP) - ESP;
            int barra = Math.max(12, alto * linhasVisiveis / linhas);
            int yb = topoLista + (alto - barra) * rolagem / (linhas - linhasVisiveis);
            g.fill(xb, topoLista, xb + 3, topoLista + alto, 0x40FFFFFF);
            g.fill(xb, yb, xb + 3, yb + barra, corBarra);
        }
        if (!abaFala) g.drawCenteredString(font, Component.translatable("tradutor.lanterna_tradutor.tela.sem_deepl"), width / 2, height - 46, 0xC8A040);
    }

    private static int mistura(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int gr = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (gr << 8) | bl;
    }

    @Override
    public void onClose() {
        Minecraft mc = Minecraft.getInstance();
        super.onClose();
        if (mc.player != null) Teclas.Eventos.avisar(mc);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
