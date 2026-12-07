package com.lanterna.parallax;

import com.lanterna.LanternaMod;
import com.lanterna.cidade.Kit;
import com.lanterna.cidade.Obra;
import com.lanterna.cidade.Paleta;
import com.lanterna.corps.BuiltinCorps;
import com.lanterna.item.PowerRingItem;
import com.lanterna.lore.LoreEntities;
import com.lanterna.lore.LoreWorldData;
import com.lanterna.lore.entity.Race;
import com.lanterna.lore.entity.RaceEntity;
import com.lanterna.network.ModNetwork;
import com.lanterna.terra.TerraSite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * 1.1: Porto Celeste, a cidade do Lanterna Verde Dario Vale (saga do Parallax, linha do herói, Capítulo 2).
 *
 * Uma cidade costeira de prédios brancos e vidro azul, com um farol, na Terra, a uns 1.500 blocos da Vila Aurora
 * (o lugar é escolhido uma vez, de preferência perto do mar). É construída quando o primeiro jogador chega ao
 * Capítulo 2. O mundo guarda o estado dela, igual para todos:
 *   construida → destruida (a tempestade do medo) → luz (Dario ergue a cidade de construtos) → Dario partiu.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PortoCeleste {
    public static final int R = 34;
    public static final String TAG = "lanterna_porto_celeste", DARIO = "dario";
    static final String CONSTRUIDA = "porto:construida", DESTRUIDA = "porto:destruida", LUZ = "porto:luz", PARTIU = "porto:dario_partiu";

    /** Centro da praça (servidor e cliente). */
    @Nullable public static volatile BlockPos centro;

    /** Os prédios: dx, dz, meia-largura, meia-profundidade, andares, porta (0 = sul, 1 = norte). */
    static final int[][] PREDIOS = {
            {-17, -17, 6, 5, 3, 0}, {17, -17, 5, 6, 4, 0}, {-17, 17, 6, 5, 2, 1}, {17, 17, 5, 5, 3, 1},
            {-29, -10, 3, 3, 2, 0}, {29, -10, 3, 3, 3, 0}, {-29, 10, 3, 3, 3, 1}, {-8, -28, 4, 3, 2, 0}};
    static final int ANDAR = 4;
    /** O farol (canto nordeste). */
    static final int FX = 27, FZ = 27, FH = 24;

    // ===================== dados =====================

    public static final class Dados extends SavedData {
        @Nullable BlockPos c;

        static Dados ler(CompoundTag t) {
            Dados d = new Dados();
            if (t.contains("x")) d.c = new BlockPos(t.getInt("x"), t.getInt("y"), t.getInt("z"));
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag t) {
            if (c != null) { t.putInt("x", c.getX()); t.putInt("y", c.getY()); t.putInt("z", c.getZ()); }
            return t;
        }

        static Dados get(MinecraftServer s) {
            return s.overworld().getDataStorage().computeIfAbsent(Dados::ler, Dados::new, "lanterna_porto_celeste");
        }
    }

    static boolean estado(MinecraftServer s, String k) { return LoreWorldData.get(s).siteBuilt(k); }
    static void marcar(MinecraftServer s, String k) { LoreWorldData.get(s).markSite(k); }

    @SubscribeEvent
    public static void entrou(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        BlockPos c = Dados.get(p.server).c;
        centro = c;
        ModNetwork.sendTo(p, new Sync(c));
    }

    // ===================== o lugar =====================

    /** Escolhe o lugar (uma vez): a ~1.500 blocos da Vila Aurora, em terra firme, com o mar perto se houver. */
    static BlockPos escolher(ServerLevel l) {
        Dados d = Dados.get(l.getServer());
        if (d.c != null) return d.c;
        BlockPos a = TerraSite.centro != null ? TerraSite.centro : l.getSharedSpawnPos();
        int mar = l.getSeaLevel();
        var src = l.getChunkSource();
        BlockPos melhor = null;
        int nota = Integer.MIN_VALUE;
        for (int i = 0; i < 24; i++) {
            double ang = Math.PI * 2 * i / 24;
            int x = a.getX() + (int) (Math.cos(ang) * 1500), z = a.getZ() + (int) (Math.sin(ang) * 1500);
            int h = src.getGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, l, src.randomState());
            if (h < mar) continue;   // a praça não fica dentro da água
            int pontos = -Math.abs(h - (mar + 4)) * 2;
            // quanto mais lados com o mar a 60-90 blocos, melhor (uma cidade de porto)
            for (int k = 0; k < 8; k++) {
                double b = Math.PI * 2 * k / 8;
                int fx = x + (int) (Math.cos(b) * 75), fz = z + (int) (Math.sin(b) * 75);
                if (src.getGenerator().getBaseHeight(fx, fz, Heightmap.Types.OCEAN_FLOOR_WG, l, src.randomState()) < mar - 2) pontos += 10;
            }
            // terreno plano em volta
            for (int k = 0; k < 4; k++) {
                double b = Math.PI * k / 2;
                int fh = src.getGenerator().getBaseHeight(x + (int) (Math.cos(b) * R), z + (int) (Math.sin(b) * R), Heightmap.Types.OCEAN_FLOOR_WG, l, src.randomState());
                pontos -= Math.abs(fh - h);
            }
            if (pontos > nota) { nota = pontos; melhor = new BlockPos(x, Math.max(h, mar + 1), z); }
        }
        if (melhor == null) melhor = new BlockPos(a.getX() + 1500, mar + 2, a.getZ());
        d.c = melhor;
        d.setDirty();
        centro = melhor;
        ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(), new Sync(melhor));
        LanternaMod.LOGGER.info("Lanterna: Porto Celeste fica em {}", melhor);
        return melhor;
    }

    // ===================== construção =====================

    static Paleta paleta() {
        return new Paleta(Kit.b(Blocks.SMOOTH_STONE), Kit.b(Blocks.WHITE_CONCRETE), Kit.b(Blocks.LIGHT_BLUE_CONCRETE), Kit.b(Blocks.LIGHT_BLUE_STAINED_GLASS_PANE),
                Kit.b(Blocks.SEA_LANTERN), Kit.b(Blocks.SMOOTH_QUARTZ), Kit.b(Blocks.CYAN_TERRACOTTA), Kit.b(Blocks.SEA_LANTERN), Kit.b(Blocks.QUARTZ_PILLAR),
                Blocks.BIRCH_PLANKS, Blocks.BIRCH_STAIRS, Blocks.BIRCH_SLAB, Blocks.WHITE_WOOL, Blocks.LIGHT_BLUE_CARPET, Blocks.WHITE_BED, Blocks.GLASS_PANE);
    }

    private static boolean construindo;

    /** Constrói a cidade (uma vez por mundo), em etapas, sem travar o servidor. */
    public static void garantir(MinecraftServer s) {
        if (estado(s, CONSTRUIDA) || construindo) return;
        construindo = true;
        ServerLevel l = s.overworld();
        BlockPos c = escolher(l);
        Kit k = new Kit(l, paleta());
        List<ChunkPos> pedacos = new ArrayList<>();
        for (int x = -R - 8; x <= R + 8; x += 16) for (int z = -R - 8; z <= R + 8; z += 16) pedacos.add(new ChunkPos(c.offset(x, 0, z)));
        Obra.carregar(l, pedacos);
        for (int x0 = -R - 5; x0 <= R + 5; x0 += 6) {
            int f = x0;
            Obra.etapa(l, lv -> terreno(k, c, f, Math.min(R + 5, f + 5)));
        }
        Obra.etapa(l, lv -> ruas(k, c));
        Obra.etapa(l, lv -> praca(k, c));
        for (int[] p : PREDIOS) Obra.etapa(l, lv -> k.predio(c.offset(p[0], 0, p[1]), p[2], p[3], p[4], ANDAR, p[5] == 0 ? Direction.SOUTH : Direction.NORTH));
        Obra.etapa(l, lv -> farol(k, c));
        Obra.etapa(l, lv -> pessoas(lv, c));
        Obra.etapa(l, lv -> {
            marcar(s, CONSTRUIDA);
            construindo = false;
            LanternaMod.LOGGER.info("Lanterna: Porto Celeste pronta em {}", c);
        });
    }

    private static void terreno(Kit k, BlockPos c, int x0, int x1) {
        for (int dx = x0; dx <= x1; dx++) for (int dz = -R - 5; dz <= R + 5; dz++) {
            int ax = Math.abs(dx), az = Math.abs(dz);
            int x = c.getX() + dx, z = c.getZ() + dz;
            int h = Kit.altura(k.L, x, z);
            if (ax > R || az > R) {
                int dist = Math.max(ax, az) - R;
                int alvo = (int) Math.round(c.getY() + (h - c.getY()) * (dist / 6.0));
                for (int y = alvo; y < Math.max(h, alvo) + 14; y++) k.s(x, y, z, Kit.b(Blocks.AIR));
                for (int y = Math.min(h, alvo) - 3; y < alvo; y++) k.s(x, y, z, Kit.b(y == alvo - 1 ? Blocks.GRASS_BLOCK : Blocks.DIRT));
                continue;
            }
            for (int y = c.getY(); y <= Math.max(h, c.getY()) + 28; y++) k.s(x, y, z, Kit.b(Blocks.AIR));
            for (int y = Math.min(h, c.getY()) - 4; y < c.getY(); y++)
                k.s(x, y, z, Kit.b(y == c.getY() - 1 ? Blocks.GRASS_BLOCK : y > c.getY() - 4 ? Blocks.DIRT : Blocks.STONE));
        }
    }

    private static void ruas(Kit k, BlockPos c) {
        for (int i = -R; i <= R; i++) for (int w = -2; w <= 2; w++) {
            BlockState st = Kit.b(Math.abs(w) == 2 ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_STONE);
            k.s(c.offset(i, -1, w), st);
            k.s(c.offset(w, -1, i), st);
        }
        for (int i = -R + 3; i <= R - 3; i += 8) {
            if (Math.abs(i) < 8) continue;
            for (int s : new int[]{-4, 4}) { poste(k, c.offset(i, 0, s)); poste(k, c.offset(s, 0, i)); }
        }
    }

    private static void poste(Kit k, BlockPos b) {
        k.s(b, Kit.b(Blocks.QUARTZ_PILLAR));
        k.s(b.above(), Kit.b(Blocks.IRON_BARS));
        k.s(b.above(2), Kit.b(Blocks.IRON_BARS));
        k.s(b.above(3), Kit.b(Blocks.SEA_LANTERN));
    }

    private static void praca(Kit k, BlockPos c) {
        for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) {
            boolean anel = Math.abs(dx) == 6 || Math.abs(dz) == 6;
            k.s(c.offset(dx, -1, dz), Kit.b(anel ? Blocks.CYAN_TERRACOTTA : ((dx + dz) % 2 == 0 ? Blocks.SMOOTH_QUARTZ : Blocks.POLISHED_DIORITE)));
        }
        // a fonte com o símbolo da Tropa Verde: um anel de esmeralda
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            boolean borda = Math.abs(dx) == 2 || Math.abs(dz) == 2;
            k.s(c.offset(dx, 0, dz), borda ? Kit.b(Blocks.QUARTZ_SLAB) : Kit.b(Blocks.WATER));
        }
        k.s(c.offset(0, -1, 0), Kit.b(Blocks.SEA_LANTERN));
        k.s(c.offset(0, 0, 0), Kit.b(Blocks.EMERALD_BLOCK));
        k.s(c.offset(0, 1, 0), Kit.b(Blocks.EMERALD_BLOCK));
        k.s(c.offset(0, 2, 0), Kit.b(Blocks.VERDANT_FROGLIGHT));
    }

    private static void farol(Kit k, BlockPos c) {
        BlockPos b = c.offset(FX, 0, FZ);
        for (int y = 0; y < FH; y++)
            for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > 3.2) continue;
                boolean parede = d > 2.2;
                BlockState st = parede ? Kit.b((y / 4) % 2 == 0 ? Blocks.WHITE_CONCRETE : Blocks.RED_CONCRETE) : Kit.b(Blocks.AIR);
                if (y == 0 && !parede) st = Kit.b(Blocks.SMOOTH_STONE);
                k.s(b.offset(dx, y, dz), st);
            }
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            k.s(b.offset(dx, FH, dz), Kit.b(Blocks.SMOOTH_QUARTZ));
            if (Math.abs(dx) == 2 || Math.abs(dz) == 2) k.s(b.offset(dx, FH + 1, dz), Kit.b(Blocks.GLASS));
            k.s(b.offset(dx, FH + 3, dz), Kit.b(Blocks.SMOOTH_QUARTZ_SLAB));
        }
        k.s(b.offset(0, FH + 1, 0), Kit.b(Blocks.SEA_LANTERN));
        k.s(b.offset(0, FH + 2, 0), Kit.b(Blocks.SEA_LANTERN));
        k.s(b.offset(0, 0, -3), Kit.b(Blocks.AIR));
        k.s(b.offset(0, 1, -3), Kit.b(Blocks.AIR));
    }

    /** Os moradores e o Dario na praça. */
    private static void pessoas(ServerLevel l, BlockPos c) {
        if (!estado(l.getServer(), DESTRUIDA)) {
            int[][] onde = {{-9, -9}, {9, -8}, {-8, 9}, {10, 10}, {-20, 0}, {20, 1}, {0, -20}, {1, 21}};
            for (int[] o : onde) {
                RaceEntity e = LoreEntities.typeOf(Race.TERRANO).create(l);
                if (e == null) continue;
                BlockPos at = c.offset(o[0], 0, o[1]);
                e.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, l.random.nextFloat() * 360, 0);
                e.finalizeSpawn(l, l.getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null, null);
                e.setRole("", at);
                e.addTag(TAG);
                l.addFreshEntity(e);
            }
        }
        dario(l);
    }

    /** O Dario (enquanto ele não partiu): de uniforme verde e anel no dedo, ao lado da fonte. */
    @Nullable
    public static RaceEntity dario(ServerLevel l) {
        BlockPos c = centro;
        if (c == null || estado(l.getServer(), PARTIU) || !l.hasChunkAt(c)) return null;
        var lista = l.getEntitiesOfClass(RaceEntity.class, new AABB(c).inflate(R + 20, 40, R + 20), e -> DARIO.equals(e.role()));
        if (!lista.isEmpty()) return lista.get(0);
        RaceEntity e = LoreEntities.typeOf(Race.TERRANO).create(l);
        if (e == null) return null;
        BlockPos at = c.offset(0, 0, 4);
        e.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 180, 0);
        e.finalizeSpawn(l, l.getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null, null);
        e.setRole(DARIO, at);
        e.setCustomName(Component.literal("Dario Vale").withStyle(s -> s.withColor(BuiltinCorps.GREEN.color())));
        e.setCustomNameVisible(true);
        e.setInvulnerable(true);
        e.setItemInHand(InteractionHand.OFF_HAND, PowerRingItem.create(BuiltinCorps.GREEN.id(), BuiltinCorps.GREEN.color(), 100));
        for (EquipmentSlot s : EquipmentSlot.values()) e.setDropChance(s, 0f);
        e.addTag(TAG);
        l.addFreshEntity(e);
        return e;
    }

    // ===================== a tempestade do medo =====================

    /** Ticks desde que a destruição começou (-1 = parada). */
    private static int onda = -1;
    static final int ONDA = 110;

    /** Começa a destruir a cidade (uma vez por mundo); a onda vai do centro para fora. */
    public static void destruir(MinecraftServer s) {
        if (estado(s, DESTRUIDA) || onda >= 0) return;
        marcar(s, DESTRUIDA);
        onda = 0;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || centro == null) return;
        ServerLevel l = e.getServer().overworld();
        if (onda >= 0) {
            double r0 = (R + 6) * Math.pow(onda / (double) ONDA, 0.8), r1 = (R + 6) * Math.pow((onda + 1) / (double) ONDA, 0.8);
            arruinar(l, centro, r0, r1);
            if (onda % 6 == 0) {
                double a = l.random.nextDouble() * Math.PI * 2;
                BlockPos b = centro.offset((int) (Math.cos(a) * r1), 4, (int) (Math.sin(a) * r1));
                l.playSound(null, b, onda % 18 == 0 ? SoundEvents.GENERIC_EXPLODE : SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.AMBIENT, 3f, 0.6f + l.random.nextFloat() * 0.3f);
                l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, b.getX(), b.getY(), b.getZ(), 1, 0, 0, 0, 0);
            }
            if (++onda > ONDA) onda = -1;
        }
        if (luz >= 0) {
            ergueLuz(l, centro, luz);
            if (++luz > LUZ_DURA) luz = -1;
        }
    }

    private static int h(int x, int y, int z) {
        int v = x * 73856093 ^ y * 19349663 ^ z * 83492791;
        v ^= v >>> 13; v *= 0x5bd1e995; return (v ^ (v >>> 15)) & 0x7fffffff;
    }

    /** Um anel da onda: quebra vidro, derruba parede, queima, escurece; os moradores somem. */
    private static void arruinar(ServerLevel l, BlockPos c, double r0, double r1) {
        int ri = (int) Math.ceil(r1);
        for (int dx = -ri; dx <= ri; dx++) for (int dz = -ri; dz <= ri; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d < r0 || d >= r1) continue;
            int x = c.getX() + dx, z = c.getZ() + dz;
            int topo = Math.max(c.getY() + FH + 4, l.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z));
            for (int y = c.getY() - 1; y <= topo; y++) {
                BlockPos p = new BlockPos(x, y, z);
                BlockState st = l.getBlockState(p);
                if (st.isAir()) continue;
                int r = h(x, y, z) % 100;
                int altura = y - c.getY();
                BlockState novo = null;
                if (st.is(Blocks.WATER)) novo = Blocks.AIR.defaultBlockState();
                else if (st.getBlock().getDescriptionId().contains("glass") || st.is(Blocks.SEA_LANTERN) || st.is(Blocks.VERDANT_FROGLIGHT)) novo = Blocks.AIR.defaultBlockState();
                else if (altura <= 0) novo = r < 35 ? Blocks.BLACKSTONE.defaultBlockState() : r < 55 ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : null;
                else {
                    // quanto mais alto, mais cai
                    int cai = Math.min(92, 30 + altura * 5);
                    if (r < cai) novo = Blocks.AIR.defaultBlockState();
                    else if (r < cai + 5) novo = Blocks.BLACKSTONE.defaultBlockState();
                    else if (r < cai + 8) novo = Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
                }
                if (novo != null) l.setBlock(p, novo, 2 | 16);
            }
            // brasa e fogo no chão aqui e ali
            if (h(x, 7, z) % 23 == 0) {
                int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                l.setBlock(new BlockPos(x, y, z), Blocks.FIRE.defaultBlockState(), 3);
            }
        }
        if (r0 < 1) l.sendParticles(new DustParticleOptions(new Vector3f(1f, 0.8f, 0.1f), 4f), c.getX(), c.getY() + 10, c.getZ(), 200, 12, 6, 12, 0);
        // os moradores alcançados pela onda somem
        for (RaceEntity v : l.getEntitiesOfClass(RaceEntity.class, new AABB(c).inflate(r1, 30, r1),
                v -> v.getTags().contains(TAG) && !DARIO.equals(v.role()) && Math.hypot(v.getX() - c.getX(), v.getZ() - c.getZ()) < r1)) {
            l.sendParticles(ParticleTypes.LARGE_SMOKE, v.getX(), v.getY() + 1, v.getZ(), 20, 0.3, 0.6, 0.3, 0.02);
            v.discard();
        }
    }

    // ===================== a cidade de luz =====================

    private static int luz = -1;
    static final int LUZ_DURA = 200;

    /** O Dario ergue a cidade de construtos sobre as ruínas (uma vez por mundo). */
    public static void erguer(MinecraftServer s) {
        if (estado(s, LUZ) || luz >= 0) return;
        marcar(s, LUZ);
        luz = 0;
    }

    /** Um prédio de construto verde a cada 18 ticks (o farol por último). */
    private static void ergueLuz(ServerLevel l, BlockPos c, int t) {
        if (t % 18 != 0) return;
        int i = t / 18;
        if (i < PREDIOS.length) {
            int[] p = PREDIOS[i];
            BlockPos b = c.offset(p[0], 0, p[1]);
            caixa(l, b, p[2], p[3], p[4] * ANDAR);
            l.playSound(null, b, SoundEvents.BEACON_ACTIVATE, SoundSource.AMBIENT, 2f, 1.3f + i * 0.05f);
            l.sendParticles(ParticleTypes.END_ROD, b.getX(), b.getY() + 4, b.getZ(), 60, p[2], 4, p[3], 0.02);
        } else if (i == PREDIOS.length) {
            BlockPos b = c.offset(FX, 0, FZ);
            caixa(l, b, 3, 3, FH);
            l.setBlock(b.above(FH + 1), Blocks.VERDANT_FROGLIGHT.defaultBlockState(), 3);
            l.playSound(null, b, SoundEvents.BEACON_POWER_SELECT, SoundSource.AMBIENT, 2.5f, 1.2f);
        } else if (i == PREDIOS.length + 1) {
            // a fonte volta, de luz
            l.setBlock(c, Blocks.VERDANT_FROGLIGHT.defaultBlockState(), 3);
            l.setBlock(c.above(), Blocks.LIME_STAINED_GLASS.defaultBlockState(), 3);
            l.setBlock(c.above(2), Blocks.VERDANT_FROGLIGHT.defaultBlockState(), 3);
        }
    }

    /** As arestas e as faixas de cada andar de um prédio, em vidro verde com cantos de luz. */
    private static void caixa(ServerLevel l, BlockPos b, int hw, int hd, int alto) {
        for (int y = 0; y <= alto; y++) for (int dx = -hw; dx <= hw; dx++) for (int dz = -hd; dz <= hd; dz++) {
            boolean bx = Math.abs(dx) == hw, bz = Math.abs(dz) == hd;
            if (!bx && !bz) {
                if (y == alto) l.setBlock(b.offset(dx, y, dz), Blocks.GREEN_STAINED_GLASS.defaultBlockState(), 2);
                continue;
            }
            boolean canto = bx && bz, faixa = y % ANDAR == 0;
            BlockPos q = b.offset(dx, y, dz);
            if (canto) l.setBlock(q, (y % 3 == 0 ? Blocks.VERDANT_FROGLIGHT : Blocks.LIME_STAINED_GLASS).defaultBlockState(), 2);
            else if (faixa) l.setBlock(q, Blocks.LIME_STAINED_GLASS.defaultBlockState(), 2);
            else if (l.getBlockState(q).isAir()) l.setBlock(q, Blocks.GREEN_STAINED_GLASS_PANE.defaultBlockState(), 2);
        }
    }

    // ===================== a partida do Dario =====================

    /** O Dario parte para Oa (uma vez por mundo): sobe num feixe verde e some. */
    public static void partir(ServerLevel l) {
        if (estado(l.getServer(), PARTIU)) return;
        RaceEntity d = dario(l);
        marcar(l.getServer(), PARTIU);
        if (d == null) return;
        for (int k = 0; k < 40; k++) l.sendParticles(new DustParticleOptions(new Vector3f(0.3f, 1f, 0.4f), 2.5f), d.getX(), d.getY() + k * 1.5, d.getZ(), 3, 0.2, 0.2, 0.2, 0);
        l.sendParticles(new DustParticleOptions(new Vector3f(1f, 0.82f, 0.12f), 1.5f), d.getX(), d.getY() + 1.2, d.getZ(), 20, 0.4, 0.5, 0.4, 0);
        l.playSound(null, d.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.NEUTRAL, 2f, 0.6f);
        d.discard();
    }

    // ===================== servidor → cliente =====================

    public record Sync(@Nullable BlockPos c) {
        public static void encode(Sync m, FriendlyByteBuf b) {
            b.writeBoolean(m.c != null);
            if (m.c != null) b.writeBlockPos(m.c);
        }

        public static Sync decode(FriendlyByteBuf b) {
            return new Sync(b.readBoolean() ? b.readBlockPos() : null);
        }

        public static void handle(Sync m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> centro = m.c));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Teste: esquece a cidade (o lugar continua o mesmo; os blocos são refeitos quando alguém chegar ao capítulo). */
    public static void zerar(MinecraftServer s) {
        for (String k : new String[]{CONSTRUIDA, DESTRUIDA, LUZ, PARTIU}) LoreWorldData.get(s).resetSite(k);
        onda = -1;
        luz = -1;
        construindo = false;
    }

    private PortoCeleste() {}
}
