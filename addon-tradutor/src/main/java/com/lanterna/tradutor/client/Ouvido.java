package com.lanterna.tradutor.client;

import com.google.gson.JsonParser;
import com.lanterna.tradutor.Config;
import com.lanterna.tradutor.Rede;
import com.lanterna.tradutor.TradutorMod;
import com.sun.jna.Pointer;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Escuta o microfone (o áudio que o Simple Voice Chat já capta quando você fala) e transforma em texto com o
 * Vosk, numa linha separada para não travar o jogo. Quando você para de falar, a frase vai para o servidor.
 */
public final class Ouvido {
    private static final LinkedBlockingQueue<short[]> FILA = new LinkedBlockingQueue<>(500);
    private static final long SILENCIO_MS = 800;   // parou de falar por 0,8 s = fim da frase
    private static Thread linha;

    /** Chamado pelo Simple Voice Chat com 20 ms de áudio do seu microfone (48 000 amostras por segundo). */
    public static void audio(short[] a) {
        if (a == null || !Config.ATIVO.get()) return;
        if (linha == null) iniciar();
        FILA.offer(a.clone());
    }

    private static synchronized void iniciar() {
        if (linha != null) return;
        linha = new Thread(Ouvido::rodar, "Lanterna Tradutor - Vosk");
        linha.setDaemon(true);
        linha.start();
    }

    private static void rodar() {
        Vosk.Lib lib = Vosk.lib();
        if (lib == null) { avisarErro(); return; }
        String idioma = null;
        Pointer modelo = null, rec = null;
        boolean temAudio = false;
        long ultimoAudio = 0;
        while (true) {
            try {
                short[] a = FILA.poll(100, TimeUnit.MILLISECONDS);
                String quer = Teclas.idiomaFala();
                if (!quer.equals(idioma)) {             // trocou o idioma: fecha o anterior e abre o novo
                    if (rec != null && temAudio) enviar(lib.vosk_recognizer_final_result(rec), idioma);
                    if (rec != null) lib.vosk_recognizer_free(rec);
                    if (modelo != null) lib.vosk_model_free(modelo);
                    rec = null; temAudio = false;
                    idioma = quer;
                    modelo = Vosk.modelo(idioma);
                    if (modelo != null) rec = lib.vosk_recognizer_new(modelo, 16000f);
                    else avisarErro();
                }
                if (rec == null) continue;
                if (a != null) {
                    short[] b = reduzir(a);
                    temAudio = true;
                    ultimoAudio = System.currentTimeMillis();
                    if (lib.vosk_recognizer_accept_waveform_s(rec, b, b.length) == 1) {
                        enviar(lib.vosk_recognizer_result(rec), idioma);
                        temAudio = false;
                    }
                } else if (temAudio && System.currentTimeMillis() - ultimoAudio > SILENCIO_MS) {
                    enviar(lib.vosk_recognizer_final_result(rec), idioma);
                    temAudio = false;
                }
            } catch (InterruptedException e) {
                return;
            } catch (Throwable t) {
                TradutorMod.LOGGER.error("Tradutor do Anel: erro no reconhecimento", t);
            }
        }
    }

    /** 48 000 -> 16 000 amostras por segundo (a média de cada 3). */
    private static short[] reduzir(short[] a) {
        short[] b = new short[a.length / 3];
        for (int i = 0; i < b.length; i++) b[i] = (short) ((a[3 * i] + a[3 * i + 1] + a[3 * i + 2]) / 3);
        return b;
    }

    private static void enviar(String json, String idioma) {
        if (json == null) return;
        String texto;
        try {
            texto = JsonParser.parseString(json).getAsJsonObject().get("text").getAsString().trim();
        } catch (Exception e) {
            return;
        }
        if (texto.isEmpty()) return;
        if (texto.length() > Rede.Fala.MAX) texto = texto.substring(0, Rede.Fala.MAX);
        String t = texto;
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.getConnection() == null || !Rede.CANAL.isRemotePresent(mc.getConnection().getConnection())) return;
            Rede.CANAL.sendToServer(new Rede.Fala(t, idioma));
            // você vê o que o anel entendeu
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
                    String.valueOf(Vosk.erro)).withStyle(ChatFormatting.RED), false);
        });
    }

    private Ouvido() {}
}
