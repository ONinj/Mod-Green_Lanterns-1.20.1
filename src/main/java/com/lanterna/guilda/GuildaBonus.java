package com.lanterna.guilda;

import com.lanterna.LanternaMod;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 2.13.3: o bônus da guilda. Quanto mais pontos de poder a guilda tem, mais forte fica quem está nela.
 * O líder recebe o bônus inteiro; os outros membros, 60% dele. Sair da guilda tira o bônus na hora.
 *
 * Teto em {@link #TETO} pontos (uns 10 planetas no máximo): líder +50 corações, +20% de dano e +20% de defesa.
 * A curva é a raiz quadrada da fração, para a primeira conquista já render algo (1 milhão de pontos = 32% do teto).
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class GuildaBonus {
    public static final long TETO = 10_000_000L;
    public static final double VIDA_MAX = 100.0;   // 50 corações
    public static final double DANO_MAX = 0.20, DEFESA_MAX = 0.20, MEMBRO = 0.60;
    private static final UUID VIDA = UUID.fromString("6f1c2a54-3b1e-4b8a-9d61-2c7a4e0b9f13");

    /** Cache do poder de cada guilda (o cálculo olha as máquinas de todos os planetas). */
    private static final Map<UUID, Long> PODER = new HashMap<>();
    /** O fator atual de cada jogador (0..1), para dano/defesa e para avisar quando muda. */
    private static final Map<UUID, Double> FATOR = new HashMap<>();

    /** Para o teste automático: fixa o poder de uma guilda até o próximo recálculo. */
    public static void fixar(UUID guilda, long pontos) { PODER.put(guilda, pontos); }

    public static double fracao(long pontos) {
        return Math.sqrt(Math.min(1.0, Math.max(0, pontos) / (double) TETO));
    }

    /** O fator do jogador: fração da guilda × (1 líder, 0,6 membro); 0 sem guilda. */
    public static double fator(MinecraftServer s, ServerPlayer p) {
        Guildas gs = Guildas.get(s);
        Guilda g = gs.daJogador(p.getUUID());
        if (g == null || g.npc) return 0;
        long pts = PODER.computeIfAbsent(g.id, k -> GuildaMenu.poder(s, gs, g));
        return fracao(pts) * (p.getUUID().equals(g.dono) ? 1.0 : MEMBRO);
    }

    public static double fatorAtual(ServerPlayer p) { return FATOR.getOrDefault(p.getUUID(), 0.0); }

    /** O texto do bônus (para o menu da guilda). */
    public static Component texto(double f) {
        return Component.translatable("guilda.lanterna.bonus", Math.round(VIDA_MAX * f / 2), Math.round(DANO_MAX * f * 100), Math.round(DEFESA_MAX * f * 100));
    }

    private static void aplicar(ServerPlayer p, double f) {
        AttributeInstance inst = p.getAttribute(Attributes.MAX_HEALTH);
        if (inst != null) {
            inst.removeModifier(VIDA);
            double v = Math.floor(VIDA_MAX * f / 2) * 2; // corações inteiros
            if (v > 0) inst.addPermanentModifier(new AttributeModifier(VIDA, "lanterna_guilda", v, AttributeModifier.Operation.ADDITION));
        }
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
        Double antes = FATOR.put(p.getUUID(), f);
        if (antes != null && Math.abs(antes - f) > 0.005) {
            p.sendSystemMessage(Component.translatable(f > 0 ? "guilda.lanterna.bonus.mudou" : "guilda.lanterna.bonus.perdeu", texto(f))
                    .withStyle(f > antes ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        MinecraftServer s = e.getServer();
        int t = s.getTickCount();
        if (t % 600 == 0) PODER.clear();          // recalcula o poder a cada 30 s
        if (t % 40 != 0) return;                   // revê os jogadores a cada 2 s (sair da guilda tira o bônus logo)
        for (ServerPlayer p : s.getPlayerList().getPlayers()) aplicar(p, fator(s, p));
    }

    @SubscribeEvent
    public static void entrou(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) { FATOR.remove(p.getUUID()); aplicar(p, fator(p.server, p)); FATOR.put(p.getUUID(), fator(p.server, p)); }
    }

    @SubscribeEvent
    public static void renasceu(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) { double f = fator(p.server, p); FATOR.remove(p.getUUID()); aplicar(p, f); p.setHealth(p.getMaxHealth()); }
    }

    @SubscribeEvent
    public static void saiu(PlayerEvent.PlayerLoggedOutEvent e) { FATOR.remove(e.getEntity().getUUID()); }

    @SubscribeEvent
    public static void dano(LivingHurtEvent e) {
        var s = e.getSource();
        if (s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (s.getEntity() instanceof ServerPlayer a && a != e.getEntity()) {
            double f = fatorAtual(a);
            if (f > 0) e.setAmount((float) (e.getAmount() * (1 + DANO_MAX * f)));
        }
        if (e.getEntity() instanceof ServerPlayer p && !s.is(DamageTypeTags.BYPASSES_ARMOR)) {
            double f = fatorAtual(p);
            if (f > 0) e.setAmount((float) (e.getAmount() * (1 - DEFESA_MAX * f)));
        }
    }

    private GuildaBonus() {}
}
