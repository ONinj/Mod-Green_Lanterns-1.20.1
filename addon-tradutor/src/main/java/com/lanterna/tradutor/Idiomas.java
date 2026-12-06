package com.lanterna.tradutor;

/** Os idiomas que o tradutor entende (por enquanto português e inglês). */
public final class Idiomas {
    public static final String PT = "pt", EN = "en";

    /** "pt" ou "en" a partir de qualquer código ("pt_br", "en_us", "PT"...). Outros idiomas viram inglês. */
    public static String normalizar(String s) {
        return s != null && s.toLowerCase().startsWith("pt") ? PT : EN;
    }

    /** Código do DeepL para traduzir PARA este idioma. */
    public static String deeplAlvo(String i) { return PT.equals(i) ? "PT-BR" : "EN-US"; }

    /** Código do DeepL para traduzir DESTE idioma. */
    public static String deeplOrigem(String i) { return PT.equals(i) ? "PT" : "EN"; }

    private Idiomas() {}
}
