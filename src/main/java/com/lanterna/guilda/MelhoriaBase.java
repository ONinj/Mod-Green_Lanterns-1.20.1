package com.lanterna.guilda;

import com.lanterna.LanternaMod;
import com.lanterna.baterias.Tropa;
import com.lanterna.cidade.CidadeNpcs;
import com.lanterna.cidade.Kit;
import com.lanterna.cidade.Mundo;
import com.lanterna.cidade.Obra;
import com.lanterna.corps.BuiltinCorps;
import com.lanterna.especies.LanternaEntity;
import com.lanterna.essencia.Essencias;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 2.13.0: os 5 níveis da base da guilda.
 * <ul>
 *   <li>Subir: tropas de defesa e de ataque no máximo + blocos de essência da Tropa da guilda; clique direito na bandeira
 *   mostra a prévia e o que falta, e um segundo clique em 10 s confirma.</li>
 *   <li>Proteção: antes de construir, a faixa nova é conferida bloco a bloco. Qualquer bloco com conteúdo (baú, máquina,
 *   cabo...) ou que não seja terreno natural é do jogador: a melhoria não acontece e o que atrapalha aparece em vermelho.
 *   O miolo da base antiga nunca é tocado (só a muralha velha sai, e só onde ainda é a muralha que o mod pôs).</li>
 *   <li>Guardas (2/4/6/8) que caçam monstros e não passam de 20 blocos além da muralha; Minerador, General e guardas
 *   voltam para a base se saírem dela.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID)
public final class MelhoriaBase {
    public static final String FUNCAO_GUARDA = "base_guarda";
    public static final int MAX = 5;
    private static final int ALTURA = 30;

    /** Custo para subir DO nível atual: [nível da essência (0-5), quantidade]. */
    public static int[] custo(int atual) {
        return switch (atual) {
            case 1 -> new int[]{3, 2};   // 2 Núcleos
            case 2 -> new int[]{4, 2};   // 2 Corações
            case 3 -> new int[]{5, 1};   // 1 bloco maciço
            case 4 -> new int[]{5, 3};   // 3 blocos maciços
            default -> null;
        };
    }

    public static int guardas(int nivel) { return 2 * (Math.max(1, nivel) - 1); }

    // ============================== clique na bandeira ==============================

    private record Previa(String planeta, ResourceKey<Level> mundo, long ate, List<BlockPos> conflitos, int raio, boolean pronto) {}
    private static final Map<UUID, Previa> PREVIAS = new HashMap<>();

    public static void clique(ServerPlayer p, BlockPos pos) {
        Guildas gs = Guildas.get(p.server);
        Conquista c = null;
        for (Conquista x : gs.conquistas.values()) if (x.bandeira.equals(pos) && x.mundo.equals(p.level().dimension())) c = x;
        if (c == null || c.daTropa) return;
        if (!Guildas.membro(c.guilda, p)) {
            p.displayClientMessage(Component.translatable("base.lanterna.nao_membro").withStyle(ChatFormatting.RED), true);
            return;
        }
        Guilda g = gs.guildas.get(c.guilda);
        if (g == null) return;
        if (c.nivelBase >= MAX) {
            p.sendSystemMessage(Component.translatable("base.lanterna.maximo", MAX).withStyle(ChatFormatting.GOLD));
            return;
        }
        long agora = p.serverLevel().getGameTime();
        Previa ant = PREVIAS.get(p.getUUID());
        boolean confirmar = ant != null && ant.pronto && ant.planeta.equals(c.planeta) && agora < ant.ate;

        int prox = c.nivelBase + 1;
        int maxA = gs.maxAtaque(g);
        boolean def = c.defesa >= c.maxDefesa(), ata = g.ataque >= maxA;
        int[] cu = custo(c.nivelBase);
        Tropa t = tropa(g);
        int tem = t == null ? 0 : contar(p, cu[0], t);
        boolean itens = t != null && tem >= cu[1];
        List<BlockPos> conf = conflitos(p.serverLevel(), c, prox);
        boolean livre = conf.isEmpty();
        boolean pronto = def && ata && itens && livre;

        if (confirmar && pronto) {
            tirar(p, cu[0], t, cu[1]);
            PREVIAS.remove(p.getUUID());
            construir(p.serverLevel(), c, g, prox);
            return;
        }
        // painel: o que falta, e a prévia por 10 s
        p.sendSystemMessage(Component.translatable("base.lanterna.titulo", c.nivelBase, prox).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        p.sendSystemMessage(linha(def, Component.translatable("base.lanterna.req_defesa", c.defesa, c.maxDefesa())));
        p.sendSystemMessage(linha(ata, Component.translatable("base.lanterna.req_ataque", g.ataque, maxA)));
        Component ess = t == null ? Component.literal("?") : Essencias.de(cu[0], t, 1).getHoverName();
        p.sendSystemMessage(linha(itens, Component.translatable("base.lanterna.req_itens", cu[1], ess, tem)));
        p.sendSystemMessage(linha(livre, livre ? Component.translatable("base.lanterna.req_livre")
                : Component.translatable("base.lanterna.req_ocupado", conf.size())));
        if (!livre) {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < Math.min(5, conf.size()); i++) {
                BlockPos q = conf.get(i);
                b.append(i == 0 ? "" : "  ·  ").append(q.getX()).append(", ").append(q.getY()).append(", ").append(q.getZ());
            }
            p.sendSystemMessage(Component.literal("   " + b).withStyle(ChatFormatting.RED));
        }
        p.sendSystemMessage(Component.translatable("base.lanterna.ganhos", prox, Conquista.raioBase(prox) * 2 + 1, guardas(prox)).withStyle(ChatFormatting.AQUA));
        p.sendSystemMessage(Component.translatable(pronto ? "base.lanterna.confirme" : "base.lanterna.previa").withStyle(pronto ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        PREVIAS.put(p.getUUID(), new Previa(c.planeta, c.mundo, agora + 200, conf, Conquista.raioBase(prox), pronto));
    }

    private static Component linha(boolean ok, Component txt) {
        return Component.literal(ok ? " ✔ " : " ✘ ").withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED).append(txt.copy().withStyle(ChatFormatting.WHITE));
    }

    static Tropa tropa(Guilda g) {
        BuiltinCorps bc = BaseGuilda.corps(g);
        for (Tropa t : Tropa.values()) if (t.corps() == bc) return t;
        return null;
    }

    private static int contar(Player p, int nivel, Tropa t) {
        int n = 0;
        for (ItemStack s : p.getInventory().items) if (Essencias.nivel(s) == nivel && Essencias.tropa(s) == t) n += s.getCount();
        return n;
    }

    private static void tirar(Player p, int nivel, Tropa t, int qtd) {
        for (ItemStack s : p.getInventory().items) {
            if (qtd <= 0) return;
            if (Essencias.nivel(s) == nivel && Essencias.tropa(s) == t) {
                int k = Math.min(qtd, s.getCount());
                s.shrink(k);
                qtd -= k;
            }
        }
    }

    // ============================== proteção ==============================

    /** Os blocos da faixa nova que são do jogador (com conteúdo, ou que não são terreno natural). */
    public static List<BlockPos> conflitos(ServerLevel l, Conquista c, int nivelNovo) {
        int rv = c.raioBase(), rn = Conquista.raioBase(nivelNovo);
        BlockPos f = c.bandeira;
        List<BlockPos> out = new ArrayList<>();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -rn - 1; dx <= rn + 1; dx++) for (int dz = -rn - 1; dz <= rn + 1; dz++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) <= rv + 1) continue;
            int x = f.getX() + dx, z = f.getZ() + dz;
            l.getChunk(x >> 4, z >> 4);
            for (int h = -1; h <= ALTURA; h++) {
                m.set(x, f.getY() + h, z);
                if (doJogador(l, m)) {
                    out.add(m.immutable());
                    if (out.size() >= 400) return out;
                }
            }
        }
        out.sort(Comparator.comparingDouble(q -> q.distSqr(f)));
        return out;
    }

    static boolean doJogador(ServerLevel l, BlockPos q) {
        if (l.getBlockEntity(q) != null) return true;
        return !natural(l.getBlockState(q));
    }

    private static Set<ResourceLocation> TERRENO;

    /** Terreno natural: ar, líquido, plantas, e o que os geradores de mundo (vanilla e dos planetas) colocam. */
    static boolean natural(BlockState s) {
        if (s.isAir() || !s.getFluidState().isEmpty() || s.canBeReplaced()) return true;
        if (s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.BASE_STONE_NETHER)
                || s.is(BlockTags.TERRACOTTA) || s.is(BlockTags.ICE) || s.is(BlockTags.SNOW) || s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES)
                || s.is(BlockTags.NYLIUM) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS) || s.is(BlockTags.CORAL_BLOCKS)
                || s.is(net.minecraftforge.common.Tags.Blocks.ORES) || s.is(net.minecraftforge.common.Tags.Blocks.GRAVEL)
                || s.is(net.minecraftforge.common.Tags.Blocks.SANDSTONE) || s.is(net.minecraftforge.common.Tags.Blocks.STONE)
                || s.is(Blocks.BEDROCK) || s.is(Blocks.CLAY) || s.is(Blocks.MOSS_BLOCK) || s.is(Blocks.CALCITE) || s.is(Blocks.TUFF)
                || s.is(Blocks.MAGMA_BLOCK) || s.is(Blocks.OBSIDIAN) || s.is(Blocks.AMETHYST_BLOCK) || s.is(Blocks.BUDDING_AMETHYST)
                || s.is(Blocks.MUSHROOM_STEM) || s.is(Blocks.RED_MUSHROOM_BLOCK) || s.is(Blocks.BROWN_MUSHROOM_BLOCK)) return true;
        if (TERRENO == null) carregarTerreno();
        return TERRENO.contains(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(s.getBlock()));
    }

    /** Lê os blocos que os geradores de mundo (noise_settings) usam, de todos os mods. */
    private static void carregarTerreno() {
        Set<ResourceLocation> set = new HashSet<>();
        MinecraftServer sv = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (sv != null) {
            Pattern pt = Pattern.compile("\"Name\"\\s*:\\s*\"([a-z0-9_.\\-]+:[a-z0-9_./\\-]+)\"");
            for (var e : sv.getResourceManager().listResources("worldgen/noise_settings", r -> r.getPath().endsWith(".json")).entrySet()) {
                try (var r = new InputStreamReader(e.getValue().open(), StandardCharsets.UTF_8)) {
                    StringBuilder b = new StringBuilder();
                    char[] buf = new char[8192];
                    int n;
                    while ((n = r.read(buf)) > 0) b.append(buf, 0, n);
                    Matcher mt = pt.matcher(b);
                    while (mt.find()) set.add(new ResourceLocation(mt.group(1)));
                } catch (Exception ex) {
                    LanternaMod.LOGGER.debug("Lanterna: não li {}", e.getKey());
                }
            }
        }
        TERRENO = set;
    }

    // ============================== obra ==============================

    /** Um mundo que só anota o que a obra escreveria (para saber onde fica a muralha antiga). */
    private static final class Anotar implements Mundo {
        final ServerLevel l;
        final Map<BlockPos, BlockState> escrito = new LinkedHashMap<>();
        Anotar(ServerLevel l) { this.l = l; }
        @Override public void set(BlockPos p, BlockState s) { escrito.put(p.immutable(), s); }
        @Override public BlockState get(BlockPos p) { return escrito.getOrDefault(p, l.getBlockState(p)); }
        @Override public ServerLevel nivel() { return l; }
        @Override public int altura(int x, int z) { return Kit.altura(l, x, z); }
        @Override public void entidade(Entity e) {}
        @Override public void bau(BlockPos p, ResourceLocation tabela) {}
        @Override public void molde(ResourceLocation id, BlockPos canto) {}
    }

    /** Escreve no mundo, mas nunca por cima de um bloco do jogador (a não ser os que a própria obra pode trocar). */
    private static final class Seguro implements Mundo {
        final Mundo.Servidor s;
        final Set<BlockPos> pode;
        Seguro(ServerLevel l, Set<BlockPos> pode) { this.s = new Mundo.Servidor(l); this.pode = pode; }
        @Override public void set(BlockPos p, BlockState st) {
            BlockPos q = p.immutable();
            if (!pode.contains(q) && doJogador(s.nivel(), q)) return;
            s.set(q, st);
            pode.add(q);
        }
        @Override public BlockState get(BlockPos p) { return s.get(p); }
        @Override public ServerLevel nivel() { return s.nivel(); }
        @Override public int altura(int x, int z) { return s.altura(x, z); }
        @Override public void entidade(Entity e) { s.entidade(e); }
        @Override public void bau(BlockPos p, ResourceLocation tabela) {}
        @Override public void molde(ResourceLocation id, BlockPos canto) {}
    }

    static void construir(ServerLevel l, Conquista c, Guilda g, int novo) {
        int velho = c.nivelBase, rv = c.raioBase(), rn = Conquista.raioBase(novo);
        BlockPos f = c.bandeira;
        // a muralha antiga: só sai onde ainda é exatamente o que o mod pôs
        Anotar an = new Anotar(l);
        BaseGuilda.muralha(new Kit(an, BaseGuilda.paleta(g)), f, rv, velho);
        Set<BlockPos> pode = new HashSet<>();
        Map<BlockPos, BlockState> tirar = new LinkedHashMap<>();
        for (var e : an.escrito.entrySet()) if (l.getBlockState(e.getKey()) == e.getValue()) { tirar.put(e.getKey(), e.getValue()); pode.add(e.getKey()); }
        Seguro seg = new Seguro(l, pode);
        Kit k = new Kit(seg, BaseGuilda.paleta(g));
        Obra.etapa(l, lv -> { for (BlockPos q : tirar.keySet()) seg.set(q, Blocks.AIR.defaultBlockState()); });
        for (int x0 = -rn - 1; x0 <= rn + 1; x0 += 6) {
            int a = x0;
            Obra.etapa(l, lv -> BaseGuilda.terreno(k, f, a, Math.min(rn + 1, a + 5), rn, rv));
        }
        // o chão debaixo da muralha velha vira caminho da base
        Obra.etapa(l, lv -> {
            for (BlockPos q : tirar.keySet()) if (q.getY() == f.getY()) seg.set(q.below(), k.p.chao());
            BaseGuilda.muralha(k, f, rn, novo);
            seg.s.acabar();
        });
        Obra.etapa(l, lv -> {
            c.nivelBase = novo;
            Guildas gs = Guildas.get(lv.getServer());
            gs.mudou();
            garantirGuardas(lv, c, g);
            lv.playSound(null, f, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 2f, 0.9f);
            lv.sendParticles(ParticleTypes.END_ROD, f.getX() + 0.5, f.getY() + 2, f.getZ() + 0.5, 80, 3, 3, 3, 0.1);
            Conquistas.avisarGuilda(lv.getServer(), c.guilda,
                    Component.translatable("base.lanterna.subiu", c.planeta, novo).withStyle(ChatFormatting.GOLD));
        });
    }

    // ============================== guardas e NPCs presos ==============================

    static void garantirGuardas(ServerLevel l, Conquista c, Guilda g) {
        int quer = guardas(c.nivelBase);
        if (quer <= 0) return;
        BlockPos f = c.bandeira;
        int r = c.raioBase();
        List<LanternaEntity> ja = l.getEntitiesOfClass(LanternaEntity.class, new AABB(f).inflate(r + 40, 60, r + 40),
                e -> c.planeta.equals(e.getPersistentData().getString(Conquistas.TAG_BASE)) && FUNCAO_GUARDA.equals(e.funcao()));
        for (int i = ja.size(); i < quer; i++) {
            double ang = Math.PI * 2 * i / quer + Math.PI / 4;
            int x = f.getX() + (int) Math.round(Math.cos(ang) * (r - 4)), z = f.getZ() + (int) Math.round(Math.sin(ang) * (r - 4));
            BlockPos at = new BlockPos(x, f.getY(), z);
            LanternaEntity e = CidadeNpcs.npc(l, at, FUNCAO_GUARDA, BaseGuilda.corps(g), i % 4 == 0, (float) Math.toDegrees(ang), r);
            if (e == null) continue;
            e.restrictTo(f, r + 10);
            e.getPersistentData().putString(Conquistas.TAG_GUILDA, g.id.toString());
            e.getPersistentData().putString(Conquistas.TAG_BASE, c.planeta);
        }
    }

    /** Guarda da base: caça monstros (e piratas); não briga com jogadores. */
    public static boolean guarda(LivingEntity e) {
        return e instanceof LanternaEntity l && FUNCAO_GUARDA.equals(l.funcao());
    }

    @SubscribeEvent
    public static void tickNpc(LivingEvent.LivingTickEvent e) {
        if (!(e.getEntity() instanceof LanternaEntity n) || n.level().isClientSide || n.tickCount % 20 != 7) return;
        String planeta = n.getPersistentData().getString(Conquistas.TAG_BASE);
        if (planeta.isEmpty() || !(n.level() instanceof ServerLevel l)) return;
        String f0 = n.funcao();
        boolean guarda = FUNCAO_GUARDA.equals(f0);
        if (!guarda && !f0.startsWith("guilda_")) return; // as tropas de uma invasão ficam livres
        Guildas gs = Guildas.get(l.getServer());
        Conquista c = gs.conquistas.get(planeta);
        if (c == null || !c.mundo.equals(l.dimension())) return;
        BlockPos f = c.bandeira;
        int lim = guarda ? c.raioBase() + 20 : c.raioBase() - 2;
        double dx = n.getX() - (f.getX() + 0.5), dz = n.getZ() - (f.getZ() + 0.5);
        boolean fora = Math.max(Math.abs(dx), Math.abs(dz)) > lim || Math.abs(n.getY() - f.getY()) > 24;
        if (!fora) return;
        // volta para casa: os guardas para dentro da muralha, Minerador e General para perto da cabana
        BlockPos casa = n.hasRestriction() ? n.getRestrictCenter() : f;
        if (Math.max(Math.abs(casa.getX() - f.getX()), Math.abs(casa.getZ() - f.getZ())) > c.raioBase()) casa = f;
        n.getNavigation().stop();
        n.setTarget(null);
        n.teleportTo(casa.getX() + 0.5, casa.getY(), casa.getZ() + 0.5);
    }

    @SubscribeEvent
    public static void tickServidor(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        MinecraftServer sv = e.getServer();
        long t = sv.getTickCount();
        // prévias abertas: contorno da base nova e os blocos que atrapalham
        if (t % 10 == 0 && !PREVIAS.isEmpty()) {
            for (Iterator<Map.Entry<UUID, Previa>> it = PREVIAS.entrySet().iterator(); it.hasNext(); ) {
                var en = it.next();
                ServerPlayer p = sv.getPlayerList().getPlayer(en.getKey());
                Previa pv = en.getValue();
                if (p == null || !p.level().dimension().equals(pv.mundo) || p.serverLevel().getGameTime() > pv.ate) { it.remove(); continue; }
                Conquista c = Guildas.get(sv).conquistas.get(pv.planeta);
                if (c == null) { it.remove(); continue; }
                mostrar(p, c, pv);
            }
        }
        if (t % 600 == 0) {
            Guildas gs = Guildas.get(sv);
            for (Conquista c : gs.conquistas.values()) {
                if (c.nivelBase < 2 || c.daTropa) continue;
                ServerLevel l = sv.getLevel(c.mundo);
                if (l == null || !l.isLoaded(c.bandeira) || !l.shouldTickBlocksAt(c.bandeira)) continue;
                Guilda g = gs.guildas.get(c.guilda);
                if (g != null) garantirGuardas(l, c, g);
            }
        }
    }

    private static void mostrar(ServerPlayer p, Conquista c, Previa pv) {
        ServerLevel l = p.serverLevel();
        Guilda g = Guildas.get(p.server).guildas.get(c.guilda);
        int cor = g == null ? 0x55FF88 : g.cor();
        DustParticleOptions borda = new DustParticleOptions(new Vector3f(((cor >> 16) & 255) / 255f, ((cor >> 8) & 255) / 255f, (cor & 255) / 255f), 1.6f);
        DustParticleOptions ruim = new DustParticleOptions(new Vector3f(1f, 0.1f, 0.1f), 2f);
        BlockPos f = c.bandeira;
        int r = pv.raio;
        for (int i = -r; i <= r; i += 2) {
            for (int[] q : new int[][]{{i, -r}, {i, r}, {-r, i}, {r, i}}) {
                double x = f.getX() + q[0] + 0.5, z = f.getZ() + q[1] + 0.5;
                if (p.distanceToSqr(x, f.getY(), z) > 96 * 96) continue;
                l.sendParticles(p, borda, true, x, f.getY() + 1.2, z, 1, 0, 0.3, 0, 0);
            }
        }
        int n = 0;
        for (BlockPos q : pv.conflitos) {
            if (n++ > 60) break;
            l.sendParticles(p, ruim, true, q.getX() + 0.5, q.getY() + 0.5, q.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0);
        }
    }

    private MelhoriaBase() {}
}
