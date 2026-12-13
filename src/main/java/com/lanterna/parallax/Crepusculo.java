package com.lanterna.parallax;

import com.lanterna.LanternaMod;
import com.lanterna.arauto.EscolhaArauto;
import com.lanterna.arauto.PoderesArauto;
import com.lanterna.corps.CorpsDefinition;
import com.lanterna.corps.CorpsManager;
import com.lanterna.especies.LanternaEntity;
import com.lanterna.fonte.FonteDados;
import com.lanterna.item.PowerRingItem;
import com.lanterna.lore.LoreItems;
import com.lanterna.lore.LoreWorldData;
import com.lanterna.lore.PlanetLore;
import com.lanterna.capability.RingData;
import com.lanterna.mission.LoreData;
import com.lanterna.mission.Mission;
import com.lanterna.mission.MissionManager;
import com.lanterna.mission.Objective;
import com.lanterna.mission.Objective.Type;
import com.lanterna.necron.Cenas;
import com.lanterna.power.EquipmentHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * 2.4.0: linha 2 (Eu Sou o Medo), Capítulos 2 a 4.
 *
 *  medo_6       O Vazio            o anel quase apagado; uma voz no fundo dele oferece força. Juntar medo para ela
 *                                  (vencer 25 criaturas hostis).
 *  medo_7       O Caminho          ir até a Bateria Central de Korugar, onde a voz está presa.
 *  medo_8       A Libertação       junto à Bateria, quebrar a prisão (40 s) enquanto a Tropa Amarela defende. Cena da
 *                                  fusão: o jogador vira o Parallax (Arauto do Parallax, a 100%, com a Forma Verdadeira).
 *  medo_9..14   Crepúsculo         como Parallax, drenar a Bateria Central de cada Tropa (45 s junto a ela), uma por
 *                                  planeta, com os Lanternas da Tropa defendendo. Cada bateria drenada fica marcada no mundo.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Crepusculo {
    /** A ordem das Tropas no Crepúsculo (a Amarela é a do próprio Parallax). */
    public static final String[] TROPAS = {"red", "orange", "green", "blue", "indigo", "violet"};
    public static final String DRENADA = "medo:bateria_drenada:";
    static final int LIBERTAR = 40, DRENAR = 45, RAIO = 18;
    static final String DEFENSOR = "lanterna_defensor_medo";
    private static final Map<UUID, Integer> PROGRESSO = new HashMap<>();
    private static final Map<UUID, Long> CENA = new HashMap<>();

    public static boolean drenada(net.minecraft.server.MinecraftServer s, String tropa) { return LoreWorldData.get(s).siteBuilt(DRENADA + tropa); }

    @Nullable
    public static Mission mission(String id) {
        return switch (id) {
            case "medo_6" -> m(id, Objective.of(Type.KILL, "qualquer", 25, null, null), "medo_7");
            case "medo_7" -> m(id, Objective.of(Type.FONTE, "medo:korugar", 1, "korugar", PlanetLore.HUB), "medo_8");
            case "medo_8" -> m(id, Objective.of(Type.FONTE, "medo:libertou", 1, "korugar", PlanetLore.HUB), "medo_9");
            default -> {
                if (!id.startsWith("medo_")) yield null;
                int n;
                try { n = Integer.parseInt(id.substring(5)); } catch (NumberFormatException e) { yield null; }
                if (n == 15 || n == 16) yield QuedaMedo.mission(id);
                if (n == 17 || n == 18) yield NoiteFinal.mission(id);
                if (n < 9 || n >= 9 + TROPAS.length) yield null;
                String tr = TROPAS[n - 9];
                PlanetLore pl = PlanetLore.byCorps(LanternaMod.id(tr));
                yield m(id, Objective.of(Type.FONTE, "medo:drenou_" + tr, 1, pl == null ? null : pl.planet, PlanetLore.HUB),
                        n + 1 < 9 + TROPAS.length ? "medo_" + (n + 1) : "medo_15");
            }
        };
    }

    private static Mission m(String id, Objective o, @Nullable String next) {
        return new Mission(id, "principal", LinhaMedo.COR, List.of(o), () -> {
            List<ItemStack> l = new ArrayList<>();
            l.add(new ItemStack(LoreItems.MERITO.get(), 3));
            if (id.equals("medo_8")) l.add(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
            return l;
        }, 120, next, null);
    }

    /** Qual Tropa a missão do Crepúsculo pede (null se não é uma delas). */
    @Nullable
    static String tropaDe(LoreData d) {
        for (int i = 0; i < TROPAS.length; i++) if (d.isActive("medo_" + (9 + i))) return TROPAS[i];
        return null;
    }

    private static void ponto(ServerPlayer p, String k) {
        FonteDados.chamado(p, k, 1);
        LoreData d = MissionManager.data(p);
        if (d != null) { MissionManager.evaluate(p, d); MissionManager.sync(p, d); }
    }

    private static boolean noPlaneta(ServerPlayer p, String planet) {
        PlanetLore pl = PlanetLore.byDimension(p.level().dimension());
        return pl != null && pl.planet.equals(planet);
    }

    private static double distHub(ServerPlayer p) {
        BlockPos h = PlanetLore.HUB;
        return Math.hypot(p.getX() - h.getX(), p.getZ() - h.getZ());
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 20 != 3) return;
        LoreData d = MissionManager.data(p);
        if (d == null) return;
        if ((d.isActive("medo_6") || d.isActive("medo_7")) && p.getRandom().nextInt(120) == 0) voz(p);
        if (d.isActive("medo_7") && noPlaneta(p, "korugar") && distHub(p) < 60) {
            ponto(p, "medo:korugar");
            p.sendSystemMessage(Component.translatable("medo.lanterna.voz_chegou").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        }
        if (d.isActive("medo_8")) libertar(p);
        String tr = tropaDe(d);
        if (tr != null) drenar(p, tr);
        Long fim = CENA.get(p.getUUID());
        if (fim != null && p.server.getTickCount() >= fim) { CENA.remove(p.getUUID()); virarParallax(p); }
    }

    private static void voz(ServerPlayer p) {
        p.sendSystemMessage(Component.translatable("medo.lanterna.voz_" + (1 + p.getRandom().nextInt(4))).withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        p.playNotifySound(SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.5f, 0.5f);
    }

    // ===================== A Libertação =====================

    private static void libertar(ServerPlayer p) {
        if (FonteDados.chamado(p, "medo:libertou") > 0 || CENA.containsKey(p.getUUID()) || Cenas.emCena(p)) return;
        if (!noPlaneta(p, "korugar") || distHub(p) > RAIO) { PROGRESSO.remove(p.getUUID()); return; }
        int pr = PROGRESSO.merge(p.getUUID(), 1, Integer::sum);
        if (pr == 1) p.sendSystemMessage(Component.translatable("medo.lanterna.libertar_comeca").withStyle(ChatFormatting.GOLD));
        puxar(p, 0xFFD020);
        defensores(p, PlanetLore.byPlanet("korugar"), pr, 5);
        p.displayClientMessage(Component.translatable("medo.lanterna.libertar_progresso", Math.min(100, pr * 100 / LIBERTAR)).withStyle(ChatFormatting.GOLD), true);
        if (pr < LIBERTAR) return;
        PROGRESSO.remove(p.getUUID());
        Cenas.mostrar(p, "parallax_medo");
        CENA.put(p.getUUID(), p.server.getTickCount() + (long) Cenas.duracao("parallax_medo"));
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 3f, 0.4f);
    }

    /** Fim da cena: o medo entra no jogador. Ele vira o Arauto do Parallax (a 100%) e o anel fica amarelo. */
    private static void virarParallax(ServerPlayer p) {
        EscolhaArauto.definir(p, "amarelo", "pleno");
        CorpsDefinition def = CorpsManager.get(LanternaMod.id("yellow"));
        if (def != null) {
            EquipmentHelper.take(p, RingData.RING_SLOT);
            ItemStack novo = PowerRingItem.create(def.id(), def.color(), -1);
            PowerRingItem.setOwner(novo, p);
            EquipmentHelper.equip(p, RingData.RING_SLOT, novo);
        }
        limparDefensores(p);
        ponto(p, "medo:libertou");
        p.sendSystemMessage(Component.translatable("medo.lanterna.virou").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        for (ServerPlayer q : p.server.getPlayerList().getPlayers())
            if (q != p) q.sendSystemMessage(Component.translatable("medo.lanterna.virou_todos", p.getName()).withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        LanternaMod.LOGGER.info("Lanterna: {} virou o Parallax (linha 2)", p.getGameProfile().getName());
        EcoParallax.liberto(p.server, p.getGameProfile().getName());
    }

    // ===================== Crepúsculo =====================

    private static void drenar(ServerPlayer p, String tr) {
        PlanetLore pl = PlanetLore.byCorps(LanternaMod.id(tr));
        if (pl == null) return;
        if (FonteDados.chamado(p, "medo:drenou_" + tr) > 0) return;
        if (drenada(p.server, tr)) { ponto(p, "medo:drenou_" + tr); return; }   // outro Parallax já drenou esta
        if (!noPlaneta(p, pl.planet) || distHub(p) > RAIO) { PROGRESSO.remove(p.getUUID()); return; }
        if (!PoderesArauto.arautoDe(p, "amarelo")) {
            p.displayClientMessage(Component.translatable("medo.lanterna.precisa_parallax").withStyle(ChatFormatting.RED), true);
            return;
        }
        int pr = PROGRESSO.merge(p.getUUID(), 1, Integer::sum);
        if (pr == 1) p.sendSystemMessage(Component.translatable("medo.lanterna.drenar_comeca", Component.translatable("necron.lanterna.tropa." + tr)).withStyle(ChatFormatting.GOLD));
        puxar(p, pl.corps.color());
        defensores(p, pl, pr, 6);
        p.displayClientMessage(Component.translatable("medo.lanterna.drenar_progresso", Math.min(100, pr * 100 / DRENAR)).withStyle(ChatFormatting.GOLD), true);
        if (pr < DRENAR) return;
        PROGRESSO.remove(p.getUUID());
        LoreWorldData.get(p.server).markSite(DRENADA + tr);
        limparDefensores(p);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 3f, 0.5f);
        ponto(p, "medo:drenou_" + tr);
        for (ServerPlayer q : p.server.getPlayerList().getPlayers())
            q.sendSystemMessage(Component.translatable("medo.lanterna.drenou_todos", Component.translatable("necron.lanterna.tropa." + tr), p.getName())
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        LanternaMod.LOGGER.info("Lanterna: {} drenou a Bateria da Tropa {} (linha 2)", p.getGameProfile().getName(), tr);
        LoreData d = MissionManager.data(p);
        if (d != null && d.isDone("medo_" + (8 + TROPAS.length)))
            p.sendSystemMessage(Component.translatable("medo.lanterna.crepusculo_fim").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
    }

    /** A luz da bateria sendo puxada para o jogador. */
    private static void puxar(ServerPlayer p, int cor) {
        ServerLevel l = p.serverLevel();
        BlockPos h = PlanetLore.HUB;
        int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, h.getX(), h.getZ());
        DustParticleOptions dd = new DustParticleOptions(new Vector3f(((cor >> 16) & 255) / 255f, ((cor >> 8) & 255) / 255f, (cor & 255) / 255f), 1.6f);
        Vec3 de = new Vec3(h.getX() + 0.5, y + 8, h.getZ() + 0.5), ate = p.position().add(0, 1.2, 0);
        for (int k = 0; k < 24; k++) {
            Vec3 q = de.lerp(ate, (k + l.random.nextDouble()) / 24);
            l.sendParticles(dd, q.x, q.y, q.z, 1, 0.1, 0.1, 0.1, 0);
        }
        l.sendParticles(new DustParticleOptions(new Vector3f(1f, 0.82f, 0.12f), 2f), p.getX(), p.getY() + 1, p.getZ(), 6, 0.4, 0.6, 0.4, 0);
        if (p.tickCount % 100 == 3) l.playSound(null, p.blockPosition(), SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 2f, 0.5f);
    }

    /** A Tropa defende a bateria: dois Lanternas a cada 8 segundos, até {@code max} de uma vez. */
    private static void defensores(ServerPlayer p, @Nullable PlanetLore pl, int pr, int max) {
        if (pl == null || pr % 8 != 1) return;
        ServerLevel l = p.serverLevel();
        String tag = DEFENSOR + ":" + p.getUUID();
        if (l.getEntitiesOfClass(LanternaEntity.class, p.getBoundingBox().inflate(48), x -> x.getTags().contains(tag)).size() >= max) return;
        for (int i = 0; i < 2; i++) {
            LanternaEntity a = LanternaEntity.lanterna(l, pl.corps, i == 0 && pr > 16);
            if (a == null) continue;
            double ang = l.random.nextDouble() * Math.PI * 2;
            a.moveTo(p.getX() + Math.cos(ang) * 12, p.getY() + 6, p.getZ() + Math.sin(ang) * 12, 0, 0);
            a.addTag(DEFENSOR);
            a.addTag(tag);
            a.setCustomName(Component.translatable("necron.lanterna.defensor", Component.translatable("necron.lanterna.tropa." + pl.corps.id().getPath()))
                    .withStyle(st -> st.withColor(pl.corps.color())));
            l.addFreshEntity(a);
            a.setTarget(p);
        }
    }

    private static void limparDefensores(ServerPlayer p) {
        String tag = DEFENSOR + ":" + p.getUUID();
        for (LanternaEntity a : p.serverLevel().getEntitiesOfClass(LanternaEntity.class, p.getBoundingBox().inflate(80), x -> x.getTags().contains(tag))) {
            p.serverLevel().sendParticles(ParticleTypes.POOF, a.getX(), a.getY() + 1, a.getZ(), 10, 0.3, 0.5, 0.3, 0.02);
            a.discard();
        }
    }

    /** Teste: volta os capítulos (as marcas do mundo também). */
    public static void zerar(ServerPlayer p) {
        PROGRESSO.remove(p.getUUID());
        CENA.remove(p.getUUID());
        FonteDados.chamado(p, "medo:korugar", 0);
        FonteDados.chamado(p, "medo:libertou", 0);
        for (String t : TROPAS) { FonteDados.chamado(p, "medo:drenou_" + t, 0); LoreWorldData.get(p.server).resetSite(DRENADA + t); }
        LoreData d = MissionManager.data(p);
        if (d != null) for (int i = 6; i < 9 + TROPAS.length; i++) { d.abandon("medo_" + i); d.completed().remove("medo_" + i); }
    }

    private Crepusculo() {}
}
