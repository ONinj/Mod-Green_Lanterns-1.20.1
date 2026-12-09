package com.lanterna.client.necron;

import com.lanterna.LanternaMod;
import com.lanterna.necron.Cenas;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.List;

/**
 * 0.58.0: as cutscenes no mundo da saga do Necron. Cada cena tem planos de câmera (posição e para onde olhar), faixas
 * de cinema, legendas com entrada e saída suaves, transições (branco, preto, roxo) e os sons dos momentos fortes.
 *
 *   queda      o Necron vencido: fica de pé, cai de joelhos e se desfaz em almas; a câmera sobe e mostra a cratera
 *   despertar  o Embrião acorda no Santuário, sobe pelo poço, desce do céu sobre a cratera e solta a onda de luz
 *   juramento  o Arauto ajoelha diante do Necron (linha corrompida)
 *   noite      o Embrião apagado entra no peito do Necron e a noite cobre a Terra
 *   espectro   a sombra do jogador se levanta do chão
 *   parallax   no escuro, um olho amarelo se abre (a visão de Korugar; e a versão curta, no anel negro)
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CenaMundo {
    private static String id = "";
    private static int t = -1, dur;
    private static Vec3[] a = new Vec3[0];
    private static Atores atores;

    public static void receber(String nome, List<Vec3> ancoras) {
        id = nome;
        a = ancoras.toArray(new Vec3[0]);
        dur = Cenas.duracao(nome);
        t = 0;
        var mc = Minecraft.getInstance();
        mc.getToasts().clear();
        if (mc.screen != null && !(mc.screen instanceof net.minecraft.client.gui.screens.ChatScreen)) mc.setScreen(null);
    }

    public static boolean ativa() { return t >= 0; }

    private static Vec3 anc(int i) { return i < a.length ? a[i] : Minecraft.getInstance().player.position(); }

    private static float faixa(float x, float de, float ate) { return Mth.clamp((x - de) / (ate - de), 0, 1); }

    private static float suave(float x) { x = Mth.clamp(x, 0, 1); return x * x * (3 - 2 * x); }

    /** Para onde olhar: yaw e pitch do Minecraft. */
    private static double[] olhar(Vec3 cam, Vec3 alvo) {
        Vec3 d = alvo.subtract(cam);
        return new double[]{cam.x, cam.y, cam.z, Math.toDegrees(Math.atan2(-d.x, d.z)), Math.toDegrees(-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)))};
    }

    /** Direção horizontal de a para b (normalizada). */
    private static Vec3 dir(Vec3 de, Vec3 para) {
        Vec3 d = para.subtract(de).multiply(1, 0, 1);
        return d.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : d.normalize();
    }

    private static Vec3 lado(Vec3 d) { return new Vec3(-d.z, 0, d.x); }

    // ===================== tick: sons e partículas da cena =====================

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || t < 0) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) { t = -1; return; }
        t++;
        // 1.0.2: uma falha na cena encerra a cena (com o erro no registro), nunca o jogo
        try { efeitos(mc); } catch (Throwable ex) { com.lanterna.LanternaMod.LOGGER.error("Lanterna: falha na cena {}", id, ex); t = dur + 1; }
        if (t > dur) { t = -1; Atores.ajoelhar = 0; }
    }

    private static void som(SoundEvent s, float vol, float tom) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, tom, vol));
    }

    private static void efeitos(Minecraft mc) {
        var l = mc.level;
        switch (id) {
            case "queda" -> {
                Vec3 n = anc(0);
                if (t == 95) som(SoundEvents.ANVIL_LAND, 0.6f, 0.5f);
                if (t > 140 && t < 210) for (int k = 0; k < 6; k++)
                    l.addParticle(t % 3 == 0 ? ParticleTypes.SOUL : ParticleTypes.SCULK_SOUL, n.x + (l.random.nextDouble() - 0.5) * 1.6,
                            n.y + 0.2 + l.random.nextDouble() * 2.6 * (1 - faixa(t, 150, 205)), n.z + (l.random.nextDouble() - 0.5) * 1.6, 0, 0.06 + l.random.nextDouble() * 0.05, 0);
                if (t == 140) som(SoundEvents.SOUL_ESCAPE, 1f, 0.6f);
                if (t == 205) { som(SoundEvents.BEACON_ACTIVATE, 1f, 1.2f); for (int k = 0; k < 80; k++)
                    l.addParticle(ParticleTypes.END_ROD, n.x, n.y + 1.2, n.z, (l.random.nextDouble() - 0.5) * 0.5, l.random.nextDouble() * 0.4, (l.random.nextDouble() - 0.5) * 0.5); }
            }
            case "despertar" -> {
                if (t < 100 && t % (t < 50 ? 20 : 10) == 0) som(SoundEvents.WARDEN_HEARTBEAT, 1f, 1.2f + t / 200f);
                if (t == 170) som(SoundEvents.BEACON_POWER_SELECT, 1f, 1.5f);
                if (t == 400) som(SoundEvents.END_PORTAL_SPAWN, 0.8f, 1.4f);
            }
            case "juramento" -> {
                if (t % 30 == 0 && t < 200) som(SoundEvents.WARDEN_HEARTBEAT, 0.9f, 0.6f);
                if (t == 200) som(SoundEvents.WITHER_SPAWN, 0.7f, 0.6f);
            }
            case "noite" -> {
                if (t == 150) som(SoundEvents.BEACON_DEACTIVATE, 1f, 0.5f);
                if (t == 160) som(SoundEvents.WITHER_SPAWN, 0.9f, 0.4f);
                if (t > 40 && t < 155) {
                    Vec3 e = embriaoEscuro(t);
                    l.addParticle(ParticleTypes.SCULK_SOUL, e.x + (l.random.nextDouble() - 0.5) * 0.6, e.y + (l.random.nextDouble() - 0.5) * 0.6, e.z + (l.random.nextDouble() - 0.5) * 0.6, 0, 0.01, 0);
                }
            }
            case "espectro" -> {
                if (t == 2) som(SoundEvents.SOUL_ESCAPE, 1f, 0.5f);
                if (t == 55) som(SoundEvents.WARDEN_EMERGE, 0.8f, 1.2f);
                if (t < 60) { Vec3 s = anc(0); for (int k = 0; k < 4; k++)
                    l.addParticle(ParticleTypes.SCULK_SOUL, s.x + (l.random.nextDouble() - 0.5), s.y + 0.1, s.z + (l.random.nextDouble() - 0.5), 0, 0.05, 0); }
            }
            case "medo_partida" -> {
                // o Necron sobe no céu, longe, e parte: uma coluna de fumaça negra subindo e sumindo
                Vec3 c = anc(0).add(70, 0, 50);
                if (t > 20 && t < 200) for (int k = 0; k < 10; k++)
                    l.addParticle(ParticleTypes.LARGE_SMOKE, c.x + (l.random.nextDouble() - 0.5) * 14, c.y + (t - 20) * 0.6 + l.random.nextDouble() * 12, c.z + (l.random.nextDouble() - 0.5) * 14, 0, 0.6, 0);
                if (t > 20 && t < 200) for (int k = 0; k < 6; k++)
                    l.addParticle(ParticleTypes.SQUID_INK, c.x + (l.random.nextDouble() - 0.5) * 10, c.y + (t - 20) * 0.6, c.z + (l.random.nextDouble() - 0.5) * 10, 0, 0.3, 0);
                if (t == 30) som(SoundEvents.WITHER_SPAWN, 0.6f, 0.5f);
                if (t == 170) som(SoundEvents.WITHER_DEATH, 0.35f, 0.4f);
            }
            case "medo_purificacao" -> {
                // sete luzes descem e prendem o Arauto; a luz branca parte o anel negro
                Vec3 p0 = anc(0).add(0, 1.1, 0);
                if (t > 60 && t < 235) for (int i = 0; i < 7; i++) {
                    double a = i * Math.PI * 2 / 7;
                    Vec3 de = anc(0).add(Math.cos(a) * 6, 3.4, Math.sin(a) * 6);
                    double f = l.random.nextDouble();
                    Vec3 v = de.lerp(p0, f);
                    l.addParticle(ParticleTypes.END_ROD, v.x, v.y, v.z, 0, 0, 0);
                }
                if (t > 120 && t < 235 && t % 2 == 0) l.addParticle(ParticleTypes.SQUID_INK, p0.x, p0.y, p0.z, (l.random.nextDouble() - 0.5) * 0.3, 0.15, (l.random.nextDouble() - 0.5) * 0.3);
                if (t == 62) som(SoundEvents.BEACON_ACTIVATE, 1f, 0.7f);
                if (t == 150) som(SoundEvents.WARDEN_HEARTBEAT, 1f, 0.6f);
                if (t == 230) som(SoundEvents.GLASS_BREAK, 1f, 0.5f);
            }
            case "medo_aurora" -> {
                Vec3 c = anc(0);
                for (int k = 0; k < 6; k++) l.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                        c.x + (l.random.nextDouble() - 0.5) * 120, c.y + 1 + l.random.nextDouble() * 6, c.z + (l.random.nextDouble() - 0.5) * 120, 0, 0.07, 0);
                if (t == 20) som(SoundEvents.AMBIENT_CAVE.get(), 0.8f, 0.6f);
            }
            case "medo_guardiao" -> {
                // o Guardião fala; o jogador não entrega o anel: um feixe da cor do anel e o Guardião cai
                Vec3 p0 = anc(0).add(0, 1.2, 0), g = anc(1).add(0, 1.2, 0);
                if (t > 170 && t < 226) for (int k = 0; k < 12; k++) { Vec3 v = p0.lerp(g, l.random.nextDouble()); l.addParticle(ParticleTypes.END_ROD, v.x, v.y, v.z, 0, 0, 0); }
                if (t == 60) som(SoundEvents.BEACON_AMBIENT, 1f, 0.5f);
                if (t == 172) som(SoundEvents.BEACON_POWER_SELECT, 1f, 0.5f);
                if (t == 226) som(SoundEvents.WARDEN_SONIC_BOOM, 0.6f, 1.2f);
            }
            case "bateria_reconstrucao" -> {
                // a luz sobe em espiral até o vidro partido e o fecha
                Vec3 c = anc(0);
                for (int k = 0; k < 6; k++) {
                    double a = t * 0.25 + k * Math.PI / 3, r = 7 - Math.min(6, t / 30.0), y = c.y - 14 + (t * 0.08 + k) % 16;
                    l.addParticle(ParticleTypes.END_ROD, c.x + Math.cos(a) * r, y, c.z + Math.sin(a) * r, 0, 0.05, 0);
                }
                if (t > 150) for (int k = 0; k < 10; k++)
                    l.addParticle(ParticleTypes.FIREWORK, c.x + (l.random.nextDouble() - 0.5) * 6, c.y + (l.random.nextDouble() - 0.5) * 6, c.z + (l.random.nextDouble() - 0.5) * 6, 0, 0, 0);
                if (t == 150) som(SoundEvents.BEACON_ACTIVATE, 1f, 1.2f);
            }
            case "medo_redencao" -> {
                // o Parallax sai do corpo: fumaça amarela sobe e se desfaz; uma luz limpa fica no lugar
                Vec3 c = anc(0);
                if (t > 20 && t < 150) for (int k = 0; k < 10; k++)
                    l.addParticle(ParticleTypes.LARGE_SMOKE, c.x + (l.random.nextDouble() - 0.5) * 2, c.y + 1 + l.random.nextDouble() * 2, c.z + (l.random.nextDouble() - 0.5) * 2, 0, 0.25, 0);
                if (t > 150 && t < 240) for (int k = 0; k < 6; k++)
                    l.addParticle(ParticleTypes.END_ROD, c.x + (l.random.nextDouble() - 0.5) * 3, c.y + l.random.nextDouble() * 3, c.z + (l.random.nextDouble() - 0.5) * 3, 0, 0.05, 0);
                if (t == 20) som(SoundEvents.WITHER_DEATH, 0.5f, 1.4f);
                if (t == 150) som(SoundEvents.BEACON_ACTIVATE, 1f, 1.2f);
            }
            case "prisao_vazia" -> {
                // o medo amarelo escorrendo da Bateria rachada; o estalo do vidro
                Vec3 b = anc(0);
                if (t == 8 || t == 70) som(SoundEvents.GLASS_BREAK, 1f, 0.5f);
                if (t % 22 == 0) som(SoundEvents.WARDEN_HEARTBEAT, 0.6f, 1.7f);
                if (t == 150) som(SoundEvents.ELDER_GUARDIAN_CURSE, 0.3f, 0.8f);
                for (int k = 0; k < 4; k++)
                    l.addParticle(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1f, 0.82f, 0.12f), 1.8f),
                            b.x + (l.random.nextDouble() - 0.5) * 3, b.y + 1 + l.random.nextDouble() * 9, b.z + (l.random.nextDouble() - 0.5) * 3, 0, 0.05, 0);
            }
            case "porto_ataque" -> {
                // a tempestade de medo caindo sobre a cidade
                Vec3 c = anc(0);
                if (t > 80 && t < 250) for (int k = 0; k < 40; k++)
                    l.addParticle(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1f, 0.78f, 0.1f), 3f),
                            c.x + (l.random.nextDouble() - 0.5) * 190, c.y + 50 + l.random.nextDouble() * 30, c.z + (l.random.nextDouble() - 0.5) * 190, 0, -0.9, 0);
                if (t > 80 && t < 250 && t % 2 == 0) l.addParticle(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE,
                        c.x + (l.random.nextDouble() - 0.5) * 170, c.y + 2 + l.random.nextDouble() * 20, c.z + (l.random.nextDouble() - 0.5) * 170, 0, 0.08, 0);
                if (t == 86) som(SoundEvents.LIGHTNING_BOLT_THUNDER, 1f, 0.5f);
                if (t == 100) som(SoundEvents.ELDER_GUARDIAN_CURSE, 0.5f, 0.5f);
                if (t == 240) som(SoundEvents.WARDEN_HEARTBEAT, 1f, 0.6f);
            }
            case "porto_luz" -> {
                Vec3 d = anc(0);
                // a luz verde girando em volta do Dario; o amarelo no anel quando a cidade termina de subir
                if (t < 240) for (int k = 0; k < 3; k++) {
                    double ang = t * 0.25 + k * 2.1;
                    l.addParticle(net.minecraft.core.particles.ParticleTypes.END_ROD, d.x + Math.cos(ang) * 1.2, d.y + 0.3 + (t % 40) / 20.0, d.z + Math.sin(ang) * 1.2, 0, 0.02, 0);
                }
                if ((t > 175 && t < 235) || t > 250) l.addParticle(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1f, 0.82f, 0.12f), 1.2f),
                        d.x + (l.random.nextDouble() - 0.5) * 0.6, d.y + 1.1, d.z + (l.random.nextDouble() - 0.5) * 0.6, 0, 0.02, 0);
                if (t == 80) som(SoundEvents.BEACON_ACTIVATE, 1f, 1f);
                if (t == 180) som(SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 0.5f);
                if (t == 250) som(SoundEvents.WARDEN_HEARTBEAT, 0.8f, 1.5f);
            }
            case "oa_queda" -> {
                if (t == 60) som(SoundEvents.BELL_BLOCK, 1f, 0.5f);
                if (t == 178) som(SoundEvents.BEACON_DEACTIVATE, 0.8f, 1.4f);
                if (t > 530 && t < 600 && t % 16 == 0) som(SoundEvents.WARDEN_HEARTBEAT, 1f, 1.4f);
            }
            case "ferido_envio", "ferido_envio_vivo" -> {
                if (t == 8) som(SoundEvents.BEACON_POWER_SELECT, 1f, 1.3f);
                if (t == 40) som(SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.5f);
            }
            case "rastro_memoria" -> {
                // a memória do anel: luz verde que vira amarela em volta do ferido, e o anel sendo arrancado
                Vec3 f = anc(0);
                for (int k = 0; k < 2; k++) {
                    double ang = t * 0.18 + k * Math.PI;
                    boolean amarelo = t > 120;
                    l.addParticle(new net.minecraft.core.particles.DustParticleOptions(amarelo ? new org.joml.Vector3f(1f, 0.8f, 0.12f) : new org.joml.Vector3f(0.17f, 0.85f, 0.29f), 1.8f),
                            f.x + Math.cos(ang) * 3, f.y + 1 + Math.sin(t * 0.07) * 1.5, f.z + Math.sin(ang) * 3, 0, 0, 0);
                }
                if (t > 150 && t < 175) for (int k = 0; k < 6; k++) l.addParticle(net.minecraft.core.particles.ParticleTypes.END_ROD,
                        f.x, f.y + 1.2, f.z, (l.random.nextDouble() - 0.5) * 0.6, (l.random.nextDouble() - 0.5) * 0.6, (l.random.nextDouble() - 0.5) * 0.6);
                if (t == 20) som(SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 0.7f);
                if (t == 120) som(SoundEvents.WARDEN_HEARTBEAT, 1f, 1.4f);
                if (t == 155) som(SoundEvents.GLASS_BREAK, 1f, 0.6f);
                if (t == 230) som(SoundEvents.BEACON_DEACTIVATE, 1f, 0.5f);
            }
            case "parallax_fuga" -> {
                if (t > 20 && t < 200 && t % 18 == 0) som(SoundEvents.WARDEN_HEARTBEAT, 0.8f, 1.6f);
                if (t == 110 || t == 140) som(SoundEvents.GLASS_BREAK, 0.9f, 0.5f);
                if (t == 200) som(SoundEvents.ELDER_GUARDIAN_CURSE, 0.5f, 0.6f);
                if (t == 215) som(SoundEvents.PHANTOM_SWOOP, 1f, 0.5f);
            }
            case "parallax", "parallax_anel" -> {
                int ritmo = t < 100 ? 24 : 16;
                if (t > 20 && t % ritmo == 0) som(SoundEvents.WARDEN_HEARTBEAT, 0.8f, 1.6f);
                if (t == 60) som(SoundEvents.ELDER_GUARDIAN_CURSE, 0.35f, 0.7f);
            }
            default -> {}
        }
    }

    // ===================== câmera =====================

    public static double[] camera(Entity e, float pt) {
        try { return cameraCena(e, pt); }
        catch (Throwable ex) { com.lanterna.LanternaMod.LOGGER.error("Lanterna: falha na câmera da cena {}", id, ex); t = -1; return null; }
    }

    private static double[] cameraCena(Entity e, float pt) {
        var mc = Minecraft.getInstance();
        if (t < 0 || e != mc.player || mc.level == null) return null;
        float tt = t + pt;
        return switch (id) {
            case "queda" -> camQueda(tt);
            case "despertar" -> camDespertar(tt);
            case "juramento" -> camJuramento(tt);
            case "noite" -> camNoite(tt);
            case "espectro" -> camEspectro(tt);
            case "prisao_vazia" -> camPrisao(tt);
            case "medo_partida" -> {
                float k = suave(faixa(tt, 0, 220));
                Vec3 p0 = anc(0);
                yield olhar(p0.add(-4, 2 + 10 * k, -4), p0.add(70, 10 + (tt - 20) * 0.55, 50));
            }
            case "medo_purificacao" -> {
                Vec3 p0 = anc(0);
                double ang = tt * 0.012, r = 9 - 3 * suave(faixa(tt, 100, 230));
                yield olhar(p0.add(Math.cos(ang) * r, 3.5, Math.sin(ang) * r), p0.add(0, 1.4, 0));
            }
            case "medo_aurora" -> {
                Vec3 c = anc(0);
                double ang = tt * 0.006, r = 55 - 15 * suave(faixa(tt, 0, 240));
                yield olhar(c.add(Math.cos(ang) * r, 28 - 10 * suave(faixa(tt, 0, 240)), Math.sin(ang) * r), c.add(0, 4, 0));
            }
            case "medo_guardiao" -> {
                Vec3 p0 = anc(0), g = a.length > 1 ? anc(1) : p0.add(0, 0, 7);
                Vec3 meio = p0.lerp(g, 0.5), lado = lado(dir(p0, g));
                yield olhar(meio.add(lado.scale(7)).add(0, 2.4, 0), meio.add(0, 1.4, 0));
            }
            case "porto_ataque" -> camAtaque(tt);
            case "porto_luz" -> camLuz(tt);
            case "rastro_memoria" -> camMemoria(tt);
            case "oa_queda" -> camOa(tt);
            case "ferido_envio", "ferido_envio_vivo" -> camEnvio(tt);
            default -> null; // parallax: a tela fica escura (a câmera não importa)
        };
    }

    private static double[] camQueda(float tt) {
        Vec3 n = anc(0), frente = dir(n, anc(2)), lado = lado(frente);
        if (tt < 85) {
            // de baixo, de frente para ele, chegando devagar
            float k = suave(tt / 85f);
            double ang = -0.35 + 0.35 * k;
            Vec3 d = frente.scale(Math.cos(ang)).add(lado.scale(Math.sin(ang)));
            return olhar(n.add(d.scale(8 - 2.5 * k)).add(0, 0.6, 0), n.add(0, 2.7, 0));
        }
        if (tt < 150) {
            // de lado: ele cai de joelhos
            float k = faixa(tt, 85, 150);
            return olhar(n.add(lado.scale(4.6)).add(frente.scale(1.2 + k)).add(0, 1.3, 0), n.add(0, 1.9 - 0.9 * Atores.ajoelhar, 0));
        }
        // sobe e mostra a cratera inteira
        float k = suave(faixa(tt, 150, 230));
        Vec3 cam = n.add(frente.scale(6 + 24 * k)).add(lado.scale(3 * k)).add(0, 3 + 24 * k, 0);
        return olhar(cam, n.add(0, 1, 0).lerp(anc(1), k * 0.5));
    }

    /** Porto Celeste: a cidade de longe, a tempestade vista do alto, e o Dario chegando tarde demais. */
    private static double[] camAtaque(float tt) {
        Vec3 c = anc(0);
        if (tt < 90) {
            float k = suave(tt / 90f);
            return olhar(c.add(-150 + 25 * k, 75, -130 + 20 * k), c.add(0, 10, 0));
        }
        if (tt < 235) {
            double ang = -2.3 + faixa(tt, 90, 235) * 1.4;
            double tremor = tt < 230 ? Math.sin(tt * 1.7) * 0.25 : 0;
            return olhar(c.add(Math.cos(ang) * 125, 80 + tremor, Math.sin(ang) * 125), c.add(0, 8, 0));
        }
        // de perto, na praça: a fonte destruída e o Dario
        Vec3 d = c.add(0.5, 0, 4.5);
        float k = suave(faixa(tt, 235, 330));
        return olhar(d.add(2.5 - 0.8 * k, 2.4 - 0.6 * k, 3.5 - 1.2 * k), d.add(0, 1.4, 0));
    }

    /** A cidade de luz: o rosto do Dario, a cidade subindo vista do alto, e de novo ele (com o anel piscando amarelo). */
    /** O ferido parte para Oa numa esfera verde: a câmera ao lado, depois acompanhando a esfera indo embora. */
    private static double[] camEnvio(float tt) {
        Vec3 ini = anc(0), frente = dir(ini, anc(1)), lado = lado(frente);
        if (tt < 60) {
            double ang = -0.6 + tt * 0.008;
            Vec3 d = lado.scale(Math.cos(ang)).add(frente.scale(Math.sin(ang)));
            return olhar(ini.add(d.scale(5.5 - tt * 0.02)).add(0, 1.6, 0), ini.add(0, 1, 0));
        }
        Vec3 alvo = ini.add(frente.scale(com.lanterna.parallax.RastroAneis.desloc(tt))).add(0, 1, 0);
        return olhar(ini.add(lado.scale(4)).subtract(frente.scale(3)).add(0, 2, 0), alvo);
    }

    /** A Queda de Oa: o Dario chegando, o Toran caindo, os Guardiões, a Bateria Central e a transformação. */
    private static double[] camOa(float tt) {
        Vec3 base = anc(0), topo = anc(1), toran0 = anc(2), hover = anc(3), guard = anc(4);
        Vec3 dv = com.lanterna.parallax.QuedaDeOa.dario(topo, hover, tt);
        if (tt < 90) {
            // de longe e do alto (acima dos arcos da praça): o Dario descendo sobre Oa
            float k = suave(tt / 90f);
            return olhar(base.add(-20 + 4 * k, 13, 44 - 6 * k), dv.add(0, 1.2, 0));
        }
        if (tt < 185) {
            Vec3 f = dir(toran0, hover), l = lado(f);
            Vec3 meio = toran0.lerp(hover, 0.5);
            Vec3 tv = com.lanterna.parallax.QuedaDeOa.toran(toran0, hover, tt);
            return olhar(meio.add(l.scale(13)).add(0, 1.5, 0), tv.add(0, 1, 0).lerp(meio, 0.3));
        }
        if (tt < 290) {
            Vec3 f = dir(guard, hover), l = lado(f);
            return olhar(hover.add(f.scale(4.5)).add(l.scale(1.8)).add(0, 1.8, 0), guard.add(0, 1, 0));
        }
        if (tt < 385) {
            float k = suave(faixa(tt, 290, 385));
            return olhar(base.add(22, 10 + 12 * k, 30 - 6 * k), dv.add(0, 1, 0));
        }
        if (tt < 520) {
            double ang = 0.9 + (tt - 385) * 0.012;
            return olhar(topo.add(Math.cos(ang) * 9, 3, Math.sin(ang) * 9), topo.lerp(dv, 0.75));
        }
        Vec3 olho = hover.add(0, -8, 30);
        Vec3 parado = com.lanterna.parallax.QuedaDeOa.dario(topo, hover, 565);
        Vec3 f = dir(parado, olho);
        Vec3 cam = parado.add(f.scale(3.4)).add(0, 1.7, 0);
        if (tt < 570) return olhar(cam, parado.add(0, 1.6, 0));
        // ele parte: a câmera recua e olha para cima, seguindo o rastro
        float k = suave(faixa(tt, 570, 600));
        return olhar(cam.add(f.scale(6 * k)).add(0, -2 * k, 0), dv.add(0, 1.6, 0));
    }

    /** A memória do anel: a câmera gira devagar em volta do ferido e, no fim, olha para longe, na direção de Oa. */
    private static double[] camMemoria(float tt) {
        Vec3 f = anc(0), oa = anc(1);
        Vec3 frente = dir(f, oa), lado = lado(frente);
        if (tt < 230) {
            double ang = tt * 0.012;
            Vec3 d = frente.scale(Math.cos(ang + 2.4)).add(lado.scale(Math.sin(ang + 2.4)));
            double r = 7 - 2.5 * suave(faixa(tt, 100, 160));
            return olhar(f.add(d.scale(r)).add(0, 1.6, 0), f.add(0, 1.2, 0));
        }
        float k = suave(faixa(tt, 230, 290));
        return olhar(f.subtract(frente.scale(4)).add(lado.scale(1.5)).add(0, 2, 0), f.add(0, 1.2, 0).lerp(oa, k));
    }

    private static double[] camLuz(float tt) {
        Vec3 d = anc(0), c = anc(1);
        Vec3 frente = dir(d, c).scale(-1), lado = lado(frente);
        if (tt < 80) {
            float k = suave(tt / 80f);
            return olhar(d.add(frente.scale(3.2 - 0.6 * k)).add(lado.scale(0.8)).add(0, 1.7, 0), d.add(0, 1.6, 0));
        }
        if (tt < 240) {
            float k = suave(faixa(tt, 80, 200));
            // sobe primeiro (acima dos prédios) e só então se afasta, pelo lado oposto ao farol
            Vec3 perto = d.add(frente.scale(3)).add(0, 2, 0), longe = c.add(-95, 85, -105);
            double kh = Math.min(1, k * 3), ky = Math.sqrt(k);
            Vec3 cam = new Vec3(perto.x + (longe.x - perto.x) * k * k, perto.y + (longe.y - perto.y) * ky, perto.z + (longe.z - perto.z) * k * k);
            return olhar(cam, d.add(0, 1.6, 0).lerp(c.add(0, 6, 0), kh));
        }
        float k = suave(faixa(tt, 240, 320));
        return olhar(d.add(lado.scale(2.6)).add(frente.scale(1.4 - 0.4 * k)).add(0, 1.4, 0), d.add(0, 1.3, 0));
    }

    /** A prisão vazia: a câmera chega pela praça e gira devagar em volta da Bateria rachada, depois sobe. */
    private static double[] camPrisao(float tt) {
        Vec3 b = anc(0), de = a.length > 1 ? anc(1) : b.add(20, 0, 0);
        Vec3 frente = dir(de, b);
        double ang0 = Math.atan2(-frente.z, -frente.x);
        float k = suave(faixa(tt, 0, 200));
        double ang = ang0 + k * Math.PI * 1.2;
        double r = 16 - 4 * suave(faixa(tt, 0, 60)) + 10 * suave(faixa(tt, 150, 220));
        double y = 4 + 2 * Math.sin(tt * 0.02) + 10 * suave(faixa(tt, 150, 220));
        return olhar(b.add(Math.cos(ang) * r, y, Math.sin(ang) * r), b.add(0, 4, 0));
    }

    /** Onde o Embrião está na cena do Despertar (o mesmo caminho que o mundo desenha). */
    private static Vec3 embriaoDespertar(float tt) {
        BlockPos c = BlockPos.containing(anc(0)), cr = BlockPos.containing(anc(1));
        return RenderFenda.posEmbriao(c, cr, tt);
    }

    private static double[] camDespertar(float tt) {
        Vec3 c = anc(0);
        if (tt < 100) {
            // gira em volta do Embrião, dentro da câmara
            double ang = tt * 0.012;
            Vec3 cam = c.add(Math.cos(ang) * 4.6, -2.6 + 0.6 * Math.sin(tt * 0.02), Math.sin(ang) * 4.6);
            return olhar(cam, embriaoDespertar(tt));
        }
        if (tt < 185) {
            // do fundo da câmara, olhando para cima: ele sobe pelo poço
            return olhar(c.add(2.5, -3.5, 1.5), embriaoDespertar(tt));
        }
        Vec3 cr = anc(1), vista = cr.add(40, 26, 6);
        if (tt < 400) return olhar(vista, embriaoDespertar(tt));
        // a onda: a câmera recua e sobe
        float k = suave(faixa(tt, 400, 470));
        return olhar(vista.lerp(cr.add(75, 58, 10), k), embriaoDespertar(tt).lerp(cr.add(0, 4, 0), k * 0.8));
    }

    private static double[] camJuramento(float tt) {
        Vec3 n = anc(0), j = anc(1), frente = dir(j, n), lado = lado(frente);
        if (tt < 75) return olhar(j.subtract(frente.scale(4.2)).add(lado.scale(1.6)).add(0, 1.4, 0), n.add(0, 3, 0));
        if (tt < 155) {
            float k = faixa(tt, 75, 155);
            return olhar(n.subtract(frente.scale(3.6 - 1.2 * k)).add(lado.scale(0.8)).add(0, 1.3, 0), n.add(0, 3.1, 0));
        }
        double ang = (tt - 155) * 0.03;
        return olhar(j.add(Math.cos(ang) * 2.2, 6.5, Math.sin(ang) * 2.2), j.add(0, 0.8, 0));
    }

    /** O Embrião apagado: sai das mãos do Arauto e entra no peito do Necron. */
    private static Vec3 embriaoEscuro(float tt) {
        Vec3 de = anc(2).add(0, 1.5, 0), ate = anc(0).add(0, 2.3, 0);
        return de.lerp(ate, suave(faixa(tt, 20, 150))).add(0, 0.8 * Math.sin(faixa(tt, 20, 150) * Math.PI), 0);
    }

    private static double[] camNoite(float tt) {
        Vec3 n = anc(0), j = anc(2), frente = dir(j, n), lado = lado(frente);
        Vec3 meio = n.lerp(j, 0.5);
        if (tt < 80) return olhar(meio.add(lado.scale(7)).add(0, 1.8, 0), meio.add(0, 1.8, 0));
        if (tt < 160) {
            float k = faixa(tt, 80, 160);
            return olhar(n.add(lado.scale(4.2 - k)).subtract(frente.scale(1.5)).add(0, 2.2, 0), embriaoEscuro(Math.min(tt, 150)));
        }
        float k = suave(faixa(tt, 160, 340));
        Vec3 cr = anc(1);
        Vec3 cam = n.add(lado.scale(4 + 40 * k)).add(0, 2.5 + 60 * k, 0);
        return olhar(cam, n.add(0, 2, 0).lerp(cr, k).add(0, -10 * faixa(tt, 340, 420), 0));
    }

    private static double[] camEspectro(float tt) {
        Vec3 s = anc(0), j = anc(1), frente = dir(s, j), lado = lado(frente);
        if (tt < 60) return olhar(s.add(frente.scale(3.2)).add(lado.scale(1.2)).add(0, 0.4, 0), s.add(0, 0.6 + 1.2 * suave(tt / 60f), 0));
        float k = suave(faixa(tt, 60, 110));
        return olhar(s.subtract(frente.scale(1.8)).add(lado.scale(0.9)).add(0, 2.0, 0), j.add(0, 1.4, 0).lerp(s.add(0, 1.6, 0), 0.2 * (1 - k)));
    }

    // ===================== mundo: o Necron vencido e o Embrião apagado =====================

    @SubscribeEvent
    public static void desenhar(RenderLevelStageEvent e) {
        if (t < 0 || e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        try { desenharCena(e); } catch (Throwable ex) { com.lanterna.LanternaMod.LOGGER.error("Lanterna: falha desenhando a cena {}", id, ex); t = -1; }
    }

    private static void desenharCena(RenderLevelStageEvent e) {
        if (!id.equals("queda") && !id.equals("noite")) return;
        if (atores == null) atores = new Atores();
        float tt = t + e.getPartialTick();
        Vec3 cam = e.getCamera().getPosition();
        var ps = e.getPoseStack();
        var buf = Minecraft.getInstance().renderBuffers().bufferSource();
        if (id.equals("queda") && tt < 205) {
            Vec3 n = anc(0), frente = dir(n, anc(2));
            Atores.ajoelhar = suave(faixa(tt, 90, 132));
            float some = faixa(tt, 145, 205);
            ps.pushPose();
            ps.translate(n.x - cam.x, n.y - cam.y - 0.95 * Atores.ajoelhar - 0.6 * some, n.z - cam.z);
            // de frente para quem lutou (o modelo do GeckoLib olha para -z)
            ps.mulPose(Axis.YP.rotationDegrees((float) Math.toDegrees(Math.atan2(frente.x, frente.z)) + 180));
            float esc = 1.6f * (1 - 0.25f * some);
            ps.scale(esc, esc, esc);
            atores.necron(ps, buf, tt, 0.2f + 0.8f * some, 1f - some);
            ps.popPose();
            buf.endBatch();
        }
        if (id.equals("noite") && tt > 20 && tt < 152) {
            Vec3 p = embriaoEscuro(tt);
            float esc = 0.9f * (1 - 0.75f * faixa(tt, 100, 150));
            ps.pushPose();
            ps.translate(p.x - cam.x, p.y - cam.y, p.z - cam.z);
            ps.mulPose(Axis.YP.rotationDegrees(tt * 2));
            ps.scale(esc, esc, esc);
            atores.embriao(ps, buf, tt * 0.3f, 0.16f, 0.1f, 0.22f, 0.05f);
            ps.popPose();
            buf.endBatch();
        }
    }

    // ===================== tela: faixas, legendas, transições e a visão de Parallax =====================

    private record Legenda(int de, int ate, String chave) {}

    private static Legenda[] legendas() {
        return switch (id) {
            case "queda" -> new Legenda[]{new Legenda(20, 85, "necron.lanterna.cena_queda_1"), new Legenda(92, 148, "necron.lanterna.cena_queda_2"),
                    new Legenda(160, 226, "necron.lanterna.cena_queda_3")};
            case "despertar" -> new Legenda[]{new Legenda(15, 95, "necron.lanterna.desperta_1"), new Legenda(110, 168, "necron.lanterna.desperta_2"),
                    new Legenda(300, 395, "necron.lanterna.cena_despertar_3"), new Legenda(405, 465, "necron.lanterna.desperta_3")};
            case "juramento" -> new Legenda[]{new Legenda(4, 74, "necron.lanterna.c1_fala_1"), new Legenda(80, 152, "necron.lanterna.c1_fala_2"),
                    new Legenda(158, 222, "necron.lanterna.c1_fala_3")};
            case "noite" -> new Legenda[]{new Legenda(4, 76, "necron.lanterna.c4_fala_1"), new Legenda(84, 156, "necron.lanterna.c4_fala_2"),
                    new Legenda(250, 330, "necron.lanterna.c4_epilogo_1")};
            case "espectro" -> new Legenda[]{new Legenda(52, 108, "necron.lanterna.espectro_fala")};
            case "parallax" -> new Legenda[]{new Legenda(70, 190, "necron.lanterna.parallax_1")};
            case "bateria_reconstrucao" -> new Legenda[]{new Legenda(20, 100, "reconstrucao.lanterna.cena_1"), new Legenda(120, 190, "reconstrucao.lanterna.cena_2")};
            case "medo_redencao" -> new Legenda[]{new Legenda(20, 100, "medo.lanterna.redencao_1"), new Legenda(110, 190, "medo.lanterna.redencao_2"),
                    new Legenda(196, 250, "medo.lanterna.redencao_3")};
            case "parallax_dominio" -> new Legenda[]{new Legenda(20, 100, "medo.lanterna.dominio_1"), new Legenda(110, 210, "medo.lanterna.dominio_2")};
            case "parallax_medo" -> new Legenda[]{new Legenda(20, 100, "medo.lanterna.fusao_1"), new Legenda(110, 180, "medo.lanterna.fusao_2"),
                    new Legenda(188, 236, "medo.lanterna.fusao_3")};
            case "parallax_anel" -> new Legenda[]{new Legenda(40, 116, "necron.lanterna.c4_epilogo_3")};
            case "parallax_fuga" -> new Legenda[]{new Legenda(20, 95, "parallax.lanterna.fuga_1"), new Legenda(105, 185, "parallax.lanterna.fuga_2"),
                    new Legenda(198, 268, "parallax.lanterna.fuga_3")};
            case "porto_ataque" -> new Legenda[]{new Legenda(10, 82, "parallax.lanterna.ataque_1"), new Legenda(95, 172, "parallax.lanterna.ataque_2"),
                    new Legenda(180, 250, "parallax.lanterna.ataque_3"), new Legenda(258, 324, "parallax.lanterna.ataque_4")};
            case "porto_luz" -> new Legenda[]{new Legenda(8, 76, "parallax.lanterna.luz_1"), new Legenda(92, 170, "parallax.lanterna.luz_2"),
                    new Legenda(176, 236, "parallax.lanterna.luz_3"), new Legenda(246, 316, "parallax.lanterna.luz_4")};
            case "ferido_envio" -> new Legenda[]{new Legenda(6, 56, "parallax.lanterna.envio_1"), new Legenda(66, 144, "parallax.lanterna.envio_2")};
            case "ferido_envio_vivo" -> new Legenda[]{new Legenda(6, 56, "parallax.lanterna.vivo_1"), new Legenda(66, 144, "parallax.lanterna.vivo_2")};
            case "oa_queda" -> new Legenda[]{new Legenda(10, 85, "parallax.lanterna.oa_cena_1"), new Legenda(92, 136, "parallax.lanterna.oa_cena_2"),
                    new Legenda(146, 200, "parallax.lanterna.oa_cena_3"), new Legenda(205, 286, "parallax.lanterna.oa_cena_4"),
                    new Legenda(296, 380, "parallax.lanterna.oa_cena_5"), new Legenda(392, 510, "parallax.lanterna.oa_cena_6"),
                    new Legenda(532, 612, "parallax.lanterna.oa_cena_7")};
            case "rastro_memoria" -> new Legenda[]{new Legenda(12, 80, "parallax.lanterna.memoria_1"), new Legenda(88, 148, "parallax.lanterna.memoria_2"),
                    new Legenda(156, 222, "parallax.lanterna.memoria_3"), new Legenda(232, 294, "parallax.lanterna.memoria_4")};
            case "medo_partida" -> new Legenda[]{new Legenda(10, 80, "medo.lanterna.partida_1"), new Legenda(90, 165, "medo.lanterna.partida_2"),
                    new Legenda(175, 250, "medo.lanterna.partida_3")};
            case "medo_purificacao" -> new Legenda[]{new Legenda(10, 70, "medo.lanterna.purif_1"), new Legenda(80, 150, "medo.lanterna.purif_2"),
                    new Legenda(158, 222, "medo.lanterna.purif_3")};
            case "medo_aurora" -> new Legenda[]{new Legenda(10, 110, "medo.lanterna.aurora_1"), new Legenda(120, 230, "medo.lanterna.aurora_2")};
            case "medo_guardiao" -> new Legenda[]{new Legenda(20, 85, "medo.lanterna.guard_1"), new Legenda(92, 160, "medo.lanterna.guard_2"),
                    new Legenda(168, 222, "medo.lanterna.guard_3"), new Legenda(238, 295, "medo.lanterna.guard_4")};
            case "prisao_vazia" -> new Legenda[]{new Legenda(12, 78, "parallax.lanterna.prisao_1"), new Legenda(86, 150, "parallax.lanterna.prisao_2"),
                    new Legenda(156, 214, "parallax.lanterna.prisao_3")};
            default -> new Legenda[0];
        };
    }

    @SubscribeEvent
    public static void hud(RenderGuiOverlayEvent.Pre e) {
        if (t < 0) return;
        if (e.getOverlay() == net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.HOTBAR.type()) tela(e.getGuiGraphics(), t + e.getPartialTick());
        // títulos (o servidor manda alguns nos momentos fortes) continuam aparecendo
        if (e.getOverlay() != net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.TITLE_TEXT.type()) e.setCanceled(true);
    }

    private static void tela(GuiGraphics g, float tt) {
        var mc = Minecraft.getInstance();
        int w = g.guiWidth(), h = g.guiHeight();
        boolean parallax = id.startsWith("parallax");
        // transições
        int fadeCor = -1;
        float fade = 0;
        switch (id) {
            case "despertar" -> { fade = faixa(tt, 168, 180) * (1 - faixa(tt, 188, 205)); fadeCor = 0xFFFFFF; }
            case "queda" -> { fade = faixa(tt, 200, 212) * 0.85f * (1 - faixa(tt, 214, 230)); fadeCor = 0xFFFFFF; }
            case "juramento" -> { fade = faixa(tt, 196, 202) * 0.7f * (1 - faixa(tt, 204, 220)); fadeCor = 0x3A0A55; }
            case "noite" -> { fade = faixa(tt, 148, 158) * (1 - faixa(tt, 162, 185)); fadeCor = 0x1A0026; }
            case "medo_partida" -> { fade = 0.3f * faixa(tt, 0, 30) + 0.6f * faixa(tt, 220, 255); fadeCor = 0x120818; }
            case "medo_purificacao" -> { fade = faixa(tt, 226, 236) * (1 - faixa(tt, 250, 295)); fadeCor = 0xFFFFFF; }
            case "bateria_reconstrucao" -> { fade = faixa(tt, 186, 192) * (1 - faixa(tt, 192, 200)); fadeCor = 0xFFFFFF; }
            case "medo_redencao" -> { fade = faixa(tt, 140, 150) * (1 - faixa(tt, 152, 200)); fadeCor = 0xFFFFFF; }
            case "medo_guardiao" -> { if (tt > 224 && tt < 240) { fade = 0.8f * (1 - faixa(tt, 226, 240)); fadeCor = 0xFFFFFF; } }
            case "porto_ataque" -> {
                // o relâmpago e depois o céu amarelo-escuro da tempestade
                if (tt > 84 && tt < 94) { fade = 0.8f * (1 - faixa(tt, 86, 94)); fadeCor = 0xFFF6D0; }
                else { fade = 0.32f * faixa(tt, 90, 110) * (1 - faixa(tt, 235, 260)); fadeCor = 0x3A2A00; }
            }
            case "oa_queda" -> {
                // o golpe no Toran (amarelo) e a transformação (branco, depois um céu amarelo-escuro)
                if (tt > 136 && tt < 150) { fade = 0.7f * (1 - faixa(tt, 138, 150)); fadeCor = 0xFFE070; }
                else if (tt > 512 && tt < 545) { fade = faixa(tt, 512, 520) * (1 - faixa(tt, 524, 545)); fadeCor = 0xFFFFFF; }
                else if (tt >= 545) { fade = 0.18f * faixa(tt, 545, 560); fadeCor = 0x4A3A00; }
            }
            case "rastro_memoria" -> {
                // a memória: um véu verde, que fica amarelo quando o Dario arranca o anel
                if (tt < 150) { fade = 0.22f * faixa(tt, 0, 20); fadeCor = 0x0E4A1C; }
                else if (tt < 175) { fade = 0.6f * (1 - faixa(tt, 150, 175)) + 0.2f; fadeCor = 0xFFE070; }
                else { fade = 0.22f * (1 - faixa(tt, 260, 290)); fadeCor = 0x4A3A00; }
            }
            default -> {}
        }
        // começo e fim suaves
        float borda = faixa(tt, 0, 10) * (1 - faixa(tt, dur - 10, dur));
        if (parallax) {
            float preto = faixa(tt, 0, 18) * (1 - faixa(tt, dur - 18, dur));
            g.fill(0, 0, w, h, ((int) (preto * 255) << 24));
            olho(g, w, h, tt, preto);
        }
        int fx = (int) (h / 9 * borda);
        g.fill(0, 0, w, fx, 0xFF000000);
        g.fill(0, h - fx, w, h, 0xFF000000);
        if (fade > 0.01f) g.fill(0, 0, w, h, ((int) (fade * 255) << 24) | (fadeCor & 0xFFFFFF));
        // legendas
        for (Legenda lg : legendas()) {
            if (tt < lg.de || tt > lg.ate) continue;
            float al = Math.min(faixa(tt, lg.de, lg.de + 8), 1 - faixa(tt, lg.ate - 8, lg.ate));
            int a8 = Math.max(4, (int) (al * 255));
            var linhas = mc.font.split(Component.translatable(lg.chave), w - 60);
            int y = h - fx / 2 - linhas.size() * (mc.font.lineHeight + 1) / 2;
            if (parallax) y = h * 3 / 4;
            int cor = parallax ? 0xF2D35A : id.equals("juramento") || id.equals("noite") ? 0xD8B8F0 : 0xF0F0F0;
            for (var l : linhas) { g.drawCenteredString(mc.font, l, w / 2, y, (a8 << 24) | cor); y += mc.font.lineHeight + 1; }
        }
    }

    /** O olho de Parallax: amarelo, de pupila em fenda, abrindo devagar no escuro. */
    private static void olho(GuiGraphics g, int w, int h, float tt, float preto) {
        boolean anel = id.equals("parallax_anel");
        float abre = suave(faixa(tt, anel ? 20 : 30, anel ? 60 : 100)) * (1 - faixa(tt, dur - 22, dur - 6));
        if (abre <= 0.01f) return;
        boolean fuga = id.equals("parallax_fuga");
        // na fuga, o olho sobe e some no alto da tela, cada vez menor
        float foge = fuga ? suave(faixa(tt, 195, 255)) : 0;
        int cx = w / 2, cy = (int) ((anel ? h / 2 : h * 2 / 5) - foge * h * 0.55f);
        float larg = (anel ? 0.18f : 0.32f) * w * (1 - 0.7f * foge), alt = larg * 0.42f * abre;
        float pulso = 0.85f + 0.15f * Mth.sin(tt * 0.18f);
        // brilho em volta
        for (int k = 6; k >= 1; k--) {
            float s = 1 + k * 0.09f;
            elipse(g, cx, cy, larg * s / 2, alt * s / 2 + k, (int) (18 * pulso * preto) << 24 | 0xE0A010);
        }
        // a íris, do dourado ao âmbar
        elipse(g, cx, cy, larg / 2, alt / 2, (int) (235 * preto) << 24 | 0xF2C230);
        elipse(g, cx, cy, larg * 0.34f, alt * 0.48f, (int) (240 * preto) << 24 | 0xE89A12);
        // a pupila em fenda
        float pw = larg * 0.035f * (1.3f - 0.5f * pulso);
        elipse(g, cx, cy, pw, alt * 0.48f, (int) (250 * preto) << 24 | 0x140A00);
        // o reflexo
        g.fill((int) (cx - larg * 0.12f), (int) (cy - alt * 0.22f), (int) (cx - larg * 0.12f + 3), (int) (cy - alt * 0.22f + 2), (int) (200 * preto * abre) << 24 | 0xFFF6D0);
        // na fuga: rachaduras amarelas atravessando a tela (a Bateria se partindo)
        if (fuga && tt > 108) {
            var rr = net.minecraft.util.RandomSource.create(31);
            float cresce = faixa(tt, 108, 175);
            for (int c = 0; c < 7; c++) {
                float x = w / 2f + (rr.nextFloat() - 0.5f) * w * 0.2f, y = h * 0.4f;
                double ang = rr.nextDouble() * Math.PI * 2;
                int passos = (int) (40 * cresce);
                for (int i = 0; i < passos; i++) {
                    ang += (rr.nextDouble() - 0.5) * 0.9;
                    x += (float) Math.cos(ang) * 6; y += (float) Math.sin(ang) * 6;
                    g.fill((int) x, (int) y, (int) x + 2, (int) y + 2, (int) (200 * preto) << 24 | 0xF2C230);
                }
            }
        }
        // faíscas de medo subindo
        var r = net.minecraft.util.RandomSource.create(7);
        for (int i = 0; i < 40; i++) {
            float x = r.nextFloat() * w, vel = 0.2f + r.nextFloat() * 0.6f;
            float y = (r.nextFloat() * h - tt * vel * 2) % h;
            if (y < 0) y += h;
            int al = (int) (120 * preto * abre * r.nextFloat());
            g.fill((int) x, (int) y, (int) x + 1, (int) y + 1, al << 24 | 0xF2C230);
        }
    }

    private static void elipse(GuiGraphics g, int cx, int cy, float rx, float ry, int argb) {
        if (rx < 0.5f || ry < 0.5f) return;
        for (int y = (int) -ry; y <= (int) ry; y++) {
            float k = 1 - (y * y) / (ry * ry);
            if (k <= 0) continue;
            int hw = (int) (rx * Math.sqrt(k));
            g.fill(cx - hw, cy + y, cx + hw, cy + y + 1, argb);
        }
    }

    // ===================== o jogador parado =====================

    @SubscribeEvent
    public static void parado(MovementInputUpdateEvent e) {
        if (t < 0) return;
        var in = e.getInput();
        in.forwardImpulse = 0;
        in.leftImpulse = 0;
        in.up = in.down = in.left = in.right = in.jumping = false;
        // no Juramento ele se ajoelha
        in.shiftKeyDown = id.equals("juramento") && t > 60;
    }

    @SubscribeEvent
    public static void semMao(net.minecraftforge.client.event.RenderHandEvent e) {
        if (t >= 0) e.setCanceled(true);
    }

    private CenaMundo() {}
}
