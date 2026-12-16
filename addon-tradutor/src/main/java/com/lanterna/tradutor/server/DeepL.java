package com.lanterna.tradutor.server;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.lanterna.tradutor.Config;
import com.lanterna.tradutor.Idiomas;
import com.lanterna.tradutor.TradutorMod;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Fala com a API do DeepL. A chave do plano gratuito termina em ":fx" e usa o endereço api-free; a do plano pago
 * usa o endereço api. Guarda as últimas traduções para não gastar a cota com frases repetidas ("oi", "vem cá"...).
 */
public final class DeepL {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private static final Map<String, String> CACHE = new LinkedHashMap<>(256, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, String> e) { return size() > 500; }
    };
    private static volatile long avisado;
    private static volatile String falha = "";

    /** Por que a última tradução não saiu, como código (chave, 403, 456, 429, conexao, outro) para quem falou. */
    public static String motivoFalha() {
        return Config.CHAVE_DEEPL.get().trim().isEmpty() ? "chave" : falha;
    }

    public static CompletableFuture<String> traduzir(String texto, String de, String para) {
        String chave = Config.CHAVE_DEEPL.get().trim();
        if (chave.isEmpty()) return CompletableFuture.completedFuture(null);
        String k = de + ">" + Idiomas.deeplAlvo(para) + ":" + texto.toLowerCase();
        synchronized (CACHE) {
            String c = CACHE.get(k);
            if (c != null) return CompletableFuture.completedFuture(c);
        }
        String url = chave.endsWith(":fx") ? "https://api-free.deepl.com/v2/translate" : "https://api.deepl.com/v2/translate";
        String corpo = "text=" + URLEncoder.encode(texto, StandardCharsets.UTF_8)
                + (Idiomas.deeplOrigem(de) != null ? "&source_lang=" + Idiomas.deeplOrigem(de) : "")
                + "&target_lang=" + Idiomas.deeplAlvo(para);
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(8))
                .header("Authorization", "DeepL-Auth-Key " + chave)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(corpo))
                .build();
        return HTTP.sendAsync(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).thenApply(r -> {
            if (r.statusCode() != 200) {
                falha = switch (r.statusCode()) { case 403, 456, 429 -> String.valueOf(r.statusCode()); default -> "outro"; };
                avisar("DeepL respondeu " + r.statusCode() + motivo(r.statusCode()));
                return null;
            }
            JsonObject o = JsonParser.parseString(r.body()).getAsJsonObject();
            String t = o.getAsJsonArray("translations").get(0).getAsJsonObject().get("text").getAsString();
            synchronized (CACHE) { CACHE.put(k, t); }
            return t;
        }).exceptionally(e -> {
            falha = "conexao";
            avisar("não consegui falar com o DeepL: " + e.getMessage());
            return null;
        });
    }

    private static String motivo(int s) {
        return switch (s) {
            case 403 -> " (chave errada ou do plano errado)";
            case 456 -> " (a cota do mês acabou)";
            case 429 -> " (muitos pedidos ao mesmo tempo)";
            default -> "";
        };
    }

    /** Escreve o problema no log do servidor, no máximo uma vez por minuto. */
    private static void avisar(String s) {
        long agora = System.currentTimeMillis();
        if (agora - avisado < 60_000) return;
        avisado = agora;
        TradutorMod.LOGGER.warn("Tradutor do Anel: {}", s);
    }

    private DeepL() {}
}
