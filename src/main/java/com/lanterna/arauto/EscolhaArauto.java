package com.lanterna.arauto;

import com.lanterna.LanternaMod;
import com.lanterna.baterias.Tropa;
import com.lanterna.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * 1.8.1: quem tem mais de uma entidade escolhe com qual está agora (Alt+B, a barra das entidades à direita da barra de
 * itens). Os poderes (Alt+X, Alt+C) e a transformação (Alt+V) são os da entidade escolhida. Também guarda o tamanho da
 * forma de energia (de 0,25x a 8x), que todos os jogadores veem igual.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class EscolhaArauto {
    public static final float TAM_MIN = 0.25f, TAM_MAX = 8f;
    /** Modo de cada entidade para o cliente: 0 = bênção, 1 = Arauto à força, 2 = Arauto pela confiança. */
    public static final int BENCAO = 0, FORCA = 1, CONFIANCA = 2;

    /** As entidades que o jogador pode usar (as de que é Arauto e as bênçãos), na ordem das cores. */
    public static List<String> disponiveis(ServerPlayer p) {
        List<String> r = new ArrayList<>();
        for (Tropa t : Tropa.values())
            if (PoderesArauto.arautoDe(p, t.nome) || PoderesArauto.abencoado(p, t.nome)) r.add(t.nome);
        return r;
    }

    @Nullable
    public static String escolhida(ServerPlayer p) {
        String e = Arautos.tag(p).getString("escolhida");
        if (e.isEmpty()) return null;
        return PoderesArauto.arautoDe(p, e) || (Arautos.de(p).isEmpty() && PoderesArauto.abencoado(p, e)) ? e : null;
    }

    public static float tamanho(ServerPlayer p) {
        CompoundTag t = Arautos.tag(p);
        return t.contains("forma_tam") ? Mth.clamp(t.getFloat("forma_tam"), TAM_MIN, TAM_MAX) : 1f;
    }

    /**
     * 1.9.9: a Forma Cósmica. No espaço, quem ligou a opção (no Alt+B) fica do tamanho de 3 ou 4 planetas, conforme a
     * entidade (Íon, Parallax e o Ofidiano, as mais antigas e maiores, chegam a 4). Fora do espaço vale o tamanho normal.
     */
    public static boolean cosmico(ServerPlayer p) {
        return Arautos.tag(p).getBoolean("cosmico") && p.level().dimension().equals(com.lanterna.space.SpaceBodies.SPACE);
    }

    /** Quantos planetas (de uns 420 blocos de diâmetro) a criatura cósmica mede de altura. */
    public static int planetas(String tropa) { return "verde".equals(tropa) || "amarelo".equals(tropa) || "laranja".equals(tropa) ? 4 : 3; }

    /** O tamanho da forma de agora (verdadeira ou de energia), com a Forma Cósmica no espaço. */
    public static float tamanhoForma(ServerPlayer p, String tropa, boolean verdadeira) {
        if (cosmico(p)) return planetas(tropa) * 420f / CorpoDaForma.ALTURA;
        return tamanho(p) * (verdadeira ? FormaVerdadeira.TAM : 1f);
    }

    static int modo(ServerPlayer p, String e) {
        if (!PoderesArauto.arautoDe(p, e)) return BENCAO;
        return PoderesArauto.pelaConfianca(p, e) ? CONFIANCA : FORCA;
    }

    /** Escolhe a entidade (tropa vazia = não muda) e/ou o tamanho da forma (tamanho <= 0 = não muda). */
    public static void escolher(ServerPlayer p, String tropa, float tam) {
        CompoundTag t = Arautos.tag(p);
        if ("!cosmico".equals(tropa)) {
            boolean liga = !t.getBoolean("cosmico");
            t.putBoolean("cosmico", liga);
            p.displayClientMessage(Component.translatable(liga ? "arauto.lanterna.cosmico_liga" : "arauto.lanterna.cosmico_desliga").withStyle(ChatFormatting.LIGHT_PURPLE), true);
            reenviarForma(p);
            enviar(p);
            return;
        }
        if (!tropa.isEmpty() && disponiveis(p).contains(tropa)) {
            if (!PoderesArauto.arautoDe(p, tropa) && !Arautos.de(p).isEmpty()) {
                p.displayClientMessage(Component.translatable("arauto.lanterna.escolha_bencao").withStyle(ChatFormatting.GRAY), true);
            } else if (!tropa.equals(t.getString("escolhida"))) {
                t.putString("escolhida", tropa);
                Tropa tr = Arautos.tropa(tropa);
                p.displayClientMessage(Component.translatable("arauto.lanterna.escolhida", Arautos.entidade(tropa))
                        .withStyle(s -> s.withColor(tr == null ? 0xFFFFFF : tr.cor).withBold(true)), true);
                p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 0.8f);
            }
        }
        if (tam > 0) {
            float novo = Mth.clamp(tam, TAM_MIN, TAM_MAX);
            if (Math.abs(novo - tamanho(p)) > 0.001f) {
                t.putFloat("forma_tam", novo);
                reenviarForma(p);
            }
        }
        enviar(p);
    }

    /** Transformado, manda de novo a forma (o tamanho mudou, ou entrou/saiu do espaço). */
    static void reenviarForma(ServerPlayer p) {
        CompoundTag t = Arautos.tag(p);
        Tropa fv = Arautos.tropa(t.getString("verdadeira"));
        Tropa f = Arautos.tropa(t.getString("forma"));
        if (fv != null) PoderesArauto.enviarForma(p, fv.ordinal());
        else if (f != null) PoderesArauto.enviarForma(p, f.ordinal());
    }

    @SubscribeEvent
    public static void mundo(net.minecraftforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && Arautos.tag(p).getBoolean("cosmico")) reenviarForma(p);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 10 != 3) return;
        enviar(p);
    }

    /** O estado das entidades do jogador (para a barra e a tela de escolha). */
    static void enviar(ServerPlayer p) {
        List<String> l = disponiveis(p);
        CompoundTag t = Arautos.tag(p);
        boolean tinha = t.getBoolean("hud_entidades");
        if (l.isEmpty() && !tinha) return;
        if (l.isEmpty()) t.remove("hud_entidades"); else t.putBoolean("hud_entidades", true);
        int[] ids = new int[l.size()], modos = new int[l.size()], pcts = new int[l.size()];
        for (int i = 0; i < l.size(); i++) { Tropa tr = Arautos.tropa(l.get(i)); ids[i] = tr == null ? 0 : tr.ordinal(); modos[i] = modo(p, l.get(i)); pcts[i] = Math.round(PoderesArauto.fator(p, l.get(i)) * 100); }
        String esc = PoderesArauto.entidadeDe(p);
        Tropa te = Arautos.tropa(esc == null ? "" : esc), tf = Arautos.tropa(t.getString("forma"));
        long agora = p.serverLevel().getGameTime();
        // 1.9.0: transformado na forma verdadeira, os slots X, C e V mostram as esperas dos três poderes dela
        Tropa tv = Arautos.tropa(t.getString("verdadeira"));
        boolean v = tv != null;
        boolean pleno = esc != null && PoderesArauto.arautoDe(p, esc) && Arautos.dados(p).pleno(esc);
        ModNetwork.sendTo(p, new Estado(ids, modos, pcts, te == null ? -1 : te.ordinal(),
                (int) Math.max(0, t.getLong(v ? "v_espera1" : "espera1") - agora), (int) Math.max(0, t.getLong(v ? "v_espera2" : "espera2") - agora),
                (int) Math.max(0, t.getLong(v ? "v_espera3" : "espera_forma") - agora), tf == null ? -1 : tf.ordinal(),
                tf == null ? 0 : (int) Math.max(0, t.getLong("forma_ate") - agora), t.getBoolean("cosmico") ? -tamanho(p) : tamanho(p),
                (int) Math.max(0, t.getLong("espera_sentir") - agora), (int) Math.max(0, t.getLong("sentir_ate") - agora),
                tv == null ? -1 : tv.ordinal(), v ? (int) Math.max(0, t.getLong("verdadeira_ate") - agora) : 0,
                (int) Math.max(0, t.getLong("espera_verdadeira") - agora), pleno));
    }

    /** Cliente → servidor: escolher a entidade (vazio = não muda) e o tamanho (<= 0 = não muda). */
    public record Pedido(String tropa, float tamanho) {
        public static void encode(Pedido m, FriendlyByteBuf b) { b.writeUtf(m.tropa, 32); b.writeFloat(m.tamanho); }
        public static Pedido decode(FriendlyByteBuf b) { return new Pedido(b.readUtf(32), b.readFloat()); }
        public static void handle(Pedido m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null) escolher(p, m.tropa, m.tamanho);
            ctx.get().setPacketHandled(true);
        }
    }

    /** Servidor → cliente: as entidades (ordinal + modo), a escolhida, as esperas (ticks), a forma e o tamanho. */
    public record Estado(int[] ids, int[] modos, int[] pcts, int escolhida, int espera1, int espera2, int esperaForma, int forma, int formaFalta, float tamanho,
                         int esperaSentir, int sentirFalta, int verdadeira, int verdadeiraFalta, int esperaVerdadeira, boolean pleno) {
        public static void encode(Estado m, FriendlyByteBuf b) {
            b.writeVarIntArray(m.ids); b.writeVarIntArray(m.modos); b.writeVarIntArray(m.pcts); b.writeVarInt(m.escolhida + 1);
            b.writeVarInt(m.espera1); b.writeVarInt(m.espera2); b.writeVarInt(m.esperaForma); b.writeVarInt(m.forma + 1); b.writeVarInt(m.formaFalta);
            b.writeFloat(m.tamanho); b.writeVarInt(m.esperaSentir); b.writeVarInt(m.sentirFalta);
            b.writeVarInt(m.verdadeira + 1); b.writeVarInt(m.verdadeiraFalta); b.writeVarInt(m.esperaVerdadeira); b.writeBoolean(m.pleno);
        }
        public static Estado decode(FriendlyByteBuf b) {
            return new Estado(b.readVarIntArray(), b.readVarIntArray(), b.readVarIntArray(), b.readVarInt() - 1, b.readVarInt(), b.readVarInt(), b.readVarInt(),
                    b.readVarInt() - 1, b.readVarInt(), b.readFloat(), b.readVarInt(), b.readVarInt(),
                    b.readVarInt() - 1, b.readVarInt(), b.readVarInt(), b.readBoolean());
        }
        public static void handle(Estado m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.client.entidades.ArautoHud.receber(m));
            ctx.get().setPacketHandled(true);
        }
    }

    // ===================== o comando =====================

    /** /lantern arauto definir <jogador> <entidade> [confianca|forca]: faz o jogador Arauto da entidade (operador). */
    public static int definir(ServerPlayer p, String tropa, String modo) {
        Tropa tr = Arautos.tropa(tropa);
        if (tr == null) return 0;
        String m = ArautoDados.FORCA.equals(modo) ? ArautoDados.FORCA : ArautoDados.CONFIANCA;
        ArautoDados d = Arautos.dados(p);
        // se ela era de outro Arauto, passa para este (1.8.5: no teto do caminho; "pleno" = já passou pelas provas, 100%)
        float teto = ArautoDados.FORCA.equals(m) ? ArautoDados.TETO_FORCA : ArautoDados.TETO_CONFIANCA;
        d.libertar(tropa, p.getUUID(), p.getGameProfile().getName(), m, teto, teto, p.server.overworld().getGameTime());
        if ("pleno".equals(modo)) d.plenar(tropa);
        Arautos.tag(p).remove("tent_" + tropa);
        Arautos.tag(p).putString("escolhida", tropa);
        p.sendSystemMessage(Component.translatable("arauto.lanterna.definido", Arautos.entidade(tropa),
                Component.translatable("arauto.lanterna.modo." + m)).withStyle(s -> s.withColor(tr.cor).withBold(true)));
        com.lanterna.proibido.SetorProibido.enviar(p, false);
        enviar(p);
        return 1;
    }

    /** /lantern arauto remover <jogador> <entidade>: tira o vínculo (a entidade volta para a prisão). */
    public static int remover(ServerPlayer p, String tropa) {
        if (Arautos.tropa(tropa) == null || !PoderesArauto.arautoDe(p, tropa)) return 0;
        CompoundTag t = Arautos.tag(p);
        if (tropa.equals(t.getString("forma"))) PoderesArauto.terminarForma(p, tropa);
        Arautos.prender(p.server, tropa);
        if (tropa.equals(t.getString("escolhida"))) t.remove("escolhida");
        p.sendSystemMessage(Component.translatable("arauto.lanterna.removido", Arautos.entidade(tropa)).withStyle(ChatFormatting.GRAY));
        com.lanterna.proibido.SetorProibido.enviar(p, false);
        enviar(p);
        return 1;
    }

    private EscolhaArauto() {}
}
