package com.lanterna.parallax;

import com.lanterna.LanternaMod;
import com.lanterna.capability.ModCapabilities;
import com.lanterna.capability.RingData;
import com.lanterna.corps.CorpsDefinition;
import com.lanterna.corps.CorpsManager;
import com.lanterna.fonte.FonteDados;
import com.lanterna.item.PowerRingItem;
import com.lanterna.lore.LoreEntities;
import com.lanterna.lore.LoreItems;
import com.lanterna.lore.LoreWorldData;
import com.lanterna.lore.entity.Race;
import com.lanterna.lore.entity.RaceEntity;
import com.lanterna.mission.LoreData;
import com.lanterna.mission.Mission;
import com.lanterna.mission.MissionManager;
import com.lanterna.mission.Objective;
import com.lanterna.mission.Objective.Type;
import com.lanterna.necron.Cenas;
import com.lanterna.necron.ProximaSaga;
import com.lanterna.necron.SagaNecron;
import com.lanterna.necron.Tentacao;
import com.lanterna.power.EquipmentHelper;
import com.lanterna.power.RingPowers;
import com.lanterna.terra.TerraSite;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 2.3.0: saga do Parallax, linha 2 (Eu Sou o Medo), a abertura. Para quem terminou a saga do Necron como Arauto da Morte.
 *
 *  medo_1  A Partida do Necron  cena: a Terra morta, o Necron sobe e parte para longe, para nunca mais voltar.
 *  medo_2  A Purificação         cena: os Lanternas da Resistência descem em volta do Arauto e o purificam à força.
 *                                O anel negro se parte; o jogador acorda com o anel da Tropa de origem.
 *  medo_3  A Volta a Aurora      ir até a Vila Aurora: ela está destruída (a onda escura derruba a vila uma vez por mundo).
 *  medo_4  A Cidade de Luz       em Aurora, apertar um construto UMA vez: uma cidade inteira de construtos se ergue na cor
 *                                da Tropa dele. Em 15 s o anel cai para 10%; nesta parte da história, não desce disso.
 *  medo_5  O Guardião            cena: um Guardião vem recolher o anel. O jogador não deixa, e o Guardião cai.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class LinhaMedo {
    public static final String COMECOU = "medo_comecou";
    static final String RUINAS = "aurora:medo_ruinas";
    public static final int COR = 0xE8B020;
    static final int R = 75, ONDA = 60, CIDADE_DURA = 15 * 20, PISO = 10;
    static final String TAG_ATOR = "lanterna_medo_ator";

    /** Os passos agendados de cada jogador: evento → tick do servidor. */
    private static final Map<UUID, Map<String, Long>> AGENDA = new HashMap<>();
    /** Quando a cidade de luz começou (para a carga cair em 15 s). */
    private static final Map<UUID, Long> CIDADE = new HashMap<>();
    private static int onda = -1;
    private static int luz = -1;
    private static int luzCor = 0x40FF40;

    public static boolean eDoMedo(String id) { return id.startsWith("medo_"); }

    @Nullable
    public static Mission mission(String id) {
        BlockPos c = TerraSite.centro;
        return switch (id) {
            case "medo_1" -> m(id, Objective.of(Type.FONTE, "medo:partida", 1, null, null), "medo_2");
            case "medo_2" -> m(id, Objective.of(Type.FONTE, "medo:purificado", 1, null, null), "medo_3");
            case "medo_3" -> m(id, Objective.of(Type.FONTE, "medo:aurora", 1, "earth", c), "medo_4");
            case "medo_4" -> m(id, Objective.of(Type.FONTE, "medo:cidade", 1, "earth", c), "medo_5");
            case "medo_5" -> m(id, Objective.of(Type.FONTE, "medo:guardiao", 1, "earth", c), "medo_6");
            default -> Crepusculo.mission(id);
        };
    }

    private static Mission m(String id, Objective o, @Nullable String next) {
        return new Mission(id, "principal", COR, List.of(o), () -> {
            List<ItemStack> l = new ArrayList<>();
            l.add(new ItemStack(LoreItems.MERITO.get(), 2));
            if (id.equals("medo_3")) l.add(new ItemStack(Items.GOLDEN_APPLE, 2));
            return l;
        }, 60, next, null);
    }

    private static boolean emAurora(ServerPlayer p, double r) {
        BlockPos c = TerraSite.centro;
        return c != null && p.level().dimension() == Level.OVERWORLD && Math.hypot(p.getX() - c.getX(), p.getZ() - c.getZ()) < r;
    }

    private static void agendar(ServerPlayer p, String ev, int daqui) {
        AGENDA.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).put(ev, p.server.getTickCount() + (long) daqui);
    }

    private static void ponto(ServerPlayer p, String k) {
        FonteDados.chamado(p, k, 1);
        LoreData d = MissionManager.data(p);
        if (d != null) { MissionManager.evaluate(p, d); MissionManager.sync(p, d); }
    }

    // ===================== tick =====================

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        if (p.tickCount % 100 == 63) comecar(p);
        Map<String, Long> ag = AGENDA.get(p.getUUID());
        if (ag != null && !ag.isEmpty()) {
            long agora = p.server.getTickCount();
            for (String ev : new ArrayList<>(ag.keySet())) {
                if (ag.get(ev) > agora) continue;
                ag.remove(ev);
                evento(p, ev);
            }
        }
        LoreData d = MissionManager.data(p);
        if (d == null) return;
        if (p.tickCount % 20 == 11) {
            if (d.isActive("medo_3")) volta(p);
            if (d.isActive("medo_4") && emAurora(p, R) && p.tickCount % 200 == 11)
                p.displayClientMessage(Component.translatable("medo.lanterna.dica_cidade").withStyle(ChatFormatting.GOLD), true);
        }
        if (d.isActive("medo_4") || d.isActive("medo_5") || d.isActive("medo_6") || d.isActive("medo_7")) carga(p);
    }

    @SubscribeEvent
    public static void servidor(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        BlockPos c = TerraSite.centro;
        if (c == null) { onda = -1; luz = -1; return; }
        ServerLevel l = e.getServer().overworld();
        if (onda >= 0) {
            double r0 = R * Math.pow(onda / (double) ONDA, 0.8), r1 = R * Math.pow((onda + 1) / (double) ONDA, 0.8);
            arruinar(l, c, r0, r1);
            if (onda % 6 == 0) {
                double a = l.random.nextDouble() * Math.PI * 2;
                BlockPos b = c.offset((int) (Math.cos(a) * r1), 4, (int) (Math.sin(a) * r1));
                l.playSound(null, b, onda % 18 == 0 ? SoundEvents.GENERIC_EXPLODE : SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.AMBIENT, 3f, 0.5f);
                l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, b.getX(), b.getY(), b.getZ(), 1, 0, 0, 0, 0);
            }
            if (++onda > ONDA) onda = -1;
        }
        if (luz >= 0) {
            ergueLuz(l, c, luz);
            if (++luz > 5 * (PortoCeleste.PASSOS + 3)) luz = -1;
        }
    }

    // ===================== começo: a Partida e a Purificação =====================

    private static void comecar(ServerPlayer p) {
        if (SagaNecron.tag(p).getBoolean(COMECOU)) return;
        if (!ProximaSaga.destinoParallax(p) || !ProximaSaga.parallaxDesperto(p.server)) return;
        LoreData d = MissionManager.data(p);
        if (d == null || Cenas.emCena(p) || SagaNecron.assistindo(p)) return;
        if (d.active().keySet().stream().anyMatch(k -> k.startsWith("necron_"))) return;
        SagaNecron.tag(p).putBoolean(COMECOU, true);
        MissionManager.start(p, "medo_1");
        Cenas.mostrar(p, "medo_partida", p.position());
        agendar(p, "partida", Cenas.duracao("medo_partida"));
        LanternaMod.LOGGER.info("Lanterna: a linha 2 (Eu Sou o Medo) começa para {}", p.getGameProfile().getName());
    }

    /** Os passos que acontecem no fim (ou no meio) de uma cena. */
    private static void evento(ServerPlayer p, String ev) {
        switch (ev) {
            case "partida" -> {
                ponto(p, "medo:partida");
                purificadores(p);
                Cenas.mostrar(p, "medo_purificacao", p.position());
                agendar(p, "feixes", 70);
                agendar(p, "purificado", Cenas.duracao("medo_purificacao"));
            }
            case "feixes" -> p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 2f, 0.6f);
            case "purificado" -> {
                purificar(p);
                limparAtores(p);
                ponto(p, "medo:purificado");
                p.sendSystemMessage(Component.translatable("medo.lanterna.acordou").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            }
            case "aurora_fim" -> ponto(p, "medo:aurora");
            case "guardiao" -> {
                Vec3 g = guardiao(p);
                Cenas.mostrar(p, "medo_guardiao", p.position(), g);
                agendar(p, "guardiao_cai", 225);
                agendar(p, "guardiao_fim", Cenas.duracao("medo_guardiao"));
            }
            case "guardiao_cai" -> {
                ServerLevel l = p.serverLevel();
                for (RaceEntity g : atores(p)) {
                    int cor = corDe(p);
                    l.sendParticles(new DustParticleOptions(new Vector3f(((cor >> 16) & 255) / 255f, ((cor >> 8) & 255) / 255f, (cor & 255) / 255f), 2.5f),
                            g.getX(), g.getY() + 1, g.getZ(), 120, 0.5, 1, 0.5, 0.05);
                    l.sendParticles(ParticleTypes.FLASH, g.getX(), g.getY() + 1, g.getZ(), 1, 0, 0, 0, 0);
                    l.playSound(null, g.blockPosition(), SoundEvents.WARDEN_DEATH, SoundSource.HOSTILE, 1.5f, 1.4f);
                }
                limparAtores(p);
            }
            case "guardiao_fim" -> {
                ponto(p, "medo:guardiao");
                p.sendSystemMessage(Component.translatable("medo.lanterna.depois_guardiao").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
            }
            default -> {}
        }
    }

    /** Os sete Lanternas da Resistência descem em volta do Arauto (só para a cena dele). */
    private static void purificadores(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        String[] tropas = {"red", "orange", "yellow", "green", "blue", "indigo", "violet"};
        for (int i = 0; i < tropas.length; i++) {
            double a = i * Math.PI * 2 / tropas.length;
            Vec3 at = p.position().add(Math.cos(a) * 6, 2.5, Math.sin(a) * 6);
            RaceEntity e = ator(p, Race.TERRANO, at, Component.translatable("medo.lanterna.resistencia." + tropas[i]));
            if (e == null) continue;
            CorpsDefinition def = CorpsManager.get(LanternaMod.id(tropas[i]));
            if (def != null) e.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, PowerRingItem.create(def.id(), def.color(), -1));
            olhar(e, p.position().add(0, 1, 0));
        }
    }

    /** O anel negro se parte: volta o anel da Tropa de origem, limpo. A Morte deixa o jogador. */
    private static void purificar(ServerPlayer p) {
        String tropa = SagaNecron.tag(p).getString("origem");
        if (tropa.isEmpty()) tropa = SagaNecron.tag(p).getString("tropa");
        CorpsDefinition def = CorpsManager.get(LanternaMod.id(tropa.isEmpty() ? "green" : tropa));
        if (def == null) def = CorpsManager.get(LanternaMod.id("green"));
        ItemStack velho = EquipmentHelper.take(p, RingData.RING_SLOT);
        ItemStack novo = PowerRingItem.create(def.id(), def.color(), -1);
        PowerRingItem.setOwner(novo, p);
        EquipmentHelper.equip(p, RingData.RING_SLOT, novo);
        SagaNecron.tag(p).putBoolean("corrompido", false);
        if (p.getUUID().equals(com.lanterna.morte.AnelPreto.dono(p.server))) com.lanterna.morte.AnelPreto.liberar(p.server);
        ServerLevel l = p.serverLevel();
        l.sendParticles(ParticleTypes.FLASH, p.getX(), p.getY() + 1, p.getZ(), 2, 0, 0, 0, 0);
        l.sendParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY() + 1, p.getZ(), 80, 0.4, 0.6, 0.4, 0.12);
        l.playSound(null, p.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.5f, 0.6f);
        LanternaMod.LOGGER.info("Lanterna: {} foi purificado (anel negro {} → {})", p.getGameProfile().getName(), velho.isEmpty() ? "-" : "partido", def.id());
    }

    // ===================== A Volta a Aurora =====================

    private static void volta(ServerPlayer p) {
        if (FonteDados.chamado(p, "medo:aurora") > 0) return;
        BlockPos c = TerraSite.centro;
        if (c == null) { ponto(p, "medo:aurora"); return; }
        LoreWorldData w = LoreWorldData.get(p.server);
        // a onda escura derruba a vila (uma vez por mundo) quando o jogador se aproxima
        if (!w.siteBuilt(RUINAS) && emAurora(p, 260) && onda < 0) {
            w.markSite(RUINAS);
            onda = 0;
            LanternaMod.LOGGER.info("Lanterna: a Vila Aurora cai (linha 2)");
        }
        if (onda >= 0 || !emAurora(p, 55) || Cenas.emCena(p) || AGENDA.getOrDefault(p.getUUID(), Map.of()).containsKey("aurora_fim")) return;
        Cenas.mostrar(p, "medo_aurora", Vec3.atBottomCenterOf(noChao(p.serverLevel(), c)), p.position());
        agendar(p, "aurora_fim", Cenas.duracao("medo_aurora"));
    }

    private static int h(int x, int y, int z) {
        int v = x * 73856093 ^ y * 19349663 ^ z * 83492791;
        v ^= v >>> 13; v *= 0x5bd1e995; return (v ^ (v >>> 15)) & 0x7fffffff;
    }

    /** Um anel da onda: vidro quebra, paredes caem, o chão escurece, fogo aqui e ali. */
    private static void arruinar(ServerLevel l, BlockPos c, double r0, double r1) {
        int ri = (int) Math.ceil(r1);
        for (int dx = -ri; dx <= ri; dx++) for (int dz = -ri; dz <= ri; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d < r0 || d >= r1) continue;
            int x = c.getX() + dx, z = c.getZ() + dz;
            int topo = Math.min(c.getY() + 45, l.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z));
            for (int y = c.getY() - 1; y <= topo; y++) {
                BlockPos q = new BlockPos(x, y, z);
                BlockState st = l.getBlockState(q);
                if (st.isAir() || st.is(Blocks.BEDROCK)) continue;
                int r = h(x, y, z) % 100, alt = y - c.getY();
                BlockState novo = null;
                if (st.getBlock().getDescriptionId().contains("glass") || st.getBlock().getDescriptionId().contains("lantern")) novo = Blocks.AIR.defaultBlockState();
                else if (st.getBlock().getDescriptionId().contains("leaves")) novo = r < 70 ? Blocks.AIR.defaultBlockState() : null;
                else if (alt <= 0) novo = r < 35 ? Blocks.BLACKSTONE.defaultBlockState() : r < 55 ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : null;
                else {
                    int cai = Math.min(92, 30 + alt * 5);
                    if (r < cai) novo = Blocks.AIR.defaultBlockState();
                    else if (r < cai + 6) novo = Blocks.BLACKSTONE.defaultBlockState();
                    else if (r < cai + 9) novo = Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
                }
                if (novo != null) l.setBlock(q, novo, 2 | 16);
            }
            if (h(x, 7, z) % 29 == 0) {
                int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                l.setBlock(new BlockPos(x, y, z), Blocks.FIRE.defaultBlockState(), 3);
            }
        }
        // os moradores da vila não estão mais lá
        for (RaceEntity v : l.getEntitiesOfClass(RaceEntity.class, new net.minecraft.world.phys.AABB(c).inflate(r1, 30, r1),
                v -> v.race() == Race.TERRANO && !v.getTags().contains(TAG_ATOR) && Math.hypot(v.getX() - c.getX(), v.getZ() - c.getZ()) < r1)) {
            l.sendParticles(ParticleTypes.LARGE_SMOKE, v.getX(), v.getY() + 1, v.getZ(), 20, 0.3, 0.6, 0.3, 0.02);
            v.discard();
        }
    }

    // ===================== A Cidade de Luz =====================

    /** Chamado quando o jogador lança um construto: em Aurora, durante a missão, ergue a cidade inteira. */
    public static boolean construto(ServerPlayer p) {
        LoreData d = MissionManager.data(p);
        if (d == null || !d.isActive("medo_4") || !emAurora(p, R) || CIDADE.containsKey(p.getUUID())) return false;
        RingData r = ModCapabilities.get(p).orElse(null);
        if (r == null || !r.hasRing()) return false;
        CIDADE.put(p.getUUID(), (long) p.server.getTickCount());
        luzCor = r.color();
        if (luz < 0) luz = 0;
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 3f, 0.7f);
        p.sendSystemMessage(Component.translatable("medo.lanterna.cidade").withStyle(ChatFormatting.GOLD));
        agendar(p, "cidade_fim", CIDADE_DURA);
        return true;
    }

    /** A carga cai para 10% em 15 s quando a cidade sobe; nesta parte da história ela não desce disso. */
    private static void carga(ServerPlayer p) {
        RingData r = ModCapabilities.get(p).orElse(null);
        if (r == null || !r.hasRing()) return;
        int max = r.maxCharge(), piso = Math.max(1, max * PISO / 100);
        Long t0 = CIDADE.get(p.getUUID());
        LoreData d = MissionManager.data(p);
        if (t0 != null && d != null && d.isActive("medo_4")) {
            float k = Math.min(1f, (p.server.getTickCount() - t0) / (float) CIDADE_DURA);
            int alvo = (int) (max - (max - piso) * k);
            if (r.charge() > alvo) RingPowers.setCharge(p, r, alvo);
            if (k >= 1f) {
                CIDADE.remove(p.getUUID());
                ponto(p, "medo:cidade");
                agendar(p, "guardiao", 60);
            }
        }
        if (r.charge() < piso) RingPowers.setCharge(p, r, piso);
    }

    private static void ergueLuz(ServerLevel l, BlockPos c, int t) {
        if (t % 5 != 0) return;
        int i = t / 5, passos = PortoCeleste.PASSOS;
        int[][] pr = PortoCeleste.PREDIOS_POR_DISTANCIA;
        if (i < passos) {
            int por = (pr.length + passos - 1) / passos;
            for (int j = i * por; j < Math.min(pr.length, (i + 1) * por); j++) {
                int[] q = pr[j];
                // a vila é menor que Porto Celeste: o desenho encolhe para caber
                BlockPos b = c.offset(q[0] * 3 / 4, 0, q[1] * 3 / 4);
                b = noChao(l, b);
                caixa(l, b, Math.max(2, q[2] * 3 / 4), Math.max(2, q[3] * 3 / 4), q[4] * PortoCeleste.ANDAR);
                l.sendParticles(ParticleTypes.END_ROD, b.getX(), b.getY() + 4, b.getZ(), 20, q[2], 4, q[3], 0.02);
            }
            l.playSound(null, c, SoundEvents.BEACON_ACTIVATE, SoundSource.AMBIENT, 3f, 1.0f + i * 0.03f);
        } else if (i == passos) {
            BlockPos b = noChao(l, c);
            caixa(l, b.offset(0, 0, 0), 2, 2, 30);
            l.playSound(null, b, SoundEvents.BEACON_POWER_SELECT, SoundSource.AMBIENT, 2.5f, 1.2f);
        }
    }

    private static void caixa(ServerLevel l, BlockPos b, int hw, int hd, int alto) {
        for (int y = 0; y <= alto; y++) for (int dx = -hw; dx <= hw; dx++) for (int dz = -hd; dz <= hd; dz++) {
            boolean bx = Math.abs(dx) == hw, bz = Math.abs(dz) == hd;
            boolean teto = y == alto, canto = bx && bz, faixa = (bx || bz) && y % PortoCeleste.ANDAR == 0;
            if (!(teto || canto || faixa)) continue;
            BlockPos q = b.offset(dx, y, dz);
            BlockState st = l.getBlockState(q);
            if (!st.isAir() && !st.is(com.lanterna.construct.ConstructRegistry.CONSTRUCT_BLOCK.get())) l.setBlock(q, Blocks.AIR.defaultBlockState(), 2 | 16);
            com.lanterna.construct.ConstructBlock.place(l, q, luzCor, Integer.MAX_VALUE, y / 2);
        }
    }

    // ===================== O Guardião =====================

    /** Um Guardião desce diante do jogador. Devolve onde ele está. */
    private static Vec3 guardiao(ServerPlayer p) {
        Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 at = p.position().add(f.scale(7)).add(0, 0.5, 0);
        RaceEntity g = ator(p, Race.GUARDIAO, at, Component.translatable("medo.lanterna.guardiao_nome"));
        if (g != null) olhar(g, p.position().add(0, 1, 0));
        return at;
    }

    private static int corDe(ServerPlayer p) {
        return ModCapabilities.get(p).map(r -> r.hasRing() ? r.color() : 0x40FF40).orElse(0x40FF40);
    }

    // ===================== atores =====================

    @Nullable
    private static RaceEntity ator(ServerPlayer p, Race race, Vec3 at, Component nome) {
        ServerLevel l = p.serverLevel();
        RaceEntity e = LoreEntities.typeOf(race).create(l);
        if (e == null) return null;
        e.moveTo(at.x, at.y, at.z, 0, 0);
        e.finalizeSpawn(l, l.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.EVENT, null, null);
        e.setRole("medo_ator", BlockPos.containing(at));
        e.setCustomName(nome);
        e.setCustomNameVisible(true);
        e.setInvulnerable(true);
        e.setNoGravity(true);
        e.setNoAi(true);
        e.addTag(TAG_ATOR);
        e.addTag(TAG_ATOR + ":" + p.getUUID());
        l.addFreshEntity(e);
        return e;
    }

    private static void olhar(RaceEntity e, Vec3 alvo) {
        Vec3 d = alvo.subtract(e.position());
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        e.setYRot(yaw); e.setYHeadRot(yaw); e.setYBodyRot(yaw);
    }

    private static List<RaceEntity> atores(ServerPlayer p) {
        return p.serverLevel().getEntitiesOfClass(RaceEntity.class, p.getBoundingBox().inflate(40), e -> e.getTags().contains(TAG_ATOR + ":" + p.getUUID()));
    }

    private static void limparAtores(ServerPlayer p) { for (RaceEntity e : atores(p)) e.discard(); }

    private static BlockPos noChao(ServerLevel l, BlockPos p) {
        l.getChunk(p.getX() >> 4, p.getZ() >> 4);
        return new BlockPos(p.getX(), l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()), p.getZ());
    }

    /** Teste: volta a abertura para o começo. */
    public static void zerar(ServerPlayer p) {
        SagaNecron.tag(p).remove(COMECOU);
        for (String k : new String[]{"medo:partida", "medo:purificado", "medo:aurora", "medo:cidade", "medo:guardiao"}) FonteDados.chamado(p, k, 0);
        LoreData d = MissionManager.data(p);
        if (d != null) for (int i = 1; i <= 5; i++) { d.abandon("medo_" + i); d.completed().remove("medo_" + i); }
        AGENDA.remove(p.getUUID());
        CIDADE.remove(p.getUUID());
        LoreWorldData.get(p.server).resetSite(RUINAS);
        Crepusculo.zerar(p);
    }

    private LinhaMedo() {}
}
