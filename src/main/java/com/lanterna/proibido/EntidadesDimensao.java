package com.lanterna.proibido;

import com.lanterna.LanternaMod;
import com.lanterna.baterias.Tropa;
import com.lanterna.fonte.ExibirEntidade;
import com.lanterna.network.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 1.8.3: as sete entidades, com pele, passeando cada uma pelo seu bioma na Dimensão das Entidades. Não são entidades
 * de verdade (como as que vagam no espaço): o servidor manda a posição a cada 2 segundos para quem está na dimensão e o
 * cliente desenha e anda entre um ponto e outro (EntidadesBateria).
 * <p>
 * O lugar de cada uma: o ponto do bioma dela mais perto do portão (0, 0), achado uma vez pelo gerador (sem carregar
 * chunks). Ali ela anda em volta, devagar, rente ao chão (a altura também vem do gerador).
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class EntidadesDimensao {
    public static final float ESCALA = 4f;
    private static final String DIM = SetorProibido.ENTIDADES.location().toString();
    /** O centro do passeio de cada entidade (null = ainda não achado; NaN = o bioma não existe perto). */
    private static Vec3[] centros;

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        MinecraftServer s = e.getServer();
        long agora = s.overworld().getGameTime();
        if (agora % 40 != 20) return;
        ServerLevel l = s.getLevel(SetorProibido.ENTIDADES);
        if (l == null || l.players().isEmpty()) return;
        if (centros == null) centros = achar(l);
        for (Tropa t : Tropa.values()) {
            Vec3 c = centros[t.ordinal()];
            if (c == null) continue;
            Vec3 v = onde(l, t, c, agora);
            Vec3 frente = onde(l, t, c, agora + 40).subtract(v);
            float giro = (float) Math.toDegrees(Math.atan2(frente.x, -frente.z));
            var msg = new ExibirEntidade.Mostrar(DIM, t.ordinal(), v.x, v.y, v.z, -giro, ESCALA, true, 0);
            for (ServerPlayer p : l.players()) ModNetwork.sendTo(p, msg);
        }
    }

    /** Onde a entidade está agora: uma volta larga e torta em torno do centro (uns 3 minutos por volta), rente ao chão. */
    static Vec3 onde(ServerLevel l, Tropa t, Vec3 c, long tempo) {
        double a = tempo / (180.0 * 20) * Math.PI * 2 * (t.ordinal() % 2 == 0 ? 1 : -1) + t.ordinal() * 0.9;
        double x = c.x + Math.cos(a) * 22 + Math.cos(a * 2.3 + 1) * 6;
        double z = c.z + Math.sin(a) * 22 + Math.sin(a * 1.7) * 6;
        int chao = l.getChunkSource().getGenerator().getBaseHeight((int) x, (int) z, Heightmap.Types.WORLD_SURFACE_WG, l, l.getChunkSource().randomState());
        // as que voam ou nadam (Íon, Adara, Prosélito) ficam um pouco acima do chão
        double sobe = switch (t) { case VERDE, AZUL, INDIGO -> 5 + Math.sin(a * 3) * 2; default -> 0.5; };
        return new Vec3(x, Math.max(chao, l.getSeaLevel()) + sobe, z);
    }

    /** O ponto de cada bioma mais perto do portão; quando não está perto, um ponto em volta do portão. */
    private static Vec3[] achar(ServerLevel l) {
        Vec3[] r = new Vec3[7];
        for (Tropa t : Tropa.values()) {
            var chave = ResourceKey.create(Registries.BIOME, LanternaMod.id("entidades_" + t.nome));
            var achou = l.findClosestBiome3d(h -> h.is(chave), BlockPos.ZERO.atY(100), 2400, 32, 64);
            if (achou != null) {
                BlockPos b = achou.getFirst();
                // o ponto mais perto fica na beira do bioma: entra nele (o mais fundo que ainda é o bioma, com folga para a volta)
                double ang = Math.atan2(b.getZ(), b.getX());
                if (b.getX() == 0 && b.getZ() == 0) ang = Math.PI * 2 * t.ordinal() / 7;
                BlockPos melhor = b;
                for (int passo = 200; passo >= 40; passo -= 20) {
                    int x = b.getX() + (int) (Math.cos(ang) * passo), z = b.getZ() + (int) (Math.sin(ang) * passo);
                    if (bioma(l, x, z, chave) && bioma(l, x + 32, z, chave) && bioma(l, x - 32, z, chave) && bioma(l, x, z + 32, chave) && bioma(l, x, z - 32, chave)) {
                        melhor = new BlockPos(x, 0, z); break;
                    }
                }
                r[t.ordinal()] = new Vec3(melhor.getX(), 0, melhor.getZ());
            } else {
                double ang = Math.PI * 2 * t.ordinal() / 7;
                r[t.ordinal()] = new Vec3(Math.cos(ang) * 260, 0, Math.sin(ang) * 260);
            }
            LanternaMod.LOGGER.info("Lanterna: {} passeia em volta de {}, {}", t.nome, (int) r[t.ordinal()].x, (int) r[t.ordinal()].z);
        }
        return r;
    }

    /** O bioma num ponto, pelo gerador (sem carregar o chunk). */
    static boolean bioma(ServerLevel l, int x, int z, ResourceKey<net.minecraft.world.level.biome.Biome> chave) {
        var gen = l.getChunkSource().getGenerator();
        int y = gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, l, l.getChunkSource().randomState());
        return gen.getBiomeSource().getNoiseBiome(x >> 2, y >> 2, z >> 2, l.getChunkSource().randomState().sampler()).is(chave);
    }

    /** As posições (para o teste e para quem quiser mostrar no mapa). */
    public static Vec3 centro(MinecraftServer s, Tropa t) {
        ServerLevel l = s.getLevel(SetorProibido.ENTIDADES);
        if (l == null) return null;
        if (centros == null) centros = achar(l);
        return onde(l, t, centros[t.ordinal()], s.overworld().getGameTime());
    }

    /** 1.9.0: o centro fixo do passeio da entidade (as provas ficam em volta dele). */
    static Vec3 centroFixo(ServerLevel l, Tropa t) {
        if (centros == null) centros = achar(l);
        return centros[t.ordinal()];
    }

    @SubscribeEvent
    public static void parou(ServerStoppedEvent e) { centros = null; }

    private EntidadesDimensao() {}
}
