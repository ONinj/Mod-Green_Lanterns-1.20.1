package com.lanterna.tradutor.client;

/**
 * Passa o áudio do Voice Chat (48 000 amostras por segundo) para o que o Whisper espera (16 000), cortando antes os
 * sons agudos que ele não usa (filtro passa-baixa). Sem esse corte, os agudos "dobram" para dentro da voz e
 * atrapalham o reconhecimento. Também ajusta o volume: microfone baixo demais vira chiado para o reconhecimento.
 */
final class Reamostrador {
    private static final int TAPS = 63;
    private static final double[] H = new double[TAPS];
    static {
        double fc = 7000.0 / 48000.0, soma = 0;   // corta acima de 7 kHz
        int m = TAPS - 1;
        for (int n = 0; n < TAPS; n++) {
            double x = n - m / 2.0;
            double sinc = x == 0 ? 2 * fc : Math.sin(2 * Math.PI * fc * x) / (Math.PI * x);
            double janela = 0.42 - 0.5 * Math.cos(2 * Math.PI * n / m) + 0.08 * Math.cos(4 * Math.PI * n / m);   // Blackman
            H[n] = sinc * janela;
            soma += H[n];
        }
        for (int n = 0; n < TAPS; n++) H[n] /= soma;
    }

    private final double[] hist = new double[TAPS - 1];   // o fim do pedaço anterior (o filtro precisa dele)
    private int fase;
    private double ganho = 1;

    short[] reduzir(short[] a) {
        int total = hist.length + a.length;
        double[] x = new double[total];
        System.arraycopy(hist, 0, x, 0, hist.length);
        for (int i = 0; i < a.length; i++) x[hist.length + i] = a[i];

        // volume: mira o pico em ~60% (sobe devagar até 4x, baixa na hora para não estourar)
        double pico = 0;
        for (short s : a) pico = Math.max(pico, Math.abs(s));
        if (pico > 300) {
            double alvo = Math.min(4, 20000 / pico);
            ganho = alvo < ganho ? alvo : ganho + (alvo - ganho) * 0.05;
        }

        short[] out = new short[(a.length + 2 - fase) / 3 + 1];
        int k = 0;
        for (int i = fase; i < a.length; i += 3) {
            double s = 0;
            for (int n = 0; n < TAPS; n++) s += H[n] * x[i + n];   // x[i + TAPS - 1] é a amostra a[i]
            s *= ganho;
            out[k++] = (short) Math.max(-32768, Math.min(32767, Math.round(s)));
        }
        fase = (fase + 3 * k) - a.length;
        System.arraycopy(x, total - hist.length, hist, 0, hist.length);
        return k == out.length ? out : java.util.Arrays.copyOf(out, k);
    }
}
