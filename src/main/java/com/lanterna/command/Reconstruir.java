package com.lanterna.command;

import com.lanterna.LanternaMod;
import com.lanterna.cidade.Layout;
import com.lanterna.cidade.Obra;
import com.lanterna.lore.PlanetLore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * 0.60.5: /lantern rebuild refaz as estruturas do mod na dimensão em que o jogador está:
 *   - numa Fonte: as salas, o Salão das Memórias (Altar dos Desafios) e a prisão da entidade;
 *   - num planeta das Tropas: a cidade inteira (cidade do povo, quartel com a Bateria Central, palácio de Oa, arena),
 *     pedaço por pedaço (mundos antigos: as estruturas antigas, como antes);
 *   - na Terra: a Cidade Aurora (ou a Vila Aurora dos mundos antigos) e, da saga do Necron, a cratera e o Santuário.
 * Só os blocos: moradores, naves e NPCs que já existem não são duplicados (os que faltarem voltam sozinhos).
 */
public final class Reconstruir {
    public static int executar(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        String fonte = com.lanterna.fonte.Fonte.fonteDe(l);
        if (fonte != null) {
            com.lanterna.fonte.FonteMundo.reconstruir(l, fonte);
            avisar(p, "fonte");
            return 1;
        }
        PlanetLore planeta = PlanetLore.byDimension(l.dimension());
        if (planeta != null) {
            if (!Layout.novo() || planeta == PlanetLore.GENESE) {
                com.lanterna.lore.world.PlanetSites.rebuild(l, planeta);
                avisar(p, "planeta_antigo");
                return 1;
            }
            var planta = com.lanterna.cidade.CidadeUnica.planta(l, planeta);
            int r = (com.lanterna.cidade.CidadeUnica.ALCANCE >> 4) + 1;
            List<ChunkPos> pedacos = new ArrayList<>();
            for (int cx = -r; cx <= r; cx++) for (int cz = -r; cz <= r; cz++) {
                int mx = Math.max(Math.abs((cx << 4) + 8) - 8, 0), mz = Math.max(Math.abs((cz << 4) + 8) - 8, 0);
                if (mx * mx + mz * mz <= com.lanterna.cidade.CidadeUnica.ALCANCE * com.lanterna.cidade.CidadeUnica.ALCANCE) pedacos.add(new ChunkPos(cx, cz));
            }
            refazer(l, p, pedacos, pc -> com.lanterna.cidade.CidadeUnica.gerar(l, planta, pc.x, pc.z,
                    net.minecraft.util.RandomSource.create(((long) pc.x << 32) ^ pc.z)), "planeta");
            return 1;
        }
        if (l.dimension() == Level.OVERWORLD) {
            BlockPos c = com.lanterna.terra.TerraSite.centro;
            if (c != null) {
                if (Layout.novo()) {
                    int r = (com.lanterna.terra.AuroraGeracao.R + 12) >> 4;
                    List<ChunkPos> pedacos = new ArrayList<>();
                    for (int x = -r - 1; x <= r + 1; x++) for (int z = -r - 1; z <= r + 1; z++) pedacos.add(new ChunkPos((c.getX() >> 4) + x, (c.getZ() >> 4) + z));
                    refazer(l, p, pedacos, pc -> com.lanterna.terra.AuroraGeracao.refazerPedaco(l, c, pc.x, pc.z), "aurora");
                } else {
                    com.lanterna.terra.TerraSite.construir(l, c, () -> LanternaMod.LOGGER.info("Lanterna: Vila Aurora refeita"));
                    avisar(p, "aurora");
                }
            }
            // a saga do Necron: a cratera volta a ser cavada do zero e o Santuário é refeito
            com.lanterna.necron.Cratera.refazer(p.server);
            var w = com.lanterna.lore.LoreWorldData.get(p.server);
            w.resetSite("saga:santuario");
            com.lanterna.necron.Escurece.construirSantuario(l);
            avisar(p, "necron");
            return 1;
        }
        p.sendSystemMessage(Component.translatable("cmd.lanterna.rebuild.nada").withStyle(ChatFormatting.GRAY));
        return 0;
    }

    private static void refazer(ServerLevel l, ServerPlayer p, List<ChunkPos> pedacos, java.util.function.Consumer<ChunkPos> passo, String qual) {
        Obra.carregar(l, pedacos);
        com.lanterna.cidade.Desenho.semEntidades = true;
        int[] feitos = {0};
        int n = pedacos.size();
        for (ChunkPos pc : pedacos) Obra.etapa(l, x -> {
            com.lanterna.cidade.Desenho.semEntidades = true;
            try { passo.accept(pc); } catch (Exception e) { LanternaMod.LOGGER.error("Lanterna: falha refazendo o pedaço {}", pc, e); }
            feitos[0]++;
            if (feitos[0] % 100 == 0) p.displayClientMessage(Component.translatable("cmd.lanterna.rebuild.progresso", feitos[0], n).withStyle(ChatFormatting.GRAY), true);
        });
        Obra.etapa(l, x -> {
            com.lanterna.cidade.Desenho.semEntidades = false;
            p.sendSystemMessage(Component.translatable("cmd.lanterna.rebuild.pronto").withStyle(ChatFormatting.GREEN));
        });
        avisar(p, qual);
    }

    private static void avisar(ServerPlayer p, String qual) {
        p.sendSystemMessage(Component.translatable("cmd.lanterna.rebuild." + qual).withStyle(ChatFormatting.AQUA));
    }

    private Reconstruir() {}
}
