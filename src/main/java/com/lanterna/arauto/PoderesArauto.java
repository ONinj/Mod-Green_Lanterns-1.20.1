package com.lanterna.arauto;

import com.lanterna.LanternaMod;
import com.lanterna.baterias.Tropa;
import com.lanterna.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 1.6.1: o que o Arauto pode fazer com a entidade.
 *
 *  - Energia infinita: o anel do Arauto nunca descarrega (pela confiança ou à força).
 *  - De vez em quando, a entidade fala com ele (sussurros).
 *  - Poderes que só ela tem (Alt+X e Alt+C). Pela confiança, os dois; à força, só o primeiro. Quem só libertou a entidade
 *    (sem virar Arauto) ganha a bênção: o primeiro poder, com espera três vezes maior.
 *  - A transformação (Alt+V): o Arauto vira o ser de energia da entidade por 2 minutos (espera de 3 minutos). Só pela
 *    confiança. À força ela se recusa duas vezes (a segunda avisa que forçar de novo vai matar o vínculo); na terceira o
 *    Arauto se transforma, mas no fim ela o deixa, e meia hora depois volta ao espaço, gigante, vagando longe de tudo.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PoderesArauto {
    public static final int ESPERA_1 = 30 * 20, ESPERA_2 = 60 * 20, FORMA = 120 * 20, ESPERA_FORMA = 15 * 20;   // 1.8.5: a forma de energia recarrega em 15 s
    /** A entidade que abandonou o Arauto volta ao espaço depois de meia hora. */
    public static final int VOLTA = 30 * 60 * 20;
    private static final String[] PODER = {"", "1", "2"};

    // ===================== quem pode o quê =====================

    /** A entidade que o jogador usa (1.8.1: a escolhida no Alt+B; senão a primeira de que é Arauto; senão, a da primeira bênção). */
    @Nullable
    public static String entidade(ServerPlayer p) { return entidadeDe(p); }

    static String entidadeDe(ServerPlayer p) {
        String esc = EscolhaArauto.escolhida(p);
        if (esc != null) return esc;
        List<String> l = Arautos.de(p);
        if (!l.isEmpty()) return l.get(0);
        for (Tropa t : Tropa.values()) if (abencoado(p, t.nome)) return t.nome;
        return null;
    }

    public static boolean abencoado(ServerPlayer p, String tropa) { return Arautos.tag(p).getBoolean("bencao_" + tropa); }

    static boolean pelaConfianca(ServerPlayer p, String tropa) {
        ArautoDados d = Arautos.dados(p);
        return p.getUUID().equals(d.arauto(tropa)) && ArautoDados.CONFIANCA.equals(d.modo(tropa));
    }

    public static boolean arautoDe(ServerPlayer p, String tropa) { return p.getUUID().equals(Arautos.dados(p).arauto(tropa)); }

    // ===================== o tick (de Arautos.tick) =====================

    static void tick(ServerPlayer p) {
        CompoundTag t = Arautos.tag(p);
        long agora = p.serverLevel().getGameTime();
        // a forma de energia acabando
        String forma = t.getString("forma");
        if (!forma.isEmpty()) {
            if (agora >= t.getLong("forma_ate") || (!arautoDe(p, forma))) terminarForma(p, forma);
            else if (p.tickCount % 20 == 0) efeitosForma(p, forma);
        }
        FormaVerdadeira.tick(p);
        if (!Arautos.eArauto(p)) return;
        // energia infinita
        if (p.tickCount % 10 == 0) com.lanterna.capability.ModCapabilities.get(p).ifPresent(r -> {
            if (r.charge() < r.maxCharge()) { r.setCharge(r.maxCharge()); com.lanterna.power.RingPowers.sync(p, r); }
        });
        // sussurros: mais ou menos a cada 8 minutos
        if (p.tickCount % 2400 == 1200 && p.getRandom().nextInt(4) == 0) {
            List<String> l = Arautos.de(p);
            String e = l.get(p.getRandom().nextInt(l.size()));
            Arautos.fala(p, e, "arauto.lanterna.sussurro." + e + "." + p.getRandom().nextInt(5));
        }
    }

    // ===================== as teclas =====================

    /** Cliente → servidor: 1 = primeiro poder, 2 = segundo poder, 3 = transformação. */
    public record Pedido(int acao) {
        public static void encode(Pedido m, FriendlyByteBuf b) { b.writeVarInt(m.acao); }
        public static Pedido decode(FriendlyByteBuf b) { return new Pedido(b.readVarInt()); }
        public static void handle(Pedido m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null && !p.isSpectator() && p.isAlive()) pedir(p, m.acao);
            ctx.get().setPacketHandled(true);
        }
    }

    public static void pedir(ServerPlayer p, int acao) {
        if (acao == 4) { Sentir.pedir(p); EscolhaArauto.enviar(p); return; }   // 1.8.2: Sentir (Alt+F)
        if (acao == 6) { alternarAtivo(p); return; }
        if (acao == 9) { com.lanterna.parallax.Devorar.pedir(p); return; }    // 2.10.0: devorar um planeta (Alt+Z)                          // 2.1.0: liga/desliga os poderes (Alt+G)
        if ((acao == 5 || (acao >= 1 && acao <= 3)) && FormaVerdadeira.ativa(p) == null && Arautos.tag(p).getString("forma").isEmpty()
                && entidadeDe(p) != null && !ativo(p)) {
            p.displayClientMessage(Component.translatable("arauto.lanterna.inativo").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (acao == 5) { FormaVerdadeira.pedir(p); return; }                   // 1.9.0: a Forma Verdadeira (Alt+T)
        String fv = FormaVerdadeira.ativa(p);
        if (fv != null && acao >= 1 && acao <= 3) { FormaVerdadeira.poder(p, fv, acao); return; }
        String e = entidadeDe(p);
        if (e == null) { p.displayClientMessage(Component.translatable("arauto.lanterna.nao_arauto").withStyle(ChatFormatting.GRAY), true); return; }
        if (acao == 3) { transformar(p, e); return; }
        boolean arauto = arautoDe(p, e);
        if (acao == 2 && !pelaConfianca(p, e)) {
            p.displayClientMessage(Component.translatable(arauto ? "arauto.lanterna.poder2_forca" : "arauto.lanterna.poder2_bencao").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        CompoundTag t = Arautos.tag(p);
        long agora = p.serverLevel().getGameTime();
        String chave = "espera" + acao;
        long falta = t.getLong(chave) - agora;
        if (falta > 0) {
            p.displayClientMessage(Component.translatable("arauto.lanterna.espera", Component.translatable("arauto.lanterna.poder." + e + "." + acao), (falta + 19) / 20).withStyle(ChatFormatting.GRAY), true);
            return;
        }
        int espera = acao == 1 ? ESPERA_1 : ESPERA_2;
        if (!arauto) espera *= 3;   // a bênção
        t.putLong(chave, agora + espera);
        usar(p, e, acao);
        Tropa tr = Arautos.tropa(e);
        // 1.6.3: transformado, a forma ruge ao usar um poder (todos veem)
        if (tr != null && !Arautos.tag(p).getString("forma").isEmpty() && ModNetwork.CHANNEL != null)
            ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(), new Acao(p.getId(), 1));
        p.displayClientMessage(Component.translatable("arauto.lanterna.poder." + e + "." + acao).withStyle(s -> s.withColor(tr == null ? 0xFFFFFF : tr.cor).withBold(true)), true);
    }

    // ===================== 2.1.0: Alt+G, os poderes do Arauto ligados =====================

    /** Os poderes do Arauto estão ligados (Alt+G)? No teste automático, sempre. */
    public static boolean ativo(ServerPlayer p) {
        return Arautos.tag(p).getBoolean("ativo") || Boolean.getBoolean("lanterna.autotest");
    }

    /** Cor da aura do Arauto ligado, ou -1. */
    static int corAtiva(ServerPlayer p) {
        if (!Arautos.tag(p).getBoolean("ativo")) return -1;
        String e = entidadeDe(p);
        Tropa t = e == null ? null : Arautos.tropa(e);
        return t == null ? -1 : t.ordinal();
    }

    static void alternarAtivo(ServerPlayer p) {
        String e = entidadeDe(p);
        CompoundTag t = Arautos.tag(p);
        if (e == null) { t.putBoolean("ativo", false); avisarAura(p);
            p.displayClientMessage(Component.translatable("arauto.lanterna.nao_arauto").withStyle(ChatFormatting.GRAY), true); return; }
        boolean liga = !t.getBoolean("ativo");
        t.putBoolean("ativo", liga);
        // 2.7.2: desligando, quem voava só pelo Arauto (sem anel ligado) para de voar
        if (!liga) com.lanterna.capability.ModCapabilities.get(p).ifPresent(d -> {
            if (d.flightEnabled() && !(d.hasRing() && d.powerActive())) {
                d.setFlightEnabled(false);
                com.lanterna.power.RingPowers.applyFlightAbility(p, d);
                com.lanterna.power.RingPowers.sync(p, d);
            }
        });
        Tropa tr = Arautos.tropa(e);
        p.displayClientMessage(Component.translatable(liga ? "arauto.lanterna.ativo_on" : "arauto.lanterna.ativo_off",
                Component.translatable("prisao.lanterna." + e + ".nome"))
                .withStyle(s -> s.withColor(liga && tr != null ? tr.cor : 0xAAAAAA).withBold(liga)), true);
        p.serverLevel().playSound(null, p.blockPosition(), liga ? net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE : net.minecraft.sounds.SoundEvents.BEACON_DEACTIVATE,
                net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, liga ? 1.4f : 0.9f);
        avisarAura(p);
    }

    /** Conta para todos se a aura do Arauto (p) está acesa: Acao tipo 100 + tropa, ou 99 = apagada. */
    public static void avisarAura(ServerPlayer p) {
        int c = corAtiva(p);
        if (ModNetwork.CHANNEL != null) ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(), new Acao(p.getId(), c < 0 ? 99 : 100 + c));
    }

    // ===================== os poderes de cada entidade =====================

    /** 1.8.5: quanto do poder sai (o dano dos poderes): a % do Arauto (45%, 75% ou 100%); a bênção, 45%. */
    static float fator(ServerPlayer p, String e) {
        return arautoDe(p, e) ? Math.max(0.2f, Arautos.dados(p).forca(e) / 100f) : ArautoDados.TETO_FORCA / 100f;
    }

    static void usar(ServerPlayer p, String e, int acao) {
        ServerLevel l = p.serverLevel();
        Tropa tr = Arautos.tropa(e);
        int cor = tr == null ? 0xFFFFFF : tr.cor;
        float f = fator(p, e);
        // 2.1.3: os poderes do Arauto como energia sólida (com textura e animação), não partículas do Minecraft
        Vec3 pe = FormaVerdadeira.chao(l, p.position());
        Efeito.mandar(l, Efeito.ONDA, pe, cor, acao == 1 ? 6 : 9, 20);
        switch (e + acao) {
            // Íon (vontade): a muralha empurra tudo para longe; a égide segura o golpe
            case "verde1" -> {
                for (LivingEntity m : vivos(p, 10)) {
                    Vec3 d = m.position().subtract(p.position()).normalize();
                    m.push(d.x * 2.2, 0.6, d.z * 2.2);
                    m.hurtMarked = true;
                    m.hurt(p.damageSources().indirectMagic(p, p), 4 * f);
                }
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 120, 2));
                Efeito.mandar(l, Efeito.ONDA, pe, cor, 10, 26);
                Efeito.mandar(l, Efeito.IMPACTO, p.position(), cor, 3, 14);
                l.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.5f, 0.6f);
            }
            case "verde2" -> {
                p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 400, 7));
                p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 400, 0));
                Efeito.mandar(l, Efeito.DOMO, p.position().add(0, 0.9, 0), Vec3.ZERO, cor, 1.6f, 40, -1, -1);
                l.playSound(null, p.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1f, 0.5f);
            }
            // Parallax (medo): a onda de pavor; o pesadelo
            case "amarelo1" -> {
                for (LivingEntity m : vivos(p, 14)) {
                    m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 160, 2));
                    m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 1));
                    m.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 160, 0));
                    m.hurt(p.damageSources().indirectMagic(p, p), 6 * f);
                    if (m instanceof Mob mob) mob.setTarget(null);
                    Vec3 d = m.position().subtract(p.position()).normalize();
                    m.push(d.x, 0.3, d.z);
                    m.hurtMarked = true;
                }
                Efeito.mandar(l, Efeito.ONDA, pe, cor, 14, 30);
                Efeito.mandar(l, Efeito.ESPINHOS, pe, cor, 3, 30);
                l.playSound(null, p.blockPosition(), SoundEvents.WARDEN_ROAR, SoundSource.PLAYERS, 1.2f, 1.3f);
            }
            case "amarelo2" -> {
                for (LivingEntity m : vivos(p, 16)) {
                    m.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 160, 0));
                    m.addEffect(new MobEffectInstance(MobEffects.WITHER, 160, 1));
                    Efeito.mandar(l, Efeito.CORRENTES, m.position(), Vec3.ZERO, cor, 0.5f, 60, m.getId(), m.getId());
                }
                l.playSound(null, p.blockPosition(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.PLAYERS, 1f, 0.6f);
            }
            // Açougueiro (raiva): a fúria; o sangue ardente na frente
            case "vermelho1" -> {
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 240, 2));
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 240, 1));
                Efeito.mandar(l, Efeito.FURIA, p.position(), Vec3.ZERO, cor, 1f, 240, -1, p.getId());
                l.playSound(null, p.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 1.5f, 0.8f);
            }
            case "vermelho2" -> {
                Vec3 olhar = p.getLookAngle();
                for (LivingEntity m : vivos(p, 10)) {
                    Vec3 d = m.position().add(0, 1, 0).subtract(p.getEyePosition());
                    if (d.normalize().dot(olhar) < 0.6) continue;
                    m.setSecondsOnFire(6);
                    m.hurt(p.damageSources().indirectMagic(p, p), 10 * f);
                }
                Efeito.mandar(l, Efeito.CHAMAS, p.getEyePosition(), olhar, cor, 10f, 16, p.getId(), -1);
                l.playSound(null, p.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.5f, 0.5f);
            }
            // Ofidiano (avareza): a fome que puxa tudo; devorar a vida em volta
            case "laranja1" -> {
                AABB caixa = p.getBoundingBox().inflate(24);
                for (ItemEntity it : l.getEntitiesOfClass(ItemEntity.class, caixa)) it.teleportTo(p.getX(), p.getY() + 0.5, p.getZ());
                for (ExperienceOrb xp : l.getEntitiesOfClass(ExperienceOrb.class, caixa)) xp.teleportTo(p.getX(), p.getY() + 0.5, p.getZ());
                p.addEffect(new MobEffectInstance(MobEffects.LUCK, 1200, 2));
                Efeito.mandar(l, Efeito.ESPIRAL, pe, Vec3.ZERO, cor, 6f, 30, -1, -1);
                l.playSound(null, p.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1f, 0.6f);
            }
            case "laranja2" -> {
                float soma = 0;
                for (LivingEntity m : vivos(p, 8)) {
                    if (m.hurt(p.damageSources().indirectMagic(p, p), 4 * f)) soma += 4 * f;
                    Efeito.mandar(l, Efeito.CORRENTES, m.position(), Vec3.ZERO, cor, 0.5f, 20, m.getId(), p.getId());
                }
                p.heal(soma);
                l.playSound(null, p.blockPosition(), SoundEvents.WITCH_DRINK, SoundSource.PLAYERS, 1.2f, 0.6f);
            }
            // Adara (esperança): a luz que cura todos; renascer
            case "azul1" -> {
                for (ServerPlayer q : l.getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(12))) {
                    q.heal(q.getMaxHealth());
                    q.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
                    q.removeEffect(MobEffects.POISON);
                    q.removeEffect(MobEffects.WITHER);
                    Efeito.mandar(l, Efeito.LUZ, q.position(), Vec3.ZERO, cor, 1.6f, 30, q.getId(), -1);
                }
                l.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.5f, 1.4f);
            }
            case "azul2" -> {
                Arautos.tag(p).putLong("renascer", l.getGameTime() + 5 * 60 * 20);
                Efeito.mandar(l, Efeito.LUZ, p.position(), Vec3.ZERO, cor, 2.4f, 40, p.getId(), -1);
                p.sendSystemMessage(Component.translatable("arauto.lanterna.renascer_pronto").withStyle(s -> s.withColor(cor)));
                l.playSound(null, p.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.6f, 1.6f);
            }
            // Prosélito (compaixão): o salto; a paz
            case "indigo1" -> {
                Vec3 de = p.getEyePosition(), ate = de.add(p.getLookAngle().scale(32));
                BlockHitResult hit = l.clip(new ClipContext(de, ate, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
                Vec3 alvo = hit.getType() == HitResult.Type.MISS ? ate : hit.getLocation().subtract(p.getLookAngle().scale(1.2));
                Efeito.mandar(l, Efeito.PORTAL, p.position().add(0, 1, 0), p.getLookAngle(), cor, 1.6f, 24, -1, -1);
                p.teleportTo(alvo.x, alvo.y - 1, alvo.z);
                p.fallDistance = 0;
                Efeito.mandar(l, Efeito.PORTAL, p.position().add(0, 1, 0), p.getLookAngle(), cor, 1.6f, 24, -1, -1);
                l.playSound(null, p.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1f, 1.2f);
            }
            case "indigo2" -> {
                for (Mob m : l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16))) {
                    m.setTarget(null);
                    m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 300, 255));
                    m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 300, 3));
                    m.heal(m.getMaxHealth());
                    Efeito.mandar(l, Efeito.LUZ, m.position(), Vec3.ZERO, cor, Math.max(1f, m.getBbWidth()), 24, m.getId(), -1);
                }
                Efeito.mandar(l, Efeito.ONDA, pe, cor, 16, 30);
                l.playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.5f, 0.7f);
            }
            // Predador (amor): a caçada que revela todos; o laço que prende
            case "violeta1" -> {
                for (LivingEntity m : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(48), x -> x != p && x.isAlive()))
                    m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 300, 0));
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 300, 1));
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 600, 0));
                Efeito.mandar(l, Efeito.ONDA, pe, cor, 24, 36);
                l.playSound(null, p.blockPosition(), SoundEvents.WOLF_HOWL, SoundSource.PLAYERS, 1.2f, 0.7f);
            }
            case "violeta2" -> {
                LivingEntity alvo = mirado(p, 32);
                if (alvo == null) { p.displayClientMessage(Component.translatable("arauto.lanterna.sem_alvo").withStyle(ChatFormatting.GRAY), true); Arautos.tag(p).putLong("espera2", 0); return; }
                Vec3 frente = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(2));
                alvo.teleportTo(frente.x, p.getY(), frente.z);
                alvo.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 255));
                alvo.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0));
                if (alvo instanceof Mob m) m.setTarget(null);
                Efeito.mandar(l, Efeito.CORRENTES, alvo.position(), Vec3.ZERO, cor, 0.6f, 120, alvo.getId(), p.getId());
                l.playSound(null, p.blockPosition(), SoundEvents.LEASH_KNOT_PLACE, SoundSource.PLAYERS, 1.5f, 0.6f);
            }
            default -> {}
        }
    }

    /** Os seres vivos em volta (sem o próprio, sem outros jogadores no criativo/espectador). */
    private static List<LivingEntity> vivos(ServerPlayer p, double r) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r),
                x -> x != p && x.isAlive() && !(x instanceof ServerPlayer q && (q.isCreative() || q.isSpectator())) && x.distanceTo(p) <= r);
    }

    @Nullable
    static LivingEntity mirado(ServerPlayer p, double r) {
        Vec3 de = p.getEyePosition(), olhar = p.getLookAngle();
        LivingEntity melhor = null;
        double mel = 0.96;
        for (LivingEntity m : vivos(p, r)) {
            Vec3 d = m.position().add(0, m.getBbHeight() / 2, 0).subtract(de);
            double dot = d.normalize().dot(olhar);
            if (dot > mel && p.hasLineOfSight(m)) { mel = dot; melhor = m; }
        }
        return melhor;
    }

    /** Adara: o Arauto que chamou o "renascer" não morre (uma vez, por 5 minutos). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void morte(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        CompoundTag t = Arautos.tag(p);
        if (t.getLong("renascer") < p.serverLevel().getGameTime()) return;
        t.remove("renascer");
        e.setCanceled(true);
        p.setHealth(p.getMaxHealth() * 0.6f);
        p.removeAllEffects();
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 2));
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 3));
        Efeito.mandar(p.serverLevel(), Efeito.LUZ, p.position(), Vec3.ZERO, Tropa.AZUL.cor, 3f, 40, p.getId(), -1);
        Efeito.mandar(p.serverLevel(), Efeito.ONDA, p.position(), Tropa.AZUL.cor, 8, 30);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1f, 1.2f);
        Arautos.fala(p, "azul", "arauto.lanterna.renasceu");
    }

    // ===================== a transformação =====================

    static void transformar(ServerPlayer p, String e) {
        CompoundTag t = Arautos.tag(p);
        long agora = p.serverLevel().getGameTime();
        if (!t.getString("forma").isEmpty()) { terminarForma(p, t.getString("forma")); return; }   // de novo: volta ao normal
        if (!arautoDe(p, e)) { p.displayClientMessage(Component.translatable("arauto.lanterna.forma_bencao").withStyle(ChatFormatting.GRAY), true); return; }
        long falta = t.getLong("espera_forma") - agora;
        if (falta > 0) {
            p.displayClientMessage(Component.translatable("arauto.lanterna.espera", Component.translatable("arauto.lanterna.forma"), (falta + 19) / 20).withStyle(ChatFormatting.GRAY), true);
            return;
        }
        boolean forcada = !pelaConfianca(p, e);
        if (forcada) {
            int n = t.getInt("tent_" + e) + 1;
            t.putInt("tent_" + e, n);
            if (n < 3) {
                Arautos.fala(p, e, n == 1 ? "arauto.lanterna.forma_nega_1" : "arauto.lanterna.forma_nega_2");
                p.sendSystemMessage(Component.translatable(n == 1 ? "arauto.lanterna.forma_aviso_1" : "arauto.lanterna.forma_aviso_2").withStyle(n == 1 ? ChatFormatting.GRAY : ChatFormatting.RED, ChatFormatting.BOLD));
                p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 1f, 0.6f);
                return;
            }
            t.putBoolean("forma_forcada", true);
            Arautos.fala(p, e, "arauto.lanterna.forma_forcada");
        } else t.remove("forma_forcada");
        t.putString("forma", e);
        t.putLong("forma_ate", agora + FORMA);
        efeitosForma(p, e);
        ServerLevel l = p.serverLevel();
        { Tropa tf = Arautos.tropa(e); int cf = tf == null ? 0xFFFFFF : tf.cor;
          Efeito.mandar(l, Efeito.ONDA, p.position(), cf, 10, 26);
          Efeito.mandar(l, Efeito.LUZ, p.position(), Vec3.ZERO, cf, 2.5f, 26, p.getId(), -1); }
        l.playSound(null, p.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 1f, 1.4f);
        Tropa tr = Arautos.tropa(e);
        p.sendSystemMessage(Component.translatable("arauto.lanterna.forma_inicio", Arautos.entidade(e)).withStyle(s -> s.withColor(tr == null ? 0xFFFFFF : tr.cor).withBold(true)));
        enviarForma(p, tr == null ? -1 : tr.ordinal());
    }

    private static void efeitosForma(ServerPlayer p, String e) {
        for (var ef : new net.minecraft.world.effect.MobEffect[]{MobEffects.DAMAGE_RESISTANCE, MobEffects.DAMAGE_BOOST, MobEffects.REGENERATION, MobEffects.FIRE_RESISTANCE})
            p.addEffect(new MobEffectInstance(ef, 60, ef == MobEffects.FIRE_RESISTANCE ? 0 : 1, true, false, true));
        for (var ef : Arautos.efeitos(e)) p.addEffect(new MobEffectInstance(ef, 60, 2, true, false, true));
        p.fallDistance = 0;
    }

    static void terminarForma(ServerPlayer p, String e) {
        CompoundTag t = Arautos.tag(p);
        boolean forcada = t.getBoolean("forma_forcada");
        t.remove("forma");
        t.remove("forma_forcada");
        t.putLong("espera_forma", p.serverLevel().getGameTime() + ESPERA_FORMA);
        enviarForma(p, -1);
        { Tropa tf = Arautos.tropa(e); Efeito.mandar(p.serverLevel(), Efeito.ONDA, p.position(), tf == null ? 0xFFFFFF : tf.cor, 5, 18); }
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1f, 0.8f);
        if (forcada && arautoDe(p, e)) abandonar(p, e);
    }

    /** O Arauto à força a obrigou a se transformar: ela vai embora, e meia hora depois volta a vagar pelo espaço. */
    static void abandonar(ServerPlayer p, String e) {
        ArautoDados d = Arautos.dados(p);
        d.abandonar(e, p.server.overworld().getGameTime() + VOLTA);
        Arautos.tag(p).remove("tent_" + e);
        Arautos.fala(p, e, "arauto.lanterna.abandono");
        Tropa tr = Arautos.tropa(e);
        p.server.getPlayerList().broadcastSystemMessage(Component.translatable("arauto.lanterna.abandono_todos", Arautos.entidade(e), p.getGameProfile().getName())
                .withStyle(s -> s.withColor(tr == null ? 0xFFFFFF : tr.cor)), false);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.WITHER_DEATH, SoundSource.PLAYERS, 0.8f, 0.6f);
        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 1200, 1));
        p.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 1200, 1));
    }

    // ===================== "só libertar": a bênção =====================

    /** O selo cedeu (0%) e o jogador só a libertou, sem se unir a ela: uma bênção, e ela vai embora pelo espaço. */
    public static void soltar(ServerPlayer p, String tropa) {
        ArautoDados d = Arautos.dados(p);
        if (d.livre(tropa)) return;
        d.soltar(tropa, p.getGameProfile().getName(), p.server.overworld().getGameTime());
        Arautos.tag(p).putBoolean("bencao_" + tropa, true);
        Tropa tr = Arautos.tropa(tropa);
        int cor = tr == null ? 0xFFFFFF : tr.cor;
        p.server.getPlayerList().broadcastSystemMessage(Component.translatable("arauto.lanterna.solta_todos", p.getGameProfile().getName(), Arautos.entidade(tropa))
                .withStyle(s -> s.withColor(cor).withBold(true)), false);
        ServerLevel l = p.serverLevel();
        var c = com.lanterna.fonte.Prisao.CELA;
        l.sendParticles(ParticleTypes.END_ROD, c.getX() + 0.5, c.getY() + 20, c.getZ() + 0.5, 200, 10, 8, 14, 0.4);
        for (ServerPlayer q : l.players()) {
            q.playNotifySound(SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 2f, 0.5f);
            q.playNotifySound(SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 2f, 0.6f);
            com.lanterna.fonte.Selo.enviar(q, tropa);
        }
        Arautos.fala(p, tropa, "arauto.lanterna.solta_fala");
        p.sendSystemMessage(Component.translatable("arauto.lanterna.bencao", Component.translatable("arauto.lanterna.poder." + tropa + ".1")).withStyle(s -> s.withColor(cor)));
        // quem estava no caminho da confiança ou da força desta entidade perde a missão
        for (ServerPlayer q : p.server.getPlayerList().getPlayers()) {
            var ld = com.lanterna.mission.MissionManager.data(q);
            if (ld == null) continue;
            for (String k : new java.util.ArrayList<>(ld.active().keySet()))
                if (k.startsWith("arauto_" + tropa + "_")) com.lanterna.mission.MissionManager.abandon(q, k);
        }
    }

    // ===================== a entidade vagando pelo espaço =====================

    /** Onde a entidade errante está agora: muito longe do sistema, nadando sem parar numa região de uns 5000 blocos
     *  (1.6.3: um caminho que serpenteia, sobe e desce, a uns 20 blocos por segundo; antes era um giro quase parado). */
    public static Vec3 ondeVaga(Tropa t, long tempo) {
        double base = Math.PI * 2 * t.ordinal() / 7 + 0.4;
        Vec3 centro = new Vec3(Math.cos(base) * 14000, 600, Math.sin(base) * 14000);
        double a = tempo / (14.0 * 60 * 20) * Math.PI * 2 + t.ordinal();
        return centro.add(Math.cos(a) * 2200 + Math.cos(a * 3.1 + 1) * 500,
                Math.sin(a * 1.7) * 220,
                Math.sin(a) * 2200 + Math.sin(a * 2.3) * 500);
    }

    /** 2.1.0: onde a errante está, considerando que o bebê nada 8 vezes mais devagar. */
    public static Vec3 ondeVaga(ArautoDados d, Tropa t, long tempo) {
        if (!d.bebe(t.nome)) return ondeVaga(t, tempo);
        long v = d.volta(t.nome);
        return ondeVaga(t, v + (tempo - v) / 8);
    }

    @SubscribeEvent
    public static void servidor(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        MinecraftServer s = e.getServer();
        long agora = s.overworld().getGameTime();
        if (agora % 10 == 0) enviarLonge(s);
        if (agora % 40 != 0) return;
        ArautoDados d = ArautoDados.get(s);
        var espaco = s.getLevel(com.lanterna.space.SpaceBodies.SPACE);
        if (espaco == null) return;
        String dim = espaco.dimension().location().toString();
        for (Tropa t : Tropa.values()) {
            if (!d.errante(t.nome) || agora < d.volta(t.nome)) continue;
            if (!d.anunciada(t.nome)) {
                d.anunciar(t.nome);
                Vec3 v = ondeVaga(d, t, agora);
                s.getPlayerList().broadcastSystemMessage(Component.translatable(d.bebe(t.nome) ? "fusao.lanterna.bebe_todos" : "arauto.lanterna.vaga_todos", Arautos.entidade(t.nome), (int) v.x, (int) v.z)
                        .withStyle(st -> st.withColor(t.cor)), false);
            }
            Vec3 v = ondeVaga(d, t, agora);
            Vec3 frente = ondeVaga(d, t, agora + 40).subtract(v);
            float giro = (float) Math.toDegrees(Math.atan2(frente.x, -frente.z));
            boolean bebe = d.bebe(t.nome);   // 2.1.0: o bebê é pequeno e pode ser pego
            var msg = new com.lanterna.fonte.ExibirEntidade.Mostrar(dim, t.ordinal(), v.x, v.y, v.z, -giro, bebe ? 5f : 70f, true, 0);
            for (ServerPlayer q : espaco.players()) ModNetwork.sendTo(q, msg);
            if (bebe) Fusao.bebe(s, t, v, espaco);
        }
    }

    /** 2.7.2: no espaço, todos veem onde estão os transformados, de qualquer distância. */
    private static void enviarLonge(MinecraftServer s) {
        var espaco = s.getLevel(com.lanterna.space.SpaceBodies.SPACE);
        if (espaco == null || espaco.players().isEmpty()) return;
        java.util.List<ServerPlayer> l = new java.util.ArrayList<>();
        for (ServerPlayer q : espaco.players())
            if (!Arautos.tag(q).getString("forma").isEmpty() || FormaVerdadeira.ativa(q) != null) l.add(q);
        int[] ids = new int[l.size()];
        float[] xyz = new float[l.size() * 4];
        for (int i = 0; i < l.size(); i++) {
            ServerPlayer q = l.get(i);
            ids[i] = q.getId();
            xyz[i * 4] = (float) q.getX(); xyz[i * 4 + 1] = (float) q.getY(); xyz[i * 4 + 2] = (float) q.getZ(); xyz[i * 4 + 3] = q.yBodyRot;
        }
        Longe m = new Longe(ids, xyz);
        for (ServerPlayer q : espaco.players()) ModNetwork.sendTo(q, m);
    }

    public record Longe(int[] ids, float[] xyz) {
        public static void encode(Longe m, FriendlyByteBuf b) {
            b.writeVarIntArray(m.ids);
            for (float f : m.xyz) b.writeFloat(f);
        }
        public static Longe decode(FriendlyByteBuf b) {
            int[] ids = b.readVarIntArray(256);
            float[] xyz = new float[ids.length * 4];
            for (int i = 0; i < xyz.length; i++) xyz[i] = b.readFloat();
            return new Longe(ids, xyz);
        }
        public static void handle(Longe m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.client.entidades.FormaArautoCliente.longe(m.ids, m.xyz)));
            ctx.get().setPacketHandled(true);
        }
    }

    // ===================== a forma no cliente =====================

    /** Servidor → clientes: o jogador (id) está na forma de energia da entidade (tropa; -1 = forma normal). */
    public record Forma(int id, int tropa, float tamanho, boolean verdadeira) {
        public static void encode(Forma m, FriendlyByteBuf b) { b.writeVarInt(m.id); b.writeVarInt(m.tropa + 1); b.writeFloat(m.tamanho); b.writeBoolean(m.verdadeira); }
        public static Forma decode(FriendlyByteBuf b) { return new Forma(b.readVarInt(), b.readVarInt() - 1, b.readFloat(), b.readBoolean()); }
        public static void handle(Forma m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.client.entidades.FormaArautoCliente.receber(m.id, m.tropa, m.tamanho, m.verdadeira));
            ctx.get().setPacketHandled(true);
        }
    }

    /** 1.6.3: Servidor → clientes: a forma do jogador (id) faz uma ação (1 = rugir). */
    public record Acao(int id, int tipo) {
        public static void encode(Acao m, FriendlyByteBuf b) { b.writeVarInt(m.id); b.writeVarInt(m.tipo); }
        public static Acao decode(FriendlyByteBuf b) { return new Acao(b.readVarInt(), b.readVarInt()); }
        public static void handle(Acao m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.client.entidades.FormaArautoCliente.acao(m.id, m.tipo));
            ctx.get().setPacketHandled(true);
        }
    }

    static void enviarForma(ServerPlayer p, int tropa) {
        boolean v = FormaVerdadeira.ativa(p) != null;
        String tr = v ? Arautos.tag(p).getString("verdadeira") : Arautos.tag(p).getString("forma");
        float tam = EscolhaArauto.tamanhoForma(p, tr, v);
        if (ModNetwork.CHANNEL != null) ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(), new Forma(p.getId(), tropa, tam, v));
        CorpoDaForma.atualizar(p);
    }

    /** 1.9.0: a forma do jogador ruge (1) ou dá o bote (2), para todos. */
    static void acaoForma(ServerPlayer p, int tipo) {
        if (ModNetwork.CHANNEL != null) ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(), new Acao(p.getId(), tipo));
    }

    @SubscribeEvent
    public static void entrou(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        // quem saiu transformado volta normal; e quem entra fica sabendo quem está transformado agora
        String f = Arautos.tag(p).getString("forma");
        if (!f.isEmpty()) terminarForma(p, f);
        if (FormaVerdadeira.ativa(p) != null) FormaVerdadeira.terminar(p);
        for (ServerPlayer q : p.server.getPlayerList().getPlayers()) {
            String fq = Arautos.tag(q).getString("forma");
            Tropa t = Arautos.tropa(fq);
            if (t != null) ModNetwork.sendTo(p, new Forma(q.getId(), t.ordinal(), EscolhaArauto.tamanhoForma(q, fq, false), false));
            int ca = corAtiva(q);
            if (ca >= 0) ModNetwork.sendTo(p, new Acao(q.getId(), 100 + ca));
            Tropa tv = Arautos.tropa(Arautos.tag(q).getString("verdadeira"));
            if (tv != null) ModNetwork.sendTo(p, new Forma(q.getId(), tv.ordinal(), EscolhaArauto.tamanhoForma(q, Arautos.tag(q).getString("verdadeira"), true), true));
        }
    }

    /** O texto clicável com os caminhos, mostrado quando o jogador fala com a entidade presa. */
    public static Component opcao(String chave, String caminho, ChatFormatting cor) {
        return Component.translatable(chave).withStyle(s -> s.withColor(cor).withBold(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/lantern herald path " + com.lanterna.command.Ingles.en(caminho)))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable(chave + ".dica"))));
    }

    private PoderesArauto() {}
}
