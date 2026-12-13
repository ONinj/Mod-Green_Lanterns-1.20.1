package com.lanterna.parallax;

import com.lanterna.LanternaMod;
import com.lanterna.arauto.EscolhaArauto;
import com.lanterna.arauto.PoderesArauto;
import com.lanterna.capability.RingData;
import com.lanterna.corps.BuiltinCorps;
import com.lanterna.corps.CorpsDefinition;
import com.lanterna.corps.CorpsManager;
import com.lanterna.especies.LanternaEntity;
import com.lanterna.fonte.FonteDados;
import com.lanterna.item.PowerRingItem;
import com.lanterna.lore.LoreItems;
import com.lanterna.lore.LoreWorldData;
import com.lanterna.mission.LoreData;
import com.lanterna.mission.Mission;
import com.lanterna.mission.MissionManager;
import com.lanterna.mission.Objective;
import com.lanterna.mission.Objective.Type;
import com.lanterna.necron.Cenas;
import com.lanterna.necron.SagaNecron;
import com.lanterna.power.EquipmentHelper;
import com.lanterna.terra.TerraSite;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 2.6.0: linha 2 (Eu Sou o Medo), os dois últimos capítulos.
 *
 *  medo_17  Hora Zero        com todo o poder, o Parallax quer refazer o universo do seu jeito. Na Cidade de Luz, em
 *                            Aurora, os últimos Lanternas (a Resistência) fazem a defesa final: três ondas, e na última
 *                            os sete líderes, um de cada Tropa, com a barra da Resistência.
 *  medo_18  A Noite Final    algo apaga o Sol: a Terra fica parada na noite, gelada. Só o Parallax pode acender o Sol:
 *                            subir acima das nuvens (altura 300) e soltar a luz. Depois, a escolha:
 *                              redenção     — o Parallax sai dele; volta o anel limpo da Tropa de origem;
 *                              dominar tudo — fica com o Parallax; as Tropas caíram e o universo é dele.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class NoiteFinal {
    public static final String DOMINOU = "medo:dominou", REDIMIU = "medo:redimiu";
    static final String NOITE = "medo:noite_final", TAG = "lanterna_hora_zero";
    static final int ALTURA_SOL = 300, LONGE = 160;
    static final String[] LIDERES = {"red", "orange", "yellow", "green", "blue", "indigo", "violet"};
    private static final Map<UUID, Integer> ONDA = new HashMap<>();
    private static final Map<UUID, ServerBossEvent> BARRA = new HashMap<>();
    private static final Map<UUID, Integer> TOTAL = new HashMap<>();

    public static boolean dominou(MinecraftServer s) { return LoreWorldData.get(s).siteBuilt(DOMINOU); }

    /** Como este jogador terminou a linha 2 ("redencao", "dominar" ou ""). */
    public static String final_(ServerPlayer p) { return SagaNecron.tag(p).getString("medo_final"); }

    @Nullable
    public static Mission mission(String id) {
        BlockPos c = TerraSite.centro;
        return switch (id) {
            case "medo_17" -> m(id, Objective.of(Type.FONTE, "medo:hora_zero", 1, "earth", c), "medo_18");
            case "medo_18" -> m(id, Objective.of(Type.FONTE, "medo:sol", 1, null, null), null);
            default -> null;
        };
    }

    private static Mission m(String id, Objective o, @Nullable String next) {
        return new Mission(id, "principal", LinhaMedo.COR, List.of(o), () -> {
            List<ItemStack> l = new ArrayList<>();
            l.add(new ItemStack(LoreItems.MERITO.get(), 6));
            if (id.equals("medo_17")) l.add(new ItemStack(Items.TOTEM_OF_UNDYING));
            return l;
        }, 250, next, null);
    }

    private static void ponto(ServerPlayer p, String k) {
        FonteDados.chamado(p, k, 1);
        LoreData d = MissionManager.data(p);
        if (d != null) { MissionManager.evaluate(p, d); MissionManager.sync(p, d); }
    }

    private static String marca(ServerPlayer p) { return TAG + ":" + p.getUUID(); }

    private static boolean emAurora(ServerPlayer p, double r) {
        BlockPos c = TerraSite.centro;
        if (c == null) return p.level().dimension() == Level.OVERWORLD;
        return p.level().dimension() == Level.OVERWORLD && Math.hypot(p.getX() - c.getX(), p.getZ() - c.getZ()) < r;
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        LoreData d = MissionManager.data(p);
        if (d == null) return;
        if (d.isActive("medo_17") && FonteDados.chamado(p, "medo:hora_zero") < 1) { if (p.tickCount % 10 == 0) horaZero(p); }
        else if (ONDA.containsKey(p.getUUID())) desfazer(p);
        if (d.isActive("medo_18") && p.tickCount % 20 == 9) noite(p, d);
    }

    // ===================== Hora Zero =====================

    private static void horaZero(ServerPlayer p) {
        Integer onda = ONDA.get(p.getUUID());
        if (!emAurora(p, onda == null ? 60 : LONGE) || !p.isAlive()) {
            if (onda != null) { desfazer(p); p.sendSystemMessage(Component.translatable("medo.lanterna.oa_recomeca").withStyle(ChatFormatting.GRAY)); }
            return;
        }
        if (!PoderesArauto.arautoDe(p, "amarelo")) return;
        ServerLevel l = p.serverLevel();
        if (onda == null) {
            ONDA.put(p.getUUID(), 1);
            p.sendSystemMessage(Component.translatable("medo.lanterna.hz_comeca").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            l.playSound(null, p.blockPosition(), SoundEvents.RAID_HORN.get(), SoundSource.HOSTILE, 3f, 0.8f);
            ondaNova(p, 1);
            return;
        }
        List<LanternaEntity> vivos = l.getEntitiesOfClass(LanternaEntity.class, p.getBoundingBox().inflate(LONGE), x -> x.getTags().contains(marca(p)));
        for (LanternaEntity a : vivos) if (a.getTarget() == null) a.setTarget(p);
        ServerBossEvent b = BARRA.get(p.getUUID());
        if (b != null) b.setProgress(Math.max(0, vivos.size() / (float) Math.max(1, TOTAL.getOrDefault(p.getUUID(), 1))));
        if (!vivos.isEmpty()) return;
        if (onda < 3) {
            ONDA.put(p.getUUID(), onda + 1);
            p.sendSystemMessage(Component.translatable("medo.lanterna.hz_onda." + (onda + 1)).withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
            ondaNova(p, onda + 1);
            return;
        }
        desfazer(p);
        ponto(p, "medo:hora_zero");
        l.playSound(null, p.blockPosition(), SoundEvents.WITHER_DEATH, SoundSource.HOSTILE, 2f, 0.7f);
        p.sendSystemMessage(Component.translatable("medo.lanterna.hz_venceu").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        LanternaMod.LOGGER.info("Lanterna: {} venceu a Hora Zero (linha 2)", p.getGameProfile().getName());
    }

    private static void ondaNova(ServerPlayer p, int onda) {
        ServerLevel l = p.serverLevel();
        BuiltinCorps[] cores = {BuiltinCorps.RED, BuiltinCorps.ORANGE, BuiltinCorps.YELLOW, BuiltinCorps.GREEN, BuiltinCorps.BLUE, BuiltinCorps.INDIGO, BuiltinCorps.VIOLET};
        int n = 0;
        if (onda < 3) {
            int qtd = onda == 1 ? 8 : 10;
            for (int i = 0; i < qtd; i++) if (lanterna(p, cores[i % cores.length], onda == 2 && i < 2, null, 0)) n++;
        } else {
            for (int i = 0; i < LIDERES.length; i++)
                if (lanterna(p, cores[i], true, Component.translatable("medo.lanterna.resistencia." + LIDERES[i]), 90)) n++;
        }
        TOTAL.put(p.getUUID(), Math.max(1, n));
        ServerBossEvent b = BARRA.computeIfAbsent(p.getUUID(), k -> {
            ServerBossEvent nb = new ServerBossEvent(Component.translatable("medo.lanterna.hz_barra"), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_10);
            nb.addPlayer(p);
            return nb;
        });
        b.setName(Component.translatable("medo.lanterna.hz_barra_onda", onda));
        b.setProgress(1f);
    }

    private static boolean lanterna(ServerPlayer p, BuiltinCorps cor, boolean oficial, @Nullable Component nome, int vida) {
        ServerLevel l = p.serverLevel();
        LanternaEntity a = LanternaEntity.lanterna(l, cor, oficial);
        if (a == null) return false;
        double ang = l.random.nextDouble() * Math.PI * 2;
        a.moveTo(p.getX() + Math.cos(ang) * 16, p.getY() + 10, p.getZ() + Math.sin(ang) * 16, 0, 0);
        a.addTag(TAG);
        a.addTag(marca(p));
        if (nome != null) a.setCustomName(nome.copy().withStyle(st -> st.withColor(cor.color())));
        else a.setCustomName(Component.translatable("medo.lanterna.resistente").withStyle(st -> st.withColor(cor.color())));
        if (vida > 0) {
            var at = a.getAttribute(Attributes.MAX_HEALTH);
            if (at != null) { at.setBaseValue(vida); a.setHealth(vida); }
        }
        l.addFreshEntity(a);
        a.setTarget(p);
        return true;
    }

    private static void desfazer(ServerPlayer p) {
        ONDA.remove(p.getUUID());
        TOTAL.remove(p.getUUID());
        ServerBossEvent b = BARRA.remove(p.getUUID());
        if (b != null) b.removeAllPlayers();
        String m = marca(p);
        for (ServerLevel l : p.server.getAllLevels())
            for (var x : l.getEntities().getAll())
                if (x != null && x.getTags().contains(m)) x.discard();
    }

    // ===================== A Noite Final =====================

    private static void noite(ServerPlayer p, LoreData d) {
        if (FonteDados.chamado(p, "medo:sol") > 0) return;
        MinecraftServer s = p.server;
        ServerLevel terra = s.overworld();
        LoreWorldData w = LoreWorldData.get(s);
        // o Sol se apaga uma vez: a Terra fica parada na noite (para todos) até alguém acender o Sol de novo
        if (!w.siteBuilt(NOITE)) {
            w.markSite(NOITE);
            terra.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, s);
            terra.setDayTime(18000);
            terra.setWeatherParameters(0, 6000, true, false);
            for (ServerPlayer q : s.getPlayerList().getPlayers())
                q.sendSystemMessage(Component.translatable("medo.lanterna.sol_apagou").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.BOLD));
        }
        if (p.level().dimension() == Level.OVERWORLD) {
            terra.sendParticles(p, ParticleTypes.SNOWFLAKE, true, p.getX(), p.getY() + 3, p.getZ(), 30, 8, 4, 8, 0.01);
            if (p.getY() < ALTURA_SOL && p.tickCount % 200 == 9)
                p.displayClientMessage(Component.translatable("medo.lanterna.sol_dica", ALTURA_SOL).withStyle(ChatFormatting.GOLD), true);
        }
        if (p.level().dimension() != Level.OVERWORLD || p.getY() < ALTURA_SOL || !PoderesArauto.arautoDe(p, "amarelo")) return;
        // acima das nuvens: o Parallax solta a luz e o Sol acende de novo
        acenderSol(s);
        terra.sendParticles(ParticleTypes.FLASH, p.getX(), p.getY() + 2, p.getZ(), 3, 1, 1, 1, 0);
        terra.playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 4f, 0.5f);
        ponto(p, "medo:sol");
        for (ServerPlayer q : s.getPlayerList().getPlayers())
            q.sendSystemMessage(Component.translatable("medo.lanterna.sol_acendeu", p.getName()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        escolha(p);
    }

    static void acenderSol(MinecraftServer s) {
        ServerLevel terra = s.overworld();
        terra.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true, s);
        terra.setDayTime(1000);
        terra.setWeatherParameters(6000, 0, false, false);
        LoreWorldData.get(s).resetSite(NOITE);
    }

    /** As duas opções, clicáveis no chat. */
    public static void escolha(ServerPlayer p) {
        SagaNecron.tag(p).putBoolean("medo_escolha", true);
        p.sendSystemMessage(Component.translatable("medo.lanterna.escolha").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        Component red = Component.translatable("medo.lanterna.escolha_redencao").withStyle(st -> st.withColor(0x7FD8FF).withBold(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/lantern parallax escolher redencao"))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("medo.lanterna.escolha_redencao_dica"))));
        Component dom = Component.translatable("medo.lanterna.escolha_dominar").withStyle(st -> st.withColor(0xFFC020).withBold(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/lantern parallax escolher dominar"))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("medo.lanterna.escolha_dominar_dica"))));
        p.sendSystemMessage(Component.literal("   ").append(red).append(Component.literal("      ")).append(dom));
    }

    /** /lantern parallax escolher redencao|dominar (só vale para quem acendeu o Sol e ainda não escolheu). */
    public static int escolher(ServerPlayer p, String opcao) {
        if (!SagaNecron.tag(p).getBoolean("medo_escolha")) {
            p.sendSystemMessage(Component.translatable("medo.lanterna.escolha_nao").withStyle(ChatFormatting.GRAY));
            return 0;
        }
        SagaNecron.tag(p).remove("medo_escolha");
        MinecraftServer s = p.server;
        if (opcao.equals("redencao")) {
            SagaNecron.tag(p).putString("medo_final", "redencao");
            if (p.getGameProfile().getName().equals(EcoParallax.nomeParallax(p.server))) EcoParallax.liberto(p.server, "");
            EscolhaArauto.remover(p, "amarelo");
            String tropa = SagaNecron.tag(p).getString("origem");
            CorpsDefinition def = CorpsManager.get(LanternaMod.id(tropa.isEmpty() ? "green" : tropa));
            if (def != null) {
                EquipmentHelper.take(p, RingData.RING_SLOT);
                ItemStack novo = PowerRingItem.create(def.id(), def.color(), -1);
                PowerRingItem.setOwner(novo, p);
                EquipmentHelper.equip(p, RingData.RING_SLOT, novo);
            }
            LoreWorldData.get(s).markSite(REDIMIU);
            Cenas.mostrar(p, "medo_redencao", p.position());
            for (ServerPlayer q : s.getPlayerList().getPlayers())
                q.sendSystemMessage(Component.translatable("medo.lanterna.redencao_todos", p.getName()).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
        } else {
            SagaNecron.tag(p).putString("medo_final", "dominar");
            LoreWorldData.get(s).markSite(DOMINOU);
            EcoParallax.registrar(p);
            Dominio.aoDominar(s);
            Cenas.mostrar(p, "parallax_dominio");
            for (ServerPlayer q : s.getPlayerList().getPlayers())
                q.sendSystemMessage(Component.translatable("medo.lanterna.dominar_todos", p.getName()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        }
        LanternaMod.LOGGER.info("Lanterna: {} escolheu {} no fim da linha 2", p.getGameProfile().getName(), opcao);
        return 1;
    }

    /** Teste: volta os dois capítulos (e acende o Sol). */
    public static void zerar(ServerPlayer p) {
        desfazer(p);
        FonteDados.chamado(p, "medo:hora_zero", 0);
        FonteDados.chamado(p, "medo:sol", 0);
        SagaNecron.tag(p).remove("medo_escolha");
        SagaNecron.tag(p).remove("medo_final");
        LoreWorldData w = LoreWorldData.get(p.server);
        if (w.siteBuilt(NOITE)) acenderSol(p.server);
        w.resetSite(DOMINOU);
        w.resetSite(REDIMIU);
        LoreData d = MissionManager.data(p);
        if (d != null) for (String id : new String[]{"medo_17", "medo_18"}) { d.abandon(id); d.completed().remove(id); }
    }

    private NoiteFinal() {}
}
