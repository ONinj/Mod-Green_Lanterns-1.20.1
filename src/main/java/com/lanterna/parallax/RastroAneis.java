package com.lanterna.parallax;

import com.lanterna.LanternaMod;
import com.lanterna.corps.BuiltinCorps;
import com.lanterna.fonte.FonteDados;
import com.lanterna.item.PowerRingItem;
import com.lanterna.lore.LoreEntities;
import com.lanterna.lore.PlanetLore;
import com.lanterna.especies.Especie;
import com.lanterna.especies.LanternaEntity;
import com.lanterna.lore.entity.Race;
import com.lanterna.lore.entity.RaceEntity;
import com.lanterna.mission.LoreData;
import com.lanterna.mission.MissionManager;
import com.lanterna.necron.Cenas;
import com.lanterna.space.SpaceBodies;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 1.4: saga do Parallax, linha do herói, Capítulo 3: O Rastro de Anéis.
 *
 *  parallax_8   O Rastro de Anéis     no caminho da Terra até Oa, três Lanternas Verdes que tentaram parar o Dario
 *                                     flutuam feridos no espaço, sem anel (o anel apagado de cada um gira ao lado).
 *                                     Fique perto de cada um por 4 s para socorrer e recolher o anel.
 *  parallax_9   Sentinelas do Medo    no último ferido, o Dario deixou uma armadilha: duas ondas de criaturas do medo
 *                                     (vexes e phantoms). Depois, a cena da memória do anel: o Dario arrancando o anel.
 *  parallax_10  Rumo a Oa             ir até Oa; o Mestre Toran recebe o jogador e soa o alarme: o Dario está chegando.
 *
 * Os feridos são do mundo (um para todos); o socorro, as ondas e a cena são de cada jogador.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RastroAneis {
    private static final int LEITURA = 80, RAIO_SOCORRO = 7;
    private static final String TAG = "lanterna_ferido";
    /** 1.6.1: as poses de cada um (o Kell de braços e pernas abertos; a Sira sem o braço esquerdo; o Tavo, vivo, aberto). */
    private static final int[] POSES = {0, LanternaEntity.FERIDO_ABERTO, LanternaEntity.FERIDO_ABERTO | LanternaEntity.FERIDO_SEM_BRACO, LanternaEntity.FERIDO_ABERTO};
    private static final String[] NOMES = {"Kell Arrun", "Sira Vo", "Tavo Lumen"};
    private static final Map<UUID, int[]> LEITURAS = new HashMap<>();
    private static final int[] SUMIDO = new int[4];
    private static final Map<UUID, Long> INICIO = new HashMap<>();
    private static final DustParticleOptions MEDO = new DustParticleOptions(new Vector3f(1f, 0.82f, 0.12f), 2f);
    private static final DustParticleOptions VERDE = new DustParticleOptions(new Vector3f(0.17f, 0.85f, 0.29f), 1.6f);

    /** O ferido i (1..3), no espaço: no caminho da Terra até Oa, um pouco para o lado. */
    public static BlockPos ferido(int i) {
        Vec3 e = SpaceBodies.EARTH.center(), o = SpaceBodies.byId("oa").center();
        double f = new double[]{0.3, 0.55, 0.8}[i - 1];
        Vec3 dir = o.subtract(e);
        Vec3 lado = new Vec3(-dir.z, 0, dir.x).normalize().scale(i == 2 ? -2500 : 2500);
        Vec3 p = e.add(dir.scale(f)).add(lado);
        return BlockPos.containing(p.x, 200, p.z);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        LoreData d = MissionManager.data(p);
        if (d == null) return;
        // quem terminou o Capítulo 2 antes de o 3 existir recebe o começo dele
        if (p.tickCount % 100 == 70 && d.isDone("parallax_7") && !d.isActive("parallax_8") && !d.isDone("parallax_8")) {
            MissionManager.start(p, "parallax_8");
            p.sendSystemMessage(Component.translatable("parallax.lanterna.cap3_chamado").withStyle(ChatFormatting.GOLD));
        }
        boolean noEspaco = p.level().dimension().equals(SpaceBodies.SPACE);
        if (d.isActive("parallax_8") && noEspaco) socorrer(p);
        else if (d.isActive("parallax_9") && noEspaco) sentinelas(p);
        else if (d.isActive("parallax_10")) oa(p);
    }

    private static double dist(ServerPlayer p, BlockPos b) { return p.position().distanceTo(Vec3.atCenterOf(b)); }

    // ===================== O Rastro de Anéis =====================

    /** O que o jogador está vendo agora: o envio de um corpo/ferido (tipo 1) ou a memória do anel (tipo 2). */
    private record Acao(int tipo, int i, long t0, Vec3 inicio, Vec3 rumo, @org.jetbrains.annotations.Nullable UUID corpo) {}
    private static final Map<UUID, Acao> ACAO = new HashMap<>();
    /** Ferido sendo levado agora (para dois jogadores não levarem o mesmo ao mesmo tempo). */
    private static final boolean[] INDO = new boolean[4];
    /** A projeção do Dario na memória do anel (uma por jogador assistindo). */
    private static final Map<UUID, UUID> PROJECAO = new HashMap<>();

    /** Quanto a esfera já andou na direção de Oa (o cliente usa a mesma conta para a câmera). */
    public static double desloc(float t) { return t < 60 ? 0 : 0.03 * (t - 60) * (t - 60); }

    static boolean enviado(ServerLevel l, int i) { return com.lanterna.lore.LoreWorldData.get(l.getServer()).siteBuilt("rastro:enviado_" + i); }

    private static void socorrer(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        if (ACAO.containsKey(p.getUUID())) { acao(p); return; }
        int[] lido = LEITURAS.computeIfAbsent(p.getUUID(), k -> new int[4]);
        for (int i = 1; i <= 2; i++) {
            if (FonteDados.chamado(p, "parallax:ferido_" + i) >= 1) continue;
            BlockPos b = ferido(i);
            double d = dist(p, b);
            if (d > 200) { lido[i] = 0; continue; }
            // outro Lanterna já levou este corpo
            if (enviado(l, i)) {
                if (d < 60) {
                    FonteDados.chamado(p, "parallax:ferido_" + i, 1);
                    p.sendSystemMessage(Component.translatable("parallax.lanterna.ja_enviado", NOMES[i - 1]).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
                    MissionManager.evaluate(p, MissionManager.data(p));
                }
                continue;
            }
            LanternaEntity f = garantir(l, i);
            if (f == null) continue;
            if (p.tickCount % 10 == 0) l.sendParticles(p, ParticleTypes.SMOKE, true, f.getX(), f.getY() + 1, f.getZ(), 4, 1.5, 1.5, 1.5, 0.01);
            if (p.distanceTo(f) < RAIO_SOCORRO && !INDO[i]) {
                lido[i]++;
                if (lido[i] % 10 == 0) p.displayClientMessage(Component.translatable("parallax.lanterna.enviando", lido[i] * 100 / LEITURA).withStyle(ChatFormatting.GREEN), true);
                if (lido[i] >= LEITURA && !Cenas.emCena(p)) { lido[i] = 0; enviar(p, f, i, "ferido_envio"); }
            } else lido[i] = Math.max(0, lido[i] - 1);
        }
    }

    /** Começa a cena: o anel envolve o ferido numa esfera de luz verde e ela parte para Oa. */
    private static void enviar(ServerPlayer p, LanternaEntity f, int i, String cena) {
        INDO[i] = true;
        Vec3 ini = f.position();
        Vec3 rumo = SpaceBodies.byId("oa").center().subtract(ini).normalize();
        // o jogador fica de lado, fora do caminho da esfera
        Vec3 lado = new Vec3(-rumo.z, 0, rumo.x).normalize();
        Vec3 fora = ini.add(lado.scale(9)).subtract(rumo.scale(4)).add(0, 2, 0);
        p.teleportTo(p.serverLevel(), fora.x, fora.y, fora.z, p.getYRot(), p.getXRot());
        ACAO.put(p.getUUID(), new Acao(1, i, p.serverLevel().getGameTime(), ini, rumo, f.getUUID()));
        Cenas.mostrar(p, cena, ini, ini.add(rumo));
        p.serverLevel().playSound(null, f.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.5f, 1.2f);
    }

    /** A cada tick, enquanto o jogador vê o envio ou a memória. */
    private static void acao(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        Acao a = ACAO.get(p.getUUID());
        long t = l.getGameTime() - a.t0();
        if (a.tipo() == 1) {
            // 1.6.1: o corpo é seguido pelo id (antes, longe do ponto dele o jogo o perdia e ele ficava parado no espaço)
            LanternaEntity f = a.corpo() != null && l.getEntity(a.corpo()) instanceof LanternaEntity c && c.isAlive() ? c : null;
            if (f != null) {
                Vec3 at = a.inicio().add(a.rumo().scale(desloc(t)));
                // a cúpula se fecha em volta dele: o corpo fica reto, deitado, com a cabeça para Oa
                if (t == 10) {
                    f.setFerido((POSES[a.i()] & LanternaEntity.FERIDO_SEM_BRACO) | LanternaEntity.FERIDO_RETO);
                    float yaw = (float) Math.toDegrees(Math.atan2(-a.rumo().x, a.rumo().z));
                    f.setYRot(yaw); f.setYBodyRot(yaw); f.setYHeadRot(yaw);
                }
                if (t >= 60) {
                    // longe demais (fora do pedaço carregado): o corpo some aqui, para nunca ficar guardado no espaço
                    if (!l.hasChunkAt(BlockPos.containing(at))) { f.discard(); f = null; }
                    else f.teleportTo(at.x, at.y, at.z);
                }
            }
            if (f != null) {
                // o brilho da cúpula se formando (a cúpula em si é desenhada pelo cliente)
                if (t >= 4 && t < 14 && t % 2 == 0) {
                    float r = (float) Math.min(1.8, (t - 4) / 10.0 * 1.8);
                    for (int k = 0; k < 26; k++) {
                        double u = l.random.nextDouble() * 2 - 1, th = l.random.nextDouble() * Math.PI * 2, q = Math.sqrt(1 - u * u);
                        l.sendParticles(VERDE, f.getX() + q * Math.cos(th) * r, f.getY() + 0.4 + u * r, f.getZ() + q * Math.sin(th) * r, 1, 0, 0, 0, 0);
                    }
                }
                if (t >= 60 && t % 2 == 0) l.sendParticles(ParticleTypes.END_ROD, f.getX(), f.getY() + 0.4, f.getZ(), 3, 0.6, 0.6, 0.6, 0.01);
                if (t == 58) l.playSound(null, f.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 2f, 0.6f);
            }
            String cena = a.i() == 3 ? "ferido_envio_vivo" : "ferido_envio";
            if (t >= Cenas.duracao(cena)) {
                ACAO.remove(p.getUUID());
                INDO[a.i()] = false;
                for (var anel : l.getEntitiesOfClass(Display.ItemDisplay.class, new AABB(ferido(a.i())).inflate(40), e -> e.getTags().contains(TAG + "_" + a.i()))) anel.discard();
                if (f != null) f.discard();
                com.lanterna.lore.LoreWorldData.get(l.getServer()).markSite("rastro:enviado_" + a.i());
                if (a.i() < 3) {
                    FonteDados.chamado(p, "parallax:ferido_" + a.i(), 1);
                    p.sendSystemMessage(Component.translatable("parallax.lanterna.enviado", NOMES[a.i() - 1]).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
                } else terminarMemoria(p);
                MissionManager.evaluate(p, MissionManager.data(p));
            }
            return;
        }
        // tipo 2: a memória do anel, com a projeção do Dario (amarelo-ouro, com os anéis que arrancou)
        RaceEntity d = projecao(p, a);
        if (d != null) {
            Vec3 tavo = a.inicio(), rumo = a.rumo();
            Vec3 at; Vec3 olha;
            if (t < 90) { at = tavo.add(rumo.scale(7 - 4.8 * Math.min(1, t / 90.0))); olha = tavo.subtract(at); }
            else if (t < 165) { at = tavo.add(rumo.scale(2.2)); olha = tavo.subtract(at); }
            else if (t < 225) { at = tavo.add(rumo.scale(2.2)); olha = rumo; }
            else { at = tavo.add(rumo.scale(2.2 + 0.02 * (t - 225) * (t - 225))); olha = rumo; }
            float yaw = (float) Math.toDegrees(Math.atan2(-olha.x, olha.z));
            d.moveTo(at.x, at.y, at.z, yaw, 0);
            d.setYHeadRot(yaw);
            d.setYBodyRot(yaw);
            if (t == 140 || t == 146) d.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
            if (t == 150) {
                l.sendParticles(MEDO, tavo.x, tavo.y + 1.2, tavo.z, 60, 0.6, 0.6, 0.6, 0.05);
                l.playSound(null, BlockPos.containing(tavo), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1f, 0.6f);
            }
            if (t == 225) l.playSound(null, d.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 2f, 0.5f);
            if (t > 225 && t % 2 == 0) l.sendParticles(MEDO, d.getX(), d.getY() + 1, d.getZ(), 4, 0.3, 0.3, 0.3, 0);
        }
        if (t >= Cenas.duracao("rastro_memoria")) {
            ACAO.remove(p.getUUID());
            if (d != null) d.discard();
            PROJECAO.remove(p.getUUID());
            p.sendSystemMessage(Component.translatable("parallax.lanterna.depois_memoria").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            // depois da memória, o Tavo vai para Oa na esfera (se ainda estiver aqui)
            LanternaEntity f = enviado(l, 3) || INDO[3] ? null : garantir(l, 3);
            if (f != null) enviar(p, f, 3, "ferido_envio_vivo");
            else { terminarMemoria(p); MissionManager.evaluate(p, MissionManager.data(p)); }
        }
    }

    private static void terminarMemoria(ServerPlayer p) {
        FonteDados.chamado(p, "parallax:memoria", 1);
        p.sendSystemMessage(Component.translatable("parallax.lanterna.tavo_enviado").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    /** A projeção do Dario (só existe enquanto a memória passa). */
    @org.jetbrains.annotations.Nullable
    private static RaceEntity projecao(ServerPlayer p, Acao a) {
        ServerLevel l = p.serverLevel();
        UUID id = PROJECAO.get(p.getUUID());
        if (id != null && l.getEntity(id) instanceof RaceEntity e && e.isAlive()) return e;
        if (id != null) return null;
        RaceEntity e = LoreEntities.typeOf(Race.TERRANO).create(l);
        if (e == null) return null;
        Vec3 at = a.inicio().add(a.rumo().scale(7));
        e.moveTo(at.x, at.y, at.z, 0, 0);
        e.finalizeSpawn(l, l.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.EVENT, null, null);
        e.setRole("dario_memoria", BlockPos.containing(at));
        e.setInvulnerable(true);
        e.setNoGravity(true);
        e.setNoAi(true);
        e.addTag(TAG);
        e.addTag(TAG + "_memoria");
        l.addFreshEntity(e);
        PROJECAO.put(p.getUUID(), e.getUUID());
        return e;
    }

    static void fala(ServerPlayer p, String quem, String chave) {
        p.sendSystemMessage(Component.literal(quem + ": ").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)
                .append(Component.translatable(chave).withStyle(s -> s.withBold(false).withColor(0xB8F5C0))));
        p.playNotifySound(SoundEvents.VILLAGER_AMBIENT, SoundSource.NEUTRAL, 0.5f, 1.1f);
    }

    /** O Lanterna ferido i, flutuando parado no espaço, com o anel apagado girando ao lado (um para o mundo todo). */
    static LanternaEntity garantir(ServerLevel l, int i) {
        BlockPos b = ferido(i);
        if (!l.hasChunkAt(b)) return null;
        String tag = TAG + "_" + i;
        // 1.6.1: os feridos antigos (com o corpo dos povos dos planetas) saem; agora são Lanternas da Tropa
        for (RaceEntity velho : l.getEntitiesOfClass(RaceEntity.class, new AABB(b).inflate(40), e -> e.getTags().contains(tag))) velho.discard();
        var lista = l.getEntitiesOfClass(LanternaEntity.class, new AABB(b).inflate(40), e -> e.getTags().contains(tag));
        if (!lista.isEmpty()) {
            LanternaEntity f = lista.get(0);
            SUMIDO[i] = 0;
            // 1.4.1: nunca dois do mesmo ferido (nem dois anéis girando)
            for (int k = 1; k < lista.size(); k++) lista.get(k).discard();
            var aneis = l.getEntitiesOfClass(Display.ItemDisplay.class, new AABB(b).inflate(40), e -> e.getTags().contains(tag));
            // 1.4.2: os dois primeiros estão mortos e sem anel (o Dario levou); só o Tavo ainda tem um resto de anel
            for (int k = i < 3 ? 0 : 1; k < aneis.size(); k++) aneis.get(k).discard();
            if (i == 3 && l.getGameTime() % 30 == 0) l.sendParticles(VERDE, b.getX() + 1.8, b.getY() + 1.2, b.getZ() + 0.5, 3, 0.15, 0.15, 0.15, 0);
            if (!INDO[i] && f.distanceToSqr(Vec3.atBottomCenterOf(b)) > 9) f.teleportTo(b.getX() + 0.5, b.getY(), b.getZ() + 0.5);
            if (!INDO[i]) f.setFerido(POSES[i]);
            return f;
        }
        // já foi criado: as criaturas do pedaço podem ainda estar carregando; só cria de novo se sumir de vez
        var wd = com.lanterna.lore.LoreWorldData.get(l.getServer());
        if (wd.siteBuilt("rastro:" + tag + ":tropa") && ++SUMIDO[i] < 600) return null;
        SUMIDO[i] = 0;
        wd.markSite("rastro:" + tag + ":tropa");
        // um Lanterna Verde da Tropa (a mesma espécie sempre para o mesmo nome), deitado e sem anel
        LanternaEntity f = new LanternaEntity(com.lanterna.especies.EspeciesEntities.LANTERNA_NPC.get(), l);
        Especie esp = Especie.paraTropa(BuiltinCorps.GREEN, net.minecraft.util.RandomSource.create(7919L * i + 13));
        f.setup(esp, 1 + i % 3, Especie.Papel.LANTERNA, BuiltinCorps.GREEN, "roupa_tropa_green", false, false);
        f.moveTo(b.getX() + 0.5, b.getY(), b.getZ() + 0.5, 40 * i, 0);
        f.setFerido(POSES[i]);
        f.setCustomName(Component.literal(NOMES[i - 1]).withStyle(s -> s.withColor(BuiltinCorps.GREEN.color())));
        f.setCustomNameVisible(true);
        f.setInvulnerable(true);
        f.setNoGravity(true);
        f.setNoAi(true);
        f.setSilent(true);
        f.setPersistenceRequired();
        f.addTag(TAG);
        f.addTag(tag);
        l.addFreshEntity(f);
        // o Tavo ainda tem um resto de anel, quase sem carga (os outros dois, nenhum)
        Display.ItemDisplay anel = i == 3 ? EntityType.ITEM_DISPLAY.create(l) : null;
        if (anel != null) {
            CompoundTag t = new CompoundTag();
            t.put("item", PowerRingItem.create(BuiltinCorps.GREEN.id(), 0x2E7A3A, 5).save(new CompoundTag()));
            t.putString("billboard", "vertical");
            t.putString("item_display", "ground");
            anel.load(t);
            anel.moveTo(b.getX() + 1.2, b.getY() + 1.0, b.getZ() + 0.5);
            anel.addTag(TAG);
            anel.addTag(tag);
            l.addFreshEntity(anel);
        }
        return f;
    }

    /**
     * 1.6.1: um ferido que ficou para trás no espaço (o defeito antigo: o corpo parava no caminho até Oa) some quando o
     * pedaço dele carrega. Os feridos de verdade ficam perto do ponto deles.
     */
    @SubscribeEvent
    public static void entrou(net.minecraftforge.event.entity.EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !e.getEntity().getTags().contains(TAG) || e.getEntity().getTags().contains(TAG + "_memoria")) return;
        if (e.getEntity() instanceof Display.ItemDisplay) return;
        for (int i = 1; i <= 3; i++) {
            if (!e.getEntity().getTags().contains(TAG + "_" + i)) continue;
            if (e.getEntity() instanceof RaceEntity || (!INDO[i] && e.getEntity().position().distanceTo(Vec3.atBottomCenterOf(ferido(i))) > 40)) e.setCanceled(true);
        }
    }

    // ===================== Sentinelas do Medo =====================

    private static String minhas(ServerPlayer p) { return Despertar.CRIA + ":" + p.getUUID(); }

    private static void sentinelas(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        BlockPos b = ferido(3);
        if (ACAO.containsKey(p.getUUID())) { acao(p); return; }
        if (FonteDados.chamado(p, "parallax:memoria") >= 1) return;
        double d = dist(p, b);
        if (d > 90) return;
        LanternaEntity f = enviado(l, 3) ? null : garantir(l, 3);
        int onda = FonteDados.chamado(p, "parallax:sentinela");
        // depois das ondas: salvar o Tavo (4 s perto dele), e a memória do anel dele
        if (onda >= 3) {
            int[] lido = LEITURAS.computeIfAbsent(p.getUUID(), k -> new int[4]);
            if (f == null || INDO[3]) {
                if (!Cenas.emCena(p) && p.tickCount % 10 == 3) memoria(p, Vec3.atBottomCenterOf(b));
                return;
            }
            if (p.distanceTo(f) < RAIO_SOCORRO) {
                lido[3]++;
                if (lido[3] == 1) fala(p, NOMES[2], "parallax.lanterna.tavo_fala");
                if (lido[3] % 10 == 0) p.displayClientMessage(Component.translatable("parallax.lanterna.socorrendo", lido[3] * 100 / LEITURA).withStyle(ChatFormatting.GREEN), true);
                if (p.tickCount % 4 == 0) l.sendParticles(p, VERDE, true, f.getX(), f.getY() + 1, f.getZ(), 8, 0.5, 0.8, 0.5, 0);
                if (lido[3] >= LEITURA && !Cenas.emCena(p)) { lido[3] = 0; memoria(p, f.position()); }
            } else lido[3] = Math.max(0, lido[3] - 1);
            return;
        }
        if (p.tickCount % 10 != 3) return;
        var vivas = l.getEntitiesOfClass(Mob.class, new AABB(b).inflate(120), m -> m.isAlive() && m.getTags().contains(minhas(p)));
        for (Mob m : vivas) {
            if (p.tickCount % 20 == 3) l.sendParticles(MEDO, m.getX(), m.getY() + m.getBbHeight() * 0.6, m.getZ(), 2, 0.25, 0.25, 0.25, 0);
            if (m.getTarget() != p) m.setTarget(p);
        }
        if (!vivas.isEmpty()) return;
        if (onda == 0 && d < 45) {
            soltar(p, l, 1);
            FonteDados.chamado(p, "parallax:sentinela", 1);
            p.sendSystemMessage(Component.translatable("parallax.lanterna.sentinela_1").withStyle(ChatFormatting.GOLD));
        } else if (onda == 1) {
            soltar(p, l, 2);
            FonteDados.chamado(p, "parallax:sentinela", 2);
            p.sendSystemMessage(Component.translatable("parallax.lanterna.sentinela_2").withStyle(ChatFormatting.GOLD));
        } else if (onda == 2) {
            FonteDados.chamado(p, "parallax:sentinela", 3);
            p.sendSystemMessage(Component.translatable("parallax.lanterna.sentinelas_fim").withStyle(ChatFormatting.GREEN));
        }
    }

    /** A memória do anel do Tavo: a projeção do Dario chega, arranca o anel e parte para Oa. */
    private static void memoria(ServerPlayer p, Vec3 tavo) {
        ServerLevel l = p.serverLevel();
        Vec3 rumo = SpaceBodies.byId("oa").center().subtract(tavo).normalize();
        // o jogador fica fora do quadro (a câmera gira em volta do Tavo)
        Vec3 lado = new Vec3(-rumo.z, 0, rumo.x).normalize();
        Vec3 fora = tavo.add(lado.scale(-16)).add(0, 9, 0);
        p.teleportTo(l, fora.x, fora.y, fora.z, p.getYRot(), p.getXRot());
        ACAO.put(p.getUUID(), new Acao(2, 3, l.getGameTime(), tavo, rumo, null));
        Cenas.mostrar(p, "rastro_memoria", tavo, tavo.add(rumo.scale(60)));
    }

    /** Uma onda de sentinelas do medo (voam): vexes e phantoms, em volta do jogador. */
    private static void soltar(ServerPlayer p, ServerLevel l, int onda) {
        int n = onda == 1 ? 6 : 8;
        l.playSound(null, p.blockPosition(), SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 1.2f, 1.6f);
        for (int i = 0; i < n; i++) {
            EntityType<? extends Mob> tipo = i % 3 == 2 ? EntityType.PHANTOM : EntityType.VEX;
            Mob m = tipo.create(l);
            if (m == null) continue;
            double a = Math.PI * 2 * i / n;
            m.moveTo(p.getX() + Math.cos(a) * 12, p.getY() + 2 + (i % 2) * 3, p.getZ() + Math.sin(a) * 12, l.random.nextFloat() * 360, 0);
            m.finalizeSpawn(l, l.getCurrentDifficultyAt(p.blockPosition()), MobSpawnType.EVENT, null, null);
            m.setPersistenceRequired();
            m.addTag(Despertar.CRIA);
            m.addTag(minhas(p));
            m.setCustomName(Component.translatable("parallax.lanterna.sentinela").withStyle(ChatFormatting.YELLOW));
            m.addEffect(new MobEffectInstance(MobEffects.GLOWING, Integer.MAX_VALUE, 0, false, false));
            m.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, Integer.MAX_VALUE, 0, false, false));
            var vida = m.getAttribute(Attributes.MAX_HEALTH);
            if (vida != null) { vida.setBaseValue(vida.getBaseValue() * (onda == 1 ? 2 : 3)); m.setHealth(m.getMaxHealth()); }
            m.setTarget(p);
            l.addFreshEntity(m);
            l.sendParticles(MEDO, m.getX(), m.getY() + 0.5, m.getZ(), 20, 0.4, 0.6, 0.4, 0);
        }
    }

    // ===================== Rumo a Oa =====================

    private static void oa(ServerPlayer p) {
        if (FonteDados.chamado(p, "parallax:oa") >= 1) return;
        var corpo = SpaceBodies.byId("oa");
        if (corpo == null || !p.level().dimension().equals(corpo.dimension())) { INICIO.remove(p.getUUID()); return; }
        // o ponto da missão (o mesmo da seta do HUD: o desenho de Oa traduz o HUB para o lugar da Bateria Central)
        var m = MissoesParallax.mission("parallax_10");
        BlockPos h = m == null ? PlanetLore.HUB : m.objectives().get(0).pos();
        if (h == null) h = PlanetLore.HUB;
        if (Math.hypot(p.getX() - h.getX(), p.getZ() - h.getZ()) > 45) { INICIO.remove(p.getUUID()); return; }
        long agora = p.serverLevel().getGameTime();
        long t = agora - INICIO.computeIfAbsent(p.getUUID(), k -> agora);
        for (int i = 0; i < 3; i++) if (t == 10 + i * 70L) fala(p, "Mestre Toran", "parallax.lanterna.toran_" + (i + 1));
        if (t == 150) p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.AMBIENT, 2f, 0.5f);
        if (t >= 240) {
            INICIO.remove(p.getUUID());
            FonteDados.chamado(p, "parallax:oa", 1);
            fim(p);
            MissionManager.evaluate(p, MissionManager.data(p));
        }
    }

    private static void fim(ServerPlayer p) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 90, 25));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("parallax.lanterna.cap3_titulo").withStyle(ChatFormatting.GREEN)));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("parallax.lanterna.cap3_sub").withStyle(ChatFormatting.YELLOW)));
        p.sendSystemMessage(Component.translatable("parallax.lanterna.cap3_fim").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1f);
    }

    /** Teste: zera o capítulo do jogador. */
    public static void zerar(ServerPlayer p) {
        INICIO.remove(p.getUUID());
        ACAO.remove(p.getUUID());
        PROJECAO.remove(p.getUUID());
        var wd = com.lanterna.lore.LoreWorldData.get(p.server);
        for (int i = 1; i <= 3; i++) { wd.resetSite("rastro:enviado_" + i); wd.resetSite("rastro:" + TAG + "_" + i + ":tropa"); INDO[i] = false; SUMIDO[i] = 0; }
        LEITURAS.remove(p.getUUID());
        for (String k : new String[]{"parallax:ferido_1", "parallax:ferido_2", "parallax:ferido_3", "parallax:sentinela", "parallax:memoria", "parallax:oa"})
            FonteDados.chamado(p, k, 0);
    }

    private RastroAneis() {}
}
