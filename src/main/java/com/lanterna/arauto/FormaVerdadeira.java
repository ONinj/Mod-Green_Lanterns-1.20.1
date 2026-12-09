package com.lanterna.arauto;

import com.lanterna.LanternaMod;
import com.lanterna.baterias.Tropa;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * 1.9.0: a Forma Verdadeira (Alt+T): com 100% do poder (as provas na Dimensão), o Arauto vira a própria entidade, com
 * pele e animação, por 60 segundos (espera de 2 minutos). Fica muito mais forte (vida, dano, armadura, não é
 * empurrado), cada golpe acerta com um impacto de energia em volta, e Alt+X, Alt+C e Alt+V viram os três poderes que só
 * a forma verdadeira tem. A forma de energia (Alt+V fora dela) continua existindo, com espera de 15 s.
 * <p>
 * Parallax (medo): Grito do Pavor (cone que fere, deixa lento e espanta), Garras do Medo (avança e rompe o chão com
 * garras de cristal em volta) e Possessão (tentáculos prendem um alvo e bebem a vida dele por 5 s).
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class FormaVerdadeira {
    public static final int DURA = 60 * 20, ESPERA = 120 * 20;
    public static final int[] ESPERA_PODER = {0, 8 * 20, 14 * 20, 180 * 20};
    /** O tamanho da forma verdadeira (vezes o tamanho escolhido no Alt+B). */
    public static final float TAM = 2.2f;
    private static final UUID VIDA = UUID.fromString("6f1d7a52-3c1e-4a7b-9d1e-1a2b3c4d5e01"), DANO = UUID.fromString("6f1d7a52-3c1e-4a7b-9d1e-1a2b3c4d5e02"),
            ARMADURA = UUID.fromString("6f1d7a52-3c1e-4a7b-9d1e-1a2b3c4d5e03"), FIRME = UUID.fromString("6f1d7a52-3c1e-4a7b-9d1e-1a2b3c4d5e04");

    @org.jetbrains.annotations.Nullable
    public static String ativa(ServerPlayer p) {
        String v = Arautos.tag(p).getString("verdadeira");
        return v.isEmpty() ? null : v;
    }

    /** Alt+T. */
    public static void pedir(ServerPlayer p) {
        CompoundTag t = Arautos.tag(p);
        String e = PoderesArauto.entidadeDe(p);
        if (ativa(p) != null) { terminar(p); return; }
        if (e == null || !PoderesArauto.arautoDe(p, e)) {
            p.displayClientMessage(Component.translatable("arauto.lanterna.nao_arauto").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (!Arautos.dados(p).pleno(e)) {
            p.displayClientMessage(Component.translatable("verdadeira.lanterna.precisa_pleno", Arautos.entidade(e)).withStyle(ChatFormatting.GRAY), true);
            return;
        }
        long agora = p.serverLevel().getGameTime();
        long falta = t.getLong("espera_verdadeira") - agora;
        if (falta > 0) {
            p.displayClientMessage(Component.translatable("arauto.lanterna.espera", Component.translatable("verdadeira.lanterna.nome"), (falta + 19) / 20).withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (!t.getString("forma").isEmpty()) PoderesArauto.terminarForma(p, t.getString("forma"));
        t.putString("verdadeira", e);
        t.putLong("verdadeira_ate", agora + DURA);
        for (int i = 1; i <= 3; i++) t.remove("v_espera" + i);
        bonus(p, true);
        p.setHealth(p.getMaxHealth());
        Tropa tr = Arautos.tropa(e);
        int cor = tr == null ? 0xFFFFFF : tr.cor;
        ServerLevel l = p.serverLevel();
        Efeito.mandar(l, Efeito.ONDA, p.position(), cor, 12, 30);
        Efeito.mandar(l, Efeito.ESPINHOS, p.position(), cor, 4, 40);
        l.playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 1.6f, 0.7f);
        l.playSound(null, p.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.8f, 1.2f);
        Arautos.fala(p, e, "verdadeira.lanterna.fala." + e);
        p.sendSystemMessage(Component.translatable("verdadeira.lanterna.inicio", Arautos.entidade(e)).withStyle(s -> s.withColor(cor).withBold(true)));
        PoderesArauto.enviarForma(p, tr == null ? -1 : tr.ordinal());
        EscolhaArauto.enviar(p);
    }

    static void terminar(ServerPlayer p) {
        CompoundTag t = Arautos.tag(p);
        String e = t.getString("verdadeira");
        t.remove("verdadeira");
        t.putLong("espera_verdadeira", p.serverLevel().getGameTime() + ESPERA);
        bonus(p, false);
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
        Tropa tr = Arautos.tropa(e);
        Efeito.mandar(p.serverLevel(), Efeito.ONDA, p.position(), tr == null ? 0xFFFFFF : tr.cor, 6, 20);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1f, 0.6f);
        PoderesArauto.enviarForma(p, -1);
        EscolhaArauto.enviar(p);
    }

    private static void bonus(ServerPlayer p, boolean liga) {
        mod(p, Attributes.MAX_HEALTH, VIDA, 40, liga);
        mod(p, Attributes.ATTACK_DAMAGE, DANO, 14, liga);
        mod(p, Attributes.ARMOR, ARMADURA, 14, liga);
        mod(p, Attributes.KNOCKBACK_RESISTANCE, FIRME, 1, liga);
    }

    private static void mod(ServerPlayer p, Attribute a, UUID id, double v, boolean liga) {
        var at = p.getAttribute(a);
        if (at == null) return;
        at.removeModifier(id);
        if (liga) at.addTransientModifier(new AttributeModifier(id, "lanterna_forma_verdadeira", v, AttributeModifier.Operation.ADDITION));
    }

    /** Do tick do Arauto: acaba no tempo; enquanto dura, resistência e fogo não pegam, e não cai. */
    static void tick(ServerPlayer p) {
        String e = ativa(p);
        if (e == null) return;
        CompoundTag t = Arautos.tag(p);
        if (p.serverLevel().getGameTime() >= t.getLong("verdadeira_ate") || !PoderesArauto.arautoDe(p, e)) { terminar(p); return; }
        if (p.tickCount % 20 == 0) {
            bonus(p, true);   // depois de morrer/trocar de mundo os atributos voltam
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 1, true, false, true));
            p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 40, 0, true, false, true));
            p.fallDistance = 0;
        }
    }

    // ===================== os três poderes da forma verdadeira =====================

    /** Alt+X/C/V transformado. */
    public static void poder(ServerPlayer p, String e, int n) {
        CompoundTag t = Arautos.tag(p);
        long agora = p.serverLevel().getGameTime();
        long falta = t.getLong("v_espera" + n) - agora;
        if (falta > 0) {
            p.displayClientMessage(Component.translatable("arauto.lanterna.espera", Component.translatable("verdadeira.lanterna.poder." + e + "." + n), (falta + 19) / 20).withStyle(ChatFormatting.GRAY), true);
            return;
        }
        t.putLong("v_espera" + n, agora + ESPERA_PODER[n]);
        Tropa tr = Arautos.tropa(e);
        int cor = tr == null ? 0xFFFFFF : tr.cor;
        ServerLevel l = p.serverLevel();
        p.displayClientMessage(Component.translatable("verdadeira.lanterna.poder." + e + "." + n).withStyle(s -> s.withColor(cor).withBold(true)), true);
        PoderesArauto.acaoForma(p, n == 2 ? 2 : 1);
        switch (n) {
            case 1 -> grito(p, l, cor, 16, 18);
            case 2 -> garras(p, l, cor);
            default -> possessao(p, l, cor);
        }
        EscolhaArauto.enviar(p);
    }

    /** Grito do Pavor: um cone de 16 blocos na frente; fere, deixa lento e fraco, e quem é mob foge. */
    public static void grito(LivingEntity quem, ServerLevel l, int cor, double alcance, float dano) {
        Vec3 olho = quem.getEyePosition(), olhar = quem.getLookAngle();
        Efeito.mandar(l, Efeito.GRITO, olho.subtract(0, 0.3, 0), olhar, cor, (float) alcance, 26, -1, -1);
        for (LivingEntity m : l.getEntitiesOfClass(LivingEntity.class, quem.getBoundingBox().inflate(alcance), x -> x != quem && x.isAlive())) {
            Vec3 d = m.position().add(0, m.getBbHeight() / 2, 0).subtract(olho);
            if (d.length() > alcance || d.normalize().dot(olhar) < 0.55) continue;
            m.hurt(l.damageSources().indirectMagic(quem, quem), dano);
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 2));
            m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 1));
            m.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0));
            Vec3 emp = d.normalize().scale(1.4);
            m.push(emp.x, 0.35, emp.z);
            m.hurtMarked = true;
            if (m instanceof Mob mob && !(quem instanceof Mob)) mob.setTarget(null);
        }
        l.playSound(null, quem.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 1.4f, 0.8f);
        l.playSound(null, quem.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 1f, 1.3f);
    }

    /** Garras do Medo: avança e, ao pousar, garras rompem o chão em volta (dois anéis). */
    private static void garras(ServerPlayer p, ServerLevel l, int cor) {
        Vec3 f = p.getLookAngle().multiply(1, 0, 1).normalize().scale(1.6);
        p.push(f.x, 0.55, f.z);
        p.hurtMarked = true;
        l.playSound(null, p.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 1.2f, 0.6f);
        depois(10, () -> rasgar(p, l, cor, 7, 24));
    }

    /** As garras rompendo o chão em volta de quem (usado também pela Sombra). */
    public static void rasgar(LivingEntity quem, ServerLevel l, int cor, float raio, float dano) {
        if (!quem.isAlive()) return;
        Vec3 c = chao(l, quem.position());
        Efeito.mandar(l, Efeito.ESPINHOS, c, cor, raio, 40);
        Efeito.mandar(l, Efeito.ONDA, c, cor, raio + 2, 22);
        for (LivingEntity m : l.getEntitiesOfClass(LivingEntity.class, quem.getBoundingBox().inflate(raio + 1, 3, raio + 1), x -> x != quem && x.isAlive())) {
            if (m.distanceToSqr(quem) > (raio + 1) * (raio + 1)) continue;
            m.hurt(l.damageSources().indirectMagic(quem, quem), dano);
            m.push(0, 0.9, 0);
            m.hurtMarked = true;
        }
        l.playSound(null, quem.blockPosition(), SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.HOSTILE, 1.5f, 0.5f);
        l.playSound(null, quem.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 2f, 0.6f);
    }

    /** Possessão: tentáculos prendem o alvo mirado (até 24 blocos) e bebem a vida dele por 5 s. */
    private static void possessao(ServerPlayer p, ServerLevel l, int cor) {
        LivingEntity alvo = PoderesArauto.mirado(p, 24);
        if (alvo == null) {
            p.displayClientMessage(Component.translatable("arauto.lanterna.sem_alvo").withStyle(ChatFormatting.GRAY), true);
            Arautos.tag(p).putLong("v_espera3", 0);
            return;
        }
        // 1.9.1: os tentáculos agarram e, ao encostar, o Arauto entra no corpo do alvo (jogador ou mob)
        String e = ativa(p);
        prender(p, alvo, l, cor, 12, 0, false);
        Arautos.tag(p).putLong("v_espera3", l.getGameTime() + Possessao.DURA + Possessao.ESPERA);
        depois(12, () -> {
            boolean ok = p.isAlive() && alvo.isAlive() && alvo.distanceToSqr(p) <= 30 * 30 && Possessao.comecar(p, alvo, e == null ? "amarelo" : e, cor);
            com.lanterna.LanternaMod.LOGGER.debug("Possessão de {} em {}: {}", p.getName().getString(), alvo.getName().getString(), ok);
            if (!ok) {
                Arautos.tag(p).putLong("v_espera3", l.getGameTime() + 20 * 20);
                EscolhaArauto.enviar(p);
            }
        });
    }

    /** Prende o alvo com tentáculos por "ticks"; a cada meio segundo tira "dano" e (se cura) devolve a quem prendeu. */
    public static void prender(LivingEntity quem, LivingEntity alvo, ServerLevel l, int cor, int ticks, float dano, boolean cura) {
        Efeito.mandar(l, Efeito.CORRENTES, alvo.position(), Vec3.ZERO, cor, 1f, ticks, quem.getId(), alvo.getId());
        l.playSound(null, alvo.blockPosition(), SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.HOSTILE, 1.2f, 0.7f);
        for (int k = 10; k <= ticks; k += 10) depois(k, () -> {
            if (!alvo.isAlive() || !quem.isAlive() || alvo.distanceToSqr(quem) > 40 * 40) return;
            alvo.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 15, 6));
            alvo.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 15, 1));
            if (dano > 0 && alvo.hurt(l.damageSources().indirectMagic(quem, quem), dano) && cura) quem.heal(dano * 0.6f);
        });
    }

    static Vec3 chao(ServerLevel l, Vec3 v) {
        var b = net.minecraft.core.BlockPos.containing(v);
        for (int i = 0; i < 6 && l.getBlockState(b.below()).isAir(); i++) b = b.below();
        return new Vec3(v.x, b.getY(), v.z);
    }

    // ===================== o golpe transformado =====================

    /** Morreu na Forma Verdadeira: ela acaba (a espera continua contando). */
    @SubscribeEvent
    public static void morte(net.minecraftforge.event.entity.living.LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && !Arautos.tag(p).getString("verdadeira").isEmpty()) terminar(p);
    }

    @SubscribeEvent
    public static void golpe(LivingHurtEvent e) {
        if (!(e.getSource().getDirectEntity() instanceof ServerPlayer p) || ativa(p) == null || e.getSource().is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE)) return;
        if (!e.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)) return;
        Tropa tr = Arautos.tropa(ativa(p));
        int cor = tr == null ? 0xFFFFFF : tr.cor;
        ServerLevel l = p.serverLevel();
        LivingEntity alvo = e.getEntity();
        Efeito.mandar(l, Efeito.IMPACTO, alvo.position(), cor, 3.5f, 14);
        PoderesArauto.acaoForma(p, 2);
        // o impacto atinge quem está em volta do alvo
        for (LivingEntity m : l.getEntitiesOfClass(LivingEntity.class, alvo.getBoundingBox().inflate(3), x -> x != p && x != alvo && x.isAlive()))
            m.hurt(l.damageSources().indirectMagic(p, p), 6);
        Vec3 d = alvo.position().subtract(p.position()).multiply(1, 0, 1).normalize();
        alvo.push(d.x * 1.2, 0.4, d.z * 1.2);
        alvo.hurtMarked = true;
        l.playSound(null, alvo.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.5f, 1.4f);
    }

    // ===================== tarefas para daqui a pouco =====================

    private record Tarefa(long quando, Runnable r) {}
    private static final List<Tarefa> TAREFAS = new ArrayList<>();
    private static long relogio;

    public static void depois(int ticks, Runnable r) { TAREFAS.add(new Tarefa(relogio + ticks, r)); }

    @SubscribeEvent
    public static void servidor(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        relogio++;
        if (TAREFAS.isEmpty()) return;
        List<Tarefa> agora = new ArrayList<>();
        for (Iterator<Tarefa> it = TAREFAS.iterator(); it.hasNext(); ) { Tarefa t = it.next(); if (t.quando <= relogio) { agora.add(t); it.remove(); } }
        for (Tarefa t : agora) {
            try { t.r.run(); } catch (Exception ex) { LanternaMod.LOGGER.error("Lanterna: erro num poder da forma verdadeira", ex); }
        }
    }

    private FormaVerdadeira() {}
}
