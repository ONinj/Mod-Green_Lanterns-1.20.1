package com.lanterna.parallax;

import com.lanterna.LanternaMod;
import com.lanterna.fonte.FonteDados;
import com.lanterna.mission.LoreData;
import com.lanterna.mission.MissionManager;
import com.lanterna.terra.TerraSite;
import com.lanterna.util.LugarSeguro;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * 1.7.0: Capítulo 7 da linha do herói, Hora Zero. O Dario, com o poder da Bateria Central, tenta refazer a realidade
 * para trazer Porto Celeste de volta: o tempo se rasga em volta da Vila Aurora.
 * <pre>
 *  parallax_19  As Fendas do Tempo   três fendas em volta de Aurora: vencer os Ecos do Tempo que saem de cada uma e
 *                                    selar a fenda (ficar 5 s dentro dela)
 *  parallax_20  Aurora Se Apaga      Aurora começa a sumir: defender o centro da vila de três ondas
 * </pre>
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class HoraZero {
    static final String DARIO = "Dario Vale";
    static final int COR_DARIO = 0xF2C230;
    /** Onde ficam as fendas, em volta do centro de Aurora. */
    private static final int[][] FENDAS = {{150, 40}, {-130, 110}, {30, -170}};
    private static final int SELAR = 100;

    @Nullable
    public static BlockPos fenda(int i) {
        BlockPos c = TerraSite.centro;
        if (c == null) return null;
        return new BlockPos(c.getX() + FENDAS[i - 1][0], 0, c.getZ() + FENDAS[i - 1][1]);
    }

    @Nullable
    public static BlockPos aurora() {
        BlockPos c = TerraSite.centro;
        return c == null ? null : new BlockPos(c.getX(), 0, c.getZ());
    }

    private static double dist(ServerPlayer p, BlockPos b) { return Math.hypot(p.getX() - b.getX() - 0.5, p.getZ() - b.getZ() - 0.5); }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 10 != 6) return;
        LoreData d = MissionManager.data(p);
        if (d == null || !p.level().dimension().equals(Level.OVERWORLD)) return;
        if (d.isActive("parallax_19")) fendas(p);
        else if (d.isActive("parallax_20")) apagando(p);
    }

    // ===================== as fendas =====================

    private static void desenhar(ServerLevel l, Vec3 c, long t) {
        // um anel de pé, girando: metade verde (a vontade do Dario), metade amarela (o medo que vaza)
        for (int k = 0; k < 28; k++) {
            double a = Math.PI * 2 * k / 28 + t * 0.05;
            double x = c.x + Math.cos(a) * 3.6, y = c.y + Math.sin(a) * 3.6;
            l.sendParticles(k % 2 == 0 ? Ondas.VERDE : Ondas.MEDO, x, y, c.z, 1, 0.02, 0.02, 0.02, 0);
        }
        l.sendParticles(ParticleTypes.PORTAL, c.x, c.y, c.z, 24, 1.4, 1.4, 0.3, 0.6);
        l.sendParticles(ParticleTypes.REVERSE_PORTAL, c.x, c.y, c.z, 8, 1.0, 1.0, 0.2, 0.05);
    }

    private static Vec3 centro(ServerLevel l, BlockPos b) {
        Vec3 s = LugarSeguro.superficie(l, b.getX(), b.getZ());
        return new Vec3(b.getX() + 0.5, s.y + 4, b.getZ() + 0.5);
    }

    private static void fendas(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        boolean todas = true;
        for (int i = 1; i <= 3; i++) {
            if (FonteDados.chamado(p, "parallax:fenda_" + i) >= 1) continue;
            todas = false;
            BlockPos b = fenda(i);
            if (b == null) return;
            double d = dist(p, b);
            if (d > 140) continue;
            Vec3 c = centro(l, b);
            desenhar(l, c, l.getGameTime());
            if (d > 20) continue;
            String grupo = "fenda_" + i, fase = "parallax:fz_" + i;
            int f = FonteDados.chamado(p, fase);
            if (f == 0) {
                Ondas.fala(p, DARIO, COR_DARIO, "parallax.lanterna.fenda_dario_" + i);
                List<EntityType<? extends Mob>> t = new ArrayList<>();
                t.add(EntityType.VINDICATOR); t.add(EntityType.STRAY); t.add(EntityType.STRAY); t.add(EntityType.HUSK); t.add(EntityType.HUSK);
                if (i == 3) { t.add(EntityType.VEX); t.add(EntityType.VEX); }
                Ondas.soltar(p, grupo, c, 6, t, "parallax.lanterna.eco_tempo", 0x7FD0FF, 1.5);
                l.playSound(null, b.above(70), SoundEvents.PORTAL_TRIGGER, SoundSource.HOSTILE, 1f, 0.6f);
                FonteDados.chamado(p, fase, 1);
                return;
            }
            if (!Ondas.vivas(p, grupo).isEmpty()) return;
            // selar: ficar dentro da fenda
            int s = FonteDados.chamado(p, "parallax:fz_sel_" + i);
            if (p.position().distanceTo(c) > 7) {
                if (p.tickCount % 40 == 6) p.displayClientMessage(Component.translatable("parallax.lanterna.fenda_entre").withStyle(ChatFormatting.AQUA), true);
                return;
            }
            s += 10;
            FonteDados.chamado(p, "parallax:fz_sel_" + i, s);
            p.displayClientMessage(Component.translatable("parallax.lanterna.fenda_selando", Math.min(100, s * 100 / SELAR)).withStyle(ChatFormatting.GREEN), true);
            l.sendParticles(Ondas.VERDE, p.getX(), p.getY() + 1, p.getZ(), 20, 0.6, 0.8, 0.6, 0.05);
            if (s < SELAR) return;
            FonteDados.chamado(p, "parallax:fenda_" + i, 1);
            l.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
            l.playSound(null, BlockPos.containing(c), SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 0.8f, 1.4f);
            p.sendSystemMessage(Component.translatable("parallax.lanterna.fenda_selada", i).withStyle(ChatFormatting.GREEN));
            MissionManager.evaluate(p, MissionManager.data(p));
            return;
        }
        if (todas) MissionManager.evaluate(p, MissionManager.data(p));
    }

    // ===================== Aurora se apaga =====================

    private static void apagando(ServerPlayer p) {
        if (FonteDados.chamado(p, "parallax:aurora") >= 1) return;
        BlockPos b = aurora();
        if (b == null || dist(p, b) > 60) return;
        ServerLevel l = p.serverLevel();
        Vec3 c = new Vec3(b.getX() + 0.5, LugarSeguro.superficie(l, b.getX(), b.getZ()).y, b.getZ() + 0.5);
        // a vila "pisca": luz subindo das casas, como se estivesse sendo apagada
        for (int k = 0; k < 6; k++)
            l.sendParticles(ParticleTypes.END_ROD, c.x + (l.random.nextDouble() - 0.5) * 70, c.y + l.random.nextDouble() * 8, c.z + (l.random.nextDouble() - 0.5) * 70, 1, 0, 0.3, 0, 0.05);
        int onda = FonteDados.chamado(p, "parallax:au_onda");
        if (!Ondas.vivas(p, "aurora").isEmpty()) return;
        if (onda >= 3) {
            FonteDados.chamado(p, "parallax:aurora", 1);
            Ondas.fala(p, DARIO, COR_DARIO, "parallax.lanterna.aurora_dario_fim");
            Ondas.titulo(p, "parallax.lanterna.cap7_titulo", "parallax.lanterna.cap7_sub", ChatFormatting.AQUA);
            MissionManager.evaluate(p, MissionManager.data(p));
            return;
        }
        Ondas.fala(p, DARIO, COR_DARIO, "parallax.lanterna.aurora_dario_" + (onda + 1));
        List<EntityType<? extends Mob>> t = new ArrayList<>();
        for (int i = 0; i < 4 + onda * 2; i++) t.add(i % 3 == 0 ? EntityType.STRAY : EntityType.HUSK);
        if (onda >= 1) { t.add(EntityType.VEX); t.add(EntityType.VEX); }
        if (onda == 2) { t.add(EntityType.VINDICATOR); t.add(EntityType.EVOKER); }
        Ondas.soltar(p, "aurora", c, 22, t, "parallax.lanterna.eco_tempo", 0x7FD0FF, 1.5 + onda * 0.5);
        p.sendSystemMessage(Component.translatable("parallax.lanterna.aurora_onda_" + (onda + 1)).withStyle(ChatFormatting.AQUA));
        FonteDados.chamado(p, "parallax:au_onda", onda + 1);
    }

    public static void zerar(ServerPlayer p) {
        Ondas.limpar(p, "");
        for (int i = 1; i <= 3; i++) for (String k : new String[]{"parallax:fenda_", "parallax:fz_", "parallax:fz_sel_"}) FonteDados.chamado(p, k + i, 0);
        FonteDados.chamado(p, "parallax:aurora", 0);
        FonteDados.chamado(p, "parallax:au_onda", 0);
    }

    private HoraZero() {}
}
