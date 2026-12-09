package com.lanterna.arauto;

import com.lanterna.LanternaMod;
import com.lanterna.baterias.Tropa;
import com.lanterna.proibido.EntidadesDimensao;
import com.lanterna.proibido.SetorProibido;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 2.1.0: a parte secreta. Depois de chegar a 100% e se transformar na Forma Verdadeira várias vezes, algo "quebra":
 * a entidade chama o Arauto e começam as provas da fusão (1: ir até ela na Dimensão; 2: ficar na Forma Verdadeira ao
 * lado dela; 3: lutar como um só). Fundidos, o Arauto É a entidade: a Forma Verdadeira não acaba mais sozinha.
 * Se o fundido for morto por outro jogador, a entidade se solta como um bebê, pequena, vagando no espaço, e quem
 * ficar perto dela por alguns segundos vira o novo Arauto, mas com ela quase sem energia (5%), que recarrega devagar
 * enquanto os poderes do Arauto (Alt+G) estão ligados.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Fusao {
    /** Quantas vezes na Forma Verdadeira (a 100%) até a quebra. Segredo: o jogo não mostra esse número. */
    public static final int VEZES = 7;
    /** Prova 2: segundos na Forma Verdadeira perto da entidade. */
    public static final int RITO = 45;
    /** Prova 3: criaturas hostis derrotadas na Forma Verdadeira. */
    public static final int LUTAS = 15;
    /** Bebê: segundos perto dele para pegá-lo. */
    public static final int ADOTAR = 3;

    private Fusao() {}

    public static boolean fundido(ServerPlayer p, String e) {
        return e != null && PoderesArauto.arautoDe(p, e) && Arautos.dados(p).fundido(e);
    }

    private static int cor(String e) { Tropa t = Arautos.tropa(e); return t == null ? 0xFFFFFF : t.cor; }

    /** Chamado quando a Forma Verdadeira começa. */
    static void transformou(ServerPlayer p, String e) {
        CompoundTag t = Arautos.tag(p);
        if (Arautos.dados(p).fundido(e) || t.getInt("fusao") > 0) return;
        int n = t.getInt("fusao_vezes") + 1;
        t.putInt("fusao_vezes", n);
        if (n < VEZES) return;
        // a quebra
        t.putInt("fusao", 1);
        ServerLevel l = p.serverLevel();
        l.playSound(null, p.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.5f, 0.5f);
        l.playSound(null, p.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.8f, 0.6f);
        Efeito.mandar(l, Efeito.ONDA, p.position(), cor(e), 20, 40);
        FormaVerdadeira.depois(60, () -> {
            if (!p.isAlive()) return;
            Arautos.fala(p, e, "fusao.lanterna.quebra.0");
            FormaVerdadeira.depois(80, () -> { if (p.isAlive()) Arautos.fala(p, e, "fusao.lanterna.quebra.1"); });
            FormaVerdadeira.depois(160, () -> { if (p.isAlive()) p.sendSystemMessage(Component.translatable("fusao.lanterna.etapa1", Arautos.entidade(e)).withStyle(s -> s.withColor(cor(e)))); });
        });
    }

    /** A Forma Verdadeira do fundido não acaba sozinha; ao desfazer, espera só 10 s. */
    static long espera(ServerPlayer p, String e) { return fundido(p, e) ? 10 * 20 : FormaVerdadeira.ESPERA; }

    @SubscribeEvent
    public static void servidor(TickEvent.ServerTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END) return;
        MinecraftServer s = ev.getServer();
        long agora = s.overworld().getGameTime();
        if (agora % 20 != 0) return;
        ArautoDados d = ArautoDados.get(s);
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            String e = PoderesArauto.entidadeDe(p);
            if (e == null || !PoderesArauto.arautoDe(p, e)) continue;
            // a entidade adotada recarrega enquanto os poderes estão ligados: +1 a cada 20 s (de 5 a 75, uns 23 min)
            if (d.recarga(e) && Arautos.tag(p).getBoolean("ativo") && agora % 400 == 0) {
                float pct = Math.min(d.teto(e), d.forca(e) + 1);
                d.forca(e, pct);
                if (pct >= d.teto(e)) {
                    d.recarregada(e);
                    p.sendSystemMessage(Component.translatable("fusao.lanterna.recarregada", Arautos.entidade(e)).withStyle(st -> st.withColor(cor(e)).withBold(true)));
                } else if (((int) pct) % 10 == 0)
                    p.displayClientMessage(Component.translatable("fusao.lanterna.recarga", Arautos.entidade(e), (int) pct, (int) d.teto(e)).withStyle(st -> st.withColor(cor(e))), true);
                EscolhaArauto.enviar(p);
            }
            int etapa = Arautos.tag(p).getInt("fusao");
            if (etapa == 1 || etapa == 2) provaPerto(p, e, etapa);
        }
    }

    /** Provas 1 e 2: perto da entidade na Dimensão. */
    private static void provaPerto(ServerPlayer p, String e, int etapa) {
        if (!p.level().dimension().equals(SetorProibido.ENTIDADES)) return;
        Tropa tr = Arautos.tropa(e);
        if (tr == null) return;
        Vec3 ent = EntidadesDimensao.maisPerto(p.server, tr, p.position(), etapa == 1 ? 48 : 96);
        if (ent == null) return;
        CompoundTag t = Arautos.tag(p);
        if (etapa == 1) {
            t.putInt("fusao", 2);
            t.putInt("fusao_t", 0);
            Arautos.fala(p, e, "fusao.lanterna.chegou");
            p.sendSystemMessage(Component.translatable("fusao.lanterna.etapa2", Arautos.entidade(e), RITO).withStyle(s -> s.withColor(cor(e))));
            return;
        }
        if (FormaVerdadeira.ativa(p) == null) return;
        int n = t.getInt("fusao_t") + 1;
        t.putInt("fusao_t", n);
        Efeito.mandar(p.serverLevel(), Efeito.ESPIRAL, p.position(), cor(e), 3, 20);
        p.displayClientMessage(Component.translatable("fusao.lanterna.rito_conta", n, RITO).withStyle(s -> s.withColor(cor(e))), true);
        if (n >= RITO) {
            t.putInt("fusao", 3);
            t.putInt("fusao_mortes", 0);
            Arautos.fala(p, e, "fusao.lanterna.rito");
            p.sendSystemMessage(Component.translatable("fusao.lanterna.etapa3", LUTAS).withStyle(s -> s.withColor(cor(e))));
        }
    }

    @SubscribeEvent
    public static void morte(LivingDeathEvent ev) {
        // prova 3: lutar como um só
        if (ev.getSource().getEntity() instanceof ServerPlayer p && ev.getEntity() instanceof Enemy && Arautos.tag(p).getInt("fusao") == 3) {
            String e = FormaVerdadeira.ativa(p);
            if (e != null) {
                CompoundTag t = Arautos.tag(p);
                int n = t.getInt("fusao_mortes") + 1;
                t.putInt("fusao_mortes", n);
                p.displayClientMessage(Component.translatable("fusao.lanterna.luta_conta", n, LUTAS).withStyle(s -> s.withColor(cor(e))), true);
                if (n >= LUTAS) fundir(p, e);
            }
        }
        // o fundido morto por outro jogador: a entidade se solta como um bebê
        if (ev.getEntity() instanceof ServerPlayer morto && ev.getSource().getEntity() instanceof ServerPlayer matador && matador != morto) {
            String e = PoderesArauto.entidadeDe(morto);
            if (fundido(morto, e)) soltarBebe(morto, matador, e);
        }
    }

    public static void fundir(ServerPlayer p, String e) {
        CompoundTag t = Arautos.tag(p);
        t.remove("fusao"); t.remove("fusao_t"); t.remove("fusao_mortes"); t.remove("fusao_vezes");
        Arautos.dados(p).fundir(e);
        ServerLevel l = p.serverLevel();
        Efeito.mandar(l, Efeito.ONDA, p.position(), cor(e), 30, 60);
        Efeito.mandar(l, Efeito.LUZ, p.position(), cor(e), 8, 60);
        l.playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 2f, 0.5f);
        l.playSound(null, p.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.2f, 0.7f);
        Arautos.fala(p, e, "fusao.lanterna.fundiu");
        p.sendSystemMessage(Component.translatable("fusao.lanterna.fundido", Arautos.entidade(e)).withStyle(s -> s.withColor(cor(e)).withBold(true)));
        // a Forma Verdadeira atual passa a não ter fim
        Arautos.tag(p).putLong("verdadeira_ate", Long.MAX_VALUE / 2);
        EscolhaArauto.enviar(p);
    }

    public static void soltarBebe(ServerPlayer morto, ServerPlayer matador, String e) {
        long agora = morto.server.overworld().getGameTime();
        CompoundTag t = Arautos.tag(morto);
        t.putBoolean("ativo", false);
        t.remove("fusao"); t.remove("fusao_vezes");
        Arautos.dados(morto).virarBebe(e, agora + 20 * 20);
        PoderesArauto.avisarAura(morto);
        morto.server.getPlayerList().broadcastSystemMessage(Component.translatable("fusao.lanterna.morte_todos",
                morto.getDisplayName(), matador.getDisplayName(), Arautos.entidade(e)).withStyle(s -> s.withColor(cor(e))), false);
        EscolhaArauto.enviar(morto);
    }

    /** Do giro das errantes (PoderesArauto.servidor, a cada 2 s): o bebê pode ser pego por quem ficar perto. */
    static void bebe(MinecraftServer s, Tropa tr, Vec3 v, ServerLevel espaco) {
        ArautoDados d = ArautoDados.get(s);
        for (ServerPlayer q : espaco.players()) {
            CompoundTag t = Arautos.tag(q);
            String k = "bebe_perto_" + tr.nome;
            if (q.isSpectator() || q.position().distanceTo(v) > 40) { t.remove(k); continue; }
            if (PoderesArauto.entidadeDe(q) != null) {
                if (!t.contains(k)) q.displayClientMessage(Component.translatable("fusao.lanterna.ja_tem").withStyle(ChatFormatting.GRAY), true);
                t.putInt(k, 0);
                continue;
            }
            int n = t.getInt(k) + 2;
            t.putInt(k, n);
            q.displayClientMessage(Component.translatable("fusao.lanterna.bebe_perto", Arautos.entidade(tr.nome)).withStyle(st -> st.withColor(tr.cor)), true);
            if (n >= ADOTAR) {
                t.remove(k);
                d.adotar(tr.nome, q.getUUID(), q.getGameProfile().getName(), s.overworld().getGameTime());
                espaco.playSound(null, q.blockPosition(), SoundEvents.ALLAY_ITEM_TAKEN, SoundSource.PLAYERS, 1.5f, 0.6f);
                Efeito.mandar(espaco, Efeito.ONDA, q.position(), tr.cor, 6, 30);
                q.sendSystemMessage(Component.translatable("fusao.lanterna.adotou", Arautos.entidade(tr.nome)).withStyle(st -> st.withColor(tr.cor).withBold(true)));
                EscolhaArauto.enviar(q);
                return;
            }
        }
    }
}
