package com.lanterna.saga;

import com.lanterna.LanternaMod;
import com.lanterna.capability.ModCapabilities;
import com.lanterna.capability.RingData;
import com.lanterna.fonte.FonteDados;
import com.lanterna.item.DormantRingItem;
import com.lanterna.lore.LoreItems;
import com.lanterna.mission.LoreData;
import com.lanterna.mission.Mission;
import com.lanterna.mission.MissionManager;
import com.lanterna.mission.Objective;
import com.lanterna.mission.Objective.Type;
import com.lanterna.necron.SagaNecron;
import com.lanterna.selection.SelectionManager;
import com.lanterna.terra.TerraSite;
import com.lanterna.tropa.Nivel;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * 2.2.0: a chegada de quem entra num servidor que já passou do começo da história.
 * 1) Aurora: o anel caído escolhe o jogador direto (sem a doutora, sem fragmentos, sem ritual);
 * 2) o juramento e os construtos: a linha curta da Tropa que já existe;
 * 3) o treino: "chegue ao nível X", de 10 em 10, com um tutorial de XP em cada missão (XP em dobro triplo até o mínimo);
 * 4) a entrada na saga: tudo o que vem antes conta como feito e ele entra no ponto em que o servidor está.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Chegada {
    public static final String TAG = "lanterna_chegada";
    public static final int COR = 0x7FD8FF;
    /** XP multiplicada enquanto o jogador está abaixo do nível do servidor. */
    public static final int MULT_XP = 3;

    public static boolean ativo(ServerPlayer p) { return p.getPersistentData().getBoolean(TAG); }

    public static boolean eDaChegada(String id) { return id.startsWith("chegada_"); }

    /** Chamado no lugar da Terra para quem é novo: true se a chegada começou. */
    public static boolean comecar(ServerPlayer p) {
        if (SagaServidor.ponto(p.server) < SagaServidor.FIM_INICIAL) return false;
        p.getPersistentData().putBoolean(TAG, true);
        MissionManager.start(p, "chegada_1");
        p.sendSystemMessage(Component.translatable("chegada.lanterna.boas_vindas",
                Component.translatable("chegada.lanterna.ponto." + SagaServidor.ponto(p.server)), SagaServidor.minimo(p.server))
                .withStyle(s -> s.withColor(COR)));
        LanternaMod.LOGGER.info("Lanterna: chegada de {} (servidor no ponto {})", p.getGameProfile().getName(), SagaServidor.ponto(p.server));
        return true;
    }

    /** XP: em triplo até o nível do servidor. */
    public static int xp(ServerPlayer p, int amount, int nivel) {
        return ativo(p) && nivel < SagaServidor.minimo(p.server) ? amount * MULT_XP : amount;
    }

    @Nullable
    public static Mission mission(String id) {
        if (id.equals("chegada_1")) {
            BlockPos c = TerraSite.centro;
            return new Mission(id, "principal", COR, List.of(Objective.of(Type.FONTE, "chegada:aurora", 1, "earth", c)),
                    () -> new ArrayList<>(List.of(new ItemStack(Items.BREAD, 8), new ItemStack(Items.TORCH, 16))), 30, null, null);
        }
        if (id.startsWith("chegada_nivel_")) {
            int n;
            try { n = Integer.parseInt(id.substring("chegada_nivel_".length())); } catch (NumberFormatException e) { return null; }
            List<Objective> o = new ArrayList<>();
            o.add(Objective.of(Type.LEVEL, "nivel", n, null, null));
            // da saga do Necron em diante: além do nível, provar a força em combate
            if (n > 150) o.add(Objective.of(Type.KILL, "qualquer", 30, null, null));
            return new Mission(id, "principal", COR, o,
                    () -> new ArrayList<>(List.of(new ItemStack(LoreItems.MERITO.get(), 1 + n / 50), new ItemStack(Items.GOLDEN_APPLE, 1 + n / 60))), 0, null, null);
        }
        return null;
    }

    /** O próximo passo da chegada (depois da linha da Tropa ou de um treino). null = entrou na saga. */
    @Nullable
    public static String proxima(ServerPlayer p) {
        LoreData d = MissionManager.data(p);
        if (d == null) return null;
        int nivel = Nivel.nivel(d.xp()), min = SagaServidor.minimo(p.server);
        if (nivel < min) return "chegada_nivel_" + Math.min(min, (nivel / 10 + 1) * 10);
        return entrar(p, d);
    }

    /** Chegou ao nível: entra na saga no ponto do servidor. Devolve a missão seguinte (ou null). */
    @Nullable
    static String entrar(ServerPlayer p, LoreData d) {
        p.getPersistentData().remove(TAG);
        int ponto = SagaServidor.ponto(p.server);
        p.sendSystemMessage(Component.translatable("chegada.lanterna.entrou", Component.translatable("chegada.lanterna.ponto." + ponto))
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        LanternaMod.LOGGER.info("Lanterna: {} entrou na saga do servidor (ponto {})", p.getGameProfile().getName(), ponto);
        if (ponto == SagaServidor.PARALLAX) {
            int cap = SagaServidor.capitulo(p.server);
            PularSaga.pular(p, cap == 0 ? "necron" : "parallax_cap" + cap);
            return null;
        }
        if (ponto == SagaServidor.NECRON) {
            // entra na saga do Necron já com o anel dividido (sem perder nível: ele já está no nível da saga)
            RingData r = ModCapabilities.get(p).orElse(null);
            var t = SagaNecron.tag(p);
            if (r != null && r.hasRing()) { t.putString("tropa", r.corps().getPath()); if (!t.contains("origem")) t.putString("origem", r.corps().getPath()); }
            t.putBoolean("dividido", true);
            t.putBoolean("nivel_cortado", true);
            t.putBoolean("visto", true);
            return null;   // a saga do Necron (SagaGrupo) entrega as missões do lado dos heróis
        }
        // saga inicial: segue a linha principal normal (o Caminho do Branco)
        RingData r = ModCapabilities.get(p).orElse(null);
        return MissionManager.nextPlanetLine(p, d, r != null && r.hasRing() ? r.corps() : null);
    }

    /** Ao concluir a primeira missão: o anel caído escolhe o jogador ali mesmo. */
    public static void aoConcluir(ServerPlayer p, Mission m) {
        if (!m.id().equals("chegada_1")) return;
        RingData r = ModCapabilities.get(p).orElse(null);
        if (r == null || r.hasRing() || r.isSelectionPending()) return;
        SelectionManager.startSelection(p, DormantRingItem.random(p.getRandom()).id(), "dormant");
        FonteDados.chamado(p, "terra:despertou", 1);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 20 != 7 || !ativo(p)) return;
        LoreData d = MissionManager.data(p);
        if (d == null || !d.isActive("chegada_1") || FonteDados.chamado(p, "chegada:aurora") > 0) return;
        BlockPos c = TerraSite.centro;
        // sem a Vila no mundo (mundo antigo): o anel chega onde o jogador estiver
        boolean chegou = c == null || (p.level().dimension() == Level.OVERWORLD && p.blockPosition().distSqr(c) < 24 * 24);
        if (!chegou) return;
        FonteDados.chamado(p, "chegada:aurora", 1);
        p.sendSystemMessage(Component.translatable("chegada.lanterna.anel").withStyle(s -> s.withColor(COR)));
        MissionManager.evaluate(p, d);
        MissionManager.sync(p, d);
    }

    private Chegada() {}
}
