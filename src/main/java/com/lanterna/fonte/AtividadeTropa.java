package com.lanterna.fonte;

import com.lanterna.LanternaMod;
import com.lanterna.baterias.Tropa;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

/**
 * 0.61.1: a atividade própria de cada Tropa, no PALCO: uma plataforma temporária que aparece flutuando acima da arena
 * (a arena e as estátuas ficam intactas) e some no fim. Começa no Altar dos Desafios. Dura até 2 minutos; a nota
 * (bronze, prata, ouro) dá 5, 9 ou 14 de Essência e conta para as tarefas do dia; o melhor de cada um e o recorde da
 * Fonte ficam guardados.
 *
 *   Verde    A Ponte de Kheru       refugiados de luz atravessam uma ponte que racha; o laser segura o pedaço rachado
 *   Amarelo  O Labirinto do Medo    labirinto no escuro, com teto: pegar os cristais do medo fugindo dos pesadelos
 *   Vermelho A Arena de Sangue      ondas de inimigos; a raiva sobe a cada abate (mais força) e esfria se parar
 *   Laranja  O Cofre                pegar ouro (quanto mais carrega, mais lento), depositar no centro, fugir dos guardas
 *   Azul     O Jardim da Esperança  os orbes de luz se apagam; reacender (clique ou laser) e mantê-los acesos
 *   Índigo   A Peregrinação         peregrinos atravessam o palco; protegê-los e curá-los (clique) até a outra ponta
 *   Violeta  Os Cristais do Amor    repetir a sequência dos cristais para libertar casais presos, com inimigos em volta
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AtividadeTropa {
    /** O centro do palco (acima da arena) e o meio-tamanho. */
    public static final BlockPos PALCO = new BlockPos(-26, 121, 0);
    static final int R = 15, DURACAO = 20 * 120;
    static final String TAG = "lanterna_atividade";
    /** bronze, prata, ouro por Tropa. */
    static final Map<String, int[]> NOTAS = Map.of("verde", new int[]{3, 6, 9}, "amarelo", new int[]{3, 5, 8}, "vermelho", new int[]{10, 20, 30},
            "laranja", new int[]{10, 20, 35}, "azul", new int[]{20, 40, 60}, "indigo", new int[]{3, 6, 9}, "violeta", new int[]{2, 4, 6});

    static final class Estado {
        final String tropa;
        final long inicio;
        int pontos, aux, falhas;
        final List<BlockPos> blocos = new ArrayList<>();
        final Map<BlockPos, Integer> marcados = new HashMap<>();   // pedaços rachados, orbes, cristais...
        final List<UUID> seres = new ArrayList<>();
        final List<Integer> seq = new ArrayList<>();
        int passo;
        Estado(String tropa, long inicio) { this.tropa = tropa; this.inicio = inicio; }
    }

    private static final Map<UUID, Estado> ATIVAS = new HashMap<>();

    /** 0.62: desligada por padrão (opção atividades_tropa), até ser ajustada com os testers. */
    public static boolean ligada() { return com.lanterna.LanternaConfig.ATIVIDADES_TROPA.get(); }

    public static boolean ativa(ServerPlayer p) { return ATIVAS.containsKey(p.getUUID()); }
    public static int pontos(ServerPlayer p) { Estado e = ATIVAS.get(p.getUUID()); return e == null ? -1 : e.pontos; }
    public static void encerrar(ServerPlayer p) { Estado e = ATIVAS.get(p.getUUID()); if (e != null) terminar(p, e, true); }

    // ===================== começo e fim =====================

    public static void comecar(ServerPlayer p, String tropa) {
        if (!ligada() || !tropa.equals(Fonte.fonteDe(p.level()))) return;
        if (!ATIVAS.isEmpty()) { p.displayClientMessage(Component.translatable("atividade.lanterna.ocupado"), true); return; }
        ServerLevel l = p.serverLevel();
        Estado e = new Estado(tropa, l.getGameTime());
        ATIVAS.put(p.getUUID(), e);
        palco(l, e);
        switch (tropa) {
            case "verde" -> ponte(l, e);
            case "amarelo" -> labirinto(l, e, p);
            case "laranja" -> cofre(l, e);
            case "azul" -> jardim(l, e);
            case "violeta" -> cristais(l, e);
            default -> {}
        }
        if (tropa.equals("verde")) p.teleportTo(l, PALCO.getX() - R + 1.5, PALCO.getY() + 1, PALCO.getZ() + 0.5, -90, 10);
        else p.teleportTo(l, PALCO.getX() + 0.5, PALCO.getY() + 1, PALCO.getZ() + R - 2.5, 180, 0);
        l.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.2f, 0.8f);
        p.sendSystemMessage(Component.translatable("atividade.lanterna." + tropa + ".titulo").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        p.sendSystemMessage(Component.translatable("atividade.lanterna." + tropa + ".como").withStyle(ChatFormatting.YELLOW));
    }

    static void terminar(ServerPlayer p, Estado e, boolean desistiu) {
        ATIVAS.remove(p.getUUID());
        ServerLevel l = p.serverLevel();
        // limpa o palco e os seres
        for (UUID id : e.seres) { Entity x = l.getEntity(id); if (x != null) x.discard(); }
        for (BlockPos b : e.blocos) l.setBlock(b, Blocks.AIR.defaultBlockState(), 2);
        p.removeEffect(MobEffects.DARKNESS);
        p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        p.removeEffect(MobEffects.DAMAGE_BOOST);
        if (Fonte.fonteDe(l) != null) p.teleportTo(l, Desafios.SALAO.getX() + 0.5, Desafios.SALAO.getY() + 1, Desafios.SALAO.getZ() + 5.5, 180, 0);
        int[] n = NOTAS.get(e.tropa);
        String nota = e.pontos >= n[2] ? "ouro" : e.pontos >= n[1] ? "prata" : e.pontos >= n[0] ? "bronze" : null;
        int ganho = nota == null ? 1 : nota.equals("ouro") ? 14 : nota.equals("prata") ? 9 : 5;
        FonteDados.essencia(p, FonteDados.essencia(p) + ganho);
        if (nota != null) Tarefas.contar(p, "atividade", 1);
        String k = "lanterna_ativ_" + e.tropa;
        if (e.pontos > p.getPersistentData().getInt(k)) p.getPersistentData().putInt(k, e.pontos);
        var r = AtividadesFonte.Recordes.get(p.server);
        if (e.pontos > r.t.getInt(e.tropa + ":ativ")) { r.t.putInt(e.tropa + ":ativ", e.pontos); r.t.putString(e.tropa + ":ativ_quem", p.getGameProfile().getName()); r.setDirty(); }
        l.playSound(null, p.blockPosition(), nota == null ? SoundEvents.NOTE_BLOCK_BASS.value() : SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1f);
        p.sendSystemMessage(Component.translatable("atividade.lanterna.fim", e.pontos,
                nota == null ? Component.translatable("atividade.lanterna.sem_nota") : Component.translatable("atividade.lanterna.medalha." + nota), ganho, FonteDados.essencia(p)).withStyle(ChatFormatting.GOLD));
        LanternaMod.LOGGER.info("Lanterna: {} terminou a atividade de {} com {} pontos", p.getGameProfile().getName(), e.tropa, e.pontos);
    }

    public static int melhor(ServerPlayer p, String tropa) { return p.getPersistentData().getInt("lanterna_ativ_" + tropa); }

    // ===================== o palco =====================

    static void por(ServerLevel l, Estado e, BlockPos b, BlockState s) {
        if (!l.getBlockState(b).isAir() && !e.blocos.contains(b)) return;   // nunca troca o que já existia
        l.setBlock(b, s, 2);
        if (!e.blocos.contains(b)) e.blocos.add(b);
    }

    static Block piso(String tropa) {
        return switch (tropa) {
            case "verde" -> Blocks.QUARTZ_BLOCK; case "amarelo" -> Blocks.POLISHED_DEEPSLATE; case "vermelho" -> Blocks.RED_NETHER_BRICKS;
            case "laranja" -> Blocks.ORANGE_TERRACOTTA; case "azul" -> Blocks.QUARTZ_BRICKS; case "indigo" -> Blocks.SMOOTH_SANDSTONE; default -> Blocks.AMETHYST_BLOCK;
        };
    }

    static void palco(ServerLevel l, Estado e) {
        if (e.tropa.equals("verde")) return;   // a ponte é o próprio palco
        Block p = piso(e.tropa);
        for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
            boolean borda = Math.abs(dx) == R || Math.abs(dz) == R;
            por(l, e, PALCO.offset(dx, 0, dz), (borda ? Blocks.BLACK_CONCRETE : p).defaultBlockState());
            if (borda) por(l, e, PALCO.offset(dx, 1, dz), Blocks.BARRIER.defaultBlockState());
            if (borda) por(l, e, PALCO.offset(dx, 2, dz), Blocks.BARRIER.defaultBlockState());
        }
    }

    static <T extends Mob> T ser(ServerLevel l, Estado e, EntityType<T> tipo, Vec3 onde, String nome) {
        T m = tipo.create(l);
        if (m == null) return null;
        m.moveTo(onde.x, onde.y, onde.z, 0, 0);
        m.addTag(TAG);
        m.setPersistenceRequired();
        if (nome != null) { m.setCustomName(Component.translatable(nome)); m.setCustomNameVisible(true); }
        l.addFreshEntity(m);
        e.seres.add(m.getUUID());
        return m;
    }

    static Vec3 aoAcaso(ServerLevel l, int r) {
        var rd = l.getRandom();
        return new Vec3(PALCO.getX() + 0.5 + rd.nextInt(2 * r + 1) - r, PALCO.getY() + 1, PALCO.getZ() + 0.5 + rd.nextInt(2 * r + 1) - r);
    }

    // ===================== o tick =====================

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END || ATIVAS.isEmpty()) return;
        for (UUID id : new ArrayList<>(ATIVAS.keySet())) {
            Estado e = ATIVAS.get(id);
            ServerPlayer p = ev.getServer().getPlayerList().getPlayer(id);
            if (p == null) { ATIVAS.remove(id); continue; }
            ServerLevel l = p.serverLevel();
            int t = (int) (l.getGameTime() - e.inicio);
            boolean fora = !e.tropa.equals(Fonte.fonteDe(l)) || p.position().distanceTo(Vec3.atCenterOf(PALCO)) > 40;
            if (fora || t > DURACAO || p.isDeadOrDying() || e.falhas >= 99) { terminar(p, e, fora); continue; }
            switch (e.tropa) {
                case "verde" -> tickPonte(l, e, p, t);
                case "amarelo" -> tickLabirinto(l, e, p, t);
                case "vermelho" -> tickSangue(l, e, p, t);
                case "laranja" -> tickCofre(l, e, p, t);
                case "azul" -> tickJardim(l, e, p, t);
                case "indigo" -> tickPeregrinos(l, e, p, t);
                default -> tickCristais(l, e, p, t);
            }
            if (t % 10 == 0) p.displayClientMessage(Component.translatable("atividade.lanterna.hud", e.pontos, (DURACAO - t) / 20).withStyle(ChatFormatting.GOLD), true);
        }
    }

    // ===================== Verde: a Ponte de Kheru =====================

    static final int PONTE_Y = PALCO.getY();

    static void ponte(ServerLevel l, Estado e) {
        for (int x = -R; x <= R; x++) for (int w = -1; w <= 1; w++)
            por(l, e, PALCO.offset(x, 0, w), Blocks.LIME_STAINED_GLASS.defaultBlockState());
        for (int x = -R; x <= R; x++) for (int w : new int[]{-2, 2}) por(l, e, PALCO.offset(x, 1, w), Blocks.GLASS_PANE.defaultBlockState());
        for (int w = -1; w <= 1; w++) { por(l, e, PALCO.offset(-R - 1, 0, w), Blocks.QUARTZ_BLOCK.defaultBlockState()); por(l, e, PALCO.offset(R + 1, 0, w), Blocks.QUARTZ_BLOCK.defaultBlockState()); }
    }

    static void tickPonte(ServerLevel l, Estado e, ServerPlayer p, int t) {
        var r = l.getRandom();
        // um pedaço racha a cada 1,5 s (e cai 3 s depois, se o laser não o segurar)
        if (t % 30 == 0) {
            int x = r.nextInt(2 * R - 3) - R + 2;
            BlockPos b = PALCO.offset(x, 0, 0);
            if (l.getBlockState(b).is(Blocks.LIME_STAINED_GLASS)) {
                e.marcados.put(b, t);
                for (int w = -1; w <= 1; w++) l.setBlock(b.offset(0, 0, w), Blocks.ORANGE_STAINED_GLASS.defaultBlockState(), 2);
                l.playSound(null, b, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.6f, 0.5f);
            }
        }
        for (var it = e.marcados.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            if (t - en.getValue() > 60) {
                for (int w = -1; w <= 1; w++) l.setBlock(en.getKey().offset(0, 0, w), Blocks.AIR.defaultBlockState(), 2);
                l.sendParticles(ParticleTypes.CLOUD, en.getKey().getX() + 0.5, en.getKey().getY(), en.getKey().getZ() + 0.5, 8, 0.5, 0.1, 0.5, 0.02);
                it.remove();
            }
        }
        // os refugiados: um a cada 5 s, andando pela ponte de uma ponta à outra
        if (t % 100 == 20) {
            Villager v = ser(l, e, EntityType.VILLAGER, Vec3.atBottomCenterOf(PALCO.offset(-R - 1, 1, 0)), "atividade.lanterna.refugiado");
            if (v != null) { v.setNoAi(true); v.addEffect(new MobEffectInstance(MobEffects.GLOWING, DURACAO, 0, false, false)); }
        }
        for (UUID id : new ArrayList<>(e.seres)) {
            if (!(l.getEntity(id) instanceof Villager v)) continue;
            BlockPos chao = BlockPos.containing(v.getX(), PONTE_Y, v.getZ());
            if (l.getBlockState(chao).isAir() && v.getX() > PALCO.getX() - R - 0.5) {
                l.sendParticles(ParticleTypes.POOF, v.getX(), v.getY() + 0.5, v.getZ(), 15, 0.3, 0.5, 0.3, 0.02);
                v.discard(); e.seres.remove(id); e.falhas++;
                p.displayClientMessage(Component.translatable("atividade.lanterna.verde.caiu"), true);
                continue;
            }
            v.moveTo(v.getX() + 0.07, v.getY(), v.getZ(), -90, 0);
            if (v.getX() > PALCO.getX() + R + 0.5) {
                v.discard(); e.seres.remove(id); e.pontos++;
                l.playSound(null, p.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1f, 1f);
            }
        }
    }

    /** O laser (ConstructEntity.beamHit): segura os pedaços rachados da ponte e reacende os orbes do jardim. */
    public static void laser(ServerPlayer p, Vec3 de, Vec3 ate) {
        Estado e = ATIVAS.get(p.getUUID());
        if (e == null) return;
        ServerLevel l = p.serverLevel();
        Vec3 dir = ate.subtract(de);
        double len = dir.length();
        dir = dir.scale(1 / Math.max(0.01, len));
        for (var b : new ArrayList<>(e.marcados.keySet())) {
            Vec3 c = Vec3.atCenterOf(b);
            double tt = c.subtract(de).dot(dir);
            if (tt < 0 || tt > len + 1.5 || c.distanceTo(de.add(dir.scale(tt))) > 1.6) continue;
            if (e.tropa.equals("verde")) {
                e.marcados.remove(b);
                for (int w = -1; w <= 1; w++) l.setBlock(b.offset(0, 0, w), Blocks.LIME_STAINED_GLASS.defaultBlockState(), 2);
                l.playSound(null, b, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1f, 1.4f);
            } else if (e.tropa.equals("azul")) acender(l, e, b);
        }
    }

    // ===================== Amarelo: o Labirinto do Medo =====================

    static void labirinto(ServerLevel l, Estado e, ServerPlayer p) {
        int n = 7;   // células (2*n+1 = 15 blocos de lado, com paredes)
        boolean[][] aberto = new boolean[2 * n + 1][2 * n + 1];
        var r = new Random(l.getGameTime());
        Deque<int[]> pilha = new ArrayDeque<>();
        pilha.push(new int[]{0, 0});
        aberto[1][1] = true;
        boolean[][] visto = new boolean[n][n];
        visto[0][0] = true;
        while (!pilha.isEmpty()) {
            int[] c = pilha.peek();
            List<int[]> viz = new ArrayList<>();
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = c[0] + d[0], z = c[1] + d[1];
                if (x >= 0 && z >= 0 && x < n && z < n && !visto[x][z]) viz.add(new int[]{x, z});
            }
            if (viz.isEmpty()) { pilha.pop(); continue; }
            int[] v = viz.get(r.nextInt(viz.size()));
            visto[v[0]][v[1]] = true;
            aberto[2 * v[0] + 1][2 * v[1] + 1] = true;
            aberto[c[0] + v[0] + 1][c[1] + v[1] + 1] = true;
            pilha.push(v);
        }
        // cada célula do labirinto vale 2 blocos (corredores largos), centrado no palco
        int lado = 2 * n + 1, o = lado - 1;
        for (int i = 0; i < lado; i++) for (int j = 0; j < lado; j++) {
            if (aberto[i][j]) continue;
            for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) {
                BlockPos q = PALCO.offset(i * 2 - o + a, 0, j * 2 - o + b);
                for (int y = 1; y <= 4; y++) por(l, e, q.above(y), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
            }
        }
        for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) por(l, e, PALCO.offset(dx, 5, dz), Blocks.TINTED_GLASS.defaultBlockState());
        // os cristais do medo nos cantos e nos becos
        for (int k = 0; k < 10; k++) {
            int i = 1 + 2 * r.nextInt(n), j = 1 + 2 * r.nextInt(n);
            BlockPos q = PALCO.offset(i * 2 - o, 1, j * 2 - o);
            if (e.marcados.containsKey(q)) continue;
            e.marcados.put(q, 0);
            por(l, e, q, Blocks.OCHRE_FROGLIGHT.defaultBlockState());
        }
        p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, DURACAO + 40, 0, false, false));
    }

    static void tickLabirinto(ServerLevel l, Estado e, ServerPlayer p, int t) {
        for (var b : new ArrayList<>(e.marcados.keySet()))
            if (p.blockPosition().distManhattan(b) <= 1) {
                e.marcados.remove(b);
                l.setBlock(b, Blocks.AIR.defaultBlockState(), 2);
                e.pontos++;
                l.playSound(null, b, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 1f, 0.6f);
            }
        // os pesadelos atravessam as paredes e caçam
        if (t % 200 == 40 && e.seres.size() < 4) {
            var v = ser(l, e, EntityType.VEX, Vec3.atCenterOf(PALCO.offset(0, 3, 0)), "atividade.lanterna.pesadelo");
            if (v != null) { v.setTarget(p); v.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY); }
        }
        if (e.marcados.isEmpty()) e.pontos += 0;   // pegou todos: o tempo que sobra não dá mais nada
    }

    // ===================== Vermelho: a Arena de Sangue =====================

    static void tickSangue(ServerLevel l, Estado e, ServerPlayer p, int t) {
        int onda = t / 400 + 1;
        if (t % 60 == 10 && e.seres.size() < 6 + onda * 2) {
            EntityType<? extends Mob> tipo = onda >= 4 ? EntityType.WITHER_SKELETON : onda == 3 ? EntityType.HUSK : onda == 2 ? EntityType.SKELETON : EntityType.ZOMBIE;
            Mob m = ser(l, e, tipo, aoAcaso(l, R - 2), null);
            if (m != null) m.setTarget(p);
        }
        // a raiva esfria 6 s depois do último abate
        if (e.aux > 0 && l.getGameTime() - e.passo > 120) { e.aux = 0; p.removeEffect(MobEffects.DAMAGE_BOOST); }
        e.seres.removeIf(id -> l.getEntity(id) == null);
    }

    @SubscribeEvent
    public static void morte(LivingDeathEvent ev) {
        Entity morto = ev.getEntity();
        if (!morto.getTags().contains(TAG) || !(ev.getSource().getEntity() instanceof ServerPlayer p)) return;
        Estado e = ATIVAS.get(p.getUUID());
        if (e == null) return;
        e.seres.remove(morto.getUUID());
        if (e.tropa.equals("vermelho")) {
            e.pontos++;
            e.aux = Math.min(9, e.aux + 1);
            e.passo = (int) p.serverLevel().getGameTime();
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 140, Math.min(2, e.aux / 3), false, true));
            p.displayClientMessage(Component.translatable("atividade.lanterna.vermelho.raiva", e.aux).withStyle(ChatFormatting.RED), true);
        }
    }

    // ===================== Laranja: o Cofre =====================

    static void cofre(ServerLevel l, Estado e) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) por(l, e, PALCO.offset(dx, 0, dz), Blocks.GOLD_BLOCK.defaultBlockState());
        for (int k = 0; k < 3; k++) {
            var g = ser(l, e, EntityType.ZOMBIE, aoAcaso(l, R - 3), "atividade.lanterna.guarda");
            if (g != null) {
                g.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
                g.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.GOLDEN_CHESTPLATE));
            }
        }
    }

    static void tickCofre(ServerLevel l, Estado e, ServerPlayer p, int t) {
        var r = l.getRandom();
        if (t % 40 == 5 && e.marcados.size() < 10) {
            BlockPos q = BlockPos.containing(aoAcaso(l, R - 2));
            if (q.distManhattan(PALCO.above()) > 3 && l.getBlockState(q).isAir()) { por(l, e, q, Blocks.RAW_GOLD_BLOCK.defaultBlockState()); e.marcados.put(q, 0); }
        }
        for (var b : new ArrayList<>(e.marcados.keySet()))
            if (p.blockPosition().distManhattan(b) <= 1) {
                e.marcados.remove(b);
                l.setBlock(b, Blocks.AIR.defaultBlockState(), 2);
                e.aux++;
                l.playSound(null, b, SoundEvents.ARMOR_EQUIP_GOLD, SoundSource.PLAYERS, 1f, 1.2f);
            }
        // quanto mais carrega, mais lento
        if (e.aux > 0) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, Math.min(4, e.aux / 3), false, false));
        // depositar no centro
        if (e.aux > 0 && p.blockPosition().distManhattan(PALCO.above()) <= 2) {
            e.pontos += e.aux;
            l.playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1f, 1.4f);
            p.displayClientMessage(Component.translatable("atividade.lanterna.laranja.deposito", e.aux, e.pontos).withStyle(ChatFormatting.GOLD), true);
            e.aux = 0;
        }
        for (UUID id : e.seres) if (l.getEntity(id) instanceof Mob g && g.getTarget() == null) g.setTarget(p);
    }

    @SubscribeEvent
    public static void ferido(LivingHurtEvent ev) {
        if (!(ev.getEntity() instanceof ServerPlayer p) || ev.getSource().getEntity() == null || !ev.getSource().getEntity().getTags().contains(TAG)) return;
        Estado e = ATIVAS.get(p.getUUID());
        if (e != null && e.tropa.equals("laranja") && e.aux > 0) {
            int perde = (e.aux + 1) / 2;
            e.aux -= perde;
            p.displayClientMessage(Component.translatable("atividade.lanterna.laranja.perdeu", perde).withStyle(ChatFormatting.RED), true);
        }
    }

    // ===================== Azul: o Jardim da Esperança =====================

    static void jardim(ServerLevel l, Estado e) {
        for (int k = 0; k < 12; k++) {
            double a = k * Math.PI * 2 / 12;
            BlockPos q = PALCO.offset((int) Math.round(Math.cos(a) * 10), 1, (int) Math.round(Math.sin(a) * 10));
            por(l, e, q, Blocks.SEA_LANTERN.defaultBlockState());
            por(l, e, q.below(), Blocks.MOSS_BLOCK.defaultBlockState());
            e.marcados.put(q, 1);
        }
    }

    static void acender(ServerLevel l, Estado e, BlockPos b) {
        if (e.marcados.getOrDefault(b, 1) == 1) return;
        e.marcados.put(b, 1);
        e.pontos++;
        l.setBlock(b, Blocks.SEA_LANTERN.defaultBlockState(), 2);
        l.playSound(null, b, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1f, 1.6f);
        l.sendParticles(ParticleTypes.END_ROD, b.getX() + 0.5, b.getY() + 1, b.getZ() + 0.5, 10, 0.3, 0.3, 0.3, 0.05);
    }

    static void tickJardim(ServerLevel l, Estado e, ServerPlayer p, int t) {
        var r = l.getRandom();
        // a escuridão apaga um orbe a cada 1,5 s (e cada vez mais rápido)
        if (t % Math.max(14, 30 - t / 200) == 0) {
            List<BlockPos> acesos = new ArrayList<>();
            for (var en : e.marcados.entrySet()) if (en.getValue() == 1) acesos.add(en.getKey());
            if (!acesos.isEmpty()) {
                BlockPos b = acesos.get(r.nextInt(acesos.size()));
                e.marcados.put(b, 0);
                l.setBlock(b, Blocks.BLACK_STAINED_GLASS.defaultBlockState(), 2);
                l.playSound(null, b, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.6f, 1.2f);
            }
        }
        // se todos se apagarem, a esperança acabou
        if (t > 40 && !e.marcados.containsValue(1)) e.falhas = 99;
    }

    // ===================== Índigo: a Peregrinação =====================

    static void tickPeregrinos(ServerLevel l, Estado e, ServerPlayer p, int t) {
        var r = l.getRandom();
        if (t % 120 == 20) {
            Villager v = ser(l, e, EntityType.VILLAGER, Vec3.atBottomCenterOf(PALCO.offset(-R + 1, 1, r.nextInt(9) - 4)), "atividade.lanterna.peregrino");
            if (v != null) { v.setNoAi(true); v.addEffect(new MobEffectInstance(MobEffects.GLOWING, DURACAO, 0, false, false)); }
        }
        if (t % 80 == 50) {
            Mob m = ser(l, e, EntityType.ZOMBIE, Vec3.atBottomCenterOf(PALCO.offset(r.nextInt(2 * R - 3) - R + 2, 1, r.nextBoolean() ? R - 2 : -R + 2)), null);
            if (m != null) {
                // os inimigos vão atrás dos peregrinos
                for (UUID id : e.seres) if (l.getEntity(id) instanceof Villager v) { m.setTarget(v); break; }
            }
        }
        for (UUID id : new ArrayList<>(e.seres)) {
            if (!(l.getEntity(id) instanceof Villager v)) continue;
            v.moveTo(v.getX() + 0.045, v.getY(), v.getZ(), -90, 0);
            if (v.getX() > PALCO.getX() + R - 1) {
                v.discard(); e.seres.remove(id); e.pontos++;
                l.playSound(null, p.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1f, 1f);
                p.displayClientMessage(Component.translatable("atividade.lanterna.indigo.chegou", e.pontos).withStyle(ChatFormatting.LIGHT_PURPLE), true);
            }
        }
        e.seres.removeIf(id -> l.getEntity(id) == null);
    }

    // ===================== Violeta: os Cristais do Amor =====================

    static final BlockPos[] CRISTAIS = {PALCO.offset(-3, 1, -3), PALCO.offset(3, 1, -3), PALCO.offset(3, 1, 3), PALCO.offset(-3, 1, 3)};

    static void cristais(ServerLevel l, Estado e) {
        for (BlockPos c : CRISTAIS) por(l, e, c, Blocks.AMETHYST_BLOCK.defaultBlockState());
        // o casal preso no meio
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int y = 1; y <= 2; y++)
            if (dx != 0 || dz != 0) por(l, e, PALCO.offset(dx, y, dz), Blocks.PURPLE_STAINED_GLASS.defaultBlockState());
        for (int k = 0; k < 2; k++) {
            Villager v = ser(l, e, EntityType.VILLAGER, Vec3.atBottomCenterOf(PALCO.above()).add(k * 0.6 - 0.3, 0, 0), null);
            if (v != null) { v.setNoAi(true); v.setInvulnerable(true); }
        }
        novaSequencia(l, e);
    }

    static void novaSequencia(ServerLevel l, Estado e) {
        e.seq.clear();
        e.passo = 0;
        var r = l.getRandom();
        for (int i = 0; i < 3 + e.pontos; i++) e.seq.add(r.nextInt(4));
        e.aux = -(int) l.getGameTime();   // começa a mostrar agora
    }

    static void tickCristais(ServerLevel l, Estado e, ServerPlayer p, int t) {
        // mostra a sequência: um cristal acende de cada vez (0,6 s cada)
        if (e.aux < 0) {
            int k = (int) (l.getGameTime() + e.aux) / 12;
            if ((l.getGameTime() + e.aux) % 12 == 0) {
                if (k < e.seq.size()) {
                    BlockPos c = CRISTAIS[e.seq.get(k)];
                    l.sendParticles(ParticleTypes.HEART, c.getX() + 0.5, c.getY() + 1.2, c.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0);
                    l.sendParticles(ParticleTypes.END_ROD, c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 0.5, 20, 0.4, 0.4, 0.4, 0.05);
                    l.playSound(null, c, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.2f, 0.7f + e.seq.get(k) * 0.25f);
                } else e.aux = 1;   // agora é a vez do jogador
            }
        }
        if (t % 140 == 70 && e.seres.size() < 6) {
            Mob m = ser(l, e, EntityType.ZOMBIE, aoAcaso(l, R - 2), null);
            if (m != null) m.setTarget(p);
        }
        e.seres.removeIf(id -> l.getEntity(id) == null);
    }

    @SubscribeEvent
    public static void clique(PlayerInteractEvent.RightClickBlock ev) {
        if (!(ev.getEntity() instanceof ServerPlayer p)) return;
        Estado e = ATIVAS.get(p.getUUID());
        if (e == null) return;
        ServerLevel l = p.serverLevel();
        BlockPos b = ev.getPos();
        if (e.tropa.equals("azul") && e.marcados.containsKey(b)) { acender(l, e, b); ev.setCanceled(true); ev.setCancellationResult(InteractionResult.SUCCESS); return; }
        if (!e.tropa.equals("violeta") || e.aux != 1) return;
        for (int i = 0; i < 4; i++) if (CRISTAIS[i].equals(b)) {
            ev.setCanceled(true);
            ev.setCancellationResult(InteractionResult.SUCCESS);
            if (e.seq.get(e.passo) == i) {
                l.playSound(null, b, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.2f, 0.7f + i * 0.25f);
                e.passo++;
                if (e.passo >= e.seq.size()) {
                    e.pontos++;
                    l.sendParticles(ParticleTypes.HEART, PALCO.getX() + 0.5, PALCO.getY() + 2, PALCO.getZ() + 0.5, 25, 0.8, 0.8, 0.8, 0);
                    l.playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1f, 1.2f);
                    p.displayClientMessage(Component.translatable("atividade.lanterna.violeta.livre", e.pontos).withStyle(ChatFormatting.LIGHT_PURPLE), true);
                    novaSequencia(l, e);
                }
            } else {
                l.playSound(null, b, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 1f, 0.6f);
                p.displayClientMessage(Component.translatable("atividade.lanterna.violeta.errou").withStyle(ChatFormatting.RED), true);
                Mob m = ser(l, e, EntityType.ZOMBIE, aoAcaso(l, R - 2), null);
                if (m != null) m.setTarget(p);
                novaSequencia(l, e);
            }
            return;
        }
    }

    /** Índigo: clique direito num peregrino o cura. */
    @SubscribeEvent
    public static void curar(PlayerInteractEvent.EntityInteract ev) {
        if (!(ev.getEntity() instanceof ServerPlayer p) || !ev.getTarget().getTags().contains(TAG) || !(ev.getTarget() instanceof Villager v)) return;
        Estado e = ATIVAS.get(p.getUUID());
        if (e == null) return;
        ev.setCanceled(true);
        ev.setCancellationResult(InteractionResult.SUCCESS);
        if (e.tropa.equals("indigo")) {
            v.heal(6);
            p.serverLevel().sendParticles(ParticleTypes.HEART, v.getX(), v.getY() + 2, v.getZ(), 4, 0.3, 0.3, 0.3, 0);
        }
    }

    private AtividadeTropa() {}
}
