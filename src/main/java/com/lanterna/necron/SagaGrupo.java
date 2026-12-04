package com.lanterna.necron;

import com.lanterna.LanternaMod;
import com.lanterna.fonte.FonteDados;
import com.lanterna.mission.LoreData;
import com.lanterna.mission.Mission;
import com.lanterna.mission.MissionManager;
import com.lanterna.mission.Missions;
import com.lanterna.mission.Objective;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

/**
 * 1.0.3: a saga do Necron em multiplayer anda junta. Depois que ela começa no mundo, todos os jogadores fazem parte dela,
 * em dois lados: os heróis (linha do herói) e quem aceitou a Morte (linha corrompida). Dentro de cada lado:
 *  - as missões são as mesmas: a missão que um tem, todos recebem;
 *  - o que se faz no mundo conta para todos (fendas, âncoras, cercos, conversas, inimigos derrotados, a batalha...);
 *  - o que é de cada um continua de cada um: ir até um lugar ("os dois têm que ir"), usar os dois anéis, a cratera e
 *    o encontro com o Necron, a sombra (Espectro).
 * O estado do lado fica guardado no mundo, para quem entra depois (ou estava fora) alcançar os outros.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SagaGrupo {
    public static final String HEROI = "heroi", CORROMPIDO = "corrompido";
    /** Chaves de progresso que são de cada jogador (não passam para os outros). */
    private static final Set<String> PESSOAIS = Set.of("necron:dois", "necron:cratera", "necron:enfrentou", "necron:espectro");
    /** Objetivos contados que passam para todos (os de "estado", como ir a um lugar, continuam de cada um). */
    private static final Set<Objective.Type> CONTADOS = EnumSet.of(Objective.Type.TALK, Objective.Type.KILL, Objective.Type.CONSTRUCT,
            Objective.Type.DUMMY, Objective.Type.BOSS);

    /** A saga já começou neste mundo (alguém dividiu o Anel da Vida)? */
    public static boolean comecou(MinecraftServer s) {
        return SagaNecron.ryutPartida(s) || Dados.get(s).t.getBoolean("comecou");
    }

    public static void marcarComeco(MinecraftServer s) {
        Dados d = Dados.get(s);
        d.t.putBoolean("comecou", true);
        d.setDirty();
    }

    /** Jogadores de teste (FakePlayer) que contam como online nos autotestes. */
    public static final List<ServerPlayer> TESTE = new ArrayList<>();

    /** Todos os jogadores online (mais os de teste). */
    public static List<ServerPlayer> jogadores(MinecraftServer s) {
        if (TESTE.isEmpty()) return s.getPlayerList().getPlayers();
        List<ServerPlayer> l = new ArrayList<>(s.getPlayerList().getPlayers());
        for (ServerPlayer q : TESTE) if (!l.contains(q)) l.add(q);
        return l;
    }

    public static String lado(ServerPlayer p) { return Tentacao.corrompido(p) ? CORROMPIDO : HEROI; }

    /** As missões da saga que são compartilhadas por um lado (a sombra/Espectro é pessoal). */
    static boolean daSaga(String id, String lado) {
        if (!id.startsWith("necron_") || id.equals("necron_espectro")) return false;
        boolean corr = id.startsWith("necron_c");
        return lado.equals(CORROMPIDO) == corr;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        MinecraftServer s = e.getServer();
        if (s.getTickCount() % 20 != 13 || !comecou(s)) return;
        List<ServerPlayer> todos = jogadores(s);
        if (todos.isEmpty()) return;
        for (String lado : new String[]{HEROI, CORROMPIDO}) {
            List<ServerPlayer> membros = new ArrayList<>();
            for (ServerPlayer p : todos)
                // só entra quem já chegou na saga (dividiu o Anel da Vida); quem está na saga antiga segue a dele
                if (SagaNecron.dividido(p) && lado(p).equals(lado) && MissionManager.data(p) != null && !p.isSpectator()) membros.add(p);
            if (!membros.isEmpty()) sincronizar(s, lado, membros);
        }
    }

    private static void sincronizar(MinecraftServer s, String lado, List<ServerPlayer> membros) {
        Dados dd = Dados.get(s);
        CompoundTag l = dd.t.getCompound(lado);
        // 1) o que o lado tem: missões ativas (de qualquer um), contadores e chaves do mundo (o maior de todos)
        Set<String> ativas = new LinkedHashSet<>();
        ListTag la = l.getList("ativas", Tag.TAG_STRING);
        for (int i = 0; i < la.size(); i++) ativas.add(la.getString(i));
        CompoundTag cont = l.getCompound("cont").copy(), chaves = l.getCompound("chaves").copy();
        for (ServerPlayer p : membros) {
            LoreData d = MissionManager.data(p);
            for (String id : d.active().keySet()) if (daSaga(id, lado)) ativas.add(id);
            for (String id : ativas) {
                Mission m = Missions.get(id);
                if (m == null || !d.isActive(id)) continue;
                for (int i = 0; i < m.objectives().size(); i++) {
                    if (!CONTADOS.contains(m.objectives().get(i).type())) continue;
                    String k = id + "#" + i;
                    cont.putInt(k, Math.max(cont.getInt(k), d.progress(id, i)));
                }
            }
            // quem já concluiu uma missão do lado: o que era contado nela fica feito para todos
            for (String id : d.completed()) {
                if (!daSaga(id, lado)) continue;
                Mission m = Missions.get(id);
                if (m == null) continue;
                for (int i = 0; i < m.objectives().size(); i++)
                    if (CONTADOS.contains(m.objectives().get(i).type())) cont.putInt(id + "#" + i, m.objectives().get(i).count());
            }
            CompoundTag ch = FonteDados.tag(p).getCompound("chamado");
            for (String k : ch.getAllKeys()) {
                if (!k.startsWith("necron:") || PESSOAIS.contains(k)) continue;
                chaves.putInt(k, Math.max(chaves.getInt(k), ch.getInt(k)));
            }
        }
        // missões que todos os presentes já concluíram saem da lista do lado
        ativas.removeIf(id -> membros.stream().allMatch(p -> MissionManager.data(p).isDone(id)));
        // 2) aplica em cada um: recebe as missões que ainda não tem, os contadores e as chaves
        for (ServerPlayer p : membros) {
            LoreData d = MissionManager.data(p);
            boolean mudou = false;
            for (String id : ativas) {
                if (d.isDone(id) || d.isActive(id)) continue;
                MissionManager.start(p, id);
                mudou = true;
                LanternaMod.LOGGER.info("Lanterna: saga compartilhada ({}): {} recebeu a missão {}", lado, p.getGameProfile().getName(), id);
            }
            for (String id : ativas) {
                Mission m = Missions.get(id);
                if (m == null || !d.isActive(id)) continue;
                for (int i = 0; i < m.objectives().size(); i++) {
                    int v = cont.getInt(id + "#" + i);
                    if (v > d.progress(id, i)) { d.setProgress(id, i, Math.min(v, m.objectives().get(i).count())); mudou = true; }
                }
            }
            for (String k : chaves.getAllKeys()) {
                if (chaves.getInt(k) > FonteDados.chamado(p, k)) { FonteDados.chamado(p, k, chaves.getInt(k)); mudou = true; }
            }
            if (mudou) { MissionManager.evaluate(p, d); MissionManager.sync(p, d); }
        }
        // 3) guarda o lado no mundo (para quem entrar depois)
        ListTag nova = new ListTag();
        for (String id : ativas) nova.add(StringTag.valueOf(id));
        l.put("ativas", nova);
        l.put("cont", cont);
        l.put("chaves", chaves);
        dd.t.put(lado, l);
        dd.setDirty();
    }

    /** Zera o estado compartilhado (testes). */
    public static void zerar(MinecraftServer s) {
        Dados d = Dados.get(s);
        d.t.remove(HEROI); d.t.remove(CORROMPIDO); d.t.remove("comecou");
        d.setDirty();
    }

    static final class Dados extends SavedData {
        final CompoundTag t;
        Dados(CompoundTag t) { this.t = t; }
        static Dados get(MinecraftServer s) {
            return s.overworld().getDataStorage().computeIfAbsent(c -> new Dados(c.getCompound("G")), () -> new Dados(new CompoundTag()), "lanterna_saga_grupo");
        }
        @Override public CompoundTag save(CompoundTag c) { c.put("G", t); return c; }
    }

    private SagaGrupo() {}
}
