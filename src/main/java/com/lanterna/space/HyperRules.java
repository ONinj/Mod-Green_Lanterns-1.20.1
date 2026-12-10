package com.lanterna.space;

import com.lanterna.capability.ModCapabilities;
import net.minecraft.server.level.ServerPlayer;

/**
 * Regras do servidor para a hiperpropulsão no espaço.
 *
 * A milhares de blocos por segundo, o Minecraft acharia que é trapaça ("moved too quickly")
 * e tentaria carregar milhares de chunks vazios pelo caminho. Enquanto o jogador está em
 * hiperpropulsão no espaço:
 *  - o servidor aceita a velocidade alta;
 *  - não carrega chunks em volta dele (o espaço é vazio, não há nada para ver).
 * Quando ele desacelera, tudo volta ao normal na hora.
 */
public final class HyperRules {

    public static boolean isHyper(ServerPlayer player) {
        if (!player.level().dimension().equals(SpaceBodies.SPACE)) return false;
        boolean arauto = com.lanterna.power.RingPowers.vooArauto(player);
        return ModCapabilities.get(player).map(d -> (d.hasRing() || arauto) && d.flightEnabled() && d.hyper()).orElse(false);
    }

    /** Quando cada jogador voou com o anel pela última vez (tempo do servidor, em ticks). */
    private static final java.util.Map<java.util.UUID, Long> ULTIMO_VOO = new java.util.concurrent.ConcurrentHashMap<>();
    private static final long EMBALO = 60;   // 3 s depois de desligar o voo ele ainda vai rápido

    /**
     * 1.0.3: o voo com o anel passa de 10 blocos por pacote e o servidor dedicado puxava o jogador de volta
     * ("moved too quickly"; no jogo solo o Minecraft não confere, por isso não aparecia nos testes). Enquanto voa
     * com o anel (e 3 s depois, pelo embalo), o servidor aceita a velocidade.
     */
    public static boolean voandoComAnel(ServerPlayer player) {
        long agora = player.level().getGameTime();
        boolean arauto = com.lanterna.power.RingPowers.vooArauto(player);
        boolean voando = ModCapabilities.get(player).map(d -> (d.hasRing() || arauto) && d.flightEnabled()).orElse(false);
        if (voando) {
            ULTIMO_VOO.put(player.getUUID(), agora);
            return true;
        }
        Long u = ULTIMO_VOO.get(player.getUUID());
        if (u == null) return false;
        if (agora - u <= EMBALO && agora >= u) return true;
        ULTIMO_VOO.remove(player.getUUID());
        return false;
    }

    private HyperRules() {}
}
