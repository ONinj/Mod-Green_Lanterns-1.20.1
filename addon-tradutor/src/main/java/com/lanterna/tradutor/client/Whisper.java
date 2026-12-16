package com.lanterna.tradutor.client;

import com.lanterna.tradutor.TradutorMod;
import io.github.givimad.whisperjni.WhisperContext;
import io.github.givimad.whisperjni.WhisperFullParams;
import io.github.givimad.whisperjni.WhisperJNI;
import io.github.givimad.whisperjni.WhisperSamplingStrategy;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

/**
 * O Whisper (reconhecimento de voz que roda no próprio PC, sem internet). Um só "modelo" entende português e inglês
 * (e muitos outros idiomas). Ele vem dentro do .jar do complemento e, na primeira vez, é copiado para a pasta
 * .minecraft/lanterna_tradutor/ (nada é baixado da internet).
 */
public final class Whisper {
    private static final String MODELO = "ggml-small-q5_1.bin";
    private static WhisperJNI jni;
    private static WhisperContext ctx;
    private static boolean tentou;
    public static String erro;

    /** Abre o Whisper (uma vez). false se não deu (o motivo fica em {@link #erro}). */
    public static synchronized boolean abrir() {
        if (tentou) return ctx != null;
        tentou = true;
        try {
            long t0 = System.currentTimeMillis();
            WhisperJNI.loadLibrary(s -> TradutorMod.LOGGER.debug("whisper: {}", s));
            WhisperJNI.setLibraryLogger(s -> {});
            jni = new WhisperJNI();
            Path f = FMLPaths.GAMEDIR.get().resolve("lanterna_tradutor").resolve("modelos").resolve(MODELO);
            copiar("/lanterna_tradutor/modelos/" + MODELO, f);
            ctx = jni.init(f);
            if (ctx == null) erro = "o modelo não abriu";
            // ao fechar o jogo, espera a frase que está sendo ouvida terminar (senão o jogo fecha com erro)
            Runtime.getRuntime().addShutdownHook(new Thread(() -> { synchronized (Whisper.class) { ctx = null; } }, "Tradutor - fechar Whisper"));
            if (ctx != null) net.minecraft.client.Minecraft.getInstance().execute(() -> {
                var mc = net.minecraft.client.Minecraft.getInstance();
                if (mc.player != null) mc.player.displayClientMessage(net.minecraft.network.chat.Component.translatable("tradutor.lanterna_tradutor.pronto")
                        .withStyle(net.minecraft.ChatFormatting.GREEN), false);
            });
            TradutorMod.LOGGER.info("Tradutor do Anel: Whisper pronto em {} ms ({})", System.currentTimeMillis() - t0, jni.getSystemInfo());
        } catch (Throwable t) {
            erro = String.valueOf(t);
            TradutorMod.LOGGER.error("Tradutor do Anel: não consegui abrir o Whisper", t);
            ctx = null;
        }
        return ctx != null;
    }

    /** Transforma o áudio (16 000 amostras por segundo, de -1 a 1) em texto no idioma pedido ("pt" ou "en"). */
    public static synchronized String ouvir(float[] audio, String idioma) {
        if (ctx == null) return "";
        WhisperFullParams p = new WhisperFullParams(WhisperSamplingStrategy.GREEDY);
        String w = com.lanterna.tradutor.Idiomas.whisper(idioma);
        p.language = w != null ? w : "auto";
        p.nThreads = Math.max(2, Math.min(6, Runtime.getRuntime().availableProcessors() / 2));
        // o Whisper sempre "olha" 30 segundos de áudio; aqui ele olha só o tamanho da frase (fica umas 5x mais rápido)
        float segundos = audio.length / 16000f;
        p.audioCtx = Math.max(384, Math.min(1500, Math.round(segundos * 50) + 128));
        p.noTimestamps = true;
        p.singleSegment = false;
        p.suppressBlank = true;
        p.suppressNonSpeechTokens = true;
        p.printProgress = false;
        p.printRealtime = false;
        p.printSpecial = false;
        p.printTimestamps = false;
        p.noContext = true;
        p.temperature = 0f;
        int r = jni.full(ctx, p, audio, audio.length);
        if (r != 0) return "";
        StringBuilder sb = new StringBuilder();
        int n = jni.fullNSegments(ctx);
        for (int i = 0; i < n; i++) sb.append(jni.fullGetSegmentText(ctx, i));
        return sb.toString().trim();
    }

    private static void copiar(String recurso, Path f) throws Exception {
        try (InputStream in = Whisper.class.getResourceAsStream(recurso)) {
            if (in == null) throw new IllegalStateException("falta no jar: " + recurso);
            long tamanho = in.available();
            if (Files.isRegularFile(f) && Files.size(f) > 100_000_000L && (tamanho <= 0 || Files.size(f) >= tamanho)) return;
            Files.createDirectories(f.getParent());
            Path tmp = f.resolveSibling(MODELO + ".tmp");
            Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
            Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private Whisper() {}
}
