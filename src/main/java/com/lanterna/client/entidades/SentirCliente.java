package com.lanterna.client.entidades;

import com.lanterna.arauto.Sentir;
import com.lanterna.baterias.Tropa;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.function.DoubleUnaryOperator;

/**
 * 1.8.2: as marcas do Sentir no mapa estelar (J): as sete entidades (presa, com um Arauto ou vagando) e os outros
 * Arautos, por 1 minuto. Fora da área do mapa, a marca fica presa na borda, apontando para onde ela está.
 */
public final class SentirCliente {
    private static Sentir.Marcas marcas;
    private static long ate;

    public static void receber(Sentir.Marcas m) {
        var mc = Minecraft.getInstance();
        marcas = m.tipos().length == 0 ? null : m;
        ate = (mc.level == null ? 0 : mc.level.getGameTime()) + m.falta();
    }

    public static boolean ativo() {
        var mc = Minecraft.getInstance();
        return marcas != null && mc.level != null && mc.level.getGameTime() < ate;
    }

    /** Desenha as marcas (sx/sy: do espaço para a tela; a área do mapa: x0,y0,x1,y1). */
    public static void desenhar(GuiGraphics g, Font font, DoubleUnaryOperator sx, DoubleUnaryOperator sy, int x0, int y0, int x1, int y1, int mx, int my) {
        if (!ativo()) return;
        var mc = Minecraft.getInstance();
        float pulso = 0.6f + 0.4f * Mth.sin((mc.level.getGameTime() % 1000) * 0.25f);
        Sentir.Marcas m = marcas;
        for (int i = 0; i < m.tipos().length; i++) {
            int tipo = m.tipos()[i];
            Tropa t = Tropa.values()[Mth.clamp(m.tropas()[i], 0, 6)];
            int cor = 0xFF000000 | t.cor;
            double px = sx.applyAsDouble(m.xs()[i]), py = sy.applyAsDouble(m.zs()[i]);
            boolean fora = px < x0 + 6 || px > x1 - 6 || py < y0 + 6 || py > y1 - 6;
            int x = (int) Mth.clamp(px, x0 + 6, x1 - 6), y = (int) Mth.clamp(py, y0 + 6, y1 - 6);
            // entidades: losango pulsando; Arautos: um quadradinho com anel
            if (tipo == 3) {
                g.fill(x - 2, y - 2, x + 3, y + 3, 0xFFFFFFFF);
                g.fill(x - 1, y - 1, x + 2, y + 2, cor);
            } else {
                int r = 4 + (int) (pulso * 2);
                for (int k = -r; k <= r; k++) { int w = r - Math.abs(k); g.fill(x - w, y + k, x + w + 1, y + k + 1, (tipo == 0 ? 0x90000000 : 0xE0000000) | (t.cor & 0xFFFFFF)); }
                g.fill(x - 1, y - 1, x + 2, y + 2, 0xFFFFFFFF);
            }
            if (fora) {
                // uma setinha apontando para fora
                double a = Math.atan2(py - y, px - x);
                for (int k = 6; k < 11; k++) g.fill(x + (int) (Math.cos(a) * k), y + (int) (Math.sin(a) * k), x + (int) (Math.cos(a) * k) + 1, y + (int) (Math.sin(a) * k) + 1, cor);
            }
            Component nome = tipo == 3 ? Component.literal(m.nomes()[i])
                    : Component.translatable("arauto.lanterna.sentir_marca." + tipo, Component.translatable("prisao.lanterna." + t.nome + ".nome"), m.nomes()[i]);
            boolean sobre = Math.hypot(mx - x, my - y) < 8;
            int w = (int) (font.width(nome) * 0.7f);
            int tx = Mth.clamp(x - w / 2, x0 + 2, x1 - w - 2), ty = y < y1 - 18 ? y + 8 : y - 14;
            g.pose().pushPose();
            g.pose().translate(tx, ty, 50);
            g.pose().scale(0.7f, 0.7f, 1f);
            g.drawString(font, nome, 0, 0, sobre ? 0xFFFFFFFF : cor, true);
            g.pose().popPose();
        }
        // o tempo que falta, em cima
        int s = (int) Math.max(0, (ate - mc.level.getGameTime() + 19) / 20);
        Component c = Component.translatable("arauto.lanterna.sentir_mapa", s);
        g.drawString(font, c, x1 - font.width(c) - 6, y0 + 6, 0xFFE0B0FF, true);
    }

    private SentirCliente() {}
}
