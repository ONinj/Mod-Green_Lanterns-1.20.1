package com.lanterna.arauto;

import com.lanterna.LanternaMod;
import com.lanterna.baterias.Tropa;
import com.lanterna.fonte.Fonte;
import com.lanterna.fonte.FonteDados;
import com.lanterna.fonte.Selo;
import com.lanterna.mission.LoreData;
import com.lanterna.mission.MissionManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 1.6.0: os Arautos das entidades. Há dois caminhos para se unir à entidade presa na Fonte de uma Tropa:
 *
 * <b>Pela confiança.</b> Ficar com ela na Fonte sem reforçar as correntes (a "vigília": 15 minutos lá dentro, sem
 * nunca usar o laser nas correntes; reforçar zera a vigília) até o selo ceder sozinho (0%). Quando o selo cai, a
 * entidade sai e escolhe quem ficou. Se ela é da Tropa do jogador (afinidade), ele tem 100% da força dela. Se não é,
 * ela resiste: pede antes 9 tarefas da Fonte feitas lá dentro, e começa com 60%; a confiança cresce com o tempo
 * (+1% a cada 10 minutos de jogo) até 100%.
 *
 * <b>À força.</b> Agachado, clique direito na prisão: começam as missões (ArautoMissoes). Enfraquecer o selo até 25%
 * (o laser de qualquer anel nas correntes, sem castigo, enquanto a missão durar), juntar as chaves (estrela do Nether,
 * fragmentos de eco e obsidiana chorona: viram a Lâmina Quebra-Selo), vencer o Carcereiro do Selo e, com a lâmina na
 * mão, clique direito na prisão. A entidade é arrancada à força: 50% da força dela, que não cresce.
 *
 * Uma entidade, um Arauto por servidor. O Arauto usa o poder dela mesmo sem anel (efeitos que dependem da força) e
 * não pode usar o segundo anel enquanto for Arauto. A prisão fica quebrada e apagada; quem clica nela fica sabendo quem
 * é o Arauto.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Arautos {
    /** Segundos de vigília. */
    public static final int VIGILIA = 15 * 60;
    public static final int TAREFAS_OUTRA = 9, SELO_FORCA = 25;
    static final String CARCEREIRO = "lanterna_carcereiro";

    // ===================== consultas =====================

    public static ArautoDados dados(ServerPlayer p) { return ArautoDados.get(p.server); }

    public static Component entidade(String tropa) { return Component.translatable("prisao.lanterna." + tropa + ".nome"); }

    @Nullable
    public static Tropa tropa(String nome) {
        for (Tropa t : Tropa.values()) if (t.nome.equals(nome)) return t;
        return null;
    }

    /** As entidades de que o jogador é Arauto. */
    public static List<String> de(ServerPlayer p) {
        List<String> r = new ArrayList<>();
        ArautoDados d = dados(p);
        for (Tropa t : Tropa.values()) if (p.getUUID().equals(d.arauto(t.nome))) r.add(t.nome);
        return r;
    }

    public static boolean eArauto(ServerPlayer p) { return !de(p).isEmpty(); }

    static boolean mesmaTropa(ServerPlayer p, String tropa) {
        Tropa t = tropa(tropa);
        var anel = com.lanterna.lore.Factions.playerCorps(p);
        return t != null && anel == t.corps();
    }

    public static CompoundTag tag(ServerPlayer p) {
        CompoundTag t = p.getPersistentData();
        if (!t.contains("lanterna_arauto")) t.put("lanterna_arauto", new CompoundTag());
        return t.getCompound("lanterna_arauto");
    }

    public static int vigilia(ServerPlayer p, String tropa) { return tag(p).getInt("vig_" + tropa); }

    public static int tarefas(ServerPlayer p, String tropa) { return tag(p).getInt("taref_" + tropa); }

    public static void fala(ServerPlayer p, String tropa, String chave, Object... args) {
        Tropa t = tropa(tropa);
        int cor = t == null ? 0xFFFFFF : t.cor;
        MutableComponent nome = entidade(tropa).copy().append(": ");
        p.sendSystemMessage(nome.withStyle(s -> s.withColor(cor).withBold(true))
                .append(Component.translatable(chave, args).withStyle(s -> s.withBold(false).withItalic(true).withColor(0xE8E8E8))));
        p.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 0.7f, 0.7f);
    }

    // ===================== o tick =====================

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        if (p.tickCount % 20 == 0) {
            String tropa = Fonte.fonteDe(p.level());
            ArautoDados d = dados(p);
            if (tropa != null && !d.livre(tropa) && !p.isSpectator()) vigiar(p, tropa);
            if (tropa != null) ArautoMissoes.tick(p, tropa);
            Ruptura.tick(p);
        }
        if (p.tickCount % 40 == 0) poderes(p);
        if (p.tickCount % 100 == 50) semSegundoAnel(p);
        if (p.tickCount % 12000 == 11999) crescer(p);
        PoderesArauto.tick(p);
    }

    /** A vigília: o tempo que o jogador passa com a entidade sem reforçar as correntes. */
    private static void vigiar(ServerPlayer p, String tropa) {
        // 1.6.1: a vigília só conta no caminho da confiança (a missão arauto_<tropa>_5)
        if (!ArautoMissoes.confiando(p, tropa)) return;
        CompoundTag t = tag(p);
        int v = t.getInt("vig_" + tropa) + 1;
        t.putInt("vig_" + tropa, v);
        boolean propria = mesmaTropa(p, tropa);
        if (v == 60) fala(p, tropa, "arauto.lanterna.vig_1");
        if (v == 300) fala(p, tropa, "arauto.lanterna.vig_2");
        if (v == 600) fala(p, tropa, "arauto.lanterna.vig_3");
        if (v == VIGILIA) {
            fala(p, tropa, propria ? "arauto.lanterna.vig_4" : "arauto.lanterna.vig_4_outra", tarefas(p, tropa), TAREFAS_OUTRA);
            FonteDados.chamado(p, "arauto_vigilia:" + tropa, 1);
            MissionManager.evaluate(p, MissionManager.data(p));
        }
        if (v < VIGILIA) return;
        if (Selo.forca(p.server, tropa) > 0) {
            if (v % 300 == 0) p.displayClientMessage(Component.translatable("arauto.lanterna.esperando", Math.round(Selo.forca(p.server, tropa))).withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (!propria && tarefas(p, tropa) < TAREFAS_OUTRA) {
            if (v % 60 == 0) fala(p, tropa, "arauto.lanterna.precisa_tarefas", tarefas(p, tropa), TAREFAS_OUTRA);
            return;
        }
        // o selo cedeu e ela confia: sai e se une a quem ficou
        FonteDados.chamado(p, "arauto_livre:" + tropa, 1);
        MissionManager.evaluate(p, MissionManager.data(p));
        libertar(p, tropa, ArautoDados.CONFIANCA, propria ? ArautoDados.TETO_CONFIANCA : 60, ArautoDados.TETO_CONFIANCA);
    }

    /** O jogador reforçou as correntes (laser): a vigília recomeça. */
    public static void reforcou(ServerPlayer p, String tropa) {
        int v = vigilia(p, tropa);
        if (v >= 60) fala(p, tropa, "arauto.lanterna.confianca_quebrada");
        tag(p).putInt("vig_" + tropa, 0);
    }

    /** Uma tarefa da Fonte cumprida (Tarefas.contar): dentro da Fonte de outra Tropa, conta para a confiança dela. */
    public static void tarefaFeita(ServerPlayer p) {
        String tropa = Fonte.fonteDe(p.level());
        if (tropa == null || mesmaTropa(p, tropa) || dados(p).livre(tropa)) return;
        int n = tarefas(p, tropa) + 1;
        tag(p).putInt("taref_" + tropa, n);
        if (n <= TAREFAS_OUTRA) fala(p, tropa, "arauto.lanterna.tarefa_conta", n, TAREFAS_OUTRA);
        if (n >= TAREFAS_OUTRA && FonteDados.chamado(p, "arauto_tarefas:" + tropa) < 1) {
            FonteDados.chamado(p, "arauto_tarefas:" + tropa, 1);
            MissionManager.evaluate(p, MissionManager.data(p));
        }
    }

    // ===================== a libertação =====================

    public static void libertar(ServerPlayer p, String tropa, String modo, float pct, float teto) {
        ArautoDados d = dados(p);
        if (d.livre(tropa)) return;
        if (ArautoMissoes.bloqueado(p, tropa)) return;   // 2.9.3: só a partir da saga do Parallax
        d.libertar(tropa, p.getUUID(), p.getGameProfile().getName(), modo, pct, teto, p.server.overworld().getGameTime());
        // as missões à força de todos para esta entidade acabam
        for (ServerPlayer q : p.server.getPlayerList().getPlayers()) {
            LoreData ld = MissionManager.data(q);
            if (ld == null) continue;
            boolean tinha = false;
            for (String k : new ArrayList<>(ld.active().keySet()))
                if (k.startsWith("arauto_" + tropa + "_")) { MissionManager.abandon(q, k); tinha = true; }
            if (tinha && q != p) q.sendSystemMessage(Component.translatable("arauto.lanterna.outro_chegou", entidade(tropa), p.getGameProfile().getName()).withStyle(ChatFormatting.GRAY));
            tag(q).putInt("vig_" + tropa, 0);
        }
        Tropa t = tropa(tropa);
        int cor = t == null ? 0xFFFFFF : t.cor;
        Component modoTxt = Component.translatable("arauto.lanterna.modo." + modo);
        p.server.getPlayerList().broadcastSystemMessage(Component.translatable("arauto.lanterna.novo", p.getGameProfile().getName(), entidade(tropa), modoTxt, Math.round(pct))
                .withStyle(s -> s.withColor(cor).withBold(true)), false);
        ServerLevel l = p.serverLevel();
        var c = com.lanterna.fonte.Prisao.CELA;
        l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.getX() + 0.5, c.getY() + 12, c.getZ() + 0.5, 3, 6, 4, 8, 0);
        l.sendParticles(ParticleTypes.END_ROD, c.getX() + 0.5, c.getY() + 20, c.getZ() + 0.5, 200, 10, 8, 14, 0.4);
        for (ServerPlayer q : l.players()) {
            q.playNotifySound(SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1f, 0.6f);
            q.playNotifySound(SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 2f, 0.5f);
            Selo.enviar(q, tropa);
        }
        p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 80, 25));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("arauto.lanterna.titulo", entidade(tropa)).withStyle(s -> s.withColor(cor))));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("arauto.lanterna.subtitulo", modoTxt, Math.round(pct)).withStyle(ChatFormatting.GRAY)));
        fala(p, tropa, ArautoDados.FORCA.equals(modo) ? "arauto.lanterna.fala_forca" : "arauto.lanterna.fala_confianca");
        semSegundoAnel(p);
        LanternaMod.LOGGER.info("Lanterna: {} virou o Arauto de {} ({}, {}%)", p.getGameProfile().getName(), tropa, modo, pct);
    }

    /** Clique direito na prisão quebrada: quem foi presa aqui e quem é o Arauto dela. */
    public static void informar(ServerPlayer p, String tropa) {
        ArautoDados d = dados(p);
        p.sendSystemMessage(Component.translatable("arauto.lanterna.prisao_vazia", entidade(tropa)).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        Tropa t = tropa(tropa);
        // 1.6.1: sem Arauto: libertada (e foi embora) ou abandonou quem a forçou
        if (d.arauto(tropa) == null) {
            p.sendSystemMessage(Component.translatable(ArautoDados.LIBERTA.equals(d.modo(tropa)) ? "arauto.lanterna.prisao_liberta" : "arauto.lanterna.prisao_abandonou", d.nome(tropa))
                    .withStyle(s -> s.withColor(t == null ? 0xFFFFFF : t.cor)));
            p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.CHAIN_STEP, SoundSource.BLOCKS, 1f, 0.6f);
            return;
        }
        p.sendSystemMessage(Component.translatable("arauto.lanterna.prisao_arauto", d.nome(tropa), Component.translatable("arauto.lanterna.modo." + d.modo(tropa)), Math.round(d.forca(tropa)))
                .withStyle(s -> s.withColor(t == null ? 0xFFFFFF : t.cor)));
        if (p.getUUID().equals(d.arauto(tropa))) p.sendSystemMessage(Component.translatable("arauto.lanterna.prisao_sua").withStyle(ChatFormatting.GOLD));
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.CHAIN_STEP, SoundSource.BLOCKS, 1f, 0.6f);
    }

    // ===================== os poderes =====================

    /** O poder da entidade, mesmo sem anel: efeitos que crescem com a força (100% = nível II). */
    private static void poderes(ServerPlayer p) {
        ArautoDados d = dados(p);
        vidaIndigo(p, de(p).contains("indigo") ? (d.forca("indigo") >= 100 ? 8 : 4) : 0);
        for (String tropa : de(p)) {
            int amp = d.forca(tropa) >= 100 ? 1 : 0;
            for (MobEffect ef : efeitos(tropa)) p.addEffect(new MobEffectInstance(ef, 260, amp, true, false, true));
            // o medo: os inimigos perto do Arauto do Parallax ficam lentos e fracos
            if (tropa.equals("amarelo"))
                for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(8), x -> x instanceof Enemy)) {
                    m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, amp));
                    m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, amp));
                }
        }
    }

    private static final java.util.UUID VIDA_INDIGO = java.util.UUID.fromString("6b1c2f7e-3a41-4d8e-9c55-1e2f7a90b3d4");

    /**
     * 2.1.0: a vida extra do Prosélito. Antes era o efeito Vida Extra renovado a cada poucos segundos, e o Minecraft
     * tira a vida extra e põe de novo a cada renovação: o jogador perdia os corações a mais o tempo todo (parecia dano).
     * Agora é um bônus fixo de vida máxima (+2 corações; +4 a 100%), sem renovar.
     */
    private static void vidaIndigo(ServerPlayer p, double extra) {
        var at = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (at == null) return;
        var atual = at.getModifier(VIDA_INDIGO);
        if ((atual == null && extra <= 0) || (atual != null && atual.getAmount() == extra)) return;
        if (atual != null) at.removeModifier(VIDA_INDIGO);
        if (extra > 0) at.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(VIDA_INDIGO, "lanterna_prosélito", extra,
                net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION));
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
        p.removeEffect(MobEffects.HEALTH_BOOST);
    }

    static MobEffect[] efeitos(String tropa) {
        return switch (tropa) {
            case "verde" -> new MobEffect[]{MobEffects.DAMAGE_RESISTANCE};
            case "amarelo" -> new MobEffect[]{MobEffects.NIGHT_VISION};
            case "vermelho" -> new MobEffect[]{MobEffects.DAMAGE_BOOST};
            case "laranja" -> new MobEffect[]{MobEffects.LUCK, MobEffects.DIG_SPEED};
            case "azul" -> new MobEffect[]{MobEffects.REGENERATION};
            case "indigo" -> new MobEffect[0];   // 2.1.0: a vida extra é um atributo fixo (ver vidaIndigo)
            case "violeta" -> new MobEffect[]{MobEffects.MOVEMENT_SPEED, MobEffects.JUMP};
            default -> new MobEffect[0];
        };
    }

    /** A confiança cresce com o tempo (só no caminho da confiança de outra Tropa: 60% até 100%). */
    private static void crescer(ServerPlayer p) {
        ArautoDados d = dados(p);
        for (String tropa : de(p)) {
            d.ajustar(tropa);
            float f = d.forca(tropa), teto = d.teto(tropa);
            if (!ArautoDados.CONFIANCA.equals(d.modo(tropa)) || f >= teto) continue;
            float novo = Math.min(teto, f + 1);
            d.forca(tropa, novo);
            if ((int) novo / 10 != (int) f / 10 || novo >= teto)
                fala(p, tropa, "arauto.lanterna.confianca_cresce", Math.round(novo));
        }
    }

    /** Enquanto for Arauto, o jogador não usa o segundo anel: ele volta para o inventário. */
    private static void semSegundoAnel(ServerPlayer p) {
        if (!eArauto(p)) return;
        com.lanterna.capability.ModCapabilities.get(p).ifPresent(r -> {
            ItemStack seg = r.segundoSlot().getStackInSlot(0);
            if (seg.isEmpty()) return;
            r.segundoSlot().setStackInSlot(0, ItemStack.EMPTY);
            if (!p.getInventory().add(seg)) p.drop(seg, false);
            p.sendSystemMessage(Component.translatable("arauto.lanterna.sem_segundo").withStyle(ChatFormatting.GOLD));
            com.lanterna.power.RingPowers.sync(p, r);
        });
    }

    // ===================== o Carcereiro do Selo (missão à força) =====================

    static void carcereiro(ServerPlayer p, String tropa) {
        ServerLevel l = p.serverLevel();
        var c = com.lanterna.fonte.Prisao.CELA;
        if (p.distanceToSqr(c.getX() + 0.5, c.getY() + 1, c.getZ() + 40) > 60 * 60) return;
        String marca = CARCEREIRO + ":" + p.getUUID();
        var vivos = l.getEntitiesOfClass(Mob.class, new AABB(c).inflate(200, 120, 200), m -> m.isAlive() && m.getTags().contains(marca));
        if (!vivos.isEmpty()) { for (Mob m : vivos) if (m.getTarget() != p) m.setTarget(p); return; }
        Mob m = EntityType.RAVAGER.create(l);
        if (m == null) return;
        m.moveTo(c.getX() + 0.5, c.getY() + 1, c.getZ() + 36, 180, 0);
        m.finalizeSpawn(l, l.getCurrentDifficultyAt(m.blockPosition()), MobSpawnType.EVENT, null, null);
        m.setPersistenceRequired();
        m.addTag(CARCEREIRO);
        m.addTag(marca);
        m.addTag(CARCEREIRO + "_tropa:" + tropa);
        m.setCustomName(Component.translatable("arauto.lanterna.carcereiro", entidade(tropa)).withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        m.addEffect(new MobEffectInstance(MobEffects.GLOWING, Integer.MAX_VALUE, 0, false, false));
        var vida = m.getAttribute(Attributes.MAX_HEALTH);
        if (vida != null) { vida.setBaseValue(400); m.setHealth(400); }
        var dano = m.getAttribute(Attributes.ATTACK_DAMAGE);
        if (dano != null) dano.setBaseValue(16);
        m.setTarget(p);
        l.addFreshEntity(m);
        l.playSound(null, m.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 2f, 0.5f);
        p.sendSystemMessage(Component.translatable("arauto.lanterna.carcereiro_surge", entidade(tropa)).withStyle(ChatFormatting.RED));
    }

    @SubscribeEvent
    public static void morreu(LivingDeathEvent e) {
        if (!e.getEntity().getTags().contains(CARCEREIRO) || !(e.getEntity().level() instanceof ServerLevel l)) return;
        UUID dono = null;
        String tropa = null;
        for (String t : e.getEntity().getTags()) {
            // 2.13.9: o Carcereiro das ruínas (saga do Necron) também usa "lanterna_carcereiro:<planeta>"; só um código de
            // jogador vale aqui, senão o jogo caía ao matar o das ruínas
            if (t.startsWith(CARCEREIRO + ":")) {
                try { dono = UUID.fromString(t.substring(CARCEREIRO.length() + 1)); } catch (IllegalArgumentException ignored) {}
            }
            if (t.startsWith(CARCEREIRO + "_tropa:")) tropa = t.substring(CARCEREIRO.length() + 7);
        }
        if (dono == null || tropa == null || !(l.getPlayerByUUID(dono) instanceof ServerPlayer p)) return;
        FonteDados.chamado(p, "arauto_carcereiro:" + tropa, 1);
        p.sendSystemMessage(Component.translatable("arauto.lanterna.carcereiro_morto").withStyle(ChatFormatting.GOLD));
        MissionManager.evaluate(p, MissionManager.data(p));
    }

    /** Teste/administração: a entidade volta para a prisão. */
    public static void prender(net.minecraft.server.MinecraftServer s, String tropa) {
        ArautoDados.get(s).prender(tropa);
        Selo.somar(s, tropa, 100);
        for (ServerPlayer q : s.getPlayerList().getPlayers()) {
            tag(q).putInt("vig_" + tropa, 0);
            if (tropa.equals(Fonte.fonteDe(q.level()))) Selo.enviar(q, tropa);
        }
    }

    private Arautos() {}
}
