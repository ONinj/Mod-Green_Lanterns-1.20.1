package com.lanterna.parallax;

import com.lanterna.LanternaMod;
import com.lanterna.corps.BuiltinCorps;
import com.lanterna.fonte.FonteDados;
import com.lanterna.item.PowerRingItem;
import com.lanterna.lore.LoreEntities;
import com.lanterna.lore.PlanetLore;
import com.lanterna.lore.entity.Race;
import com.lanterna.lore.entity.RaceEntity;
import com.lanterna.mission.LoreData;
import com.lanterna.mission.MissionManager;
import com.lanterna.necron.Cenas;
import com.lanterna.space.SpaceBodies;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 1.4: saga do Parallax, linha do herói, Capítulo 3: O Rastro de Anéis.
 *
 *  parallax_8   O Rastro de Anéis     no caminho da Terra até Oa, três Lanternas Verdes que tentaram parar o Dario
 *                                     flutuam feridos no espaço, sem anel (o anel apagado de cada um gira ao lado).
 *                                     Fique perto de cada um por 4 s para socorrer e recolher o anel.
 *  parallax_9   Sentinelas do Medo    no último ferido, o Dario deixou uma armadilha: duas ondas de criaturas do medo
 *                                     (vexes e phantoms). Depois, a cena da memória do anel: o Dario arrancando o anel.
 *  parallax_10  Rumo a Oa             ir até Oa; o Mestre Toran recebe o jogador e soa o alarme: o Dario está chegando.
 *
 * Os feridos são do mundo (um para todos); o socorro, as ondas e a cena são de cada jogador.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RastroAneis {
    private static final int LEITURA = 80, RAIO_SOCORRO = 7;
    private static final String TAG = "lanterna_ferido";
    private static final Race[] RACAS = {Race.VELTARI, Race.VES_KAI, Race.AELINOS};
    private static final String[] NOMES = {"Kell Arrun", "Sira Vo", "Tavo Lumen"};
    private static final Map<UUID, int[]> LEITURAS = new HashMap<>();
    private static final int[] SUMIDO = new int[4];
    private static final Map<UUID, Long> INICIO = new HashMap<>();
    private static final DustParticleOptions MEDO = new DustParticleOptions(new Vector3f(1f, 0.82f, 0.12f), 2f);
    private static final DustParticleOptions VERDE = new DustParticleOptions(new Vector3f(0.17f, 0.85f, 0.29f), 1.6f);

    /** O ferido i (1..3), no espaço: no caminho da Terra até Oa, um pouco para o lado. */
    public static BlockPos ferido(int i) {
        Vec3 e = SpaceBodies.EARTH.center(), o = SpaceBodies.byId("oa").center();
        double f = new double[]{0.3, 0.55, 0.8}[i - 1];
        Vec3 dir = o.subtract(e);
        Vec3 lado = new Vec3(-dir.z, 0, dir.x).normalize().scale(i == 2 ? -2500 : 2500);
        Vec3 p = e.add(dir.scale(f)).add(lado);
        return BlockPos.containing(p.x, 200, p.z);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        LoreData d = MissionManager.data(p);
        if (d == null) return;
        // quem terminou o Capítulo 2 antes de o 3 existir recebe o começo dele
        if (p.tickCount % 100 == 70 && d.isDone("parallax_7") && !d.isActive("parallax_8") && !d.isDone("parallax_8")) {
            MissionManager.start(p, "parallax_8");
            p.sendSystemMessage(Component.translatable("parallax.lanterna.cap3_chamado").withStyle(ChatFormatting.GOLD));
        }
        boolean noEspaco = p.level().dimension().equals(SpaceBodies.SPACE);
        if (d.isActive("parallax_8") && noEspaco) socorrer(p);
        else if (d.isActive("parallax_9") && noEspaco) sentinelas(p);
        else if (d.isActive("parallax_10")) oa(p);
    }

    private static double dist(ServerPlayer p, BlockPos b) { return p.position().distanceTo(Vec3.atCenterOf(b)); }

    // ===================== O Rastro de Anéis =====================

    private static void socorrer(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        int[] lido = LEITURAS.computeIfAbsent(p.getUUID(), k -> new int[4]);
        for (int i = 1; i <= 3; i++) {
            if (FonteDados.chamado(p, "parallax:ferido_" + i) >= 1) continue;
            BlockPos b = ferido(i);
            double d = dist(p, b);
            if (d > 200) { lido[i] = 0; continue; }
            RaceEntity f = garantir(l, i);
            if (f == null) continue;
            if (p.tickCount % 10 == 0) {
                l.sendParticles(p, MEDO, true, f.getX(), f.getY() + 1, f.getZ(), 6, 2.5, 2.5, 2.5, 0);
                l.sendParticles(p, ParticleTypes.SMOKE, true, f.getX(), f.getY() + 1, f.getZ(), 4, 1.5, 1.5, 1.5, 0.01);
            }
            if (p.distanceTo(f) < RAIO_SOCORRO) {
                lido[i]++;
                if (lido[i] % 10 == 0) p.displayClientMessage(Component.translatable("parallax.lanterna.socorrendo", lido[i] * 100 / LEITURA).withStyle(ChatFormatting.GREEN), true);
                if (p.tickCount % 4 == 0) l.sendParticles(p, VERDE, true, f.getX(), f.getY() + 1, f.getZ(), 8, 0.5, 0.8, 0.5, 0);
                if (lido[i] >= LEITURA) {
                    lido[i] = 0;
                    FonteDados.chamado(p, "parallax:ferido_" + i, 1);
                    fala(p, NOMES[i - 1], "parallax.lanterna.ferido_" + i);
                    p.sendSystemMessage(Component.translatable("parallax.lanterna.anel_recolhido", NOMES[i - 1]).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
                    l.playSound(null, f.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, 1.3f);
                    l.sendParticles(ParticleTypes.END_ROD, f.getX(), f.getY() + 1, f.getZ(), 40, 0.6, 1, 0.6, 0.05);
                    MissionManager.evaluate(p, MissionManager.data(p));
                }
            } else lido[i] = Math.max(0, lido[i] - 1);
        }
    }

    static void fala(ServerPlayer p, String quem, String chave) {
        p.sendSystemMessage(Component.literal(quem + ": ").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)
                .append(Component.translatable(chave).withStyle(s -> s.withBold(false).withColor(0xB8F5C0))));
        p.playNotifySound(SoundEvents.VILLAGER_AMBIENT, SoundSource.NEUTRAL, 0.5f, 1.1f);
    }

    /** O Lanterna ferido i, flutuando parado no espaço, com o anel apagado girando ao lado (um para o mundo todo). */
    static RaceEntity garantir(ServerLevel l, int i) {
        BlockPos b = ferido(i);
        if (!l.hasChunkAt(b)) return null;
        String tag = TAG + "_" + i;
        var lista = l.getEntitiesOfClass(RaceEntity.class, new AABB(b).inflate(40), e -> e.getTags().contains(tag));
        if (!lista.isEmpty()) {
            RaceEntity f = lista.get(0);
            SUMIDO[i] = 0;
            // 1.4.1: nunca dois do mesmo ferido (nem dois anéis girando)
            for (int k = 1; k < lista.size(); k++) lista.get(k).discard();
            var aneis = l.getEntitiesOfClass(Display.ItemDisplay.class, new AABB(b).inflate(40), e -> e.getTags().contains(tag));
            for (int k = 1; k < aneis.size(); k++) aneis.get(k).discard();
            if (f.distanceToSqr(Vec3.atBottomCenterOf(b)) > 9) f.teleportTo(b.getX() + 0.5, b.getY(), b.getZ() + 0.5);
            return f;
        }
        // já foi criado: as criaturas do pedaço podem ainda estar carregando; só cria de novo se sumir de vez
        var wd = com.lanterna.lore.LoreWorldData.get(l.getServer());
        if (wd.siteBuilt("rastro:" + tag) && ++SUMIDO[i] < 600) return null;
        SUMIDO[i] = 0;
        wd.markSite("rastro:" + tag);
        RaceEntity f = LoreEntities.typeOf(RACAS[i - 1]).create(l);
        if (f == null) return null;
        f.moveTo(b.getX() + 0.5, b.getY(), b.getZ() + 0.5, 40 * i, 30);
        f.finalizeSpawn(l, l.getCurrentDifficultyAt(b), MobSpawnType.STRUCTURE, null, null);
        f.setRole("ferido", b);
        f.setCustomName(Component.literal(NOMES[i - 1]).withStyle(s -> s.withColor(BuiltinCorps.GREEN.color())));
        f.setCustomNameVisible(true);
        f.setInvulnerable(true);
        f.setNoGravity(true);
        f.setNoAi(true);
        f.setPersistenceRequired();
        f.addTag(TAG);
        f.addTag(tag);
        l.addFreshEntity(f);
        // o anel que o Dario arrancou e jogou fora, apagado
        Display.ItemDisplay anel = EntityType.ITEM_DISPLAY.create(l);
        if (anel != null) {
            CompoundTag t = new CompoundTag();
            t.put("item", PowerRingItem.create(BuiltinCorps.GREEN.id(), 0x3A4A3E, 0).save(new CompoundTag()));
            t.putString("billboard", "vertical");
            t.putString("item_display", "ground");
            anel.load(t);
            anel.moveTo(b.getX() + 1.8, b.getY() + 1.2, b.getZ() + 0.5);
            anel.addTag(TAG);
            anel.addTag(tag);
            l.addFreshEntity(anel);
        }
        return f;
    }

    // ===================== Sentinelas do Medo =====================

    private static String minhas(ServerPlayer p) { return Despertar.CRIA + ":" + p.getUUID(); }

    private static void sentinelas(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        BlockPos b = ferido(3);
        // depois das ondas: a memória do anel (a cena), e a missão termina quando ela acaba
        Long t0 = INICIO.get(p.getUUID());
        if (t0 != null) {
            if (l.getGameTime() - t0 >= Cenas.duracao("rastro_memoria")) {
                INICIO.remove(p.getUUID());
                FonteDados.chamado(p, "parallax:memoria", 1);
                p.sendSystemMessage(Component.translatable("parallax.lanterna.depois_memoria").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
                MissionManager.evaluate(p, MissionManager.data(p));
            }
            return;
        }
        if (FonteDados.chamado(p, "parallax:memoria") >= 1 || p.tickCount % 10 != 3) return;
        double d = dist(p, b);
        if (d > 90) return;
        RaceEntity f = garantir(l, 3);
        int onda = FonteDados.chamado(p, "parallax:sentinela");
        var vivas = l.getEntitiesOfClass(Mob.class, new AABB(b).inflate(120), m -> m.isAlive() && m.getTags().contains(minhas(p)));
        for (Mob m : vivas) {
            if (p.tickCount % 20 == 3) l.sendParticles(MEDO, m.getX(), m.getY() + m.getBbHeight() * 0.6, m.getZ(), 2, 0.25, 0.25, 0.25, 0);
            if (m.getTarget() != p) m.setTarget(p);
        }
        if (!vivas.isEmpty()) return;
        if (onda == 0 && d < 45) {
            soltar(p, l, 1);
            FonteDados.chamado(p, "parallax:sentinela", 1);
            p.sendSystemMessage(Component.translatable("parallax.lanterna.sentinela_1").withStyle(ChatFormatting.GOLD));
        } else if (onda == 1) {
            soltar(p, l, 2);
            FonteDados.chamado(p, "parallax:sentinela", 2);
            p.sendSystemMessage(Component.translatable("parallax.lanterna.sentinela_2").withStyle(ChatFormatting.GOLD));
        } else if (onda == 2 && !Cenas.emCena(p)) {
            FonteDados.chamado(p, "parallax:sentinela", 3);
            INICIO.put(p.getUUID(), l.getGameTime());
            Vec3 fv = f != null ? f.position() : Vec3.atBottomCenterOf(b);
            Vec3 rumo = SpaceBodies.byId("oa").center().subtract(fv).normalize();
            // o jogador fica fora do quadro (a câmera gira em volta do ferido)
            Vec3 lado = new Vec3(-rumo.z, 0, rumo.x).normalize();
            Vec3 fora = fv.add(lado.scale(-16)).add(0, 9, 0);
            p.teleportTo(l, fora.x, fora.y, fora.z, p.getYRot(), p.getXRot());
            Cenas.mostrar(p, "rastro_memoria", fv, fv.add(rumo.scale(60)));
        }
    }

    /** Uma onda de sentinelas do medo (voam): vexes e phantoms, em volta do jogador. */
    private static void soltar(ServerPlayer p, ServerLevel l, int onda) {
        int n = onda == 1 ? 6 : 8;
        l.playSound(null, p.blockPosition(), SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 1.2f, 1.6f);
        for (int i = 0; i < n; i++) {
            EntityType<? extends Mob> tipo = i % 3 == 2 ? EntityType.PHANTOM : EntityType.VEX;
            Mob m = tipo.create(l);
            if (m == null) continue;
            double a = Math.PI * 2 * i / n;
            m.moveTo(p.getX() + Math.cos(a) * 12, p.getY() + 2 + (i % 2) * 3, p.getZ() + Math.sin(a) * 12, l.random.nextFloat() * 360, 0);
            m.finalizeSpawn(l, l.getCurrentDifficultyAt(p.blockPosition()), MobSpawnType.EVENT, null, null);
            m.setPersistenceRequired();
            m.addTag(Despertar.CRIA);
            m.addTag(minhas(p));
            m.setCustomName(Component.translatable("parallax.lanterna.sentinela").withStyle(ChatFormatting.YELLOW));
            m.addEffect(new MobEffectInstance(MobEffects.GLOWING, Integer.MAX_VALUE, 0, false, false));
            m.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, Integer.MAX_VALUE, 0, false, false));
            var vida = m.getAttribute(Attributes.MAX_HEALTH);
            if (vida != null) { vida.setBaseValue(vida.getBaseValue() * (onda == 1 ? 2 : 3)); m.setHealth(m.getMaxHealth()); }
            m.setTarget(p);
            l.addFreshEntity(m);
            l.sendParticles(MEDO, m.getX(), m.getY() + 0.5, m.getZ(), 20, 0.4, 0.6, 0.4, 0);
        }
    }

    // ===================== Rumo a Oa =====================

    private static void oa(ServerPlayer p) {
        if (FonteDados.chamado(p, "parallax:oa") >= 1) return;
        var corpo = SpaceBodies.byId("oa");
        if (corpo == null || !p.level().dimension().equals(corpo.dimension())) { INICIO.remove(p.getUUID()); return; }
        // o ponto da missão (o mesmo da seta do HUD: o desenho de Oa traduz o HUB para o lugar da Bateria Central)
        var m = MissoesParallax.mission("parallax_10");
        BlockPos h = m == null ? PlanetLore.HUB : m.objectives().get(0).pos();
        if (h == null) h = PlanetLore.HUB;
        if (Math.hypot(p.getX() - h.getX(), p.getZ() - h.getZ()) > 45) { INICIO.remove(p.getUUID()); return; }
        long agora = p.serverLevel().getGameTime();
        long t = agora - INICIO.computeIfAbsent(p.getUUID(), k -> agora);
        for (int i = 0; i < 3; i++) if (t == 10 + i * 70L) fala(p, "Mestre Toran", "parallax.lanterna.toran_" + (i + 1));
        if (t == 150) p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.AMBIENT, 2f, 0.5f);
        if (t >= 240) {
            INICIO.remove(p.getUUID());
            FonteDados.chamado(p, "parallax:oa", 1);
            fim(p);
            MissionManager.evaluate(p, MissionManager.data(p));
        }
    }

    private static void fim(ServerPlayer p) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 90, 25));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("parallax.lanterna.cap3_titulo").withStyle(ChatFormatting.GREEN)));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("parallax.lanterna.cap3_sub").withStyle(ChatFormatting.YELLOW)));
        p.sendSystemMessage(Component.translatable("parallax.lanterna.cap3_fim").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1f);
    }

    /** Teste: zera o capítulo do jogador. */
    public static void zerar(ServerPlayer p) {
        INICIO.remove(p.getUUID());
        LEITURAS.remove(p.getUUID());
        for (String k : new String[]{"parallax:ferido_1", "parallax:ferido_2", "parallax:ferido_3", "parallax:sentinela", "parallax:memoria", "parallax:oa"})
            FonteDados.chamado(p, k, 0);
    }

    private RastroAneis() {}
}
