package com.lanterna.parallax;

import com.lanterna.LanternaMod;
import com.lanterna.capability.ModCapabilities;
import com.lanterna.corps.BuiltinCorps;
import com.lanterna.fonte.FonteDados;
import com.lanterna.lore.LoreEntities;
import com.lanterna.lore.entity.Race;
import com.lanterna.lore.entity.RaceEntity;
import com.lanterna.mission.LoreData;
import com.lanterna.mission.MissionManager;
import com.lanterna.space.SpaceBodies;
import com.lanterna.util.LugarSeguro;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 1.7.0: Capítulos 5 e 6 da linha do herói.
 * <pre>
 *  Capítulo 5: A Tropa Sem Luz (o Dario drenou a Bateria Central: todo anel verde fica com pouca carga, no máximo 20%
 *  e mais 15% por aliança feita)
 *   parallax_13  A Luz Apagada          achar outra fonte de luz: entrar numa Fonte, ou usar o segundo anel
 *   parallax_14  A Esperança de Odym    ir à base de Odym e defender a Tropa Azul de uma onda do medo: aliança
 *   parallax_15  O Silêncio de Nok      o mesmo em Nok (Tropa Índigo)
 *   parallax_16  Medo Contra Medo       o mesmo em Korugar: até a Tropa Amarela quer o Parallax preso de novo
 *  Capítulo 6: O Último Anel
 *   parallax_17  A Guardiã Sobrevivente em Oa, a Guardiã Orvela forja o último anel verde das cinzas da Bateria
 *                                       (o anel volta a carregar inteiro)
 *   parallax_18  Vontade Sem Bateria    treino em Oa: derrotar 12 Ilusões do Medo, com a força de vontade
 * </pre>
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TropaSemLuz {
    /** As alianças: missão, planeta, chave do líder, criaturas da onda. */
    record Alianca(String missao, String planeta, int cor) {}
    static final Alianca[] ALIANCAS = {
            new Alianca("parallax_14", "odym", 0x3F8CFF),
            new Alianca("parallax_15", "nok", 0x6A3FD0),
            new Alianca("parallax_16", "korugar", 0xF2C230)};
    public static final int VONTADE = 12;
    static final String GUARDIA = "Guardiã Orvela";
    static final int COR_GUARDIA = 0x8FE3A0;
    private static final Map<UUID, Long> CENA = new HashMap<>();
    private static final Map<UUID, UUID> ATOR = new HashMap<>();

    // ===================== a carga fraca =====================

    /** O anel verde está fraco: do fim do Capítulo 4 até a Guardiã refazer o anel (Capítulo 6). */
    public static boolean fraco(ServerPlayer p) {
        LoreData d = MissionManager.data(p);
        return d != null && d.isDone("parallax_12") && FonteDados.chamado(p, "parallax:ultimo_anel") < 1;
    }

    /** Quanto o anel verde carrega (fração do máximo). */
    public static float teto(ServerPlayer p) {
        int n = 0;
        for (Alianca a : ALIANCAS) if (FonteDados.chamado(p, "parallax:alianca_" + a.planeta) >= 1) n++;
        return 0.2f + 0.15f * n;
    }

    private static void carga(ServerPlayer p) {
        if (!fraco(p) || com.lanterna.arauto.Arautos.eArauto(p)) return;
        if (com.lanterna.lore.Factions.playerCorps(p) != BuiltinCorps.GREEN) return;
        ModCapabilities.get(p).ifPresent(r -> {
            int max = (int) (r.maxCharge() * teto(p));
            if (r.charge() > max) {
                com.lanterna.power.RingPowers.setCharge(p, r, max);
                com.lanterna.power.RingPowers.sync(p, r);
                if (p.tickCount % 1200 < 10) p.displayClientMessage(Component.translatable("parallax.lanterna.anel_fraco", Math.round(teto(p) * 100)).withStyle(ChatFormatting.DARK_GREEN), true);
            }
        });
    }

    // ===================== o tick =====================

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        if (p.tickCount % 10 == 3) carga(p);
        LoreData d = MissionManager.data(p);
        if (d == null) return;
        // quem terminou o Capítulo 4 antes do 5 existir recebe o começo dele
        if (p.tickCount % 100 == 85 && d.isDone("parallax_12") && !d.isActive("parallax_13") && !d.isDone("parallax_13")) {
            MissionManager.start(p, "parallax_13");
            p.sendSystemMessage(Component.translatable("parallax.lanterna.cap5_inicio").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.ITALIC));
        }
        if (p.tickCount % 10 != 4) return;
        if (d.isActive("parallax_13")) outraLuz(p);
        for (Alianca a : ALIANCAS) if (d.isActive(a.missao)) alianca(p, a);
        if (d.isActive("parallax_17")) guardia(p);
        else if (d.isActive("parallax_18")) vontade(p);
        else if (ATOR.containsKey(p.getUUID())) descartar(p);
    }

    @SubscribeEvent
    public static void saiu(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) { descartar(p); CENA.remove(p.getUUID()); }
    }

    // ===================== Capítulo 5 =====================

    private static void outraLuz(ServerPlayer p) {
        if (FonteDados.chamado(p, "parallax:outra_luz") >= 1) return;
        boolean fonte = com.lanterna.fonte.Fonte.fonteDe(p.level()) != null;
        boolean segundo = ModCapabilities.get(p).map(r -> !r.segundoSlot().getStackInSlot(0).isEmpty()).orElse(false);
        if (!fonte && !segundo) return;
        FonteDados.chamado(p, "parallax:outra_luz", 1);
        p.sendSystemMessage(Component.translatable(fonte ? "parallax.lanterna.outra_luz_fonte" : "parallax.lanterna.outra_luz_anel").withStyle(ChatFormatting.GREEN));
        MissionManager.evaluate(p, MissionManager.data(p));
    }

    /** O centro da base de um planeta (o mesmo ponto da seta do HUD). */
    @Nullable
    static BlockPos base(String missao) {
        var m = MissoesParallax.mission(missao);
        return m == null ? null : m.objectives().get(0).pos();
    }

    static boolean no(ServerPlayer p, String planeta, BlockPos b, double raio) {
        var corpo = SpaceBodies.byId(planeta);
        if (corpo == null || b == null || !p.level().dimension().equals(corpo.dimension())) return false;
        return Math.hypot(p.getX() - b.getX() - 0.5, p.getZ() - b.getZ() - 0.5) <= raio;
    }

    private static void alianca(ServerPlayer p, Alianca a) {
        String chave = "parallax:alianca_" + a.planeta;
        if (FonteDados.chamado(p, chave) >= 1) return;
        BlockPos b = base(a.missao);
        if (!no(p, a.planeta, b, 60)) return;
        String fase = "parallax:al_" + a.planeta;
        String grupo = "al_" + a.planeta;
        String lider = Component.translatable("parallax.lanterna.lider." + a.planeta).getString();
        int f = FonteDados.chamado(p, fase);
        Vec3 c = Vec3.atCenterOf(b);
        if (f == 0) {
            Ondas.fala(p, lider, a.cor, "parallax.lanterna.al_" + a.planeta + "_1");
            Ondas.soltar(p, grupo, c, 20, tipos(a.planeta, 1), "parallax.lanterna.soldado_medo", 0xF2C230, 1.5);
            FonteDados.chamado(p, fase, 1);
            return;
        }
        var vivas = Ondas.vivas(p, grupo);
        if (!vivas.isEmpty()) {
            if (p.tickCount % 40 == 4) for (Mob m : vivas) p.serverLevel().sendParticles(Ondas.MEDO, m.getX(), m.getY() + 1, m.getZ(), 2, 0.3, 0.4, 0.3, 0);
            return;
        }
        if (f == 1) {
            // a segunda onda, mais forte, com um capitão
            Ondas.fala(p, lider, a.cor, "parallax.lanterna.al_" + a.planeta + "_2");
            Ondas.soltar(p, grupo, c, 24, tipos(a.planeta, 2), "parallax.lanterna.soldado_medo", 0xF2C230, 2.0);
            FonteDados.chamado(p, fase, 2);
            return;
        }
        Ondas.fala(p, lider, a.cor, "parallax.lanterna.al_" + a.planeta + "_3");
        FonteDados.chamado(p, chave, 1);
        p.sendSystemMessage(Component.translatable("parallax.lanterna.alianca_feita", Component.translatable("parallax.lanterna.tropa." + a.planeta), Math.round(teto(p) * 100))
                .withStyle(s -> s.withColor(a.cor).withBold(true)));
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1f, 0.8f);
        if (a.missao.equals("parallax_16")) Ondas.titulo(p, "parallax.lanterna.cap5_titulo", "parallax.lanterna.cap5_sub", ChatFormatting.GREEN);
        MissionManager.evaluate(p, MissionManager.data(p));
    }

    private static List<EntityType<? extends Mob>> tipos(String planeta, int onda) {
        List<EntityType<? extends Mob>> t = new ArrayList<>();
        switch (planeta) {
            case "odym" -> { for (int i = 0; i < 5; i++) t.add(EntityType.ZOMBIE); for (int i = 0; i < 3; i++) t.add(EntityType.VEX); }
            case "nok" -> { for (int i = 0; i < 5; i++) t.add(EntityType.HUSK); for (int i = 0; i < 3; i++) t.add(EntityType.STRAY); }
            default -> { for (int i = 0; i < 4; i++) t.add(EntityType.SKELETON); for (int i = 0; i < 3; i++) t.add(EntityType.PHANTOM); t.add(EntityType.ZOMBIE); }
        }
        if (onda == 2) { t.add(EntityType.VINDICATOR); t.add(EntityType.WITHER_SKELETON); }
        return t;
    }

    // ===================== Capítulo 6: a Guardiã e o último anel =====================

    @Nullable
    private static RaceEntity ator(ServerPlayer p) {
        UUID id = ATOR.get(p.getUUID());
        return id != null && p.serverLevel().getEntity(id) instanceof RaceEntity r && r.isAlive() ? r : null;
    }

    private static void descartar(ServerPlayer p) {
        ATOR.remove(p.getUUID());
        String mk = QuedaDeOa.TAG + ":orvela:" + p.getUUID();
        for (ServerLevel l : p.server.getAllLevels()) for (Entity e : l.getEntities().getAll()) if (e.getTags().contains(mk)) e.discard();
    }

    private static boolean naOa(ServerPlayer p, double raio) { return no(p, "oa", QuedaDeOa.bateria(), raio); }

    private static void guardia(ServerPlayer p) {
        if (FonteDados.chamado(p, "parallax:ultimo_anel") >= 1) return;
        if (!naOa(p, 40)) { if (ATOR.containsKey(p.getUUID()) && !CENA.containsKey(p.getUUID())) descartar(p); return; }
        ServerLevel l = p.serverLevel();
        BlockPos h = QuedaDeOa.bateria();
        RaceEntity g = ator(p);
        if (g == null) {
            Vec3 at = LugarSeguro.superficie(l, h.getX() + 4, h.getZ() + 12);
            g = LoreEntities.typeOf(Race.GUARDIAO).create(l);
            if (g == null) return;
            g.moveTo(h.getX() + 4.5, at.y, h.getZ() + 12.5, 180, 0);
            g.finalizeSpawn(l, l.getCurrentDifficultyAt(h), MobSpawnType.EVENT, null, null);
            g.setRole("guardiao_orvela", BlockPos.containing(g.position()));
            g.setCustomName(Component.literal(GUARDIA).withStyle(s -> s.withColor(COR_GUARDIA)));
            g.setCustomNameVisible(true);
            g.setInvulnerable(true);
            g.setNoAi(true);
            g.addTag(QuedaDeOa.TAG);
            g.addTag(QuedaDeOa.TAG + ":orvela:" + p.getUUID());
            l.addFreshEntity(g);
            ATOR.put(p.getUUID(), g.getUUID());
        }
        Long t0 = CENA.get(p.getUUID());
        long agora = l.getGameTime();
        if (t0 == null) {
            if (p.distanceTo(g) > 9) {
                if (p.tickCount % 60 == 4) l.sendParticles(Ondas.VERDE, g.getX(), g.getY() + 2.5, g.getZ(), 10, 0.3, 0.3, 0.3, 0);
                return;
            }
            CENA.put(p.getUUID(), agora);
            t0 = agora;
        }
        long t = agora - t0;
        // a cena: ela conta o que restou, junta as cinzas da Bateria e forja o anel em volta do jogador
        Vec3 topo = Vec3.atCenterOf(h).add(0, 6, 0);
        Vec3 mao = p.position().add(0, 1.2, 0);
        if (t < 200) for (int k = 0; k < 4; k++) {
            double f = l.random.nextDouble();
            Vec3 v = topo.lerp(mao, f);
            l.sendParticles(t < 120 ? ParticleTypes.ASH : Ondas.VERDE, v.x + (1 - f) * (l.random.nextDouble() - 0.5) * 4, v.y, v.z + (1 - f) * (l.random.nextDouble() - 0.5) * 4, 1, 0, 0, 0, 0);
        }
        if (t >= 120 && t < 200) {
            double a = t * 0.4;
            l.sendParticles(Ondas.VERDE, mao.x + Math.cos(a) * 0.8, mao.y, mao.z + Math.sin(a) * 0.8, 3, 0.02, 0.02, 0.02, 0);
        }
        int[] falas = {0, 50, 100, 150};
        for (int i = 0; i < falas.length; i++) if (t >= falas[i] && t < falas[i] + 10) Ondas.fala(p, GUARDIA, COR_GUARDIA, "parallax.lanterna.orvela_" + (i + 1));
        if (t >= 120 && t < 130) l.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.5f, 0.7f);
        if (t >= 200) {
            CENA.remove(p.getUUID());
            l.sendParticles(ParticleTypes.FLASH, mao.x, mao.y, mao.z, 1, 0, 0, 0, 0);
            l.sendParticles(Ondas.VERDE, mao.x, mao.y, mao.z, 80, 0.8, 0.8, 0.8, 0.1);
            l.playSound(null, p.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1f, 1.2f);
            FonteDados.chamado(p, "parallax:ultimo_anel", 1);
            ModCapabilities.get(p).ifPresent(r -> { com.lanterna.power.RingPowers.setCharge(p, r, r.maxCharge()); com.lanterna.power.RingPowers.sync(p, r); });
            Ondas.titulo(p, "parallax.lanterna.ultimo_anel_titulo", "parallax.lanterna.ultimo_anel_sub", ChatFormatting.GREEN);
            MissionManager.evaluate(p, MissionManager.data(p));
        }
    }

    private static void vontade(ServerPlayer p) {
        if (FonteDados.chamado(p, "parallax:vontade") >= 1) return;
        if (!naOa(p, 60)) return;
        int soltas = FonteDados.chamado(p, "parallax:vont_soltas");
        var vivas = Ondas.vivas(p, "vontade");
        int mortas = soltas - vivas.size();
        if (soltas > 0 && p.tickCount % 40 == 4)
            p.displayClientMessage(Component.translatable("parallax.lanterna.vontade_conta", Math.min(VONTADE, mortas), VONTADE).withStyle(ChatFormatting.GREEN), true);
        if (!vivas.isEmpty()) return;
        if (soltas >= VONTADE) {
            FonteDados.chamado(p, "parallax:vontade", 1);
            Ondas.fala(p, GUARDIA, COR_GUARDIA, "parallax.lanterna.orvela_vontade_fim");
            Ondas.titulo(p, "parallax.lanterna.cap6_titulo", "parallax.lanterna.cap6_sub", ChatFormatting.GREEN);
            MissionManager.evaluate(p, MissionManager.data(p));
            return;
        }
        if (soltas == 0) Ondas.fala(p, GUARDIA, COR_GUARDIA, "parallax.lanterna.orvela_vontade");
        List<EntityType<? extends Mob>> t = new ArrayList<>();
        t.add(EntityType.VEX); t.add(EntityType.VEX); t.add(EntityType.PHANTOM); t.add(EntityType.ZOMBIE);
        Ondas.soltar(p, "vontade", p.position(), 12, t, "parallax.lanterna.ilusao_medo", 0xF2C230, 1.5);
        FonteDados.chamado(p, "parallax:vont_soltas", soltas + t.size());
    }

    /** Teste: zera os capítulos 5 e 6 do jogador. */
    public static void zerar(ServerPlayer p) {
        CENA.remove(p.getUUID());
        descartar(p);
        Ondas.limpar(p, "");
        for (String k : new String[]{"parallax:outra_luz", "parallax:ultimo_anel", "parallax:vontade", "parallax:vont_soltas"}) FonteDados.chamado(p, k, 0);
        for (Alianca a : ALIANCAS) { FonteDados.chamado(p, "parallax:alianca_" + a.planeta, 0); FonteDados.chamado(p, "parallax:al_" + a.planeta, 0); }
    }

    private TropaSemLuz() {}
}
