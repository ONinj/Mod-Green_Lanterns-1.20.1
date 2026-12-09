package com.lanterna.client.entidades;

import com.lanterna.baterias.Tropa;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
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

    /** 2.10.0: desenhar só a cabeça (o Parallax devorando um planeta). */
    static boolean soCabeca;

    static void desenhar(Tropa t, Luz3D l, float tempo) {
        double f = tempo / 20.0;
        // 1.6.3: as ações mexem no corpo todo: no rugido ela ergue a frente, cresce um pouco e treme; no bote recua e
        // avança de cabeça baixa; nadando rápido ela se inclina para a frente
        var ps = l.ps;
        ps.pushPose();
        double r = l.rugido, b = l.bote;
        if (r > 0) {
            ps.translate(Math.sin(tempo * 2.7) * 0.18 * r, Math.sin(tempo * 3.3) * 0.12 * r, 0);
            ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees((float) (16 * r)));
            float e = (float) (1 + 0.05 * r);
            ps.scale(e, e, e);
        }
        if (b != 0) {
            ps.translate(0, -0.7 * b, -4.5 * b);
            ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees((float) (-9 * b)));
        }
        if (l.nado > 0) ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-6 * l.nado));
        switch (t) {
            case VERDE -> ion(l, f);
            case AMARELO -> parallax(l, f);
            case VERMELHO -> acougueiro(l, f);
            case LARANJA -> ofidiano(l, f);
            case AZUL -> adara(l, f);
            case INDIGO -> proselito(l, f);
            case VIOLETA -> predador(l, f);
        }
        ps.popPose();
    }

    /** 1.6.3: a versão em energia com o Animador. */
    static void desenharLuz(Tropa t, PoseStack ps, MultiBufferSource buf, Animador an, float agora) {
        float tempo = an.tempo(agora);
        Luz3D l = new Luz3D(ps, buf.getBuffer(com.lanterna.client.render.LanternaRenderTypes.BRILHO), t.cor, tempo);
        an.aplicar(l, agora);
        desenhar(t, l, tempo);
    }

    /** Quanto a boca abre além do normal (rugido e bote). */
    static double boca(Luz3D l) { return l.rugido + Math.max(0, l.bote) * 0.8; }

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
        double ex = boca(l) * 0.8;
        double abre = 0.25 + 0.2 * Math.sin(f * 1.6) + ex;
        if (ex > 0.02) l.bola(h.add(0, -1.45 - ex * 0.5, -1.3), 1.25, 0.35 + ex * 0.5, 1.2);   // a garganta: o queixo fica preso à cabeça
        l.bola(h.add(0, -1.75 - abre, -2.2), 1.35, 0.3, 0.9);               // o queixo
        for (int k = -4; k <= 4; k++) {
            double ang = k * 0.32;
            Vec3 d = h.add(Math.sin(ang) * 1.3, -1.2, -2.2 - Math.cos(ang) * 0.8);
            dente(l, d, d.add(0, -0.55, 0), 0.13);                           // dentes de cima
            Vec3 e = h.add(Math.sin(ang) * 1.15, -1.6 - abre, -2.2 - Math.cos(ang) * 0.7);
            dente(l, e, e.add(0, 0.45, 0), 0.11);                            // dentes de baixo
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

    // ===================== ferramentas de forma (0.61.5) =====================

    /** n pontos numa curva lisa (Catmull-Rom) passando pelos pontos de controle. */
    static Vec3[] liso(int n, Vec3... c) {
        Vec3[] r = new Vec3[n];
        int seg = c.length - 1;
        for (int i = 0; i < n; i++) {
            double u = i / (double) (n - 1) * seg;
            int k = Math.min(seg - 1, (int) u);
            double t = u - k;
            Vec3 p0 = c[Math.max(0, k - 1)], p1 = c[k], p2 = c[k + 1], p3 = c[Math.min(seg, k + 2)];
            double t2 = t * t, t3 = t2 * t;
            r[i] = p1.scale(2).add(p2.subtract(p0).scale(t)).add(p0.scale(2).subtract(p1.scale(5)).add(p2.scale(4)).subtract(p3).scale(t2))
                    .add(p0.scale(-1).add(p1.scale(3)).subtract(p2.scale(3)).add(p3).scale(t3)).scale(0.5);
        }
        return r;
    }

    /** Leque (asa de inseto, capuz, franja, barbatana): membrana de uma raiz até um arco de pontos. */
    static void leque(Luz3D l, Vec3 raiz, Vec3[] arco) {
        Vec3[] a = new Vec3[arco.length];
        for (int i = 0; i < a.length; i++) a[i] = raiz.add(arco[i].subtract(raiz).scale(0.08));
        l.membrana(a, arco);
    }

    /** Arco elíptico de n pontos em volta de c, no plano dos vetores u e v, do ângulo a0 ao a1. */
    static Vec3[] arco(Vec3 c, Vec3 u, Vec3 v, double a0, double a1, int n) {
        Vec3[] r = new Vec3[n];
        for (int i = 0; i < n; i++) {
            double a = a0 + (a1 - a0) * i / (n - 1);
            r[i] = c.add(u.scale(Math.cos(a))).add(v.scale(Math.sin(a)));
        }
        return r;
    }

    /** Garra/chifre/dente: um cone curvo e grosso na base. */
    static void garra(Luz3D l, Vec3 base, Vec3 meio, Vec3 ponta, double r) {
        l.osso = true;
        l.cadeia(liso(5, base, meio, ponta), raios(5, r, r * 0.7, r * 0.4, r * 0.15));
        l.osso = false;
    }

    /** Dente reto (cone de osso). */
    static void dente(Luz3D l, Vec3 a, Vec3 z, double r) {
        l.osso = true;
        l.tubo(a, z, r, 0.01);
        l.osso = false;
    }

    // ===================== Parallax =====================
    /** Demônio-inseto de pé: cauda de serpente enrolada, tronco que alarga no peito, cabeça de crânio com presas, chifres,
     *  braços de garra e dois pares de asas de inseto. */
    static void parallax(Luz3D l, double f) {
        double bal = Math.sin(f * 0.9);
        Vec3[] corpo = liso(18, p(1.5 + bal * 0.6, -4.5, 5.5), p(3.2, -4.2, 2.8), p(1.2, -3.2, 0.6), p(0, -1, 0.4), p(0, 1.5, 0.3),
                p(0, 4.2, 0), p(0, 6.4, -0.3), p(0, 7.6, -0.6));
        if (!soCabeca) l.cadeia(corpo, raios(18, 0.15, 0.6, 1.1, 1.5, 1.6, 1.3, 1.6, 2.2, 2.4, 1.9, 1.2));
        Vec3 pesc = corpo[17], cab = pesc.add(0, 1.6, -0.8);
        l.bola(cab, 1.6, 1.8, 1.7);
        double bc = boca(l);
        l.bola(cab.add(0, -1.1 - bc * 0.9, -0.9 - bc * 0.3), 1.2, 0.7, 1.0);             // a mandíbula
        for (int s = -1; s <= 1; s += 2) {
            l.olho(cab.add(s * 0.7, 0.4, -1.4), 0.34);
            garra(l, cab.add(s * 0.6, -1.3 - bc * 0.9, -1.6), cab.add(s * 0.8, -2.0 - bc * 0.9, -1.9), cab.add(s * 0.5, -2.6 - bc * 0.9, -1.6), 0.28);   // presas
            garra(l, cab.add(s * 1.1, 1.1, 0), cab.add(s * 2.2, 2.6, 0.8), cab.add(s * 2.6, 4.0, 2.2), 0.42);          // chifres
            if (soCabeca) continue;   // 2.10.0: devorando um planeta, do Parallax fica só a cabeça (o resto é fumaça)
            // braço: ombro dentro do peito, cotovelo, mão com três garras
            double ab = Math.sin(f * 1.3 + s) * 0.6;
            // no rugido os braços se abrem para cima; no bote as garras vão para a frente
            double ru = l.rugido, bo = Math.max(0, l.bote);
            Vec3 omb = corpo[14].add(s * 1.8, 0.3, 0), cot = omb.add(s * (2.0 + ru), -1.8 + ru * 3.2, -0.8 + ab - bo * 1.2),
                    mao = cot.add(s * (0.8 + ru * 0.8), -1.2 + ru * 2.6, -2.0 - ab - bo * 2.6);
            l.cadeia(new Vec3[]{omb, cot, mao}, new double[]{0.85, 0.6, 0.5});
            for (int k = -1; k <= 1; k++) garra(l, mao, mao.add(s * 0.3 + k * 0.4, -0.5, -0.8), mao.add(s * 0.2 + k * 0.6, -1.3, -1.0), 0.22);
            // asas de inseto: dois pares, batendo rápido
            for (int par = 0; par < 2; par++) {
                double bat = Math.sin(f * 7 + par * 1.5) * 0.35 * (1 - l.rugido * 0.5) + l.rugido * 0.5;
                Vec3 raiz = corpo[13 - par * 2].add(s * 0.7, 0.4, 1.0);
                Vec3 u = p(s * Math.cos(bat), Math.sin(bat) * 0.6 + 0.35 - par * 0.5, 0.45).normalize().scale(par == 0 ? 7.5 : 5.8);
                Vec3 v = p(0, 0.2, 1).normalize().scale(par == 0 ? 2.2 : 1.7);
                leque(l, raiz, arco(raiz.add(u.scale(0.5)), u.scale(0.5), v, Math.PI * 0.95, Math.PI * 2.05, 11));
            }
        }
    }

    // ===================== Açougueiro =====================
    /** Touro-demônio de quatro patas: corcova enorme, cabeça baixa e pesada, chifres grossos para a frente, patas fortes. */
    static void acougueiro(Luz3D l, double f) {
        double resp = Math.sin(f * 1.2) * 0.15 + l.rugido * 0.6;
        Vec3[] corpo = liso(14, p(0, 4.6, 5.2), p(0, 5.6, 3.0), p(0, 7.2 + resp, 0.6), p(0, 6.4, -1.8), p(0, 4.6, -3.6), p(0, 3.6, -4.8));
        l.cadeia(corpo, raios(14, 2.3, 2.9, 3.4, 3.3, 2.7, 1.9));
        Vec3 cab = corpo[13].add(0, -0.3, -1.4);
        l.bola(cab, 1.9, 1.7, 2.0);
        l.bola(cab.add(0, -0.7, -1.7), 1.3, 1.0, 1.1);                                   // o focinho
        double bc = boca(l);
        if (bc > 0.02) {
            l.bola(cab.add(0, -1.3 - bc * 0.8, -1.6 - bc * 0.3), 1.05, 0.42, 1.0);   // o queixo abrindo
            l.bola(cab.add(0, -1.2 - bc * 0.45, -1.0), 1.0, 0.45 + bc * 0.45, 0.95);  // a garganta (o queixo fica preso)
        }
        for (int s = -1; s <= 1; s += 2) {
            l.olho(cab.add(s * 1.0, 0.5, -1.3), 0.3);
            garra(l, cab.add(s * 1.4, 0.9, -0.2), cab.add(s * 3.4, 1.4, -0.4), cab.add(s * 3.6, 3.2, -2.4), 0.6);   // chifres
            garra(l, cab.add(s * 0.6, -1.4, -2.3), cab.add(s * 0.8, -0.5, -2.8), cab.add(s * 0.9, 0.3, -2.6), 0.2);  // presas
            // patas: andar pesado (diagonais juntas)
            for (int fr = 0; fr < 2; fr++) {
                double ph = f * 1.6 + (fr == 0 ? 0 : Math.PI) + (s > 0 ? Math.PI : 0);
                double pa = Math.sin(ph) * 0.9, lev = Math.max(0, Math.cos(ph)) * 0.6;
                Vec3 qua = fr == 0 ? corpo[9].add(s * 2.0, -1.0, 0) : corpo[1].add(s * 1.8, -0.8, 0);
                Vec3 joe = qua.add(s * 0.5, -2.4, pa * 0.5 + (fr == 0 ? -0.3 : 0.5));
                Vec3 pe = p(qua.x + s * 0.4, lev, qua.z + pa);
                l.cadeia(new Vec3[]{qua, joe, pe}, new double[]{1.4, 0.95, 0.75});
                l.bola(pe.add(0, 0.1, 0), 0.85, 0.45, 0.95);                              // casco
            }
        }
        Vec3[] cauda = liso(7, corpo[0], corpo[0].add(Math.sin(f * 2) * 0.6, -1.0, 1.6), corpo[0].add(Math.sin(f * 2 - 1) * 1.0, -2.6, 2.2));
        l.cadeia(cauda, raios(7, 0.5, 0.25, 0.15));
        l.bola(cauda[6], 0.45, 0.6, 0.45);
    }

    // ===================== Ofidiano =====================
    /** Serpente coroada: corpo grosso e contínuo em S, cabeça de dragão erguida, capuz em leque e coroa de cristas. */
    static void ofidiano(Luz3D l, double f) {
        int n = 26;
        Vec3[] c = new Vec3[9];
        for (int i = 0; i < 9; i++) {
            double k = i / 8.0;
            c[i] = p(Math.sin(k * 7 - f * 1.4) * (2.6 - k * 1.2), k < 0.75 ? 0.6 + k * 0.6 : 0.6 + (k - 0.75) * 22, 7 - k * 12);
        }
        Vec3[] corpo = liso(n, c);
        l.cadeia(corpo, raios(n, 0.12, 0.5, 1.0, 1.4, 1.6, 1.6, 1.5, 1.3, 1.1));
        Vec3 pesc = corpo[n - 1], cab = pesc.add(0, 0.6, -1.2);
        Vec3[] cabeca = {pesc, cab, cab.add(0, -0.2, -1.6), cab.add(0, -0.45, -2.8)};
        l.cadeia(cabeca, new double[]{1.1, 1.35, 0.95, 0.45});                           // focinho de dragão
        double boca = 0.3 + 0.25 * Math.sin(f * 2.2) + boca(l) * 1.3;
        l.cadeia(new Vec3[]{cab.add(0, -0.7, 0), cab.add(0, -0.9 - boca, -1.6), cab.add(0, -1.0 - boca, -2.5)}, new double[]{0.8, 0.55, 0.3});
        for (int s = -1; s <= 1; s += 2) {
            l.olho(cab.add(s * 0.85, 0.35, -0.8), 0.28);
            // bigodes longos
            l.cadeia(liso(7, cab.add(s * 0.4, -0.3, -2.4), cab.add(s * 2.2, -1.2, -2.0 + Math.sin(f * 1.5 + s) * 0.6), cab.add(s * 3.8, -2.4, -0.6)), raios(7, 0.14, 0.04));
            // o capuz em leque dos dois lados do pescoço
            Vec3 raiz = corpo[n - 4];
            double cp = 1 + l.rugido * 0.6;   // o capuz se abre no rugido
            leque(l, raiz, arco(raiz.add(s * 1.6 * cp, 0.4, 0.1), p(s * 2.2 * cp, 0, 0), p(0, 2.4 * cp, 0.4), -Math.PI * 0.5, Math.PI * 0.5, 9));
        }
        // a coroa: cinco cristas
        for (int k = -2; k <= 2; k++)
            garra(l, cab.add(k * 0.45, 1.0, 0.2), cab.add(k * 0.7, 2.0, 0.6), cab.add(k * 0.9, 2.8 - Math.abs(k) * 0.3, 1.4), 0.24);
        // crista dorsal ao longo do corpo
        Vec3[] a = new Vec3[10], z = new Vec3[10];
        for (int i = 0; i < 10; i++) { a[i] = corpo[6 + i * 2]; z[i] = a[i].add(0, 1.7 + 0.6 * Math.sin(i * 0.9 + f * 2), 0.5); }
        l.membrana(a, z);
    }

    // ===================== Adara =====================
    /** Ave grande: corpo cheio, pescoço longo, bico, crista, asas largas que batem devagar e cauda de fitas. */
    static void adara(Luz3D l, double f) {
        double bat = Math.sin(f * 1.6) * (1 - l.rugido) + l.rugido * 1.1;   // no rugido as asas se erguem abertas
        Vec3[] corpo = liso(12, p(0, -0.3, 4.2), p(0, 0, 1.8), p(0, 0.2, -0.6), p(0, 1.4, -2.6), p(0, 2.6, -3.6));
        l.cadeia(corpo, raios(12, 0.5, 1.5, 1.9, 1.7, 1.0, 0.75));
        Vec3 cab = corpo[11].add(0, 0.4, -0.5);
        l.bola(cab, 1.0, 0.95, 1.1);
        l.cadeia(new Vec3[]{cab.add(0, -0.1, -0.8), cab.add(0, -0.35, -2.0), cab.add(0, -0.75, -2.8)}, new double[]{0.45, 0.25, 0.04});   // bico
        double bc = boca(l);
        if (bc > 0.02) l.cadeia(new Vec3[]{cab.add(0, -0.4, -0.8), cab.add(0, -0.6 - bc * 0.7, -1.9), cab.add(0, -0.8 - bc * 1.1, -2.5)}, new double[]{0.35, 0.2, 0.04});
        for (int k = 0; k < 3; k++) {                                                    // crista
            Vec3 r0 = cab.add(0, 0.6, 0.2 + k * 0.3);
            leque(l, r0, arco(r0.add(0, 1.2, 1.2 + k * 0.4), p(0, 1.0, 0), p(0, 0, 1.2), -Math.PI * 0.3, Math.PI * 0.6, 6));
        }
        for (int s = -1; s <= 1; s += 2) {
            l.olho(cab.add(s * 0.65, 0.2, -0.5), 0.22);
            // a asa: ombro, cotovelo, pulso e ponta, com a membrana até a borda de trás e penas longas na ponta
            Vec3 omb = corpo[5].add(s * 1.3, 0.6, 0);
            Vec3 cot = omb.add(s * 3.0, 0.8 + bat * 1.4, 0.6);
            Vec3 pul = cot.add(s * 3.4, 0.4 + bat * 2.2, 0.4);
            Vec3 pon = pul.add(s * 3.0, -0.2 + bat * 1.6, 1.8);
            Vec3[] braco = liso(9, omb, cot, pul, pon);
            l.cadeia(braco, raios(9, 0.75, 0.45, 0.3, 0.12));
            Vec3[] borda = new Vec3[9];
            for (int i = 0; i < 9; i++) { double k = i / 8.0; borda[i] = braco[i].add(0, -0.2, 2.8 + Math.sin(k * Math.PI) * 1.6 - k * 1.2); }
            l.membrana(braco, borda);
            for (int k = 0; k < 4; k++)
                fita(l, pul.add(0, 0, 0.4 + k * 0.6), p(s * (0.9 - k * 0.15), bat * 0.3, 0.3 + k * 0.3).normalize(), p(0, 0, 1), 3.6 - k * 0.4, 0.7, f, k + s);
        }
        for (int k = 0; k < 5; k++) {                                                    // cauda
            double a = (k - 2) * 0.25;
            fita(l, corpo[0], p(Math.sin(a), -0.15, 1).normalize(), p(Math.cos(a), 0, -Math.sin(a) * 0.3).normalize(), 6 + (2 - Math.abs(k - 2)) * 1.5, 0.9, f, k);
        }
    }

    // ===================== Prosélito =====================
    /** Lula: manto longo e liso com aletas na ponta, cabeça com olhos grandes e dez tentáculos ondulando para a frente
     *  (dois mais longos, com a ponta em clava). */
    static void proselito(Luz3D l, double f) {
        double pul = Math.sin(f * 1.5) * 0.15;
        Vec3[] manto = liso(12, p(0, 0.6, 8), p(0, 0.3, 5), p(0, 0, 2), p(0, 0, -0.8));
        l.cadeia(manto, raios(12, 0.25, 1.4, 2.2 + pul, 2.5 + pul, 2.2, 1.8));
        Vec3 cab = p(0, 0, -1.8);
        l.bola(cab, 2.0, 1.8, 1.6);
        for (int s = -1; s <= 1; s += 2) {
            l.olho(cab.add(s * 1.6, 0.4, -0.3), 0.55);
            // aletas na ponta do manto
            Vec3 r0 = manto[2];
            leque(l, r0, arco(r0.add(s * 1.4, 0, 0.6), p(s * 2.0, 0, 0), p(0, 0, 2.2), -Math.PI * 0.55, Math.PI * 0.55, 9));
        }
        for (int k = 0; k < 10; k++) {
            double a = k * S / 10;
            boolean longo = k == 2 || k == 7;
            double comp = (longo ? 12 : 7.5) * (1 + (longo ? 0.6 : 0.15) * Math.max(0, l.bote));   // no bote os dois longos disparam
            Vec3 base = cab.add(Math.cos(a) * 1.1, Math.sin(a) * 1.0, -1.0);
            double ab = 0.35 + l.rugido * 0.9;   // no rugido os tentáculos se abrem em flor
            Vec3 dir = p(Math.cos(a) * ab, Math.sin(a) * ab, -1).normalize();
            int n = longo ? 12 : 9;
            Vec3[] t = new Vec3[n];
            for (int i = 0; i < n; i++) {
                double u = i / (double) (n - 1);
                double onda = Math.sin(f * 2.4 - u * 4 + k) * u * 1.2;
                t[i] = base.add(dir.scale(u * comp)).add(Math.cos(a + 1.6) * onda, Math.sin(a + 1.6) * onda, 0);
            }
            l.cadeia(t, longo ? raios(n, 0.5, 0.3, 0.2, 0.2, 0.15) : raios(n, 0.55, 0.35, 0.18, 0.06));
            if (longo) l.bola(t[n - 1], 0.55, 0.4, 0.9);
        }
    }

    // ===================== Predador =====================
    /** Fera reptiliana de quatro patas: corpo baixo e comprido, cauda longa, cabeça de lagarto com chifres para trás,
     *  franja em leque atrás da cabeça, dentes e uma vela de espinhos ao longo das costas. */
    static void predador(Luz3D l, double f) {
        double sw = Math.sin(f * 1.8);
        Vec3[] corpo = liso(20, p(sw * 1.5, 1.2, 11), p(sw * 0.8, 2.2, 7), p(sw * 0.3, 3.2, 3.5), p(0, 3.6, 0.5), p(0, 3.6, -2.2), p(0, 4.6, -4.4), p(0, 5.0, -5.6));
        l.cadeia(corpo, raios(20, 0.12, 0.4, 0.8, 1.3, 1.7, 1.9, 1.8, 1.3, 1.0));
        Vec3 cab = corpo[19].add(0, 0.2, -0.6);
        Vec3[] cranio = {corpo[19], cab, cab.add(0, -0.3, -1.6), cab.add(0, -0.55, -3.0)};
        l.cadeia(cranio, new double[]{1.0, 1.25, 0.85, 0.45});
        double boca = 0.25 + 0.25 * Math.sin(f * 2.6) + boca(l) * 1.3;
        l.cadeia(new Vec3[]{cab.add(0, -0.8, 0), cab.add(0, -1.0 - boca, -1.6), cab.add(0, -1.05 - boca, -2.7)}, new double[]{0.75, 0.5, 0.3});
        for (int k = 0; k < 4; k++) {
            Vec3 d = cab.add(0.45 - k * 0.3, -0.8, -1.2 - k * 0.45);
            dente(l, d, d.add(0, -0.5, 0), 0.12);
        }
        for (int s = -1; s <= 1; s += 2) {
            l.olho(cab.add(s * 0.8, 0.35, -0.9), 0.26);
            garra(l, cab.add(s * 0.7, 0.8, 0.3), cab.add(s * 1.2, 1.4, 1.6), cab.add(s * 1.5, 1.6, 3.4), 0.32);       // chifres
            // franja atrás da cabeça
            double fr2 = 1 + l.rugido * 0.7;   // a franja se abre no rugido
            leque(l, corpo[18], arco(corpo[18].add(s * 1.0 * fr2, 0.8, 0.6), p(s * 1.8 * fr2, 0, 0), p(0, 2.0 * fr2, 0.8), -Math.PI * 0.4, Math.PI * 0.55, 8));
            // patas abertas para os lados, como lagarto
            for (int fr = 0; fr < 2; fr++) {
                double ph = f * 2.2 + (fr == 0 ? 0 : Math.PI) + (s > 0 ? Math.PI : 0);
                double pa = Math.sin(ph) * 0.9, lev = Math.max(0, Math.cos(ph)) * 0.5;
                Vec3 omb = fr == 0 ? corpo[13].add(s * 1.4, -0.5, 0) : corpo[8].add(s * 1.4, -0.5, 0);
                Vec3 cot = omb.add(s * 1.8, -0.6, pa * 0.4);
                Vec3 pe = p(omb.x + s * 2.4, lev, omb.z + pa);
                l.cadeia(new Vec3[]{omb, cot, pe}, new double[]{0.95, 0.65, 0.5});
                for (int k = -1; k <= 1; k++) garra(l, pe, pe.add(s * 0.2 + k * 0.3, 0.05, -0.5), pe.add(s * 0.3 + k * 0.5, -0.05, -1.0), 0.16);
            }
        }
        // a vela de espinhos ao longo das costas
        Vec3[] a = new Vec3[12], z = new Vec3[12];
        for (int i = 0; i < 12; i++) { a[i] = corpo[3 + i]; double h = Math.sin(i / 11.0 * Math.PI); z[i] = a[i].add(0, 1.2 + h * 1.6 + (i % 2) * 0.5, 0.4); }
        l.membrana(a, z);
    }
}
