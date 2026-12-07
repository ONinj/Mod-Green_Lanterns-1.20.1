package com.lanterna.parallax;

import com.lanterna.LanternaMod;
import com.lanterna.corps.BuiltinCorps;
import com.lanterna.fonte.FonteDados;
import com.lanterna.lore.LoreEntities;
import com.lanterna.lore.PlanetLore;
import com.lanterna.lore.entity.Race;
import com.lanterna.lore.entity.RaceEntity;
import com.lanterna.mission.LoreData;
import com.lanterna.mission.MissionManager;
import com.lanterna.necron.Cenas;
import com.lanterna.space.SpaceBodies;
import com.lanterna.util.LugarSeguro;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 1.5.0: Capítulo 4 da linha do herói, A Queda de Oa.
 * <pre>
 *  parallax_11  A Defesa de Oa     três ondas do medo atacam a Bateria Central; o Mestre Toran luta ao lado do jogador.
 *  parallax_12  A Queda de Oa      cena: o Dario chega, o Toran cai lutando, os Guardiões caem, e o Dario drena a
 *                                  Bateria Central e se transforma (armadura verde e dourada, olhos amarelos, 8 anéis).
 * </pre>
 * Multijogador: a batalha é de cada jogador. O Toran, os Guardiões e o Dario da batalha são cópias só desta história;
 * os de verdade continuam em Oa para os outros jogadores, e somem só da tela de quem está na batalha.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class QuedaDeOa {
    static final String TAG = "lanterna_oa_queda";
    private static final int RAIO = 45, ONDAS = 3;
    public static final int DURACAO = 620, TRANSFORMA = 520;
    private static final DustParticleOptions MEDO = new DustParticleOptions(new Vector3f(1f, 0.82f, 0.12f), 2f);
    private static final DustParticleOptions VERDE = new DustParticleOptions(new Vector3f(0.17f, 0.85f, 0.29f), 1.6f);

    /** Toran, Guardião 1..3, Dario. */
    private static final Map<UUID, UUID[]> ATORES = new HashMap<>();
    private static final Map<UUID, Set<Integer>> ESCONDIDOS = new HashMap<>();
    private static final Map<UUID, Long> INICIO = new HashMap<>();
    private static final Map<UUID, Long> PAUSA = new HashMap<>();
    private static final Map<UUID, Vec3[]> PONTOS = new HashMap<>();

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        LoreData d = MissionManager.data(p);
        if (d == null) return;
        // quem terminou o Capítulo 3 antes do 4 existir recebe o começo dele
        if (p.tickCount % 100 == 75 && d.isDone("parallax_10") && !d.isActive("parallax_11") && !d.isDone("parallax_11")) {
            MissionManager.start(p, "parallax_11");
            p.sendSystemMessage(Component.translatable("parallax.lanterna.cap4_chamado").withStyle(ChatFormatting.GOLD));
        }
        if (d.isActive("parallax_11")) defesa(p);
        else if (d.isActive("parallax_12")) queda(p);
        else if (ESCONDIDOS.containsKey(p.getUUID()) || ATORES.containsKey(p.getUUID())) limpar(p);
    }

    @SubscribeEvent
    public static void saiu(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) { descartarAtores(p); ESCONDIDOS.remove(p.getUUID()); INICIO.remove(p.getUUID()); PAUSA.remove(p.getUUID()); }
    }

    @SubscribeEvent
    public static void mudou(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && !INICIO.containsKey(p.getUUID())) { descartarAtores(p); ESCONDIDOS.remove(p.getUUID()); }
    }

    // ===================== lugares =====================

    /** A Bateria Central (o mesmo ponto da seta do HUD). */
    static BlockPos bateria() {
        var m = MissoesParallax.mission("parallax_11");
        BlockPos h = m == null ? null : m.objectives().get(0).pos();
        return h == null ? PlanetLore.HUB : h;
    }

    private static boolean naOa(ServerPlayer p) {
        var corpo = SpaceBodies.byId("oa");
        if (corpo == null || !p.level().dimension().equals(corpo.dimension())) return false;
        BlockPos h = bateria();
        return Math.hypot(p.getX() - h.getX() - 0.5, p.getZ() - h.getZ() - 0.5) <= RAIO;
    }

    /** base (chão ao pé da Bateria), topo da Bateria, Toran, Dario parado no ar, e os 3 Guardiões. */
    private static Vec3[] pontos(ServerPlayer p) {
        return PONTOS.computeIfAbsent(p.getUUID(), k -> {
            ServerLevel l = p.serverLevel();
            BlockPos h = bateria();
            // a praça em frente à Bateria (todos no mesmo chão: a busca de superfície pegava telhados e arcos)
            Vec3 chao = chao(l, h.getX(), h.getZ() + 16);
            double y = chao.y;
            Vec3 base = new Vec3(h.getX() + 0.5, y, h.getZ() + 0.5);
            int topoY = Math.max((int) y + 6, l.getHeight(Heightmap.Types.MOTION_BLOCKING, h.getX(), h.getZ()));
            Vec3 topo = new Vec3(h.getX() + 0.5, topoY, h.getZ() + 0.5);
            return new Vec3[]{base, topo, new Vec3(h.getX() + 7.5, y, h.getZ() + 18.5), base.add(0, 9, 30),
                    new Vec3(h.getX() - 2.5, y, h.getZ() + 16.5), new Vec3(h.getX() + 0.5, y, h.getZ() + 16.5), new Vec3(h.getX() + 3.5, y, h.getZ() + 16.5)};
        });
    }

    private static Vec3 chao(ServerLevel l, int x, int z) {
        Vec3 v = LugarSeguro.superficie(l, x, z);
        return new Vec3(x + 0.5, v.y, z + 0.5);
    }

    private static Vec3 suave(Vec3 a, Vec3 b, double k) {
        k = Math.max(0, Math.min(1, k));
        k = k * k * (3 - 2 * k);
        return a.lerp(b, k);
    }

    /** Onde o Dario está no tick t da cena (o cliente usa a mesma conta para a câmera). */
    public static Vec3 dario(Vec3 topo, Vec3 hover, float t) {
        if (t < 80) return suave(hover.add(0, 35, 22), hover, t / 80.0);
        if (t < 330) return hover.add(0, Math.sin(t * 0.08) * 0.15, 0);
        Vec3 sobre = topo.add(0, 5, 0);
        if (t < 380) return suave(hover, sobre, (t - 330) / 50.0);
        if (t < 570) return sobre.add(0, Math.min(1.6, (t - 380) * 0.01), 0);
        return sobre.add(0, 1.6 + 0.05 * (t - 570) * (t - 570), 0);
    }

    /** Onde o Toran está: no chão, depois voa contra o Dario, é atingido e cai. */
    public static Vec3 toran(Vec3 ini, Vec3 hover, float t) {
        Vec3 frente = hover.subtract(ini).normalize();
        Vec3 choque = hover.subtract(frente.scale(2.2)).add(0, -0.6, 0);
        if (t < 90) return ini;
        if (t < 130) return suave(ini, choque, (t - 90) / 40.0);
        if (t < 140) return choque;
        Vec3 queda = ini.add(frente.scale(-3));
        if (t < 175) { double k = (t - 140) / 35.0; Vec3 v = choque.lerp(queda, k); return new Vec3(v.x, choque.y + (queda.y - choque.y) * k * k, v.z); }
        return queda;
    }

    // ===================== atores =====================

    @Nullable
    private static RaceEntity ator(ServerPlayer p, int i) {
        UUID[] ids = ATORES.get(p.getUUID());
        if (ids == null || ids[i] == null) return null;
        return p.serverLevel().getEntity(ids[i]) instanceof RaceEntity e && e.isAlive() ? e : null;
    }

    private static RaceEntity criar(ServerPlayer p, int i, Race r, Vec3 at, String role, Component nome) {
        ServerLevel l = p.serverLevel();
        RaceEntity e = LoreEntities.typeOf(r).create(l);
        if (e == null) return null;
        e.moveTo(at.x, at.y, at.z, 180, 0);
        e.finalizeSpawn(l, l.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.EVENT, null, null);
        e.setRole(role, BlockPos.containing(at));
        e.setCustomName(nome);
        e.setCustomNameVisible(true);
        e.setInvulnerable(true);
        e.setNoGravity(true);
        e.setNoAi(true);
        e.addTag(TAG);
        e.addTag(TAG + ":" + p.getUUID());
        l.addFreshEntity(e);
        ATORES.computeIfAbsent(p.getUUID(), k -> new UUID[5])[i] = e.getUUID();
        return e;
    }

    private static RaceEntity toranAtor(ServerPlayer p, Vec3 at) {
        RaceEntity t = ator(p, 0);
        if (t != null) return t;
        return criar(p, 0, Race.VELTARI, at, "toran_batalha",
                Component.translatable("npc.lanterna.name.oa_instrutor").withStyle(s -> s.withColor(BuiltinCorps.GREEN.color())));
    }

    private static void descartarAtores(ServerPlayer p) {
        ATORES.remove(p.getUUID());
        PONTOS.remove(p.getUUID());
        String marca = TAG + ":" + p.getUUID();
        for (ServerLevel l : p.server.getAllLevels())
            for (Entity e : l.getEntities().getAll()) if (e.getTags().contains(marca)) e.discard();
    }

    private static void olhar(Entity e, Vec3 alvo) {
        Vec3 d = alvo.subtract(e.position());
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        e.setYRot(yaw);
        e.setYHeadRot(yaw);
        if (e instanceof RaceEntity r) r.setYBodyRot(yaw);
    }

    private static void mover(Entity e, Vec3 at) { e.moveTo(at.x, at.y, at.z, e.getYRot(), 0); }

    private static void raio(ServerLevel l, Vec3 de, Vec3 ate, ParticleOptions cor) {
        Vec3 d = ate.subtract(de);
        int n = (int) Math.max(4, d.length() * 3);
        for (int i = 0; i <= n; i++) { Vec3 v = de.add(d.scale(i / (double) n)); l.sendParticles(cor, v.x, v.y, v.z, 1, 0.03, 0.03, 0.03, 0); }
    }

    /** Os de verdade (Toran e Guardiões) somem só da tela deste jogador enquanto a batalha dele acontece. */
    private static void esconder(ServerPlayer p) {
        if (p.tickCount % 20 != 0) return;
        Set<Integer> ids = ESCONDIDOS.computeIfAbsent(p.getUUID(), k -> new HashSet<>());
        BlockPos h = bateria();
        for (RaceEntity e : p.serverLevel().getEntitiesOfClass(RaceEntity.class, new AABB(h).inflate(90, 200, 90),
                e -> !e.getTags().contains(TAG) && (e.role().equals("instrutor") || e.role().equals("guardiao")))) {
            ids.add(e.getId());
            p.connection.send(new ClientboundRemoveEntitiesPacket(e.getId()));
        }
    }

    private static void revelar(ServerPlayer p) {
        Set<Integer> ids = ESCONDIDOS.remove(p.getUUID());
        if (ids == null) return;
        for (int id : ids) {
            Entity e = p.serverLevel().getEntity(id);
            if (e == null || !e.isAlive()) continue;
            p.connection.send(e.getAddEntityPacket());
            var dados = e.getEntityData().getNonDefaultValues();
            if (dados != null) p.connection.send(new ClientboundSetEntityDataPacket(id, dados));
        }
    }

    private static void limpar(ServerPlayer p) {
        if (INICIO.containsKey(p.getUUID())) return;
        descartarAtores(p);
        revelar(p);
        PAUSA.remove(p.getUUID());
    }

    // ===================== A Defesa de Oa =====================

    private static String minhas(ServerPlayer p) { return Despertar.CRIA + ":" + p.getUUID(); }

    private static void defesa(ServerPlayer p) {
        if (FonteDados.chamado(p, "parallax:defesa") >= 1) return;
        if (!naOa(p)) { if (ATORES.containsKey(p.getUUID())) limpar(p); return; }
        ServerLevel l = p.serverLevel();
        Vec3[] pt = pontos(p);
        esconder(p);
        RaceEntity toran = toranAtor(p, pt[2]);
        if (toran == null) return;
        if (toran.distanceToSqr(pt[2]) > 4) mover(toran, pt[2]);
        int onda = FonteDados.chamado(p, "parallax:oa_onda");
        BlockPos h = bateria();
        var vivas = l.getEntitiesOfClass(Mob.class, new AABB(h).inflate(120, 200, 120), m -> m.isAlive() && m.getTags().contains(minhas(p)));
        // o Toran luta: um raio verde no inimigo mais perto dele, a cada 2 s
        if (!vivas.isEmpty()) {
            Mob alvo = null;
            for (Mob m : vivas) if (alvo == null || m.distanceToSqr(toran) < alvo.distanceToSqr(toran)) alvo = m;
            olhar(toran, alvo.position());
            if (p.tickCount % 40 == 5 && alvo.distanceTo(toran) < 32) {
                toran.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
                raio(l, toran.position().add(0, 1.3, 0), alvo.position().add(0, alvo.getBbHeight() / 2, 0), VERDE);
                alvo.hurt(l.damageSources().indirectMagic(toran, toran), 7f);
                l.playSound(null, toran.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.NEUTRAL, 0.6f, 1.6f);
            }
        } else olhar(toran, p.position());
        if (p.tickCount % 10 != 5) return;
        for (Mob m : vivas) {
            if (p.tickCount % 20 == 5) l.sendParticles(MEDO, m.getX(), m.getY() + m.getBbHeight() * 0.6, m.getZ(), 2, 0.25, 0.25, 0.25, 0);
            if (m.getTarget() != p) m.setTarget(p);
        }
        if (!vivas.isEmpty()) return;
        long agora = l.getGameTime();
        Long pausa = PAUSA.get(p.getUUID());
        if (onda == 0) {
            RastroAneis.fala(p, nomeToran(), "parallax.lanterna.oa_toran_1");
            PAUSA.put(p.getUUID(), agora + 60);
            FonteDados.chamado(p, "parallax:oa_onda", 1);
            return;
        }
        if (pausa != null && agora < pausa) return;
        if (onda <= ONDAS && (pausa != null || onda == 1) && FonteDados.chamado(p, "parallax:oa_solta") < onda) {
            soltar(p, l, onda);
            FonteDados.chamado(p, "parallax:oa_solta", onda);
            p.sendSystemMessage(Component.translatable("parallax.lanterna.oa_onda_" + onda).withStyle(ChatFormatting.GOLD));
            PAUSA.remove(p.getUUID());
            return;
        }
        // a onda solta foi derrotada
        if (onda < ONDAS) {
            RastroAneis.fala(p, nomeToran(), "parallax.lanterna.oa_toran_onda_" + onda);
            FonteDados.chamado(p, "parallax:oa_onda", onda + 1);
            PAUSA.put(p.getUUID(), agora + 80);
            return;
        }
        RastroAneis.fala(p, nomeToran(), "parallax.lanterna.oa_toran_vitoria");
        FonteDados.chamado(p, "parallax:defesa", 1);
        PAUSA.remove(p.getUUID());
        MissionManager.evaluate(p, MissionManager.data(p));
    }

    static String nomeToran() { return "Mestre Toran"; }

    /** Uma onda do medo em volta da Bateria: soldados, arqueiros e, por último, as sentinelas voadoras e um capitão. */
    private static void soltar(ServerPlayer p, ServerLevel l, int onda) {
        BlockPos h = bateria();
        List<EntityType<? extends Mob>> tipos = new ArrayList<>();
        switch (onda) {
            case 1 -> { for (int i = 0; i < 6; i++) tipos.add(EntityType.ZOMBIE); tipos.add(EntityType.SKELETON); tipos.add(EntityType.SKELETON); }
            case 2 -> { for (int i = 0; i < 4; i++) tipos.add(EntityType.VEX); for (int i = 0; i < 3; i++) tipos.add(EntityType.SKELETON); tipos.add(EntityType.HUSK); tipos.add(EntityType.HUSK); }
            default -> { for (int i = 0; i < 3; i++) tipos.add(EntityType.PHANTOM); for (int i = 0; i < 5; i++) tipos.add(EntityType.ZOMBIE); tipos.add(EntityType.WITHER_SKELETON); }
        }
        int n = tipos.size();
        for (int i = 0; i < n; i++) {
            Mob m = tipos.get(i).create(l);
            if (m == null) continue;
            double a = Math.PI * 2 * i / n + onda;
            boolean voa = m.getType() == EntityType.VEX || m.getType() == EntityType.PHANTOM;
            Vec3 at = chao(l, (int) Math.floor(h.getX() + Math.cos(a) * 24), (int) Math.floor(h.getZ() + Math.sin(a) * 24)).add(0, voa ? 6 : 0, 0);
            m.moveTo(at.x, at.y, at.z, l.random.nextFloat() * 360, 0);
            m.finalizeSpawn(l, l.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.EVENT, null, null);
            m.setPersistenceRequired();
            m.addTag(Despertar.CRIA);
            m.addTag(minhas(p));
            boolean capitao = m.getType() == EntityType.WITHER_SKELETON;
            m.setCustomName(Component.translatable(capitao ? "parallax.lanterna.capitao_medo" : "parallax.lanterna.soldado_medo").withStyle(ChatFormatting.YELLOW));
            m.addEffect(new MobEffectInstance(MobEffects.GLOWING, Integer.MAX_VALUE, 0, false, false));
            m.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, Integer.MAX_VALUE, 0, false, false));
            var vida = m.getAttribute(Attributes.MAX_HEALTH);
            if (vida != null) { vida.setBaseValue(vida.getBaseValue() * (capitao ? 5 : 1 + onda * 0.5)); m.setHealth(m.getMaxHealth()); }
            if (!voa) {
                var elmo = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LEATHER_HELMET);
                ((net.minecraft.world.item.DyeableLeatherItem) elmo.getItem()).setColor(elmo, 0xF2C230);
                m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, elmo);
                m.setDropChance(net.minecraft.world.entity.EquipmentSlot.HEAD, 0f);
            }
            m.setTarget(p);
            l.addFreshEntity(m);
            l.sendParticles(MEDO, m.getX(), m.getY() + 0.5, m.getZ(), 20, 0.4, 0.6, 0.4, 0);
        }
        l.playSound(null, h, SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 0.6f, 0.7f);
    }

    // ===================== A Queda de Oa =====================

    private static void queda(ServerPlayer p) {
        if (FonteDados.chamado(p, "parallax:queda") >= 1) return;
        Long t0 = INICIO.get(p.getUUID());
        if (t0 == null) {
            if (!naOa(p) || Cenas.emCena(p) || p.tickCount % 10 != 7) { if (!naOa(p) && ATORES.containsKey(p.getUUID())) limpar(p); return; }
            comecar(p);
            return;
        }
        roteiro(p, p.serverLevel().getGameTime() - t0);
    }

    private static void comecar(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        descartarAtores(p);
        Vec3[] pt = pontos(p);
        for (int k = 0; k < 20; k++) esconderJa(p);
        toranAtor(p, pt[2]);
        String[] nomes = {"npc.lanterna.name.guardiao_1", "npc.lanterna.name.guardiao_2", "npc.lanterna.name.guardiao_3"};
        for (int i = 0; i < 3; i++) {
            RaceEntity g = criar(p, 1 + i, Race.GUARDIAO, pt[4 + i], "guardiao_batalha", Component.translatable(nomes[i]));
            if (g != null) olhar(g, pt[3]);
        }
        Vec3 dv = dario(pt[1], pt[3], 0);
        RaceEntity d = criar(p, 4, Race.TERRANO, dv, "dario_memoria", Component.literal("Dario Vale").withStyle(ChatFormatting.GOLD));
        if (d != null) d.setCustomNameVisible(false);
        // o jogador fica de lado, fora do quadro
        Vec3 fora = chao(l, (int) pt[0].x - 14, (int) pt[0].z + 20);
        p.teleportTo(l, fora.x, fora.y, fora.z, p.getYRot(), p.getXRot());
        INICIO.put(p.getUUID(), l.getGameTime());
        Cenas.mostrar(p, "oa_queda", pt[0], pt[1], pt[2], pt[3], pt[5]);
    }

    private static void esconderJa(ServerPlayer p) {
        Set<Integer> ids = ESCONDIDOS.computeIfAbsent(p.getUUID(), k -> new HashSet<>());
        for (RaceEntity e : p.serverLevel().getEntitiesOfClass(RaceEntity.class, new AABB(bateria()).inflate(90, 200, 90),
                e -> !e.getTags().contains(TAG) && (e.role().equals("instrutor") || e.role().equals("guardiao")))) {
            if (ids.add(e.getId())) p.connection.send(new ClientboundRemoveEntitiesPacket(e.getId()));
        }
    }

    private static void roteiro(ServerPlayer p, long t) {
        ServerLevel l = p.serverLevel();
        Vec3[] pt = pontos(p);
        if (t % 20 == 0) esconderJa(p);
        RaceEntity toran = ator(p, 0), dario = ator(p, 4);
        Vec3 dv = dario(pt[1], pt[3], t);
        if (dario != null) {
            mover(dario, dv);
            if (t < 330) olhar(dario, t < 190 && toran != null ? toran.position() : pt[5]);
            else if (t < TRANSFORMA + 50) olhar(dario, pt[3].add(0, -8, 30));
            if (t > 80 && t % 3 == 0) l.sendParticles(t < TRANSFORMA ? MEDO : VERDE, dv.x, dv.y + 1, dv.z, 2, 0.3, 0.5, 0.3, 0);
        }
        if (t == 2) l.playSound(null, BlockPos.containing(pt[3]), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 1.5f, 0.6f);
        // o Toran voa contra ele, é atingido e cai
        if (toran != null && t < 180) {
            Vec3 tv = toran(pt[2], pt[3], t);
            mover(toran, tv);
            olhar(toran, dv);
            if (t > 90 && t < 130 && t % 2 == 0) l.sendParticles(VERDE, tv.x, tv.y + 1, tv.z, 3, 0.2, 0.4, 0.2, 0);
            if (t == 120) toran.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
            if (t == 134 && dario != null) dario.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
            if (t == 138) {
                l.sendParticles(MEDO, tv.x, tv.y + 1, tv.z, 80, 0.6, 0.6, 0.6, 0.1);
                l.sendParticles(ParticleTypes.EXPLOSION, tv.x, tv.y + 1, tv.z, 2, 0.2, 0.2, 0.2, 0);
                l.playSound(null, BlockPos.containing(tv), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 1.2f, 0.8f);
            }
            if (t == 178) { toran.setInvulnerable(false); toran.kill(); }
        }
        // os três Guardiões, um depois do outro
        for (int i = 0; i < 3; i++) {
            long ti = 205 + i * 25L;
            RaceEntity g = ator(p, 1 + i);
            if (g == null) continue;
            if (t >= ti - 12 && t < ti) raio(l, dv.add(0, 1.2, 0), g.position().add(0, 1, 0), MEDO);
            if (t == ti - 12 && dario != null) { olhar(dario, g.position()); dario.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true); }
            if (t == ti) {
                l.sendParticles(MEDO, g.getX(), g.getY() + 1, g.getZ(), 50, 0.4, 0.6, 0.4, 0.08);
                l.playSound(null, g.blockPosition(), SoundEvents.WITHER_SHOOT, SoundSource.HOSTILE, 1f, 0.7f);
                g.setInvulnerable(false);
                g.kill();
            }
        }
        // a Bateria Central: a luz verde sobe da Bateria para o Dario
        if (t >= 385 && t < TRANSFORMA) {
            Vec3 topo = pt[1];
            for (int k = 0; k < 3; k++) {
                double ang = t * 0.35 + k * 2.1, f = l.random.nextDouble();
                Vec3 v = topo.lerp(dv.add(0, 1, 0), f);
                l.sendParticles(VERDE, v.x + Math.cos(ang + f * 6) * (1 - f) * 1.5, v.y, v.z + Math.sin(ang + f * 6) * (1 - f) * 1.5, 1, 0, 0, 0, 0);
            }
            if (t % 4 == 0) raio(l, topo, dv.add(0, 1, 0), VERDE);
            if (t % 30 == 5) l.playSound(null, BlockPos.containing(topo), SoundEvents.BEACON_AMBIENT, SoundSource.AMBIENT, 2f, 0.5f + (t - 385) / 270f);
        }
        if (t == 385) l.playSound(null, BlockPos.containing(pt[1]), SoundEvents.BEACON_ACTIVATE, SoundSource.AMBIENT, 2f, 0.6f);
        if (t == TRANSFORMA - 4) l.playSound(null, BlockPos.containing(pt[1]), SoundEvents.BEACON_DEACTIVATE, SoundSource.AMBIENT, 2f, 0.5f);
        if (t == TRANSFORMA && dario != null) {
            dario.setRole("dario_parallax", BlockPos.containing(dv));
            l.sendParticles(ParticleTypes.FLASH, dv.x, dv.y + 1, dv.z, 1, 0, 0, 0, 0);
            l.sendParticles(MEDO, dv.x, dv.y + 1, dv.z, 120, 1, 1, 1, 0.2);
            l.sendParticles(VERDE, dv.x, dv.y + 1, dv.z, 80, 1, 1, 1, 0.2);
            l.playSound(null, BlockPos.containing(dv), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 2f, 0.6f);
            l.playSound(null, BlockPos.containing(dv), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1f, 0.8f);
        }
        if (t > 570 && dario != null) l.sendParticles(t % 2 == 0 ? MEDO : VERDE, dv.x, dv.y + 1, dv.z, 6, 0.2, 0.6, 0.2, 0);
        if (t == 570) l.playSound(null, BlockPos.containing(dv), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.HOSTILE, 2f, 0.5f);
        if (t >= DURACAO) {
            INICIO.remove(p.getUUID());
            descartarAtores(p);
            revelar(p);
            FonteDados.chamado(p, "parallax:queda", 1);
            fim(p);
            MissionManager.evaluate(p, MissionManager.data(p));
        }
    }

    private static void fim(ServerPlayer p) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 90, 25));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("parallax.lanterna.cap4_titulo").withStyle(ChatFormatting.GOLD)));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("parallax.lanterna.cap4_sub").withStyle(ChatFormatting.YELLOW)));
        p.sendSystemMessage(Component.translatable("parallax.lanterna.cap4_fim").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 0.8f);
    }

    /** Teste: zera o capítulo do jogador. */
    public static void zerar(ServerPlayer p) {
        INICIO.remove(p.getUUID());
        PAUSA.remove(p.getUUID());
        descartarAtores(p);
        revelar(p);
        for (String k : new String[]{"parallax:oa_onda", "parallax:oa_solta", "parallax:defesa", "parallax:queda"}) FonteDados.chamado(p, k, 0);
    }

    private QuedaDeOa() {}
}
