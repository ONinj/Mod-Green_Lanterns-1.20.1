package com.lanterna.parallax;

import com.lanterna.LanternaMod;
import com.lanterna.baterias.Tropa;
import com.lanterna.emocao.Instabilidade;
import com.lanterna.fonte.FonteDados;
import com.lanterna.lore.PlanetLore;
import com.lanterna.mission.LoreData;
import com.lanterna.mission.MissionManager;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 2.9.0: o Parallax jogador como chefe final dos heróis (servidor misto).
 *
 * Quem escolheu "Dominar Tudo" vira O Parallax do servidor. Para os jogadores da linha do herói, a luta do
 * Capítulo 8 (O Confronto) deixa de ser contra o Dario:
 *  · com o Parallax ONLINE, o herói precisa encontrá-lo e derrotá-lo de verdade (PvP);
 *  · com ele OFFLINE, sobre Porto Celeste aparece o ECO dele (a skin dele, o nome dele, os poderes do Parallax).
 * As duas valem de verdade: o Parallax é derrotado, as Baterias que ele quebrou se refazem (as Tropas se reerguem)
 * e ele fica sabendo quando entrar. Ele não perde nada: continua o Parallax e pode quebrar as Baterias de novo,
 * sozinho (agachado 45 s junto à Bateria Central de outra Tropa). Mas a história não recomeça.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class EcoParallax {
    static final int QUEBRAR_SEG = 45;
    private static final Map<UUID, Integer> QUEBRANDO = new HashMap<>();

    /** Quem é o Parallax do servidor (salvo no mundo). */
    public static final class Dono extends SavedData {
        public UUID id;
        public String nome = "";
        public String skin = "", assinatura = "";
        /** Derrotado por um herói enquanto estava fora (avisar quando entrar). */
        public String derrotadoPor = "";
        /** 2.9.6: quem libertou o Parallax em Korugar (linha 2), até escolher a redenção. */
        public String liberto = "";

        static Dono get(MinecraftServer s) {
            return s.overworld().getDataStorage().computeIfAbsent(Dono::load, Dono::new, "lanterna_parallax_dono");
        }

        static Dono load(CompoundTag t) {
            Dono d = new Dono();
            if (t.hasUUID("id")) d.id = t.getUUID("id");
            d.nome = t.getString("nome");
            d.skin = t.getString("skin");
            d.assinatura = t.getString("assinatura");
            d.derrotadoPor = t.getString("derrotado");
            d.liberto = t.getString("liberto");
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag t) {
            if (id != null) t.putUUID("id", id);
            t.putString("nome", nome);
            t.putString("skin", skin);
            t.putString("assinatura", assinatura);
            t.putString("derrotado", derrotadoPor);
            t.putString("liberto", liberto);
            return t;
        }
    }

    /** 2.9.6: o nome do jogador que é o Parallax do servidor ("" = ainda é o Dario). */
    public static String nomeParallax(MinecraftServer s) {
        Dono d = Dono.get(s);
        return d.id != null ? d.nome : d.liberto;
    }

    public static void liberto(MinecraftServer s, String nome) {
        Dono d = Dono.get(s);
        d.liberto = nome;
        d.setDirty();
        Dominio.sync(s, null);
    }

    @Nullable
    public static Dono dono(MinecraftServer s) {
        Dono d = Dono.get(s);
        return d.id == null ? null : d;
    }

    /** Escolheu dominar: guarda quem é (e a skin, para o eco). */
    public static void registrar(ServerPlayer p) {
        Dono d = Dono.get(p.server);
        d.id = p.getUUID();
        d.nome = p.getGameProfile().getName();
        var tx = p.getGameProfile().getProperties().get("textures");
        if (!tx.isEmpty()) {
            var prop = tx.iterator().next();
            d.skin = prop.getValue();
            d.assinatura = prop.getSignature() == null ? "" : prop.getSignature();
        }
        d.derrotadoPor = "";
        d.setDirty();
        Dominio.sync(p.server, null);
    }

    /** Teste: um Parallax de mentira (offline). */
    public static void registrarTeste(MinecraftServer s, UUID id, String nome) {
        Dono d = Dono.get(s);
        d.id = id; d.nome = nome; d.skin = ""; d.assinatura = ""; d.derrotadoPor = "";
        d.setDirty();
        Dominio.sync(s, null);
    }

    @Nullable
    public static ServerPlayer online(MinecraftServer s) {
        Dono d = dono(s);
        return d == null ? null : s.getPlayerList().getPlayer(d.id);
    }

    /** O herói vai enfrentar o jogador (e não o Dario)? Nunca o próprio Parallax contra si. */
    public static boolean contraJogador(ServerPlayer heroi) {
        Dono d = dono(heroi.server);
        return d != null && !d.id.equals(heroi.getUUID());
    }

    /** Com o Parallax online: o herói precisa ir atrás dele. Devolve true se o Confronto normal não deve rodar. */
    public static boolean procurar(ServerPlayer heroi) {
        ServerPlayer alvo = online(heroi.server);
        if (alvo == null) return false;
        if (heroi.tickCount % 60 == 0) {
            Component onde = alvo.level() == heroi.level()
                    ? Component.translatable("eco.lanterna.distancia", (int) alvo.position().distanceTo(heroi.position()))
                    : Component.translatable("eco.lanterna.outro_mundo");
            heroi.displayClientMessage(Component.translatable("eco.lanterna.procure", alvo.getName(), onde).withStyle(ChatFormatting.GOLD), true);
        }
        if (heroi.tickCount % 1200 == 0)
            alvo.sendSystemMessage(Component.translatable("eco.lanterna.vem_ai", heroi.getName()).withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
        return true;
    }

    /** O Parallax (jogador ou eco) caiu diante de um herói. */
    public static void derrotado(ServerPlayer heroi, boolean eco) {
        MinecraftServer s = heroi.server;
        Dono d = dono(s);
        if (d == null) return;
        for (String t : Dominio.TROPAS) if (Dominio.quebrada(s, t)) Dominio.consertar(s, t);
        if (eco) { d.derrotadoPor = heroi.getGameProfile().getName(); d.setDirty(); }
        // o herói vence o Capítulo 8 e o Parallax já está arrancado (não há Dario para puxar)
        FonteDados.chamado(heroi, "parallax:confronto", 1);
        FonteDados.chamado(heroi, "parallax:arrancado", 1);
        LoreData ld = MissionManager.data(heroi);
        if (ld != null) { MissionManager.evaluate(heroi, ld); MissionManager.sync(heroi, ld); }
        for (ServerPlayer q : s.getPlayerList().getPlayers())
            q.sendSystemMessage(Component.translatable(eco ? "eco.lanterna.derrotado_eco" : "eco.lanterna.derrotado", d.nome, heroi.getName())
                    .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
        LanternaMod.LOGGER.info("Lanterna: o Parallax {} foi derrotado por {} ({})", d.nome, heroi.getGameProfile().getName(), eco ? "eco" : "em pessoa");
    }

    /** PvP: o herói no Capítulo 8 matou o Parallax jogador. */
    @SubscribeEvent
    public static void morte(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer morto) || !(e.getSource().getEntity() instanceof ServerPlayer heroi)) return;
        Dono d = dono(morto.server);
        if (d == null || !d.id.equals(morto.getUUID())) return;
        LoreData ld = MissionManager.data(heroi);
        if (ld == null || !ld.isActive("parallax_21")) return;
        derrotado(heroi, false);
    }

    @SubscribeEvent
    public static void entrou(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Dono d = dono(p.server);
        if (d == null || !d.id.equals(p.getUUID()) || d.derrotadoPor.isEmpty()) return;
        p.sendSystemMessage(Component.translatable("eco.lanterna.voce_perdeu", d.derrotadoPor).withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        p.sendSystemMessage(Component.translatable("eco.lanterna.pode_quebrar").withStyle(ChatFormatting.GOLD));
        d.derrotadoPor = "";
        d.setDirty();
    }

    /** O Parallax que dominou pode quebrar de novo uma Bateria Central reerguida: agachado 45 s junto a ela. */
    @SubscribeEvent
    public static void quebrarDeNovo(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 20 != 11) return;
        if (!Dominio.parallaxDominante(p)) return;
        var pl = PlanetLore.byDimension(p.level().dimension());
        Tropa t = pl == null ? null : Tropa.doPlaneta(pl);
        String id = t == null ? null : t.corps().id().getPath();
        boolean podeQuebrar = id != null && java.util.Arrays.asList(Dominio.TROPAS).contains(id) && !Dominio.quebrada(p.server, id)
                && Instabilidade.bateriaPerto(p, t) != null;
        if (!podeQuebrar) { QUEBRANDO.remove(p.getUUID()); return; }
        if (!p.isShiftKeyDown()) {
            QUEBRANDO.remove(p.getUUID());
            if (p.tickCount % 200 == 11) p.displayClientMessage(Component.translatable("eco.lanterna.dica_quebrar").withStyle(ChatFormatting.GOLD), true);
            return;
        }
        int seg = QUEBRANDO.merge(p.getUUID(), 1, Integer::sum);
        p.displayClientMessage(Component.translatable("eco.lanterna.quebrando", seg, QUEBRAR_SEG).withStyle(ChatFormatting.GOLD), true);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 0.6f, 0.5f + seg / 60f);
        if (seg < QUEBRAR_SEG) return;
        QUEBRANDO.remove(p.getUUID());
        Dominio.quebrar(p.server, id, true);
        for (ServerPlayer q : p.server.getPlayerList().getPlayers())
            q.sendSystemMessage(Component.translatable("eco.lanterna.quebrou_de_novo", p.getName(), Component.translatable("corps.lanterna." + id))
                    .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
    }

    private EcoParallax() {}
}
