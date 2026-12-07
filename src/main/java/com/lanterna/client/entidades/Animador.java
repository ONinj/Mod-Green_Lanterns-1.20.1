package com.lanterna.client.entidades;

/**
 * 1.6.3: o estado de animação de uma entidade desenhada (vitrine, /lantern entity, a errante no espaço, a forma do
 * Arauto). Guarda:
 *  - o relógio próprio da animação, que anda mais rápido quando a entidade nada/voa (nado 0..1): as nadadeiras, asas e
 *    patas aceleram sem dar saltos;
 *  - a ação do momento: RUGIR (ergue a cabeça, abre a boca, abre asas/capuz/tentáculos e treme) ou ATACAR (recua e dá
 *    o bote para a frente de boca aberta).
 */
public final class Animador {
    public static final int RUGIR = 1, ATACAR = 2;
    public static final int DUR_RUGIR = 60, DUR_ATACAR = 20;

    private double fase = -1, ultimo;
    /** 0 = parada, 1 = nadando no máximo. */
    public float nado;
    private int acao;
    private float inicio = -1e9f;

    /** Começa uma ação (rugir ou atacar) agora. */
    public void agir(int tipo, float agora) { acao = tipo; inicio = agora; }

    public boolean agindo(float agora) {
        return acao != 0 && agora - inicio < (acao == RUGIR ? DUR_RUGIR : DUR_ATACAR);
    }

    /** O relógio da animação (anda 1 + 1,6×nado por tick de jogo). */
    public float tempo(float agora) {
        if (fase < 0) { fase = agora; ultimo = agora; }
        double dt = agora - ultimo;
        if (dt < 0 || dt > 40) dt = 0;
        fase += dt * (1 + nado * 1.6);
        ultimo = agora;
        return (float) fase;
    }

    /** Aplica ao desenho (Luz3D ou Pele3D) a força do rugido e do bote neste instante. */
    public void aplicar(Luz3D l, float agora) {
        l.nado = nado;
        l.rugido = 0; l.bote = 0;
        float d = agora - inicio;
        if (acao == RUGIR && d >= 0 && d < DUR_RUGIR) l.rugido = (float) (liso(d / 8.0) * liso((DUR_RUGIR - d) / 14.0));
        else if (acao == ATACAR && d >= 0 && d < DUR_ATACAR) {
            // recua (5 ticks), dá o bote (4 ticks), segura e volta
            if (d < 5) l.bote = (float) (-0.35 * liso(d / 5.0));
            else if (d < 9) l.bote = (float) (-0.35 + 1.35 * liso((d - 5) / 4.0));
            else l.bote = (float) liso((DUR_ATACAR - d) / 11.0);
        }
    }

    private static double liso(double x) {
        x = Math.max(0, Math.min(1, x));
        return x * x * (3 - 2 * x);
    }
}
