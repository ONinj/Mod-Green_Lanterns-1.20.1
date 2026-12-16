package com.lanterna.tradutor;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Os idiomas do tradutor. 1.5.0: são os mesmos idiomas da lista do Minecraft (os códigos do jogo, como "pt_br",
 * "es_mx", "ja_jp"). O reconhecimento de voz (Whisper, o mesmo modelo de antes, que já é multilíngue) entende uns
 * 100 idiomas, e o DeepL traduz uns 30; para ler num idioma que o DeepL não tem, a tradução chega em inglês.
 * Nada disso aumenta o tamanho do jar.
 */
public final class Idiomas {
    public static final String PT = "pt_br", EN = "en_us";

    /** Idiomas que o Whisper reconhece (códigos dele). */
    private static final Set<String> WHISPER = Set.of("af", "am", "ar", "as", "az", "ba", "be", "bg", "bn", "bo", "br", "bs",
            "ca", "cs", "cy", "da", "de", "el", "en", "es", "et", "eu", "fa", "fi", "fo", "fr", "gl", "gu", "ha", "haw", "he",
            "hi", "hr", "ht", "hu", "hy", "id", "is", "it", "ja", "jw", "ka", "kk", "km", "kn", "ko", "la", "lb", "ln", "lo",
            "lt", "lv", "mg", "mi", "mk", "ml", "mn", "mr", "ms", "mt", "my", "ne", "nl", "nn", "no", "oc", "pa", "pl", "ps",
            "pt", "ro", "ru", "sa", "sd", "si", "sk", "sl", "sn", "so", "sq", "sr", "su", "sv", "sw", "ta", "te", "tg", "th",
            "tk", "tl", "tr", "tt", "uk", "ur", "uz", "vi", "yi", "yo", "zh");

    /** Idiomas que o DeepL traduz (códigos de base). */
    private static final Set<String> DEEPL = Set.of("ar", "bg", "cs", "da", "de", "el", "en", "es", "et", "fi", "fr", "he",
            "hu", "id", "it", "ja", "ko", "lt", "lv", "nb", "nl", "pl", "pt", "ro", "ru", "sk", "sl", "sv", "th", "tr", "uk",
            "vi", "zh");

    /** Códigos curtos das versões antigas (1.4 e antes) para o código do jogo. */
    private static final Map<String, String> ANTIGOS = Map.of("pt", PT, "en", EN);

    /** Um código do jogo válido a partir de qualquer código ("pt_BR", "PT", "es_mx"...). Inválido vira inglês. */
    public static String normalizar(String s) {
        if (s == null) return EN;
        String c = s.trim().toLowerCase(Locale.ROOT);
        c = ANTIGOS.getOrDefault(c, c);
        if (c.isEmpty() || c.length() > 8 || !c.matches("[a-z_]+")) return EN;
        return c;
    }

    /** A parte do idioma, sem o país ("es_mx" -> "es"), já com os nomes que o Whisper e o DeepL usam. */
    static String base(String codigo) {
        String c = normalizar(codigo);
        int u = c.indexOf('_');
        String b = u > 0 ? c.substring(0, u) : c;
        return switch (b) {
            case "nb", "nn", "no" -> "no";
            case "fil" -> "tl";
            case "lzh" -> "zh";
            default -> b;
        };
    }

    /** O código do Whisper para ouvir neste idioma, ou null se ele não reconhece (ex.: Pirata, Klingon). */
    public static String whisper(String codigo) {
        String b = base(codigo);
        return WHISPER.contains(b) ? b : null;
    }

    public static boolean podeFalar(String codigo) { return whisper(codigo) != null; }

    private static String deeplBase(String codigo) {
        String b = base(codigo);
        if (b.equals("no")) b = "nb";
        return DEEPL.contains(b) ? b : null;
    }

    /** Se o DeepL traduz para este idioma (senão a tradução chega em inglês). */
    public static boolean temTraducao(String codigo) { return deeplBase(codigo) != null; }

    /** Código do DeepL para traduzir DESTE idioma, ou null (o DeepL descobre sozinho). */
    public static String deeplOrigem(String codigo) {
        String b = deeplBase(codigo);
        return b == null ? null : b.toUpperCase(Locale.ROOT);
    }

    /** Código do DeepL para traduzir PARA este idioma (inglês se o DeepL não tem esse idioma). */
    public static String deeplAlvo(String codigo) {
        String c = normalizar(codigo), b = deeplBase(c);
        if (b == null) return "EN-US";
        return switch (b) {
            case "pt" -> c.equals("pt_pt") ? "PT-PT" : "PT-BR";
            case "en" -> c.equals("en_gb") || c.equals("en_au") || c.equals("en_nz") || c.equals("en_ca") ? "EN-GB" : "EN-US";
            case "zh" -> c.equals("zh_tw") || c.equals("zh_hk") || c.equals("lzh") ? "ZH-HANT" : "ZH-HANS";
            default -> b.toUpperCase(Locale.ROOT);
        };
    }

    /** Se quem lê em "b" entende quem fala em "a" sem tradução (o mesmo idioma, mesmo de outro país). */
    public static boolean mesmo(String a, String b) {
        if (normalizar(a).equals(normalizar(b))) return true;
        if (!base(a).equals(base(b))) return false;
        return !base(a).equals("zh");    // chinês simplificado e tradicional são escritas diferentes
    }

    private Idiomas() {}
}
