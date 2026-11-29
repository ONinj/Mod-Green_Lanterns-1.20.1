package com.lanterna.client.entidades;

import com.lanterna.baterias.Tropa;
import net.minecraft.world.phys.Vec3;

import static com.lanterna.client.entidades.Luz3D.p;

/**
 * 0.60.6: as sete entidades emocionais em formas lisas de luz (substituem os modelos de cubos). Cada uma é um esqueleto
 * contínuo (coluna, membros, cauda) animado por conta, e coberto de tubos, esferas e membranas (Luz3D). Medidas em
 * blocos (o desenho ainda escala); a frente é -z.
 *   Íon: peixe de nadadeiras longas · Parallax: demônio-inseto de pé com cauda de serpente · Açougueiro: touro corcunda
 *   · Ofidiano: serpente coroada enrolada · Adara: ave de asas abertas · Prosélito: lula de tentáculos ·
 *   Predador: fera esquelética de cabeça alongada.
 */
public final class CriaturasLuz {
    static final double S = Math.PI * 2;

    static void desenhar(Tropa t, Luz3D l, float tempo) {
        double f = tempo / 20.0;
        switch (t) {
            case VERDE -> ion(l, f);
            case AMARELO -> parallax(l, f);
            case VERMELHO -> acougueiro(l, f);
            case LARANJA -> ofidiano(l, f);
            case AZUL -> adara(l, f);
            case INDIGO -> proselito(l, f);
            case VIOLETA -> predador(l, f);
        }
    }

    /** Uma linha de pontos de a até z, ondulando de lado (x) e para cima (y). */
    static Vec3[] linha(Vec3 a, Vec3 z, int n, double ondaX, double ondaY, double fase, double vel, double f) {
        Vec3[] p = new Vec3[n];
        for (int i = 0; i < n; i++) {
            double k = i / (double) (n - 1);
            Vec3 q = a.add(z.subtract(a).scale(k));
            double w = Math.sin(f * vel - k * fase);
            p[i] = q.add(ondaX * w * k, ondaY * Math.cos(f * vel * 0.8 - k * fase) * k, 0);
        }
        return p;
    }

    static double[] raios(int n, double... perfil) {
        double[] r = new double[n];
        for (int i = 0; i < n; i++) {
            double k = i / (double) (n - 1) * (perfil.length - 1);
            int j = Math.min(perfil.length - 2, (int) k);
            r[i] = perfil[j] + (perfil[j + 1] - perfil[j]) * (k - j);
        }
        return r;
    }

    /** Uma fita (nadadeira longa): duas linhas paralelas ondulando, unidas por membrana. */
    static void fita(Luz3D l, Vec3 raiz, Vec3 dir, Vec3 lado, double comp, double larg, double f, double fase) {
        int n = 9;
        Vec3[] a = new Vec3[n], z = new Vec3[n];
        for (int i = 0; i < n; i++) {
            double k = i / (double) (n - 1);
            double onda = Math.sin(f * 2.2 - k * 4 + fase) * k * comp * 0.18;
            Vec3 c = raiz.add(dir.scale(k * comp)).add(lado.cross(dir).normalize().scale(onda));
            double w = larg * (1 - k * 0.55);
            a[i] = c;
            z[i] = c.add(lado.scale(w));
        }
        l.membrana(a, z);
    }

    // ===================== Íon =====================
    static void ion(Luz3D l, double f) {
        int n = 11;
        Vec3[] col = linha(p(0, 0, -6), p(0, 0, 6), n, 0.9, 0.3, 2.2, 1.4, f);
        l.cadeia(col, raios(n, 2.0, 2.4, 2.3, 2.0, 1.6, 1.1, 0.7, 0.45));
        Vec3 h = col[0];
        // 0.61.4: cabeça de tubarão: o focinho comprido e pontudo, achatado, saindo do corpo
        Vec3[] focinho = {h, h.add(0, -0.1, -1.6), h.add(0, -0.25, -3.0), h.add(0, -0.35, -4.1), h.add(0, -0.4, -4.7)};
        l.cadeia(focinho, new double[]{2.3, 2.0, 1.4, 0.7, 0.2});
        // a boca em meia-lua por baixo, abrindo e fechando devagar, com as fileiras de dentes
        double abre = 0.25 + 0.2 * Math.sin(f * 1.6);
        l.bola(h.add(0, -1.75 - abre, -2.2), 1.35, 0.3, 0.9);               // o queixo
        for (int k = -4; k <= 4; k++) {
            double ang = k * 0.32;
            Vec3 d = h.add(Math.sin(ang) * 1.3, -1.2, -2.2 - Math.cos(ang) * 0.8);
            l.tubo(d, d.add(0, -0.55, 0), 0.13, 0.01);                       // dentes de cima
            Vec3 e = h.add(Math.sin(ang) * 1.15, -1.6 - abre, -2.2 - Math.cos(ang) * 0.7);
            l.tubo(e, e.add(0, 0.45, 0), 0.11, 0.01);                        // dentes de baixo
        }
        for (int s = -1; s <= 1; s += 2) {
            l.olho(h.add(s * 1.25, 0.35, -2.7), 0.28);                       // olhos pequenos, dos lados
            for (int g = 0; g < 5; g++) {                                    // as guelras
                Vec3 q = h.add(s * 2.05, -0.2, -0.4 + g * 0.45);
                l.tubo(q.add(0, 0.9, 0), q.add(0, -0.9, 0.1), 0.07, 0.07);
            }
            // nadadeiras peitorais em fita
            fita(l, col[2].add(s * 1.8, -0.8, 0), p(s * 0.6, -0.4, 1).normalize(), p(0, 0.4, 1).normalize(), 7, 2.4, f, s);
            fita(l, col[5].add(s * 1.0, -1.2, 0), p(s * 0.3, -0.7, 1).normalize(), p(0, 0.3, 1).normalize(), 5, 1.6, f, s + 1);
        }
        // a barbatana dorsal de tubarão: um triângulo alto e curvado para trás
        int nd = 7;
        Vec3[] base = new Vec3[nd], topo = new Vec3[nd];
        Vec3 ponta = col[3].add(0, 6.0, 2.2 + Math.sin(f * 1.4) * 0.3);
        for (int i = 0; i < nd; i++) {
            double k = i / (double) (nd - 1);
            base[i] = col[2].add(col[5].subtract(col[2]).scale(k)).add(0, 2.0 - k * 0.5, 0);
            topo[i] = base[i].add(ponta.subtract(base[i]).scale(0.95 - k * 0.25 * (1 - k)));
        }
        l.membrana(base, topo);
        // a cauda: quatro fitas longas
        for (int k = 0; k < 4; k++) {
            double a = (k - 1.5) * 0.45;
            fita(l, col[n - 1], p(Math.sin(a) * 0.4, Math.sin(a), 1).normalize(), p(0, 1, 0), 10, 1.8, f, k * 0.8);
        }
    }

    // ===================== Parallax =====================
    static void parallax(Luz3D l, double f) {
        // a cauda de serpente, enrolada por baixo e para trás
        int n = 16;
        Vec3[] cauda = new Vec3[n];
        for (int i = 0; i < n; i++) {
            double k = i / (double) (n - 1);
            double a = k * 4.2 + Math.sin(f * 0.9) * 0.3;
            cauda[i] = p(Math.sin(a) * (3.5 - k * 1.5) + Math.sin(f * 1.3 - k * 3) * 0.4, 6 - k * 6.5 + Math.sin(a * 0.5) * 0.6, 1 + k * 5 + Math.cos(a) * 1.5);
        }
        l.cadeia(cauda, raios(n, 1.8, 1.5, 1.1, 0.6, 0.2));
        // o tronco em anéis, subindo
        Vec3[] tronco = linha(p(0, 6, 0.6), p(0, 13, 0), 6, 0.3, 0, 1.2, 1.0, f);
        l.cadeia(tronco, raios(6, 1.6, 1.4, 1.6, 2.2, 2.4, 2.0));
        l.olho(tronco[4].add(0, 0, -2.2), 0.5);                           // o coração de luz no peito
        Vec3 pesc = tronco[5];
        Vec3 cab = pesc.add(0, 2.4, -0.8);
        l.bola(cab, 2.4, 2.1, 2.2);                                         // a cabeça enorme
        double boca = 0.6 + 0.4 * Math.sin(f * 3);
        l.bola(cab.add(0, -1.6 - boca * 0.4, -1.6), 2.0, 0.6, 1.5);        // o queixo, abrindo
        for (int k = -3; k <= 3; k++) {                                     // dentes
            Vec3 d = cab.add(k * 0.42, -0.7, -2.6 + Math.abs(k) * 0.15);
            l.tubo(d, d.add(0, -0.9, 0), 0.14, 0.01);
            Vec3 e = cab.add(k * 0.38, -2.0 - boca * 0.4, -2.4 + Math.abs(k) * 0.15);
            l.tubo(e, e.add(0, 0.8, 0), 0.12, 0.01);
        }
        for (int s = -1; s <= 1; s += 2) {
            l.olho(cab.add(s * 1.1, 0.5, -1.9), 0.35);
            // chifres-orelha
            l.cadeia(new Vec3[]{cab.add(s * 1.6, 1.4, 0), cab.add(s * 2.8, 3.0, 0.8), cab.add(s * 3.2, 4.6, 2.2)}, new double[]{0.5, 0.3, 0.05});
            // braço: ombro → cotovelo → pulso → três garras compridas
            double g = Math.sin(f * 1.4 + (s > 0 ? 0 : Math.PI));
            Vec3 ombro = tronco[4].add(s * 2.6, 0.4, 0);
            Vec3 cotovelo = ombro.add(s * 3.2, -1.5 + g, -1.8);
            Vec3 pulso = cotovelo.add(s * 1.2, 2.8 + g * 1.5, -3.0);
            l.cadeia(new Vec3[]{ombro, cotovelo, pulso}, new double[]{0.75, 0.55, 0.45});
            for (int k = -1; k <= 1; k++)
                l.cadeia(new Vec3[]{pulso, pulso.add(s * 0.4 + k * 0.6, 1.4, -1.0), pulso.add(s * 0.5 + k * 0.9, 2.2, -2.6)}, new double[]{0.25, 0.16, 0.02});
            // dois pares de asas de inseto, vibrando
            for (int par = 0; par < 2; par++) {
                double bate = Math.sin(f * 30 + par) * 0.25;
                Vec3 raiz = tronco[4 - par].add(s * 0.8, 0.5, 1.2);
                Vec3[] borda = new Vec3[7], base_ = new Vec3[7];
                for (int i = 0; i < 7; i++) {
                    double k = i / 6.0;
                    base_[i] = raiz.add(s * k * 0.6, 0, k * 0.4);
                    borda[i] = raiz.add(s * (2 + k * 5.5), (2.5 - par * 2.5) + Math.sin(k * Math.PI) * 2.2 + bate * 4, 2 + k * 2.5);
                }
                l.membrana(base_, borda);
            }
        }
    }

    // ===================== o Açougueiro =====================
    static void acougueiro(Luz3D l, double f) {
        double passo = f * 2.4;
        Vec3[] corpo = linha(p(0, 7.5, -4.5), p(0, 7, 5), 6, 0.2, 0.2, 1.0, 1.0, f);
        l.cadeia(corpo, raios(6, 3.6, 4.1, 3.8, 3.3, 3.0, 2.7));
        l.bola(corpo[1].add(0, 2.6, 0), 3.2, 2.6, 3.0);                   // a corcova enorme
        Vec3 cab = corpo[0].add(0, -1.6 + Math.sin(f * 2) * 0.3, -3.6);
        l.bola(cab, 2.0, 2.0, 2.3);
        l.bola(cab.add(0, -0.9, -1.8), 1.4, 1.1, 1.2);                     // o focinho
        double boca = 0.3 + 0.3 * Math.max(0, Math.sin(f * 2.6));
        l.bola(cab.add(0, -2.0 - boca, -1.2), 1.2, 0.5, 1.4);
        for (int s = -1; s <= 1; s += 2) {
            l.olho(cab.add(s * 1.0, 0.5, -1.9), 0.28);
            // chifres: saem para os lados e sobem curvando para trás
            Vec3[] ch = {cab.add(s * 1.5, 1.0, -0.4), cab.add(s * 4.0, 1.6, -0.8), cab.add(s * 6.0, 4.0, 0.6), cab.add(s * 6.4, 7.4, 2.6), cab.add(s * 5.6, 9.6, 4.6)};
            l.cadeia(ch, new double[]{0.85, 0.7, 0.5, 0.28, 0.04});
            // presas
            l.tubo(cab.add(s * 0.8, -1.9, -2.2), cab.add(s * 1.3, -4.2, -2.4), 0.3, 0.02);
            // patas: dianteira e traseira, coxa → joelho → casco
            for (int tr = 0; tr < 2; tr++) {
                Vec3 quadril = (tr == 0 ? corpo[1] : corpo[5]).add(s * 2.4, -1.4, 0);
                double a = passo + (tr == 0 ? 0 : Math.PI) + (s > 0 ? Math.PI : 0);
                Vec3 joelho = quadril.add(s * 0.5, -3.0, Math.sin(a) * 1.4 + (tr == 0 ? -0.4 : 0.6));
                Vec3 casco = joelho.add(0, -3.0 + Math.max(0, Math.sin(a + 1.2)) * 0.8, Math.sin(a + 1) * 1.0);
                l.cadeia(new Vec3[]{quadril, joelho, casco}, new double[]{tr == 0 ? 1.7 : 1.5, 1.0, 0.8});
                l.bola(casco.add(0, -0.2, -0.2), 0.95, 0.5, 1.1);
            }
        }
        l.cadeia(linha(corpo[5].add(0, 1, 1), corpo[5].add(0, -2.5, 6), 6, 1.4, 0.4, 2.5, 2.5, f), raios(6, 0.6, 0.15));
    }

    // ===================== Ofidiano =====================
    static void ofidiano(Luz3D l, double f) {
        int n = 34;
        Vec3[] c = new Vec3[n];
        for (int i = 0; i < n; i++) {
            double k = i / (double) (n - 1);
            double a = k * 9 + f * 0.8;
            // enrolada em laços largos que deslizam, a cabeça erguida
            c[i] = p(Math.sin(a) * (6 - k * 2.5), 1.5 + (1 - k) * 4 * Math.exp(-k * 6) + Math.cos(a * 0.5) * 1.5 * k, -8 + k * 16 + Math.cos(a) * 3 * k);
        }
        c[0] = c[1].add(0, 1.6, -1.8);
        l.cadeia(c, raios(n, 1.4, 1.7, 1.8, 1.7, 1.4, 1.0, 0.5, 0.12));
        Vec3 h = c[0];
        l.bola(h.add(0, 0.3, -1.0), 1.9, 1.4, 2.3);
        l.bola(h.add(0, -0.3, -2.8), 1.2, 0.8, 1.4);                       // o focinho de dragão
        for (int s = -1; s <= 1; s += 2) {
            l.olho(h.add(s * 1.05, 0.8, -1.8), 0.25);
            l.tubo(h.add(s * 0.6, -0.8, -3.4), h.add(s * 0.7, -2.0, -3.6), 0.22, 0.01);   // presas
            l.cadeia(linha(h.add(s * 1.0, -0.4, -3.5), h.add(s * 4.5, -1.5, -1.5), 6, 0.7, 0.5, 3, 2.5, f + s), raios(6, 0.12, 0.03));   // bigodes
        }
        // o capuz de espinhos (a coroa da Avareza)
        Vec3[] base_ = new Vec3[9], ponta = new Vec3[9];
        for (int i = 0; i < 9; i++) {
            double a = (i - 4) / 4.0 * 1.3;
            base_[i] = h.add(Math.sin(a) * 1.6, Math.cos(a) * 1.2 + 0.4, 0.6);
            ponta[i] = h.add(Math.sin(a) * 4.0, Math.cos(a) * 3.4 + 0.6, 1.6);
            l.tubo(base_[i], ponta[i].add(0, 0.6, 0), 0.22, 0.02);
        }
        l.membrana(base_, ponta);
        // a língua bifurcada
        Vec3 lg = h.add(0, -0.6, -3.8 - Math.max(0, Math.sin(f * 6)) * 1.5);
        l.tubo(h.add(0, -0.6, -3.4), lg, 0.08, 0.06);
        for (int s = -1; s <= 1; s += 2) l.tubo(lg, lg.add(s * 0.4, 0, -0.7), 0.06, 0.01);
    }

    // ===================== Adara =====================
    static void adara(Luz3D l, double f) {
        double bate = Math.sin(f * 2.6);
        Vec3 corpo = p(0, 6 + bate * 0.4, 0);
        l.bola(corpo, 2.0, 2.0, 3.6);
        Vec3[] pesc = {corpo.add(0, 1.2, -2.6), corpo.add(0, 2.4, -3.8), corpo.add(0, 3.0, -4.6)};
        l.cadeia(pesc, new double[]{1.2, 0.9, 0.8});
        Vec3 cab = pesc[2].add(0, 0.4, -0.8);
        l.bola(cab, 1.1, 1.05, 1.2);
        l.cadeia(new Vec3[]{cab.add(0, -0.1, -1.0), cab.add(0, -0.6, -2.4), cab.add(0, -1.2, -3.0)}, new double[]{0.45, 0.22, 0.02});   // o bico curvo
        for (int s = -1; s <= 1; s += 2) l.olho(cab.add(s * 0.7, 0.3, -0.6), 0.2);
        for (int k = 0; k < 4; k++) l.tubo(cab.add(0, 0.8, -0.2 + k * 0.3), cab.add(0, 2.2 - k * 0.2, 1.0 + k * 0.7), 0.15, 0.02);   // a crista
        // as asas: ombro → cotovelo → ponta, com as penas longas uma a uma
        for (int s = -1; s <= 1; s += 2) {
            Vec3 ombro = corpo.add(s * 1.4, 1.0, -1.0);
            Vec3 cot = ombro.add(s * 4.5, 2.2 + bate * 3.0, 0.6);
            Vec3 pnt = cot.add(s * 5.5, 0.6 + bate * 4.0, 2.0);
            l.cadeia(new Vec3[]{ombro, cot, pnt}, new double[]{0.55, 0.38, 0.15});
            Vec3[] a = new Vec3[10], z = new Vec3[10];
            for (int i = 0; i < 10; i++) {
                double k = i / 9.0;
                Vec3 q = k < 0.45 ? ombro.add(cot.subtract(ombro).scale(k / 0.45)) : cot.add(pnt.subtract(cot).scale((k - 0.45) / 0.55));
                a[i] = q;
                z[i] = q.add(s * k * 0.8, -0.4 - k * 0.6, 3.0 + Math.sin(k * Math.PI) * 2.5 + k * 1.5);
                l.tubo(q, z[i], 0.12, 0.03);   // a pena
            }
            l.membrana(a, z);
        }
        // o leque da cauda
        Vec3 rab = corpo.add(0, -0.2, 3.2);
        Vec3[] ra = new Vec3[9], rz = new Vec3[9];
        for (int i = 0; i < 9; i++) {
            double a = (i - 4) * 0.2;
            ra[i] = rab;
            rz[i] = rab.add(Math.sin(a) * 6, -0.6 + Math.sin(f * 2 + i) * 0.3, Math.cos(a) * 6);
            l.tubo(rab, rz[i], 0.12, 0.03);
        }
        l.membrana(ra, rz);
    }

    // ===================== o Prosélito =====================
    static void proselito(Luz3D l, double f) {
        Vec3 manto = p(0, 9 + Math.sin(f * 1.5) * 0.5, 0);
        l.bola(manto, 2.6, 4.6, 2.6);
        l.bola(manto.add(0, -4.0, 0), 2.2, 1.4, 2.2);
        for (int s = -1; s <= 1; s += 2) {
            l.olho(manto.add(s * 1.7, -3.4, -1.5), 0.55);
            // nadadeiras no alto do manto
            Vec3[] a = {manto.add(0, 3.0, 0), manto.add(0, 4.4, 0)}, z = {manto.add(s * 3.5, 2.4 + Math.sin(f * 4) * 0.6, 0.3), manto.add(s * 2.0, 5.0, 0.3)};
            l.membrana(a, z);
        }
        // oito tentáculos curvando, e dois longos de caça
        for (int j = 0; j < 10; j++) {
            boolean longo = j >= 8;
            double a = longo ? (j == 8 ? -0.4 : 0.4) - Math.PI / 2 : j * S / 8;
            int n = longo ? 12 : 9;
            Vec3[] t = new Vec3[n];
            Vec3 raiz = manto.add(Math.cos(a) * 1.6, -5.0, Math.sin(a) * 1.6);
            for (int i = 0; i < n; i++) {
                double k = i / (double) (n - 1);
                double curva = Math.sin(f * 1.6 - k * 3 + j) * (0.8 + k * 1.6);
                double alc = longo ? 9 : 6;
                t[i] = raiz.add(Math.cos(a) * k * alc * 0.5 + Math.cos(a + 1.57) * curva, -k * alc + k * k * (longo ? 1 : 2.5), Math.sin(a) * k * alc * 0.5 + Math.sin(a + 1.57) * curva);
            }
            l.cadeia(t, raios(n, 0.65, 0.4, 0.06));
        }
    }

    // ===================== o Predador =====================
    static void predador(Luz3D l, double f) {
        double passo = f * 2.0;
        Vec3[] esp = linha(p(0, 9, -4), p(0, 8.6, 5), 10, 0.3, 0.3, 1.5, 1.2, f);
        for (int i = 0; i < esp.length; i++) {
            l.bola(esp[i], 0.75);                                            // as vértebras
            if (i < esp.length - 1) l.tubo(esp[i], esp[i + 1], 0.4, 0.4);
            l.tubo(esp[i].add(0, 0.5, 0), esp[i].add(0, 2.2 - Math.abs(i - 3) * 0.15, 0.9), 0.22, 0.02);   // espinhos
            if (i >= 1 && i <= 6)                                             // as costelas curvas
                for (int s = -1; s <= 1; s += 2)
                    l.cadeia(new Vec3[]{esp[i], esp[i].add(s * 1.8, -1.0, 0.2), esp[i].add(s * 1.6, -2.8, 0.3), esp[i].add(s * 0.4, -3.4, 0.3)}, new double[]{0.2, 0.18, 0.14, 0.08});
        }
        // pescoço e a cabeça comprida (o crânio alongado para trás)
        Vec3[] pesc = linha(esp[0], esp[0].add(0, 1.0, -3.2), 4, 0.2, 0.2, 1.2, 1.4, f);
        l.cadeia(pesc, new double[]{0.6, 0.55, 0.5, 0.5});
        Vec3 cab = pesc[3];
        l.cadeia(new Vec3[]{cab.add(0, 0, -2.4), cab, cab.add(0, 0.8, 2.0), cab.add(0, 1.0, 3.6)}, new double[]{0.8, 1.2, 0.9, 0.2});
        double boca = 0.2 + 0.4 * Math.max(0, Math.sin(f * 3));
        l.tubo(cab.add(0, -0.7, 0.2), cab.add(0, -0.9 - boca, -2.6), 0.55, 0.35);   // a mandíbula
        for (int k = 0; k < 5; k++) {
            Vec3 d = cab.add(0, -0.5, -0.4 - k * 0.45);
            l.tubo(d.add(-0.3, 0, 0), d.add(-0.3, -0.5, 0), 0.07, 0.01);
            l.tubo(d.add(0.3, 0, 0), d.add(0.3, -0.5, 0), 0.07, 0.01);
        }
        for (int s = -1; s <= 1; s += 2) l.olho(cab.add(s * 0.55, 0.3, -1.4), 0.17);
        // quatro patas finas e longas: coxa → joelho → tornozelo → pé com garras
        for (int tr = 0; tr < 2; tr++)
            for (int s = -1; s <= 1; s += 2) {
                Vec3 raiz = esp[tr == 0 ? 1 : 8].add(s * 0.8, -0.6, 0);
                double a = passo + (tr == 0 ? 0 : Math.PI) + (s > 0 ? Math.PI : 0);
                Vec3 joelho = raiz.add(s * 2.6, -1.6 + Math.sin(a) * 0.5, Math.sin(a) * 1.4 + (tr == 0 ? -0.5 : 1.0));
                Vec3 tornoz = joelho.add(s * 0.6, -3.6, (tr == 0 ? 1.2 : -1.4) + Math.sin(a + 1) * 0.8);
                Vec3 pe = tornoz.add(0, -2.4 + Math.max(0, Math.sin(a + 1.5)) * 0.8, -0.6);
                l.cadeia(new Vec3[]{raiz, joelho, tornoz, pe}, new double[]{0.5, 0.32, 0.25, 0.2});
                for (int g = -1; g <= 1; g++) l.tubo(pe, pe.add(g * 0.35, -0.2, -1.1), 0.1, 0.01);
            }
        // a cauda segmentada com a farpa
        Vec3[] rabo = linha(esp[9], esp[9].add(0, 2.5, 9), 10, 2.0, 0.8, 2.5, 2.2, f);
        l.cadeia(rabo, raios(10, 0.5, 0.15));
        l.tubo(rabo[9], rabo[9].add(0, 0.4, 1.6), 0.4, 0.01);
    }

    private CriaturasLuz() {}
}
