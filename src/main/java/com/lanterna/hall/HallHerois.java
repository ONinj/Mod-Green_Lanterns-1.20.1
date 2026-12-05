package com.lanterna.hall;

import com.lanterna.LanternaMod;
import com.lanterna.baterias.Tropa;
import com.lanterna.cidade.Cidade;
import com.lanterna.cidade.Obra;
import com.lanterna.cidade.Paleta;
import com.lanterna.lore.LoreWorldData;
import com.lanterna.lore.PlanetLore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 1.0.3: o Hall dos Heróis, na entrada sul da praça da Bateria Central de cada Tropa (prêmio da Corrida da Última Luz).
 *
 *   - um arco sobre a avenida sul, com a placa "Hall dos Heróis";
 *   - a oeste, a estátua do Shadow: uma sombra toda preta, sem rosto, até a revelação do Primeiro Lanterna;
 *   - a leste, a estátua do PizzaMan, "The Newest Light".
 *
 * Clicar numa estátua abre o livro com a lenda. É construído quando alguém chega perto da Bateria Central; com a
 * revelação ({@code /lantern hall reveal}) as placas e a estátua do Shadow mudam.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class HallHerois {
    public static final String SHADOW = "shadow", PIZZAMAN = "pizzaman";
    private static final String REVELADO = "hall:revelado";
    /** Distância (em blocos) da Bateria Central até o meio do Hall, na avenida sul. */
    public static final int Z = 20, X = 8;

    public static boolean revelado(MinecraftServer s) {
        return LoreWorldData.get(s).siteBuilt(REVELADO);
    }

    public static void revelar(MinecraftServer s, boolean sim) {
        var d = LoreWorldData.get(s);
        if (sim) d.markSite(REVELADO); else d.resetSite(REVELADO);
    }

    private static String chave(String planeta, boolean rev) {
        return "hall:" + planeta + ":v2" + (rev ? "r" : "s");
    }

    /** Faz o Hall ser construído de novo neste planeta na próxima visita. */
    public static void refazer(MinecraftServer s, String planeta) {
        var d = LoreWorldData.get(s);
        d.resetSite(chave(planeta, true));
        d.resetSite(chave(planeta, false));
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 40 != 13) return;
        ServerLevel l = p.serverLevel();
        PlanetLore pl = PlanetLore.byPlanet(l.dimension().location().getPath());
        if (pl == null || Tropa.doPlaneta(pl) == null) return;
        BlockPos c = Cidade.CENTRO;
        double dx = p.getX() - c.getX(), dz = p.getZ() - (c.getZ() + Z);
        if (dx * dx + dz * dz > 64 * 64 || Obra.ocupada()) return;
        boolean rev = revelado(p.server);
        String k = chave(pl.planet, rev);
        var d = LoreWorldData.get(p.server);
        if (d.siteBuilt(k)) return;
        BlockPos meio = new BlockPos(c.getX(), 0, c.getZ() + Z);
        if (!l.hasChunkAt(meio.offset(-12, 0, 0)) || !l.hasChunkAt(meio.offset(12, 0, 0))) return;
        d.markSite(k);
        d.resetSite(chave(pl.planet, !rev));
        try {
            construir(l, pl, c, rev);
        } catch (Exception ex) {
            LanternaMod.LOGGER.warn("Lanterna: falha ao montar o Hall dos Heróis em {}", pl.planet, ex);
        }
    }

    /** Monta (ou remonta) o Hall: arco, pedestais, placas e as duas estátuas. */
    public static void construir(ServerLevel l, PlanetLore pl, BlockPos c, boolean rev) {
        // o chão da avenida sul, depois do arco
        int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ() + Z + 7);
        BlockPos m = new BlockPos(c.getX(), y, c.getZ() + Z);
        Paleta pal = Paleta.of(pl);
        BlockState ar = Blocks.AIR.defaultBlockState();

        // tira estátuas antigas
        for (EstatuaEntity e : l.getEntitiesOfClass(EstatuaEntity.class, new AABB(m).inflate(14, 8, 8))) e.discard();

        // o arco sobre a avenida, na entrada do Hall (no lugar dos dois postes da avenida)
        BlockPos arco = m.offset(0, 0, 4);
        for (int s = -1; s <= 1; s += 2) for (int h = 0; h <= 5; h++) set(l, arco.offset(s * 4, h, 0), h == 5 ? pal.luz() : pal.pilar());
        for (int x = -4; x <= 4; x++) set(l, arco.offset(x, 6, 0), Math.abs(x) == 4 || x == 0 ? pal.luz() : pal.faixa());
        placa(l, arco.offset(0, 5, 1), Direction.SOUTH, "hall.lanterna.placa_hall", "hall.lanterna.placa_hall2", null, null);
        placa(l, arco.offset(0, 5, -1), Direction.NORTH, "hall.lanterna.placa_hall", "hall.lanterna.placa_hall2", null, null);

        // os pedestais: o Shadow a oeste, o PizzaMan a leste, um de frente para o outro
        for (int s = -1; s <= 1; s += 2) {
            boolean sombra = s < 0;
            BlockPos ped = m.offset(s * X, 0, 0);
            BlockState base = sombra ? Blocks.POLISHED_BLACKSTONE.defaultBlockState() : pal.destaque();
            BlockState topo = sombra ? Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState() : pal.parede();
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                set(l, ped.offset(x, -1, z), base);
                set(l, ped.offset(x, 0, z), base);
                set(l, ped.offset(x, 1, z), x == 0 && z == 0 ? (sombra ? Blocks.CRYING_OBSIDIAN.defaultBlockState() : pal.luz()) : topo);
                for (int h = 2; h <= 5; h++) set(l, ped.offset(x, h, z), ar);
            }
            // dois pilares atrás do pedestal, com luz no topo
            for (int z = -2; z <= 2; z += 4) for (int h = 0; h <= 4; h++)
                set(l, ped.offset(s * 2, h, z), h == 4 ? (sombra ? Blocks.SOUL_LANTERN.defaultBlockState() : pal.luz()) : (sombra ? base : pal.pilar()));
            // placa na frente do pedestal, virada para a avenida
            Direction frente = sombra ? Direction.EAST : Direction.WEST;
            BlockPos pp = ped.offset(-s * 2, 1, 0);
            if (sombra) {
                if (rev) placa(l, pp, frente, "hall.lanterna.shadow.nome", "hall.lanterna.shadow.titulo1", "hall.lanterna.shadow.titulo2", "hall.lanterna.clique");
                else placa(l, pp, frente, "hall.lanterna.sombra.nome", null, null, "hall.lanterna.clique");
            } else placa(l, pp, frente, "hall.lanterna.pizzaman.nome", "hall.lanterna.pizzaman.titulo1", "hall.lanterna.pizzaman.titulo2", "hall.lanterna.clique");

            EstatuaEntity e = HallEntities.ESTATUA.get().create(l);
            if (e == null) continue;
            e.setHeroi(sombra ? SHADOW : PIZZAMAN);
            e.moveTo(ped.getX() + 0.5, y + 2, ped.getZ() + 0.5, sombra ? -90f : 90f, 0f);
            e.setYHeadRot(e.getYRot());
            l.addFreshEntity(e);
        }
        LanternaMod.LOGGER.info("Lanterna: Hall dos Heróis montado em {} ({})", pl.planet, m);
    }

    private static void set(ServerLevel l, BlockPos p, BlockState s) {
        l.setBlock(p, s, 2);
    }

    /** Placa de parede presa no bloco atrás dela (a frente olha para "frente"). */
    private static void placa(ServerLevel l, BlockPos p, Direction frente, String a, String b, String c, String d) {
        l.setBlock(p, Blocks.DARK_OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, frente), 2);
        if (!(l.getBlockEntity(p) instanceof SignBlockEntity be)) return;
        String[] k = {a, b, c, d};
        SignText t = new SignText().setHasGlowingText(true).setColor(net.minecraft.world.item.DyeColor.WHITE);
        for (int i = 0; i < 4; i++) t = t.setMessage(i, k[i] == null ? Component.empty() : Component.translatable(k[i]));
        be.setText(t, true);
        be.setWaxed(true);
        be.setChanged();
        l.sendBlockUpdated(p, l.getBlockState(p), l.getBlockState(p), 3);
    }

    private HallHerois() {}
}
