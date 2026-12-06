package com.lanterna.hall;

import com.lanterna.LanternaMod;
import com.lanterna.baterias.Tropa;
import com.lanterna.cidade.Cidade;
import com.lanterna.cidade.Kit;
import com.lanterna.cidade.Obra;
import com.lanterna.cidade.Paleta;
import com.lanterna.fonte.Fonte;
import com.lanterna.fonte.FonteMundo;
import com.lanterna.lore.LoreWorldData;
import com.lanterna.lore.PlanetLore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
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
 * 1.0.3: o Hall dos Heróis, DENTRO da Bateria Central: na Fonte de cada Tropa (o mundo do outro lado do portal da
 * Bateria), a leste da plataforma de chegada, ligado a ela por uma ponte (prêmio da Corrida da Última Luz).
 *
 *   - um salão redondo com colunas e um anel de luz no alto, e a placa "Hall dos Heróis" na entrada;
 *   - ao norte, a estátua do Shadow (modelo 3D: ajoelhado, o punho do anel selando a Morte): uma sombra toda preta,
 *     sem rosto, até a revelação do Primeiro Lanterna;
 *   - ao sul, a estátua do PizzaMan, "The Newest Light" (de pé, punho para o alto, mochila térmica e caixa de pizza).
 *
 * As duas ficam de frente uma para a outra. Clicar no pedestal abre o livro com a lenda; a placa do pedestal é escrita
 * pelo jogo ({@code EstatuaRenderer}). A revelação ({@code /lantern hall reveal}) troca a estátua e a lenda do Shadow.
 *
 * As versões de teste anteriores punham o Hall na praça da cidade: {@link #limparCidade} tira de lá.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class HallHerois {
    public static final String SHADOW = "shadow", PIZZAMAN = "pizzaman";
    private static final String REVELADO = "hall:revelado";
    /** O meio do Hall dentro da Fonte, o raio do salão e a distância das estátuas ao corredor do meio. */
    public static final BlockPos CENTRO = new BlockPos(40, 100, 0);
    public static final int R = 13, LADO = 7;

    public static boolean revelado(MinecraftServer s) {
        return LoreWorldData.get(s).siteBuilt(REVELADO);
    }

    public static void revelar(MinecraftServer s, boolean sim) {
        var d = LoreWorldData.get(s);
        if (sim) d.markSite(REVELADO); else d.resetSite(REVELADO);
    }

    /** O Hall desta Fonte já existe. */
    private static String chave(String tropa) {
        // v2 na laranja: o PizzaMan no centro e sem o Shadow pequeno (o Shadow grande fica no Salão da Sombra)
        return "hall_fonte:" + tropa + (TROPA_SANTUARIO.equals(tropa) ? ":v2" : ":v1");
    }

    /** A Tropa laranja tem um segundo salão, só com a estátua grande do Shadow. */
    public static final String TROPA_SANTUARIO = "laranja";
    /** Centro do segundo salão, a leste do Hall (ligado por um corredor). */
    public static final BlockPos SANTUARIO = new BlockPos(84, 100, 0);
    public static final int RS = 17;
    /** Tamanho da estátua grande (1 = a normal, de uns 3 blocos): uns 13 blocos de altura. */
    public static final float GIGANTE = 4.3f;

    private static String chaveSantuario(String tropa) {
        return "hall_fonte:" + tropa + ":santuario:v1";
    }

    /** Faz o Hall da Fonte em que o jogador está ser construído de novo. */
    public static void refazer(MinecraftServer s, String dimensao) {
        if (!dimensao.startsWith("fonte_")) return;
        LoreWorldData.get(s).resetSite(chave(dimensao.substring(6)));
        LoreWorldData.get(s).resetSite(chaveSantuario(dimensao.substring(6)));
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 40 != 13 || Obra.ocupada()) return;
        ServerLevel l = p.serverLevel();
        var d = LoreWorldData.get(p.server);
        String tropa = Fonte.fonteDe(l);
        if (tropa != null) {
            if (!d.siteBuilt("fonte_" + tropa + ":v061c")) return;
            if (d.siteBuilt(chave(tropa))) {
                if (!TROPA_SANTUARIO.equals(tropa) || d.siteBuilt(chaveSantuario(tropa))) return;
                double sx = p.getX() - SANTUARIO.getX(), sz = p.getZ() - SANTUARIO.getZ();
                if (sx * sx + sz * sz > 110 * 110 || !l.hasChunkAt(SANTUARIO.offset(RS + 1, 0, RS + 1))
                        || !l.hasChunkAt(SANTUARIO.offset(RS + 1, 0, -RS - 1)) || !l.hasChunkAt(CENTRO.offset(R, 0, 0))) return;
                d.markSite(chaveSantuario(tropa));
                try {
                    construirSantuario(l, tropa);
                } catch (Exception ex) {
                    LanternaMod.LOGGER.warn("Lanterna: falha ao montar o Santuário da Sombra na Fonte {}", tropa, ex);
                }
                return;
            }
            double dx = p.getX() - CENTRO.getX(), dz = p.getZ() - CENTRO.getZ();
            if (dx * dx + dz * dz > 90 * 90 || !l.hasChunkAt(CENTRO.offset(R, 0, R)) || !l.hasChunkAt(CENTRO.offset(-R - 14, 0, -R))) return;
            d.markSite(chave(tropa));
            try {
                construir(l, tropa);
            } catch (Exception ex) {
                LanternaMod.LOGGER.warn("Lanterna: falha ao montar o Hall dos Heróis na Fonte {}", tropa, ex);
            }
            return;
        }
        // a praça da cidade: tira o Hall das versões de teste anteriores
        PlanetLore pl = PlanetLore.byPlanet(l.dimension().location().getPath());
        if (pl == null || Tropa.doPlaneta(pl) == null) return;
        String limpo = "hall:" + pl.planet + ":limpo";
        if (d.siteBuilt(limpo)) return;
        boolean velho = false;
        for (String v : new String[]{"v1s", "v1r", "v2s", "v2r", "v3s", "v3r"}) velho |= d.siteBuilt("hall:" + pl.planet + ":" + v);
        if (!velho) { d.markSite(limpo); return; }
        BlockPos c = Cidade.CENTRO;
        double dx = p.getX() - c.getX(), dz = p.getZ() - (c.getZ() + 20);
        if (dx * dx + dz * dz > 64 * 64 || !l.hasChunkAt(c.offset(-12, 0, 20)) || !l.hasChunkAt(c.offset(12, 0, 20))) return;
        d.markSite(limpo);
        try {
            limparCidade(l, pl, c);
        } catch (Exception ex) {
            LanternaMod.LOGGER.warn("Lanterna: falha ao tirar o Hall antigo da cidade em {}", pl.planet, ex);
        }
    }

    // ===================== o Hall dentro da Fonte =====================

    public static void construir(ServerLevel l, String tropa) {
        Block[] cor = FonteMundo.cores(tropa);
        BlockState vidro = cor[0].defaultBlockState(), luz = cor[1].defaultBlockState(), piso = cor[2].defaultBlockState(), borda = cor[3].defaultBlockState();
        BlockState ar = Blocks.AIR.defaultBlockState();
        BlockPos c = CENTRO;
        boolean laranja = TROPA_SANTUARIO.equals(tropa);
        for (EstatuaEntity e : l.getEntitiesOfClass(EstatuaEntity.class, new AABB(c).inflate(R + 4, 12, R + 4))) e.discard();

        // o chão redondo (com uma estrela de luz no meio) e o espaço livre em cima
        for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
            double dd = Math.sqrt(dx * dx + dz * dz);
            if (dd > R + 0.5) continue;
            for (int y = 1; y <= 12; y++) set(l, c.offset(dx, y, dz), ar);
            boolean estrela = (dx == 0 || dz == 0 || Math.abs(dx) == Math.abs(dz)) && dd <= 4.5;
            set(l, c.offset(dx, 0, dz), dd > R - 0.7 ? borda : estrela ? luz : ((dx + dz) & 1) == 0 ? piso : borda);
            set(l, c.offset(dx, -1, dz), Blocks.BLACK_CONCRETE.defaultBlockState());
        }
        // o corredor do meio (da entrada, a oeste, até o fundo)
        for (int dx = -R + 1; dx <= R - 1; dx++) set(l, c.offset(dx, 0, 0), dx % 3 == 0 ? luz : piso);

        // colunas em roda (menos na entrada, a oeste) e o anel de luz no alto
        for (int i = 0; i < 16; i++) {
            double a = Math.PI * 2 * i / 16;
            int x = (int) Math.round(Math.cos(a) * (R - 1)), z = (int) Math.round(Math.sin(a) * (R - 1));
            if (x < -R + 4 && Math.abs(z) <= 3) continue;
            if (laranja && x > R - 4 && Math.abs(z) <= 3) continue;   // a passagem para o Salão da Sombra
            for (int y = 1; y <= 9; y++) set(l, c.offset(x, y, z), y == 9 ? luz : y % 4 == 0 ? vidro : borda);
        }
        for (int i = 0; i < 96; i++) {
            double a = Math.PI * 2 * i / 96;
            set(l, c.offset((int) Math.round(Math.cos(a) * (R - 1)), 10, (int) Math.round(Math.sin(a) * (R - 1))), vidro);
            set(l, c.offset((int) Math.round(Math.cos(a) * (R - 2)), 10, (int) Math.round(Math.sin(a) * (R - 2))), vidro);
        }
        // a entrada: o arco com a placa
        BlockPos ent = c.offset(-R + 1, 0, 0);
        for (int z = -3; z <= 3; z += 6) for (int y = 1; y <= 7; y++) set(l, ent.offset(0, y, z), y == 7 ? luz : borda);
        for (int z = -3; z <= 3; z++) set(l, ent.offset(0, 8, z), Math.abs(z) == 3 || z == 0 ? luz : borda);
        placa(l, ent.offset(-1, 8, 0), Direction.WEST, "hall.lanterna.placa_hall", "hall.lanterna.placa_hall2");
        placa(l, ent.offset(1, 8, 0), Direction.EAST, "hall.lanterna.placa_hall", "hall.lanterna.placa_hall2");

        // a ponte da plataforma de chegada até a entrada
        for (int x = 6; x < c.getX() - R + 1; x++) for (int w = -2; w <= 2; w++) {
            set(l, new BlockPos(x, c.getY(), w), Math.abs(w) == 2 ? vidro : (w == 0 && x % 4 == 0) ? luz : piso);
            for (int y = 1; y <= 3; y++) set(l, new BlockPos(x, c.getY() + y, w), ar);
        }

        // Fonte Laranja: só o PizzaMan, no centro, olhando para a entrada (o Shadow grande fica no Salão da Sombra)
        if (laranja) {
            EstatuaEntity e = HallEntities.ESTATUA.get().create(l);
            if (e != null) {
                e.setHeroi(PIZZAMAN);
                e.moveTo(c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5, 90f, 0f);
                l.addFreshEntity(e);
            }
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
                if (Math.abs(dx) == 2 || Math.abs(dz) == 2) set(l, c.offset(dx, 0, dz), luz);
        }
        // as estátuas: o Shadow ao norte, o PizzaMan ao sul, de frente uma para a outra (a placa para o corredor)
        for (int s = -1; s <= 1 && !laranja; s += 2) {
            boolean sombra = s < 0;
            EstatuaEntity e = HallEntities.ESTATUA.get().create(l);
            if (e == null) continue;
            e.setHeroi(sombra ? SHADOW : PIZZAMAN);
            e.moveTo(c.getX() + 0.5, c.getY() + 1, c.getZ() + s * LADO + 0.5, sombra ? 0f : 180f, 0f);
            l.addFreshEntity(e);
            // um degrau de luz em volta do pedestal
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
                if (Math.abs(dx) == 2 || Math.abs(dz) == 2) set(l, c.offset(dx, 0, s * LADO + dz), sombra ? Blocks.POLISHED_BLACKSTONE.defaultBlockState() : luz);
        }
        LanternaMod.LOGGER.info("Lanterna: Hall dos Heróis montado na Fonte {} ({})", tropa, c);
    }

    /**
     * O segundo salão (só na Fonte laranja): um corredor sai do lado leste do Hall e chega a um salão redondo e alto,
     * com a estátua grande do Shadow (uns 13 blocos) olhando para a entrada.
     */
    public static void construirSantuario(ServerLevel l, String tropa) {
        Block[] cor = FonteMundo.cores(tropa);
        BlockState vidro = cor[0].defaultBlockState(), luz = cor[1].defaultBlockState(), piso = cor[2].defaultBlockState(), borda = cor[3].defaultBlockState();
        BlockState ar = Blocks.AIR.defaultBlockState(), preto = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
        BlockPos c = SANTUARIO;
        int alto = 20;
        for (EstatuaEntity e : l.getEntitiesOfClass(EstatuaEntity.class, new AABB(c).inflate(RS + 4, 30, RS + 4))) e.discard();

        // o chão redondo: anéis de pedra e luz, com um caminho até a estátua
        for (int dx = -RS; dx <= RS; dx++) for (int dz = -RS; dz <= RS; dz++) {
            double dd = Math.sqrt(dx * dx + dz * dz);
            if (dd > RS + 0.5) continue;
            for (int y = 1; y <= alto + 2; y++) set(l, c.offset(dx, y, dz), ar);
            BlockState chao = dd > RS - 0.7 ? borda : ((int) dd % 4 == 0) ? luz : ((dx + dz) & 1) == 0 ? piso : borda;
            if (dd <= 6.5) chao = ((int) dd == 6) ? luz : preto;  // o chão escuro em volta do pedestal
            set(l, c.offset(dx, 0, dz), chao);
            set(l, c.offset(dx, -1, dz), Blocks.BLACK_CONCRETE.defaultBlockState());
        }
        for (int dx = -RS + 1; dx <= -7; dx++) for (int w = -1; w <= 1; w++) set(l, c.offset(dx, 0, w), w == 0 && dx % 3 == 0 ? luz : piso);

        // colunas altas em roda (menos na entrada, a oeste) e dois anéis de vidro no alto
        for (int i = 0; i < 20; i++) {
            double a = Math.PI * 2 * i / 20;
            int x = (int) Math.round(Math.cos(a) * (RS - 1)), z = (int) Math.round(Math.sin(a) * (RS - 1));
            if (x < -RS + 4 && Math.abs(z) <= 3) continue;
            for (int y = 1; y <= alto - 1; y++) set(l, c.offset(x, y, z), y == alto - 1 ? luz : y % 5 == 0 ? vidro : borda);
        }
        for (int i = 0; i < 140; i++) {
            double a = Math.PI * 2 * i / 140;
            for (int r = RS - 2; r <= RS - 1; r++)
                set(l, c.offset((int) Math.round(Math.cos(a) * r), alto, (int) Math.round(Math.sin(a) * r)), vidro);
        }

        // o corredor do Hall até aqui (abre as colunas do lado leste do Hall)
        BlockPos h = CENTRO;
        for (int z = -3; z <= 3; z++) for (int y = 1; y <= 9; y++) set(l, h.offset(R - 1, y, z), ar);
        int x0 = h.getX() + R - 2, x1 = c.getX() - RS + 1;
        for (int x = x0; x <= x1; x++) for (int w = -3; w <= 3; w++) {
            BlockPos q = new BlockPos(x, c.getY(), w);
            boolean lado = Math.abs(w) == 3;
            if (x > h.getX() + R) {
                set(l, q, lado ? borda : (w == 0 && x % 3 == 0) ? luz : piso);
                set(l, q.below(), Blocks.BLACK_CONCRETE.defaultBlockState());
                for (int y = 1; y <= 7; y++) set(l, q.above(y), lado ? (y == 7 ? luz : y % 3 == 0 ? vidro : borda) : y == 7 ? vidro : ar);
            } else if (!lado) {
                set(l, q, (w == 0 && x % 3 == 0) ? luz : piso);
            }
        }
        // a placa na saída do Hall
        BlockPos arco = new BlockPos(h.getX() + R + 1, c.getY(), 0);
        for (int z = -3; z <= 3; z++) set(l, arco.offset(0, 8, z), Math.abs(z) == 3 || z == 0 ? luz : borda);
        for (int z = -3; z <= 3; z += 6) set(l, arco.offset(0, 8, z).above(), luz);
        placa(l, arco.offset(-1, 8, 0), Direction.WEST, "hall.lanterna.placa_santuario", "hall.lanterna.placa_santuario2");
        placa(l, arco.offset(1, 8, 0), Direction.EAST, "hall.lanterna.placa_santuario", "hall.lanterna.placa_santuario2");

        // a estátua grande, olhando para a entrada (oeste)
        EstatuaEntity e = HallEntities.ESTATUA.get().create(l);
        if (e != null) {
            e.setHeroi(SHADOW);
            e.setTamanho(GIGANTE);
            e.moveTo(c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5, 90f, 0f);
            l.addFreshEntity(e);
        }
        LanternaMod.LOGGER.info("Lanterna: Santuário da Sombra montado na Fonte {} ({})", tropa, c);
    }

    // ===================== limpeza da praça da cidade (versões de teste) =====================

    private static void limparCidade(ServerLevel l, PlanetLore pl, BlockPos c) {
        int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ() + 27);
        BlockPos m = new BlockPos(c.getX(), y, c.getZ() + 20);
        Paleta pal = Paleta.of(pl);
        BlockState ar = Blocks.AIR.defaultBlockState();
        for (EstatuaEntity e : l.getEntitiesOfClass(EstatuaEntity.class, new AABB(m).inflate(14, 8, 8))) e.discard();
        // o arco (v2/v3) e o da v1
        for (BlockPos arco : new BlockPos[]{m.offset(0, 0, 4), m}) {
            int w = arco == m ? 5 : 4;
            for (int z = -1; z <= 1; z++) for (int x = -w; x <= w; x++) for (int h = 5; h <= 6; h++) {
                BlockPos q = arco.offset(x, h, z);
                BlockState v = l.getBlockState(q);
                if (v.is(Blocks.DARK_OAK_WALL_SIGN) || (z == 0 && h == 6 && (v.equals(pal.luz()) || v.equals(pal.faixa())))) set(l, q, ar);
            }
            for (int s = -1; s <= 1; s += 2) for (int h = 0; h <= 5; h++) {
                BlockPos q = arco.offset(s * w, h, 0);
                if (l.getBlockState(q).equals(pal.pilar()) || l.getBlockState(q).equals(pal.luz())) set(l, q, ar);
            }
        }
        // os pedestais de blocos (v1/v2), as colunas e as placas
        for (int s = -1; s <= 1; s += 2) {
            BlockPos ped = m.offset(s * 8, 0, 0);
            if (l.getBlockState(ped.offset(-s * 2, 1, 0)).is(Blocks.DARK_OAK_WALL_SIGN)) set(l, ped.offset(-s * 2, 1, 0), ar);
            for (int z = -2; z <= 2; z += 4) {
                BlockState t = l.getBlockState(ped.offset(s * 2, 4, z));
                if (t.is(Blocks.SOUL_LANTERN) || t.equals(pal.luz())) set(l, ped.offset(s * 2, 4, z), ar);
                BlockState v = l.getBlockState(ped.offset(s * 2, 0, z));
                if (v.is(Blocks.POLISHED_BLACKSTONE) || v.equals(pal.pilar())) for (int h = 0; h <= 3; h++) set(l, ped.offset(s * 2, h, z), ar);
            }
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                BlockState a = l.getBlockState(ped.offset(x, 0, z)), b = l.getBlockState(ped.offset(x, 1, z));
                if (a.is(Blocks.POLISHED_BLACKSTONE) || b.is(Blocks.POLISHED_BLACKSTONE_BRICKS) || b.is(Blocks.CRYING_OBSIDIAN) || a.equals(pal.destaque())
                        || b.equals(pal.parede()) || b.equals(pal.luz())) {
                    int ax = ped.getX() + x - c.getX(), az = ped.getZ() + z - c.getZ();
                    set(l, ped.offset(x, -1, z), ((ax + az) & 7) == 0 ? pal.parede() : pal.chao());
                    for (int h = 0; h <= 1; h++) set(l, ped.offset(x, h, z), ar);
                }
            }
        }
        // os postes da avenida que o arco tinha substituído
        Kit k = new Kit(l, pal);
        for (int s = -1; s <= 1; s += 2) {
            BlockPos base = new BlockPos(c.getX() + s * 4, y, c.getZ() + 24);
            if (l.getBlockState(base).isAir()) k.poste(base, 3);
        }
        for (var it : l.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(m).inflate(14, 8, 8))) it.discard();
        LanternaMod.LOGGER.info("Lanterna: Hall antigo tirado da praça de {} (agora fica dentro da Bateria, na Fonte)", pl.planet);
    }

    private static void set(ServerLevel l, BlockPos p, BlockState s) {
        l.setBlock(p, s, 2 | 16);
    }

    /** Placa de parede (a frente olha para "frente"), com 2 linhas brilhando. */
    private static void placa(ServerLevel l, BlockPos p, Direction frente, String a, String b) {
        l.setBlock(p, Blocks.DARK_OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, frente), 2);
        if (!(l.getBlockEntity(p) instanceof SignBlockEntity be)) return;
        SignText t = new SignText().setHasGlowingText(true).setColor(net.minecraft.world.item.DyeColor.WHITE)
                .setMessage(1, Component.translatable(a)).setMessage(2, Component.translatable(b));
        be.setText(t, true);
        be.setWaxed(true);
        be.setChanged();
        l.sendBlockUpdated(p, l.getBlockState(p), l.getBlockState(p), 3);
    }

    private HallHerois() {}
}
