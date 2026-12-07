package com.lanterna.parallax;

import com.lanterna.LanternaMod;
import com.lanterna.fonte.FonteDados;
import com.lanterna.lore.PlanetLore;
import com.lanterna.mission.LoreData;
import com.lanterna.mission.MissionManager;
import com.lanterna.necron.Cenas;
import com.lanterna.necron.ProximaSaga;
import com.lanterna.necron.SagaNecron;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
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
 * 1.1: saga do Parallax, linha do herói, Capítulo 1: O Despertar.
 *
 * Para quem terminou a saga do Necron como herói (o Parallax acordou dentro da Bateria de Korugar):
 *  1. A visão: no escuro, a Bateria Central de Korugar racha e o olho amarelo foge (cena de tela).
 *  2. O Chamado de Korugar: chegando perto da Bateria, a cena da prisão vazia (a câmera gira em volta da Bateria
 *     rachada, com o medo amarelo escorrendo).
 *  3. Rastros de Medo: três marcas de cristal amarelo pelo planeta, cada vez mais longe da cidade. Um feixe amarelo
 *     mostra a próxima; o anel lê cada uma em 4 segundos.
 *  4. As Crias do Medo: no fim do rastro, um ninho. Duas ondas de criaturas do medo (aranhas, vexes e traças
 *     brilhando amarelo). Limpo o ninho, o capítulo termina: o rastro aponta para a Terra.
 *
 * Tudo é de cada jogador (as marcas são lidas por cada um; as criaturas de cada um levam a marca dele), então
 * funciona igual com várias pessoas no servidor.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Despertar {
    public static final String CRIA = "lanterna_cria_medo";
    private static final String COMECOU = "parallax_cap1";
    private static final int LEITURA = 80, RAIO_MARCA = 7, RAIO_BATERIA = 40, RAIO_NINHO = 28;
    private static final Map<UUID, int[]> LEITURAS = new HashMap<>();
    private static final DustParticleOptions MEDO = new DustParticleOptions(new Vector3f(1f, 0.82f, 0.12f), 2.2f);

    // ===================== lugares (em volta da cidade de Korugar) =====================

    /** A marca i (1..3): cada vez mais longe da Bateria, numa espiral. */
    public static BlockPos marca(int i) {
        BlockPos h = PlanetLore.HUB;
        double a = Math.toRadians(30 + 105 * (i - 1));
        int r = 170 + 55 * (i - 1);   // fora da cidade
        return new BlockPos(h.getX() + (int) (Math.cos(a) * r), 0, h.getZ() + (int) (Math.sin(a) * r));
    }

    /** O ninho, onde o rastro termina. */
    public static BlockPos ninho() {
        BlockPos h = PlanetLore.HUB;
        double a = Math.toRadians(30 + 105 * 3);
        return new BlockPos(h.getX() + (int) (Math.cos(a) * 340), 0, h.getZ() + (int) (Math.sin(a) * 340));
    }

    private static BlockPos noChao(ServerLevel l, BlockPos p) {
        l.getChunk(p.getX() >> 4, p.getZ() >> 4);
        return new BlockPos(p.getX(), l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()), p.getZ());
    }

    private static boolean emKorugar(ServerPlayer p) {
        return PlanetLore.byDimension(p.level().dimension()) == PlanetLore.KORUGAR;
    }

    // ===================== tick =====================

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        if (p.tickCount % 100 == 41) comecar(p);
        LoreData d = MissionManager.data(p);
        if (d == null) return;
        if (p.tickCount % 20 == 13) acompanhar(p, d);
        if (!emKorugar(p)) return;
        if (d.isActive("parallax_1") && p.tickCount % 10 == 0) chegou(p);
        if (d.isActive("parallax_2")) rastro(p);
        if (d.isActive("parallax_3") && p.tickCount % 10 == 5) ninho(p);
        if (p.tickCount % 10 == 0 && FonteDados.chamado(p, "parallax:korugar") >= 1 && !d.isDone("parallax_3")) bateriaRachada(p);
    }

    private static final Map<UUID, String> ACOMPANHADA = new HashMap<>();

    /** Cada missão nova do capítulo passa a ser a acompanhada na tela (uma vez; depois o jogador escolhe). */
    private static void acompanhar(ServerPlayer p, LoreData d) {
        for (String id : new String[]{"parallax_1", "parallax_2", "parallax_3", "parallax_4", "parallax_5", "parallax_6", "parallax_7", "parallax_8", "parallax_9", "parallax_10", "parallax_11", "parallax_12"}) {
            if (!d.isActive(id)) continue;
            if (id.equals(ACOMPANHADA.get(p.getUUID()))) return;
            ACOMPANHADA.put(p.getUUID(), id);
            d.setTracked(id);
            MissionManager.sync(p, d);
            return;
        }
    }

    /** Começa o capítulo para quem venceu o Necron como herói (e não está no meio de outra parte da saga). */
    private static void comecar(ServerPlayer p) {
        if (SagaNecron.tag(p).getBoolean(COMECOU)) return;
        if (!ProximaSaga.HEROI.equals(ProximaSaga.caminho(p)) || !ProximaSaga.parallaxDesperto(p.server)) return;
        LoreData d = MissionManager.data(p);
        if (d == null || Cenas.emCena(p) || SagaNecron.assistindo(p)) return;
        if (d.active().keySet().stream().anyMatch(k -> k.startsWith("necron_"))) return;
        SagaNecron.tag(p).putBoolean(COMECOU, true);
        Cenas.mostrar(p, "parallax_fuga");
        MissionManager.start(p, "parallax_1");
        p.sendSystemMessage(Component.translatable("parallax.lanterna.chamado").withStyle(ChatFormatting.GOLD));
    }

    // ===================== O Chamado de Korugar =====================

    private static void chegou(ServerPlayer p) {
        if (FonteDados.chamado(p, "parallax:korugar") >= 1) return;
        BlockPos h = PlanetLore.HUB;
        if (Math.hypot(p.getX() - h.getX(), p.getZ() - h.getZ()) > RAIO_BATERIA) return;
        FonteDados.chamado(p, "parallax:korugar", 1);
        BlockPos b = noChao(p.serverLevel(), h);
        Cenas.mostrar(p, "prisao_vazia", Vec3.atBottomCenterOf(b), p.position());
        p.serverLevel().playSound(null, b, SoundEvents.GLASS_BREAK, SoundSource.AMBIENT, 1.4f, 0.5f);
    }

    /** O medo amarelo escorrendo da Bateria rachada (só para quem já viu a prisão vazia). */
    private static void bateriaRachada(ServerPlayer p) {
        BlockPos h = PlanetLore.HUB;
        if (Math.hypot(p.getX() - h.getX(), p.getZ() - h.getZ()) > 120) return;
        ServerLevel l = p.serverLevel();
        BlockPos b = noChao(l, h);
        l.sendParticles(p, MEDO, true, b.getX() + 0.5, b.getY() + 3 + l.random.nextDouble() * 6, b.getZ() + 0.5, 6, 1.2, 2, 1.2, 0);
    }

    // ===================== Rastros de Medo =====================

    private static void rastro(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        int[] lido = LEITURAS.computeIfAbsent(p.getUUID(), k -> new int[4]);
        for (int i = 1; i <= 3; i++) {
            if (FonteDados.chamado(p, "parallax:rastro_" + i) >= 1) continue;
            BlockPos m = marca(i);
            double dist = Math.hypot(p.getX() - m.getX(), p.getZ() - m.getZ());
            if (dist < 140 && p.tickCount % 20 == 0) construirMarca(l, m);
            if (p.tickCount % 15 == 0 && dist < 500) {
                BlockPos ch = noChao(l, m);
                for (int k = 0; k < 16; k++) l.sendParticles(p, MEDO, true, ch.getX() + 0.5, ch.getY() + 2 + k * 2, ch.getZ() + 0.5, 1, 0.1, 0.3, 0.1, 0);
            }
            if (dist < RAIO_MARCA) {
                lido[i]++;
                if (lido[i] % 10 == 0) p.displayClientMessage(Component.translatable("parallax.lanterna.lendo", lido[i] * 100 / LEITURA).withStyle(ChatFormatting.GOLD), true);
                if (lido[i] >= LEITURA) {
                    FonteDados.chamado(p, "parallax:rastro_" + i, 1);
                    p.sendSystemMessage(Component.translatable("parallax.lanterna.rastro_" + i).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
                    l.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2f, 1.4f);
                    MissionManager.evaluate(p, MissionManager.data(p));
                }
            } else lido[i] = Math.max(0, lido[i] - 1);
            return;   // uma marca por vez
        }
    }

    /** A marca: chão de basalto com cristais amarelos espetados e uma luz no meio (uma vez). */
    private static void construirMarca(ServerLevel l, BlockPos m) {
        BlockPos ch = noChao(l, m);
        if (l.getBlockState(ch.below()).is(Blocks.SHROOMLIGHT) || l.getBlockState(ch).is(Blocks.YELLOW_STAINED_GLASS)) return;
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++) {
                if (dx * dx + dz * dz > 5) continue;
                BlockPos b = noChao(l, ch.offset(dx, 0, dz)).below();
                l.setBlock(b, (dx + dz) % 2 == 0 ? Blocks.BASALT.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState(), 3);
            }
        l.setBlock(ch.below(), Blocks.SHROOMLIGHT.defaultBlockState(), 3);
        l.setBlock(ch, Blocks.YELLOW_STAINED_GLASS.defaultBlockState(), 3);
        l.setBlock(ch.above(), Blocks.YELLOW_STAINED_GLASS.defaultBlockState(), 3);
        l.setBlock(ch.above(2), Blocks.YELLOW_STAINED_GLASS_PANE.defaultBlockState(), 3);
        l.setBlock(ch.offset(1, 0, 1), Blocks.YELLOW_STAINED_GLASS.defaultBlockState(), 3);
        l.setBlock(ch.offset(-1, 0, 1), Blocks.YELLOW_STAINED_GLASS_PANE.defaultBlockState(), 3);
    }

    // ===================== As Crias do Medo =====================

    private static String minhas(ServerPlayer p) { return CRIA + ":" + p.getUUID(); }

    private static void ninho(ServerPlayer p) {
        if (FonteDados.chamado(p, "parallax:ninho") >= 1) return;
        ServerLevel l = p.serverLevel();
        BlockPos n = ninho();
        double dist = Math.hypot(p.getX() - n.getX(), p.getZ() - n.getZ());
        BlockPos ch = noChao(l, n);
        if (dist < 500 && p.tickCount % 20 == 5)
            for (int k = 0; k < 16; k++) l.sendParticles(p, MEDO, true, ch.getX() + 0.5, ch.getY() + 2 + k * 2, ch.getZ() + 0.5, 1, 0.1, 0.3, 0.1, 0);
        if (dist > 80) return;
        construirNinho(l, ch);
        int onda = FonteDados.chamado(p, "parallax:onda");
        AABB area = new AABB(ch).inflate(70, 40, 70);
        var vivas = l.getEntitiesOfClass(Mob.class, area, m -> m.isAlive() && m.getTags().contains(minhas(p)));
        for (Mob m : vivas) if (p.tickCount % 20 == 5) l.sendParticles(MEDO, m.getX(), m.getY() + m.getBbHeight() * 0.6, m.getZ(), 2, 0.25, 0.25, 0.25, 0);
        if (!vivas.isEmpty()) return;
        if (onda == 0 && dist < RAIO_NINHO) {
            soltar(p, l, ch, 1);
            FonteDados.chamado(p, "parallax:onda", 1);
            p.sendSystemMessage(Component.translatable("parallax.lanterna.ninho_1").withStyle(ChatFormatting.GOLD));
        } else if (onda == 1) {
            soltar(p, l, ch, 2);
            FonteDados.chamado(p, "parallax:onda", 2);
            p.sendSystemMessage(Component.translatable("parallax.lanterna.ninho_2").withStyle(ChatFormatting.GOLD));
        } else if (onda == 2) {
            FonteDados.chamado(p, "parallax:onda", 3);
            FonteDados.chamado(p, "parallax:ninho", 1);
            limparNinho(l, ch);
            fim(p);
            MissionManager.evaluate(p, MissionManager.data(p));
        }
    }

    /** Uma onda de crias do medo saindo do ninho. */
    private static void soltar(ServerPlayer p, ServerLevel l, BlockPos ch, int onda) {
        int n = onda == 1 ? 5 : 7;
        l.playSound(null, ch, SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 1.2f, 1.6f);
        for (int i = 0; i < n; i++) {
            EntityType<? extends Mob> tipo = switch ((i + onda) % 4) {
                case 0 -> EntityType.SPIDER;
                case 1 -> EntityType.CAVE_SPIDER;
                case 2 -> onda == 2 ? EntityType.VEX : EntityType.SPIDER;
                default -> EntityType.ENDERMITE;
            };
            Mob m = tipo.create(l);
            if (m == null) continue;
            double a = Math.PI * 2 * i / n;
            BlockPos at = noChao(l, ch.offset((int) (Math.cos(a) * 5), 0, (int) (Math.sin(a) * 5)));
            m.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, l.random.nextFloat() * 360, 0);
            // nunca dentro de um tronco ou de uma pedra (morreria sufocada e a onda acabaria sozinha)
            for (int k = 0; k < 10 && !l.noCollision(m); k++) m.moveTo(m.getX(), m.getY() + 1, m.getZ());
            if (!l.noCollision(m)) m.moveTo(ch.getX() + 0.5, ch.getY() + 1, ch.getZ() + 0.5);
            m.finalizeSpawn(l, l.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null, null);
            m.setPersistenceRequired();
            m.addTag(CRIA);
            m.addTag(minhas(p));
            m.setCustomName(Component.translatable("parallax.lanterna.cria").withStyle(ChatFormatting.YELLOW));
            m.addEffect(new MobEffectInstance(MobEffects.GLOWING, Integer.MAX_VALUE, 0, false, false));
            m.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, Integer.MAX_VALUE, 0, false, false));
            var vida = m.getAttribute(Attributes.MAX_HEALTH);
            if (vida != null) { vida.setBaseValue(vida.getBaseValue() * (onda == 1 ? 2 : 3)); m.setHealth(m.getMaxHealth()); }
            m.setTarget(p);
            l.addFreshEntity(m);
            l.sendParticles(MEDO, m.getX(), m.getY() + 0.5, m.getZ(), 20, 0.4, 0.6, 0.4, 0);
        }
    }

    /** O ninho: uma cratera rasa de pedra-negra com cristais amarelos em volta (uma vez). */
    private static void construirNinho(ServerLevel l, BlockPos ch) {
        if (l.getBlockState(ch.below()).is(Blocks.SHROOMLIGHT) || l.getBlockState(ch.below()).is(Blocks.BLACKSTONE)) return;
        for (int dx = -4; dx <= 4; dx++)
            for (int dz = -4; dz <= 4; dz++) {
                if (dx * dx + dz * dz > 17) continue;
                BlockPos b = noChao(l, ch.offset(dx, 0, dz)).below();
                l.setBlock(b, (dx * 3 + dz) % 3 == 0 ? Blocks.BLACKSTONE.defaultBlockState() : Blocks.BASALT.defaultBlockState(), 3);
                if (dx * dx + dz * dz >= 13 && (dx + dz) % 2 == 0) {
                    l.setBlock(b.above(), Blocks.YELLOW_STAINED_GLASS.defaultBlockState(), 3);
                    l.setBlock(b.above(2), Blocks.YELLOW_STAINED_GLASS_PANE.defaultBlockState(), 3);
                }
            }
        l.setBlock(ch.below(), Blocks.BLACKSTONE.defaultBlockState(), 3);
        l.setBlock(ch, Blocks.SHROOMLIGHT.defaultBlockState(), 3);
    }

    /** O ninho apaga: a luz do meio vira pedra. */
    private static void limparNinho(ServerLevel l, BlockPos ch) {
        if (l.getBlockState(ch).is(Blocks.SHROOMLIGHT)) l.setBlock(ch, Blocks.BASALT.defaultBlockState(), 3);
        l.playSound(null, ch, SoundEvents.BEACON_DEACTIVATE, SoundSource.AMBIENT, 1.2f, 1.2f);
    }

    /** Fim do capítulo: o rastro aponta para a Terra. */
    private static void fim(ServerPlayer p) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 90, 25));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("parallax.lanterna.cap1_titulo").withStyle(ChatFormatting.GOLD)));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("parallax.lanterna.cap1_sub").withStyle(ChatFormatting.YELLOW)));
        p.sendSystemMessage(Component.translatable("parallax.lanterna.cap1_fim").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1f);
    }

    /** Teste: zera o capítulo (e as criaturas dele). */
    public static void zerar(ServerPlayer p) {
        SagaNecron.tag(p).remove(COMECOU);
        LEITURAS.remove(p.getUUID());
        for (String k : new String[]{"parallax:korugar", "parallax:rastro_1", "parallax:rastro_2", "parallax:rastro_3", "parallax:ninho", "parallax:onda"})
            FonteDados.chamado(p, k, 0);
    }

    private Despertar() {}
}
