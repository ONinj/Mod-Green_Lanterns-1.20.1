package com.lanterna.tradutor.client;

import com.lanterna.tradutor.TradutorMod;
import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * O Vosk (reconhecimento de voz que roda no próprio PC, sem internet).
 *
 * Tudo que ele precisa vem dentro do .jar do complemento: a biblioteca do Vosk para Windows/Linux/Mac e os
 * "modelos" de cada idioma (os arquivos que ensinam o Vosk a entender português e inglês). Na primeira vez, eles
 * são copiados para a pasta .minecraft/lanterna_tradutor/ (nada é baixado da internet).
 */
public final class Vosk {
    /** As funções da biblioteca do Vosk que usamos. */
    public interface Lib extends Library {
        void vosk_set_log_level(int nivel);
        Pointer vosk_model_new(String pasta);
        void vosk_model_free(Pointer modelo);
        Pointer vosk_recognizer_new(Pointer modelo, float taxa);
        int vosk_recognizer_accept_waveform_s(Pointer rec, short[] dados, int n);
        String vosk_recognizer_result(Pointer rec);
        String vosk_recognizer_final_result(Pointer rec);
        void vosk_recognizer_reset(Pointer rec);
        void vosk_recognizer_free(Pointer rec);
    }

    private static final String RAIZ = "/lanterna_tradutor/";
    private static Lib lib;
    private static boolean tentou;
    public static String erro;

    public static Path pasta() {
        return FMLPaths.GAMEDIR.get().resolve("lanterna_tradutor");
    }

    /** Carrega a biblioteca (uma vez). null se não deu (o motivo fica em {@link #erro}). */
    public static synchronized Lib lib() {
        if (tentou) return lib;
        tentou = true;
        try {
            String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
            String plat; List<String> arquivos;
            if (os.contains("win")) {
                plat = "win32-x86-64";
                // a ordem importa: as três primeiras são usadas pela última
                arquivos = List.of("libwinpthread-1.dll", "libgcc_s_seh-1.dll", "libstdc++-6.dll", "libvosk.dll");
            } else if (os.contains("mac")) {
                plat = "darwin";
                arquivos = List.of("libvosk.dylib");
            } else {
                plat = "linux-x86-64";
                arquivos = List.of("libvosk.so");
            }
            Path destino = pasta().resolve("natives").resolve(plat);
            Files.createDirectories(destino);
            Path ultimo = null;
            for (String a : arquivos) {
                Path f = destino.resolve(a);
                copiar(RAIZ + "natives/" + plat + "/" + a, f);
                if (!a.equals(arquivos.get(arquivos.size() - 1))) System.load(f.toAbsolutePath().toString());
                ultimo = f;
            }
            lib = Native.load(ultimo.toAbsolutePath().toString(), Lib.class, Map.of(Library.OPTION_STRING_ENCODING, "UTF-8"));
            lib.vosk_set_log_level(-1);
        } catch (Throwable t) {
            erro = "biblioteca do Vosk: " + t;
            TradutorMod.LOGGER.error("Tradutor do Anel: não consegui carregar o Vosk", t);
            lib = null;
        }
        return lib;
    }

    /** Abre o modelo de um idioma ("pt" ou "en"). null se não deu. */
    public static Pointer modelo(String idioma) {
        Lib l = lib();
        if (l == null) return null;
        try {
            Path p = pasta().resolve("modelos").resolve(idioma);
            if (!Files.isRegularFile(p.resolve("pronto.txt"))) extrairModelo(idioma, p);
            Pointer m = l.vosk_model_new(p.toAbsolutePath().toString());
            if (m == null) erro = "modelo " + idioma + " não abriu (" + p + ")";
            return m;
        } catch (Throwable t) {
            erro = "modelo " + idioma + ": " + t;
            TradutorMod.LOGGER.error("Tradutor do Anel: não consegui abrir o modelo {}", idioma, t);
            return null;
        }
    }

    private static void copiar(String recurso, Path f) throws IOException {
        try (InputStream in = Vosk.class.getResourceAsStream(recurso)) {
            if (in == null) throw new IOException("falta no jar: " + recurso);
            byte[] dados = in.readAllBytes();
            if (Files.isRegularFile(f) && Files.size(f) == dados.length) return;
            Files.write(f, dados);
        }
    }

    /** Copia o modelo de dentro do jar (um .zip) para a pasta do jogo. */
    private static void extrairModelo(String idioma, Path destino) throws IOException {
        String recurso = RAIZ + "modelos/" + idioma + ".zip";
        try (InputStream in = Vosk.class.getResourceAsStream(recurso)) {
            if (in == null) throw new IOException("falta no jar: " + recurso);
            Files.createDirectories(destino);
            try (ZipInputStream z = new ZipInputStream(in)) {
                ZipEntry e;
                while ((e = z.getNextEntry()) != null) {
                    // o zip do Vosk tem uma pasta por fora (vosk-model-small-pt-0.3/...): ela é tirada
                    String nome = e.getName().replace('\\', '/');
                    int barra = nome.indexOf('/');
                    if (barra < 0) continue;
                    nome = nome.substring(barra + 1);
                    if (nome.isEmpty()) continue;
                    Path f = destino.resolve(nome).normalize();
                    if (!f.startsWith(destino)) continue;
                    if (e.isDirectory()) Files.createDirectories(f);
                    else {
                        Files.createDirectories(f.getParent());
                        Files.copy(z, f, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
            Files.writeString(destino.resolve("pronto.txt"), "ok");
        }
    }

    private Vosk() {}
}
