package com.lanterna.tradutor.client;

import com.lanterna.tradutor.Config;
import com.lanterna.tradutor.Rede;
import com.lanterna.tradutor.TradutorMod;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Escuta o microfone (o áudio que o Simple Voice Chat já capta quando você fala), junta a frase inteira e, quando
 * você para de falar, o Whisper transforma em texto numa linha separada (para não travar o jogo). O texto vai
 * para o servidor, que traduz.
 */
public final class Ouvido {
    private static final LinkedBlockingQueue<short[]> FILA = new LinkedBlockingQueue<>(1000);
    private static final long SILENCIO_MS = 700;        // parou de falar por 0,7 s = fim da frase
    private static final int MAX = 16000 * 15;           // no máximo 15 s por frase
    private static final int MIN = 16000 * 4 / 10;       // menos de 0,4 s não é frase
    private static Thread linha;
    private static final Reamostrador REAMOSTRA = new Reamostrador();

    /** Chamado pelo Simple Voice Chat com 20 ms de áudio do seu microfone (48 000 amostras por segundo). */
    /** 1.3.1: quantos pedaços de áudio do microfone chegaram (para o aviso). */
    public static volatile long recebidos;
    /** 1.3.1: o Simple Voice Chat achou o tradutor (fica aqui, e não no plugin, para não carregar as classes do voice chat sem ele). */
    public static volatile boolean vozAchada;

    public static void audio(short[] a) {
        if (a == null || !Config.ATIVO.get()) return;
        recebidos++;
        if (linha == null) iniciar();
        FILA.offer(a.clone());
    }

    private static synchronized void iniciar() {
        if (linha != null) return;
        linha = new Thread(Ouvido::rodar, "Lanterna Tradutor - Whisper");
        linha.setDaemon(true);
        linha.setPriority(Thread.MIN_PRIORITY);
        linha.start();
    }

    private static void rodar() {
        if (!Whisper.abrir()) { avisarErro(); return; }
        float[] frase = new float[MAX];
        int n = 0;
        long ultimo = 0;
        while (true) {
            try {
                short[] a = FILA.poll(100, TimeUnit.MILLISECONDS);
                if (a != null) {
                    for (short s : REAMOSTRA.reduzir(a)) if (n < MAX) frase[n++] = s / 32768f;
                    ultimo = System.currentTimeMillis();
                    if (n < MAX) continue;
                } else if (n == 0 || System.currentTimeMillis() - ultimo < SILENCIO_MS) continue;
                // fim da frase
                float[] audio = java.util.Arrays.copyOf(frase, n);
                n = 0;
                if (audio.length < MIN || volume(audio) < 0.01) continue;
                String idioma = Teclas.idiomaFala();
                long t0 = System.currentTimeMillis();
                String texto = limpar(Whisper.ouvir(audio, idioma));
                TradutorMod.LOGGER.debug("Tradutor: {} s de fala em {} ms: {}", audio.length / 16000f, System.currentTimeMillis() - t0, texto);
                if (!texto.isEmpty()) enviar(texto, idioma);
            } catch (InterruptedException e) {
                return;
            } catch (Throwable t) {
                TradutorMod.LOGGER.error("Tradutor do Anel: erro no reconhecimento", t);
            }
        }
    }

    private static double volume(float[] a) {
        double s = 0;
        for (float v : a) s += v * v;
        return Math.sqrt(s / a.length);
    }

    /**
     * O Whisper às vezes "inventa" frases quando só ouve barulho (coisas que aparecem no fim de vídeos). Essas são
     * jogadas fora.
     */
    private static final String[] INVENTADAS = {
            "amara.org", "legendas pela comunidade", "legenda adriana", "obrigado por assistir", "inscreva-se",
            "thanks for watching", "thank you for watching", "subscribe", "subtitles by", "[música]", "[music]",
            "(música)", "(music)", "[risos]", "[aplausos]", "[applause]"};

    static String limpar(String t) {
        if (t == null) return "";
        t = t.replaceAll("\\s+", " ").trim();
        String b = t.toLowerCase(Locale.ROOT);
        for (String s : INVENTADAS) if (b.contains(s)) return "";
        if (b.matches("[\\p{Punct}\\s]*")) return "";
        if (b.replaceAll("[^\\p{L}]", "").length() <= 2) return "";      // "e", "oh", "ah": barulho, não frase
        if (b.equals("obrigado.") || b.equals("obrigada.") || b.equals("thank you.") || b.equals("you")) return "";
        if (t.startsWith("[") && t.endsWith("]") || t.startsWith("(") && t.endsWith(")")) return "";
        return t.length() > Rede.Fala.MAX ? t.substring(0, Rede.Fala.MAX) : t;
    }

    private static void enviar(String t, String idioma) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.getConnection() == null) return;
            if (!Rede.CANAL.isRemotePresent(mc.getConnection().getConnection())) {
                // 1.3.1: o servidor não tem o tradutor: mostra o que entendeu e avisa por que não vai balão
                mc.gui.setOverlayMessage(Component.literal("[" + idioma.toUpperCase() + "] " + t + "  ").withStyle(ChatFormatting.GRAY)
                        .append(Component.translatable("tradutor.lanterna_tradutor.sem_servidor").withStyle(ChatFormatting.RED)), false);
                return;
            }
            Rede.CANAL.sendToServer(new Rede.Fala(t, idioma));
            // você vê na hora o que o anel entendeu (a tradução chega logo depois, no chat)
            mc.gui.setOverlayMessage(Component.literal("[" + idioma.toUpperCase() + "] " + t).withStyle(ChatFormatting.GRAY), false);
        });
    }

    private static volatile boolean avisou;

    private static void avisarErro() {
        if (avisou) return;
        avisou = true;
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.player != null) mc.player.displayClientMessage(Component.translatable("tradutor.lanterna_tradutor.erro",
                    String.valueOf(Whisper.erro)).withStyle(ChatFormatting.RED), false);
        });
    }

    private Ouvido() {}
}
