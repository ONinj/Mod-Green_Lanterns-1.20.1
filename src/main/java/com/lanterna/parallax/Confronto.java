package com.lanterna.parallax;

import com.lanterna.LanternaMod;
import com.lanterna.baterias.Tropa;
import com.lanterna.fonte.ExibirEntidade;
import com.lanterna.fonte.FonteDados;
import com.lanterna.lore.LoreEntities;
import com.lanterna.lore.entity.Race;
import com.lanterna.lore.entity.RaceEntity;
import com.lanterna.mission.LoreData;
import com.lanterna.mission.MissionManager;
import com.lanterna.network.ModNetwork;
import com.lanterna.util.LugarSeguro;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 1.7.0: Capítulos 8 e 9 da linha do herói.
 * <pre>
 *  parallax_21  O Confronto          sobre Porto Celeste, a luta contra o Arauto do Parallax, em três fases:
 *                                    1) construtos verdes (raios e construtos voadores), 2) o medo (raios amarelos que
 *                                    deixam lento e soldados do medo), 3) o Parallax aparece para fora do corpo dele
 *                                    (ondas de choque e raios mais rápidos). Ele não morre: cai de joelhos com 5%.
 *  parallax_22  Arrancar o Parallax  agachado perto do Dario (força de vontade), puxar o Parallax para fora dele
 *                                    enquanto o medo ataca; quem se levanta perde força aos poucos
 *  parallax_23  Renascimento         em Oa: a Bateria Central se reacende com o Parallax preso dentro, o Dario se
 *                                    redime e volta para a Tropa. Fim da linha do herói.
 * </pre>
 * O chefe e o Parallax gigante são só de quem está lutando (cada jogador tem a sua luta).
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Confronto {
    public static final String CHEFE = "lanterna_dario_chefe";
    static final float VIDA = 600;
    private static final int PUXAR = 300;
    private static final Map<UUID, UUID> BOSS = new HashMap<>();
    private static final Map<UUID, ServerBossEvent> BARRA = new HashMap<>();
    private static final Map<UUID, Long> CENA = new HashMap<>();
    private static final Map<UUID, UUID> FINAL = new HashMap<>();

    @Nullable
    static BlockPos praca() { return CidadePerdida.praca(); }

    private static boolean naPraca(ServerPlayer p, double raio) {
        BlockPos b = praca();
        return b != null && p.level().dimension().equals(Level.OVERWORLD) && Math.hypot(p.getX() - b.getX() - 0.5, p.getZ() - b.getZ() - 0.5) <= raio;
    }

    private static Vec3 chao(ServerLevel l, BlockPos b) {
        return new Vec3(b.getX() + 0.5, LugarSeguro.superficie(l, b.getX(), b.getZ()).y, b.getZ() + 0.5);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        LoreData d = MissionManager.data(p);
        if (d == null) return;
        if (d.isActive("parallax_21")) {
            // 2.9.0: num servidor com um Parallax jogador, a luta final é contra ele (online: PvP; offline: o eco dele)
            if (EcoParallax.contraJogador(p) && EcoParallax.procurar(p)) { if (BOSS.containsKey(p.getUUID())) desfazer(p); }
            else luta(p);
        }
        else if (d.isActive("parallax_22")) puxar(p);
        else if (d.isActive("parallax_23")) renascer(p);
        else if (BOSS.containsKey(p.getUUID()) || FINAL.containsKey(p.getUUID())) desfazer(p);
    }

    @SubscribeEvent
    public static void saiu(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) { desfazer(p); CENA.remove(p.getUUID()); }
    }

    // ===================== o chefe =====================

    @Nullable
    private static RaceEntity chefe(ServerPlayer p) {
        UUID id = BOSS.get(p.getUUID());
        return id != null && p.serverLevel().getEntity(id) instanceof RaceEntity r && r.isAlive() ? r : null;
    }

    private static String marca(ServerPlayer p) { return CHEFE + ":" + p.getUUID(); }

    private static RaceEntity criarDario(ServerPlayer p, Vec3 at, String papel, boolean chefe) {
        ServerLevel l = p.serverLevel();
        RaceEntity r = LoreEntities.typeOf(Race.TERRANO).create(l);
        if (r == null) return null;
        r.moveTo(at.x, at.y, at.z, 0, 0);
        r.finalizeSpawn(l, l.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.EVENT, null, null);
        r.setRole(papel, BlockPos.containing(at));
        r.setCustomName(Component.literal(chefe ? "Dario Vale, o Arauto do Parallax" : "Dario Vale").withStyle(chefe ? ChatFormatting.GOLD : ChatFormatting.GREEN));
        r.setCustomNameVisible(true);
        r.setNoAi(true);
        r.setNoGravity(chefe);
        r.addTag(QuedaDeOa.TAG);
        r.addTag(marca(p));
        if (chefe) {
            r.addTag(CHEFE);
            var vida = r.getAttribute(Attributes.MAX_HEALTH);
            if (vida != null) vida.setBaseValue(VIDA);
            r.setHealth(VIDA);
        } else r.setInvulnerable(true);
        l.addFreshEntity(r);
        return r;
    }

    /** Tira o chefe, a barra e o Parallax gigante deste jogador. */
    private static void desfazer(ServerPlayer p) {
        BOSS.remove(p.getUUID());
        FINAL.remove(p.getUUID());
        ServerBossEvent b = BARRA.remove(p.getUUID());
        if (b != null) b.removeAllPlayers();
        String mk = marca(p);
        for (ServerLevel l : p.server.getAllLevels()) for (Entity e : l.getEntities().getAll()) if (e.getTags().contains(mk)) e.discard();
        Ondas.limpar(p, "confronto");
        parallax(p, null, 0, 0);
    }

    /** O Parallax gigante (a entidade do medo, em carne) só na tela deste jogador; at = null tira. */
    private static void parallax(ServerPlayer p, @Nullable Vec3 at, float escala, int acao) {
        String dim = p.level().dimension().location().toString();
        if (at == null) { ModNetwork.sendTo(p, new ExibirEntidade.Mostrar(dim, -1, 0, 0, 0, 0, 0, false, 0)); return; }
        Vec3 d = p.position().subtract(at);
        float giro = (float) Math.toDegrees(Math.atan2(-d.x, -d.z));
        ModNetwork.sendTo(p, new ExibirEntidade.Mostrar(dim, Tropa.AMARELO.ordinal(), at.x, at.y, at.z, giro, escala, true, acao));
    }

    private static void raio(ServerLevel l, Vec3 de, Vec3 ate, ParticleOptions cor) {
        Vec3 d = ate.subtract(de);
        int n = (int) Math.max(4, d.length() * 2.5);
        for (int i = 0; i <= n; i++) { Vec3 v = de.add(d.scale(i / (double) n)); l.sendParticles(cor, v.x, v.y, v.z, 1, 0.04, 0.04, 0.04, 0); }
    }

    /** Ele não morre: com 5% cai de joelhos e a luta acaba. */
    @SubscribeEvent
    public static void dano(LivingDamageEvent e) {
        if (!e.getEntity().getTags().contains(CHEFE)) return;
        float min = e.getEntity().getMaxHealth() * 0.05f;
        if (e.getEntity().getHealth() - e.getAmount() < min) e.setAmount(Math.max(0, e.getEntity().getHealth() - min));
    }

    private static void luta(ServerPlayer p) {
        if (FonteDados.chamado(p, "parallax:confronto") >= 1) return;
        if (p.tickCount % 40 == 0) PortoCeleste.garantir(p.server);
        ServerLevel l = p.serverLevel();
        RaceEntity r = chefe(p);
        if (!naPraca(p, 110) || !p.isAlive()) {
            if (r != null) {
                desfazer(p);
                p.sendSystemMessage(Component.translatable("parallax.lanterna.confronto_recua").withStyle(ChatFormatting.GRAY));
            }
            return;
        }
        BlockPos b = praca();
        Vec3 base = chao(l, b);
        if (r == null) {
            if (!naPraca(p, 45)) return;
            boolean eco = EcoParallax.contraJogador(p);
            r = criarDario(p, base.add(0, 30, 0), eco ? "eco_parallax" : "dario_parallax", true);
            if (r == null) return;
            Component nomeChefe = Component.literal("Dario Vale, o Arauto do Parallax");
            if (eco) {
                nomeChefe = Component.translatable("eco.lanterna.nome", EcoParallax.dono(p.server).nome);
                r.setCustomName(nomeChefe.copy().withStyle(ChatFormatting.GOLD));
                p.sendSystemMessage(Component.translatable("eco.lanterna.apareceu", EcoParallax.dono(p.server).nome).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            }
            BOSS.put(p.getUUID(), r.getUUID());
            ServerBossEvent barra = new ServerBossEvent(nomeChefe, BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10);
            barra.addPlayer(p);
            BARRA.put(p.getUUID(), barra);
            Ondas.fala(p, HoraZero.DARIO, HoraZero.COR_DARIO, "parallax.lanterna.confronto_1");
            l.playSound(null, b.above((int) base.y + 20), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1f, 0.7f);
            FonteDados.chamado(p, "parallax:cf_fase", 1);
        }
        long t = l.getGameTime();
        float frac = r.getHealth() / r.getMaxHealth();
        BARRA.get(p.getUUID()).setProgress(frac);
        int fase = frac > 0.66f ? 1 : frac > 0.33f ? 2 : 3;
        int antes = FonteDados.chamado(p, "parallax:cf_fase");
        if (fase > antes) {
            FonteDados.chamado(p, "parallax:cf_fase", fase);
            Ondas.fala(p, HoraZero.DARIO, HoraZero.COR_DARIO, "parallax.lanterna.confronto_" + fase);
            l.sendParticles(ParticleTypes.FLASH, r.getX(), r.getY() + 1, r.getZ(), 1, 0, 0, 0, 0);
            l.playSound(null, r.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 1.5f, fase == 3 ? 0.5f : 0.8f);
            if (fase == 3) p.sendSystemMessage(Component.translatable("parallax.lanterna.confronto_parallax").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        }
        // ele voa em círculos sobre a praça
        double a = t * 0.012;
        Vec3 alvo = base.add(Math.cos(a) * 12, 10 + Math.sin(t * 0.05) * 1.5, Math.sin(a) * 12);
        r.moveTo(alvo.x, alvo.y, alvo.z, r.getYRot(), 0);
        Vec3 dd = p.position().subtract(r.position());
        float yaw = (float) Math.toDegrees(Math.atan2(-dd.x, dd.z));
        r.setYRot(yaw); r.setYHeadRot(yaw); r.setYBodyRot(yaw);
        if (t % 3 == 0) l.sendParticles(fase == 1 ? Ondas.VERDE : Ondas.MEDO, r.getX(), r.getY() + 1, r.getZ(), 3, 0.3, 0.6, 0.3, 0);
        if (fase == 3 && t % 40 == 0) parallax(p, r.position().add(0, 6, 0), 1.6f, t % 400 == 0 ? 1 : 0);
        if (fase == 3 && t % 400 == 200) parallax(p, r.position().add(0, 6, 0), 1.6f, 2);
        // os ataques
        int cada = fase == 3 ? 30 : 45;
        if (t % cada == 0 && p.distanceTo(r) < 48) {
            r.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
            raio(l, r.position().add(0, 1.3, 0), p.position().add(0, 1, 0), fase == 1 ? Ondas.VERDE : Ondas.MEDO);
            p.hurt(l.damageSources().indirectMagic(r, r), fase == 1 ? 5f : fase == 2 ? 6f : 7f);
            if (fase >= 2) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 0));
            l.playSound(null, r.blockPosition(), fase == 1 ? SoundEvents.BEACON_POWER_SELECT : SoundEvents.WITHER_SHOOT, SoundSource.HOSTILE, 1f, 1.2f);
        }
        if (fase == 3 && t % 100 == 50) {
            // onda de choque do Parallax: empurra e machuca quem está perto do Dario
            l.sendParticles(ParticleTypes.SONIC_BOOM, r.getX(), r.getY(), r.getZ(), 1, 0, 0, 0, 0);
            if (p.distanceTo(r) < 9) {
                p.hurt(l.damageSources().indirectMagic(r, r), 6f);
                Vec3 em = p.position().subtract(r.position()).normalize().scale(1.6);
                p.push(em.x, 0.6, em.z);
                p.hurtMarked = true;
            }
        }
        var vivas = Ondas.vivas(p, "confronto");
        if (t % 240 == 120 && vivas.size() < 4) {
            List<EntityType<? extends Mob>> tipos = new ArrayList<>();
            if (fase == 1) { tipos.add(EntityType.VEX); tipos.add(EntityType.VEX); }
            else { tipos.add(EntityType.ZOMBIE); tipos.add(EntityType.SKELETON); tipos.add(EntityType.PHANTOM); }
            Ondas.soltar(p, "confronto", base, 14, tipos, fase == 1 ? "parallax.lanterna.construto_dario" : "parallax.lanterna.soldado_medo",
                    fase == 1 ? 0x2BD94A : 0xF2C230, 1.5);
        }
        // caiu de joelhos
        if (r.getHealth() <= r.getMaxHealth() * 0.05f + 0.01f) {
            if ("eco_parallax".equals(r.role())) {
                // o eco do Parallax jogador se desfaz: vale como a derrota dele
                ServerBossEvent barra = BARRA.remove(p.getUUID());
                if (barra != null) barra.removeAllPlayers();
                Ondas.limpar(p, "confronto");
                l.sendParticles(ParticleTypes.LARGE_SMOKE, r.getX(), r.getY() + 1, r.getZ(), 80, 0.6, 1, 0.6, 0.05);
                l.playSound(null, r.blockPosition(), SoundEvents.WITHER_DEATH, SoundSource.HOSTILE, 1f, 1.2f);
                desfazer(p);
                EcoParallax.derrotado(p, true);
                return;
            }
            FonteDados.chamado(p, "parallax:confronto", 1);
            ServerBossEvent barra = BARRA.remove(p.getUUID());
            if (barra != null) barra.removeAllPlayers();
            Ondas.limpar(p, "confronto");
            Ondas.fala(p, HoraZero.DARIO, HoraZero.COR_DARIO, "parallax.lanterna.confronto_fim");
            l.playSound(null, r.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1f, 0.5f);
            Ondas.titulo(p, "parallax.lanterna.cap8_titulo", "parallax.lanterna.cap8_sub", ChatFormatting.GOLD);
            MissionManager.evaluate(p, MissionManager.data(p));
        }
    }

    // ===================== arrancar o Parallax =====================

    private static void puxar(ServerPlayer p) {
        if (FonteDados.chamado(p, "parallax:arrancado") >= 1) return;
        ServerLevel l = p.serverLevel();
        if (!naPraca(p, 110)) { if (BOSS.containsKey(p.getUUID())) desfazer(p); return; }
        BlockPos b = praca();
        Vec3 base = chao(l, b);
        RaceEntity r = chefe(p);
        if (r == null) {
            if (!naPraca(p, 45)) return;
            r = criarDario(p, base, "dario_parallax", false);
            if (r == null) return;
            BOSS.put(p.getUUID(), r.getUUID());
            p.sendSystemMessage(Component.translatable("parallax.lanterna.puxar_dica").withStyle(ChatFormatting.GREEN));
        }
        r.moveTo(base.x, base.y, base.z, r.getYRot(), 0);
        long t = l.getGameTime();
        Vec3 topo = base.add(0, 7, 0);
        int forca = FonteDados.chamado(p, "parallax:puxa");
        // o Parallax sai do corpo dele, mais para fora quanto mais o jogador puxa
        if (t % 20 == 0) parallax(p, topo.add(0, forca / (double) PUXAR * 8, 0), 1.6f, t % 120 == 0 ? 1 : 0);
        if (t % 4 == 0) raio(l, r.position().add(0, 1.2, 0), topo.add(0, forca / (double) PUXAR * 8, 0), Ondas.MEDO);
        boolean perto = p.distanceTo(r) < 9;
        if (perto && p.isShiftKeyDown()) {
            forca += 2;
            if (t % 4 == 0) raio(l, p.position().add(0, 1.2, 0), r.position().add(0, 1.2, 0), Ondas.VERDE);
            // o medo reage
            if (t % 50 == 0) {
                p.hurt(l.damageSources().magic(), 2f);
                p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
                Ondas.fala(p, "Parallax", 0xF2C230, "parallax.lanterna.puxar_parallax_" + (1 + (forca * 4 / PUXAR) % 4));
            }
        } else if (forca > 0) forca = Math.max(0, forca - 1);
        FonteDados.chamado(p, "parallax:puxa", forca);
        if (t % 10 == 0 && perto)
            p.displayClientMessage(Component.translatable("parallax.lanterna.puxar_barra", Math.min(100, forca * 100 / PUXAR)).withStyle(ChatFormatting.GREEN), true);
        if (forca < PUXAR) return;
        FonteDados.chamado(p, "parallax:arrancado", 1);
        // o Parallax é arrancado e foge para o céu (para Oa: a Bateria vai prendê-lo)
        l.sendParticles(ParticleTypes.FLASH, topo.x, topo.y, topo.z, 1, 0, 0, 0, 0);
        l.sendParticles(Ondas.MEDO, topo.x, topo.y, topo.z, 200, 3, 3, 3, 0.3);
        l.playSound(null, BlockPos.containing(topo), SoundEvents.ENDER_DRAGON_DEATH, SoundSource.HOSTILE, 1f, 1.2f);
        parallax(p, topo.add(0, 160, 0), 1.6f, 1);
        r.setRole("dario", BlockPos.containing(base));
        r.setCustomName(Component.literal("Dario Vale").withStyle(ChatFormatting.GREEN));
        Ondas.fala(p, HoraZero.DARIO, 0x2BD94A, "parallax.lanterna.puxar_fim");
        Ondas.titulo(p, "parallax.lanterna.puxar_titulo", "parallax.lanterna.puxar_sub", ChatFormatting.GREEN);
        MissionManager.evaluate(p, MissionManager.data(p));
    }

    // ===================== Renascimento =====================

    private static void renascer(ServerPlayer p) {
        if (FonteDados.chamado(p, "parallax:renascimento") >= 1) return;
        // o Dario da praça e o Parallax já foram (a cena seguinte é em Oa)
        if (BOSS.containsKey(p.getUUID()) && (!naPraca(p, 110) || p.tickCount % 200 == 0)) {
            UUID id = BOSS.remove(p.getUUID());
            if (id != null && p.serverLevel().getEntity(id) != null) p.serverLevel().getEntity(id).discard();
            parallax(p, null, 0, 0);
        }
        if (!TropaSemLuz.no(p, "oa", QuedaDeOa.bateria(), 40)) return;
        ServerLevel l = p.serverLevel();
        BlockPos h = QuedaDeOa.bateria();
        Vec3 topo = Vec3.atCenterOf(h).add(0, 8, 0);
        Long t0 = CENA.get(p.getUUID());
        long agora = l.getGameTime();
        if (t0 == null) {
            CENA.put(p.getUUID(), agora);
            t0 = agora;
            Vec3 at = chao(l, new BlockPos(h.getX() - 4, 0, h.getZ() + 10));
            RaceEntity d = criarDario(p, at, "dario", false);
            if (d != null) FINAL.put(p.getUUID(), d.getUUID());
        }
        long t = agora - t0;
        // o Parallax desce do céu e é puxado para dentro da Bateria, que se reacende verde
        if (t < 100) {
            if (t % 10 == 0) parallax(p, topo.add(0, 120 - t * 1.1, 0), 1.6f, t == 40 ? 1 : 0);
            for (int k = 0; k < 6; k++) {
                double f = l.random.nextDouble();
                l.sendParticles(Ondas.VERDE, topo.x + Math.cos(t * 0.3 + k) * 3 * (1 - f), topo.y + f * 40, topo.z + Math.sin(t * 0.3 + k) * 3 * (1 - f), 1, 0, 0, 0, 0);
            }
        }
        if (t == 100) {
            parallax(p, null, 0, 0);
            l.sendParticles(ParticleTypes.FLASH, topo.x, topo.y, topo.z, 1, 0, 0, 0, 0);
            l.sendParticles(Ondas.VERDE, topo.x, topo.y, topo.z, 250, 2, 4, 2, 0.4);
            l.playSound(null, h, SoundEvents.BEACON_ACTIVATE, SoundSource.AMBIENT, 3f, 0.6f);
            l.playSound(null, h, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.AMBIENT, 1.5f, 1.2f);
        }
        if (t > 100 && t < 300 && t % 5 == 0) l.sendParticles(Ondas.VERDE, topo.x, topo.y - 4, topo.z, 6, 1.2, 4, 1.2, 0.02);
        String[][] falas = {{"120", HoraZero.DARIO, "parallax.lanterna.ren_dario_1"}, {"170", TropaSemLuz.GUARDIA, "parallax.lanterna.ren_orvela_1"},
                {"220", HoraZero.DARIO, "parallax.lanterna.ren_dario_2"}, {"270", TropaSemLuz.GUARDIA, "parallax.lanterna.ren_orvela_2"}};
        for (String[] f : falas)
            if (t == Long.parseLong(f[0])) Ondas.fala(p, f[1], f[1].equals(HoraZero.DARIO) ? 0x2BD94A : TropaSemLuz.COR_GUARDIA, f[2]);
        if (t >= 320) {
            CENA.remove(p.getUUID());
            FonteDados.chamado(p, "parallax:renascimento", 1);
            com.lanterna.lore.LoreWorldData.get(p.server).markSite("saga:parallax_heroi_fim");
            p.giveExperienceLevels(30);
            Ondas.titulo(p, "parallax.lanterna.fim_titulo", "parallax.lanterna.fim_sub", ChatFormatting.GREEN);
            p.sendSystemMessage(Component.translatable("parallax.lanterna.epilogo").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            MissionManager.evaluate(p, MissionManager.data(p));
        }
    }

    /** Teste: zera os capítulos 8 e 9. */
    public static void zerar(ServerPlayer p) {
        CENA.remove(p.getUUID());
        desfazer(p);
        for (String k : new String[]{"parallax:confronto", "parallax:cf_fase", "parallax:arrancado", "parallax:puxa", "parallax:renascimento"}) FonteDados.chamado(p, k, 0);
    }

    private Confronto() {}
}
