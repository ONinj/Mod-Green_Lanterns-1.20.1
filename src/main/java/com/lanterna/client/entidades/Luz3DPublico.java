package com.lanterna.client.entidades;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** 0.61.0: atalhos públicos das formas de luz (para quem desenha fora deste pacote). */
public final class Luz3DPublico {
    /** Os fragmentos de emoção: um cristal de luz (núcleo e quatro pontas) girando e flutuando. */
    public static void fragmentos(PoseStack ps, VertexConsumer vc, List<Vec3> pts, int cor, float tempo) {
        Luz3D l = new Luz3D(ps, vc, cor, tempo);
        for (int i = 0; i < pts.size(); i++) {
            Vec3 c = pts.get(i).add(0, Math.sin(tempo * 0.08 + i) * 0.25, 0);
            l.bola(c, 0.35, 0.55, 0.35);
            double g = tempo * 0.05 + i;
            for (int k = 0; k < 4; k++) {
                double a = g + k * Math.PI / 2;
                l.tubo(c, c.add(Math.cos(a) * 0.7, (k % 2 == 0 ? 0.6 : -0.6), Math.sin(a) * 0.7), 0.16, 0.01);
            }
            l.olho(c, 0.12);
        }
    }

    private Luz3DPublico() {}
}
