package com.lanterna.fonte;

import com.lanterna.LanternaMod;
import com.lanterna.cidade.Obra;
import com.lanterna.lore.LoreEntities;
import com.lanterna.lore.LoreWorldData;
import com.lanterna.lore.entity.boss.ChefeFonte;
import com.lanterna.lore.entity.boss.LoreBoss;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;

/**
 * 0.61.0: só o essencial, no estilo de cada emoção: a plataforma de chegada, a arena (oeste: o Altar dos Desafios, onde
 * acontecem os desafios e as atividades), a ilha do chefe (sul) e a prisão com o caixão (norte). A Forja, o Salão do
 * Conselho e os cristais soltos saíram (FonteMundo.reformar tira os das versões antigas).
 *
 * (antes) O que existe dentro de cada Fonte, em volta da plataforma de chegada (0, 100, 0):
 *
 *   Arquivo da Tropa   (oeste)  um púlpito com o livro de memórias dos Lanternas antigos
 *   Forja de Construtos (leste)  alvos de treino para testar os construtos da Árvore da Luz
 *   Salão do Conselho  (norte)  bancos em roda e o quadro de contratos da Tropa
 *   Ilha do Coração    (sul, no fim da ponte)  o altar onde o Coração da Emoção (o chefe) desperta
 *
 * É construído na primeira vez que alguém entra naquela Fonte.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class FonteMundo {
    public static final BlockPos ILHA = new BlockPos(0, 100, 140);
    /** Nós da Árvore da Luz para o Coração despertar. */
    public static final int NOS_PARA_CHEFE = 8;

    private record Cores(Block vidro, Block luz, Block piso, Block borda) {}

    /** 0.61.0: a paleta de cada Fonte, no estilo da emoção (geometria de Oa, gótico de Korugar, vulcão, tesouro...). */
    private static final Map<String, Cores> CORES = Map.of(
            "verde", new Cores(Blocks.LIME_STAINED_GLASS, Blocks.VERDANT_FROGLIGHT, Blocks.QUARTZ_BLOCK, Blocks.GREEN_CONCRETE),
            "amarelo", new Cores(Blocks.YELLOW_STAINED_GLASS, Blocks.OCHRE_FROGLIGHT, Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_BLACKSTONE),
            "vermelho", new Cores(Blocks.RED_STAINED_GLASS, Blocks.SHROOMLIGHT, Blocks.RED_NETHER_BRICKS, Blocks.BLACKSTONE),
            "laranja", new Cores(Blocks.ORANGE_STAINED_GLASS, Blocks.OCHRE_FROGLIGHT, Blocks.ORANGE_TERRACOTTA, Blocks.GOLD_BLOCK),
            "azul", new Cores(Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.SEA_LANTERN, Blocks.QUARTZ_BRICKS, Blocks.LIGHT_BLUE_CONCRETE),
            "indigo", new Cores(Blocks.PURPLE_STAINED_GLASS, Blocks.PEARLESCENT_FROGLIGHT, Blocks.SMOOTH_SANDSTONE, Blocks.PURPLE_TERRACOTTA),
            "violeta", new Cores(Blocks.MAGENTA_STAINED_GLASS, Blocks.PEARLESCENT_FROGLIGHT, Blocks.AMETHYST_BLOCK, Blocks.PURPUR_BLOCK));

    /** 1.0.3: as cores da Fonte (vidro, luz, piso, borda), para o Hall dos Heróis. */
    public static Block[] cores(String tropa) {
        Cores c = CORES.getOrDefault(tropa, CORES.get("verde"));
        return new Block[]{c.vidro(), c.luz(), c.piso(), c.borda()};
    }

    public static final Map<String, String> CHEFE = Map.of("verde", "colosso_de_jade", "amarelo", "mae_das_sombras", "vermelho", "serpente_escarlate",
            "laranja", "rei_faminto", "azul", "arcanjo_da_aurora", "indigo", "cervo_sereno", "violeta", "rainha_de_cristal");

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 40 != 7) return;
        String tropa = Fonte.fonteDe(p.level());
        if (tropa == null || Obra.ocupada()) return;
        var data = LoreWorldData.get(p.server);
        // 0.61.0: a reforma no estilo de cada emoção (só o essencial: arena, ilha do chefe e a prisão)
        String v = "fonte_" + tropa + ":v061c";
        if (!data.siteBuilt(v)) {
            data.markSite(v);
            data.markSite("fonte_" + tropa + ":salas");
            data.markSite("fonte_" + tropa + ":memorias");
            data.markSite("fonte_" + tropa + ":prisao3");
            reformar(p.serverLevel(), tropa);
            return;
        }
        String site = "fonte_" + tropa + ":salas";
        if (!data.siteBuilt(site)) {
            data.markSite(site);
            construir(p.serverLevel(), tropa);
            return;
        }
        // 0.60.3: o Salão das Memórias (o Arquivo refeito, com o Altar dos Desafios) e os cristais em volta
        String salao = "fonte_" + tropa + ":memorias";
        if (!data.siteBuilt(salao)) {
            data.markSite(salao);
            construirMemorias(p.serverLevel(), tropa);
            return;
        }
        // 0.60.4: a prisão da entidade (ao norte, depois do Salão do Conselho)
        String prisao = "fonte_" + tropa + ":prisao3";
        if (!data.siteBuilt(prisao)) {
            data.markSite(prisao);
            construirPrisao(p.serverLevel(), tropa);
        }
    }

    private static void s(ServerLevel l, BlockPos p, BlockState st) { l.setBlock(p, st, 2); }
    private static BlockState b(Block x) { return x.defaultBlockState(); }

    private static void disco(ServerLevel l, BlockPos c, double r, Block piso, Block borda) {
        int ri = (int) Math.ceil(r);
        for (int dx = -ri; dx <= ri; dx++) for (int dz = -ri; dz <= ri; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > r) continue;
            s(l, c.offset(dx, 0, dz), b(d > r - 1.2 ? borda : ((dx + dz) & 1) == 0 ? piso : borda));
            s(l, c.offset(dx, -1, dz), b(Blocks.BLACK_CONCRETE));
        }
    }

    private static void ponte(ServerLevel l, BlockPos a, BlockPos z, Cores c) {
        int n = (int) Math.max(Math.abs(z.getX() - a.getX()), Math.abs(z.getZ() - a.getZ()));
        Direction lado = Math.abs(z.getX() - a.getX()) > Math.abs(z.getZ() - a.getZ()) ? Direction.SOUTH : Direction.EAST;
        for (int i = 0; i <= n; i++) {
            BlockPos p = new BlockPos(a.getX() + (z.getX() - a.getX()) * i / Math.max(1, n), a.getY(), a.getZ() + (z.getZ() - a.getZ()) * i / Math.max(1, n));
            for (int w = -1; w <= 1; w++) s(l, p.relative(lado, w), b(w == 0 ? c.piso() : c.vidro()));
            if (i % 8 == 4) { s(l, p.relative(lado, 2).above(), b(c.luz())); s(l, p.relative(lado, -2).above(), b(c.luz())); s(l, p.relative(lado, 2), b(c.borda())); s(l, p.relative(lado, -2), b(c.borda())); }
        }
    }

    private static void construir(ServerLevel level, String tropa) {
        Cores c = CORES.getOrDefault(tropa, CORES.get("verde"));
        java.util.List<net.minecraft.world.level.ChunkPos> pedacos = new java.util.ArrayList<>();
        for (int cx = -3; cx <= 2; cx++) for (int cz = -3; cz <= 10; cz++) pedacos.add(new net.minecraft.world.level.ChunkPos(cx, cz));
        Obra.carregar(level, pedacos);
        // Ponte longa e a Ilha do Coração (sul)
        Obra.etapa(level, l -> ponte(l, new BlockPos(0, 100, 7), new BlockPos(0, 100, ILHA.getZ() - 25), c));
        Obra.etapa(level, l -> {
            for (int dx = -27; dx <= 27; dx++) for (int dz = -27; dz <= 27; dz++) for (int y = 101; y <= 116; y++)
                if (dx * dx + dz * dz <= 27 * 27) s(l, ILHA.offset(dx, y - 100, dz), b(Blocks.AIR));
            disco(l, ILHA, 26, c.piso(), c.borda());
            // 0.61.0: a marca da emoção em volta da ilha do chefe
            for (int i = 0; i < 10; i++) {
                double ang = i * Math.PI / 5 + Math.PI / 10;
                tema(l, tropa, ILHA.offset((int) Math.round(Math.cos(ang) * 23), 0, (int) Math.round(Math.sin(ang) * 23)), c, 8 + (i % 3) * 2);
            }
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) s(l, ILHA.offset(dx, 0, dz), b(Blocks.IRON_BLOCK));
            s(l, ILHA.above(), b(Blocks.BEACON));
            s(l, ILHA.above(2), b(c.vidro()));
        });
        Obra.etapa(level, l -> LanternaMod.LOGGER.info("Lanterna: salas da Fonte {} prontas", tropa));
    }

    /** 0.60.5: /lantern rebuild dentro de uma Fonte: refaz as salas, o Salão das Memórias e a prisão. */
    public static void reconstruir(ServerLevel l, String tropa) {
        // os alvos da Forja nascem de novo: tira os antigos para não duplicar
        for (var a : l.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new net.minecraft.world.phys.AABB(new BlockPos(24, 100, 0)).inflate(12),
                e -> e.getType() == LoreEntities.ALVO_TREINO.get())) a.discard();
        reformar(l, tropa);
        var data = LoreWorldData.get(l.getServer());
        data.markSite("fonte_" + tropa + ":salas");
        data.markSite("fonte_" + tropa + ":memorias");
        data.markSite("fonte_" + tropa + ":prisao3");
        // 1.0.3: a reforma limpa o lado leste: o Hall dos Heróis é montado de novo
        com.lanterna.hall.HallHerois.refazer(l.getServer(), "fonte_" + tropa);
    }

    // ===================== 0.61.0: a marca de cada emoção e a reforma =====================

    /** Um "acento" da emoção, de pé no chão em p (altura h): obelisco, espinho gótico, rocha, pilha de ouro... */
    static void tema(ServerLevel l, String tropa, BlockPos p, Cores c, int h) {
        switch (tropa) {
            case "verde" -> {   // obelisco lapidado de Oa
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) s(l, p.offset(dx, 1, dz), b(Blocks.QUARTZ_BLOCK));
                for (int y = 2; y < h; y++) s(l, p.above(y), b(y % 4 == 0 ? Blocks.QUARTZ_PILLAR : c.vidro()));
                s(l, p.above(h), b(c.luz()));
            }
            case "amarelo" -> {   // espinho gótico de Korugar, com pontas laterais
                for (int y = 1; y < h; y++) {
                    int w = y < h / 3 ? 1 : 0;
                    for (int dx = -w; dx <= w; dx++) for (int dz = -w; dz <= w; dz++) s(l, p.offset(dx, y, dz), b(Blocks.POLISHED_BLACKSTONE));
                }
                s(l, p.offset(1, h / 2, 0), b(Blocks.POLISHED_BLACKSTONE_WALL)); s(l, p.offset(-1, h / 2 + 1, 0), b(Blocks.POLISHED_BLACKSTONE_WALL));
                s(l, p.above(h), b(c.luz()));
            }
            case "vermelho" -> {   // rocha vulcânica rachada, com magma na base
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) s(l, p.offset(dx, 0, dz), b(Blocks.MAGMA_BLOCK));
                for (int y = 1; y < h; y++) {
                    int ox = y > h / 2 ? 1 : 0;
                    s(l, p.offset(ox, y, 0), b(y % 3 == 0 ? Blocks.BASALT : Blocks.BLACKSTONE));
                    if (y < h / 2) s(l, p.offset(0, y, 1), b(Blocks.BASALT));
                }
                s(l, p.offset(1, h, 0), b(c.luz()));
            }
            case "laranja" -> {   // um monte de ouro com uma coluna dourada
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                    int alto = 3 - Math.max(Math.abs(dx), Math.abs(dz));
                    for (int y = 1; y <= alto; y++) s(l, p.offset(dx, y, dz), b((dx + dz + y) % 2 == 0 ? Blocks.RAW_GOLD_BLOCK : Blocks.GOLD_BLOCK));
                }
                for (int y = 4; y < h; y++) s(l, p.above(y), b(Blocks.GOLD_BLOCK));
                s(l, p.above(h), b(c.luz()));
            }
            case "azul" -> {   // canteiro de flores com uma coluna de luz
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                    s(l, p.offset(dx, 0, dz), b(Blocks.MOSS_BLOCK));
                    if (dx != 0 || dz != 0) s(l, p.offset(dx, 1, dz), b((dx + dz) % 2 == 0 ? Blocks.BLUE_ORCHID : Blocks.CORNFLOWER));
                }
                for (int y = 1; y < h; y++) s(l, p.above(y), b(Blocks.QUARTZ_PILLAR));
                s(l, p.above(h), b(c.luz()));
            }
            case "indigo" -> {   // totem tribal com fogueira
                for (int y = 1; y < h; y++) s(l, p.above(y), b(y % 3 == 0 ? Blocks.CHISELED_SANDSTONE : Blocks.PURPLE_TERRACOTTA));
                s(l, p.above(h), b(c.luz()));
                s(l, p.offset(1, 1, 1), b(Blocks.SOUL_CAMPFIRE));
            }
            default -> {   // violeta: cristal de ametista apontando para cima
                for (int y = 1; y < h; y++) {
                    int w = y < h / 2 ? 1 : 0;
                    for (int dx = -w; dx <= w; dx++) for (int dz = -w; dz <= w; dz++) if (Math.abs(dx) + Math.abs(dz) <= w) s(l, p.offset(dx, y, dz), b(Blocks.AMETHYST_BLOCK));
                }
                s(l, p.above(h), b(Blocks.AMETHYST_CLUSTER));
                s(l, p.offset(1, 1, 1), b(Blocks.BUDDING_AMETHYST));
            }
        }
    }

    /** 0.61.0: tira a Forja, o Salão do Conselho e os cristais soltos (versões antigas) e refaz tudo no estilo da emoção. */
    private static void reformar(ServerLevel level, String tropa) {
        java.util.List<net.minecraft.world.level.ChunkPos> pedacos = new java.util.ArrayList<>();
        for (int cx = -5; cx <= 5; cx++) for (int cz = -9; cz <= 11; cz++) pedacos.add(new net.minecraft.world.level.ChunkPos(cx, cz));
        Obra.carregar(level, pedacos);
        Obra.etapa(level, l -> {
            // a Forja (leste) e o Conselho (norte), com as pontes
            for (int x = 7; x <= 34; x++) for (int z = -11; z <= 11; z++) for (int y = 98; y <= 108; y++) s(l, new BlockPos(x, y, z), b(Blocks.AIR));
            for (int x = -12; x <= 12; x++) for (int z = -40; z <= -7; z++) for (int y = 98; y <= 108; y++) s(l, new BlockPos(x, y, z), b(Blocks.AIR));
            for (var a : l.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new net.minecraft.world.phys.AABB(new BlockPos(24, 100, 0)).inflate(14),
                    e -> e.getType() == LoreEntities.ALVO_TREINO.get())) a.discard();
            // os cristais soltos (mesmas posições em que foram feitos)
            var r = new java.util.Random(tropa.hashCode());
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI * 2 / 16 + r.nextDouble() * 0.3;
                double dist = 48 + r.nextDouble() * 24;
                BlockPos p = new BlockPos((int) (Math.cos(a) * dist), 104 + r.nextInt(26), (int) (Math.sin(a) * dist) + 40);
                int h = 3 + r.nextInt(5);
                for (int y = -h; y <= h; y++) for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) s(l, p.offset(dx, y, dz), b(Blocks.AIR));
            }
        });
        // a água da cela antiga (0.60.4) que escorreu pelas bordas e virou cachoeira embaixo das ilhas
        for (int x0 = -60; x0 <= 60; x0 += 10) {
            int xa = x0;
            Obra.etapa(level, l -> {
                var m = new BlockPos.MutableBlockPos();
                for (int x = xa; x < xa + 10; x++) for (int z = -145; z <= 20; z++) for (int y = l.getMinBuildHeight(); y <= 104; y++) {
                    m.set(x, y, z);
                    if (!l.getFluidState(m).isEmpty()) s(l, m.immutable(), b(Blocks.AIR));
                }
            });
        }
        construir(level, tropa);
        construirMemorias(level, tropa);
        construirPrisao(level, tropa);
    }

    // ===================== 0.60.3: o Salão das Memórias =====================

    private static void circulo(ServerLevel l, BlockPos c, double r, int y, BlockState st) {
        int n = (int) Math.ceil(r * 8);
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            s(l, new BlockPos(c.getX() + (int) Math.round(Math.cos(a) * r), y, c.getZ() + (int) Math.round(Math.sin(a) * r)), st);
        }
    }

    /** Uma estátua de um Lanterna lendário (de frente para o centro do salão). */
    private static void estatua(ServerLevel l, BlockPos base, Cores c, int nivel) {
        int alto = nivel == 3 ? 2 : 1;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int y = 1; y <= alto; y++)
            s(l, base.offset(dx, y, dz), b(Math.abs(dx) + Math.abs(dz) == 2 ? c.borda() : Blocks.POLISHED_DEEPSLATE));
        BlockPos p = base.above(alto + 1);
        s(l, p, b(c.vidro())); s(l, p.above(), b(c.vidro()));                      // pernas
        s(l, p.above(2), b(c.borda())); s(l, p.above(3), b(c.borda()));            // tronco
        for (Direction d : new Direction[]{Direction.EAST, Direction.WEST}) s(l, p.above(3).relative(d), b(c.vidro()));   // braços
        s(l, p.above(4), b(c.luz()));                                              // cabeça de luz
        if (nivel == 3) for (Direction d : Direction.Plane.HORIZONTAL) s(l, p.above(5).relative(d), b(c.vidro()));   // auréola do lendário
        // o anel brilhando na mão
        s(l, p.above(3).relative(Direction.EAST).above(), b(Blocks.END_ROD));
    }

    private static void construirMemorias(ServerLevel level, String tropa) {
        Cores c = CORES.getOrDefault(tropa, CORES.get("verde"));
        BlockPos m = Desafios.SALAO;
        java.util.List<net.minecraft.world.level.ChunkPos> pedacos = new java.util.ArrayList<>();
        for (int cx = -4; cx <= 0; cx++) for (int cz = -2; cz <= 1; cz++) pedacos.add(new net.minecraft.world.level.ChunkPos(cx, cz));
        Obra.carregar(level, pedacos);
        // limpa o Arquivo antigo e a área do salão
        Obra.etapa(level, l -> {
            for (int dx = -18; dx <= 18; dx++) for (int dz = -18; dz <= 18; dz++) for (int y = 90; y <= 118; y++)
                if (dx * dx + dz * dz <= 18 * 18) s(l, m.offset(dx, y - m.getY(), dz), b(Blocks.AIR));
            for (int x = -17; x <= -6; x++) for (int dz = -2; dz <= 2; dz++) for (int y = 100; y <= 106; y++) s(l, new BlockPos(x, y, dz), b(Blocks.AIR));
        });
        // o piso flutuante: anéis, o anel de luz embutido, o centro brilhando e a base em cone por baixo
        Obra.etapa(level, l -> {
            for (int dx = -17; dx <= 17; dx++) for (int dz = -17; dz <= 17; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz) * 14 / 17.0;
                if (d > 14) continue;
                Block piso = d > 13 ? c.borda() : (d > 9 && d < 10.2) ? c.luz() : d < 2.2 ? c.vidro() : ((int) d) % 3 == 0 ? c.borda() : c.piso();
                s(l, m.offset(dx, 0, dz), b(piso));
                if (d < 2.2) s(l, m.offset(dx, -1, dz), b(c.luz()));
                for (int k = 1; k <= 7; k++) if (d <= 14 - k * 1.9) s(l, m.offset(dx, -k, dz), b(k == 7 ? c.luz() : Blocks.BLACK_CONCRETE));
            }
        });
        // 0.61.0: em volta da arena, a marca da emoção (no lugar das colunas e arcos)
        Obra.etapa(level, l -> {
            for (int i = 0; i < 10; i++) {
                double a = i * Math.PI / 5 + Math.PI / 10;
                BlockPos p = m.offset((int) Math.round(Math.cos(a) * 15.5), 0, (int) Math.round(Math.sin(a) * 15.5));
                if (p.getX() > m.getX() + 9 && Math.abs(p.getZ()) <= 3) continue;   // a entrada, pela ponte
                tema(l, tropa, p, c, 7 + (i % 2) * 3);
            }
        });
        // as quatro estátuas das memórias e o Altar dos Desafios com o livro
        Obra.etapa(level, l -> {
            double[] ang = {Math.PI * 0.75, Math.PI * 1.25, Math.PI * 1.65, Math.PI * 0.35};
            for (int i = 0; i < 4; i++) estatua(l, m.offset((int) Math.round(Math.cos(ang[i]) * 9.5), 0, (int) Math.round(Math.sin(ang[i]) * 9.5)), c, i);
            BlockPos al = Desafios.ALTAR;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) s(l, al.offset(dx, -1, dz), b(Blocks.CRYING_OBSIDIAN));
            s(l, al, b(Blocks.LODESTONE));
            s(l, al.above(), b(c.luz()));
            s(l, al.offset(-2, 0, 0), b(c.borda())); s(l, al.offset(2, 0, 0), b(c.borda()));
            s(l, al.offset(-2, 1, 0), b(Blocks.END_ROD)); s(l, al.offset(2, 1, 0), b(Blocks.END_ROD));
            BlockPos lec = al.offset(0, 0, 2).east(3);
            s(l, lec, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.NORTH));
            if (l.getBlockEntity(lec) instanceof LecternBlockEntity) LecternBlock.tryPlaceBook(null, l, lec, l.getBlockState(lec), livro(tropa));
            ponte(l, new BlockPos(-7, 100, 0), new BlockPos(m.getX() + 13, 100, 0), c);
        });
        Obra.etapa(level, l -> LanternaMod.LOGGER.info("Lanterna: Salão das Memórias da Fonte {} pronto", tropa));
    }

    // ===================== 0.60.4: a prisão da entidade (como a cela da Kurama) =====================

    private static void construirPrisao(ServerLevel level, String tropa) {
        Cores c = CORES.getOrDefault(tropa, CORES.get("verde"));
        java.util.List<net.minecraft.world.level.ChunkPos> pedacos = new java.util.ArrayList<>();
        for (int cx = -4; cx <= 3; cx++) for (int cz = -10; cz <= -2; cz++) pedacos.add(new net.minecraft.world.level.ChunkPos(cx, cz));
        Obra.carregar(level, pedacos);
        // 0.60.6: tira a cela antiga (grades, paredes, água) inteira
        Obra.etapa(level, l -> {
            for (int x = -46; x <= 46; x++) for (int z = -136; z <= -41; z++) for (int y = 92; y <= 146; y++) s(l, new BlockPos(x, y, z), b(Blocks.AIR));
        });
        // a ilha de rocha escura onde o caixão repousa (borda irregular, com fendas de luz da cor da Tropa)
        Obra.etapa(level, l -> {
            var r = new java.util.Random(tropa.hashCode() * 31L);
            for (int x = -44; x <= 44; x++) for (int z = -134; z <= -48; z++) {
                double dx = x, dz = (z + 92) * 0.95;
                double d = Math.sqrt(dx * dx + dz * dz) + Math.sin(Math.atan2(dz, dx) * 7) * 2.2;
                if (d > 43) continue;
                boolean fenda = Math.abs(Math.sin(x * 0.21 + z * 0.13) * Math.cos(z * 0.17 - x * 0.07)) < 0.025;
                s(l, new BlockPos(x, 100, z), b(fenda ? c.luz() : r.nextInt(7) == 0 ? Blocks.COBBLED_DEEPSLATE : r.nextInt(5) == 0 ? Blocks.BLACKSTONE : Blocks.DEEPSLATE));
                int fundo = (int) Math.round((43 - d) * 0.5);
                for (int k = 1; k <= fundo; k++) s(l, new BlockPos(x, 100 - k, z), b(Blocks.DEEPSLATE));
            }
        });
        // os pilares onde as correntes de cima se prendem e as argolas no chão
        Obra.etapa(level, l -> {
            for (int sx : new int[]{-30, 30}) for (int sz : new int[]{-92 + 36, -92 - 36}) {
                for (int y = 101; y <= 131; y++) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                    s(l, new BlockPos(sx + dx, y, sz + dz), b(y % 6 == 0 ? c.borda() : Blocks.POLISHED_BLACKSTONE));
                s(l, new BlockPos(sx, 132, sz), b(c.luz()));
            }
            for (int sx : new int[]{-36, 36}) for (int z = -92 - 31; z <= -92 + 31; z += 7) {
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) s(l, new BlockPos(sx + dx, 100, z + dz), b(Blocks.POLISHED_BLACKSTONE));
                s(l, new BlockPos(sx, 101, z), b(Blocks.CHAIN));
            }
            // barreiras invisíveis em volta do caixão (ninguém atravessa a pedra; o clique nele abre a fala)
            for (int x = -18; x <= 18; x++) for (int z = -119; z <= -65; z++) for (int y = 101; y <= 124; y++) {
                boolean casca = x == -18 || x == 18 || z == -119 || z == -65 || y == 124;
                if (casca) s(l, new BlockPos(x, y, z), b(Blocks.BARRIER));
            }
            // a ponte que vem do Salão do Conselho
            ponte(l, new BlockPos(0, 100, -7), new BlockPos(0, 100, -50), c);
            // 0.61.0: a marca da emoção na borda da ilha da prisão
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4 + Math.PI / 8;
                tema(l, tropa, new BlockPos((int) Math.round(Math.cos(a) * 39), 100, -92 + (int) Math.round(Math.sin(a) * 37)), c, 9 + (i % 2) * 3);
            }
        });
        Obra.etapa(level, l -> LanternaMod.LOGGER.info("Lanterna: a prisão (caixão) da Fonte {} pronta", tropa));
    }

    /** O livro do Arquivo: memórias dos Lanternas antigos daquela Tropa (texto traduzido no cliente). */
    private static ItemStack livro(String tropa) {
        ItemStack s = new ItemStack(Items.WRITTEN_BOOK);
        CompoundTag t = s.getOrCreateTag();
        // o título e o autor de um livro escrito não se traduzem: o nome que aparece vem de display.Name (traduzido)
        t.putString("title", "Arquivo");
        t.putString("author", "Oa");
        CompoundTag display = new CompoundTag();
        display.putString("Name", "{\"translate\":\"item.lanterna.arquivo_fonte\",\"italic\":false}");
        t.put("display", display);
        ListTag pages = new ListTag();
        for (int i = 1; i <= 5; i++) pages.add(StringTag.valueOf("{\"translate\":\"arquivo.lanterna." + tropa + "." + i + "\"}"));
        t.put("pages", pages);
        t.putBoolean("resolved", true);
        return s;
    }

    /** O altar da Ilha: desperta o Coração da Emoção. */
    /** Hora (game time) em que o Coração de cada Fonte caiu: ele leva 20 minutos para despertar de novo. */
    public static final java.util.Map<String, Long> DERROTA = new java.util.concurrent.ConcurrentHashMap<>();

    @SubscribeEvent
    public static void onAltar(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        String tropa = Fonte.fonteDe(p.level());
        if (tropa == null || !e.getPos().equals(ILHA.above())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        ServerLevel l = p.serverLevel();
        String chefe = CHEFE.get(tropa);
        if (!l.getEntitiesOfClass(ChefeFonte.class, new net.minecraft.world.phys.AABB(ILHA).inflate(80)).isEmpty()) {
            p.displayClientMessage(Component.translatable("chefe.lanterna.ja_acordado"), true);
            return;
        }
        Long morte = DERROTA.get(tropa);
        if (morte != null && l.getGameTime() - morte < 24000 && !p.isCreative()) {
            p.displayClientMessage(Component.translatable("chefe.lanterna.descansa", (int) Math.ceil((24000 - (l.getGameTime() - morte)) / 1200.0)), true);
            return;
        }
        long nos = FonteDados.arvore(p).stream().filter(x -> {
            for (var t : com.lanterna.baterias.Tropa.values()) if (t.nome.equals(tropa)) return x.startsWith(t.corps().id().getPath() + ":");
            return false;
        }).count();
        if (nos < NOS_PARA_CHEFE && !p.isCreative()) {
            p.displayClientMessage(Component.translatable("chefe.lanterna.dorme", NOS_PARA_CHEFE, nos), true);
            return;
        }
        var tipo = LoreEntities.bossType(chefe);
        if (tipo == null) return;
        var ent = tipo.create(l);
        if (!(ent instanceof ChefeFonte boss)) return;
        boss.moveTo(ILHA.getX() + 0.5, ILHA.getY() + 1, ILHA.getZ() + 10.5, 180, 0);
        boss.setHome(ILHA);
        boss.finalizeSpawn(l, l.getCurrentDifficultyAt(ILHA), MobSpawnType.EVENT, null, null);
        l.addFreshEntity(boss);
        l.playSound(null, ILHA, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 2f, 0.7f);
        for (ServerPlayer o : l.players()) o.sendSystemMessage(Component.translatable("chefe.lanterna.desperta", boss.getDisplayName()).withStyle(st -> st.withColor(boss.cfg().cor()).withBold(true)));
    }

    private FonteMundo() {}
}
