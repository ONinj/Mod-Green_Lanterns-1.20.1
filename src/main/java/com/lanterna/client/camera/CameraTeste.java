package com.lanterna.client.camera;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/**
 * Câmera parada para os testes automáticos: num deslocamento em relação ao jogador (x, y, z), olhando para ele.
 * Fica fora do pacote de testes porque a câmera do jogo consulta isto (o pacote de testes não vai no jar).
 * Desligada (null) no jogo normal.
 */
public final class CameraTeste {
    public static double[] desloc;

    public static double[] camera(Entity e, float pt) {
        double[] o = desloc;
        if (o == null || e != Minecraft.getInstance().player) return null;
        double ex = Mth.lerp(pt, e.xo, e.getX()), ey = Mth.lerp(pt, e.yo, e.getY()) + 0.9, ez = Mth.lerp(pt, e.zo, e.getZ());
        double cx = ex + o[0], cy = ey + o[1], cz = ez + o[2];
        double dx = ex - cx, dy = ey - cy, dz = ez - cz;
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        return new double[]{cx, cy, cz, yaw, pitch};
    }

    private CameraTeste() {}
}
