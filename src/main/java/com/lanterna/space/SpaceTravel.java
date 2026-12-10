package com.lanterna.space;

import com.lanterna.LanternaMod;
import com.lanterna.capability.ModCapabilities;
import com.lanterna.capability.RingData;
import com.lanterna.power.RingPowers;
import com.lanterna.network.ModNetwork;
import com.lanterna.network.SpaceSeedPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

/**
 * Viagem entre Terra, espaço e planetas (tudo no servidor):
 *
 *   Terra   --(subir acima de Y 330)-->   espaço, logo acima da Terra
 *   espaço  --(entrar num planeta)---->   mundo do planeta, na superfície
 *   planeta --(subir acima de Y 330)-->   espaço, ao lado do planeta
 *   espaço  --(descer até a Terra)---->   mundo normal, de volta onde você saiu
 *
 * No espaço: quase sem gravidade, e sem o anel ligado não há oxigênio.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SpaceTravel {
    public static final int EXIT_HEIGHT = 330;
    private static final String SAIU_DE = "lanterna_saiu_de", CHEGOU_EM = "lanterna_chegou_em",
            CHEGOU_X = "lanterna_chegou_x", CHEGOU_Y = "lanterna_chegou_y", CHEGOU_Z = "lanterna_chegou_z";
    private static final String RETURN_TAG = "lanterna_space_return";
    private static final String ULT_X = "lanterna_esp_x", ULT_Y = "lanterna_esp_y", ULT_Z = "lanterna_esp_z";
    private static final UUID LOW_GRAVITY = UUID.fromString("6f0c5d2a-3c1e-4a8e-9a51-7d7a1e0b1a01");

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        if (player.isSpectator() || player.isPassenger()) return;
        ResourceKeyHolder dim = new ResourceKeyHolder(player.level().dimension());

        // Terra -> espaço
        if (dim.is(Level.OVERWORLD) && player.getY() > EXIT_HEIGHT) {
            CompoundTag back = new CompoundTag();
            back.putDouble("x", player.getX());
            back.putDouble("z", player.getZ());
            player.getPersistentData().put(RETURN_TAG, back);
            Vec3 arrive = SpaceBodies.arrivalFromEarth(player.getX(), player.getZ());
            player.getPersistentData().putString(SAIU_DE, "earth");
            travel(player, SpaceBodies.SPACE, arrive, player.getYRot(), 20f, "space.lanterna.enter");
            return;
        }

        // Planeta -> espaço (ao lado do planeta)
        if (SpaceBodies.isPlanet(player.level().dimension()) && player.getY() > EXIT_HEIGHT) {
            SpaceBodies.Body here = SpaceBodies.bodyAt(player.level().dimension(), player.getX(), player.getZ());
            // Sai ao lado do planeta (olhando para fora dele), sem passar do teto do espaço
            Vec3 out = here != null ? here.center().add(here.radius() + 60, 0, 0)
                    : ProceduralPlanets.spacePointForRegion(player.getX(), player.getZ());
            player.getPersistentData().putString(SAIU_DE, here != null ? here.id() : "");
            travel(player, SpaceBodies.SPACE, out, -90f, 0f, "space.lanterna.leave_planet");
            return;
        }

        if (!dim.is(SpaceBodies.SPACE)) return;

        // Voando pelo espaço (vazio) o servidor não precisa calcular colisão com blocos. Sem isso ele
        // pararia esperando carregar cada chunk vazio pelo caminho, travando o jogo em alta velocidade.
        RingData flyer = ModCapabilities.get(player).orElse(null);
        if (flyer != null && (flyer.hasRing() || RingPowers.vooArauto(player)) && flyer.flightEnabled()) player.noPhysics = true;

        // 0.50: logo depois de chegar ao espaço, o servidor às vezes ainda recebia a posição antiga do jogador (a do
        // planeta de onde ele saiu, perto de x=0 z=0). Desde que a Terra subiu (0.49.4), esse ponto fica DENTRO da
        // Terra no espaço: o jogador "pousava" na Terra e ficava entrando e saindo dela. Agora, nos primeiros segundos,
        // quem aparece longe de onde foi posto volta para o lugar certo, e ninguém pousa.
        CompoundTag pd = player.getPersistentData();
        long agora = player.server.overworld().getGameTime(), desde = agora - pd.getLong(CHEGOU_EM);
        if (pd.contains(CHEGOU_EM) && desde < 60) {
            Vec3 certo = new Vec3(pd.getDouble(CHEGOU_X), pd.getDouble(CHEGOU_Y), pd.getDouble(CHEGOU_Z));
            if (player.position().distanceTo(certo) > 100 && SpaceBodies.inside(player.position()) != null) {
                player.connection.teleport(certo.x, certo.y, certo.z, player.getYRot(), player.getXRot());
                player.setDeltaMovement(Vec3.ZERO);
            }
            return;
        }

        // 2.7.1: quem chega ao espaço sem o voo ligado caía de volta na Terra (a gravidade leve do espaço puxava para
        // baixo e, depois de ~20 s, ele "pousava" de novo). Agora: quem tem anel com energia já chega voando; quem não
        // tem fica flutuando parado por 30 s (sem cair) para poder ligar o voo.
        if (desde < 20 * 30 && !player.getAbilities().flying) {
            RingData rd = ModCapabilities.get(player).orElse(null);
            if (rd != null && (rd.hasRing() && rd.powerActive() || RingPowers.vooArauto(player)) && !rd.flightEnabled() && desde < 80
                    && !com.lanterna.lore.entity.boss.Controle.semVoo(player)) {
                rd.setFlightEnabled(true);
                RingPowers.applyFlightAbility(player, rd);
                RingPowers.sync(player, rd);
                player.displayClientMessage(Component.translatable("message.lanterna.flight_on"), true);
            } else if (rd == null || !rd.flightEnabled()) {
                Vec3 v = player.getDeltaMovement();
                if (v.y < 0) { player.setDeltaMovement(v.x, 0, v.z); player.hurtMarked = true; }
                player.fallDistance = 0;
            }
        }

        // Dentro do espaço: chegou num planeta (ou na Terra)?
        SpaceBodies.Body body = SpaceBodies.inside(player.position());
        if (body != null && SpaceBodies.isHidden(body.id())
                && !com.lanterna.mission.LoreCapability.get(player).map(com.lanterna.mission.LoreData::geneseRevealed).orElse(false)
                && !player.isCreative()) {
            body = null; // Gênese ainda escondido: não dá para pousar
        }
        // 0.54.1: Ryut partida ao meio: não dá mais para pousar nela
        if (body != null && "ryut".equals(body.id()) && com.lanterna.necron.SagaNecron.ryutPartida(player.server)
                && !com.lanterna.necron.SagaNecron.precisaDeRyut(player)) {
            com.lanterna.necron.SagaNecron.repelirDeRyut(player);
            return;
        }
        if (body != null && "mogo".equals(body.id()) && !com.lanterna.mogo.MogoMissoes.podePousar(player)) {
            com.lanterna.mogo.MogoMissoes.repelir(player, null);
            return;
        }
        // 0.50: quem acabou de sair de um planeta não cai nele de novo logo em seguida (a gravidade puxava de volta)
        if (body != null && desde < 20 * 15 && body.id().equals(pd.getString(SAIU_DE))) body = null;
        if (body != null) {
            // 2.7.4: só pousa quem atravessou a superfície. Se no tick anterior ele estava fora e longe do planeta
            // (mais de 150 blocos da superfície), a posição nova veio errada (rede/servidor com vários jogadores):
            // volta para o último ponto bom em vez de mandar para a Terra.
            boolean rapido = flyer != null && (flyer.autopilot() || flyer.hyper()) || Hiperespaco.ativo(player);
            if (pd.contains(ULT_X) && !rapido) {
                Vec3 ult = new Vec3(pd.getDouble(ULT_X), pd.getDouble(ULT_Y), pd.getDouble(ULT_Z));
                double longe = ult.distanceTo(body.center()) - body.radius();
                // 2.7.8: só é "posição velha" se o ponto novo é o mesmo x/z de onde ele estava no mundo anterior (Terra ou
                // planeta). Voando rápido de verdade (o embalo da hiperpropulsão) o pulo também passa de 150 blocos, e a
                // 2.7.4 recusava esse pouso: não dava mais para entrar na Terra voando.
                double ax = pd.getDouble("lanterna_ant_x"), az = pd.getDouble("lanterna_ant_z");
                boolean velha = pd.contains("lanterna_ant_x") && Math.abs(player.getX() - ax) < 24 && Math.abs(player.getZ() - az) < 24;
                if (!velha) longe = 0;
                int vezes = pd.getInt("lanterna_esp_recusas") + 1;
                if (longe > 150 && vezes <= 3) {
                    pd.putInt("lanterna_esp_recusas", vezes);
                    LanternaMod.LOGGER.warn("Lanterna: {} apareceu dentro de {} em {} vindo de {} ({} blocos da superfície): posição velha da rede, voltando",
                            player.getGameProfile().getName(), body.id(), player.position(), ult, (int) longe);
                    player.connection.teleport(ult.x, ult.y, ult.z, player.getYRot(), player.getXRot());
                    player.setDeltaMovement(Vec3.ZERO);
                    return;
                }
            }
            LanternaMod.LOGGER.info("Lanterna: {} pousou em {} (de {} | {} s no espaço | voo={} piloto={} hiper={} | jogadores online={})",
                    player.getGameProfile().getName(), body.id(), player.position(), desde / 20,
                    flyer != null && flyer.flightEnabled(), flyer != null && flyer.autopilot(), flyer != null && flyer.hyper(),
                    player.server.getPlayerCount());
            pd.remove(ULT_X);
            pd.remove("lanterna_esp_recusas");
            land(player, body);
            return;
        }
        pd.putDouble(ULT_X, player.getX()); pd.putDouble(ULT_Y, player.getY()); pd.putDouble(ULT_Z, player.getZ());
        if (player.tickCount % 100 == 0) pd.remove("lanterna_esp_recusas");

        // Limites do espaço: não deixa cair no "fundo do mundo"
        // (o espaço só tem blocos bem lá embaixo, de -512 a -449; acima disso é vazio e leve para o servidor)
        // Embaixo da Terra (o "chão" do espaço corta a metade de baixo dela): quem desce ali queria entrar na Terra.
        // Antes o servidor só puxava de volta para cima a cada tick e, voando rápido, o jogador ficava preso embaixo do
        // limite, com o servidor e o cliente discordando de onde ele estava.
        if (player.getY() < -495) {
            Vec3 e = SpaceBodies.EARTH.center();
            double dx = player.getX() - e.x, dz = player.getZ() - e.z;
            if (dx * dx + dz * dz < SpaceBodies.EARTH.radius() * SpaceBodies.EARTH.radius()) {
                land(player, SpaceBodies.EARTH);
                return;
            }
            if (player.getY() < -500) {
                player.teleportTo(player.getX(), -480, player.getZ());
                player.setDeltaMovement(Vec3.ZERO);
                player.hurtMarked = true;
            }
        }

        // Oxigênio: só o anel ligado protege
        if (player.tickCount % 20 == 0 && !player.isCreative()) {
            RingData data = ModCapabilities.get(player).orElse(null);
            boolean protectedByRing = data != null && data.hasRing() && data.powerActive();
            if (RingPowers.vooArauto(player)) {
                // 2.7.2: a energia da entidade protege o Arauto (Alt+G ligado): respira no espaço, sem gastar nada
            } else if (protectedByRing) {
                // Manter o escudo de vida gasta um pouco de carga (a primeira viagem para casa é por conta do anel)
                if (!RingPowers.homing(player)) RingPowers.setCharge(player, data, data.charge() - 1);
                if (data.charge() <= 0) {
                    data.setPowerActive(false);
                    player.displayClientMessage(Component.translatable("space.lanterna.ring_failed"), true);
                }
            } else {
                player.hurt(player.damageSources().drown(), 3.0f);
                player.displayClientMessage(Component.translatable("space.lanterna.no_oxygen"), true);
            }
        }
    }

    /** Entrou num corpo celeste: Terra (volta para onde saiu) ou planeta (pousa na superfície). */
    private static void land(ServerPlayer player, SpaceBodies.Body body) {
        ServerLevel target = player.server.getLevel(body.dimension());
        if (target == null) {
            LanternaMod.LOGGER.warn("Lanterna: o mundo do planeta {} não existe", body.id());
            return;
        }

        double x, z;
        if (body == SpaceBodies.EARTH) {
            CompoundTag back = player.getPersistentData().getCompound(RETURN_TAG);
            BlockPos spawn = target.getSharedSpawnPos();
            x = back.contains("x") ? back.getDouble("x") : spawn.getX();
            z = back.contains("z") ? back.getDouble("z") : spawn.getZ();
            travel(player, target.dimension(), new Vec3(x, EXIT_HEIGHT - 45, z), player.getYRot(), 30f, "space.lanterna.back_to_earth");
            player.setDeltaMovement(Vec3.ZERO);
            player.hurtMarked = true;
            return;
        }

        // Chega no alto do céu e desce enquanto o terreno carrega (sem travar o servidor)
        travel(player, target.dimension(), landingPoint(body, player.position()), player.getYRot(), 35f, "space.lanterna.landing");
        RingData data = ModCapabilities.get(player).orElse(null);
        boolean flying = data != null && data.hasRing() && data.powerActive() && data.flightEnabled();
        if (!flying) {
            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.SLOW_FALLING, 20 * 30, 0, false, false));
        }
    }

    /** Ponto de pouso num planeta: depende de que lado do planeta se entrou. */
    public static Vec3 landingPoint(SpaceBodies.Body body, Vec3 spacePos) {
        Vec3 dir = spacePos.subtract(body.center());
        Vec3 flat = new Vec3(dir.x, 0, dir.z);
        if (flat.lengthSqr() < 1.0E-4) flat = new Vec3(1, 0, 0);
        flat = flat.normalize().scale(body.lendario() ? 55 : body.procedural() != null ? 256 : 40);
        // cidade única (0.48): quem chega a um planeta de Tropa pousa no quartel, perto da Bateria Central
        if (com.lanterna.cidade.Layout.novo() && body.procedural() == null && !body.lendario()) {
            com.lanterna.lore.PlanetLore pl = com.lanterna.lore.PlanetLore.byPlanet(body.id());
            if (pl != null && pl != com.lanterna.lore.PlanetLore.GENESE)
                return new Vec3(com.lanterna.cidade.Cidade.CENTRO.getX() + flat.x * 0.25, 300, com.lanterna.cidade.Cidade.CENTRO.getZ() + 24);
        }
        // Planetas gerados ficam numa região própria do mundo do tipo deles
        double ox = body.procedural() != null ? body.procedural().regionX() : 0;
        double oz = body.procedural() != null ? body.procedural().regionZ() : 0;
        return new Vec3(ox + flat.x, 300, oz + flat.z);
    }

    /** Ponto do espaço ao sair de um mundo (Terra ou planeta) pelo alto. Guarda a volta para a Terra. */
    public static Vec3 exitPoint(ServerPlayer saver, net.minecraft.resources.ResourceKey<Level> from, double x, double z) {
        if (from.equals(Level.OVERWORLD)) {
            if (saver != null) {
                CompoundTag back = new CompoundTag();
                back.putDouble("x", x);
                back.putDouble("z", z);
                saver.getPersistentData().put(RETURN_TAG, back);
            }
            return SpaceBodies.arrivalFromEarth(x, z);
        }
        SpaceBodies.Body here = SpaceBodies.bodyAt(from, x, z);
        return here != null ? here.center().add(here.radius() + 60, 0, 0) : ProceduralPlanets.spacePointForRegion(x, z);
    }

    /** Onde voltar na Terra (de onde o jogador saiu). */
    public static Vec3 earthReturn(@org.jetbrains.annotations.Nullable ServerPlayer player, ServerLevel earth) {
        CompoundTag back = player != null ? player.getPersistentData().getCompound(RETURN_TAG) : new CompoundTag();
        BlockPos spawn = earth.getSharedSpawnPos();
        return new Vec3(back.contains("x") ? back.getDouble("x") : spawn.getX(), EXIT_HEIGHT - 45,
                back.contains("z") ? back.getDouble("z") : spawn.getZ());
    }

    public static void travel(ServerPlayer player, net.minecraft.resources.ResourceKey<Level> dimension, Vec3 pos,
                               float yaw, float pitch, String messageKey) {
        ServerLevel level = player.server.getLevel(dimension);
        if (level == null) return;
        LanternaMod.LOGGER.debug("Lanterna: {} viajou para {} em {}", player.getName().getString(), dimension.location(), pos);
        if (dimension.equals(SpaceBodies.SPACE) && !player.level().dimension().equals(SpaceBodies.SPACE)) {
            player.getPersistentData().putDouble("lanterna_ant_x", player.getX());
            player.getPersistentData().putDouble("lanterna_ant_z", player.getZ());
        }
        player.teleportTo(level, pos.x, pos.y, pos.z, yaw, pitch);
        player.fallDistance = 0;
        if (dimension.equals(SpaceBodies.SPACE)) {
            CompoundTag pd = player.getPersistentData();
            pd.putLong(CHEGOU_EM, player.server.overworld().getGameTime());
            pd.putDouble(CHEGOU_X, pos.x); pd.putDouble(CHEGOU_Y, pos.y); pd.putDouble(CHEGOU_Z, pos.z);
            pd.putDouble(ULT_X, pos.x); pd.putDouble(ULT_Y, pos.y); pd.putDouble(ULT_Z, pos.z);
        } else player.getPersistentData().remove(SAIU_DE);
        level.playSound(null, player.blockPosition(), SoundEvents.PORTAL_TRAVEL, SoundSource.PLAYERS, 0.25f, 1.6f);
        SpaceBodies.Body body = SpaceBodies.bodyAt(dimension, pos.x, pos.z);
        Component name = body != null ? body.displayName() : Component.translatable("planet.lanterna.space");
        player.displayClientMessage(Component.translatable(messageKey, name), true);
    }

    // ===================== Gravidade baixa no espaço =====================

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            updateGravity(player);
            // A hiperpropulsão acaba ao sair do espaço (o piloto automático continua)
            ModCapabilities.get(player).ifPresent(d -> d.setFlightMode(false, d.autopilot()));
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            updateGravity(player);
            ModNetwork.sendTo(player, new SpaceSeedPacket(ProceduralPlanets.seed()));
        }
    }

    /**
     * O espaço é vazio: não precisa carregar muitos chunks em volta do jogador.
     * Distância de visão curta lá (só para o servidor) deixa a chegada nos planetas bem mais rápida.
     */
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.getServer().getTickCount() % 100 != 0) return;
        ServerLevel space = event.getServer().getLevel(SpaceBodies.SPACE);
        if (space == null) return;
        int wanted = Math.min(SPACE_VIEW_DISTANCE, event.getServer().getPlayerList().getViewDistance());
        space.getChunkSource().setViewDistance(wanted);
        space.getChunkSource().setSimulationDistance(Math.min(wanted, event.getServer().getPlayerList().getSimulationDistance()));
    }

    private static final int SPACE_VIEW_DISTANCE = 4;

    /** Semente dos planetas gerados (a mesma para todos no servidor). */
    @SubscribeEvent
    public static void onServerStarting(net.minecraftforge.event.server.ServerAboutToStartEvent event) {
        long worldSeed = event.getServer().getWorldData().worldGenOptions().seed();
        ProceduralPlanets.setSeed(worldSeed ^ 0x4C616E7465726E61L);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) updateGravity(player);
    }

    private static void updateGravity(ServerPlayer player) {
        AttributeInstance gravity = player.getAttribute(ForgeMod.ENTITY_GRAVITY.get());
        if (gravity == null) return;
        gravity.removeModifier(LOW_GRAVITY);
        if (player.level().dimension().equals(SpaceBodies.SPACE)) {
            gravity.addTransientModifier(new AttributeModifier(LOW_GRAVITY, "lanterna_space", -0.072,
                    AttributeModifier.Operation.ADDITION));
        }
    }

    /** Pequeno atalho para comparar dimensões. */
    private record ResourceKeyHolder(net.minecraft.resources.ResourceKey<Level> key) {
        boolean is(net.minecraft.resources.ResourceKey<Level> other) { return key.equals(other); }
    }

    private SpaceTravel() {}
}
