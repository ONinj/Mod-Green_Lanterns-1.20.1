package com.lanterna.client.juramento;

import com.lanterna.client.hud.Hud;
import com.lanterna.juramento.Juramento;
import com.lanterna.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * A tela do juramento: os versos aparecem e o jogador recita em voz alta. Cada palavra só acende enquanto o microfone
 * capta a voz por tempo suficiente para dizê-la (palavras longas pedem mais tempo). Funciona em português e inglês
 * (o texto vem do idioma do jogo).
 *
 * Sem microfone ou sem vontade de falar: TAB troca para o modo escrito, em que o jogador digita cada palavra (sem
 * precisar de acento, maiúscula ou pontuação). Errou a letra, a palavra recomeça.
 */
public class JuramentoScreen extends Screen {
    private final String tipo, tropa;
    private final int cor;
    private final List<List<String>> versos = new ArrayList<>();
    private int verso, palavra;
    private float progresso;
    private long ultimo = System.currentTimeMillis();
    private long fim = -1;
    private float brilho;
    private int total;
    /** Modo escrito: digitar as palavras em vez de falar. */
    private boolean escrito;
    private final StringBuilder digitado = new StringBuilder();
    private long erro;
    /** Teste automático: fala sozinho. */
    public static boolean autoFalar;
    /** 0.59.1: o juramento contra o frenesi (10 s, só os dois primeiros versos; 20 s escrevendo). */
    private final boolean frenesi;
    private final long inicio = System.currentTimeMillis();
    private boolean perdeu;

    public static void abrir(String tipo, String tropa, int cor) {
        Minecraft.getInstance().setScreen(new JuramentoScreen(tipo, tropa, cor));
    }

    private JuramentoScreen(String tipo, String tropa, int cor) {
        super(Component.translatable(tipo.equals(com.lanterna.emocao.Instabilidade.TIPO) ? "emocao.lanterna.titulo_frenesi"
                : tipo.equals(Juramento.FONTE) ? "juramento.lanterna.titulo_fonte" : "juramento.lanterna.titulo"));
        this.tipo = tipo;
        this.tropa = tropa;
        this.cor = cor;
        this.frenesi = tipo.equals(com.lanterna.emocao.Instabilidade.TIPO);
        String base = tipo.equals(Juramento.FONTE) ? "juramento.lanterna." : "juramento_anel.lanterna.";
        for (int i = 1; i <= (frenesi ? 2 : 4); i++) {
            String linha = I18n.get(base + tropa + "." + i);
            List<String> ws = new ArrayList<>();
            for (String w : linha.trim().split("\\s+")) if (!w.isEmpty()) ws.add(w);
            versos.add(ws);
            total += ws.size();
        }
    }

    @Override
    protected void init() {
        Microfone.ligar();
    }

    @Override
    public void removed() {
        Microfone.desligar();
        if (fim < 0) ModNetwork.sendToServer(new Juramento.Feito(tipo, tropa, -1));
    }

    /** Tempo de fala para dizer a palavra (s): letras contam, pontuação não. */
    private static float tempo(String w) {
        int letras = 0;
        for (char c : w.toCharArray()) if (Character.isLetterOrDigit(c)) letras++;
        return Mth.clamp(0.16f + 0.055f * letras, 0.2f, 0.7f);
    }

    private boolean falando() {
        if (autoFalar) Microfone.simular();
        if (Microfone.falando()) return true;
        // sem microfone nenhum: segurar espaço (e falar) continua
        return !Microfone.disponivel() && GLFW.glfwGetKey(Minecraft.getInstance().getWindow().getWindow(), GLFW.GLFW_KEY_SPACE) == GLFW.GLFW_PRESS;
    }

    /** Só letras e números, sem acento e em minúsculas. */
    static String limpo(String w) {
        String n = java.text.Normalizer.normalize(w, java.text.Normalizer.Form.NFD);
        StringBuilder b = new StringBuilder();
        for (char c : n.toCharArray()) if (Character.isLetterOrDigit(c)) b.append(Character.toLowerCase(c));
        return b.toString();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_TAB && fim < 0) {
            escrito = !escrito;
            digitado.setLength(0);
            progresso = 0;
            return true;
        }
        if (escrito && key == GLFW.GLFW_KEY_BACKSPACE && digitado.length() > 0) {
            digitado.setLength(digitado.length() - 1);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean charTyped(char ch, int mods) {
        if (!escrito || fim >= 0 || verso >= versos.size()) return super.charTyped(ch, mods);
        String c = limpo(String.valueOf(ch));
        if (c.isEmpty()) return true;   // espaço e pontuação não contam
        String alvo = limpo(versos.get(verso).get(palavra));
        String tentativa = digitado + c;
        if (alvo.startsWith(tentativa)) {
            digitado.append(c);
            if (tentativa.equals(alvo)) { digitado.setLength(0); avancar(System.currentTimeMillis()); }
        } else {
            digitado.setLength(0);
            erro = System.currentTimeMillis();
            if (minecraft != null && minecraft.player != null) minecraft.player.playSound(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6f, 0.6f);
        }
        return true;
    }

    /** Próxima palavra (falada ou escrita). */
    private void avancar(long agora) {
        List<String> ws = versos.get(verso);
        progresso = 0;
        brilho = 1;
        palavra++;
        if (palavra >= ws.size()) {
            palavra = 0;
            verso++;
            if (minecraft != null && minecraft.player != null) minecraft.player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.9f, 0.8f + verso * 0.15f);
            if (verso >= versos.size()) {
                fim = agora;
                ModNetwork.sendToServer(new Juramento.Feito(tipo, tropa, total));
                if (minecraft != null && minecraft.player != null) minecraft.player.playSound(SoundEvents.BEACON_ACTIVATE, 1f, 1.2f);
            }
        }
    }

    /** Quanto tempo o juramento contra o frenesi dá (ms). */
    private long prazo() { return escrito ? 20000 : 10000; }

    @Override
    public void tick() {
        long agora = System.currentTimeMillis();
        float dt = Math.min(0.1f, (agora - ultimo) / 1000f);
        ultimo = agora;
        brilho = Math.max(0, brilho - 0.08f);
        if (fim >= 0) {
            if (agora - fim > (frenesi ? 1400 : 2600)) onClose();
            return;
        }
        if (frenesi && agora - inicio > prazo()) {
            // o tempo acabou: a emoção toma conta
            perdeu = true;
            fim = agora;
            ModNetwork.sendToServer(new Juramento.Feito(tipo, tropa, 0));
            if (minecraft != null && minecraft.player != null) minecraft.player.playSound(SoundEvents.RAVAGER_ROAR, 0.8f, 0.8f);
            return;
        }
        if (verso >= versos.size()) return;
        if (escrito) return;
        List<String> ws = versos.get(verso);
        if (falando()) progresso += dt;
        if (progresso >= tempo(ws.get(palavra))) avancar(agora);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        // fundo escuro com um brilho da cor da Tropa vindo de baixo
        com.lanterna.client.ui.EstiloOa.fundo(g, width, height, com.lanterna.client.ui.EstiloOa.Variante.BATERIA);
        g.fillGradient(0, height / 2, width, height, 0, Hud.argb(cor, 0x20 + (int) (brilho * 40)));
        int w = Math.min(width - 40, 420), x = (width - w) / 2;
        int h = 210, y = Math.max(10, (height - h) / 2);
        Hud.panel(g, x, y, w, h, cor, 0.95f);
        Hud.textCenter(g, Hud.title(title.copy()), width / 2, y + 10, Hud.argb(cor, 255));
        Hud.wrapped(g, Hud.body(Component.translatable(frenesi ? "emocao.lanterna.instrucao" : "juramento.lanterna.instrucao")), x + 12, y + 26, w - 24, 0xFFB8C4CC, 10);
        if (frenesi) {
            // o tempo que falta, numa barra que treme quando está acabando
            float resta = fim >= 0 ? 0 : Mth.clamp(1 - (System.currentTimeMillis() - inicio) / (float) prazo(), 0, 1);
            int bw = w - 24, tremor = resta < 0.3f ? (int) (Math.sin(System.currentTimeMillis() / 40.0) * 2) : 0;
            g.fill(x + 12 + tremor, y + h - 52, x + 12 + bw + tremor, y + h - 48, 0x60000000);
            g.fill(x + 12 + tremor, y + h - 52, x + 12 + (int) (bw * resta) + tremor, y + h - 48, resta < 0.3f ? 0xFFFF4040 : Hud.argb(cor, 255));
        }
        // versos, palavra por palavra
        int ly = y + 54;
        for (int v = 0; v < versos.size(); v++) {
            List<String> ws = versos.get(v);
            int larg = 0;
            for (String s : ws) larg += font.width(s) + font.width(" ");
            int px = width / 2 - larg / 2;
            for (int i = 0; i < ws.size(); i++) {
                String s = ws.get(i);
                boolean dita = v < verso || (v == verso && i < palavra) || fim >= 0;
                boolean atual = v == verso && i == palavra && fim < 0;
                int c = dita ? Hud.argb(cor, 255) : atual ? 0xFFFFFFFF : v == verso ? 0xFF8A949C : 0xFF4A5258;
                if (atual) {
                    float f = escrito ? Mth.clamp(digitado.length() / (float) Math.max(1, limpo(s).length()), 0, 1) : Mth.clamp(progresso / tempo(s), 0, 1);
                    if (escrito && System.currentTimeMillis() - erro < 300) g.fill(px - 2, ly - 2, px + font.width(s) + 1, ly + 10, 0x80FF3030);
                    g.fill(px - 1, ly + 10, px + (int) (font.width(s) * f), ly + 11, Hud.argb(cor, 255));
                    g.fill(px - 2, ly - 2, px + font.width(s) + 1, ly + 10, Hud.argb(cor, 40 + (int) (40 * Math.sin(System.currentTimeMillis() / 150.0))));
                }
                g.drawString(font, s, px, ly, c, dita);
                px += font.width(s) + font.width(" ");
            }
            ly += 22;
        }
        // medidor do microfone
        int my0 = y + h - 34;
        boolean fala = !escrito && (Microfone.falando() || autoFalar);
        float nv = autoFalar ? 0.6f : Microfone.nivel();
        int barras = 24;
        for (int i = 0; i < barras; i++) {
            float lim = (i + 1) / (float) barras;
            int bh = 3 + i / 3;
            int bx = width / 2 - barras * 3 + i * 6;
            g.fill(bx, my0 + 12 - bh, bx + 4, my0 + 12, nv * 1.6f >= lim ? Hud.argb(cor, 255) : 0x40FFFFFF);
        }
        Component estado;
        if (fim >= 0 && perdeu) estado = Component.translatable("emocao.lanterna.perdeu");
        else if (fim >= 0) estado = Component.translatable(frenesi ? "emocao.lanterna.controlou" : "juramento.lanterna.feito");
        else if (escrito) estado = Component.translatable("juramento.lanterna.escrevendo", digitado.toString());
        else if (!Microfone.disponivel() && Microfone.falhou()) estado = Component.translatable("juramento.lanterna.sem_microfone");
        else estado = Component.translatable(fala ? "juramento.lanterna.ouvindo" : "juramento.lanterna.silencio");
        Hud.textCenter(g, Hud.body(estado), width / 2, my0 + 16, fala || fim >= 0 ? Hud.argb(cor, 255) : 0xFFB8C4CC);
        if (Microfone.svcConectado) Hud.textCenter(g, Hud.body(Component.translatable("juramento.lanterna.svc_ptt")), width / 2, y + h + 6, 0xFF8A949C);
        Hud.textCenter(g, Hud.body(Component.translatable(escrito ? "juramento.lanterna.tab_falar" : "juramento.lanterna.tab_escrever")), width / 2, y + h + 18, 0xFFC8D0D8);
        Hud.textCenter(g, Hud.body(Component.translatable("juramento.lanterna.sair")), width / 2, y + h + 30, 0xFF6A747C);
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return true;
    }
}
