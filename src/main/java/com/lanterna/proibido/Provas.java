package com.lanterna.proibido;

import com.lanterna.LanternaMod;
import com.lanterna.arauto.ArautoDados;
import com.lanterna.arauto.Arautos;
import com.lanterna.arauto.Corpo;
import com.lanterna.arauto.Efeito;
import com.lanterna.arauto.FormaVerdadeira;
import com.lanterna.baterias.Tropa;
import com.lanterna.fonte.FonteDados;
import com.lanterna.mission.MissionManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * 1.9.0: as Provas da Dimensão: o caminho dos 75% (ou 45%) até os 100% do poder da entidade.
 * <ol>
 *  <li>O Arauto vai ao bioma da entidade dele na Dimensão das Entidades e chega perto dela: ela fala e passa as provas
 *      (a missão arauto_&lt;tropa&gt;_6), com as coordenadas.</li>
 *  <li>Dois lugares do bioma para ir (construídos na primeira vez que alguém chega perto). Parallax: o Altar do Pavor
 *      (subir ao altar) e o Poço dos Pesadelos (descer até o fundo).</li>
 *  <li>Feitos os dois, ao voltar até a entidade surge o chefe: a Sombra do Parallax, com o corpo da entidade (pele e
 *      animação), barra de chefe e os poderes dela (grito, garras, tentáculos).</li>
 *  <li>Vencida a Sombra: 100% do poder e a Forma Verdadeira (Alt+T).</li>
 * </ol>
 * Por enquanto só o Parallax tem as provas; as outras entidades dizem que ainda não é a hora.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Provas {
    public static final Set<String> COM_PROVAS = Set.of("verde", "amarelo", "vermelho", "laranja", "azul", "indigo", "violeta");
    public static final String SOMBRA = "lanterna_sombra";
    private static final Map<Integer, ServerBossEvent> BARRAS = new HashMap<>();

    static String missao(String tropa) { return "arauto_" + tropa + "_6"; }

    /** O lugar n (1 ou 2) das provas: a 70 blocos do centro do passeio, numa direção que ainda é o bioma. */
    private static final Map<Integer, int[]> LUGARES = new HashMap<>();

    public static BlockPos lugar(ServerLevel l, Tropa t, int n) {
        int[] xz = LUGARES.computeIfAbsent(t.ordinal() * 2 + n, k -> lugarXZ(l, t, n));
        int x = xz[0], z = xz[1];
        ArautoDados d = ArautoDados.get(l.getServer());
        String k = "prova_" + t.nome + "_" + n;
        if (d.marca(k)) return new BlockPos(x, d.numero(k), z);
        int y = l.getChunkSource().getGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, l, l.getChunkSource().randomState());
        return new BlockPos(x, Math.max(y, l.getSeaLevel()), z);
    }

    @SubscribeEvent
    public static void parou(net.minecraftforge.event.server.ServerStoppedEvent e) { LUGARES.clear(); }

    private static int[] lugarXZ(ServerLevel l, Tropa t, int n) {
        Vec3 c = EntidadesDimensao.centroFixo(l, t);
        var chave = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME, LanternaMod.id("entidades_" + t.nome));
        double base = t.ordinal() * 0.9 + (n == 1 ? 0 : Math.PI);
        int x = (int) c.x, z = (int) c.z;
        for (int k = 0; k < 12; k++) {
            double a = base + k * (Math.PI / 6) * (k % 2 == 0 ? 1 : -1) * ((k + 1) / 2);
            int xx = (int) (c.x + Math.cos(a) * 70), zz = (int) (c.z + Math.sin(a) * 70);
            if (EntidadesDimensao.bioma(l, xx, zz, chave)) { x = xx; z = zz; break; }
        }
        return new int[]{x, z};
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        MinecraftServer s = e.getServer();
        ServerLevel l = s.getLevel(SetorProibido.ENTIDADES);
        if (l == null || l.players().isEmpty()) return;
        long agora = s.overworld().getGameTime();
        if (agora % 10 != 5) return;
        ArautoDados d = ArautoDados.get(s);
        for (ServerPlayer p : l.players()) {
            for (Tropa t : Tropa.values()) {
                Vec3 c = EntidadesDimensao.centroFixo(l, t);
                if (c == null) continue;
                double dx = p.getX() - c.x, dz = p.getZ() - c.z;
                if (dx * dx + dz * dz <= 260 * 260) construir(l, d, t);
                if (!p.getUUID().equals(d.arauto(t.nome))) continue;
                passo(p, l, d, t, agora);
            }
        }
        if (agora % 40 == 25) sombras(l);
    }

    /** O andamento das provas de um Arauto perto do bioma da entidade dele. */
    private static void passo(ServerPlayer p, ServerLevel l, ArautoDados d, Tropa t, long agora) {
        String e = t.nome;
        // 1.9.3: qualquer uma das entidades dessa Tropa na Dimensão serve (a principal ou as que passeiam por outros biomas)
        boolean perto = EntidadesDimensao.maisPerto(p.server, t, p.position(), 45) != null;
        if (d.pleno(e)) {
            if (perto && FonteDados.chamado(p, "prova_pleno_fala:" + e) < 1) { FonteDados.chamado(p, "prova_pleno_fala:" + e, 1); Arautos.fala(p, e, "prova.lanterna.pleno_visita"); }
            return;
        }
        if (!COM_PROVAS.contains(e)) {
            if (perto && FonteDados.chamado(p, "prova_cedo:" + e) < 1) { FonteDados.chamado(p, "prova_cedo:" + e, 1); Arautos.fala(p, e, "prova.lanterna.cedo"); }
            return;
        }
        var ld = MissionManager.data(p);
        if (ld == null) return;
        // virou Arauto de novo (perdeu os 100% antes): as provas recomeçam do zero
        if (ld.isDone(missao(e)) && !ld.isActive(missao(e))) {
            ld.completed().remove(missao(e));
            ld.abandon(missao(e));
            for (String k : new String[]{"prova_lugar1:", "prova_lugar2:", "prova_chefe:"}) FonteDados.chamado(p, k + e, 0);
        }
        boolean ativa = ld.isActive(missao(e));
        // 1) perto dela pela primeira vez: ela fala e passa as provas
        if (!ativa) {
            if (!perto) return;
            MissionManager.start(p, missao(e));
            for (int i = 0; i < 3; i++) { int k = i; FormaVerdadeira.depois(i * 60, () -> Arautos.fala(p, e, "prova.lanterna." + e + ".chamado." + k)); }
            BlockPos a = lugar(l, t, 1), b = lugar(l, t, 2);
            FormaVerdadeira.depois(200, () -> {
                p.sendSystemMessage(Component.translatable("prova.lanterna." + e + ".lugar1.onde", a.getX(), a.getY(), a.getZ()).withStyle(s -> s.withColor(t.cor)));
                p.sendSystemMessage(Component.translatable("prova.lanterna." + e + ".lugar2.onde", b.getX(), b.getY(), b.getZ()).withStyle(s -> s.withColor(t.cor)));
            });
            return;
        }
        // 2) os dois lugares
        for (int n = 1; n <= 2; n++) {
            String k = "prova_lugar" + n + ":" + e;
            if (FonteDados.chamado(p, k) >= 1) continue;
            BlockPos lg = lugar(l, t, n);
            double hx = p.getX() - (lg.getX() + 0.5), hz = p.getZ() - (lg.getZ() + 0.5);
            boolean chegou = chegou(t, n, hx * hx + hz * hz, p.getY() - lg.getY());
            if (!chegou) continue;
            FonteDados.chamado(p, k, 1);
            MissionManager.evaluate(p, MissionManager.data(p));
            Arautos.fala(p, e, "prova.lanterna." + e + ".lugar" + n + ".fala");
            Efeito.mandar(l, Efeito.ONDA, p.position(), t.cor, 8, 30);
            l.playSound(null, p.blockPosition(), SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.AMBIENT, 1.4f, 0.6f);
            if (FonteDados.chamado(p, "prova_lugar1:" + e) >= 1 && FonteDados.chamado(p, "prova_lugar2:" + e) >= 1)
                p.sendSystemMessage(Component.translatable("prova.lanterna.volte", Arautos.entidade(e)).withStyle(s -> s.withColor(t.cor).withBold(true)));
        }
        // 3) os dois feitos e de volta junto dela: a Sombra
        if (FonteDados.chamado(p, "prova_lugar1:" + e) >= 1 && FonteDados.chamado(p, "prova_lugar2:" + e) >= 1 && FonteDados.chamado(p, "prova_chefe:" + e) < 1 && perto)
            sombra(p, l, t);
    }

    // ===================== os lugares (construídos uma vez por mundo) =====================

    private static void construir(ServerLevel l, ArautoDados d, Tropa t) {
        if (!COM_PROVAS.contains(t.nome)) return;
        for (int n = 1; n <= 2; n++) {
            String k = "prova_" + t.nome + "_" + n;
            if (d.marca(k)) continue;
            BlockPos c = lugar(l, t, n);
            if (!l.hasChunksAt(c.offset(-8, 0, -8), c.offset(8, 0, 8))) continue;
            // a altura certa, agora que o chão existe
            c = new BlockPos(c.getX(), l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ()), c.getZ());
            if (t == Tropa.VERMELHO) { if (n == 1) arena(l, c); else fonteVinganca(l, c); }
            else if (t == Tropa.LARANJA) { if (n == 1) cofre(l, c); else ninho(l, c); }
            else if (t == Tropa.AZUL) { if (n == 1) santuario(l, c); else ninhoAdara(l, c); }
            else if (t == Tropa.INDIGO) { if (n == 1) templo(l, c); else torreCajado(l, c); }
            else if (t == Tropa.VERDE) { if (n == 1) forja(l, c); else pico(l, c); }
            else if (t == Tropa.VIOLETA) { if (n == 1) coracao(l, c); else trono(l, c); }
            else if (n == 1) altar(l, c); else poco(l, c);
            d.numerar(k, c.getY());
            d.marcar(k);
            LanternaMod.LOGGER.info("Lanterna: prova {} {} construída em {}", t.nome, n, c);
        }
    }

    private static void s(ServerLevel l, BlockPos p, BlockState b) { l.setBlock(p, b, 2); }

    /** O Altar do Pavor: um disco negro com borda dourada, seis pilares de osso com velas e o altar de obsidiana chorona. */
    private static void altar(ServerLevel l, BlockPos c) {
        for (int dx = -8; dx <= 8; dx++) for (int dz = -8; dz <= 8; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > 8.4) continue;
            BlockPos b = c.offset(dx, 0, dz);
            for (int y = 1; y <= 8; y++) s(l, b.above(y), Blocks.AIR.defaultBlockState());
            for (int y = -3; y < 0; y++) s(l, b.above(y), Blocks.BLACKSTONE.defaultBlockState());
            s(l, b, r > 7.4 ? Blocks.YELLOW_GLAZED_TERRACOTTA.defaultBlockState() : (r > 6.4 ? Blocks.GILDED_BLACKSTONE.defaultBlockState()
                    : ((dx + dz) % 3 == 0 ? Blocks.YELLOW_STAINED_GLASS.defaultBlockState() : Blocks.BLACK_CONCRETE.defaultBlockState())));
        }
        for (int k = 0; k < 6; k++) {
            double a = k * Math.PI / 3;
            BlockPos b = c.offset((int) Math.round(Math.cos(a) * 5.5), 0, (int) Math.round(Math.sin(a) * 5.5));
            for (int y = 1; y <= 5; y++) s(l, b.above(y), Blocks.BONE_BLOCK.defaultBlockState());
            s(l, b.above(6), Blocks.YELLOW_CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 4)
                    .setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
        }
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) s(l, c.offset(dx, 1, dz), Blocks.CRYING_OBSIDIAN.defaultBlockState());
        s(l, c.above(2), Blocks.SHROOMLIGHT.defaultBlockState());
        s(l, c.above(3), Blocks.YELLOW_STAINED_GLASS.defaultBlockState());
    }

    /** O Poço dos Pesadelos: um buraco redondo de 12 de fundo, paredes de pedra negra com veios de luz e o fundo de sculk. */
    private static void poco(ServerLevel l, BlockPos c) {
        int fundo = 12;
        for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > 7.2) continue;
            BlockPos b = c.offset(dx, 0, dz);
            for (int y = 1; y <= 6; y++) s(l, b.above(y), Blocks.AIR.defaultBlockState());
            if (r <= 4.6) {
                for (int y = -fundo + 1; y <= 0; y++) s(l, b.above(y), Blocks.AIR.defaultBlockState());
                s(l, b.above(-fundo), (dx * 7 + dz * 3) % 4 == 0 ? Blocks.SCULK_CATALYST.defaultBlockState() : Blocks.SCULK.defaultBlockState());
                s(l, b.above(-fundo - 1), Blocks.BLACKSTONE.defaultBlockState());
            } else if (r <= 5.8) {
                for (int y = -fundo; y <= 0; y++)
                    s(l, b.above(y), (y + dx + dz) % 5 == 0 ? Blocks.SHROOMLIGHT.defaultBlockState()
                            : (y % 3 == 0 ? Blocks.GILDED_BLACKSTONE.defaultBlockState() : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState()));
                s(l, b.above(1), Blocks.YELLOW_CONCRETE.defaultBlockState());
            } else s(l, b, Blocks.BLACKSTONE.defaultBlockState());
        }
        // uma escada para quem não voa
        for (int y = -fundo + 1; y <= 0; y++)
            s(l, c.offset(4, y, 0), Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, net.minecraft.core.Direction.WEST));
        s(l, c.above(-fundo + 1), Blocks.SOUL_LANTERN.defaultBlockState());
    }

    /** Chegou ao lugar n da prova? (h2 = distância na horizontal ao quadrado, dy = altura em relação ao chão do lugar) */
    static boolean chegou(Tropa t, int n, double h2, double dy) {
        if (t == Tropa.VERDE) return n == 1 ? h2 < 6 && dy > -0.5 && dy < 4 : h2 < 9 && dy > 18 && dy < 27;
        if (t == Tropa.INDIGO) return n == 1 ? h2 < 6 && dy > -0.5 && dy < 4 : h2 < 6 && dy > 16 && dy < 24;
        if (t == Tropa.VIOLETA) return n == 1 ? h2 < 6 && dy > -0.5 && dy < 5 : h2 < 9 && dy > 13 && dy < 21;
        if (t == Tropa.AZUL) return n == 1 ? h2 < 6 && dy > -0.5 && dy < 4 : h2 < 12 && dy > 17 && dy < 26;
        if (t == Tropa.LARANJA) return n == 1 ? h2 < 9 && dy > -0.5 && dy < 5 : h2 < 9 && dy > 13 && dy < 22;
        if (t == Tropa.VERMELHO) return n == 1 ? h2 < 9 && dy > -0.5 && dy < 6 : h2 < 9 && dy > 15 && dy < 24;
        return n == 1 ? h2 < 16 && dy > 0 && dy < 8 : h2 < 16 && dy < -6;
    }

    /**
     * O Santuário da Esperança (Adara): um círculo de quartzo e prismarinho aberto para o céu, com oito colunas de luz em
     * volta e um farol azul no meio. É preciso pisar no centro, sob a luz.
     */
    private static void santuario(ServerLevel l, BlockPos c) {
        for (int dx = -10; dx <= 10; dx++) for (int dz = -10; dz <= 10; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > 10.4) continue;
            BlockPos b = c.offset(dx, 0, dz);
            for (int y = -2; y < 0; y++) s(l, b.above(y), Blocks.QUARTZ_BLOCK.defaultBlockState());
            for (int y = 1; y <= 10; y++) s(l, b.above(y), Blocks.AIR.defaultBlockState());
            s(l, b, r < 1.5 ? Blocks.BEACON.defaultBlockState() : r < 3.5 ? Blocks.SEA_LANTERN.defaultBlockState()
                    : r > 9.4 ? Blocks.PRISMARINE_BRICKS.defaultBlockState()
                    : ((int) (Math.atan2(dz, dx) * 8 / Math.PI + 16)) % 2 == 0 ? Blocks.SMOOTH_QUARTZ.defaultBlockState() : Blocks.LIGHT_BLUE_GLAZED_TERRACOTTA.defaultBlockState());
        }
        // o farol precisa de uma base para acender
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) s(l, c.offset(dx, -1, dz), Blocks.DIAMOND_BLOCK.defaultBlockState());
        s(l, c.above(1), Blocks.BLUE_STAINED_GLASS.defaultBlockState());
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4;
            BlockPos b = c.offset((int) Math.round(Math.cos(a) * 7.5), 0, (int) Math.round(Math.sin(a) * 7.5));
            for (int y = 1; y <= 6; y++) s(l, b.above(y), y == 6 ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.QUARTZ_PILLAR.defaultBlockState());
            s(l, b.above(7), Blocks.BLUE_CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
        }
    }

    /**
     * O Ninho de Adara: uma árvore de luz de 20 blocos (tronco de prismarinho, folhas de vidro azul) com uma escada que
     * sobe em volta do tronco até o ninho de penas no topo.
     */
    private static void ninhoAdara(ServerLevel l, BlockPos c) {
        int alto = 20;
        for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > 7.4) continue;
            BlockPos b = c.offset(dx, 0, dz);
            for (int y = -2; y <= 0; y++) s(l, b.above(y), Blocks.MOSS_BLOCK.defaultBlockState());
            for (int y = 1; y <= alto + 6; y++) s(l, b.above(y), r <= 1.6 && y <= alto ? Blocks.DARK_PRISMARINE.defaultBlockState() : Blocks.AIR.defaultBlockState());
        }
        // a escada em espiral colada ao tronco
        for (int k = 0; k <= alto * 4; k++) {
            double a = k * Math.PI * 2 / 16;
            int y = 1 + k / 4;
            if (y > alto) break;
            for (double rr = 2; rr <= 3.2; rr += 0.6)
                s(l, c.offset((int) Math.round(Math.cos(a) * rr), y, (int) Math.round(Math.sin(a) * rr)), Blocks.PRISMARINE_BRICK_SLAB.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
        }
        // a copa e o ninho
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > 5.3) continue;
            s(l, c.offset(dx, alto, dz), r < 2.6 ? Blocks.LIGHT_BLUE_WOOL.defaultBlockState() : r < 3.6 ? Blocks.WHITE_WOOL.defaultBlockState() : Blocks.BLUE_STAINED_GLASS.defaultBlockState());
            if (r > 3.6 && r < 4.6) s(l, c.offset(dx, alto + 1, dz), Blocks.LIGHT_BLUE_STAINED_GLASS_PANE.defaultBlockState());
            if (r > 4.4) for (int y = alto + 1; y <= alto + 4; y++) if (((dx * 7 + dz * 3 + y) & 3) == 0) s(l, c.offset(dx, y, dz), Blocks.BLUE_STAINED_GLASS.defaultBlockState());
        }
        s(l, c.offset(0, alto + 1, 2), Blocks.TURTLE_EGG.defaultBlockState());
        s(l, c.offset(1, alto + 1, -1), Blocks.SEA_LANTERN.defaultBlockState());
        s(l, c.offset(-1, alto + 1, 1), Blocks.SEA_LANTERN.defaultBlockState());
    }

    /**
     * A Forja da Vontade (Íon): um círculo de pedra com bigornas e pilares de esmeralda, e o núcleo de luz verde no
     * meio, onde os construtos nascem. É preciso pisar no núcleo.
     */
    private static void forja(ServerLevel l, BlockPos c) {
        for (int dx = -10; dx <= 10; dx++) for (int dz = -10; dz <= 10; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > 10.4) continue;
            BlockPos b = c.offset(dx, 0, dz);
            for (int y = -2; y < 0; y++) s(l, b.above(y), Blocks.STONE_BRICKS.defaultBlockState());
            for (int y = 1; y <= 10; y++) s(l, b.above(y), Blocks.AIR.defaultBlockState());
            s(l, b, r < 1.5 ? Blocks.EMERALD_BLOCK.defaultBlockState() : r < 3.5 ? Blocks.GREEN_STAINED_GLASS.defaultBlockState()
                    : r > 9.4 ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : ((dx * 7 + dz * 3) & 3) == 0 ? Blocks.GREEN_GLAZED_TERRACOTTA.defaultBlockState() : Blocks.POLISHED_ANDESITE.defaultBlockState());
        }
        s(l, c.below(), Blocks.GLOWSTONE.defaultBlockState());
        for (int k = 0; k < 6; k++) {
            double a = k * Math.PI / 3;
            BlockPos b = c.offset((int) Math.round(Math.cos(a) * 7), 0, (int) Math.round(Math.sin(a) * 7));
            s(l, b.above(1), Blocks.ANVIL.defaultBlockState());
            BlockPos p = c.offset((int) Math.round(Math.cos(a + Math.PI / 6) * 8.5), 0, (int) Math.round(Math.sin(a + Math.PI / 6) * 8.5));
            for (int y = 1; y <= 5; y++) s(l, p.above(y), y == 5 ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.EMERALD_BLOCK.defaultBlockState());
        }
    }

    /** O Pico de Íon: uma agulha de pedra verde de 22 blocos com a escada em espiral e o mirante no topo. */
    private static void pico(ServerLevel l, BlockPos c) {
        int alto = 22;
        for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > 6.4) continue;
            BlockPos b = c.offset(dx, 0, dz);
            for (int y = -2; y <= 0; y++) s(l, b.above(y), Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
            for (int y = 1; y <= alto + 6; y++) s(l, b.above(y), r <= 1.6 && y <= alto ? Blocks.DEEPSLATE_EMERALD_ORE.defaultBlockState() : Blocks.AIR.defaultBlockState());
        }
        for (int k = 0; k <= alto * 4; k++) {
            double a = k * Math.PI * 2 / 16;
            int y = 1 + k / 4;
            if (y > alto) break;
            for (double rr = 2.2; rr <= 3.4; rr += 0.6)
                s(l, c.offset((int) Math.round(Math.cos(a) * rr), y, (int) Math.round(Math.sin(a) * rr)), Blocks.MOSSY_STONE_BRICK_SLAB.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
        }
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > 4.3) continue;
            s(l, c.offset(dx, alto, dz), r < 1.5 ? Blocks.EMERALD_BLOCK.defaultBlockState() : Blocks.GREEN_TERRACOTTA.defaultBlockState());
            if (r > 3.4) s(l, c.offset(dx, alto + 1, dz), Blocks.GREEN_STAINED_GLASS_PANE.defaultBlockState());
        }
        s(l, c.offset(2, alto + 1, 2), Blocks.SEA_LANTERN.defaultBlockState());
        s(l, c.offset(-2, alto + 1, -2), Blocks.SEA_LANTERN.defaultBlockState());
    }

    /**
     * O Templo Índigo (Prosélito): um zigurate de três degraus de pedra e vidro anil, com uma porta em cada lado e o
     * altar com o cajado no meio da sala. É preciso entrar e pisar no altar.
     */
    private static void templo(ServerLevel l, BlockPos c) {
        for (int dx = -9; dx <= 9; dx++) for (int dz = -9; dz <= 9; dz++) {
            BlockPos b = c.offset(dx, 0, dz);
            int m = Math.max(Math.abs(dx), Math.abs(dz));
            for (int y = -2; y <= 0; y++) s(l, b.above(y), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
            for (int y = 1; y <= 12; y++) {
                int degrau = y <= 4 ? 9 : y <= 8 ? 7 : 5;           // os três degraus do zigurate
                boolean parede = m == degrau || (y == 4 && m > 7) || (y == 8 && m > 5) || (y == 12 && m <= 5);
                boolean dentro = m < degrau && y < 12;
                boolean porta = y <= 3 && (Math.abs(dx) <= 1 || Math.abs(dz) <= 1) && m == 9;
                BlockState bs;
                if (m > degrau) bs = Blocks.AIR.defaultBlockState();
                else if (porta) bs = Blocks.AIR.defaultBlockState();
                else if (parede) bs = (y % 4 == 2 && (dx + dz) % 3 == 0) ? Blocks.BLUE_STAINED_GLASS.defaultBlockState() : Blocks.DEEPSLATE_TILES.defaultBlockState();
                else bs = dentro && y >= 4 && m > 5 ? Blocks.DEEPSLATE_TILES.defaultBlockState() : Blocks.AIR.defaultBlockState();
                s(l, b.above(y), bs);
            }
            if (m < 9) s(l, b, (dx * dx + dz * dz) % 5 == 0 ? Blocks.LAPIS_BLOCK.defaultBlockState() : Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        }
        // o altar e o cajado
        s(l, c, Blocks.CRYING_OBSIDIAN.defaultBlockState());
        s(l, c.offset(0, 1, -2), Blocks.END_ROD.defaultBlockState());
        s(l, c.offset(0, 2, -2), Blocks.END_ROD.defaultBlockState());
        s(l, c.offset(0, 3, -2), Blocks.AMETHYST_CLUSTER.defaultBlockState());
        for (int[] q : new int[][]{{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) { s(l, c.offset(q[0], 1, q[1]), Blocks.SOUL_LANTERN.defaultBlockState()); }
    }

    /** A Torre do Cajado (Prosélito): um cajado de pedra de 18 blocos, com a ponta curva de cristal, e a escada em volta até o alto. */
    private static void torreCajado(ServerLevel l, BlockPos c) {
        int alto = 18;
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > 5.4) continue;
            BlockPos b = c.offset(dx, 0, dz);
            for (int y = -2; y <= 0; y++) s(l, b.above(y), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            for (int y = 1; y <= alto + 8; y++) s(l, b.above(y), r <= 1.2 && y <= alto ? Blocks.DEEPSLATE_BRICKS.defaultBlockState() : Blocks.AIR.defaultBlockState());
        }
        for (int k = 0; k <= alto * 4; k++) {
            double a = k * Math.PI * 2 / 14;
            int y = 1 + k / 4;
            if (y > alto) break;
            for (double rr = 1.8; rr <= 3.0; rr += 0.6)
                s(l, c.offset((int) Math.round(Math.cos(a) * rr), y, (int) Math.round(Math.sin(a) * rr)), Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
        }
        // a plataforma no alto e a ponta curva do cajado (um gancho de cristal)
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) if (dx * dx + dz * dz <= 10) s(l, c.offset(dx, alto, dz), Blocks.LAPIS_BLOCK.defaultBlockState());
        int[][] gancho = {{0, 1, -2}, {0, 2, -2}, {0, 3, -2}, {0, 4, -2}, {0, 5, -1}, {0, 5, 0}, {0, 5, 1}, {0, 4, 2}, {0, 3, 2}};
        for (int[] g : gancho) s(l, c.offset(g[0], alto + g[1], g[2]), Blocks.AMETHYST_BLOCK.defaultBlockState());
        s(l, c.offset(0, alto + 2, 2), Blocks.SEA_LANTERN.defaultBlockState());
    }

    /**
     * O Coração de Cristal (Predador): uma câmara em forma de coração, de ametista e vidro rosa, com a entrada na ponta
     * de baixo e o cristal do amor no meio. É preciso entrar até o cristal.
     */
    private static void coracao(ServerLevel l, BlockPos c) {
        for (int dx = -10; dx <= 10; dx++) for (int dz = -10; dz <= 10; dz++) {
            // a forma de coração no chão: dois círculos em cima e a ponta para o sul (+z)
            double x = dx / 9.0, z = -dz / 9.0;
            double f = Math.pow(x * x + z * z - 1, 3) - x * x * z * z * z;
            boolean dentro = f <= 0, borda = dentro && (Math.pow((x * 1.15) * (x * 1.15) + (z * 1.15) * (z * 1.15) - 1, 3) - (x * 1.15) * (x * 1.15) * Math.pow(z * 1.15, 3) > 0);
            BlockPos b = c.offset(dx, 0, dz);
            if (!dentro) continue;
            for (int y = -2; y <= 0; y++) s(l, b.above(y), Blocks.PURPUR_BLOCK.defaultBlockState());
            s(l, b, borda ? Blocks.AMETHYST_BLOCK.defaultBlockState() : (dx + dz) % 2 == 0 ? Blocks.PINK_GLAZED_TERRACOTTA.defaultBlockState() : Blocks.MAGENTA_GLAZED_TERRACOTTA.defaultBlockState());
            boolean porta = dz >= 6 && Math.abs(dx) <= 1;
            for (int y = 1; y <= 8; y++) s(l, b.above(y), borda && !(porta && y <= 3) ? (y >= 6 ? Blocks.PINK_STAINED_GLASS.defaultBlockState() : Blocks.AMETHYST_BLOCK.defaultBlockState())
                    : y == 8 ? Blocks.PINK_STAINED_GLASS.defaultBlockState() : Blocks.AIR.defaultBlockState());
        }
        s(l, c, Blocks.BUDDING_AMETHYST.defaultBlockState());
        s(l, c.offset(0, 1, -2), Blocks.AMETHYST_BLOCK.defaultBlockState());
        s(l, c.offset(0, 2, -2), Blocks.AMETHYST_CLUSTER.defaultBlockState());
        for (int[] q : new int[][]{{-4, -3}, {4, -3}, {-2, 3}, {2, 3}}) s(l, c.offset(q[0], 1, q[1]), Blocks.PINK_CANDLE.defaultBlockState()
                .setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3).setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
    }

    /** O Trono de Zamaron (Predador): um trono de ametista no alto de uma coluna de 15 blocos, com escadaria em volta. */
    private static void trono(ServerLevel l, BlockPos c) {
        int alto = 15;
        for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > 6.4) continue;
            BlockPos b = c.offset(dx, 0, dz);
            for (int y = -2; y <= 0; y++) s(l, b.above(y), Blocks.PURPUR_BLOCK.defaultBlockState());
            for (int y = 1; y <= alto + 6; y++) s(l, b.above(y), r <= 2.2 && y <= alto ? Blocks.PURPUR_PILLAR.defaultBlockState() : Blocks.AIR.defaultBlockState());
        }
        for (int k = 0; k <= alto * 4; k++) {
            double a = k * Math.PI * 2 / 18;
            int y = 1 + k / 4;
            if (y > alto) break;
            for (double rr = 2.8; rr <= 4.2; rr += 0.7)
                s(l, c.offset((int) Math.round(Math.cos(a) * rr), y, (int) Math.round(Math.sin(a) * rr)), Blocks.PURPUR_SLAB.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
        }
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) if (dx * dx + dz * dz <= 11) s(l, c.offset(dx, alto, dz), Blocks.AMETHYST_BLOCK.defaultBlockState());
        // o trono: assento, encosto alto e braços
        for (int dx = -1; dx <= 1; dx++) { s(l, c.offset(dx, alto + 1, -2), Blocks.PURPUR_BLOCK.defaultBlockState()); for (int y = 2; y <= 4; y++) s(l, c.offset(dx, alto + y, -2), Blocks.AMETHYST_BLOCK.defaultBlockState()); }
        s(l, c.offset(0, alto + 5, -2), Blocks.AMETHYST_CLUSTER.defaultBlockState());
        s(l, c.offset(-2, alto + 1, -1), Blocks.PURPUR_STAIRS.defaultBlockState());
        s(l, c.offset(2, alto + 1, -1), Blocks.PURPUR_STAIRS.defaultBlockState());
        s(l, c.offset(-3, alto + 1, 2), Blocks.PINK_CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
        s(l, c.offset(3, alto + 1, 2), Blocks.PINK_CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
    }

    /**
     * O Cofre da Cobiça (Ofidiano): uma câmara fechada de pedra laranja com uma única entrada; lá dentro, montes de ouro
     * e o tesouro no meio. É preciso entrar até o centro.
     */
    private static void cofre(ServerLevel l, BlockPos c) {
        for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) {
            BlockPos b = c.offset(dx, 0, dz);
            boolean borda = Math.abs(dx) == 7 || Math.abs(dz) == 7;
            for (int y = -2; y <= 0; y++) s(l, b.above(y), Blocks.SMOOTH_SANDSTONE.defaultBlockState());
            s(l, b, borda ? Blocks.ORANGE_TERRACOTTA.defaultBlockState() : ((dx + dz) % 2 == 0 ? Blocks.GOLD_BLOCK.defaultBlockState() : Blocks.ORANGE_GLAZED_TERRACOTTA.defaultBlockState()));
            for (int y = 1; y <= 6; y++) {
                boolean porta = dz == 7 && Math.abs(dx) <= 1 && y <= 3;
                s(l, b.above(y), borda && !porta ? (y == 6 ? Blocks.CUT_RED_SANDSTONE.defaultBlockState() : Blocks.ORANGE_TERRACOTTA.defaultBlockState())
                        : (y == 6 ? Blocks.ORANGE_STAINED_GLASS.defaultBlockState() : Blocks.AIR.defaultBlockState()));
            }
            for (int y = 7; y <= 9; y++) s(l, b.above(y), Blocks.AIR.defaultBlockState());
        }
        // os montes de ouro pelos cantos e o tesouro no meio
        for (int[] q : new int[][]{{-5, -5}, {5, -5}, {-5, 4}, {5, 4}}) {
            s(l, c.offset(q[0], 1, q[1]), Blocks.GOLD_BLOCK.defaultBlockState());
            s(l, c.offset(q[0], 2, q[1]), Blocks.RAW_GOLD_BLOCK.defaultBlockState());
            s(l, c.offset(q[0] + 1, 1, q[1]), Blocks.RAW_GOLD_BLOCK.defaultBlockState());
            s(l, c.offset(q[0], 3, q[1]), Blocks.LANTERN.defaultBlockState());
        }
        s(l, c.offset(0, 0, 0), Blocks.SHROOMLIGHT.defaultBlockState());
        s(l, c.offset(0, 1, -2), Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING, net.minecraft.core.Direction.SOUTH));
    }

    /** O Ninho da Serpente (Ofidiano): uma torre de 16 blocos enrolada por um corpo de serpente que sobe em espiral até o ninho no topo. */
    private static void ninho(ServerLevel l, BlockPos c) {
        int alto = 16;
        for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > 6.4) continue;
            BlockPos b = c.offset(dx, 0, dz);
            for (int y = -2; y <= 0; y++) s(l, b.above(y), Blocks.RED_SANDSTONE.defaultBlockState());
            for (int y = 1; y <= alto + 5; y++) s(l, b.above(y), r <= 2.2 && y <= alto ? Blocks.CUT_RED_SANDSTONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
        }
        // o corpo da serpente: uma rampa em espiral (dá para subir andando)
        for (int k = 0; k <= alto * 6; k++) {
            double a = k * Math.PI * 2 / 24;
            int y = 1 + k / 6;
            if (y > alto) break;
            for (double rr = 3; rr <= 4.6; rr += 0.8) {
                BlockPos b = c.offset((int) Math.round(Math.cos(a) * rr), y, (int) Math.round(Math.sin(a) * rr));
                s(l, b, (k / 3) % 2 == 0 ? Blocks.ORANGE_TERRACOTTA.defaultBlockState() : Blocks.ORANGE_GLAZED_TERRACOTTA.defaultBlockState());
            }
        }
        // o ninho no topo
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > 3.3) continue;
            s(l, c.offset(dx, alto, dz), r > 2.4 ? Blocks.ORANGE_TERRACOTTA.defaultBlockState() : Blocks.HAY_BLOCK.defaultBlockState());
            if (r > 2.4) s(l, c.offset(dx, alto + 1, dz), Blocks.ORANGE_STAINED_GLASS_PANE.defaultBlockState());
        }
        s(l, c.offset(0, alto + 1, 0), Blocks.SNIFFER_EGG.defaultBlockState());
        s(l, c.offset(1, alto + 1, 1), Blocks.GOLD_BLOCK.defaultBlockState());
    }

    /** A Arena do Sangue (Açougueiro): um anel de muros de tijolo do Nether vermelho, mastros de carmesim com correntes e o centro de magma. */
    private static void arena(ServerLevel l, BlockPos c) {
        for (int dx = -12; dx <= 12; dx++) for (int dz = -12; dz <= 12; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > 12.4) continue;
            BlockPos b = c.offset(dx, 0, dz);
            for (int y = 1; y <= 9; y++) s(l, b.above(y), Blocks.AIR.defaultBlockState());
            for (int y = -3; y < 0; y++) s(l, b.above(y), Blocks.NETHERRACK.defaultBlockState());
            if (r > 10.6) {
                s(l, b, Blocks.RED_NETHER_BRICKS.defaultBlockState());
                int alto = (Math.abs(dx) <= 1 || Math.abs(dz) <= 1) ? 0 : 4;   // quatro portões
                for (int y = 1; y <= alto; y++) s(l, b.above(y), y == alto ? Blocks.RED_NETHER_BRICK_WALL.defaultBlockState() : Blocks.RED_NETHER_BRICKS.defaultBlockState());
            } else if (r < 2.2) s(l, b, Blocks.MAGMA_BLOCK.defaultBlockState());
            else s(l, b, ((dx * 3 + dz * 5) & 7) == 0 ? Blocks.CRIMSON_NYLIUM.defaultBlockState()
                    : (r < 4 ? Blocks.RED_CONCRETE.defaultBlockState() : Blocks.NETHER_BRICKS.defaultBlockState()));
        }
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4 + Math.PI / 8;
            BlockPos b = c.offset((int) Math.round(Math.cos(a) * 8), 0, (int) Math.round(Math.sin(a) * 8));
            for (int y = 1; y <= 7; y++) s(l, b.above(y), Blocks.CRIMSON_STEM.defaultBlockState());
            s(l, b.above(8), Blocks.SHROOMLIGHT.defaultBlockState());
            for (int y = 4; y <= 6; y++) s(l, b.offset(0, y, 1), Blocks.CHAIN.defaultBlockState());
        }
        s(l, c.above(1), Blocks.RED_CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 4)
                .setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
    }

    /** A Fonte da Vingança (Açougueiro): uma torre de 18 blocos, com a bacia de sangue fervendo (magma e vidro vermelho) no alto. */
    private static void fonteVinganca(ServerLevel l, BlockPos c) {
        int alto = 18;
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > 4.4) continue;
            BlockPos b = c.offset(dx, 0, dz);
            for (int y = -2; y <= 0; y++) s(l, b.above(y), Blocks.BLACKSTONE.defaultBlockState());
            for (int y = 1; y <= alto; y++) {
                double ry = (y < 4 ? 4.2 : 2.6) + (y > alto - 3 ? 1.4 : 0);
                if (r <= ry) s(l, b.above(y), r > ry - 1 ? ((y % 4 == 0) ? Blocks.CRIMSON_HYPHAE.defaultBlockState() : Blocks.RED_NETHER_BRICKS.defaultBlockState())
                        : Blocks.NETHER_BRICKS.defaultBlockState());
                else s(l, b.above(y), Blocks.AIR.defaultBlockState());
            }
            for (int y = alto + 1; y <= alto + 6; y++) s(l, b.above(y), Blocks.AIR.defaultBlockState());
            if (r <= 4.0) s(l, b.above(alto + 1), r > 3.0 ? Blocks.RED_NETHER_BRICK_WALL.defaultBlockState()
                    : (r < 1.5 ? Blocks.MAGMA_BLOCK.defaultBlockState() : Blocks.RED_STAINED_GLASS.defaultBlockState()));
        }
        s(l, c.above(alto + 1), Blocks.AIR.defaultBlockState());
        s(l, c.above(alto), Blocks.MAGMA_BLOCK.defaultBlockState());
        // a escada pelo lado de fora, para quem não voa
        for (int y = 1; y <= alto + 1; y++)
            s(l, c.offset(0, y, y < 4 ? 5 : 3), Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, net.minecraft.core.Direction.SOUTH));
        s(l, c.above(alto + 2), Blocks.RED_CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3)
                .setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
    }

    // ===================== a Sombra (o chefe) =====================

    private static void sombra(ServerPlayer p, ServerLevel l, Tropa t) {
        String marca = SOMBRA + ":" + t.nome;
        Vec3 c = EntidadesDimensao.centroFixo(l, t);
        var vivos = l.getEntitiesOfClass(Mob.class, new AABB(c.x - 120, -64, c.z - 120, c.x + 120, 400, c.z + 120), m -> m.isAlive() && m.getTags().contains(marca));
        if (!vivos.isEmpty()) { for (Mob m : vivos) if (m.getTarget() == null) m.setTarget(p); return; }
        Mob m = EntityType.RAVAGER.create(l);
        if (m == null) return;
        Vec3 onde = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(12));
        int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) onde.x, (int) onde.z);
        m.moveTo(onde.x, y, onde.z, p.getYRot() + 180, 0);
        m.finalizeSpawn(l, l.getCurrentDifficultyAt(m.blockPosition()), MobSpawnType.EVENT, null, null);
        m.setPersistenceRequired();
        m.addTag(SOMBRA);
        m.addTag(marca);
        m.setCustomName(Component.translatable("prova.lanterna." + t.nome + ".chefe").withStyle(s -> s.withColor(t.cor).withBold(true)));
        var vida = m.getAttribute(Attributes.MAX_HEALTH);
        if (vida != null) { vida.setBaseValue(600); m.setHealth(600); }
        var dano = m.getAttribute(Attributes.ATTACK_DAMAGE);
        if (dano != null) dano.setBaseValue(16);
        var firme = m.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (firme != null) firme.setBaseValue(1);
        m.setTarget(p);
        l.addFreshEntity(m);
        Corpo.mandar(m, t.ordinal(), 0.36f, 1);
        Efeito.mandar(l, Efeito.ONDA, m.position(), t.cor, 14, 40);
        Efeito.mandar(l, Efeito.ESPINHOS, m.position(), t.cor, 5, 40);
        l.playSound(null, m.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 2f, 0.6f);
        Arautos.fala(p, t.nome, "prova.lanterna." + t.nome + ".chefe_fala");
    }

    /** A cada 2 s: o corpo para quem chegou perto, a barra de chefe e um dos poderes (a cada 6 s). */
    private static void sombras(ServerLevel l) {
        for (var ent : l.getAllEntities()) {
            if (!(ent instanceof Mob m) || !m.isAlive() || !m.getTags().contains(SOMBRA)) continue;
            Tropa t = tropaDa(m);
            if (t == null) continue;
            Corpo.mandar(m, t.ordinal(), 0.36f, 0);
            ServerBossEvent barra = BARRAS.computeIfAbsent(m.getId(), k -> new ServerBossEvent(m.getDisplayName(),
                    t == Tropa.VERDE ? BossEvent.BossBarColor.GREEN : t == Tropa.AMARELO ? BossEvent.BossBarColor.YELLOW : t == Tropa.VERMELHO ? BossEvent.BossBarColor.RED : t == Tropa.LARANJA ? BossEvent.BossBarColor.YELLOW : t == Tropa.AZUL ? BossEvent.BossBarColor.BLUE : t == Tropa.INDIGO ? BossEvent.BossBarColor.BLUE : t == Tropa.VIOLETA ? BossEvent.BossBarColor.PINK : BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10));
            barra.setProgress(m.getHealth() / m.getMaxHealth());
            for (ServerPlayer q : l.players()) {
                if (q.distanceToSqr(m) < 80 * 80) barra.addPlayer(q); else barra.removePlayer(q);
            }
            var alvo = m.getTarget();
            if (alvo == null || !alvo.isAlive() || m.tickCount < 60) continue;
            int vez = (m.tickCount / 40) % 3;
            if (m.tickCount % 120 >= 40) continue;
            Corpo.mandar(m, t.ordinal(), 0.36f, 1);
            m.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, alvo.getEyePosition());
            if (t == Tropa.VERDE) switch (vez) {
                case 0 -> FormaVerdadeira.martelo(m, l, t.cor, 6, 10);
                case 1 -> FormaVerdadeira.muralha(m, l, t.cor, 100);
                default -> { FormaVerdadeira.vontade(m, l, t.cor, 10, 120); FormaVerdadeira.grito(m, l, t.cor, 12, 7); }
            }
            else if (t == Tropa.INDIGO) switch (vez) {
                case 0 -> FormaVerdadeira.salto(m, l, t.cor, 14);
                case 1 -> FormaVerdadeira.compaixao(m, l, t.cor, 12, 60);
                default -> FormaVerdadeira.luzEmprestada(m, l, t.cor);
            }
            else if (t == Tropa.VIOLETA) switch (vez) {
                case 0 -> FormaVerdadeira.cristal(m, l, t.cor, 16, 1, 50);
                case 1 -> FormaVerdadeira.abraco(m, l, t.cor, 10, 60);
                default -> { FormaVerdadeira.grito(m, l, t.cor, 12, 7); m.heal(15); }
            }
            else if (t == Tropa.AZUL) switch (vez) {
                case 0 -> FormaVerdadeira.luz(m, l, t.cor, 12, 5);
                case 1 -> FormaVerdadeira.escudo(m, l, t.cor, 6, 100);
                default -> { FormaVerdadeira.sobrecarga(m, l, t.cor, 14, 160); FormaVerdadeira.grito(m, l, t.cor, 12, 6); }
            }
            else if (t == Tropa.LARANJA) switch (vez) {
                case 0 -> FormaVerdadeira.roubo(m, l, t.cor, 12, 4);
                case 1 -> FormaVerdadeira.constricao(m, l, t.cor, 7, 80);
                default -> { if (m.tickCount % 480 < 120) FormaVerdadeira.exercito(m, l, t.cor, 3, 300); else FormaVerdadeira.roubo(m, l, t.cor, 12, 4); }
            }
            else if (t == Tropa.VERMELHO) switch (vez) {
                case 0 -> FormaVerdadeira.vomito(m, l, t.cor, 12, 3);
                case 1 -> FormaVerdadeira.investida(m, l, t.cor, 12);
                default -> FormaVerdadeira.contagio(m, l, t.cor, 12, 100);
            }
            else switch (vez) {
                case 0 -> FormaVerdadeira.grito(m, l, t.cor, 14, 9);
                case 1 -> FormaVerdadeira.rasgar(m, l, t.cor, 6, 11);
                default -> FormaVerdadeira.prender(m, alvo, l, t.cor, 60, 2.5f, true);
            }
        }
        BARRAS.entrySet().removeIf(en -> {
            var e = l.getEntity(en.getKey());
            if (e == null || !e.isAlive()) { en.getValue().removeAllPlayers(); return true; }
            return false;
        });
    }

    static Tropa tropaDa(Mob m) {
        for (String tag : m.getTags()) if (tag.startsWith(SOMBRA + ":")) return Arautos.tropa(tag.substring(SOMBRA.length() + 1));
        return null;
    }

    /** O golpe da Sombra: o bote e o impacto. */
    @SubscribeEvent
    public static void golpe(LivingHurtEvent e) {
        if (!(e.getSource().getEntity() instanceof Mob m) || !m.getTags().contains(SOMBRA)) return;
        Tropa t = tropaDa(m);
        if (t == null) return;
        Corpo.mandar(m, t.ordinal(), 0.36f, 2);
        if (m.level() instanceof ServerLevel l) Efeito.mandar(l, Efeito.IMPACTO, e.getEntity().position(), t.cor, 3, 14);
    }

    /** A Sombra vencida: as provas acabam, e o Arauto (perto) chega aos 100%. */
    @SubscribeEvent
    public static void morreu(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof Mob m) || !m.getTags().contains(SOMBRA) || !(m.level() instanceof ServerLevel l)) return;
        Tropa t = tropaDa(m);
        ServerBossEvent b = BARRAS.remove(m.getId());
        if (b != null) b.removeAllPlayers();
        if (t == null) return;
        Corpo.mandar(m, -1, 0, 0);
        Efeito.mandar(l, Efeito.ONDA, m.position(), t.cor, 18, 40);
        ArautoDados d = ArautoDados.get(l.getServer());
        for (ServerPlayer p : l.players()) {
            if (p.distanceToSqr(m) > 100 * 100 || !p.getUUID().equals(d.arauto(t.nome)) || d.pleno(t.nome)) continue;
            completar(p, t);
        }
    }

    /** Chegou aos 100%: a missão acaba e a Forma Verdadeira se abre. */
    public static void completar(ServerPlayer p, Tropa t) {
        String e = t.nome;
        FonteDados.chamado(p, "prova_lugar1:" + e, 1);
        FonteDados.chamado(p, "prova_lugar2:" + e, 1);
        FonteDados.chamado(p, "prova_chefe:" + e, 1);
        MissionManager.evaluate(p, MissionManager.data(p));
        Arautos.dados(p).plenar(e);
        com.lanterna.arauto.EscolhaArauto.escolher(p, e, com.lanterna.arauto.EscolhaArauto.tamanho(p));
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 2));
        p.sendSystemMessage(Component.translatable("prova.lanterna.pleno", Arautos.entidade(e)).withStyle(s -> s.withColor(t.cor).withBold(true)));
        p.sendSystemMessage(Component.translatable("prova.lanterna.pleno_dica").withStyle(ChatFormatting.GOLD));
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(Component.translatable("prova.lanterna.pleno_titulo").withStyle(s -> s.withColor(t.cor).withBold(true))));
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(Component.translatable("prova.lanterna.pleno_sub", Arautos.entidade(e))));
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 0.8f);
        FormaVerdadeira.depois(80, () -> Arautos.fala(p, e, "prova.lanterna." + e + ".fim"));
    }

    private Provas() {}
}
