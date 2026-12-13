package com.lanterna.mission;

import com.lanterna.capability.ModCapabilities;
import com.lanterna.capability.RingData;
import com.lanterna.construct.Affinity;
import com.lanterna.item.PowerRingItem;
import com.lanterna.lore.LoreItems;
import com.lanterna.lore.PlanetLore;
import com.lanterna.network.ModNetwork;
import com.lanterna.network.lore.MissionToastPacket;
import com.lanterna.network.lore.SyncLorePacket;
import com.lanterna.power.EquipmentHelper;
import com.lanterna.space.SpaceBodies;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Lógica das missões no servidor: começar, avançar objetivos, concluir e dar recompensas. */
public final class MissionManager {

    public static LoreData data(ServerPlayer player) {
        return LoreCapability.get(player).orElse(null);
    }

    // ===================== Começar =====================

    public static void start(ServerPlayer player, String id) {
        LoreData data = data(player);
        Mission m = Missions.get(id);
        if (data == null || m == null || data.isActive(id)) return;
        if (id.startsWith("prova_")) player.getPersistentData().putString(com.lanterna.tropa.Prova.TAG_TROPA, id.substring(6));
        // 0.59.0: versões de teste da saga do Necron (a parte que ainda não foi liberada fica para a próxima)
        if (!data.isDone(id) && com.lanterna.necron.Fases.barrar(player, id)) return;
        // 0.50.1: o treino até um nível pode voltar a ser pedido (antes, um treino já feito travava a linha principal)
        if (data.isDone(id) && !m.line().equals("patrulha") && !id.startsWith("treino_")) return;
        data.start(m);
        toast(player, MissionToastPacket.Kind.STARTED, m);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 0.8f);
        evaluate(player, data);
        sync(player, data);
    }

    /** Linha de início da Tropa (chamado quando o anel escolhe o jogador). */
    public static void startCorpsLine(ServerPlayer player, ResourceLocation corps) {
        LoreData data = data(player);
        if (data == null) return;
        String first = Missions.startOf(corps);
        if (first == null) return;
        // Quem já começou a lore não recomeça (ex.: trocou de anel)
        boolean begun = data.active().keySet().stream().anyMatch(k -> k.startsWith("inicio_") || k.startsWith("main_") || k.startsWith("juramento_"))
                || data.completed().stream().anyMatch(k -> k.startsWith("inicio_") || k.startsWith("juramento_"));
        if (!begun) start(player, first);
    }

    // ===================== Eventos =====================

    /** A cada segundo: objetivos que dependem do estado (planeta, inventário, respeito, anéis). */
    public static void tick(ServerPlayer player) {
        LoreData data = data(player);
        if (data == null) return;
        if (player.tickCount % 20 == 0) {
            RingData ring = ModCapabilities.get(player).orElse(null);
            int aff = ring != null && ring.hasRing() ? Affinity.points(EquipmentHelper.ring(player)) : 0;
            data.setAffinity(aff);
            evaluate(player, data);
            // 2.7.7: quem já está na etapa de Gênese (ou passou dela) tem o planeta revelado. Antes só a missão da fusão
            // revelava, e quem chegou a "Ir para Gênese" por outro caminho não conseguia pousar lá.
            if (!data.geneseRevealed() && (data.completed().contains("main_genese_1") || data.active().containsKey("main_genese_2")
                    || data.active().containsKey("main_genese_3") || data.active().containsKey("main_genese_4")))
                data.setGeneseRevealed(true);
        }
        if (player.tickCount % 200 == 117) retomarPrincipal(player, data);
        if (data.isDirty() && player.tickCount % 5 == 0) sync(player, data);
    }

    public static void onTalk(ServerPlayer player, String role, String planet) {
        bump(player, Objective.Type.TALK, role + ":" + planet, 1, true);
        // Os Guardiões também valem para "falar com o líder de Oa"
        if (role.equals("guardiao")) bump(player, Objective.Type.TALK, "lider:" + planet, 1, true);
        // 1.0.2: Ryut não tem Guardião; quem fala por eles lá é o Coletor (o líder). Antes "fale com o Guardião em Ryut"
        // (início da Tropa da Morte e a Prova) nunca completava.
        if (role.equals("lider") && planet.equals("ryut")) bump(player, Objective.Type.TALK, "guardiao:ryut", 1, true);
    }

    public static void onKill(ServerPlayer player, Entity victim) {
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(victim.getType());
        if (id != null) bump(player, Objective.Type.KILL, id.toString(), 1, false);
        if (victim instanceof net.minecraft.world.entity.player.Player vp) {
            var r = ModCapabilities.get(vp).orElse(null);
            if (r != null && r.hasRing()) bump(player, Objective.Type.KILL, "jogador_anel", 1, false);
        } else if (victim instanceof net.minecraft.world.entity.LivingEntity && !(victim instanceof net.minecraft.world.entity.decoration.ArmorStand)) {
            bump(player, Objective.Type.KILL, "qualquer", 1, false);
        }
        // Alvos com nome de missão (sabotador, fugitivo, duelista...)
        String alvo = victim.getPersistentData().getString("lanterna_alvo");
        if (!alvo.isEmpty()) bump(player, Objective.Type.KILL, "alvo:" + alvo, 1, false);
        if (victim instanceof com.lanterna.especies.LanternaEntity l) {
            bump(player, Objective.Type.KILL, "papel:" + l.papel().id, 1, false);
            if (l.papel() == com.lanterna.especies.Especie.Papel.LANTERNA) bump(player, Objective.Type.KILL, "papel:inimigo", 1, false);
        }
    }

    public static void onBoss(ServerPlayer player, String boss) {
        LoreData data = data(player);
        if (data != null) data.addBossKill(boss);
        bump(player, Objective.Type.BOSS, boss, 1, false);
    }

    /** Pousou pela primeira vez num planeta gerado (missão de descoberta). */
    public static void onDescobrir(ServerPlayer player) {
        bump(player, Objective.Type.DESCOBRIR, "novo", 1, false);
    }

    /** Nave destruída: conta como "nave_pirata" (piratas) ou "nave_inimiga". */
    public static void onShip(ServerPlayer player, String kind) {
        bump(player, Objective.Type.KILL, "papel:" + kind, 1, false);
    }

    public static void onConstruct(ServerPlayer player, String construct) {
        bump(player, Objective.Type.CONSTRUCT, construct, 1, false);
        bump(player, Objective.Type.CONSTRUCT, "any", 1, false);
    }

    public static void onDummy(ServerPlayer player) {
        bump(player, Objective.Type.DUMMY, "alvo", 1, false);
    }

    /** Soma progresso em todos os objetivos daquele tipo/alvo. */
    private static void bump(ServerPlayer player, Objective.Type type, String target, int amount, boolean set) {
        LoreData data = data(player);
        if (data == null) return;
        boolean changed = false;
        for (Map.Entry<String, int[]> e : new ArrayList<>(data.active().entrySet())) {
            Mission m = Missions.get(e.getKey());
            if (m == null) continue;
            for (int i = 0; i < m.objectives().size(); i++) {
                Objective o = m.objectives().get(i);
                if (o.type() != type || !o.target().equals(target)) continue;
                int now = e.getValue()[i];
                if (now >= o.count()) continue;
                int value = set ? o.count() : Math.min(o.count(), now + amount);
                if (data.setProgress(m.id(), i, value)) {
                    changed = true;
                    if (value >= o.count()) objectiveDone(player, m, o);
                }
            }
        }
        if (changed) evaluate(player, data);
    }

    /** Recalcula objetivos de estado e conclui missões prontas. */
    public static void evaluate(ServerPlayer player, LoreData data) {
        for (String id : new ArrayList<>(data.active().keySet())) {
            Mission m = Missions.get(id);
            if (m == null) {
                data.abandon(id);
                continue;
            }
            boolean all = true;
            for (int i = 0; i < m.objectives().size(); i++) {
                Objective o = m.objectives().get(i);
                int before = data.progress(id, i);
                int value = stateProgress(player, data, o, before);
                if (value != before && data.setProgress(id, i, value) && value >= o.count() && before < o.count()) {
                    objectiveDone(player, m, o);
                }
                if (value < o.count()) all = false;
            }
            if (all) complete(player, data, m);
        }
    }

    /** Objetivos que são verdade/mentira pelo estado do jogador. Os outros mantêm o valor contado. */
    private static int stateProgress(ServerPlayer player, LoreData data, Objective o, int current) {
        return switch (o.type()) {
            case GOTO -> {
                if (current >= 1) yield 1;
                SpaceBodies.Body here = SpaceBodies.bodyAt(player.level().dimension(), player.getX(), player.getZ());
                yield here != null && here.id().equals(o.target()) ? 1 : 0;
            }
            case COLLECT -> Math.min(o.count(), countItem(player, item(o.target())));
            case REP -> Math.min(o.count(), Math.max(0, data.rep(o.target())));
            case RING -> hasRing(player, o.target()) ? 1 : 0;
            case AFFINITY -> Affinity.level(data.affinity()) >= o.count() ? o.count() : Affinity.level(data.affinity());
            case LEVEL -> Math.min(o.count(), com.lanterna.tropa.Nivel.nivel(data.xp()));
            case EMOCAO -> Math.min(o.count(), data.emocao());
            case FONTE -> { if (o.target().equals("vida:arvore")) yield arvore(player); String[] k = o.target().split(":"); yield com.lanterna.fonte.FonteDados.chamado(player, o.target()) >= 1 ? 1 : 0; }
            case PONTO -> {
                if (current >= 1) yield 1;
                if (o.pos() == null || o.planet() == null) yield 0;
                SpaceBodies.Body here = SpaceBodies.bodyAt(player.level().dimension(), player.getX(), player.getZ());
                if (here == null || !here.id().equals(o.planet())) yield 0;
                if (o.pos().getY() >= 120) yield player.position().distanceTo(net.minecraft.world.phys.Vec3.atCenterOf(o.pos())) < 5 ? 1 : 0;
                // altura relativa ao chão (anéis da cidade): basta passar voando por dentro
                double hx = player.getX() - o.pos().getX() - 0.5, hz = player.getZ() - o.pos().getZ() - 0.5;
                int chao = player.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, o.pos().getX(), o.pos().getZ());
                yield hx * hx + hz * hz < 25 && Math.abs(player.getY() - (chao + o.pos().getY())) < 6 ? 1 : 0;
            }
            case SETOR -> {
                if (current >= 1) yield 1;
                if (o.pos() == null || !player.level().dimension().equals(SpaceBodies.SPACE)) yield 0;
                double dx = player.getX() - o.pos().getX(), dz = player.getZ() - o.pos().getZ();
                yield dx * dx + dz * dz < 300 * 300 ? 1 : 0;
            }
            case FUSION -> {
                int n = fusionCount(player);
                if (n >= 14) data.setGeneseRevealed(true);
                yield n;
            }
            default -> current;
        };
    }

    /** Quantos dos 14 itens da fusão o jogador tem (7 anéis + 7 drops). */
    public static int fusionCount(ServerPlayer player) {
        int n = 0;
        for (PlanetLore p : PlanetLore.values()) {
            if (!p.fusion()) continue;
            if (hasRing(player, p.corps.id().getPath())) n++;
            if (countItem(player, p.dropItem()) > 0) n++;
        }
        return n;
    }

    public static boolean hasRing(ServerPlayer player, String corpsPath) {
        if (ringMatches(EquipmentHelper.ring(player), corpsPath)) return true;
        for (ItemStack s : player.getInventory().items) if (ringMatches(s, corpsPath)) return true;
        return ringMatches(player.getOffhandItem(), corpsPath);
    }

    private static boolean ringMatches(ItemStack s, String corpsPath) {
        return s.getItem() instanceof PowerRingItem && PowerRingItem.getCorps(s).getPath().equals(corpsPath);
    }

    public static int countItem(ServerPlayer player, Item item) {
        if (item == null || item == net.minecraft.world.item.Items.AIR) return 0;
        int n = 0;
        for (ItemStack s : player.getInventory().items) if (s.is(item)) n += s.getCount();
        if (player.getOffhandItem().is(item)) n += player.getOffhandItem().getCount();
        return n;
    }

    private static Item item(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? null : ForgeRegistries.ITEMS.getValue(rl);
    }

    private static void objectiveDone(ServerPlayer player, Mission m, Objective o) {
        player.displayClientMessage(Component.literal("✔ ").append(o.label(o.count())).withStyle(s -> s.withColor(m.color())), true);
        player.level().playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8f, 1.3f);
    }

    // ===================== Concluir =====================

    /** Conclui a missão na hora, com recompensas e a próxima da linha (comando de teste). */
    public static boolean forcarConclusao(ServerPlayer player, String id) {
        LoreData data = data(player);
        Mission m = Missions.get(id);
        if (data == null || m == null) return false;
        if (!data.isActive(id)) data.start(m);
        complete(player, data, m);
        return true;
    }

    private static void complete(ServerPlayer player, LoreData data, Mission m) {
        // Entrega os itens de "coletar"
        for (Objective o : m.objectives()) {
            if (o.type() == Objective.Type.COLLECT) removeItems(player, item(o.target()), o.count());
        }
        data.finish(m.id());
        for (ItemStack reward : m.rewards().get()) {
            if (!player.getInventory().add(reward.copy())) player.drop(reward.copy(), false);
        }
        if (m.affinity() > 0) Affinity.add(player, m.affinity());
        // XP do Lanterna: o mesmo valor da afinidade da missão
        if (m.affinity() > 0) com.lanterna.tropa.Nivel.addXp(player, m.affinity(), m.title());
        // Missões cumpridas: os Veltari (juízes das Tropas) passam a respeitar mais
        data.addRep("veltari", 1);
        toast(player, MissionToastPacket.Kind.COMPLETED, m);
        player.level().playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.6f, 1.0f);
        player.sendSystemMessage(Component.translatable("mission.lanterna.completed_chat", m.title())
                .withStyle(s -> s.withColor(m.color())));
        if (m.line().equals("prova")) com.lanterna.tropa.Prova.concluir(player);
        com.lanterna.morte.Corrupcao.aoConcluir(player, data, m);
        com.lanterna.portal.PortalEstelar.aoConcluir(player, data, m);
        com.lanterna.fonte.FonteChamado.aoConcluir(player, data, m);
        com.lanterna.cidade.CidadeMissoes.aoConcluir(player, data, m);
        com.lanterna.saga.Chegada.aoConcluir(player, m);
        com.lanterna.saga.SagaServidor.aoConcluir(player, m.id());
        String next = routeNext(player, data, m);
        if (next != null) start(player, next);
        sync(player, data);
    }

    // ===================== Rota da linha principal (depende da Tropa do jogador) =====================

    /**
     * A linha principal começa pelo planeta da Tropa do jogador e segue a ordem da lore a partir dali.
     * No planeta da própria Tropa o jogador já tem o anel: não precisa juntar minério nem forjar
     * (só ganha o respeito do povo e vence o boss, cujo drop entra na fusão do Anel Branco).
     */
    private static String routeNext(ServerPlayer player, LoreData data, Mission m) {
        String id = m.id();
        ResourceLocation corps = ModCapabilities.get(player).map(r -> r.hasRing() ? r.corps() : null).orElse(null);
        // 2.2.0: quem está chegando num servidor adiantado segue o treino até o nível do servidor
        if (id.equals("chegada_1")) return null;   // o anel escolhe; a linha da Tropa começa sozinha
        if (com.lanterna.saga.Chegada.ativo(player) && ((id.startsWith("inicio_") && id.endsWith("_4")) || id.startsWith("treino_") || com.lanterna.saga.Chegada.eDaChegada(id)))
            return com.lanterna.saga.Chegada.proxima(player);
        if (com.lanterna.saga.Chegada.eDaChegada(id)) return m.next();
        if (id.startsWith("inicio_") && id.endsWith("_4")) return nextPlanetLine(player, data, corps);
        if (id.startsWith("treino_")) return nextPlanetLine(player, data, corps);
        if (id.startsWith("main_") && !id.startsWith("main_genese")) {
            String[] parts = id.split("_");
            if (parts.length != 3) return m.next();
            String planet = parts[1];
            int step;
            try { step = Integer.parseInt(parts[2]); } catch (NumberFormatException e) { return m.next(); }
            boolean own = isOwnPlanet(planet, corps);
            // Ordem dos passos: chegar, respeito, rastro (outro planeta), minério, provação (nível), boss, forja
            int[] ordem = own ? new int[]{1, 2, 6, 4} : new int[]{1, 2, 6, 3, 7, 4, 5};
            for (int k = 0; k < ordem.length - 1; k++) if (ordem[k] == step) return "main_" + planet + "_" + ordem[k + 1];
            return nextPlanetLine(player, data, corps);
        }
        return m.next();
    }

    private static boolean isOwnPlanet(String planet, ResourceLocation corps) {
        PlanetLore p = PlanetLore.byPlanet(planet);
        return p != null && corps != null && p.corps.id().equals(corps);
    }

    private static boolean lineDone(LoreData data, String planet, ResourceLocation corps) {
        return data.isDone("main_" + planet + "_5") || (isOwnPlanet(planet, corps) && data.isDone("main_" + planet + "_4"));
    }

    /**
     * Próximo planeta da linha principal: começa no planeta da Tropa e dá a volta, mas só nos planetas
     * que o nível do Lanterna já permite. Se nenhum estiver liberado, começa um treino até o nível pedido.
     * (Também dá para escolher outro planeta liberado falando com o Guardião ou o líder dele.)
     */
    public static String nextPlanetLine(LoreData data, ResourceLocation corps) {
        return nextPlanetLine(null, data, corps);
    }

    /**
     * 0.50.1: o planeta conta como feito também se o jogador já tem o anel dele (forjou fora da ordem da missão) ou se
     * já juntou os anéis da fusão do Anel Branco. Antes, quem forjava os anéis por conta própria ficava sem missão:
     * a linha pedia de novo um planeta já concluído e nada começava.
     */
    private static boolean planetaFeito(@org.jetbrains.annotations.Nullable ServerPlayer player, LoreData data, PlanetLore p, ResourceLocation corps) {
        if (lineDone(data, p.planet, corps)) return true;
        if (player == null) return false;
        if (data.isDone("main_genese_0") || data.isActive("main_genese_1") || data.isDone("main_genese_1") || fusionCount(player) >= 14) return true;
        // o planeta da própria Tropa continua pedindo o boss (o drop entra na fusão)
        return !isOwnPlanet(p.planet, corps) && hasRing(player, p.corps.id().getPath());
    }

    /**
     * 0.50.1: sem nenhuma missão da linha principal ativa (e a linha não terminou), começa a próxima. Roda a cada 10 s:
     * conserta quem ficou parado depois de completar os anéis sem receber a missão da Gênese (Anel Branco e o Nulo).
     */
    public static void retomarPrincipal(ServerPlayer player, LoreData data) {
        if (data.isDone("main_genese_4")) return;
        for (String a : data.active().keySet()) {
            Mission am = Missions.get(a);
            if (am != null && am.line().equals("principal")) return;
        }
        // só quem já começou a linha principal
        boolean comecou = data.completed().stream().anyMatch(k -> k.startsWith("main_") || (k.startsWith("inicio_") && k.endsWith("_4")) || k.startsWith("treino_"));
        if (!comecou) return;
        // linha da Gênese no meio: retoma do passo seguinte ao último feito
        for (int i = 4; i >= 0; i--) {
            if (data.isDone("main_genese_" + i)) {
                if (i < 4) start(player, "main_genese_" + (i + 1));
                return;
            }
        }
        ResourceLocation corps = ModCapabilities.get(player).map(r -> r.hasRing() ? r.corps() : null).orElse(null);
        String next = nextPlanetLine(player, data, corps);
        if (next == null) return;
        Mission nm = Missions.get(next);
        if (nm == null) return;
        if (data.isDone(next) && !next.startsWith("treino_")) {
            // a linha desse planeta foi feita por outro caminho: pula para o passo que falta
            String planeta = next.split("_")[1];
            for (int s : new int[]{2, 6, 3, 7, 4, 5}) if (!data.isDone("main_" + planeta + "_" + s) && Missions.get("main_" + planeta + "_" + s) != null) { start(player, "main_" + planeta + "_" + s); return; }
            return;
        }
        com.lanterna.LanternaMod.LOGGER.info("Lanterna: linha principal de {} retomada em {}", player.getName().getString(), next);
        start(player, next);
    }

    public static String nextPlanetLine(@org.jetbrains.annotations.Nullable ServerPlayer player, LoreData data, ResourceLocation corps) {
        PlanetLore[] order = Missions.MAIN_ORDER;
        int start = 0;
        for (int i = 0; i < order.length; i++) if (corps != null && order[i].corps.id().equals(corps)) start = i;
        int lvl = com.lanterna.tropa.Nivel.nivel(data.xp());
        com.lanterna.corps.BuiltinCorps own = com.lanterna.lore.Factions.of(corps);
        int needed = Integer.MAX_VALUE;
        for (int k = 0; k < order.length; k++) {
            PlanetLore p = order[(start + k) % order.length];
            if (planetaFeito(player, data, p, corps)) continue;
            for (int s = 1; s <= 7; s++) if (data.isActive("main_" + p.planet + "_" + s)) return null;
            int req = com.lanterna.tropa.Nivel.nivelDoPlaneta(p, own);
            if (lvl >= req) return "main_" + p.planet + "_1";
            needed = Math.min(needed, req);
        }
        if (needed != Integer.MAX_VALUE) return treino(needed);
        int gen = com.lanterna.tropa.Nivel.nivelParaForjar(PlanetLore.GENESE);
        if (lvl < gen) return treino(gen);
        return data.isDone("main_genese_0") ? "main_genese_1" : "main_genese_0";
    }

    private static String treino(int lvl) {
        return "treino_" + Math.max(2, Math.min(50, lvl));
    }

    /** Linha principal ativa agora (ou null). */
    @org.jetbrains.annotations.Nullable
    public static String activeMainPlanet(LoreData data) {
        for (String id : data.active().keySet()) {
            if (id.startsWith("main_") && !id.startsWith("main_genese")) return id.split("_")[1];
        }
        return null;
    }

    public static void removeItems(ServerPlayer player, Item item, int count) {
        if (item == null) return;
        List<ItemStack> inv = new ArrayList<>(player.getInventory().items);
        inv.add(player.getOffhandItem());
        for (ItemStack s : inv) {
            if (count <= 0) break;
            if (!s.is(item)) continue;
            int take = Math.min(count, s.getCount());
            s.shrink(take);
            count -= take;
        }
    }

    public static void abandon(ServerPlayer player, String id) {
        LoreData data = data(player);
        Mission m = Missions.get(id);
        if (data == null || m == null || m.main() || m.line().equals("inicio")) return;
        data.abandon(id);
        // Os Veltari punem quem quebra a palavra dada
        data.addRep("veltari", -2);
        player.displayClientMessage(Component.translatable("mission.lanterna.abandoned", m.title()), true);
        sync(player, data);
    }

    // ===================== Rede =====================

    public static void sync(ServerPlayer player, LoreData data) {
        ModNetwork.sendTo(player, new SyncLorePacket(data.serializeNBT()));
        data.clearDirty();
    }

    private static void toast(ServerPlayer player, MissionToastPacket.Kind kind, Mission m) {
        ModNetwork.sendTo(player, new MissionToastPacket(kind, m.id()));
    }

    private MissionManager() {}

    /** 2.9.6: quantos aspectos da Árvore das Emoções já estão no nível 6 (a Vida dominada conta todos). */
    public static int arvore(net.minecraft.world.entity.player.Player p) {
        if (com.lanterna.vida.Emocoes.dominada(p)) return 7;
        int n = 0;
        for (String a : com.lanterna.vida.Emocoes.ASPECTOS) if (com.lanterna.vida.Emocoes.nivel(p, a) >= 6) n++;
        return n;
    }
}
