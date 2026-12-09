package com.lanterna.parallax;

import com.lanterna.LanternaMod;
import com.lanterna.arauto.PoderesArauto;
import com.lanterna.corps.BuiltinCorps;
import com.lanterna.especies.LanternaEntity;
import com.lanterna.fonte.FonteDados;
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
import com.lanterna.space.SpaceBodies;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
 * 2.5.0: linha 2 (Eu Sou o Medo), Capítulo 5, A Queda de Oa vista do outro lado.
 *
 *  medo_15  A Queda de Oa       o Parallax chega a Oa. Primeiro a Tropa Verde (oito Lanternas, dois oficiais); depois os
 *                               três Guardiões, um de cada vez, cada um com a sua barra de chefe: flutuam, disparam a luz
 *                               verde da vontade e chamam Lanternas quando estão feridos.
 *  medo_16  A Bateria Central   60 s junto à Bateria Central de Oa, drenando a última luz, com os últimos Lanternas
 *                               tentando impedir. Oa cai: fica marcado no mundo para todos.
 *
 * A batalha é de cada jogador (os inimigos levam a marca dele); quem morre ou se afasta recomeça a etapa em que estava.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class QuedaMedo {
    public static final String CAIU = "medo:oa_caiu";
    static final String TAG = "lanterna_queda_medo";
    /** Os Guardiões desta batalha levam dano e morrem de verdade. */
    public static final String CHEFE = "lanterna_guardiao_chefe";
    static final int VIDA_GUARDIAO = 260, LANTERNAS = 8, DRENAR = 60, RAIO = 20, LONGE = 140;
    /** Etapa da batalha de cada jogador: 0 = Lanternas, 1..3 = Guardião n, 4 = vencida. */
    private static final Map<UUID, Integer> ETAPA = new HashMap<>();
    private static final Map<UUID, ServerBossEvent> BARRA = new HashMap<>();
    private static final Map<UUID, Integer> DRENO = new HashMap<>();

    public static boolean oaCaiu(net.minecraft.server.MinecraftServer s) { return LoreWorldData.get(s).siteBuilt(CAIU); }

    @Nullable
    public static Mission mission(String id) {
        BlockPos b = QuedaDeOa.bateria();
        return switch (id) {
            case "medo_15" -> m(id, Objective.of(Type.FONTE, "medo:oa_guardioes", 1, "oa", b), "medo_16");
            case "medo_16" -> m(id, Objective.of(Type.FONTE, "medo:oa_drenou", 1, "oa", b), "medo_17");
            default -> null;
        };
    }

    private static Mission m(String id, Objective o, @Nullable String next) {
        return new Mission(id, "principal", LinhaMedo.COR, List.of(o), () -> {
            List<ItemStack> l = new ArrayList<>();
            l.add(new ItemStack(LoreItems.MERITO.get(), 5));
            if (id.equals("medo_16")) l.add(new ItemStack(Items.NETHER_STAR));
            return l;
        }, 200, next, null);
    }

    private static boolean naOa(ServerPlayer p) {
        var corpo = SpaceBodies.byId("oa");
        return corpo != null && p.level().dimension().equals(corpo.dimension());
    }

    private static double dist(ServerPlayer p) {
        BlockPos b = QuedaDeOa.bateria();
        return Math.hypot(p.getX() - b.getX(), p.getZ() - b.getZ());
    }

    private static String marca(ServerPlayer p) { return TAG + ":" + p.getUUID(); }

    private static void ponto(ServerPlayer p, String k) {
        FonteDados.chamado(p, k, 1);
        LoreData d = MissionManager.data(p);
        if (d != null) { MissionManager.evaluate(p, d); MissionManager.sync(p, d); }
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        LoreData d = MissionManager.data(p);
        if (d == null) return;
        boolean batalha = d.isActive("medo_15") && FonteDados.chamado(p, "medo:oa_guardioes") < 1;
        boolean dreno = d.isActive("medo_16") && FonteDados.chamado(p, "medo:oa_drenou") < 1;
        if (!batalha && !dreno) { if (ETAPA.containsKey(p.getUUID()) || BARRA.containsKey(p.getUUID())) desfazer(p); return; }
        if (!naOa(p) || !p.isAlive() || dist(p) > LONGE) {
            if (ETAPA.containsKey(p.getUUID())) {
                desfazer(p);
                p.sendSystemMessage(Component.translatable("medo.lanterna.oa_recomeca").withStyle(ChatFormatting.GRAY));
            }
            DRENO.remove(p.getUUID());
            return;
        }
        if (batalha) { if (p.tickCount % 10 == 0) batalha(p); guardioesAtacam(p); }
        else if (p.tickCount % 20 == 7) drenar(p);
    }

    // ===================== a batalha =====================

    private static void batalha(ServerPlayer p) {
        if (!PoderesArauto.arautoDe(p, "amarelo")) {
            if (p.tickCount % 100 == 0) p.displayClientMessage(Component.translatable("medo.lanterna.precisa_parallax").withStyle(ChatFormatting.RED), true);
            return;
        }
        ServerLevel l = p.serverLevel();
        Integer etapa = ETAPA.get(p.getUUID());
        if (etapa == null) {
            if (dist(p) > 80) return;
            ETAPA.put(p.getUUID(), 0);
            p.sendSystemMessage(Component.translatable("medo.lanterna.oa_chegou").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            l.playSound(null, p.blockPosition(), SoundEvents.RAID_HORN.get(), SoundSource.HOSTILE, 3f, 1f);
            for (int i = 0; i < LANTERNAS; i++) lanterna(p, i < 2);
            return;
        }
        List<LanternaEntity> lan = l.getEntitiesOfClass(LanternaEntity.class, p.getBoundingBox().inflate(LONGE), x -> x.getTags().contains(marca(p)));
        List<RaceEntity> gua = l.getEntitiesOfClass(RaceEntity.class, p.getBoundingBox().inflate(LONGE), x -> x.getTags().contains(marca(p)));
        if (etapa == 0) {
            if (!lan.isEmpty()) { for (LanternaEntity a : lan) if (a.getTarget() == null) a.setTarget(p); return; }
            etapa = 1;
            ETAPA.put(p.getUUID(), 1);
            guardiao(p, 1);
            return;
        }
        if (etapa >= 1 && etapa <= 3) {
            RaceEntity g = gua.isEmpty() ? null : gua.get(0);
            ServerBossEvent b = BARRA.get(p.getUUID());
            if (g != null && g.isAlive()) {
                if (b != null) b.setProgress(Math.max(0, g.getHealth() / g.getMaxHealth()));
                // ferido, chama ajuda (uma vez por Guardião)
                if (g.getHealth() < g.getMaxHealth() / 2 && !g.getTags().contains("ajuda")) {
                    g.addTag("ajuda");
                    for (int i = 0; i < 2; i++) lanterna(p, false);
                    p.sendSystemMessage(Component.translatable("medo.lanterna.guardiao_ajuda").withStyle(ChatFormatting.GREEN));
                }
                return;
            }
            // o Guardião caiu
            if (b != null) { b.removeAllPlayers(); BARRA.remove(p.getUUID()); }
            l.playSound(null, p.blockPosition(), SoundEvents.WITHER_DEATH, SoundSource.HOSTILE, 1.5f, 1.6f);
            p.sendSystemMessage(Component.translatable("medo.lanterna.guardiao_caiu." + etapa).withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
            if (etapa < 3) {
                ETAPA.put(p.getUUID(), etapa + 1);
                guardiao(p, etapa + 1);
                return;
            }
            ETAPA.put(p.getUUID(), 4);
            desfazer(p);
            ponto(p, "medo:oa_guardioes");
            LanternaMod.LOGGER.info("Lanterna: {} venceu os Guardiões de Oa (linha 2)", p.getGameProfile().getName());
        }
    }

    private static void lanterna(ServerPlayer p, boolean oficial) {
        ServerLevel l = p.serverLevel();
        LanternaEntity a = LanternaEntity.lanterna(l, BuiltinCorps.GREEN, oficial);
        if (a == null) return;
        double ang = l.random.nextDouble() * Math.PI * 2;
        a.moveTo(p.getX() + Math.cos(ang) * 14, p.getY() + 8, p.getZ() + Math.sin(ang) * 14, 0, 0);
        a.addTag(TAG);
        a.addTag(marca(p));
        a.setCustomName(Component.translatable("medo.lanterna.defensor_oa").withStyle(ChatFormatting.GREEN));
        l.addFreshEntity(a);
        a.setTarget(p);
    }

    private static void guardiao(ServerPlayer p, int n) {
        ServerLevel l = p.serverLevel();
        BlockPos b = QuedaDeOa.bateria();
        int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.getX(), b.getZ());
        double ang = n * 2.1;
        Vec3 at = new Vec3(b.getX() + 0.5 + Math.cos(ang) * 10, y + 6, b.getZ() + 0.5 + Math.sin(ang) * 10);
        RaceEntity g = LoreEntities.typeOf(Race.GUARDIAO).create(l);
        if (g == null) return;
        g.moveTo(at.x, at.y, at.z, 0, 0);
        g.finalizeSpawn(l, l.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.EVENT, null, null);
        g.setRole("medo_guardiao", BlockPos.containing(at));
        Component nome = Component.translatable("npc.lanterna.name.guardiao_" + n);
        g.setCustomName(nome.copy().withStyle(ChatFormatting.AQUA));
        g.setCustomNameVisible(true);
        g.setNoAi(true);
        g.setNoGravity(true);
        g.addTag(TAG);
        g.addTag(marca(p));
        g.addTag(CHEFE);
        var vida = g.getAttribute(Attributes.MAX_HEALTH);
        if (vida != null) vida.setBaseValue(VIDA_GUARDIAO);
        g.setHealth(VIDA_GUARDIAO);
        l.addFreshEntity(g);
        ServerBossEvent barra = new ServerBossEvent(nome.copy().withStyle(ChatFormatting.AQUA), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_10);
        barra.addPlayer(p);
        ServerBossEvent velha = BARRA.put(p.getUUID(), barra);
        if (velha != null) velha.removeAllPlayers();
        p.sendSystemMessage(Component.translatable("medo.lanterna.guardiao_fala." + n).withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
        l.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        l.playSound(null, BlockPos.containing(at), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 3f, 1.4f);
    }

    /** O Guardião vivo olha para o jogador e, a cada 2 s, dispara a luz verde da vontade. */
    private static void guardioesAtacam(ServerPlayer p) {
        Integer etapa = ETAPA.get(p.getUUID());
        if (etapa == null || etapa < 1 || etapa > 3 || p.tickCount % 40 != 20) return;
        ServerLevel l = p.serverLevel();
        DustParticleOptions verde = new DustParticleOptions(new Vector3f(0.25f, 1f, 0.3f), 1.8f);
        for (RaceEntity g : l.getEntitiesOfClass(RaceEntity.class, p.getBoundingBox().inflate(LONGE), x -> x.getTags().contains(marca(p)) && x.isAlive())) {
            Vec3 de = g.position().add(0, 1, 0), ate = p.position().add(0, 1, 0);
            Vec3 dd = ate.subtract(de);
            float yaw = (float) Math.toDegrees(Math.atan2(-dd.x, dd.z));
            g.setYRot(yaw); g.setYHeadRot(yaw); g.setYBodyRot(yaw);
            int n = (int) Math.max(6, dd.length() * 2);
            for (int i = 0; i <= n; i++) { Vec3 q = de.lerp(ate, i / (double) n); l.sendParticles(verde, q.x, q.y, q.z, 1, 0.02, 0.02, 0.02, 0); }
            p.hurt(l.damageSources().indirectMagic(g, g), 6f);
            if (l.random.nextInt(3) == 0) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
            l.playSound(null, g.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 1f, 1.8f);
        }
    }

    // ===================== a Bateria Central =====================

    private static void drenar(ServerPlayer p) {
        if (oaCaiu(p.server)) { ponto(p, "medo:oa_drenou"); return; }   // outro Parallax já derrubou Oa
        if (!PoderesArauto.arautoDe(p, "amarelo") || dist(p) > RAIO) { DRENO.remove(p.getUUID()); return; }
        int pr = DRENO.merge(p.getUUID(), 1, Integer::sum);
        if (pr == 1) p.sendSystemMessage(Component.translatable("medo.lanterna.oa_drenar").withStyle(ChatFormatting.GOLD));
        ServerLevel l = p.serverLevel();
        BlockPos b = QuedaDeOa.bateria();
        int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.getX(), b.getZ());
        DustParticleOptions verde = new DustParticleOptions(new Vector3f(0.25f, 1f, 0.3f), 2f);
        Vec3 de = new Vec3(b.getX() + 0.5, y + 10, b.getZ() + 0.5), ate = p.position().add(0, 1.2, 0);
        for (int k = 0; k < 30; k++) { Vec3 q = de.lerp(ate, (k + l.random.nextDouble()) / 30); l.sendParticles(verde, q.x, q.y, q.z, 1, 0.15, 0.15, 0.15, 0); }
        if (pr % 10 == 1) {
            String m = marca(p);
            if (l.getEntitiesOfClass(LanternaEntity.class, p.getBoundingBox().inflate(48), x -> x.getTags().contains(m)).size() < 6)
                for (int i = 0; i < 2; i++) lanterna(p, i == 0);
        }
        p.displayClientMessage(Component.translatable("medo.lanterna.drenar_progresso", Math.min(100, pr * 100 / DRENAR)).withStyle(ChatFormatting.GOLD), true);
        if (pr < DRENAR) return;
        DRENO.remove(p.getUUID());
        desfazer(p);
        LoreWorldData.get(p.server).markSite(CAIU);
        LoreWorldData.get(p.server).markSite(Crepusculo.DRENADA + "green");
        l.playSound(null, p.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 4f, 0.4f);
        l.sendParticles(ParticleTypes.FLASH, de.x, de.y, de.z, 3, 1, 1, 1, 0);
        ponto(p, "medo:oa_drenou");
        for (ServerPlayer q : p.server.getPlayerList().getPlayers())
            q.sendSystemMessage(Component.translatable("medo.lanterna.oa_caiu_todos", p.getName()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        LanternaMod.LOGGER.info("Lanterna: {} derrubou Oa (linha 2)", p.getGameProfile().getName());
    }

    /** Tira os inimigos e a barra deste jogador (a etapa vencida fica). */
    private static void desfazer(ServerPlayer p) {
        Integer etapa = ETAPA.get(p.getUUID());
        if (etapa == null || etapa < 4) ETAPA.remove(p.getUUID());
        ServerBossEvent b = BARRA.remove(p.getUUID());
        if (b != null) b.removeAllPlayers();
        String m = marca(p);
        for (ServerLevel l : p.server.getAllLevels())
            for (var x : l.getEntities().getAll())
                if (x != null && x.getTags().contains(m)) x.discard();
    }

    /** Teste: volta o capítulo. */
    public static void zerar(ServerPlayer p) {
        desfazer(p);
        ETAPA.remove(p.getUUID());
        DRENO.remove(p.getUUID());
        FonteDados.chamado(p, "medo:oa_guardioes", 0);
        FonteDados.chamado(p, "medo:oa_drenou", 0);
        LoreWorldData.get(p.server).resetSite(CAIU);
        LoreData d = MissionManager.data(p);
        if (d != null) for (String id : new String[]{"medo_15", "medo_16"}) { d.abandon(id); d.completed().remove(id); }
    }

    private QuedaMedo() {}
}
