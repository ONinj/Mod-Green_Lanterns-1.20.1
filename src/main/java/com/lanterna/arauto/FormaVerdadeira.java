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
import net.minecraft.world.phys.AABB;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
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
        t.putLong("v_espera" + n, agora + espera(e, n));
        Tropa tr = Arautos.tropa(e);
        int cor = tr == null ? 0xFFFFFF : tr.cor;
        ServerLevel l = p.serverLevel();
        p.displayClientMessage(Component.translatable("verdadeira.lanterna.poder." + e + "." + n).withStyle(s -> s.withColor(cor).withBold(true)), true);
        PoderesArauto.acaoForma(p, n == 2 ? 2 : 1);
        if (e.equals("azul")) {
            switch (n) {
                case 1 -> luz(p, l, cor, 12, 8);
                case 2 -> escudo(p, l, cor, 7, 200);
                default -> sobrecarga(p, l, cor, 24, 400);
            }
        } else if (e.equals("laranja")) {
            switch (n) {
                case 1 -> roubo(p, l, cor, 14, 6);
                case 2 -> constricao(p, l, cor, 9, 100);
                default -> exercito(p, l, cor, 4, 400);
            }
        } else if (e.equals("vermelho")) {
            switch (n) {
                case 1 -> vomito(p, l, cor, 14, 6);
                case 2 -> investida(p, l, cor, 22);
                default -> contagio(p, l, cor, 16, 200);
            }
        } else switch (n) {
            case 1 -> grito(p, l, cor, 16, 18);
            case 2 -> garras(p, l, cor);
            default -> possessao(p, l, cor);
        }
        EscolhaArauto.enviar(p);
    }

    /** A espera de cada poder da Forma Verdadeira, por entidade. */
    public static int espera(String e, int n) {
        if ("vermelho".equals(e)) return new int[]{0, 8 * 20, 12 * 20, 35 * 20}[n];
        if ("laranja".equals(e)) return new int[]{0, 10 * 20, 16 * 20, 60 * 20}[n];
        if ("azul".equals(e)) return new int[]{0, 10 * 20, 25 * 20, 60 * 20}[n];
        return ESPERA_PODER[n];
    }

    // ===================== Adara (a Esperança) =====================

    /** Quem é aliado de quem usa o poder: para um jogador, os outros jogadores e os bichos mansos; para o chefe, só ele mesmo. */
    static boolean aliado(LivingEntity quem, LivingEntity x) {
        if (x == quem) return true;
        if (quem instanceof Mob) return false;
        return x instanceof net.minecraft.world.entity.player.Player || !(x instanceof net.minecraft.world.entity.monster.Enemy) && !(x instanceof Mob mm && mm.getTarget() == quem);
    }

    static boolean inimigo(LivingEntity quem, LivingEntity x) {
        if (x == quem || x.getTags().contains(AVATAR)) return false;
        if (quem instanceof Mob) return x instanceof net.minecraft.world.entity.player.Player;
        return x instanceof net.minecraft.world.entity.monster.Enemy || x instanceof Mob mm && mm.getTarget() == quem;
    }

    /**
     * Luz da Esperança: como os Lanternas Azuis, Adara cura. Uma coluna de luz azul desce do céu sobre quem usa; os aliados
     * em volta saram (8 de vida e regeneração) e perdem os efeitos ruins, e a mesma luz queima os inimigos.
     */
    public static void luz(LivingEntity quem, ServerLevel l, int cor, float raio, float dano) {
        Vec3 c = chao(l, quem.position());
        Efeito.mandar(l, Efeito.LUZ, c, Vec3.ZERO, cor, raio, 40, quem.getId(), -1);
        l.playSound(null, quem.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.6f, 1.3f);
        l.playSound(null, quem.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.6f, 0.8f);
        depois(8, () -> {
            for (LivingEntity m : l.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(raio, 6, raio), LivingEntity::isAlive)) {
                if (m.position().distanceTo(c) > raio + 1) continue;
                if (aliado(quem, m)) {
                    m.heal(quem instanceof Mob ? 20 : 8);
                    m.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
                    for (var ef : new ArrayList<>(m.getActiveEffects())) if (ef.getEffect().getCategory() == net.minecraft.world.effect.MobEffectCategory.HARMFUL) m.removeEffect(ef.getEffect());
                    Efeito.mandar(l, Efeito.IMPACTO, m.position(), cor, 1.2f, 16);
                } else if (inimigo(quem, m)) {
                    m.hurt(l.damageSources().indirectMagic(quem, quem), m.isInvertedHealAndHarm() ? dano * 1.5f : dano);
                    m.setSecondsOnFire(2);
                    Efeito.mandar(l, Efeito.IMPACTO, m.position(), cor, 1.8f, 12);
                }
            }
        });
    }

    /**
     * Escudo da Esperança: uma cúpula de energia azul em volta de quem usa, por 10 s. Inimigos são empurrados para fora,
     * flechas e bolas de fogo se desfazem na parede, e quem está dentro fica resistente.
     */
    public static void escudo(LivingEntity quem, ServerLevel l, int cor, float raio, int ticks) {
        Vec3 c = chao(l, quem.position());
        Efeito.mandar(l, Efeito.DOMO, c, Vec3.ZERO, cor, raio, ticks, -1, -1);
        l.playSound(null, quem.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.6f, 1.2f);
        for (int k = 0; k <= ticks; k += 2) { int kk = k; depois(k, () -> {
            AABB caixa = new AABB(c, c).inflate(raio + 1.5, raio + 1.5, raio + 1.5);
            for (Entity x : l.getEntities((Entity) null, caixa, x -> x instanceof net.minecraft.world.entity.projectile.Projectile)) {
                if (x.position().distanceTo(c) < raio + 1.2 && ((net.minecraft.world.entity.projectile.Projectile) x).getOwner() != quem) {
                    Efeito.mandar(l, Efeito.IMPACTO, x.position(), cor, 0.8f, 8);
                    x.discard();
                }
            }
            for (LivingEntity m : l.getEntitiesOfClass(LivingEntity.class, caixa, LivingEntity::isAlive)) {
                Vec3 d = m.position().subtract(c);
                if (d.length() > raio + 0.5) continue;
                if (aliado(quem, m)) { if (kk % 20 == 0) m.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 30, 1)); }
                else if (inimigo(quem, m)) {
                    Vec3 v = d.multiply(1, 0, 1).lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : d.multiply(1, 0, 1).normalize();
                    m.setDeltaMovement(v.x * 0.9, 0.35, v.z * 0.9); m.hurtMarked = true;
                    if (kk % 20 == 0) m.hurt(l.damageSources().indirectMagic(quem, quem), 3f);
                }
            }
            if (kk % 40 == 0) l.playSound(null, BlockPos.containing(c), SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 1.2f, 1.4f);
        }); }
    }

    /**
     * Tudo Ficará Bem: nos quadrinhos, a esperança azul sobrecarrega os anéis verdes e apaga a fúria vermelha. Uma onda de
     * luz sai de quem usa: os aliados (até 24 blocos) ganham força, velocidade e resistência por 20 s e os anéis voltam
     * cheios; os inimigos em volta perdem a vontade de lutar (esquecem o alvo, ficam fracos e lentos).
     */
    public static void sobrecarga(LivingEntity quem, ServerLevel l, int cor, float raio, int ticks) {
        Vec3 c = chao(l, quem.position());
        Efeito.mandar(l, Efeito.ONDA, c, cor, raio, 30);
        Efeito.mandar(l, Efeito.LUZ, c, Vec3.ZERO, cor, 4, 30, quem.getId(), -1);
        l.playSound(null, quem.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.2f, 1.3f);
        for (LivingEntity m : l.getEntitiesOfClass(LivingEntity.class, quem.getBoundingBox().inflate(raio), LivingEntity::isAlive)) {
            if (m.distanceTo(quem) > raio) continue;
            if (aliado(quem, m)) {
                m.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, ticks, 1));
                m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, 1));
                m.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, ticks, 0));
                if (m instanceof ServerPlayer sp) com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> {
                    if (r.hasRing()) com.lanterna.power.RingPowers.setCharge(sp, r, r.maxCharge());
                });
                Efeito.mandar(l, Efeito.LUZ, m.position(), Vec3.ZERO, cor, 1.2f, 30, m.getId(), -1);
            } else if (inimigo(quem, m) && m.distanceTo(quem) < raio * 0.7) {
                if (m instanceof Mob mm) mm.setTarget(null);
                m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks / 2, 2));
                m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks / 2, 1));
                m.removeEffect(MobEffects.DAMAGE_BOOST);
                Efeito.mandar(l, Efeito.IMPACTO, m.position(), cor, 1.4f, 14);
            }
        }
    }

    // ===================== o Ofidiano (a Cobiça) =====================

    /**
     * Roubo da Cobiça: o Ofidiano é a avareza, a serpente que quer tudo para si. Fios de energia laranja saem de quem
     * está na frente (até 14 blocos) e trazem para você o que eles têm: a vida (cura), a força (absorção) e os efeitos
     * bons (que passam deles para você).
     */
    public static void roubo(LivingEntity quem, ServerLevel l, int cor, double alcance, float dano) {
        Vec3 olho = quem.getEyePosition(), olhar = quem.getLookAngle();
        l.playSound(null, quem.blockPosition(), SoundEvents.EVOKER_PREPARE_WOLOLO, SoundSource.HOSTILE, 1.4f, 0.6f);
        int n = 0;
        for (LivingEntity m : l.getEntitiesOfClass(LivingEntity.class, quem.getBoundingBox().inflate(alcance), x -> x != quem && x.isAlive())) {
            Vec3 d = m.position().add(0, m.getBbHeight() / 2, 0).subtract(olho);
            if (d.length() > alcance || d.normalize().dot(olhar) < 0.5 || ++n > 6) continue;
            Efeito.mandar(l, Efeito.CORRENTES, m.position(), Vec3.ZERO, cor, 0.6f, 40, m.getId(), quem.getId());
            for (var ef : new ArrayList<>(m.getActiveEffects())) {
                if (!ef.getEffect().isBeneficial()) continue;
                quem.addEffect(new MobEffectInstance(ef));
                m.removeEffect(ef.getEffect());
            }
            depois(10, () -> {
                if (!m.isAlive() || !quem.isAlive()) return;
                if (m.hurt(l.damageSources().indirectMagic(quem, quem), dano)) {
                    quem.heal(dano * 0.7f);
                    quem.setAbsorptionAmount(Math.min(20, quem.getAbsorptionAmount() + dano * 0.5f));
                }
                Efeito.mandar(l, Efeito.IMPACTO, m.position(), cor, 1.6f, 10);
            });
        }
    }

    /** Constrição: anéis de serpente se fecham em volta de um ponto na frente; puxam todo mundo para o meio e apertam por 5 s. */
    public static void constricao(LivingEntity quem, ServerLevel l, int cor, float raio, int ticks) {
        Vec3 c = chao(l, quem.position().add(quem.getLookAngle().multiply(1, 0, 1).normalize().scale(raio + 2)));
        Efeito.mandar(l, Efeito.ESPIRAL, c, Vec3.ZERO, cor, raio, ticks, -1, -1);
        l.playSound(null, BlockPos.containing(c), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 1f, 1.4f);
        for (int k = 0; k <= ticks; k += 5) { int kk = k; depois(k, () -> {
            float r = raio * (1f - 0.55f * kk / ticks);
            for (LivingEntity m : l.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(raio + 1, 4, raio + 1), x -> x != quem && x.isAlive())) {
                Vec3 d = c.subtract(m.position()).multiply(1, 0, 1);
                if (d.length() > raio + 1) continue;
                if (d.length() > r * 0.4) { Vec3 v = d.normalize().scale(0.35); m.setDeltaMovement(v.x, Math.min(0.1, m.getDeltaMovement().y), v.z); m.hurtMarked = true; }
                if (kk % 20 == 0) m.hurt(l.damageSources().indirectMagic(quem, quem), 4f);
                m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 3));
            }
        }); }
    }

    /**
     * Exército da Avareza: nos quadrinhos, quem a cobiça devora vira um soldado de luz laranja a serviço dela. Saem
     * quatro serpentes do Ofidiano que caçam os inimigos em volta por 20 s (e somem quando o tempo acaba).
     */
    public static void exercito(LivingEntity quem, ServerLevel l, int cor, int quantos, int ticks) {
        l.playSound(null, quem.blockPosition(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 1.5f, 0.7f);
        Efeito.mandar(l, Efeito.ONDA, chao(l, quem.position()), cor, 6, 24);
        for (int i = 0; i < quantos; i++) {
            var v = net.minecraft.world.entity.EntityType.VEX.create(l);
            if (v == null) continue;
            double a = i * Math.PI * 2 / quantos;
            v.moveTo(quem.getX() + Math.cos(a) * 2, quem.getY() + 2, quem.getZ() + Math.sin(a) * 2, quem.getYRot(), 0);
            if (quem instanceof Mob dono) v.setOwner(dono);
            v.setLimitedLife(ticks);
            v.addTag(AVATAR);
            v.addTag(AVATAR + ":" + quem.getUUID());
            v.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, net.minecraft.world.item.ItemStack.EMPTY);
            l.addFreshEntity(v);
            Corpo.mandar(v, Tropa.LARANJA.ordinal(), 0.035f, 1);
        }
    }

    public static final String AVATAR = "lanterna_avatar";

    /** Os soldados da cobiça: atacam quem está perto do dono (nunca o dono) e mantêm o corpo de serpente para quem vê. */
    @SubscribeEvent
    public static void avatares(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.getServer().getTickCount() % 10 != 3) return;
        for (ServerLevel l : e.getServer().getAllLevels()) {
            for (var ent : l.getAllEntities()) {
                if (!(ent instanceof net.minecraft.world.entity.monster.Vex v) || !v.getTags().contains(AVATAR)) continue;
                java.util.UUID dono = null;
                for (String t : v.getTags()) if (t.startsWith(AVATAR + ":")) { try { dono = java.util.UUID.fromString(t.substring(AVATAR.length() + 1)); } catch (Exception ignored) {} }
                Entity d = dono == null ? null : l.getEntity(dono);
                if (!(d instanceof LivingEntity de) || !de.isAlive()) { v.discard(); continue; }
                if (v.tickCount % 40 < 10) Corpo.mandar(v, Tropa.LARANJA.ordinal(), 0.035f, 0);
                var alvo = v.getTarget();
                if (alvo == null || !alvo.isAlive() || alvo == de || alvo.getTags().contains(AVATAR)) {
                    LivingEntity melhor = null; double md = 24 * 24;
                    for (LivingEntity m : l.getEntitiesOfClass(LivingEntity.class, de.getBoundingBox().inflate(20), x -> x != de && x.isAlive() && !x.getTags().contains(AVATAR)
                            && (de instanceof Mob ? x instanceof net.minecraft.world.entity.player.Player : x instanceof net.minecraft.world.entity.monster.Enemy || x instanceof net.minecraft.world.entity.player.Player && x != de))) {
                        double dd = m.distanceToSqr(de);
                        if (dd < md) { md = dd; melhor = m; }
                    }
                    v.setTarget(melhor);
                    if (melhor == null && v.distanceToSqr(de) > 36) v.getMoveControl().setWantedPosition(de.getX(), de.getY() + 2, de.getZ(), 1.0);
                }
            }
        }
    }

    /** Os soldados nunca machucam o dono. */
    @SubscribeEvent
    public static void avatarFiel(net.minecraftforge.event.entity.living.LivingAttackEvent e) {
        if (e.getSource().getEntity() instanceof net.minecraft.world.entity.monster.Vex v && v.getTags().contains(AVATAR + ":" + e.getEntity().getUUID())) e.setCanceled(true);
    }

    // ===================== o Açougueiro (a Fúria) =====================

    /**
     * Vômito de Sangue: como os Lanternas Vermelhos, o Açougueiro cospe o sangue fervendo da fúria (plasma vermelho que
     * queima como napalm), num jorro de 14 blocos que dura 1,5 s.
     */
    /** De onde sai o que a criatura cospe: a boca dela (na forma verdadeira do jogador ou no corpo da Sombra), ou os olhos. */
    static Vec3 boca(LivingEntity quem) {
        float tam = 0;
        if (quem instanceof ServerPlayer sp && ativa(sp) != null) tam = EscolhaArauto.tamanhoForma(sp, ativa(sp), true);
        else if (quem.getTags().contains(com.lanterna.proibido.Provas.SOMBRA)) tam = 1.8f;
        if (tam <= 0) return quem.getEyePosition().subtract(0, 0.25, 0).add(quem.getLookAngle().scale(0.6));
        return quem.position().add(0, CorpoDaForma.centro(tam) + 0.6 * tam, 0).add(quem.getLookAngle().scale(1.2 * tam));
    }

    public static void vomito(LivingEntity quem, ServerLevel l, int cor, double alcance, float dano) {
        l.playSound(null, quem.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.6f, 0.5f);
        for (int k = 0; k < 6; k++) depois(k * 5, () -> {
            if (!quem.isAlive()) return;
            Vec3 olho = boca(quem), olhar = quem.getLookAngle();
            Efeito.mandar(l, Efeito.CHAMAS, olho, olhar, cor, (float) alcance, 16, quem.getId(), -1);
            l.playSound(null, quem.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1f, 0.5f);
            for (LivingEntity m : l.getEntitiesOfClass(LivingEntity.class, quem.getBoundingBox().inflate(alcance), x -> x != quem && x.isAlive())) {
                Vec3 d = m.position().add(0, m.getBbHeight() / 2, 0).subtract(olho);
                if (d.length() > alcance || d.normalize().dot(olhar) < 0.8) continue;
                m.hurt(l.damageSources().indirectMagic(quem, quem), dano);
                m.setSecondsOnFire(6);
                m.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0));
            }
        });
    }

    /** Investida do Açougueiro: dispara para a frente como um touro enfurecido, chifrando e arremessando quem estiver no caminho. */
    public static void investida(LivingEntity quem, ServerLevel l, int cor, float dano) {
        Vec3 f = quem.getLookAngle().multiply(1, 0, 1).normalize();
        Efeito.mandar(l, Efeito.RASTRO, quem.position(), f, cor, 1.2f, 22, quem.getId(), -1);
        l.playSound(null, quem.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 2f, 0.7f);
        java.util.Set<Integer> ja = new java.util.HashSet<>();
        for (int k = 0; k < 12; k++) { int kk = k; depois(k, () -> {
            if (!quem.isAlive()) return;
            quem.setDeltaMovement(f.x * 1.5, Math.min(quem.getDeltaMovement().y, 0.05), f.z * 1.5);
            quem.hurtMarked = true;
            quem.fallDistance = 0;
            for (LivingEntity m : l.getEntitiesOfClass(LivingEntity.class, quem.getBoundingBox().inflate(1.8), x -> x != quem && x.isAlive())) {
                if (!ja.add(m.getId())) continue;
                m.hurt(l.damageSources().indirectMagic(quem, quem), dano);
                m.push(f.x * 2.2, 0.9, f.z * 2.2);
                m.hurtMarked = true;
                Efeito.mandar(l, Efeito.IMPACTO, m.position(), cor, 2.5f, 12);
                l.playSound(null, m.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.HOSTILE, 1.5f, 0.6f);
            }
            if (kk == 11) { Efeito.mandar(l, Efeito.ONDA, chao(l, quem.position()), cor, 6, 18); quem.setDeltaMovement(Vec3.ZERO); quem.hurtMarked = true; }
        }); }
    }

    /**
     * Contágio da Fúria: o Açougueiro vive da raiva dos outros. Num raio de 16 blocos, os mobs perdem o controle e se
     * atacam entre si; jogadores ficam com o sangue fervendo (dano aos poucos, a visão turva) por 10 s.
     */
    public static void contagio(LivingEntity quem, ServerLevel l, int cor, double raio, int ticks) {
        Efeito.mandar(l, Efeito.ONDA, chao(l, quem.position()), cor, (float) raio, 30);
        l.playSound(null, quem.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.8f, 1.4f);
        var alvos = l.getEntitiesOfClass(LivingEntity.class, quem.getBoundingBox().inflate(raio), x -> x != quem && x.isAlive() && x.distanceToSqr(quem) <= raio * raio);
        for (LivingEntity m : alvos) {
            Efeito.mandar(l, Efeito.FURIA, m.position(), Vec3.ZERO, cor, Math.max(0.8f, m.getBbWidth()), ticks, -1, m.getId());
            if (m instanceof Mob mob) {
                LivingEntity outro = null; double melhor = 1e9;
                for (LivingEntity o : alvos) if (o != m && !(o instanceof net.minecraft.world.entity.player.Player) && o.distanceToSqr(m) < melhor) { melhor = o.distanceToSqr(m); outro = o; }
                if (outro != null) mob.setTarget(outro);
                mob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, ticks, 1));
                mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, 1));
            } else {
                m.addEffect(new MobEffectInstance(MobEffects.CONFUSION, Math.min(ticks, 140), 0));
                for (int k = 20; k <= ticks; k += 20) depois(k, () -> { if (m.isAlive()) m.hurt(l.damageSources().indirectMagic(quem, quem), 2f); });
            }
        }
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
