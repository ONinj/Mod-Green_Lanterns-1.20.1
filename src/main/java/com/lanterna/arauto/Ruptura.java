package com.lanterna.arauto;

import com.lanterna.LanternaMod;
import com.lanterna.fonte.Fonte;
import com.lanterna.fonte.FonteDados;
import com.lanterna.fonte.Selo;
import com.lanterna.mission.MissionManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 1.6.4: a Ruptura do Selo: romper as correntes agora, sem esperar o selo ceder sozinho (1% a cada 2 minutos).
 * Serve para o caminho da confiança e para "só libertar" (não para o caminho à força, que tem o seu).
 * <ul>
 *  <li>Começa pelo texto clicável [Romper o selo] ao falar com a entidade (ou /lantern arauto caminho romper).</li>
 *  <li>Por 4 minutos, o laser de qualquer anel nas correntes quebra o selo: −1% a cada meio segundo, −2% no caminho
 *      da confiança (ela ajuda por dentro). Sem castigo dos dois anéis e sem zerar a vigília.</li>
 *  <li>A Bateria Central defende a prisão: a cada 20 segundos surgem Guardiões do Selo (vexes que brilham).</li>
 *  <li>Se o tempo acabar, o jogador morrer ou sair da Fonte, a ruptura falha e as correntes voltam à força de antes.</li>
 *  <li>Selo em 0%: na confiança, ela sai assim que a vigília (e as tarefas, se for de outra cor) estiverem feitas; fora
 *      dela aparece o [Só libertar].</li>
 * </ul>
 */
public final class Ruptura {
    /** Duração da ruptura (ticks) e intervalo entre as levas de guardiões. */
    public static final int DURACAO = 4 * 60 * 20, LEVA = 20 * 20;
    static final String GUARDIAO = "lanterna_guardiao_selo";

    private static CompoundTag tag(ServerPlayer p) { return Arautos.tag(p); }

    public static boolean rompendo(ServerPlayer p, String tropa) {
        CompoundTag t = tag(p);
        return tropa.equals(t.getString("rup_tropa")) && t.getLong("rup_fim") > p.serverLevel().getGameTime();
    }

    /** Começa a ruptura (o jogador já está dentro da Fonte da entidade presa). */
    static int comecar(ServerPlayer p, String tropa) {
        String a = ArautoMissoes.ativa(p);
        if (a != null && !a.equals("arauto_" + tropa + "_5")) {
            p.sendSystemMessage(Component.translatable("arauto.lanterna.romper_nao").withStyle(ChatFormatting.GRAY));
            return 0;
        }
        float forca = Selo.forca(p.server, tropa);
        if (forca <= 0) {
            p.sendSystemMessage(Component.translatable("arauto.lanterna.romper_ja_caiu").withStyle(ChatFormatting.GRAY));
            return 0;
        }
        if (rompendo(p, tropa)) {
            p.sendSystemMessage(Component.translatable("arauto.lanterna.romper_andando").withStyle(ChatFormatting.GRAY));
            return 0;
        }
        long agora = p.serverLevel().getGameTime();
        CompoundTag t = tag(p);
        t.putString("rup_tropa", tropa);
        t.putLong("rup_fim", agora + DURACAO);
        t.putFloat("rup_antes", forca);
        t.putLong("rup_leva", agora + 60);
        p.sendSystemMessage(Component.translatable("arauto.lanterna.romper_inicio", Arautos.entidade(tropa), DURACAO / 1200).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
        Arautos.fala(p, tropa, ArautoMissoes.confiando(p, tropa) ? "arauto.lanterna.romper_reacao_confianca" : "arauto.lanterna.romper_reacao");
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.5f, 0.5f);
        LanternaMod.LOGGER.info("Lanterna: {} começou a romper o selo de {} ({}%)", p.getGameProfile().getName(), tropa, Math.round(forca));
        return 1;
    }

    /** O laser nas correntes durante a ruptura (Selo.laser, a cada meio segundo). */
    public static void laser(ServerPlayer p, String tropa, Vec3 ponto) {
        ServerLevel l = p.serverLevel();
        float menos = ArautoMissoes.confiando(p, tropa) ? 2 : 1;
        Selo.somar(p.server, tropa, -menos);
        l.sendParticles(ParticleTypes.ELECTRIC_SPARK, ponto.x, ponto.y, ponto.z, 18, 0.4, 0.4, 0.4, 0.2);
        l.sendParticles(ParticleTypes.CRIT, ponto.x, ponto.y, ponto.z, 8, 0.3, 0.3, 0.3, 0.3);
        l.playSound(null, p.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.9f, 0.7f + l.random.nextFloat() * 0.3f);
        long falta = (tag(p).getLong("rup_fim") - l.getGameTime() + 19) / 20;
        p.displayClientMessage(Component.translatable("arauto.lanterna.romper_progresso", Math.round(Selo.forca(p.server, tropa)), falta).withStyle(ChatFormatting.AQUA), true);
        for (ServerPlayer q : l.players()) Selo.enviar(q, tropa);
        if (Selo.forca(p.server, tropa) <= 0) terminar(p, tropa, true);
    }

    /** A cada segundo (Arautos.tick): os guardiões, o tempo e quem saiu da Fonte. */
    static void tick(ServerPlayer p) {
        CompoundTag t = tag(p);
        String tropa = t.getString("rup_tropa");
        if (tropa.isEmpty()) return;
        long agora = p.serverLevel().getGameTime();
        if (!tropa.equals(Fonte.fonteDe(p.level())) || !p.isAlive() || ArautoDados.get(p.server).livre(tropa)) { terminar(p, tropa, false); return; }
        if (Selo.forca(p.server, tropa) <= 0) { terminar(p, tropa, true); return; }
        if (agora >= t.getLong("rup_fim")) { terminar(p, tropa, false); return; }
        if (agora >= t.getLong("rup_leva")) {
            t.putLong("rup_leva", agora + LEVA);
            guardioes(p, tropa);
        }
    }

    private static void guardioes(ServerPlayer p, String tropa) {
        ServerLevel l = p.serverLevel();
        String marca = GUARDIAO + ":" + p.getUUID();
        int vivos = l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(80), m -> m.isAlive() && m.getTags().contains(marca)).size();
        int novos = Math.min(2, 6 - vivos);
        var c = com.lanterna.fonte.Prisao.CELA;
        for (int i = 0; i < novos; i++) {
            Mob m = EntityType.VEX.create(l);
            if (m == null) return;
            double a = l.random.nextDouble() * Math.PI * 2;
            m.moveTo(c.getX() + 0.5 + Math.cos(a) * 14, c.getY() + 18, c.getZ() + 0.5 + Math.sin(a) * 14, 0, 0);
            m.finalizeSpawn(l, l.getCurrentDifficultyAt(m.blockPosition()), MobSpawnType.EVENT, null, null);
            m.addTag(GUARDIAO);
            m.addTag(marca);
            m.setCustomName(Component.translatable("arauto.lanterna.guardiao").withStyle(ChatFormatting.AQUA));
            m.addEffect(new MobEffectInstance(MobEffects.GLOWING, DURACAO, 0, false, false));
            var vida = m.getAttribute(Attributes.MAX_HEALTH);
            if (vida != null) { vida.setBaseValue(24); m.setHealth(24); }
            m.setTarget(p);
            l.addFreshEntity(m);
        }
        if (novos > 0) {
            l.playSound(null, p.blockPosition(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 1.2f, 0.7f);
            p.displayClientMessage(Component.translatable("arauto.lanterna.guardioes").withStyle(ChatFormatting.RED), true);
        }
    }

    private static void terminar(ServerPlayer p, String tropa, boolean rompeu) {
        CompoundTag t = tag(p);
        float antes = t.getFloat("rup_antes");
        t.remove("rup_tropa"); t.remove("rup_fim"); t.remove("rup_antes"); t.remove("rup_leva");
        ServerLevel l = p.serverLevel();
        for (Mob m : l.getEntitiesOfClass(Mob.class, new AABB(com.lanterna.fonte.Prisao.CELA).inflate(200, 120, 200), m -> m.getTags().contains(GUARDIAO + ":" + p.getUUID())))
            m.discard();
        if (ArautoDados.get(p.server).livre(tropa)) return;
        if (!rompeu) {
            // as correntes se refazem
            Selo.somar(p.server, tropa, antes - Selo.forca(p.server, tropa));
            for (ServerPlayer q : p.server.getPlayerList().getPlayers()) if (tropa.equals(Fonte.fonteDe(q.level()))) Selo.enviar(q, tropa);
            p.sendSystemMessage(Component.translatable("arauto.lanterna.romper_falhou", Math.round(antes)).withStyle(ChatFormatting.RED));
            l.playSound(null, p.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.2f, 0.6f);
            return;
        }
        var c = com.lanterna.fonte.Prisao.CELA;
        l.sendParticles(ParticleTypes.END_ROD, c.getX() + 0.5, c.getY() + 20, c.getZ() + 0.5, 160, 12, 6, 16, 0.3);
        for (ServerPlayer q : l.players()) {
            q.playNotifySound(SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 2f, 0.4f);
            Selo.enviar(q, tropa);
        }
        LanternaMod.LOGGER.info("Lanterna: {} rompeu o selo de {}", p.getGameProfile().getName(), tropa);
        if (ArautoMissoes.confiando(p, tropa)) {
            boolean pronto = Arautos.vigilia(p, tropa) >= Arautos.VIGILIA;
            p.sendSystemMessage(Component.translatable(pronto ? "arauto.lanterna.romper_ok_confianca" : "arauto.lanterna.romper_ok_vigilia",
                    Math.max(0, (Arautos.VIGILIA - Arautos.vigilia(p, tropa) + 59) / 60)).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
            MissionManager.evaluate(p, MissionManager.data(p));
        } else {
            p.sendSystemMessage(Component.translatable("arauto.lanterna.romper_ok").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
            ArautoMissoes.opcoes(p, tropa);
        }
    }

    private Ruptura() {}
}
