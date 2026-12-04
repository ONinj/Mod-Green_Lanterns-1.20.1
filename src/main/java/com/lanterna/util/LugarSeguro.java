package com.lanterna.util;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * 1.0.2: um lugar seguro na superfície para teleportar alguém: bloco firme embaixo, dois blocos de ar em cima e fora
 * de líquido. Antes, vários teleportes liam a altura do chão sem carregar o pedaço do mundo; num pedaço que não estava
 * carregado o jogo respondia "o fundo do mundo" e o jogador ia parar embaixo da bedrock.
 */
public final class LugarSeguro {

    /** O primeiro lugar seguro perto de (x, z), procurando em volta (até ~24 blocos). */
    public static Vec3 superficie(ServerLevel l, int x, int z) {
        for (int r = 0; r <= 24; r += 3) {
            for (int dx = -r; dx <= r; dx += 3) for (int dz = -r; dz <= r; dz += 3) {
                if (r > 0 && Math.abs(dx) != r && Math.abs(dz) != r) continue;
                BlockPos p = topo(l, x + dx, z + dz);
                if (p != null) return Vec3.atBottomCenterOf(p);
            }
        }
        // nada seguro por perto: bem alto, com queda lenta, nunca embaixo da terra
        int y = Math.max(l.getSeaLevel() + 40, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 20);
        return new Vec3(x + 0.5, Math.min(l.getMaxBuildHeight() - 4, y), z + 0.5);
    }

    /** Onde ficam os pés numa coluna (carregando o pedaço), ou null se a coluna não é segura. */
    public static BlockPos topo(ServerLevel l, int x, int z) {
        l.getChunk(x >> 4, z >> 4, ChunkStatus.FULL, true);
        int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (y <= l.getMinBuildHeight() + 1) return null;
        BlockPos pes = new BlockPos(x, y, z);
        var chao = l.getBlockState(pes.below());
        if (!chao.isSolidRender(l, pes.below()) && !chao.isFaceSturdy(l, pes.below(), net.minecraft.core.Direction.UP)) return null;
        if (!l.getFluidState(pes.below()).isEmpty() || !l.getFluidState(pes).isEmpty()) return null;
        if (!l.getBlockState(pes).getCollisionShape(l, pes).isEmpty() || !l.getBlockState(pes.above()).getCollisionShape(l, pes.above()).isEmpty()) return null;
        return pes;
    }

    /** Teleporta para um lugar seguro perto de (x, z). */
    public static void levar(ServerPlayer p, ServerLevel l, int x, int z, float yaw, float pitch) {
        Vec3 v = superficie(l, x, z);
        p.teleportTo(l, v.x, v.y + 0.05, v.z, yaw, pitch);
        p.fallDistance = 0;
        // sem chão firme por perto (mar aberto): desce devagar
        if (l.getBlockState(p.blockPosition().below()).isAir())
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 20 * 15, 0, false, true));
    }

    private LugarSeguro() {}
}
