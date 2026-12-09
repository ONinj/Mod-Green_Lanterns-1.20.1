package com.lanterna.client.devtest;

import com.lanterna.LanternaMod;
import com.lanterna.network.ModNetwork;
import com.lanterna.network.OpenLanternMenuPacket;
import com.lanterna.network.ToggleFlightPacket;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import com.lanterna.client.KeyBindings;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/**
 * SÓ PARA TESTE (não vai no .jar): roda um roteiro dentro do jogo e tira prints.
 * Ativado com -Dlanterna.autotest=true.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class DevAutoTest {
    /** Sol de teste (o Sol grande saiu do mapa em 0.47.0; as cenas antigas usam este). */
    private static final com.lanterna.space.Perigos.Perigo SOL_TESTE = com.lanterna.space.Perigos.ABISMO;

    private static final boolean ENABLED = Boolean.getBoolean("lanterna.autotest");
    private static final List<Step> STEPS = new ArrayList<>();
    private static int tick;
    private static int stepIndex;
    private static int waitUntil;

    private record Step(int delay, Runnable action) {}

    // Câmera lateral de teste: um suporte de armadura invisível acompanhando o jogador
    private static net.minecraft.world.entity.decoration.ArmorStand sideCam;
    private static double camSide = 90, camDist = 4.5, camUp = 0.6;

    private static void sideCamera(boolean on, double side, double dist, double up) {
        Minecraft mc = Minecraft.getInstance();
        if (!on) { mc.setCameraEntity(mc.player); sideCam = null; return; }
        camSide = side; camDist = dist; camUp = up;
        sideCam = new net.minecraft.world.entity.decoration.ArmorStand(net.minecraft.world.entity.EntityType.ARMOR_STAND, mc.level);
        sideCam.setInvisible(true);
        updateSideCam();
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.setCameraEntity(sideCam);
    }

    private static void updateSideCam() {
        Minecraft mc = Minecraft.getInstance();
        if (sideCam == null || mc.player == null) return;
        double yaw = Math.toRadians(mc.player.getYRot() + camSide);
        double ox = -Math.sin(yaw) * camDist, oz = Math.cos(yaw) * camDist;
        double oy = camUp - sideCam.getEyeHeight() + 0.9;
        // Posição atual e anterior seguem o jogador (para a câmera não "ficar para trás" em alta velocidade)
        sideCam.setPos(mc.player.getX() + ox, mc.player.getY() + oy, mc.player.getZ() + oz);
        sideCam.xo = sideCam.xOld = mc.player.xo + ox;
        sideCam.yo = sideCam.yOld = mc.player.yo + oy;
        sideCam.zo = sideCam.zOld = mc.player.zo + oz;
        double dy = 0.9 - (oy + sideCam.getEyeHeight());
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(ox * ox + oz * oz)));
        float look = (float) Math.toDegrees(Math.atan2(ox, -oz));
        sideCam.setYRot(look); sideCam.yRotO = look; sideCam.setYHeadRot(look);
        sideCam.setXRot(pitch); sideCam.xRotO = pitch;
    }

    private static void at(int delay, Runnable action) { STEPS.add(new Step(delay, action)); }

    private static void cmd(String command) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.connection.sendCommand(command);
    }

    private static void shot(String name) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, "lanterna_" + name + ".png", mc.getMainRenderTarget(), msg -> {});
        LanternaMod.LOGGER.info("AUTOTEST shot {} dim={} pos={} screen={}", name,
                mc.player != null ? mc.player.level().dimension().location() : null,
                mc.player != null ? mc.player.position() : null, mc.screen);
        if (mc.player != null) LanternaMod.LOGGER.info("AUTOTEST state fwd={} up={} flight={} active={} auto={} hyper={} speed={} chunk={}",
                mc.player.input.forwardImpulse, mc.options.keyUp.isDown(), com.lanterna.client.ClientRingData.flight,
                com.lanterna.client.ClientRingData.active, com.lanterna.client.flight.Autopilot.active(),
                com.lanterna.client.flight.ClientFlight.hyperOn(), com.lanterna.client.flight.ClientFlight.localSpeed(),
                mc.level.hasChunkAt(mc.player.getBlockX(), mc.player.getBlockZ()));
    }

    private static void look(float yaw, float pitch) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        mc.player.setYRot(yaw); mc.player.setXRot(pitch);
        mc.player.yRotO = yaw; mc.player.xRotO = pitch;
        mc.player.setYHeadRot(yaw); mc.player.setYBodyRot(yaw);
    }

    private static void hold(KeyMapping key, boolean down) {
        KeyMapping.set(key.getKey(), down);
    }

    private static void camera(CameraType type) {
        Minecraft.getInstance().options.setCameraType(type);
    }

    private static java.util.function.BooleanSupplier waitCond;
    private static int waitLimit;

    /** Espera uma condição (no máximo maxTicks). */
    private static void waitFor(java.util.function.BooleanSupplier cond, int maxTicks) {
        STEPS.add(new Step(1, () -> { waitCond = cond; waitLimit = tick + maxTicks; }));
    }

    private static final java.util.concurrent.atomic.AtomicInteger PENDING = new java.util.concurrent.atomic.AtomicInteger();

    /** Roda no servidor; os próximos passos esperam ele terminar (o servidor pode atrasar). */
    private static void server(java.util.function.Consumer<net.minecraft.server.level.ServerPlayer> fn) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        PENDING.incrementAndGet();
        server.execute(() -> {
            try { fn.accept(server.getPlayerList().getPlayers().get(0)); }
            finally { PENDING.decrementAndGet(); }
        });
    }

    private static void logState(String tag) {
        server(sp -> com.lanterna.mission.LoreCapability.get(sp).ifPresent(d ->
                LanternaMod.LOGGER.info("AUTOTEST lore {} active={} done={} rep={} aff={}", tag,
                        d.active().keySet(), d.completed(), d.reps(), d.affinity())));
    }

    private static <T extends net.minecraft.world.entity.Entity> T nearest(Class<T> cls, net.minecraft.server.level.ServerPlayer sp, double r,
                                                                          java.util.function.Predicate<T> filter) {
        T best = null;
        double bd = 1e18;
        for (T e : sp.level().getEntitiesOfClass(cls, sp.getBoundingBox().inflate(r), filter)) {
            double d = e.distanceToSqr(sp);
            if (d < bd) { bd = d; best = e; }
        }
        return best;
    }

    private static void construct(String id, boolean start) {
        ModNetwork.sendToServer(new com.lanterna.network.lore.ConstructCastPacket(id, start));
    }

    private static final String SCENE = System.getProperty("lanterna.autotest.scene", "full");

    /** Cena curta: cratera do Anel Caído, anel apagado + bateria e o Chamado por conquistas. */
    private static void sceneCaido() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(60, () -> {
            mc.options.hideGui = false;
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            cmd("gamemode creative"); cmd("time set 6000"); cmd("weather clear");
            cmd("gamerule doMobSpawning false"); cmd("kill @e[type=!player]");
            cmd("lantern reset"); cmd("clear @s");
            cmd("execute in minecraft:overworld run tp @s 400.5 -40 400.5");
        });
        waitFor(() -> mc.level.hasChunkAt(400, 400) && mc.player.blockPosition().getY() < -45, 400);
        // Mundo de teste é superplano (raso demais): monta um chão alto e constrói a cratera direto
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withSuppressedOutput().withPermission(4);
            sp.server.getCommands().performPrefixedCommand(src, "fill 380 -63 380 420 -46 420 minecraft:stone");
            sp.server.getCommands().performPrefixedCommand(src, "fill 380 -45 380 420 -45 420 minecraft:grass_block");
            sp.server.getCommands().performPrefixedCommand(src, "fill 380 -44 380 420 -32 420 minecraft:air");
            sp.server.getCommands().performPrefixedCommand(src, "fill 380 -31 380 420 -15 420 minecraft:air");
            var piece = new com.lanterna.worldgen.FallenRingPiece(new BlockPos(400, -45, 400), 0);
            piece.postProcess(sp.serverLevel(), sp.serverLevel().structureManager(), sp.serverLevel().getChunkSource().getGenerator(),
                    sp.getRandom(), piece.getBoundingBox(), new net.minecraft.world.level.ChunkPos(25, 25), new BlockPos(400, -45, 400));
            StringBuilder col = new StringBuilder();
            for (int y = -50; y <= -40; y++) col.append(y).append('=').append(sp.level().getBlockState(new BlockPos(403, y, 400)).getBlock()).append(' ');
            LanternaMod.LOGGER.info("AUTOTEST crater col {} top={}", col, sp.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, 403, 400));
        }));
        at(40, () -> { cmd("gamemode spectator"); cmd("tp @s 400.5 -33 419.5 180 38"); });
        at(160, () -> shot("caido1_crater"));
        at(5, () -> cmd("tp @s 400.5 -18 400.5 0 90"));
        at(100, () -> shot("caido2_top"));
        at(5, () -> cmd("gamemode creative"));
        at(5, () -> server(sp -> {
            BlockPos chest = null;
            for (BlockPos p : BlockPos.betweenClosed(396, -55, 396, 404, -40, 404))
                if (sp.level().getBlockState(p).is(net.minecraft.world.level.block.Blocks.CHEST)) { chest = p.immutable(); break; }
            LanternaMod.LOGGER.info("AUTOTEST chest={}", chest);
            if (chest != null && sp.level().getBlockEntity(chest) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity be) {
                be.unpackLootTable(sp);
                for (int i = 0; i < be.getContainerSize(); i++) {
                    var st = be.getItem(i);
                    if (!st.isEmpty()) LanternaMod.LOGGER.info("AUTOTEST chest item {} {}", st, st.getTag());
                    if (st.getItem() instanceof com.lanterna.item.DormantRingItem) { sp.getInventory().add(st.copy()); be.setItem(i, net.minecraft.world.item.ItemStack.EMPTY); }
                }
                net.minecraft.core.Direction f = be.getBlockState().getValue(net.minecraft.world.level.block.ChestBlock.FACING);
                BlockPos eye = chest.relative(f, 3);
                sp.teleportTo(eye.getX() + 0.5, eye.getY(), eye.getZ() + 0.5);
                sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, net.minecraft.world.phys.Vec3.atCenterOf(chest));
            }
            sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        }));
        at(5, () -> {});
        at(30, () -> shot("caido3_meteor"));
        at(5, () -> {
            var st = mc.player.getInventory().items.stream().filter(x -> x.getItem() instanceof com.lanterna.item.DormantRingItem).findFirst().orElse(null);
            if (st != null) for (var line : st.getTooltipLines(mc.player, net.minecraft.world.item.TooltipFlag.NORMAL))
                LanternaMod.LOGGER.info("AUTOTEST tooltip {}", line.getString());
        });
        // A Bateria Cinzelada: o anel encosta, a bateria quebra e o anel escolhe uma cor
        at(5, () -> server(sp -> {
            var ringStack = sp.getInventory().items.stream().filter(x -> x.getItem() instanceof com.lanterna.item.DormantRingItem).findFirst().orElse(null);
            if (ringStack == null) { LanternaMod.LOGGER.warn("AUTOTEST sem anel apagado"); return; }
            sp.teleportTo(400.5, -44, 418.5);
            sp.setYRot(180);
            BlockPos at = new BlockPos(400, -44, 416);
            sp.level().setBlock(at, com.lanterna.registry.ModBlocks.CHISELED_BATTERY.get().defaultBlockState(), 3);
            sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ringStack.copy()); ringStack.setCount(0);
        }));
        at(40, () -> shot("caido4_battery"));
        at(5, () -> server(sp -> {
            BlockPos at = new BlockPos(400, -44, 416);
            var res = sp.level().getBlockState(at).use(sp.level(), sp, net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at), net.minecraft.core.Direction.UP, at, false));
            LanternaMod.LOGGER.info("AUTOTEST chiseled use={} batteryLeft={} pending={}", res, sp.level().getBlockState(at),
                    com.lanterna.capability.ModCapabilities.get(sp).map(d -> d.isSelectionPending()).orElse(false));
        }));
        at(30, () -> shot("caido5_energize"));
        at(150, () -> { shot("caido6_chosen"); server(sp -> {
            var d = com.lanterna.capability.ModCapabilities.get(sp).orElse(null);
            LanternaMod.LOGGER.info("AUTOTEST after awaken hasRing={} corps={} charge={}/{}", d.hasRing(), d.corps(), d.charge(), d.maxCharge());
            com.lanterna.mission.LoreCapability.get(sp).ifPresent(l -> LanternaMod.LOGGER.info("AUTOTEST lore active={}", l.active().keySet()));
        }); });
        // O anel leva o novo Lanterna ao planeta da Tropa
        at(10, () -> LanternaMod.LOGGER.info("AUTOTEST autopilot={}", com.lanterna.client.flight.Autopilot.active()));
        waitFor(() -> { String d = mc.player.level().dimension().location().getPath(); return !d.equals("overworld") && !d.equals("space"); }, 7000);
        waitFor(() -> !com.lanterna.client.flight.Autopilot.active(), 1500);
        at(60, () -> { shot("home1_arrived"); LanternaMod.LOGGER.info("AUTOTEST home={} charge={}", mc.player.level().dimension().location(),
                com.lanterna.client.ClientRingData.charge); });
        // Guardião Emissário na base
        at(5, () -> server(sp -> sp.teleportTo(0.5, sp.serverLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0) + 1, 0.5)));
        at(80, () -> server(sp -> {
            var g = nearest(com.lanterna.lore.entity.RaceEntity.class, sp, 60, r -> r.race() == com.lanterna.lore.entity.Race.GUARDIAO);
            LanternaMod.LOGGER.info("AUTOTEST guardian={}", g);
            if (g != null) {
                sp.teleportTo(g.getX(), g.getY(), g.getZ() - 4);
                sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, g.position().add(0, 1.5, 0));
            }
        }));
        at(40, () -> shot("home2_guardian"));
        at(5, () -> server(sp -> {
            var g = nearest(com.lanterna.lore.entity.RaceEntity.class, sp, 20, r -> r.race() == com.lanterna.lore.entity.Race.GUARDIAO);
            if (g != null) com.lanterna.lore.entity.NpcDialogs.open(sp, g);
        }));
        waitFor(() -> mc.screen != null, 200);
        at(20, () -> shot("home3_dialog"));
        at(5, () -> { mc.setScreen(null); server(sp -> com.lanterna.mission.LoreCapability.get(sp).ifPresent(l ->
                LanternaMod.LOGGER.info("AUTOTEST after guardian active={} done={}", l.active().keySet(), l.completed()))); });
        // Inimizade: um morador de uma Tropa inimiga ataca; soco com afinidade
        at(5, () -> server(sp -> {
            var mine = com.lanterna.lore.Factions.playerCorps(sp);
            for (var r : com.lanterna.lore.entity.Race.values()) {
                if (r == com.lanterna.lore.entity.Race.GUARDIAO) continue;
                LanternaMod.LOGGER.info("AUTOTEST faction {} ({}) hates {} = {}", r, com.lanterna.lore.Factions.raceCorps(r), mine,
                        com.lanterna.lore.Factions.raceHatesPlayer(r, sp));
            }
            var z = net.minecraft.world.entity.EntityType.IRON_GOLEM.create(sp.serverLevel());
            z.moveTo(sp.getX() + 2, sp.getY(), sp.getZ()); z.setNoAi(true); z.addTag("punch"); sp.serverLevel().addFreshEntity(z);
        }));
        at(30, () -> server(sp -> {
            var z = nearest(net.minecraft.world.entity.animal.IronGolem.class, sp, 8, e -> e.getTags().contains("punch"));
            if (z == null) return;
            float before = z.getHealth(); sp.attack(z);
            var rd = com.lanterna.capability.ModCapabilities.get(sp).orElse(null);
            LanternaMod.LOGGER.info("AUTOTEST punch lvl0={} ring={} active={} charge={} hand={}", before - z.getHealth(), rd.hasRing(), rd.powerActive(), rd.charge(), sp.getMainHandItem());
            com.lanterna.construct.Affinity.add(sp, 30000);
        }));
        at(30, () -> server(sp -> {
            var z = nearest(net.minecraft.world.entity.animal.IronGolem.class, sp, 8, e -> e.getTags().contains("punch"));
            if (z == null) return;
            z.invulnerableTime = 0; float before = z.getHealth(); sp.attack(z);
            LanternaMod.LOGGER.info("AUTOTEST punch lvl5={}", before - z.getHealth());
            z.discard();
            sp.setHealth(10); sp.getFoodData().setFoodLevel(10);
        }));
        at(200, () -> server(sp -> LanternaMod.LOGGER.info("AUTOTEST passives health={} food={}", sp.getHealth(), sp.getFoodData().getFoodLevel())));
        at(5, () -> mc.setScreen(com.lanterna.client.mission.JournalScreen.ringTab()));
        at(20, () -> shot("home4_journal"));
        at(5, () -> mc.setScreen(null));
        at(10, () -> cmd("execute in minecraft:overworld run tp @s 410.5 -40 410.5"));
        at(60, () -> {});
        // O Chamado por conquistas
        at(40, () -> { cmd("lantern reset"); cmd("advancement revoke @s everything"); });
        at(20, () -> cmd("advancement grant @s only minecraft:story/mine_diamond"));
        at(20, () -> cmd("advancement grant @s only minecraft:story/enter_the_nether"));
        at(20, () -> shot("call1_sign"));
        at(5, () -> cmd("advancement grant @s only minecraft:story/enchant_item"));
        at(40, () -> shot("call2_ceremony"));
        at(160, () -> server(sp -> {
            LanternaMod.LOGGER.info("AUTOTEST after call hasRing={} corps={}",
                    com.lanterna.capability.ModCapabilities.get(sp).map(d -> d.hasRing()).orElse(false),
                    com.lanterna.capability.ModCapabilities.get(sp).map(d -> String.valueOf(d.corps())).orElse("?"));
            LanternaMod.LOGGER.info("AUTOTEST recipe green={} known={}",
                    sp.server.getRecipeManager().byKey(LanternaMod.id("bateria_green")).isPresent(),
                    sp.getRecipeBook().contains(LanternaMod.id("bateria_green")));
        }));
        at(40, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** Cena curta: o que acontece com o anel e a bateria quando o portador morre. */
    private static void sceneMorte() {
        Minecraft mc = Minecraft.getInstance();
        java.util.function.Consumer<String> report = tag -> server(sp -> {
            var d = com.lanterna.capability.ModCapabilities.get(sp).orElse(null);
            var ring = com.lanterna.power.EquipmentHelper.ring(sp);
            var items = sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, sp.getBoundingBox().inflate(300));
            LanternaMod.LOGGER.info("AUTOTEST morte {} ring={} charge={}/{} battery={} drops={}", tag, !ring.isEmpty(),
                    com.lanterna.item.PowerRingItem.getStoredCharge(ring), d.maxCharge(), com.lanterna.power.EquipmentHelper.battery(sp),
                    items.stream().map(i -> i.getItem().getItem() + "@" + i.blockPosition().toShortString()).toList());
        });
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(60, () -> {
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            cmd("gamemode survival"); cmd("gamerule keepInventory false"); cmd("gamerule doImmediateRespawn true");
            cmd("kill @e[type=item]"); cmd("lantern reset"); cmd("clear @s");
            cmd("execute in minecraft:overworld run tp @s 400.5 -44 400.5");
        });
        at(40, () -> cmd("lantern choose lanterna:red"));
        at(200, () -> report.accept("escolhido"));
        // 80% de carga: o anel volta, a bateria fica
        at(10, () -> server(sp -> {
            var d = com.lanterna.capability.ModCapabilities.get(sp).orElse(null);
            com.lanterna.power.RingPowers.setCharge(sp, d, d.maxCharge() * 8 / 10);
            sp.kill();
        }));
        at(60, () -> { if (mc.player.isDeadOrDying()) mc.player.respawn(); mc.setScreen(null); });
        at(40, () -> report.accept("morte80"));
        // 30%: o anel cai junto com a bateria
        at(10, () -> server(sp -> {
            var d = com.lanterna.capability.ModCapabilities.get(sp).orElse(null);
            com.lanterna.power.RingPowers.setCharge(sp, d, d.maxCharge() * 3 / 10);
            sp.kill();
        }));
        at(60, () -> { if (mc.player.isDeadOrDying()) mc.player.respawn(); mc.setScreen(null); });
        at(40, () -> report.accept("morte30"));
        at(20, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** Cena: espécies, roupas, naves (pilotar, atirar, interior), blocos, nível, contratos e encontros. */
    private static void sceneNaves() {
        Minecraft mc = Minecraft.getInstance();
        java.util.function.Consumer<String> cmdServer = c -> server(sp -> sp.server.getCommands().performPrefixedCommand(
                sp.createCommandSourceStack().withSuppressedOutput().withPermission(4), c));
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> {
            mc.options.hideGui = false;
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            cmd("gamemode creative"); cmd("time set 6000"); cmd("weather clear"); cmd("gamerule doMobSpawning false");
            cmd("lantern reset"); cmd("clear @s");
            cmd("execute in minecraft:overworld run tp @s 600.5 -40 600.5");
        });
        waitFor(() -> mc.level.hasChunkAt(600, 600) && mc.player.blockPosition().getY() < -30, 400);
        at(20, () -> {
            cmdServer.accept("fill 560 -61 560 660 -61 660 minecraft:smooth_stone");
            cmdServer.accept("fill 560 -60 560 660 -40 600 minecraft:air");
            cmdServer.accept("fill 560 -60 600 660 -40 660 minecraft:air");
            cmdServer.accept("kill @e[type=!player]");
        });
        // ---- 18 espécies com o uniforme verde, e corrompidas ----
        at(20, () -> server(sp -> {
            var all = com.lanterna.especies.Especie.values();
            for (int i = 0; i < all.length; i++) {
                for (int row = 0; row < 2; row++) {
                    var e = new com.lanterna.especies.LanternaEntity(com.lanterna.especies.EspeciesEntities.LANTERNA_NPC.get(), sp.level());
                    e.setup(all[i], 1 + (i % 3), com.lanterna.especies.Especie.Papel.LANTERNA, com.lanterna.corps.BuiltinCorps.GREEN,
                            row == 0 ? "roupa_tropa_green" : "roupa_tropa_black", i % 5 == 0, row == 1);
                    e.moveTo(574 + i * 3 + 0.5, -60, 580 + row * 5 + 0.5, 180, 0);
                    e.setNoAi(true);
                    sp.level().addFreshEntity(e);
                }
            }
        }));
        at(40, () -> cmd("tp @s 600.5 -56 570 0 10"));
        at(60, () -> shot("n1_especies"));
        at(5, () -> cmd("tp @s 585.5 -57 574 0 12"));
        at(40, () -> shot("n2_especies_perto"));
        // Piratas, capitão, mercador, sem roupa, peles
        at(5, () -> server(sp -> {
            String[][] list = {{"drevan", "pirata"}, {"brutor", "capitao"}, {"qiri", "mercador"}, {"ilith", "nua"}, {"lumiae", "nua"}, {"aurith", "nua"}};
            for (int i = 0; i < list.length; i++) {
                var e = new com.lanterna.especies.LanternaEntity(com.lanterna.especies.EspeciesEntities.LANTERNA_NPC.get(), sp.level());
                var esp = com.lanterna.especies.Especie.byId(list[i][0]);
                switch (list[i][1]) {
                    case "pirata" -> e.setup(esp, 1, com.lanterna.especies.Especie.Papel.PIRATA, null, "roupa_pirata", false, false);
                    case "capitao" -> e.setup(esp, 2, com.lanterna.especies.Especie.Papel.CAPITAO, null, "roupa_capitao", false, false);
                    case "mercador" -> e.setup(esp, 3, com.lanterna.especies.Especie.Papel.MERCADOR, null, "roupa_mercador", false, false);
                    default -> e.setup(esp, 1 + i % 3, com.lanterna.especies.Especie.Papel.LANTERNA, com.lanterna.corps.BuiltinCorps.BLUE, null, false, false);
                }
                e.moveTo(578 + i * 3 + 0.5, -60, 596.5, 180, 0);
                e.setNoAi(true);
                sp.level().addFreshEntity(e);
                if (i < 3) e.triggerAnim("acao", i == 0 ? "attack.beam" : i == 1 ? "misc.salute" : "misc.talk");
            }
        }));
        at(5, () -> cmd("tp @s 585.5 -57 590 0 12"));
        at(40, () -> shot("n3_papeis"));
        // ---- Naves no chão ----
        at(5, () -> server(sp -> {
            String[][] ships = {{"nave_lanceira", "green"}, {"nave_patrulha", "yellow"}, {"nave_pirata", "1"}, {"nave_cargueiro", "2"},
                    {"nave_pirata_capitania", "1"}, {"destrocos_2", ""}};
            int[][] at = {{575, 615}, {592, 615}, {612, 615}, {635, 615}, {600, 645}, {645, 640}};
            for (int i = 0; i < ships.length; i++) {
                var n = com.lanterna.naves.NaveEntity.create(sp.level(), com.lanterna.naves.NaveTipo.byId(ships[i][0]), ships[i][1]);
                n.moveTo(at[i][0] + 0.5, -60, at[i][1] + 0.5, 30, 0);
                sp.level().addFreshEntity(n);
            }
        }));
        at(60, () -> cmd("tp @s 600.5 -40 595 0 30"));
        at(60, () -> shot("n4_naves"));
        at(5, () -> cmd("tp @s 600.5 -45 620 0 25"));
        at(50, () -> shot("n5_capitania"));
        // ---- Blocos de interior ----
        at(5, () -> server(sp -> {
            int x = 570;
            for (var b : com.lanterna.naves.bloco.NaveBlocks.ALL) {
                if (b == com.lanterna.naves.bloco.NaveBlocks.QUADRO_CONTRATOS || b == com.lanterna.naves.bloco.NaveBlocks.NAVE_PORTA
                        || b == com.lanterna.naves.bloco.NaveBlocks.NAVE_BELICHE) continue;
                sp.level().setBlock(new BlockPos(x, -60, 562), b.get().defaultBlockState(), 3);
                x += 2;
            }
            var porta = com.lanterna.naves.bloco.NaveBlocks.NAVE_PORTA.get().defaultBlockState();
            sp.level().setBlock(new BlockPos(x, -60, 562), porta, 3);
            sp.level().setBlock(new BlockPos(x, -59, 562), porta.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                    net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 3);
        }));
        at(5, () -> cmd("tp @s 585.5 -58 568 180 15"));
        at(40, () -> shot("n6_blocos"));
        // ---- Pilotar a Lanceira ----
        at(5, () -> server(sp -> {
            var n = nearest(com.lanterna.naves.NaveEntity.class, sp, 80, x -> x.getTipoNave().equals("nave_lanceira"));
            LanternaMod.LOGGER.info("AUTOTEST lanceira={}", n);
            if (n != null) { sp.teleportTo(n.getX(), n.getY() + 2, n.getZ()); sp.startRiding(n, true); }
        }));
        at(30, () -> { camera(CameraType.THIRD_PERSON_BACK); LanternaMod.LOGGER.info("AUTOTEST riding={}", mc.player.getVehicle()); shot("n7_cabine"); });
        at(5, () -> com.lanterna.naves.NaveEntity.CLIENT_INPUT = n -> new com.lanterna.naves.NaveEntity.Input(1f, 0, true, false, false));
        at(50, () -> { shot("n8_voando"); LanternaMod.LOGGER.info("AUTOTEST voo pos={}", mc.player.getVehicle() != null ? mc.player.getVehicle().position() : null); });
        at(5, () -> com.lanterna.client.naves.ClientNaves.fire());
        at(4, () -> shot("n9_tiro"));
        at(5, () -> { com.lanterna.client.naves.ClientNaves.init(); });
        at(40, () -> server(sp -> LanternaMod.LOGGER.info("AUTOTEST nave server pos={} pousada={}", sp.getVehicle() != null ? sp.getVehicle().position() : null,
                sp.getVehicle() instanceof com.lanterna.naves.NaveEntity n ? n.pousada() : null)));
        // ---- Interior ----
        at(5, () -> server(sp -> {
            if (sp.getVehicle() instanceof com.lanterna.naves.NaveEntity n) { sp.stopRiding(); com.lanterna.naves.NaveInterior.entrar(sp, n); }
        }));
        at(60, () -> { camera(CameraType.FIRST_PERSON); LanternaMod.LOGGER.info("AUTOTEST interior dim={} pos={}", mc.player.level().dimension().location(), mc.player.position()); shot("n10_interior"); });
        at(5, () -> look(mc.player.getYRot() + 180, 10));
        at(20, () -> shot("n11_interior_b"));
        at(5, () -> server(sp -> com.lanterna.naves.NaveInterior.sair(sp)));
        at(40, () -> LanternaMod.LOGGER.info("AUTOTEST saiu dim={} pos={}", mc.player.level().dimension().location(), mc.player.position()));
        // ---- Nível: XP e HUD ----
        at(5, () -> { cmd("lantern choose lanterna:green"); });
        waitFor(() -> com.lanterna.client.ClientRingData.hasRing, 400);
        at(40, () -> { cmd("gamemode survival"); server(sp -> com.lanterna.tropa.Nivel.addXp(sp, 3200, net.minecraft.network.chat.Component.literal("teste"))); });
        at(10, () -> shot("n12_nivel"));
        at(30, () -> server(sp -> com.lanterna.mission.LoreCapability.get(sp).ifPresent(d ->
                LanternaMod.LOGGER.info("AUTOTEST xp={} nivel={} hp={} active={}", d.xp(), com.lanterna.tropa.Nivel.nivel(d.xp()), sp.getMaxHealth(), d.active().keySet()))));
        // ---- Base de Oa: Lanternas e quadro de contratos ----
        waitFor(() -> mc.player.level().dimension().location().getPath().equals("oa") || !com.lanterna.client.flight.Autopilot.active(), 3000);
        waitFor(() -> !com.lanterna.client.flight.Autopilot.active(), 1500);
        at(10, () -> { cmd("gamemode creative"); cmd("execute in lanterna:oa run tp @s 0.5 120 -4.5"); });
        at(80, () -> server(sp -> {
            int y = sp.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 3, -8);
            sp.teleportTo(3.5, y, -6.5);
            sp.setYRot(180);
        }));
        at(80, () -> { look(180, 0); shot("n13_quadro"); });
        at(5, () -> server(sp -> com.lanterna.tropa.Contratos.abrirQuadro(sp, true)));
        waitFor(() -> mc.screen != null, 200);
        at(20, () -> shot("n14_quadro_tela"));
        at(5, () -> { mc.setScreen(null); server(sp -> {
            var ids = com.lanterna.tropa.Contratos.ofertas("oa", com.lanterna.tropa.Contratos.dia(sp));
            com.lanterna.tropa.Contratos.aceitar(sp, ids.get(0));
            com.lanterna.tropa.Contratos.aceitar(sp, ids.get(1));
            com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> LanternaMod.LOGGER.info("AUTOTEST contratos active={}", d.active().keySet()));
            var lanternas = sp.level().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(40));
            LanternaMod.LOGGER.info("AUTOTEST lanternas na base={}", lanternas.size());
        }); });
        at(5, () -> cmd("tp @s 0.5 ~ 8.5 180 10"));
        at(40, () -> shot("n15_base_lanternas"));
        // ---- Encontro no espaço ----
        at(5, () -> cmd("execute in lanterna:space run tp @s 0 -200 0"));
        waitFor(() -> mc.player.level().dimension().location().getPath().equals("space"), 400);
        at(40, () -> server(sp -> com.lanterna.tropa.Encontros.forcar(sp, "pirata")));
        at(5, () -> server(sp -> com.lanterna.tropa.Encontros.forcar(sp, "patrulha")));
        at(160, () -> { shot("n16_encontro"); server(sp -> {
            for (var n : sp.level().getEntitiesOfClass(com.lanterna.naves.NaveEntity.class, sp.getBoundingBox().inflate(250)))
                LanternaMod.LOGGER.info("AUTOTEST encontro {} ia={} dist={} hp={} piloto={}", n.getTipoNave(), n.ia(), (int) n.distanceTo(sp), n.hp(), n.getControllingPassenger());
        }); });
        at(5, () -> server(sp -> {
            var n = nearest(com.lanterna.naves.NaveEntity.class, sp, 250, x -> x.ia().equals("pirata"));
            if (n != null) { sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, n.position()); }
        }));
        at(30, () -> shot("n17_pirata"));
        at(20, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** Fotos das naves em 3/4, uma por vez (espectador, sem cair). */
    private static void sceneNavesFoto() {
        Minecraft mc = Minecraft.getInstance();
        java.util.function.Consumer<String> cmdServer = c -> server(sp -> sp.server.getCommands().performPrefixedCommand(
                sp.createCommandSourceStack().withSuppressedOutput().withPermission(4), c));
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.hideGui = true; cmd("gamemode spectator"); cmd("time set 6000");
            cmd("execute in minecraft:overworld run tp @s 800.5 -50 800.5"); });
        waitFor(() -> mc.level.hasChunkAt(800, 800), 400);
        at(20, () -> { cmdServer.accept("kill @e[type=!player]"); cmdServer.accept("fill 760 -61 760 840 -61 840 minecraft:smooth_stone"); });
        String[][] ships = {{"nave_lanceira", "green", "16"}, {"nave_pirata", "1", "26"}, {"nave_patrulha", "violet", "24"},
                {"nave_cargueiro", "1", "34"}, {"nave_pirata_capitania", "2", "60"}, {"destrocos_2", "", "24"}};
        for (String[] sh : ships) {
            at(10, () -> server(sp -> {
                for (var o : sp.level().getEntitiesOfClass(com.lanterna.naves.NaveEntity.class, sp.getBoundingBox().inflate(200))) o.discard();
                var n = com.lanterna.naves.NaveEntity.create(sp.level(), com.lanterna.naves.NaveTipo.byId(sh[0]), sh[1]);
                n.moveTo(800.5, -60, 800.5, 0, 0);
                sp.level().addFreshEntity(n);
            }));
            double d = Double.parseDouble(sh[2]);
            // nave olha para +z (yaw 0); câmera na frente-esquerda, olhando para ela
            at(10, () -> cmd(String.format(java.util.Locale.ROOT, "tp @s %.1f %.1f %.1f %.1f %.1f", 800.5 + d * 0.7, -60 + d * 0.45, 800.5 + d * 0.7, 135.0, 22.0)));
            at(60, () -> shot("f_" + sh[0] + "_frente"));
            at(5, () -> cmd(String.format(java.util.Locale.ROOT, "tp @s %.1f %.1f %.1f %.1f %.1f", 800.5 - d * 0.7, -60 + d * 0.45, 800.5 - d * 0.7, -45.0, 22.0)));
            at(40, () -> shot("f_" + sh[0] + "_tras"));
        }
        // Espécies de frente
        at(10, () -> server(sp -> {
            for (var o : sp.level().getEntitiesOfClass(com.lanterna.naves.NaveEntity.class, sp.getBoundingBox().inflate(200))) o.discard();
            var all = com.lanterna.especies.Especie.values();
            for (int i = 0; i < all.length; i++) {
                var e = new com.lanterna.especies.LanternaEntity(com.lanterna.especies.EspeciesEntities.LANTERNA_NPC.get(), sp.level());
                var c = all[i].tropa != null ? all[i].tropa : com.lanterna.corps.BuiltinCorps.GREEN;
                e.setup(all[i], 1, com.lanterna.especies.Especie.Papel.LANTERNA, c, "roupa_tropa_" + c.id().getPath(), i % 4 == 0, false);
                e.moveTo(786 + (i % 9) * 3 + 0.5, -60, 800 + (i / 9) * 4 + 0.5, 180, 0);
                e.setYBodyRot(180); e.setYHeadRot(180);
                e.setNoAi(true);
                sp.level().addFreshEntity(e);
            }
        }));
        at(10, () -> cmd("tp @s 798.5 -56.5 815 180 12"));
        at(60, () -> shot("f_especies_frente"));
        at(20, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** Encontros no espaço. */
    private static void sceneEncontro() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            cmd("gamemode survival"); cmd("effect give @s resistance 99999 4 true"); cmd("lantern reset"); });
        at(20, () -> cmd("lantern choose lanterna:green"));
        waitFor(() -> com.lanterna.client.ClientRingData.hasRing, 400);
        at(10, () -> { cmd("execute in lanterna:space run tp @s 300 -200 300"); });
        waitFor(() -> mc.player.level().dimension().location().getPath().equals("space"), 600);
        at(60, () -> { com.lanterna.client.flight.Autopilot.clear(); cmd("tp @s 300 -200 300"); });
        at(60, () -> server(sp -> { com.lanterna.tropa.Encontros.forcar(sp, "pirata"); com.lanterna.tropa.Encontros.forcar(sp, "patrulha");
            com.lanterna.tropa.Encontros.forcar(sp, "cargueiro"); }));
        for (int k = 0; k < 4; k++) {
            int kk = k;
            at(80, () -> server(sp -> {
                for (var n : sp.level().getEntitiesOfClass(com.lanterna.naves.NaveEntity.class, sp.getBoundingBox().inflate(250)))
                    LanternaMod.LOGGER.info("AUTOTEST encontro{} {} ia={} dist={} hp={} piloto={}", kk, n.getTipoNave(), n.ia(), (int) n.distanceTo(sp), n.hp(),
                            n.getControllingPassenger() != null ? n.getControllingPassenger().getType().toShortString() : null);
                LanternaMod.LOGGER.info("AUTOTEST jogador hp={} tiros={}", sp.getHealth(),
                        sp.level().getEntitiesOfClass(com.lanterna.tropa.TiroPlasma.class, sp.getBoundingBox().inflate(80)).size());
            }));
            at(2, () -> server(sp -> {
                var n = nearest(com.lanterna.naves.NaveEntity.class, sp, 250, x -> !x.ia().isEmpty());
                if (n != null) sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, n.position());
            }));
            at(4, () -> shot("e_" + kk));
        }
        at(20, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** Teste de verdade: põe a nave pelo item, Shift+clique entra, clica na porta para sair, monta e pilota virando. */
    private static void scenePilotar() {
        Minecraft mc = Minecraft.getInstance();
        java.util.function.Consumer<String> cmdServer = c -> server(sp -> sp.server.getCommands().performPrefixedCommand(
                sp.createCommandSourceStack().withSuppressedOutput().withPermission(4), c));
        Runnable info = () -> LanternaMod.LOGGER.info("AUTOTEST hit={} dim={} veiculo={} pos={}",
                mc.hitResult == null ? null : (mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult eh ? "entity:" + eh.getEntity().getClass().getSimpleName() + "#" + eh.getEntity().getId() : mc.hitResult.getType()),
                mc.level.dimension().location(), mc.player.getVehicle(), mc.player.position());
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> {
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            cmd("gamemode survival"); cmd("time set 6000"); cmd("weather clear"); cmd("gamerule doMobSpawning false");
            cmd("effect give @s resistance 99999 4 true");
            cmd("lantern reset"); cmd("clear @s");
            cmd("execute in minecraft:overworld run tp @s 900.5 -40 900.5");
        });
        waitFor(() -> mc.level.dimension().location().getPath().equals("overworld") && mc.level.hasChunkAt(900, 900) && mc.player.blockPosition().getY() < -30, 400);
        at(20, () -> {
            cmdServer.accept("fill 860 -61 860 960 -61 960 minecraft:smooth_stone");
            cmdServer.accept("fill 860 -60 860 960 -40 960 minecraft:air");
            cmdServer.accept("kill @e[type=!player]");
        });
        at(20, () -> { cmd("tp @s 900.5 -60 900.5 0 40"); cmd("give @s lanterna:nave_lanceira"); });
        at(30, () -> { mc.player.getInventory().selected = 0; info.run(); KeyMapping.click(mc.options.keyUse.getKey()); });
        at(20, () -> server(sp -> {
            var n = nearest(com.lanterna.naves.NaveEntity.class, sp, 30, x -> true);
            LanternaMod.LOGGER.info("AUTOTEST nave colocada={} yaw={}", n == null ? null : n.position(), n == null ? 0 : n.getYRot());
        }));
        // Afasta e olha para a nave
        at(5, () -> server(sp -> {
            var n = nearest(com.lanterna.naves.NaveEntity.class, sp, 30, x -> true);
            if (n != null) { sp.teleportTo(sp.serverLevel(), n.getX() + 3.2, n.getY(), n.getZ(), 90f, 20f); }
        }));
        at(20, () -> { info.run(); mc.options.keyShift.setDown(true); });
        at(10, () -> { info.run(); KeyMapping.click(mc.options.keyUse.getKey()); });
        at(5, () -> mc.options.keyShift.setDown(false));
        waitFor(() -> mc.level.dimension().location().getPath().equals("interior_naves"), 200);
        at(2, () -> { info.run(); var bp = mc.player.blockPosition().below();
            LanternaMod.LOGGER.info("AUTOTEST cliente chao={} chunk={}", mc.level.getBlockState(bp), mc.level.hasChunkAt(bp));
            server(sp -> LanternaMod.LOGGER.info("AUTOTEST servidor pos={} chao={}", sp.position(), sp.level().getBlockState(sp.blockPosition().below()))); });
        at(40, () -> { info.run(); shot("p1_interior"); var bp = mc.player.blockPosition().below();
            LanternaMod.LOGGER.info("AUTOTEST cliente chao={} chunk={}", mc.level.getBlockState(bp), mc.level.hasChunkAt(bp)); });
        at(60, () -> { info.run(); shot("p1b_interior"); });
        // Vira para a porta externa e clica nela
        at(5, () -> { mc.player.setYRot(mc.player.getYRot() + 180); mc.player.setXRot(10); });
        at(10, () -> { info.run(); KeyMapping.click(mc.options.keyUse.getKey()); });
        waitFor(() -> mc.level.dimension().location().getPath().equals("overworld") && mc.screen == null, 300);
        at(40, () -> { info.run(); shot("p2_saiu");
            for (var e : mc.level.entitiesForRendering()) if (e instanceof com.lanterna.naves.NaveEntity n)
                LanternaMod.LOGGER.info("AUTOTEST volta cliente nave #{} {} pos={}", n.getId(), n.getUUID(), n.position());
            server(sp -> { for (var n : sp.serverLevel().getEntitiesOfClass(com.lanterna.naves.NaveEntity.class, sp.getBoundingBox().inflate(300)))
                LanternaMod.LOGGER.info("AUTOTEST volta servidor nave #{} {} pos={}", n.getId(), n.getUUID(), n.position()); }); });
        // Monta e pilota
        at(5, () -> server(sp -> {
            var n = nearest(com.lanterna.naves.NaveEntity.class, sp, 30, x -> true);
            if (n != null) sp.teleportTo(sp.serverLevel(), n.getX() + 3.2, n.getY(), n.getZ(), 90f, 20f);
        }));
        at(15, () -> { info.run(); KeyMapping.click(mc.options.keyUse.getKey()); });
        at(20, () -> { info.run(); mc.options.keyJump.setDown(true); });
        at(30, () -> { mc.options.keyJump.setDown(false); mc.options.keyUp.setDown(true); });
        for (int k = 0; k < 6; k++) {
            int kk = k;
            at(15, () -> mc.player.setYRot(mc.player.getYRot() + 30));
            at(10, () -> {
                var v = mc.player.getVehicle();
                LanternaMod.LOGGER.info("AUTOTEST curva{} jogadorYaw={} naveYawCliente={} pos={}", kk, mc.player.getYRot(), v == null ? null : v.getYRot(), v == null ? null : v.position());
                server(sp -> { var sv = sp.getVehicle(); LanternaMod.LOGGER.info("AUTOTEST curva{} naveYawServidor={}", kk, sv == null ? null : sv.getYRot()); });
            });
        }
        at(5, () -> { mc.options.keyUp.setDown(false); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); });
        at(30, () -> shot("p3_pilotando_3a_pessoa"));
        at(5, () -> mc.player.setYRot(mc.player.getYRot() + 90));
        at(30, () -> shot("p4_virou_90"));
        at(5, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); server(sp -> {
            var v = sp.getVehicle(); sp.stopRiding();
            if (v != null) { v.setYRot(45); sp.teleportTo(sp.serverLevel(), v.getX(), v.getY() + 6, v.getZ() - 16, 0f, 15f); } }); });
        at(40, () -> shot("p5_de_fora_yaw45"));
        at(5, () -> {
            for (var e : mc.level.entitiesForRendering()) if (e instanceof com.lanterna.naves.NaveEntity n)
                LanternaMod.LOGGER.info("AUTOTEST cliente nave #{} {} pos={} removida={}", n.getId(), n.getUUID(), n.position(), n.isRemoved());
            server(sp -> { for (var n : sp.serverLevel().getEntitiesOfClass(com.lanterna.naves.NaveEntity.class, sp.getBoundingBox().inflate(300)))
                LanternaMod.LOGGER.info("AUTOTEST servidor nave #{} {} pos={}", n.getId(), n.getUUID(), n.position()); });
        });
        at(20, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** Quadro de contratos só na Tropa/nave própria, e a busca do mapa estelar. */
    private static void sceneQuadro() {
        Minecraft mc = Minecraft.getInstance();
        Runnable tela = () -> LanternaMod.LOGGER.info("AUTOTEST tela={} dim={}", mc.screen == null ? null : mc.screen.getClass().getSimpleName(), mc.level.dimension().location());
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { cmd("gamemode survival"); cmd("effect give @s resistance 99999 4 true"); cmd("lantern reset"); cmd("clear @s");
            cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5"); });
        at(40, () -> server(sp -> { com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> {});
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern choose lanterna:green"); }));
        waitFor(() -> com.lanterna.client.ClientRingData.hasRing, 400);
        at(20, () -> { com.lanterna.client.flight.Autopilot.clear(); cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5"); });
        // 1) Terra: não abre
        at(40, () -> server(sp -> com.lanterna.tropa.Contratos.abrirQuadro(sp)));
        at(10, tela);
        // 2) Planeta de outra Tropa (Korugar): não abre
        at(5, () -> cmd("execute in lanterna:korugar run tp @s 0 120 0"));
        waitFor(() -> mc.level.dimension().location().getPath().equals("korugar"), 400);
        at(40, () -> server(sp -> com.lanterna.tropa.Contratos.abrirQuadro(sp)));
        at(10, tela);
        // 3) Oa: abre
        at(5, () -> cmd("execute in lanterna:oa run tp @s 0 120 0"));
        waitFor(() -> mc.level.dimension().location().getPath().equals("oa"), 400);
        at(40, () -> server(sp -> com.lanterna.tropa.Contratos.abrirQuadro(sp)));
        at(10, tela);
        at(10, () -> shot("q1_oa"));
        at(5, () -> mc.setScreen(null));
        // 4) Painel da própria nave
        at(5, () -> cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5"));
        waitFor(() -> mc.level.dimension().location().getPath().equals("overworld") && mc.screen == null, 400);
        at(20, () -> server(sp -> {
            var n = com.lanterna.naves.NaveEntity.create(sp.level(), com.lanterna.naves.NaveTipo.NAVE_LANCEIRA, "green");
            n.moveTo(sp.getX() + 6, sp.getY(), sp.getZ(), 0, 0); n.setDono(sp.getUUID()); sp.level().addFreshEntity(n);
            com.lanterna.naves.NaveInterior.entrar(sp, n); }));
        waitFor(() -> mc.level.dimension().location().getPath().equals("interior_naves") && mc.screen == null, 400);
        at(40, () -> server(sp -> com.lanterna.tropa.Contratos.abrirQuadro(sp)));
        at(10, tela);
        at(5, () -> shot("q2_nave"));
        at(5, () -> mc.setScreen(null));
        // 5) Nave de outro dono
        at(5, () -> server(sp -> { var d = sp.server.getPlayerList(); com.lanterna.naves.NaveInterior.sair(sp); }));
        waitFor(() -> mc.level.dimension().location().getPath().equals("overworld") && mc.screen == null, 400);
        at(20, () -> server(sp -> {
            var n = com.lanterna.naves.NaveEntity.create(sp.level(), com.lanterna.naves.NaveTipo.NAVE_PATRULHA, "blue");
            n.moveTo(sp.getX() - 10, sp.getY(), sp.getZ(), 0, 0); n.setDono(java.util.UUID.randomUUID()); sp.level().addFreshEntity(n);
            com.lanterna.naves.NaveInterior.entrar(sp, n); }));
        waitFor(() -> mc.level.dimension().location().getPath().equals("interior_naves") && mc.screen == null, 400);
        at(40, () -> server(sp -> com.lanterna.tropa.Contratos.abrirQuadro(sp)));
        at(10, tela);
        // 6) Mapa estelar com busca
        at(5, () -> mc.setScreen(new com.lanterna.client.screen.StarMapScreen()));
        at(20, () -> shot("q3_mapa"));
        for (String q : new String[]{"gelado", "verde", "korug"}) {
            at(5, () -> { try { var f = com.lanterna.client.screen.StarMapScreen.class.getDeclaredField("search"); f.setAccessible(true);
                ((net.minecraft.client.gui.components.EditBox) f.get(mc.screen)).setValue(q); } catch (Exception e) { LanternaMod.LOGGER.error("x", e); } });
            at(20, () -> shot("q4_busca_" + q));
        }
        at(20, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** Blocos do interior funcionando, sem alçapão, e destroços sem parede invisível. */
    private static final java.util.Map<String, net.minecraft.core.BlockPos> BLOCOS = new java.util.concurrent.ConcurrentHashMap<>();
    private static void usar(String nome) {
        Minecraft mc = Minecraft.getInstance();
        var pos = BLOCOS.get(nome);
        if (pos == null) { LanternaMod.LOGGER.info("AUTOTEST bloco {} nao achado", nome); return; }
        mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, net.minecraft.world.phys.Vec3.atCenterOf(pos));
        mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false));
    }
    private static void sceneBlocos() {
        Minecraft mc = Minecraft.getInstance();
        Runnable tela = () -> LanternaMod.LOGGER.info("AUTOTEST tela={} veiculo={} carga={}", mc.screen == null ? null : mc.screen.getClass().getSimpleName(),
                mc.player.getVehicle() == null ? null : mc.player.getVehicle().getClass().getSimpleName(), com.lanterna.client.ClientRingData.charge);
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            cmd("gamemode survival"); cmd("effect give @s resistance 99999 4 true"); cmd("lantern reset"); cmd("clear @s");
            cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5"); });
        at(40, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern choose lanterna:green")));
        waitFor(() -> com.lanterna.client.ClientRingData.hasRing, 400);
        for (int k = 0; k < 8; k++) at(20, () -> { com.lanterna.client.flight.Autopilot.clear(); cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5"); });
        at(10, () -> server(sp -> { for (var n : sp.serverLevel().getEntitiesOfClass(com.lanterna.naves.NaveEntity.class, sp.getBoundingBox().inflate(200))) n.discard(); }));
        waitFor(() -> mc.level.dimension().location().getPath().equals("overworld"), 400);
        // ---- destroço: dá para entrar no meio ----
        at(30, () -> server(sp -> {
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "fill 870 -61 870 930 -61 930 minecraft:smooth_stone");
            var n = com.lanterna.naves.NaveEntity.create(sp.level(), com.lanterna.naves.NaveTipo.DESTROCOS_2, "");
            n.moveTo(900.5, -60, 912.5, 30, 0); sp.level().addFreshEntity(n);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); });
            sp.teleportTo(sp.serverLevel(), 900.5, -60, 896.5, 0f, 10f); }));
        at(20, () -> { mc.player.setXRot(10); mc.options.keyUp.setDown(true); });
        at(60, () -> { mc.options.keyUp.setDown(false); LanternaMod.LOGGER.info("AUTOTEST destroco jogador z={} (centro 912.5)", mc.player.getZ()); });
        at(10, () -> shot("b0_destroco"));
        // ---- interior ----
        at(5, () -> server(sp -> {
            var n = com.lanterna.naves.NaveEntity.create(sp.level(), com.lanterna.naves.NaveTipo.NAVE_LANCEIRA, "green");
            n.moveTo(880.5, -60, 880.5, 0, 0); n.setDono(sp.getUUID()); sp.level().addFreshEntity(n);
            com.lanterna.naves.NaveInterior.entrar(sp, n); }));
        waitFor(() -> mc.level.dimension().location().getPath().equals("interior_naves") && mc.screen == null, 400);
        at(40, () -> server(sp -> {
            BLOCOS.clear(); int esc = 0;
            for (var p : net.minecraft.core.BlockPos.betweenClosed(sp.blockPosition().offset(-12, -3, -12), sp.blockPosition().offset(12, 6, 12))) {
                var b = sp.level().getBlockState(p).getBlock();
                String id = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(b).getPath();
                if (id.equals("nave_escotilha")) esc++;
                if (id.startsWith("nave_") && !BLOCOS.containsKey(id)) BLOCOS.put(id, p.immutable());
            }
            LanternaMod.LOGGER.info("AUTOTEST escotilhas={} blocos={}", esc, BLOCOS.keySet());
        }));
        at(5, () -> shot("b1_sala"));
        at(5, () -> { cmd("lantern charge 10"); });
        at(20, () -> { tela.run(); usar("nave_recarga"); });
        at(20, tela);
        at(5, () -> usar("nave_recarga"));
        at(10, () -> usar("nave_cadeira"));
        at(20, () -> { tela.run(); shot("b2_sentado"); });
        at(5, () -> { mc.options.keyShift.setDown(true); });
        at(10, () -> { mc.options.keyShift.setDown(false); tela.run(); });
        at(10, () -> usar("nave_armario"));
        at(20, () -> { tela.run(); shot("b3_armario"); });
        at(5, () -> mc.player.closeContainer());
        at(10, () -> usar("nave_luz"));
        at(20, () -> LanternaMod.LOGGER.info("AUTOTEST luz={}", mc.level.getBlockState(BLOCOS.get("nave_luz"))));
        at(5, () -> usar("nave_holomapa"));
        at(20, () -> { tela.run(); shot("b4_holomapa"); });
        at(5, () -> mc.setScreen(null));
        at(5, () -> server(sp -> sp.server.overworld().setDayTime(18000)));
        at(10, () -> usar("nave_beliche"));
        at(20, () -> server(sp -> LanternaMod.LOGGER.info("AUTOTEST tempo={} renasce={} {}", sp.server.overworld().getDayTime() % 24000, sp.getRespawnDimension().location(), sp.getRespawnPosition())));
        at(5, () -> usar("nave_console"));
        at(20, tela);
        at(20, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** Voo do anel (normal e hiperpropulsão, rastro) e da nave (curva com inclinação). */
    private static void sceneVoo() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            cmd("gamemode survival"); cmd("effect give @s resistance 99999 4 true"); cmd("lantern reset"); cmd("clear @s"); cmd("time set 6000");
            cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5"); });
        at(40, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern choose lanterna:green")));
        waitFor(() -> com.lanterna.client.ClientRingData.hasRing, 400);
        for (int k = 0; k < 8; k++) at(20, () -> { com.lanterna.client.flight.Autopilot.clear(); cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5 0 0"); });
        at(10, () -> server(sp -> { for (var n : sp.serverLevel().getEntitiesOfClass(com.lanterna.naves.NaveEntity.class, sp.getBoundingBox().inflate(300))) n.discard(); }));
        // ---- Nave: curva para a direita e subida ----
        at(10, () -> server(sp -> {
            var n = com.lanterna.naves.NaveEntity.create(sp.level(), com.lanterna.naves.NaveTipo.NAVE_LANCEIRA, "green");
            n.moveTo(900.5, -55, 905.5, 0, 0); n.setDono(sp.getUUID()); sp.level().addFreshEntity(n);
            sp.startRiding(n, true); }));
        at(20, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); mc.player.setXRot(0); mc.options.keyUp.setDown(true); });
        at(40, () -> {});
        for (int k = 0; k < 12; k++) at(2, () -> mc.player.setYRot(mc.player.getYRot() + 6));
        at(1, () -> { var v = mc.player.getVehicle(); if (v instanceof com.lanterna.naves.NaveEntity n)
            LanternaMod.LOGGER.info("AUTOTEST nave curva roll={} pitch={} yaw={}", n.visRoll(1), n.visPitch(1), n.getYRot()); shot("v1_nave_curva_direita"); });
        at(30, () -> mc.options.keyJump.setDown(true));
        at(14, () -> { var v = mc.player.getVehicle(); if (v instanceof com.lanterna.naves.NaveEntity n)
            LanternaMod.LOGGER.info("AUTOTEST nave subindo roll={} pitch={}", n.visRoll(1), n.visPitch(1)); shot("v2_nave_subindo"); });
        at(5, () -> { mc.options.keyJump.setDown(false); mc.options.keyUp.setDown(false); });
        at(20, () -> server(sp -> { var v = sp.getVehicle(); sp.stopRiding(); if (v != null) v.discard(); }));
        // ---- Anel: voo normal com curva ----
        at(20, () -> server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); })));
        at(10, () -> { mc.player.setXRot(-5); mc.options.keyUp.setDown(true); mc.options.keySprint.setDown(true); });
        at(50, () -> {});
        for (int k = 0; k < 10; k++) at(2, () -> mc.player.setYRot(mc.player.getYRot() - 5));
        at(1, () -> shot("v3_anel_curva"));
        at(10, () -> { mc.options.keyUp.setDown(false); mc.options.keySprint.setDown(false); });
        // ---- Espaço: hiperpropulsão e rastro ----
        at(20, () -> cmd("execute in lanterna:space run tp @s 300 -200 300 0 0"));
        waitFor(() -> mc.level.dimension().location().getPath().equals("space") && mc.screen == null, 600);
        at(40, () -> { com.lanterna.client.flight.Autopilot.clear(); server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); })); });
        at(10, () -> { mc.player.setXRot(0); mc.player.setYRot(90); mc.options.keyUp.setDown(true); mc.options.keySprint.setDown(true); });
        at(40, () -> shot("v4_espaco_rapido"));
        at(120, () -> { LanternaMod.LOGGER.info("AUTOTEST hiper vel={}", mc.player.getDeltaMovement().length()); shot("v5_hiper_tras"); });
        at(2, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        at(3, () -> shot("v6_hiper_frente"));
        at(10, () -> { mc.player.setYRot(mc.player.getYRot() + 40); });
        at(10, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); });
        at(6, () -> shot("v7_hiper_curva"));
        at(5, () -> { mc.options.keyUp.setDown(false); mc.options.keySprint.setDown(false); });
        at(20, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** Contrato de piratas: reforços quando faltam alvos, completar, e desistir destruindo o local. */
    private static final String[] CT = new String[2];
    private static void sceneContrato() {
        Minecraft mc = Minecraft.getInstance();
        java.util.function.Consumer<net.minecraft.server.level.ServerPlayer> estado = sp -> {
            var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            String id = CT[0];
            var m = com.lanterna.tropa.Contratos.mission(id);
            int vivos = sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(200),
                    e -> e.getPersistentData().getString("lanterna_ct").startsWith(id + ":")).size();
            StringBuilder sb = new StringBuilder();
            int tot = 0;
            for (var e : sp.serverLevel().getAllEntities()) if (e != null && e.getPersistentData().getString("lanterna_ct").startsWith(id + ":")) {
                tot++; if (sb.length() < 300) sb.append(e.getType().toShortString()).append('@').append(e.blockPosition().toShortString()).append(e.isAlive() ? "" : "(morto)").append(' ');
            }
            LanternaMod.LOGGER.info("AUTOTEST contrato {} ativo={} feito={} progresso={}/{} perto={} total={} jogador={} {}", id, d.isActive(id), d.isDone(id),
                    d.isActive(id) ? d.progress(id, 0) : -1, m.objectives().get(0).count(), vivos, tot, sp.blockPosition().toShortString(), sb);
        };
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            cmd("gamemode creative"); cmd("lantern reset"); cmd("clear @s"); cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5"); });
        at(40, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern choose lanterna:green")));
        waitFor(() -> com.lanterna.client.ClientRingData.hasRing, 400);
        for (int k = 0; k < 6; k++) at(20, () -> { com.lanterna.client.flight.Autopilot.clear(); cmd("execute in lanterna:oa run tp @s 0 120 0"); });
        waitFor(() -> mc.level.dimension().location().getPath().equals("oa") && mc.screen == null, 600);
        at(20, () -> server(sp -> {
            long hoje = com.lanterna.tropa.Contratos.dia(sp);
            outer:
            for (long dd = hoje + 50 + (System.currentTimeMillis() / 1000) % 500; dd < hoje + 1000; dd++) for (String id : com.lanterna.tropa.Contratos.ofertas("oa", dd)) {
                var m = com.lanterna.tropa.Contratos.mission(id);
                if (m != null && m.objectives().get(0).target().equals("papel:pirata")) {
                    sp.server.overworld().setDayTime(dd * 24000 + 6000);
                    CT[0] = id; break outer;
                }
            }
            for (String id : com.lanterna.tropa.Contratos.ofertas("oa", com.lanterna.tropa.Contratos.dia(sp))) if (!id.equals(CT[0])) { CT[1] = id; break; }
            com.lanterna.tropa.Contratos.aceitar(sp, CT[0]);
            var pos = com.lanterna.tropa.Contratos.mission(CT[0]).objectives().get(0).pos();
            LanternaMod.LOGGER.info("AUTOTEST aceitou {} em {}", CT[0], pos);
            sp.teleportTo(sp.serverLevel(), pos.getX() + 20, 120, pos.getZ(), 90f, 30f);
        }));
        at(10, () -> mc.setScreen(null));
        for (int k = 0; k < 6; k++) at(20, () -> server(estado));
        // some com 3 piratas (como se tivessem caído num buraco): sem crédito
        at(5, () -> server(sp -> { int n = 0;
            for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(200),
                    e -> e.getPersistentData().getString("lanterna_ct").startsWith(CT[0] + ":"))) if (n++ < 3) e.discard(); }));
        at(5, () -> server(estado));
        for (int k = 0; k < 8; k++) at(100, () -> server(estado));   // depois dos reforços
        at(5, () -> shot("c1_reforcos"));
        // mata todos os marcados como o jogador
        at(5, () -> server(sp -> {
            for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(200),
                    e -> e.getPersistentData().getString("lanterna_ct").startsWith(CT[0] + ":"))) e.hurt(sp.damageSources().playerAttack(sp), 1000);
        }));
        at(20, () -> server(estado));
        // ---- desistir de outro contrato ----
        at(10, () -> server(sp -> {
            com.lanterna.tropa.Contratos.aceitar(sp, CT[1]);
            LanternaMod.LOGGER.info("AUTOTEST aceitou2 {} ofertas={}", CT[1], com.lanterna.tropa.Contratos.ofertas(sp, "oa", com.lanterna.tropa.Contratos.dia(sp)));
            var pos = com.lanterna.tropa.Contratos.mission(CT[1]).objectives().get(0).pos();
            if (pos != null) sp.teleportTo(sp.serverLevel(), pos.getX() + 20, 120, pos.getZ(), 90f, 30f);
        }));
        at(120, () -> server(sp -> LanternaMod.LOGGER.info("AUTOTEST antes de desistir marcados={}", sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, sp.getBoundingBox().inflate(200),
                e -> e.getPersistentData().getString("lanterna_ct").startsWith(CT[1] + ":")).size())));
        at(5, () -> server(sp -> com.lanterna.tropa.Contratos.desistir(sp, CT[1])));
        at(10, () -> server(sp -> LanternaMod.LOGGER.info("AUTOTEST depois de desistir marcados={} ofertas={}", sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, sp.getBoundingBox().inflate(200),
                e -> e.getPersistentData().getString("lanterna_ct").startsWith(CT[1] + ":")).size(), com.lanterna.tropa.Contratos.ofertas(sp, "oa", com.lanterna.tropa.Contratos.dia(sp)))));
        at(10, () -> shot("c2_quadro_novo"));
        at(20, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** 0.14: laser contínuo, trava de mira, piloto automático da nave, portas do cargueiro, missões novas. */
    private static void sceneNovidades() {
        Minecraft mc = Minecraft.getInstance();
        java.util.function.Consumer<String> cs = c -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), c));
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            cmd("gamemode survival"); cmd("effect give @s resistance 99999 4 true"); cmd("lantern reset"); cmd("clear @s"); cmd("time set 6000");
            cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5"); });
        at(40, () -> cs.accept("lantern choose lanterna:green"));
        waitFor(() -> com.lanterna.client.ClientRingData.hasRing, 400);
        for (int k = 0; k < 8; k++) at(20, () -> { com.lanterna.client.flight.Autopilot.clear(); cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5 0 0"); });
        at(10, () -> server(sp -> { for (var n : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, sp.getBoundingBox().inflate(300), e -> !(e instanceof net.minecraft.world.entity.player.Player))) n.discard(); }));
        at(5, () -> cs.accept("fill 870 -61 870 930 -61 930 minecraft:smooth_stone"));
        if (SCENE.equals("auto")) { sceneNovidadesAuto(); return; }
        // ---- Trava de mira ----
        at(20, () -> server(sp -> {
            var e = com.lanterna.especies.LanternaEntity.pirata(sp.serverLevel(), false);
            e.moveTo(906.5, -60, 912.5, 0, 0); e.setNoAi(true); sp.serverLevel().addFreshEntity(e); }));
        at(20, () -> { mc.player.setYRot(-20); mc.player.setXRot(0); KeyMapping.click(KeyBindings.TRAVAR_MIRA.getKey()); });
        at(5, () -> { LanternaMod.LOGGER.info("AUTOTEST mira alvo={}", com.lanterna.client.combat.MiraTravada.alvo()); mc.player.setYRot(mc.player.getYRot() + 70); });
        at(30, () -> { var a = com.lanterna.client.combat.MiraTravada.alvo();
            double want = a == null ? 0 : Math.toDegrees(Math.atan2(-(a.getX() - mc.player.getX()), a.getZ() - mc.player.getZ()));
            LanternaMod.LOGGER.info("AUTOTEST mira yaw={} esperado~{}", net.minecraft.util.Mth.wrapDegrees(mc.player.getYRot()), want); shot("n1_mira"); });
        // ---- Laser contínuo (segurando X com repetição de tecla) ----
        at(5, () -> { cs.accept("lantern affinity 24000"); });
        at(20, () -> { KeyBindings.CONSTRUCT_USE.setDown(true); KeyMapping.click(KeyBindings.CONSTRUCT_USE.getKey()); });
        for (int k = 0; k < 12; k++) {
            int kk = k;
            at(5, () -> { KeyMapping.click(KeyBindings.CONSTRUCT_USE.getKey()); // repetição do teclado
                if (kk % 3 == 0) server(sp -> { var l = sp.serverLevel().getEntitiesOfClass(com.lanterna.construct.ConstructEntity.class, sp.getBoundingBox().inflate(10));
                    LanternaMod.LOGGER.info("AUTOTEST laser t={} feixes={} idade={}", kk, l.size(), l.isEmpty() ? -1 : l.get(0).age()); }); });
        }
        at(1, () -> shot("n2_laser"));
        at(2, () -> { KeyBindings.CONSTRUCT_USE.setDown(false); KeyMapping.click(KeyBindings.TRAVAR_MIRA.getKey()); });
        // ---- Missões por posto ----
        at(10, () -> server(sp -> { com.lanterna.tropa.Nivel.addXp(sp, com.lanterna.tropa.Nivel.total(21), null);
            var of = com.lanterna.tropa.Contratos.ofertas(sp, "oa", com.lanterna.tropa.Contratos.dia(sp));
            LanternaMod.LOGGER.info("AUTOTEST ofertas nivel={} {}", com.lanterna.tropa.Nivel.nivel(sp), of);
            for (String id : of) { var m = com.lanterna.tropa.Contratos.mission(id);
                LanternaMod.LOGGER.info("AUTOTEST oferta {} -> {} objetivos={}", id, com.lanterna.tropa.Contratos.titulo(id).getString(), m == null ? null : m.objectives().size()); }
            com.lanterna.tropa.Contratos.aceitar(sp, of.get(4)); }));
        // ---- Cargueiro: todas as portas da borda saem ----
        at(20, () -> server(sp -> {
            var n = com.lanterna.naves.NaveEntity.create(sp.level(), com.lanterna.naves.NaveTipo.NAVE_CARGUEIRO, "1");
            n.moveTo(890.5, -60, 890.5, 0, 0); n.setDono(sp.getUUID()); sp.level().addFreshEntity(n);
            com.lanterna.naves.NaveInterior.entrar(sp, n); }));
        waitFor(() -> mc.level.dimension().location().getPath().equals("interior_naves") && mc.screen == null, 400);
        at(30, () -> server(sp -> {
            BLOCOS.clear();
            int i = 0;
            for (var p : net.minecraft.core.BlockPos.betweenClosed(sp.blockPosition().offset(-24, -3, -24), sp.blockPosition().offset(24, 6, 24))) {
                var st = sp.level().getBlockState(p);
                if (st.is(com.lanterna.naves.bloco.NaveBlocks.NAVE_PORTA.get()) && st.getValue(net.minecraft.world.level.block.DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER)
                    { BLOCOS.put("porta" + (i++), p.immutable()); LanternaMod.LOGGER.info("AUTOTEST porta {} hinge={}", p, st.getValue(net.minecraft.world.level.block.DoorBlock.HINGE)); }
            }
        }));
        at(5, () -> shot("n3_cargueiro"));
        for (int k = 0; k < 7; k++) {
            String nome = "porta" + k;
            at(10, () -> { if (BLOCOS.containsKey(nome)) { server(sp -> { var p = BLOCOS.get(nome); sp.teleportTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5); }); } });
            at(10, () -> { if (BLOCOS.containsKey(nome)) usar(nome); });
            at(30, () -> { LanternaMod.LOGGER.info("AUTOTEST {} -> dim={}", nome, mc.level.dimension().location());
                if (!mc.level.dimension().location().getPath().equals("interior_naves")) server(sp -> {
                    var n = sp.serverLevel().getEntitiesOfClass(com.lanterna.naves.NaveEntity.class, sp.getBoundingBox().inflate(40)).stream().findFirst().orElse(null);
                    if (n != null) com.lanterna.naves.NaveInterior.entrar(sp, n); }); });
            at(30, () -> {});
        }
        // ---- Piloto automático: da Terra até Oa ----
        at(20, () -> server(sp -> { if (!sp.level().dimension().equals(com.lanterna.naves.NaveInterior.DIM)) {
            var n = sp.serverLevel().getEntitiesOfClass(com.lanterna.naves.NaveEntity.class, sp.getBoundingBox().inflate(40)).stream().findFirst().orElse(null);
            if (n != null) com.lanterna.naves.NaveInterior.entrar(sp, n); } }));
        waitFor(() -> mc.level.dimension().location().getPath().equals("interior_naves") && mc.screen == null, 400);
        at(20, () -> server(sp -> com.lanterna.naves.NaveInterior.iniciarViagem(sp, "oa")));
        for (int k = 0; k < 12; k++) at(40, () -> server(sp -> LanternaMod.LOGGER.info("AUTOTEST viagem emViagem={} volta={}", com.lanterna.naves.NaveInterior.emViagem(sp),
                sp.getPersistentData().getCompound("lanterna_interior_volta").getString("Dim"))));
        waitFor(() -> false, 1);
        at(20, () -> server(com.lanterna.naves.NaveInterior::sair));
        waitFor(() -> !mc.level.dimension().location().getPath().equals("interior_naves") && mc.screen == null, 600);
        at(40, () -> { LanternaMod.LOGGER.info("AUTOTEST saiu em {} pos={}", mc.level.dimension().location(), mc.player.position());
            server(sp -> LanternaMod.LOGGER.info("AUTOTEST nave perto={}", sp.serverLevel().getEntitiesOfClass(com.lanterna.naves.NaveEntity.class, sp.getBoundingBox().inflate(30)).size()));
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); });
        at(20, () -> shot("n4_chegou"));
        at(20, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    private static void sceneNovidadesAuto() {
        Minecraft mc = Minecraft.getInstance();
        at(20, () -> server(sp -> {
            var n = com.lanterna.naves.NaveEntity.create(sp.level(), com.lanterna.naves.NaveTipo.NAVE_CARGUEIRO, "1");
            n.moveTo(890.5, -60, 890.5, 0, 0); n.setDono(sp.getUUID()); sp.level().addFreshEntity(n);
            com.lanterna.naves.NaveInterior.entrar(sp, n); }));
        waitFor(() -> mc.level.dimension().location().getPath().equals("interior_naves") && mc.screen == null, 400);
        at(30, () -> mc.setScreen(new com.lanterna.client.screen.StarMapScreen()));
        at(20, () -> { try { var f = com.lanterna.client.screen.StarMapScreen.class.getDeclaredField("selected"); f.setAccessible(true); f.set(mc.screen, System.getProperty("lanterna.lugar", "oa"));
            var g = com.lanterna.client.screen.StarMapScreen.class.getDeclaredMethod("go"); g.setAccessible(true); shot("n5_holomapa"); g.invoke(mc.screen); } catch (Exception e) { LanternaMod.LOGGER.error("x", e); } });
        at(100, () -> server(com.lanterna.naves.NaveInterior::sair));   // no meio da viagem: a porta não pode abrir
        at(20, () -> LanternaMod.LOGGER.info("AUTOTEST tentou sair no meio: mundo={}", mc.level.dimension().location()));
        for (int k = 0; k < 14; k++) at(40, () -> server(sp -> LanternaMod.LOGGER.info("AUTOTEST viagem emViagem={} volta={}", com.lanterna.naves.NaveInterior.emViagem(sp),
                sp.getPersistentData().getCompound("lanterna_interior_volta").getString("Dim"))));
        at(20, () -> server(com.lanterna.naves.NaveInterior::sair));
        waitFor(() -> !mc.level.dimension().location().getPath().equals("interior_naves") && mc.screen == null, 600);
        at(60, () -> { LanternaMod.LOGGER.info("AUTOTEST saiu em {} pos={}", mc.level.dimension().location(), mc.player.position());
            server(sp -> LanternaMod.LOGGER.info("AUTOTEST nave perto={}", sp.serverLevel().getEntitiesOfClass(com.lanterna.naves.NaveEntity.class, sp.getBoundingBox().inflate(30)).size()));
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); });
        at(20, () -> shot("n4_chegou"));
        // volta para a nave e sai de novo (era aqui que o jogador ia parar no planeta de antes)
        at(20, () -> server(sp -> { var n = sp.serverLevel().getEntitiesOfClass(com.lanterna.naves.NaveEntity.class, sp.getBoundingBox().inflate(40)).stream().findFirst().orElse(null);
            LanternaMod.LOGGER.info("AUTOTEST reentrar nave={}", n); if (n != null) com.lanterna.naves.NaveInterior.entrar(sp, n); }));
        at(80, () -> server(com.lanterna.naves.NaveInterior::sair));
        at(80, () -> LanternaMod.LOGGER.info("AUTOTEST saiu de novo em {} pos={}", mc.level.dimension().location(), mc.player.position()));
        for (int k = 0; k < 4; k++) at(60, () -> server(sp -> LanternaMod.LOGGER.info("AUTOTEST depois mundo={} pos={} naves perto={}", sp.level().dimension().location(), sp.blockPosition(),
                sp.serverLevel().getEntitiesOfClass(com.lanterna.naves.NaveEntity.class, sp.getBoundingBox().inflate(60)).size())));
        at(20, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** As cidades das Tropas, vistas do alto. */
    private static void sceneCidades() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = false;
            cmd("gamemode spectator"); cmd("time set 6000"); });
        for (String pl : new String[]{"oa", "korugar", "ysmault", "odym", "okaara", "nok", "zamaron", "ryut"}) {
            at(10, () -> server(sp -> com.lanterna.lore.LoreWorldData.get(sp.server).resetSite(pl + ":cidade")));
            at(10, () -> cmd("gamemode survival"));
            at(10, () -> cmd("execute in lanterna:" + pl + " run tp @s 0 200 -150"));
            waitFor(() -> mc.level.dimension().location().getPath().equals(pl) && mc.screen == null, 600);
            at(60, () -> {});
            at(40, () -> cmd("gamemode spectator"));
            at(5, () -> server(sp -> { int y = sp.serverLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, -150);
                sp.teleportTo(sp.serverLevel(), 0.5, y + 34, -150 + 52, 180f, 32f); }));
            at(80, () -> shot("cid_" + pl));
            at(5, () -> server(sp -> { int y = sp.serverLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, -150);
                sp.teleportTo(sp.serverLevel(), 0.5, y + 6, -150 + 20, 180f, -8f); }));
            at(40, () -> shot("cid_" + pl + "_bateria"));
        }
        at(20, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** Protótipos (pilotos) dos prédios da cidade da Tropa, para as fotos de conceito. */
    private static void scenePiloto() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = false;
            cmd("gamemode spectator"); cmd("time set 6000"); cmd("weather clear"); cmd("gamerule doDaylightCycle false");
            cmd("execute in minecraft:overworld run tp @s 1100 -40 1000"); });
        waitFor(() -> mc.level.dimension().location().getPath().equals("overworld") && mc.screen == null, 400);
        at(60, () -> server(sp -> { for (int cx = 975 >> 4; cx <= 1215 >> 4; cx++) for (int cz = 975 >> 4; cz <= 1030 >> 4; cz++) sp.serverLevel().getChunk(cx, cz);
            for (var e : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new net.minecraft.world.phys.AABB(960, -70, 960, 1240, 0, 1050), e -> !(e instanceof net.minecraft.world.entity.player.Player))) e.discard();
            PilotoCidade.construir(sp.serverLevel()); }));
        Object[][] fotos = {
                {"p_mercado_rua", 1016.5, -55.0, 1000.5, 90f, 14f},
                {"p_mercado_loja", 1000.5, -58.3, 1006.8, 0f, 12f},
                {"p_qg_briefing", 1060.5, -55.0, 1005.5, 180f, 22f},
                {"p_hangar", 1120.5, -52.0, 1024.5, 180f, 14f},
                {"p_casa", 1180.5, -56.5, 1009.5, 180f, 16f},
                {"p_mercado_alto", 1016.5, -46.0, 986.5, 48f, 32f}};
        for (Object[] f : fotos) {
            at(10, () -> server(sp -> sp.teleportTo(sp.serverLevel(), (double) f[1], (double) f[2], (double) f[3], (float) f[4], (float) f[5])));
            at(50, () -> shot((String) f[0]));
        }
        at(20, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** Cidade completa (0.15): construção e fotos por dentro e por fora. */
    private static void sceneCidade2() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = false;
            cmd("gamemode creative"); cmd("time set 6000"); cmd("gamerule doDaylightCycle false"); cmd("weather clear"); });
        for (String pl : new String[]{"oa", "korugar"}) {
            at(10, () -> server(sp -> { var w = com.lanterna.lore.LoreWorldData.get(sp.server); w.resetSite(pl + ":cidade2"); w.resetSite(pl + ":palacio");
                w.markSite(pl + ":palacio"); }));
            at(10, () -> cmd("execute in lanterna:" + pl + " run tp @s 0 200 -150"));
            waitFor(() -> mc.level.dimension().location().getPath().equals(pl) && mc.screen == null, 600);
            at(60, () -> {});
            waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 2400);
            at(40, () -> cmd("gamemode spectator"));
            int[] y = new int[1];
            at(5, () -> server(sp -> { y[0] = sp.serverLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 30, -150); }));
            Object[][] fotos = {
                    {"alto", 0.5, 70.0, -150 + 95.0, 180f, 35f},
                    {"praca", 0.5, 8.0, -150 + 22.0, 180f, 12f},
                    {"qg_terreo", 0.5, 2.5, -150 - 30.5, 180f, 8f},
                    {"qg_briefing", 0.5, 9.5, -150 - 31.0, 180f, 22f},
                    {"qg_comandante", 6.5, 15.0, -150 - 32.0, 150f, 18f},
                    {"mercado", 58.5, 6.0, -150 + 0.5, 90f, 14f},
                    {"loja", 27.5, 1.5, -150 + 10.0, 0f, 10f},
                    {"hangar", 0.5, 8.0, -150 + 66.0, 180f, 10f},
                    {"arquivo", 36.5, 3.5, -150 - 30.5, 180f, 12f},
                    {"celas", -36.5, 2.5, -150 - 30.5, 180f, 10f},
                    {"enfermaria", 36.5, 2.5, -150 + 30.5, 0f, 10f},
                    {"academia", -38.5, 12.0, -150 + 36.0, 180f, 30f},
                    {"casa", -34.5, 2.0, -150 + 41.0, 180f, 15f}};
            for (Object[] f : fotos) {
                at(5, () -> server(sp -> sp.teleportTo(sp.serverLevel(), (double) f[1], (double) f[2] + y[0], (double) f[3], (float) f[4], (float) f[5])));
                at(40, () -> shot("c2_" + pl + "_" + f[0]));
            }
            at(5, () -> cmd("gamemode creative"));
        }
        at(20, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** Palácio dos Guardiões: barreira, Conselho, provação, técnica e loja da cidade. */
    private static Entity achar(String funcao, net.minecraft.server.level.ServerPlayer sp) {
        for (Entity e : sp.serverLevel().getAllEntities()) {
            if (e instanceof com.lanterna.especies.LanternaEntity l && l.funcao().equals(funcao)) return e;
            if (e instanceof com.lanterna.lore.entity.RaceEntity r && r.role().equals(funcao)) return e;
        }
        return null;
    }
    private static void clicarNpc(String funcao) {
        Minecraft mc = Minecraft.getInstance();
        server(sp -> {
            Entity e = achar(funcao, sp);
            if (e == null) { LanternaMod.LOGGER.info("AUTOTEST npc {} nao achado", funcao); return; }
            sp.teleportTo(sp.serverLevel(), e.getX() + 1.5, e.getY(), e.getZ() + 1.5, 135f, 10f);
            int id = e.getId();
            mc.execute(() -> mc.tell(() -> {}));
            sp.server.execute(() -> {});
            LanternaMod.LOGGER.info("AUTOTEST npc {} em {}", funcao, e.blockPosition());
            CLICAR.set(id);
        });
    }
    private static final java.util.concurrent.atomic.AtomicInteger CLICAR = new java.util.concurrent.atomic.AtomicInteger(-1);
    private static final java.util.concurrent.atomic.AtomicBoolean TEM_VARO = new java.util.concurrent.atomic.AtomicBoolean();
    private static void sceneTrono() {
        Minecraft mc = Minecraft.getInstance();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ServerTickEvent ev) -> {
            if (ev.phase == net.minecraftforge.event.TickEvent.Phase.END && ev.getServer().getTickCount() % 40 == 0 && !TEM_VARO.get()) {
                var lvl = ev.getServer().getLevel(com.lanterna.space.SpaceBodies.byId("oa").dimension());
                if (lvl != null) for (Entity e : lvl.getAllEntities()) if (e instanceof com.lanterna.lore.entity.RaceEntity r && r.role().equals("conselho_varo")) { TEM_VARO.set(true); break; }
            }
        });
        Runnable clicar = () -> { int id = CLICAR.getAndSet(-1); var e = id >= 0 ? mc.level.getEntity(id) : null;
            if (e != null) mc.gameMode.interact(mc.player, e, net.minecraft.world.InteractionHand.MAIN_HAND);
            LanternaMod.LOGGER.info("AUTOTEST clicou {} tela={}", e, mc.screen == null ? null : mc.screen.getClass().getSimpleName()); };
        Runnable estado = () -> server(sp -> { var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            LanternaMod.LOGGER.info("AUTOTEST estado nivel={} ativas={} feitas={} tecnicas={} slots={},{} pos={} dim={}", com.lanterna.tropa.Nivel.nivel(d.xp()),
                d.active().keySet(), d.completed().stream().filter(x -> x.startsWith("pal_") || x.startsWith("prov_") || x.startsWith("cid_")).toList(),
                d.tecnicas(), d.slotTecnica(0), d.slotTecnica(1), sp.blockPosition(), sp.level().dimension().location()); });
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            cmd("gamemode survival"); cmd("effect give @s resistance 99999 4 true"); cmd("time set 6000"); cmd("lantern reset"); cmd("clear @s");
            cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5"); });
        at(40, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern choose lanterna:green")));
        waitFor(() -> com.lanterna.client.ClientRingData.hasRing, 400);
        for (int k = 0; k < 6; k++) at(20, () -> { com.lanterna.client.flight.Autopilot.clear(); cmd("execute in lanterna:oa run tp @s 0 200 -150"); });
        waitFor(() -> mc.level.dimension().location().getPath().equals("oa") && mc.screen == null, 600);
        at(60, () -> {});
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 2400);
        // ---- loja e painel na cidade ----
        at(40, () -> server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); })));
        at(5, () -> clicarNpc("intendente"));
        at(30, clicar);
        at(20, () -> shot("t1_loja"));
        at(5, () -> mc.setScreen(null));
        at(5, () -> clicarNpc("comandante"));
        at(30, clicar);
        at(20, () -> shot("t2_painel_comandante"));
        at(5, () -> { com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.tropa.ContratoPacket("cid_oa_comandante_1", true)); mc.setScreen(null); });
        at(20, estado);
        // ---- barreira (nível baixo) ----
        at(10, () -> server(sp -> { var w = com.lanterna.lore.LoreWorldData.get(sp.server); w.resetSite("oa:palacio"); }));
        at(10, () -> cmd("tp @s 0 200 -360"));
        at(80, () -> {});
        waitFor(() -> TEM_VARO.get(), 3000);
        at(60, () -> cmd("tp @s 0.5 171 -440"));
        at(60, estado);
        // ---- chamado ----
        at(5, () -> server(sp -> { var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            com.lanterna.tropa.Nivel.addXp(sp, com.lanterna.tropa.Nivel.total(36), null);
            for (String b : new String[]{"vorgath", "mammok", "thessara", "morrow", "penitente"}) d.addBossKill(b); }));
        at(260, estado);
        at(5, () -> cmd("tp @s 0.5 171 -436"));
        at(60, () -> shot("t3_portao"));
        at(5, () -> clicarNpc("conselho_varo"));
        at(30, clicar);
        at(20, () -> { mc.setScreen(null); shot("t4_salao"); });
        at(5, () -> clicarNpc("conselho_selun"));
        at(30, clicar);
        at(5, () -> { mc.setScreen(null); clicarNpc("capitao_comando"); });
        at(30, clicar);
        at(10, () -> mc.setScreen(null));
        at(10, estado);
        // ---- provação da Onda ----
        at(5, () -> clicarNpc("capitao_onda"));
        at(30, clicar);
        at(20, () -> shot("t5_capitao"));
        at(5, () -> { com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.tropa.ContratoPacket("prov_onda", true)); mc.setScreen(null); });
        at(20, () -> server(sp -> sp.teleportTo(sp.serverLevel(), com.lanterna.cidade.Palacio.CAMPO.getX() + 10.5, com.lanterna.cidade.Palacio.Y, com.lanterna.cidade.Palacio.CAMPO.getZ() + 0.5, 90f, 10f)));
        at(80, () -> server(sp -> LanternaMod.LOGGER.info("AUTOTEST piratas no campo={}", sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(40), e -> e.isPirata()).size())));
        at(5, () -> shot("t6_campo"));
        at(5, () -> server(sp -> { for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(40), e -> e.isPirata()))
            e.hurt(sp.damageSources().playerAttack(sp), 1000); }));
        at(40, estado);
        // ---- usar técnica ----
        at(5, () -> server(sp -> { var e = com.lanterna.especies.LanternaEntity.pirata(sp.serverLevel(), false); e.moveTo(sp.getX() + 3, sp.getY(), sp.getZ(), 0, 0); sp.serverLevel().addFreshEntity(e);
            var e2 = com.lanterna.especies.LanternaEntity.pirata(sp.serverLevel(), false); e2.moveTo(sp.getX() - 3, sp.getY(), sp.getZ() + 2, 0, 0); sp.serverLevel().addFreshEntity(e2); }));
        at(20, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); KeyMapping.click(KeyBindings.TECNICA[0].getKey()); });
        at(3, () -> shot("t7_onda"));
        at(20, () -> server(sp -> { var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null); com.lanterna.cidade.Tecnicas.desbloquear(sp, d, "bastiao"); }));
        at(60, () -> KeyMapping.click(KeyBindings.TECNICA[1].getKey()));
        at(10, () -> shot("t8_bastiao"));
        at(10, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); mc.setScreen(new com.lanterna.client.cidade.ClientTecnicas.Tela()); });
        at(20, () -> shot("t9_tela"));
        at(5, () -> mc.setScreen(null));
        // ---- fotos do palácio ----
        Object[][] fotos = {{"pal_alto", 0.5, 230.0, -330.0, 180f, 30f}, {"pal_patio", 0.5, 176.0, -414.0, 180f, 8f}, {"pal_salao_dentro", 0.5, 174.0, -464.0, 180f, 5f},
                {"pal_camara", 0.5, 173.0, -496.0, 180f, -5f}, {"pal_biblioteca", -24.5, 173.0, -498.0, 180f, 15f}, {"pal_ala", -27.5, 173.0, -484.0, 90f, 12f},
                {"pal_ponte", 0.5, 150.0, -280.0, 180f, 5f}};
        at(5, () -> cmd("gamemode spectator"));
        for (Object[] f : fotos) {
            at(5, () -> server(sp -> sp.teleportTo(sp.serverLevel(), (double) f[1], (double) f[2], (double) f[3], (float) f[4], (float) f[5])));
            at(70, () -> shot((String) f[0]));
        }
        at(20, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    private static void sceneBarreira() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { cmd("gamemode survival"); cmd("lantern reset"); cmd("execute in lanterna:oa run tp @s 0.5 175 -440"); });
        waitFor(() -> mc.level.dimension().location().getPath().equals("oa") && mc.screen == null, 600);
        for (int k = 0; k < 4; k++) at(30, () -> server(sp -> LanternaMod.LOGGER.info("AUTOTEST barreira pos={} permitido={} criativo={} dim={} oa={}", sp.blockPosition(),
                com.lanterna.cidade.Palacio.permitido(sp), sp.isCreative(), sp.level().dimension().location(), com.lanterna.space.SpaceBodies.byId("oa").dimension())));
        at(20, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    private static void sceneFotos15() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = true;
            cmd("gamemode creative"); cmd("time set 6000"); });
        // sabotador da 1ª missão do Comandante (aceita no teste anterior)
        at(10, () -> cmd("execute in lanterna:oa run tp @s 0.5 80 -110"));
        waitFor(() -> mc.level.dimension().location().getPath().equals("oa") && mc.screen == null, 600);
        at(200, () -> server(sp -> LanternaMod.LOGGER.info("AUTOTEST sabotador={}", sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class,
                sp.getBoundingBox().inflate(120), e -> "sabotador".equals(e.getPersistentData().getString("lanterna_alvo"))).size())));
        at(5, () -> cmd("gamemode spectator"));
        Object[][] fotos = {
                {"oa", "f_cidade_oa", 70.5, 140.0, -60.0, 135f, 30f},
                {"oa", "f_palacio", 70.5, 215.0, -400.0, 135f, 22f},
                {"oa", "f_palacio_portao", 0.5, 178.0, -395.0, 180f, 4f},
                {"oa", "f_ponte", 30.5, 120.0, -230.0, 150f, 12f},
                {"korugar", "f_cidade_korugar", 70.5, 140.0, -60.0, 135f, 30f}};
        for (Object[] f : fotos) {
            at(5, () -> cmd("execute in lanterna:" + f[0] + " run tp @s " + f[2] + " " + f[3] + " " + f[4] + " " + f[5] + " " + f[6]));
            at(240, () -> shot((String) f[1]));
        }
        at(20, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** Auditoria: toda missão de "derrotar N" precisa ser possível de completar. */
    private static final java.util.List<String> AUD_LOG = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static void sceneAuditoria() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            cmd("gamemode survival"); cmd("effect give @s resistance 99999 4 true"); cmd("effect give @s regeneration 99999 4 true"); cmd("time set 6000");
            cmd("lantern reset"); cmd("clear @s"); cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5"); });
        at(40, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern choose lanterna:green")));
        waitFor(() -> com.lanterna.client.ClientRingData.hasRing, 400);
        for (int k = 0; k < 6; k++) at(20, () -> { com.lanterna.client.flight.Autopilot.clear(); cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5"); });
        at(20, () -> server(sp -> {
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); });
            var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            for (String id : new java.util.ArrayList<>(d.active().keySet())) d.abandon(id);
            com.lanterna.tropa.Nivel.addXp(sp, com.lanterna.tropa.Nivel.total(46), null);
            for (String id : new java.util.ArrayList<>(d.active().keySet())) d.abandon(id);
            Auditoria.iniciar(sp);
        }));
        waitFor(() -> Auditoria.FIM.get(), 20 * 60 * 30);
        at(20, () -> { for (String l : AUD_LOG) LanternaMod.LOGGER.info("AUTOTEST AUDIT {}", l); LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    static final class Auditoria {
        static final java.util.concurrent.atomic.AtomicBoolean FIM = new java.util.concurrent.atomic.AtomicBoolean();
        record Caso(String id, String planeta, @org.jetbrains.annotations.Nullable net.minecraft.core.BlockPos onde) {}
        static final java.util.List<Caso> CASOS = new java.util.ArrayList<>();
        static int atual = -1, ciclos, maxVivos, mortos;
        static net.minecraft.server.level.ServerPlayer P;

        static String contrato(net.minecraft.server.level.ServerPlayer sp, String tipo) {
            long hoje = com.lanterna.tropa.Contratos.dia(sp);
            for (long dd = hoje + 2000; dd < hoje + 2400; dd++) for (String id : com.lanterna.tropa.Contratos.ofertas("korugar", dd)) {
                var m = com.lanterna.tropa.Contratos.mission(id);
                if (m == null) continue;
                String t = m.objectives().get(0).target();
                if (tipo.equals("piratas") && t.equals("papel:pirata")) return id;
                if (tipo.equals("ecos") && t.equals("lanterna:eco_cinzento")) return id;
                if (tipo.equals("invasores") && t.equals("papel:inimigo")) return id;
                if (tipo.equals("capitao") && t.equals("papel:capitao")) return id;
            }
            return null;
        }

        static void iniciar(net.minecraft.server.level.ServerPlayer sp) {
            P = sp;
            for (String t : new String[]{"piratas", "ecos", "invasores", "capitao"}) { String id = contrato(sp, t); if (id != null) CASOS.add(new Caso(id, null, null)); }
            for (String id : new String[]{"cid_korugar_comandante_1", "cid_korugar_comandante_2", "cid_korugar_medico_1", "cid_korugar_carcereiro_1",
                    "cid_korugar_instrutor_2", "cid_korugar_instrutor_3", "cid_korugar_carcereiro_3"}) CASOS.add(new Caso(id, null, null));
            for (String id : new String[]{"prov_bastiao", "prov_onda", "prov_armadura", "prov_comando"}) CASOS.add(new Caso(id, null, null));
            CASOS.add(new Caso("prova_green", "odym", new net.minecraft.core.BlockPos(260, 0, 260)));
            CASOS.add(new Caso("patrulha", "oa", new net.minecraft.core.BlockPos(300, 0, 300)));
            CASOS.add(new Caso("inicio_green_3", "oa", com.lanterna.lore.PlanetLore.HUB.offset(4, 0, 12)));
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(Auditoria::tick);
            proximo();
        }

        static void proximo() {
            atual++;
            ciclos = 0; maxVivos = 0; mortos = 0;
            if (atual >= CASOS.size()) { FIM.set(true); return; }
            Caso c = CASOS.get(atual);
            var d = com.lanterna.mission.LoreCapability.get(P).orElse(null);
            for (String id : new java.util.ArrayList<>(d.active().keySet())) d.abandon(id);
            d.completed().remove(c.id);
            com.lanterna.mission.MissionManager.start(P, c.id);
            var m = com.lanterna.mission.Missions.get(c.id);
            // vai até o lugar do primeiro objetivo de derrotar (ou o lugar do caso)
            String planeta = c.planeta;
            net.minecraft.core.BlockPos onde = c.onde;
            for (var o : m.objectives()) if ((o.type() == com.lanterna.mission.Objective.Type.KILL || o.type() == com.lanterna.mission.Objective.Type.DUMMY) && o.pos() != null) { planeta = o.planet(); onde = o.pos(); break; }
            var body = com.lanterna.space.SpaceBodies.byId(planeta);
            var lvl = P.server.getLevel(body.dimension());
            int x = onde.getX() + 8, z = onde.getZ() + 8;
            lvl.getChunk(x >> 4, z >> 4);
            int y = onde.getY() >= 150 ? onde.getY() : lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            P.teleportTo(lvl, x + 0.5, y + 1, z + 0.5, 0, 0);
            AUD_LOG.add("INICIO " + c.id + " em " + planeta + " " + new net.minecraft.core.BlockPos(x, y, z).toShortString());
        }

        static void tick(net.minecraftforge.event.TickEvent.ServerTickEvent ev) {
            if (ev.phase != net.minecraftforge.event.TickEvent.Phase.END || FIM.get() || atual < 0 || atual >= CASOS.size()) return;
            if (ev.getServer().getTickCount() % 40 != 0) return;
            Caso c = CASOS.get(atual);
            var d = com.lanterna.mission.LoreCapability.get(P).orElse(null);
            var m = com.lanterna.mission.Missions.get(c.id);
            ciclos++;
            var lvl = P.serverLevel();
            // derrota o que conta para a missão
            boolean tudo = true;
            StringBuilder prog = new StringBuilder();
            for (int i = 0; i < m.objectives().size(); i++) {
                var o = m.objectives().get(i);
                int pr = d.isActive(c.id) ? d.progress(c.id, i) : (d.isDone(c.id) ? o.count() : -1);
                if (o.type() != com.lanterna.mission.Objective.Type.KILL && o.type() != com.lanterna.mission.Objective.Type.DUMMY) continue;
                prog.append(o.target()).append(' ').append(pr).append('/').append(o.count()).append(' ');
                if (pr < o.count()) tudo = false; else continue;
                var vivos = lvl.getEntities((Entity) null, P.getBoundingBox().inflate(130, 90, 130), e -> o.type() == com.lanterna.mission.Objective.Type.DUMMY
                        ? e.getType() == com.lanterna.lore.LoreEntities.ALVO_TREINO.get() && e.isAlive() : com.lanterna.mission.AlvosGarantidos.conta(e, o.target()));
                maxVivos = Math.max(maxVivos, vivos.size());
                for (Entity e : vivos) { e.hurt(P.damageSources().playerAttack(P), 5000); mortos++; }
            }
            if (tudo || d.isDone(c.id)) {
                AUD_LOG.add("OK    " + c.id + " em " + (ciclos * 2) + " s | " + prog + "| vivos de uma vez=" + maxVivos + " derrotados=" + mortos);
                proximo();
            } else if (ciclos > 75) {
                AUD_LOG.add("FALHA " + c.id + " | " + prog + "| vivos de uma vez=" + maxVivos + " derrotados=" + mortos);
                proximo();
            }
        }
    }

    private static void sceneMiraeth() {
        Minecraft mc = Minecraft.getInstance();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ServerTickEvent ev) -> {
            if (ev.phase == net.minecraftforge.event.TickEvent.Phase.END && ev.getServer().getTickCount() % 40 == 0 && !TEM_VARO.get()) {
                var lvl = ev.getServer().getLevel(com.lanterna.space.SpaceBodies.byId("oa").dimension());
                if (lvl != null) for (Entity e : lvl.getAllEntities()) if (e instanceof com.lanterna.lore.entity.RaceEntity r && r.role().equals("conselho_varo")) { TEM_VARO.set(true); break; }
            }
        });
        Runnable clicar = () -> { int id = CLICAR.getAndSet(-1); var e = id >= 0 ? mc.level.getEntity(id) : null;
            if (e != null) mc.gameMode.interact(mc.player, e, net.minecraft.world.InteractionHand.MAIN_HAND);
            LanternaMod.LOGGER.info("AUTOTEST clicou {} tela={}", e, mc.screen == null ? null : mc.screen.getClass().getSimpleName()); };
        Runnable estado = () -> server(sp -> { var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            LanternaMod.LOGGER.info("AUTOTEST estado nivel={} ativas={} feitas={} pos={}", com.lanterna.tropa.Nivel.nivel(d.xp()),
                d.active().keySet(), d.completed().stream().filter(x -> x.startsWith("pal_") || x.startsWith("prov_")).toList(), sp.blockPosition());
            for (String r : new String[]{"conselho_dorvek", "conselho_miraeth", "conselho_varo", "conselho_ilyss", "conselho_selun"}) {
                var e = achar(r, sp); LanternaMod.LOGGER.info("AUTOTEST guardiao {} {}", r, e == null ? "SUMIU" : e.blockPosition() + " " + e.getClass().getSimpleName()); } });
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            cmd("gamemode survival"); cmd("effect give @s resistance 99999 4 true"); cmd("time set 6000"); cmd("lantern reset"); cmd("clear @s");
            cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5"); });
        at(40, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern choose lanterna:green")));
        waitFor(() -> com.lanterna.client.ClientRingData.hasRing, 400);
        for (int k = 0; k < 6; k++) at(20, () -> { com.lanterna.client.flight.Autopilot.clear(); cmd("execute in lanterna:oa run tp @s 0 200 -360"); });
        waitFor(() -> mc.level.dimension().location().getPath().equals("oa") && mc.screen == null, 600);
        at(40, () -> server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); })));
        at(10, () -> server(sp -> { var w = com.lanterna.lore.LoreWorldData.get(sp.server); w.resetSite("oa:palacio"); }));
        at(80, () -> {});
        waitFor(() -> TEM_VARO.get(), 3000);
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 2400);
        at(5, () -> server(sp -> { var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            com.lanterna.tropa.Nivel.addXp(sp, com.lanterna.tropa.Nivel.total(41), null);
            for (String b : new String[]{"vorgath", "mammok", "thessara", "morrow", "penitente"}) d.addBossKill(b); }));
        at(260, () -> cmd("tp @s 0.5 171 -440"));
        at(100, estado);
        at(5, () -> clicarNpc("conselho_varo"));
        at(30, clicar);
        at(10, () -> mc.setScreen(null));
        at(5, () -> clicarNpc("conselho_selun"));
        at(30, clicar);
        at(5, () -> { mc.setScreen(null); clicarNpc("capitao_comando"); });
        at(30, clicar);
        at(10, () -> mc.setScreen(null));
        at(5, () -> server(sp -> { var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            com.lanterna.cidade.Tecnicas.desbloquear(sp, d, "onda"); com.lanterna.cidade.Tecnicas.desbloquear(sp, d, "bastiao");
            d.completed().add("prov_onda"); d.completed().add("prov_bastiao"); }));
        at(10, estado);
        // jeito real: sobe os degraus do trono da Miraeth e olha para ela
        at(5, () -> server(sp -> { var t = com.lanterna.cidade.Palacio.SALAO.offset(-5, 0, -9);
            sp.teleportTo(sp.serverLevel(), t.getX() + 0.5, t.getY(), t.getZ() + 6.5, 180f, -10f); }));
        at(40, () -> shot("m0_degraus"));
        at(5, () -> server(sp -> { Entity e = achar("conselho_miraeth", sp); var t = com.lanterna.cidade.Palacio.SALAO.offset(-5, 0, -9);
            double x = t.getX() + 0.5, y = t.getY() + 3, z = t.getZ() + 2.5;
            double dx = e.getX() - x, dz = e.getZ() - z, dy = e.getEyeY() - (y + 1.62);
            sp.teleportTo(sp.serverLevel(), x, y, z, (float) Math.toDegrees(Math.atan2(-dx, dz)), (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)))); }));
        at(40, () -> { LanternaMod.LOGGER.info("AUTOTEST mira {} {} y={}", mc.hitResult == null ? null : mc.hitResult.getType(), mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult eh ? eh.getEntity() : "", mc.player.getY());
            shot("m1_trono");
            if (mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult eh) mc.gameMode.interact(mc.player, eh.getEntity(), net.minecraft.world.InteractionHand.MAIN_HAND); });
        at(30, () -> { LanternaMod.LOGGER.info("AUTOTEST tela {}", mc.screen == null ? null : mc.screen.getClass().getSimpleName()); shot("m2_painel"); });
        at(5, () -> { com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.tropa.ContratoPacket("pal_honra", true)); mc.setScreen(null); });
        at(30, estado);
        at(20, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** Equilíbrio PvP: mede o dano real de cada golpe entre jogadores de vários níveis, e de monstros. */
    private static void scenePvp() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { cmd("gamemode survival"); cmd("effect clear @s"); cmd("difficulty normal"); cmd("time set 6000"); cmd("lantern reset"); cmd("clear @s");
            cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5"); });
        at(160, () -> server(sp -> {
            var lvl = sp.serverLevel();
            LanternaMod.LOGGER.info("AUTOTEST modo {} dificuldade {}", sp.gameMode.getGameModeForPlayer(), lvl.getDifficulty());
            var rival = net.minecraftforge.common.util.FakePlayerFactory.get(lvl, new com.mojang.authlib.GameProfile(java.util.UUID.fromString("11111111-2222-3333-4444-555555555555"), "Rival"));
            rival.moveTo(sp.getX() + 2, sp.getY(), sp.getZ());
            var zumbi = net.minecraft.world.entity.EntityType.ZOMBIE.create(lvl);
            int[][] pares = {{1, 1}, {10, 10}, {25, 25}, {50, 50}, {50, 10}, {10, 50}, {50, 30}};
            for (int[] par : pares) {
                int na = par[0], nv = par[1];
                int afA = na >= 50 ? 5 : na >= 25 ? 3 : na >= 10 ? 1 : 0;
                float forca = 1f + 0.01f * na, pow = (1f + 0.2f * afA) * forca;
                com.lanterna.mission.LoreCapability.get(rival).ifPresent(d -> d.setXp(com.lanterna.tropa.Nivel.total(na)));
                com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> d.setXp(com.lanterna.tropa.Nivel.total(nv)));
                com.lanterna.tropa.Nivel.aplicar(sp);
                float hp = sp.getMaxHealth();
                double oldHp = 20 + (nv / 5) * 2;
                StringBuilder sb = new StringBuilder(String.format("PVP atacante nv%d x alvo nv%d | vida %.0f armadura %.1f dureza %.1f |", na, nv, hp,
                        sp.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR), sp.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS)));
                Object[][] golpes = {{"soco", 1f + (1.5f + afA) * forca}, {"punho", 10f * pow}, {"martelo", 18f * pow}, {"onda", 12f * forca}, {"raio", 3f * pow}, {"espada", 7f}};
                for (Object[] g : golpes) {
                    float bruto = (float) g[1];
                    sp.setHealth(hp); sp.invulnerableTime = 0;
                    String nome = (String) g[0];
                    rival.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, nome.equals("espada") ? new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD) : net.minecraft.world.item.ItemStack.EMPTY);
                    if (nome.equals("soco") || nome.equals("espada")) sp.hurt(sp.damageSources().playerAttack(rival), bruto);
                    else com.lanterna.combate.Equilibrio.ferirComPoder(sp, sp.damageSources().playerAttack(rival), bruto);
                    float tirou = hp - sp.getHealth();
                    sb.append(String.format(" %s: antes %.0f/%.0f (%s) agora %.1f (%d golpes) |", g[0], bruto, oldHp, bruto >= oldHp ? "HIT KILL" : (int) Math.ceil(oldHp / bruto) + " golpes",
                            tirou, tirou <= 0 ? 0 : (int) Math.ceil(hp / tirou)));
                }
                AUD_LOG.add(sb.toString());
            }
            for (int nv : new int[]{1, 25, 50}) {
                com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> d.setXp(com.lanterna.tropa.Nivel.total(nv)));
                com.lanterna.tropa.Nivel.aplicar(sp);
                float hp = sp.getMaxHealth();
                StringBuilder sb = new StringBuilder(String.format("MOB contra nv%d vida %.0f |", nv, hp));
                for (float dmg : new float[]{3, 7, 16}) {
                    sp.setHealth(hp); sp.invulnerableTime = 0;
                    sp.hurt(sp.damageSources().mobAttack(zumbi), dmg);
                    float tirou = hp - sp.getHealth();
                    sb.append(String.format(" golpe %.0f tirou %.1f (%d golpes) |", dmg, tirou, (int) Math.ceil(hp / tirou)));
                }
                AUD_LOG.add(sb.toString());
            }
            sp.setHealth(sp.getMaxHealth());
        }));
        at(40, () -> { for (String l : AUD_LOG) LanternaMod.LOGGER.info("AUTOTEST {}", l); LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** Guildas: criar, símbolo, bandeira (base pronta), minerador, general, escudo/HUD no espaço e invasão completa. */
    private static final java.util.List<String> GLOG = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static final String[] G_PLANETAS = new String[2];
    private static void glog(String s) { GLOG.add(s); LanternaMod.LOGGER.info("AUTOTEST G {}", s); }
    private static void sceneGuilda() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            cmd("gamemode survival"); cmd("effect give @s resistance 99999 4 true"); cmd("effect give @s regeneration 99999 4 true"); cmd("difficulty normal");
            cmd("time set 6000"); cmd("lantern reset"); cmd("clear @s"); cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5"); });
        at(40, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern choose lanterna:green")));
        waitFor(() -> com.lanterna.client.ClientRingData.hasRing, 400);
        for (int k = 0; k < 6; k++) at(20, () -> { com.lanterna.client.flight.Autopilot.clear(); cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5"); });
        at(20, () -> server(sp -> {
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); });
            var gs = com.lanterna.guilda.Guildas.get(sp.server);
            for (var g : new java.util.ArrayList<>(gs.guildas.values())) { for (var c : gs.planetasDe(g.id)) com.lanterna.guilda.Conquistas.largar(sp.server, c); gs.desfazer(g); }
            // dois planetas gerados
            int n = 0;
            for (int r = 2; r < 6 && n < 2; r++) for (int sx = -r; sx <= r && n < 2; sx++) {
                var b = com.lanterna.space.ProceduralPlanets.inSector(sx, r);
                if (b != null && sp.server.getLevel(b.dimension()) != null) G_PLANETAS[n++] = b.id();
            }
            glog("planetas " + G_PLANETAS[0] + " " + G_PLANETAS[1]);
        }));
        // ---- criar a guilda (abre o editor de símbolo) ----
        at(10, () -> cmd("guild create Zezinho do Grau"));
        at(30, () -> { glog("tela " + (mc.screen == null ? null : mc.screen.getClass().getSimpleName())); shot("g1_editor_vazio"); });
        at(5, () -> {
            // desenha um "Z" com raio (símbolo da guilda) e salva pelo próprio pacote do editor
            byte[] px = new byte[256];
            for (int x = 2; x <= 13; x++) { px[2 * 16 + x] = 7; px[3 * 16 + x] = 7; px[12 * 16 + x] = 7; px[13 * 16 + x] = 7; }
            for (int i = 0; i < 9; i++) { int x = 12 - i, y = 4 + i; px[y * 16 + x] = 1; px[y * 16 + x + 1] = 1; if (x - 1 >= 0) px[y * 16 + x - 1] = 4; }
            for (int y = 0; y < 16; y++) { px[y * 16] = 9; px[y * 16 + 15] = 9; }
            if (mc.screen instanceof com.lanterna.client.guilda.SimboloScreen) {
                try { var f = com.lanterna.client.guilda.SimboloScreen.class.getDeclaredField("px"); f.setAccessible(true); System.arraycopy(px, 0, (byte[]) f.get(mc.screen), 0, 256); } catch (Exception e) { throw new RuntimeException(e); }
            }
        });
        at(10, () -> shot("g2_editor_desenhado"));
        at(5, () -> { try { var f = com.lanterna.client.guilda.SimboloScreen.class.getDeclaredField("px"); f.setAccessible(true);
            com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.guilda.GuildaAcaoPacket("", "simbolo", ((byte[]) f.get(mc.screen)).clone())); } catch (Exception e) { throw new RuntimeException(e); }
            mc.setScreen(null); });
        // ---- fincar a bandeira no planeta A ----
        at(20, () -> server(sp -> {
            var b = com.lanterna.space.SpaceBodies.byId(G_PLANETAS[0]);
            var lvl = sp.server.getLevel(b.dimension());
            int x = b.procedural().regionX() + 40, z = b.procedural().regionZ() + 40;
            lvl.getChunk(x >> 4, z >> 4);
            int y = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            sp.teleportTo(lvl, x + 0.5, y + 1, z + 4.5, 180, 20);
        }));
        at(60, () -> server(sp -> {
            var lvl = sp.serverLevel();
            BlockPos pos = sp.blockPosition().offset(0, 0, -4);
            pos = pos.atY(lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()));
            var st = com.lanterna.guilda.GuildaItems.BANDEIRA.get().defaultBlockState();
            lvl.setBlock(pos, st, 3);
            st.getBlock().setPlacedBy(lvl, pos, st, sp, new net.minecraft.world.item.ItemStack(com.lanterna.guilda.GuildaItems.BANDEIRA_ITEM.get()));
            var gs = com.lanterna.guilda.Guildas.get(sp.server);
            glog("bandeira em " + pos.toShortString() + " conquista=" + (gs.conquistas.get(G_PLANETAS[0]) != null));
        }));
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 2000);
        at(40, () -> { cmd("gamemode spectator"); server(sp -> { var c = com.lanterna.guilda.Guildas.get(sp.server).conquistas.get(G_PLANETAS[0]);
            sp.teleportTo(sp.serverLevel(), c.bandeira.getX() + 0.5, c.bandeira.getY() + 34, c.bandeira.getZ() + 38.5, 180, 38); }); });
        at(80, () -> shot("g3_base_alto"));
        at(5, () -> server(sp -> { var c = com.lanterna.guilda.Guildas.get(sp.server).conquistas.get(G_PLANETAS[0]);
            sp.teleportTo(sp.serverLevel(), c.bandeira.getX() + 30.5, c.bandeira.getY() + 18, c.bandeira.getZ() - 30.5, 45, 25); }));
        at(60, () -> shot("g3b_base_lado"));
        at(5, () -> cmd("gamemode survival"));
        at(5, () -> server(sp -> { var c = com.lanterna.guilda.Guildas.get(sp.server).conquistas.get(G_PLANETAS[0]);
            sp.teleportTo(sp.serverLevel(), c.bandeira.getX() + 6.5, c.bandeira.getY() + 2, c.bandeira.getZ() + 7.5, 140, -12); }));
        at(60, () -> shot("g4_bandeira"));
        // ---- minerador e general ----
        at(5, () -> server(sp -> { var c = com.lanterna.guilda.Guildas.get(sp.server).conquistas.get(G_PLANETAS[0]); c.essencia = 20; }));
        at(5, () -> clicarNpc("guilda_minerador"));
        at(30, () -> { int id = CLICAR.getAndSet(-1); var e = mc.level.getEntity(id); if (e != null) mc.gameMode.interact(mc.player, e, net.minecraft.world.InteractionHand.MAIN_HAND); });
        at(30, () -> { glog("tela minerador " + (mc.screen == null ? null : mc.screen.getClass().getSimpleName())); shot("g5_minerador"); });
        at(5, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.guilda.GuildaAcaoPacket(G_PLANETAS[0], "forjar")));
        at(10, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.guilda.GuildaAcaoPacket(G_PLANETAS[0], "forjar")));
        at(10, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.guilda.GuildaAcaoPacket(G_PLANETAS[0], "coletar")));
        at(10, () -> server(sp -> { var c = com.lanterna.guilda.Guildas.get(sp.server).conquistas.get(G_PLANETAS[0]);
            glog("depois de forjar: estoque=" + c.essencia + " aneis=" + count(sp, com.lanterna.guilda.GuildaItems.ANEL_RECRUTA.get()) + " essencia_inv=" + count(sp, com.lanterna.guilda.GuildaItems.ESSENCIA.get()));
            sp.getInventory().add(new net.minecraft.world.item.ItemStack(com.lanterna.guilda.GuildaItems.ANEL_RECRUTA.get(), 4)); }));
        at(5, () -> { mc.setScreen(null); clicarNpc("guilda_general"); });
        at(30, () -> { int id = CLICAR.getAndSet(-1); var e = mc.level.getEntity(id); if (e != null) mc.gameMode.interact(mc.player, e, net.minecraft.world.InteractionHand.MAIN_HAND); });
        at(10, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.guilda.GuildaAcaoPacket(G_PLANETAS[0], "treinar_defesa")));
        at(5, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.guilda.GuildaAcaoPacket(G_PLANETAS[0], "treinar_defesa")));
        at(5, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.guilda.GuildaAcaoPacket(G_PLANETAS[0], "treinar_defesa")));
        at(5, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.guilda.GuildaAcaoPacket(G_PLANETAS[0], "treinar_ataque")));
        at(5, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.guilda.GuildaAcaoPacket(G_PLANETAS[0], "treinar_ataque")));
        at(20, () -> { glog("tela general " + (mc.screen == null ? null : mc.screen.getClass().getSimpleName())); shot("g6_general"); });
        at(5, () -> server(sp -> { var c = com.lanterna.guilda.Guildas.get(sp.server).conquistas.get(G_PLANETAS[0]); glog("fila=" + c.fila.size()); c.proximaTropa = 0; }));
        at(60, () -> server(sp -> { var gs = com.lanterna.guilda.Guildas.get(sp.server); var c = gs.conquistas.get(G_PLANETAS[0]);
            glog("treinadas: defesa=" + c.defesa + " ataque=" + gs.guildas.get(c.guilda).ataque + " fila=" + c.fila.size()); }));
        at(5, () -> mc.setScreen(null));
        // ---- espaço: escudo, símbolo e HUD ----
        at(5, () -> server(sp -> {
            var b = com.lanterna.space.SpaceBodies.byId(G_PLANETAS[0]);
            var sl = sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE);
            net.minecraft.world.phys.Vec3 at = b.center().add(0, b.radius() * 0.3, b.radius() * 2.6);
            sp.teleportTo(sl, at.x, at.y, at.z, 180, 6);
        }));
        at(100, () -> server(sp -> { var b = com.lanterna.space.SpaceBodies.byId(G_PLANETAS[0]);
            var rel = b.center().subtract(sp.getEyePosition());
            sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), (float) Math.toDegrees(Math.atan2(-rel.x, rel.z)), (float) -Math.toDegrees(Math.atan2(rel.y, Math.hypot(rel.x, rel.z)))); }));
        at(40, () -> shot("g7_espaco_seu"));
        // ---- guilda rival dona do planeta B ----
        at(5, () -> server(sp -> {
            var gs = com.lanterna.guilda.Guildas.get(sp.server);
            var b = com.lanterna.space.SpaceBodies.byId(G_PLANETAS[1]);
            var lvl = sp.server.getLevel(b.dimension());
            var rival = net.minecraftforge.common.util.FakePlayerFactory.get(lvl, new com.mojang.authlib.GameProfile(java.util.UUID.fromString("11111111-2222-3333-4444-555555555555"), "Lorde_Atrocitus"));
            var g = gs.criar(rival, "Lordes de Ysmault", "red");
            for (int i = 0; i < 256; i++) { int x = i % 16, y = i / 16; double d = Math.hypot(x - 7.5, y - 7.5); g.simbolo[i] = (byte) (d < 7 && d > 5 ? 5 : (Math.abs(x - 7.5) < 1.5 && y > 3 && y < 12) ? 4 : 0); }
            int x = b.procedural().regionX() + 40, z = b.procedural().regionZ() + 40;
            lvl.getChunk(x >> 4, z >> 4);
            int y = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos pos = new BlockPos(x, y, z);
            lvl.setBlock(pos, com.lanterna.guilda.GuildaItems.BANDEIRA.get().defaultBlockState(), 3);
            var erro = com.lanterna.guilda.Conquistas.fincar(rival, lvl, pos);
            var c = gs.conquistas.get(G_PLANETAS[1]);
            glog("rival fincou erro=" + (erro == null ? null : erro.getString()) + " c=" + (c != null));
            c.defesa = 5;
            c.escudoAte = System.currentTimeMillis() + 3_600_000L;
            gs.guildas.get(gs.daJogador(sp.getUUID()).id).ataque = 4;
            gs.mudou();
            var bb = com.lanterna.space.SpaceBodies.byId(G_PLANETAS[1]);
            var sl = sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE);
            net.minecraft.world.phys.Vec3 at = bb.center().add(bb.radius() * 1.4, bb.radius() * 0.4, bb.radius() * 1.9);
            sp.teleportTo(sl, at.x, at.y, at.z, 0, 0);
        }));
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 2000);
        at(60, () -> server(sp -> { var b = com.lanterna.space.SpaceBodies.byId(G_PLANETAS[1]);
            var rel = b.center().subtract(sp.getEyePosition());
            sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), (float) Math.toDegrees(Math.atan2(-rel.x, rel.z)), (float) -Math.toDegrees(Math.atan2(rel.y, Math.hypot(rel.x, rel.z)))); }));
        at(40, () -> shot("g8_espaco_rival_escudo"));
        at(5, () -> server(sp -> { var gs = com.lanterna.guilda.Guildas.get(sp.server); gs.conquistas.get(G_PLANETAS[1]).escudoAte = 0; gs.mudou(); }));
        at(30, () -> shot("g9_espaco_rival_vulneravel"));
        // ---- pousar no território rival: proteção e aviso de invasão ----
        at(5, () -> server(sp -> { var c = com.lanterna.guilda.Guildas.get(sp.server).conquistas.get(G_PLANETAS[1]);
            var lvl = sp.server.getLevel(c.mundo);
            sp.teleportTo(lvl, c.bandeira.getX() + 0.5, c.bandeira.getY(), c.bandeira.getZ() + 14.5, 180, 10); }));
        at(40, () -> server(sp -> { var c = com.lanterna.guilda.Guildas.get(sp.server).conquistas.get(G_PLANETAS[1]);
            BlockPos q = c.bandeira.offset(3, -1, 3);
            var antes = sp.serverLevel().getBlockState(q);
            sp.gameMode.destroyBlock(q);
            glog("quebrar bloco no territorio rival: protegido=" + (sp.serverLevel().getBlockState(q) == antes)); }));
        at(100, () -> shot("g10_aviso"));
        waitFor(() -> com.lanterna.guilda.Invasao.ativa(G_PLANETAS[1]) != null, 600);
        at(60, () -> { glog("invasao ativa=" + (com.lanterna.guilda.Invasao.ativa(G_PLANETAS[1]) != null)); shot("g11_invasao"); });
        at(5, () -> server(sp -> {
            var defs = sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(80),
                    e -> "defesa".equals(e.getPersistentData().getString(com.lanterna.guilda.Invasao.TAG_PAPEL)));
            var atk = sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(80),
                    e -> "ataque".equals(e.getPersistentData().getString(com.lanterna.guilda.Invasao.TAG_PAPEL)));
            glog("defensores=" + defs.size() + " cor=" + (defs.isEmpty() ? null : defs.get(0).tropa()) + " tropasAtaque=" + atk.size() + " cor=" + (atk.isEmpty() ? null : atk.get(0).tropa())
                    + " alvoDefensor=" + (defs.isEmpty() || defs.get(0).getTarget() == null ? null : defs.get(0).getTarget().getName().getString()));
            // a bandeira ainda não quebra
            var c = com.lanterna.guilda.Guildas.get(sp.server).conquistas.get(G_PLANETAS[1]);
            sp.gameMode.destroyBlock(c.bandeira);
            glog("bandeira antes da defesa cair: ainda la=" + sp.serverLevel().getBlockState(c.bandeira).is(com.lanterna.guilda.GuildaItems.BANDEIRA.get()));
        }));
        at(100, () -> shot("g12_batalha"));
        at(5, () -> server(sp -> { glog("jogador em " + sp.blockPosition().toShortString() + " " + sp.level().dimension().location() + " " + com.lanterna.guilda.Invasao.ativa(G_PLANETAS[1]).debug());
            for (var u : new java.util.ArrayList<>(com.lanterna.guilda.Invasao.ativa(G_PLANETAS[1]).defensoresIds())) {
            if (!(sp.serverLevel().getEntity(u) instanceof com.lanterna.especies.LanternaEntity e)) continue;
            e.invulnerableTime = 0; boolean ok = e.hurt(sp.damageSources().playerAttack(sp), 5000);
            glog("ferir defensor ok=" + ok + " vivo=" + e.isAlive() + " vida=" + e.getHealth() + " pos=" + e.blockPosition().toShortString()); } }));
        at(30, () -> server(sp -> { var inv = com.lanterna.guilda.Invasao.ativa(G_PLANETAS[1]); glog("inv defensores restantes=" + (inv == null ? -1 : inv.debug())); }));
        at(60, () -> server(sp -> { var c = com.lanterna.guilda.Guildas.get(sp.server).conquistas.get(G_PLANETAS[1]);
            glog("liberada=" + sp.serverLevel().getBlockState(c.bandeira).getValue(com.lanterna.guilda.BandeiraBlock.LIBERADA));
            sp.teleportTo(sp.serverLevel(), c.bandeira.getX() + 3.5, c.bandeira.getY(), c.bandeira.getZ() + 4.5, 145, 15); }));
        at(40, () -> shot("g13_bandeira_liberada"));
        at(5, () -> server(sp -> { var c = com.lanterna.guilda.Guildas.get(sp.server).conquistas.get(G_PLANETAS[1]);
            sp.gameMode.destroyBlock(c.bandeira);
            var gs = com.lanterna.guilda.Guildas.get(sp.server);
            glog("depois de derrubar: dono=" + gs.guildas.get(gs.conquistas.get(G_PLANETAS[1]).guilda).nome + " invasao=" + (com.lanterna.guilda.Invasao.ativa(G_PLANETAS[1]) != null)
                    + " ataqueDeVolta=" + gs.daJogador(sp.getUUID()).ataque); }));
        at(5, () -> server(sp -> { var c = com.lanterna.guilda.Guildas.get(sp.server).conquistas.get(G_PLANETAS[1]);
            sp.teleportTo(sp.serverLevel(), c.bandeira.getX() + 7.5, c.bandeira.getY() + 3, c.bandeira.getZ() + 9.5, 145, -8); }));
        at(80, () -> shot("g14_tomado"));
        // ---- defesa vence (invasores somem do território) ----
        at(5, () -> server(sp -> {
            var gs = com.lanterna.guilda.Guildas.get(sp.server);
            var c = gs.conquistas.get(G_PLANETAS[1]);
            c.defesa = 3;
            var rivalG = gs.porNome("Lordes de Ysmault");
            rivalG.ataque = 2;
            var rival = net.minecraftforge.common.util.FakePlayerFactory.get(sp.serverLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.fromString("11111111-2222-3333-4444-555555555555"), "Lorde_Atrocitus"));
            rival.moveTo(c.bandeira.getX() + 20, c.bandeira.getY(), c.bandeira.getZ());
            com.lanterna.guilda.Invasao.comecar(rival, c, rivalG);
            glog("contra-ataque comecou=" + (com.lanterna.guilda.Invasao.ativa(G_PLANETAS[1]) != null));
        }));
        at(60, () -> shot("g15_contra_ataque"));
        at(5, () -> server(sp -> { for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(120),
                e -> "ataque".equals(e.getPersistentData().getString(com.lanterna.guilda.Invasao.TAG_PAPEL)))) e.hurt(sp.damageSources().playerAttack(sp), 5000); }));
        waitFor(() -> com.lanterna.guilda.Invasao.ativa(G_PLANETAS[1]) == null, 1200);
        at(20, () -> server(sp -> { var gs = com.lanterna.guilda.Guildas.get(sp.server); var c = gs.conquistas.get(G_PLANETAS[1]);
            glog("defesa venceu: dono=" + gs.guildas.get(c.guilda).nome + " defesa=" + c.defesa + " escudo_h=" + (c.escudoAte - System.currentTimeMillis()) / 3_600_000.0); }));
        at(20, () -> { for (String l : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", l); LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }
    private static int count(net.minecraft.server.level.ServerPlayer sp, net.minecraft.world.item.Item it) {
        int n = 0; for (var s : sp.getInventory().items) if (s.is(it)) n += s.getCount(); return n;
    }

    /** 0.18: minerador nível 4, planetas de Tropa NPC + inimizade, corrupção da Morte, rota da linha principal, supremos. */
    private static final String[] V18_PLANETA = new String[1];
    private static void sceneV18() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            cmd("gamemode survival"); cmd("effect give @s resistance 99999 4 true"); cmd("difficulty normal");
            cmd("time set 6000"); cmd("lantern reset"); cmd("clear @s"); cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5"); });
        at(40, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern choose lanterna:green")));
        waitFor(() -> com.lanterna.client.ClientRingData.hasRing, 400);
        for (int k = 0; k < 6; k++) at(20, () -> { com.lanterna.client.flight.Autopilot.clear(); cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5"); });
        at(20, () -> server(sp -> {
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); });
            var gs = com.lanterna.guilda.Guildas.get(sp.server);
            for (var g : new java.util.ArrayList<>(gs.guildas.values())) { for (var c : gs.planetasDe(g.id)) com.lanterna.guilda.Conquistas.largar(sp.server, c); gs.guildas.remove(g.id); }
            gs.liberados.clear(); gs.conquistas.clear(); gs.mudou();
            var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            for (String id : new java.util.ArrayList<>(d.active().keySet())) d.abandon(id);
            d.setMorte(0); d.tropasHostis().clear();
            // ---- dormente nunca dá Preto ----
            boolean temPreto = java.util.Arrays.asList(com.lanterna.item.DormantRingItem.FALLEN).contains(com.lanterna.corps.BuiltinCorps.BLACK);
            glog("anel dormente pode dar Preto? " + temPreto);
            // ---- rota da linha principal ----
            try {
                var rn = com.lanterna.mission.MissionManager.class.getDeclaredMethod("routeNext", net.minecraft.server.level.ServerPlayer.class, com.lanterna.mission.LoreData.class, com.lanterna.mission.Mission.class);
                rn.setAccessible(true);
                StringBuilder a = new StringBuilder("rota odym (outro):"), b = new StringBuilder(" rota oa (propria):");
                String id = "main_odym_1";
                for (int i = 0; i < 8 && id != null && id.startsWith("main_odym"); i++) { a.append(' ').append(id); id = (String) rn.invoke(null, sp, d, com.lanterna.mission.Missions.get(id)); }
                a.append(" -> ").append(id);
                id = "main_oa_1";
                for (int i = 0; i < 8 && id != null && id.startsWith("main_oa"); i++) { b.append(' ').append(id); id = (String) rn.invoke(null, sp, d, com.lanterna.mission.Missions.get(id)); }
                b.append(" -> ").append(id);
                glog(a.toString() + b);
                var m7 = com.lanterna.mission.Missions.get("main_zamaron_7");
                glog("provacao zamaron: " + m7.objectives().get(0).count() + " | forja zamaron nivel " + com.lanterna.tropa.Nivel.nivelParaForjar(com.lanterna.lore.PlanetLore.ZAMARON)
                        + " | genese " + com.lanterna.tropa.Nivel.nivelParaForjar(com.lanterna.lore.PlanetLore.GENESE) + " | rastro odym: " + com.lanterna.mission.Missions.get("main_odym_6").objectives());
                glog("proximo planeta nivel 1 (verde): " + com.lanterna.mission.MissionManager.nextPlanetLine(d, com.lanterna.corps.BuiltinCorps.GREEN.id()));
            } catch (Exception e) { glog("rota ERRO " + e); }
            // ---- supremos ----
            glog("vida antes (verde) " + sp.getMaxHealth() + " armadura " + sp.getArmorValue());
        }));
        at(5, () -> server(sp -> { var velho = com.lanterna.power.EquipmentHelper.take(sp, com.lanterna.capability.RingData.RING_SLOT);
            sp.getPersistentData().put("v18_anel", velho.save(new net.minecraft.nbt.CompoundTag()));
            com.lanterna.power.EquipmentHelper.equip(sp, com.lanterna.capability.RingData.RING_SLOT,
                com.lanterna.item.PowerRingItem.create(com.lanterna.corps.BuiltinCorps.BLACK.id(), com.lanterna.corps.BuiltinCorps.BLACK.color(), -1)); }));
        at(60, () -> server(sp -> { var r = com.lanterna.capability.ModCapabilities.get(sp).orElse(null);
            glog("anel agora " + r.corps() + " vida " + sp.getMaxHealth() + " armadura " + sp.getArmorValue() + " dano x" + com.lanterna.combate.Supremos.dano(r.corps(), sp)
                    + " voo x" + com.lanterna.combate.Supremos.voo(r.corps())); }));
        at(5, () -> server(sp -> { com.lanterna.power.EquipmentHelper.take(sp, com.lanterna.capability.RingData.RING_SLOT);
            com.lanterna.power.EquipmentHelper.equip(sp, com.lanterna.capability.RingData.RING_SLOT, net.minecraft.world.item.ItemStack.of(sp.getPersistentData().getCompound("v18_anel"))); }));
        at(60, () -> server(sp -> glog("voltou verde: vida " + sp.getMaxHealth() + " armadura " + sp.getArmorValue())));
        // ---- corrupção da Morte ----
        at(5, () -> server(sp -> {
            com.lanterna.LanternaConfig.MORTE_CHANCE.set(1.0);
            com.lanterna.tropa.Nivel.addXp(sp, com.lanterna.tropa.Nivel.total(20), null);
            glog("forja de Ryut antes: pode=" + com.lanterna.morte.Corrupcao.podeForjar(sp));
        }));
        at(5, () -> cmd("effect clear @s"));
        at(10, () -> server(sp -> sp.hurt(sp.damageSources().fellOutOfWorld(), 10000)));
        at(40, () -> { mc.player.respawn(); mc.setScreen(null); });
        at(60, () -> server(sp -> { var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            com.lanterna.LanternaConfig.MORTE_CHANCE.set(0.004);
            glog("depois de morrer: morte=" + d.morte() + " ativas=" + d.active().keySet() + " colheAlmas=" + com.lanterna.morte.Corrupcao.colheAlmas(sp));
            for (int i = 0; i < 6; i++) { var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(sp.serverLevel());
            z.moveTo(sp.getX() + 2, sp.getY(), sp.getZ() + i * 0.3, 0, 0); sp.serverLevel().addFreshEntity(z);
            z.hurt(sp.damageSources().playerAttack(sp), 1000); }
        }));
        at(20, () -> server(sp -> { var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            var almas = sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, sp.getBoundingBox().inflate(8), e -> e.getItem().is(com.lanterna.lore.LoreItems.ALMA.get()));
            glog("almas no chao=" + almas.stream().mapToInt(e -> e.getItem().getCount()).sum() + " de 6 zumbis; progresso morte_2? " + d.isActive("morte_2") + " morte_1 prog=" + java.util.Arrays.toString(d.active().get("morte_1"))); }));
        at(20, () -> shot("v1_corrompido"));
        // ---- guilda + minerador nível 4 ----
        at(10, () -> { cmd("effect give @s resistance 99999 4 true"); cmd("guild create Zezinho do Grau"); });
        at(20, () -> mc.setScreen(null));
        at(5, () -> server(sp -> {
            var gs = com.lanterna.guilda.Guildas.get(sp.server);
            int n = 0;
            String livre = null, tropa = null;
            for (int r = 2; r < 12 && (livre == null || tropa == null); r++) for (int sx = -r; sx <= r; sx++) for (int sz : new int[]{-r, r}) {
                var b = com.lanterna.space.ProceduralPlanets.inSector(sx, sz);
                if (b == null || sp.server.getLevel(b.dimension()) == null) continue;
                var dono = com.lanterna.guilda.TropasNpc.donoDe(b);
                if (dono == null && livre == null) livre = b.id();
                if (dono != null && dono != com.lanterna.corps.BuiltinCorps.GREEN && tropa == null) tropa = b.id();
            }
            G_PLANETAS[0] = livre; V18_PLANETA[0] = tropa;
            glog("planeta livre " + livre + " planeta de tropa " + tropa + " (" + com.lanterna.guilda.TropasNpc.donoDe(com.lanterna.space.SpaceBodies.byId(tropa)) + ")");
            var b = com.lanterna.space.SpaceBodies.byId(livre);
            var lvl = sp.server.getLevel(b.dimension());
            int x = b.procedural().regionX() + 40, z = b.procedural().regionZ() + 40;
            lvl.getChunk(x >> 4, z >> 4);
            int y = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            sp.teleportTo(lvl, x + 0.5, y + 1, z + 4.5, 180, 20);
            BlockPos pos = new BlockPos(x, y, z);
            var st = com.lanterna.guilda.GuildaItems.BANDEIRA.get().defaultBlockState();
            lvl.setBlock(pos, st, 3);
            st.getBlock().setPlacedBy(lvl, pos, st, sp, new net.minecraft.world.item.ItemStack(com.lanterna.guilda.GuildaItems.BANDEIRA_ITEM.get()));
            var c = gs.conquistas.get(livre);
            c.essencia = 256;
            sp.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 64));
            sp.getInventory().add(new net.minecraft.world.item.ItemStack(com.lanterna.lore.LoreItems.MERITO.get(), 64));
            sp.getInventory().add(new net.minecraft.world.item.ItemStack(com.lanterna.lore.LoreItems.MERITO.get(), 64));
            sp.getInventory().add(new net.minecraft.world.item.ItemStack(com.lanterna.guilda.GuildaItems.ESSENCIA.get(), 64));
            sp.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_INGOT, 5));
        }));
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 2000);
        at(20, () -> clicarNpc("guilda_minerador"));
        at(30, () -> { int id = CLICAR.getAndSet(-1); var e = mc.level.getEntity(id); if (e != null) mc.gameMode.interact(mc.player, e, net.minecraft.world.InteractionHand.MAIN_HAND); });
        at(20, () -> shot("v2_minerador_1"));
        for (int k = 0; k < 3; k++) at(15, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.guilda.GuildaAcaoPacket(G_PLANETAS[0], "melhorar")));
        at(20, () -> shot("v3_minerador_4"));
        at(5, () -> server(sp -> { var gs = com.lanterna.guilda.Guildas.get(sp.server); var c = gs.conquistas.get(G_PLANETAS[0]);
            c.essencia = 0; long agora = System.currentTimeMillis(); c.ultimaEssencia = agora - 10 * 60_000L;
            try { var m = com.lanterna.guilda.Guildas.class.getDeclaredMethod("produzir", long.class); m.setAccessible(true); m.invoke(gs, agora); } catch (Exception e) { glog("ERRO " + e); }
            glog("minerador nivel=" + c.minerador + " em 10 min juntou " + c.essencia + " (nivel 1 juntaria 3) deposito=" + c.depositoMinerador()
                    + " diamantes restantes=" + count(sp, net.minecraft.world.item.Items.DIAMOND) + " netherita=" + count(sp, net.minecraft.world.item.Items.NETHERITE_INGOT)); }));
        at(5, () -> mc.setScreen(null));
        // ---- planeta de Tropa NPC ----
        at(5, () -> server(sp -> {
            var b = com.lanterna.space.SpaceBodies.byId(V18_PLANETA[0]);
            var sl = sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE);
            net.minecraft.world.phys.Vec3 at = b.center().add(b.radius() * 1.3, b.radius() * 0.5, b.radius() * 2.0);
            sp.teleportTo(sl, at.x, at.y, at.z, 0, 0);
        }));
        at(80, () -> server(sp -> { var b = com.lanterna.space.SpaceBodies.byId(V18_PLANETA[0]);
            var c = com.lanterna.guilda.Guildas.get(sp.server).conquistas.get(V18_PLANETA[0]);
            glog("registrado no espaco: " + (c != null) + (c == null ? "" : " daTropa=" + c.daTropa + " defesa=" + c.defesa + " construida=" + c.construida));
            var rel = b.center().subtract(sp.getEyePosition());
            sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), (float) Math.toDegrees(Math.atan2(-rel.x, rel.z)), (float) -Math.toDegrees(Math.atan2(rel.y, Math.hypot(rel.x, rel.z)))); }));
        at(40, () -> shot("v4_planeta_tropa_espaco"));
        at(5, () -> server(sp -> { var c = com.lanterna.guilda.Guildas.get(sp.server).conquistas.get(V18_PLANETA[0]);
            var lvl = sp.server.getLevel(c.mundo);
            lvl.getChunk(c.bandeira.getX() >> 4, c.bandeira.getZ() >> 4);
            int y = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.bandeira.getX() + 100, c.bandeira.getZ());
            sp.teleportTo(lvl, c.bandeira.getX() + 100.5, y + 2, c.bandeira.getZ() + 0.5, 90, 10); }));
        at(100, () -> {});
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 2000);
        at(60, () -> server(sp -> { var c = com.lanterna.guilda.Guildas.get(sp.server).conquistas.get(V18_PLANETA[0]);
            glog("base da tropa construida=" + c.construida + " bandeira=" + c.bandeira.toShortString() + " bloco=" + sp.serverLevel().getBlockState(c.bandeira).getBlock());
            cmd("gamemode spectator");
            sp.teleportTo(sp.serverLevel(), c.bandeira.getX() + 0.5, c.bandeira.getY() + 30, c.bandeira.getZ() + 36.5, 180, 38); }));
        at(80, () -> shot("v5_base_tropa"));
        at(5, () -> { cmd("gamemode survival"); server(sp -> { var c = com.lanterna.guilda.Guildas.get(sp.server).conquistas.get(V18_PLANETA[0]);
            sp.teleportTo(sp.serverLevel(), c.bandeira.getX() + 0.5, c.bandeira.getY() + 1, c.bandeira.getZ() + 16.5, 180, 10); }); });
        waitFor(() -> com.lanterna.guilda.Invasao.ativa(V18_PLANETA[0]) != null, 800);
        at(60, () -> server(sp -> { var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            var c = com.lanterna.guilda.Guildas.get(sp.server).conquistas.get(V18_PLANETA[0]);
            var dono = com.lanterna.guilda.TropasNpc.donoDe(com.lanterna.space.SpaceBodies.byId(V18_PLANETA[0]));
            var e = com.lanterna.especies.LanternaEntity.lanterna(sp.serverLevel(), dono, false);
            e.moveTo(sp.getX() + 600, 200, sp.getZ());
            glog("invasao de planeta de Tropa ativa=" + (com.lanterna.guilda.Invasao.ativa(V18_PLANETA[0]) != null) + " tropasHostis=" + d.tropasHostis()
                    + " lanterna " + dono + " qualquer hostil a mim=" + e.hostilA(sp)); }));
        at(60, () -> shot("v6_invasao_tropa"));
        at(20, () -> { for (String l : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", l); LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** Construtos: os 9 das Tropas, o laser novo, polimento dos antigos e o Pavor travando construtos. */
    private static void anelDe(net.minecraft.server.level.ServerPlayer sp, com.lanterna.corps.BuiltinCorps c) {
        com.lanterna.power.EquipmentHelper.take(sp, com.lanterna.capability.RingData.RING_SLOT);
        com.lanterna.power.EquipmentHelper.equip(sp, com.lanterna.capability.RingData.RING_SLOT, com.lanterna.item.PowerRingItem.create(c.id(), c.color(), -1));
    }
    private static void alvos(net.minecraft.server.level.ServerPlayer sp, int n, double dist) {
        for (var e : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class, sp.getBoundingBox().inflate(40))) e.discard();
        for (int i = 0; i < n; i++) {
            var z = net.minecraft.world.entity.EntityType.HUSK.create(sp.serverLevel());
            z.moveTo(sp.getX() + (i - (n - 1) / 2.0) * 1.6, sp.getY(), sp.getZ() + dist + (i % 2) * 1.2, 180, 0);
            z.setNoAi(true); z.setPersistenceRequired(); z.setSilent(true);
            z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400); z.setHealth(400);
            sp.serverLevel().addFreshEntity(z);
        }
    }
    private static final java.util.concurrent.atomic.AtomicInteger CAM = new java.util.concurrent.atomic.AtomicInteger(-1);
    private static double CAM_DX = 9, CAM_DZ = 3;
    /** Câmera parada de lado (um suporte de armadura invisível) para ver o construto inteiro. */
    private static void camLateral(boolean ligar) {
        Minecraft mc = Minecraft.getInstance();
        if (!ligar) { mc.setCameraEntity(mc.player); return; }
        server(sp -> {
            var lvl = sp.serverLevel();
            var st = lvl.getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class, sp.getBoundingBox().inflate(30), e -> e.getTags().contains("cam")).stream().findFirst().orElse(null);
            if (st == null) {
                st = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(lvl);
                st.addTag("cam"); st.setInvisible(true); st.setNoGravity(true); st.setInvulnerable(true);
                lvl.addFreshEntity(st);
            }
            double cx = sp.getX() + CAM_DX, cy = sp.getY() + 3.2, cz = sp.getZ() + CAM_DZ;
            double tx = sp.getX(), ty = sp.getY() + 1, tz = sp.getZ() + 4;
            float yaw = (float) Math.toDegrees(Math.atan2(-(tx - cx), tz - cz));
            float pitch = (float) -Math.toDegrees(Math.atan2(ty - (cy + 1.7), Math.hypot(tx - cx, tz - cz)));
            st.moveTo(cx, cy, cz, yaw, pitch);
            st.setYHeadRot(yaw);
            CAM.set(st.getId());
        });
    }
    private static void sceneConstrutos() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            cmd("gamemode survival"); cmd("effect clear @s"); cmd("effect give @s resistance 99999 4 true"); cmd("difficulty normal"); cmd("gamerule doDaylightCycle false");
            cmd("time set 6000"); cmd("weather clear"); cmd("lantern reset"); cmd("clear @s"); cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5 0 5"); });
        at(40, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern choose lanterna:green")));
        waitFor(() -> com.lanterna.client.ClientRingData.hasRing, 400);
        for (int k = 0; k < 6; k++) at(20, () -> { com.lanterna.client.flight.Autopilot.clear(); cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5 0 5"); });
        at(20, () -> server(sp -> {
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); });
            sp.getPersistentData().putBoolean("lanterna_devtest", true);
        }));
        String[][] lista = {{"green", "ariete", "3"}, {"yellow", "pavor", "7"}, {"red", "napalm", "14"}, {"blue", "esperanca", "8"},
                {"violet", "cristal", "16"}, {"indigo", "teleporte", "3"}, {"orange", "avareza", "12"}, {"black", "ceifa", "26"}, {"white", "vida", "8"}};
        for (String[] l : lista) {
            at(5, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
                server(sp -> { sp.teleportTo(sp.serverLevel(), 900.5, -60, 900.5, 0, 12);
                    anelDe(sp, java.util.Arrays.stream(com.lanterna.corps.BuiltinCorps.values()).filter(c -> c.id().getPath().equals(l[0])).findFirst().get());
                    alvos(sp, 5, 7); }); });
            at(2, () -> camLateral(true));
            at(30, () -> server(sp -> { com.lanterna.construct.Affinity.add(sp, 30000);
                var r = com.lanterna.capability.ModCapabilities.get(sp).orElse(null);
                if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp);
                com.lanterna.power.RingPowers.setCharge(sp, r, r.maxCharge()); }));
            at(10, () -> server(sp -> com.lanterna.construct.Constructs.cast(sp, l[1])));
            at(Integer.parseInt(l[2]), () -> shot("c_" + l[1]));
            at(1, () -> { var e = mc.level.getEntity(CAM.get()); if (e != null) mc.setCameraEntity(e); });
            at(3, () -> shot("c_" + l[1] + "_lado"));
            at(1, () -> camLateral(false));
            at(20, () -> server(sp -> {
                StringBuilder b = new StringBuilder();
                for (var z : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class, sp.getBoundingBox().inflate(40)))
                    b.append(String.format("%.0f", 400 - z.getHealth())).append(z.hasEffect(com.lanterna.construct.ModEfeitos.PAVOR.get()) ? "P" : "")
                            .append(z.hasEffect(com.lanterna.construct.ModEfeitos.ENCANTO.get()) ? "E" : "").append(z.isOnFire() ? "F" : "")
                            .append(z.hasEffect(net.minecraft.world.effect.MobEffects.WITHER) ? "W" : "").append(' ');
                glog(l[1] + " (" + l[0] + "): dano nos alvos [" + b.toString().trim() + "] jogador em " + sp.blockPosition().toShortString() + " vida " + sp.getHealth());
                com.lanterna.construct.Constructs.release(sp, null);
            }));
            at(60, () -> {});
        }
        // ---- laser novo ----
        at(5, () -> server(sp -> { sp.teleportTo(sp.serverLevel(), 900.5, -60, 900.5, 0, 6); anelDe(sp, com.lanterna.corps.BuiltinCorps.GREEN); alvos(sp, 1, 9); }));
        at(20, () -> server(sp -> { var r = com.lanterna.capability.ModCapabilities.get(sp).orElse(null); if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp);
            com.lanterna.power.RingPowers.setCharge(sp, r, r.maxCharge()); com.lanterna.construct.Constructs.cast(sp, "laser"); }));
        at(2, () -> camLateral(true));
        at(14, () -> shot("c_laser_3a"));
        at(1, () -> { var e = mc.level.getEntity(CAM.get()); if (e != null) mc.setCameraEntity(e); });
        at(3, () -> shot("c_laser_lado"));
        at(1, () -> camLateral(false));
        at(5, () -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        at(10, () -> shot("c_laser_1a"));
        at(5, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        at(10, () -> shot("c_laser_frente"));
        at(5, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); server(sp -> com.lanterna.construct.Constructs.release(sp, null)); });
        // ---- polimento: punho, martelo, escudo, lâminas, gancho ----
        at(5, () -> server(sp -> com.lanterna.construct.Affinity.add(sp, 30000)));
        String[][] velhos = {{"punho", "2"}, {"martelo", "9"}, {"martelo", "13"}, {"escudo", "10"}, {"lamina", "10"}, {"rajada", "1"}, {"gancho", "1"}, {"mao", "6"}};
        for (String[] v : velhos) {
            at(2, () -> camLateral(true));
            at(20, () -> server(sp -> { sp.teleportTo(sp.serverLevel(), 900.5, -60, 900.5, 0, 12); alvos(sp, 3, 8);
                var r = com.lanterna.capability.ModCapabilities.get(sp).orElse(null); com.lanterna.power.RingPowers.setCharge(sp, r, r.maxCharge());
                com.lanterna.construct.Constructs.cast(sp, v[0]); }));
            at(Integer.parseInt(v[1]), () -> { var e = mc.level.getEntity(CAM.get()); if (e != null) mc.setCameraEntity(e); });
            at(1, () -> shot("c_" + v[0] + "_" + v[1] + "_lado"));
            at(1, () -> camLateral(false));
            at(60, () -> {});
        }
        // ---- Pavor trava construtos ----
        at(5, () -> server(sp -> { sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.lanterna.construct.ModEfeitos.PAVOR.get(), 200, 0));
            for (var z : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class, sp.getBoundingBox().inflate(40))) z.discard();
            var r = com.lanterna.capability.ModCapabilities.get(sp).orElse(null);
            int antes = r.charge();
            com.lanterna.construct.Constructs.cast(sp, "punho");
            glog("com Pavor: carga antes=" + antes + " depois=" + r.charge() + " (igual = travou)"); }));
        at(30, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); });
        at(20, () -> shot("c_pavor_tela"));
        at(20, () -> { for (String l : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", l); LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    private static void sceneFist() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { cmd("gamemode survival"); cmd("time set 6000"); cmd("lantern reset"); cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5 0 5"); });
        at(40, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern choose lanterna:green")));
        waitFor(() -> com.lanterna.client.ClientRingData.hasRing, 400);
        for (int k = 0; k < 6; k++) at(20, () -> { com.lanterna.client.flight.Autopilot.clear(); cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5 0 5"); });
        at(10, () -> server(sp -> { com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); }); }));
        at(10, () -> camLateral(true));
        at(5, () -> { var e = mc.level.getEntity(CAM.get()); if (e != null) mc.setCameraEntity(e); });
        at(5, () -> mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN));
        String[][] q = {{"punho", "2"}, {"rajada", "1"}, {"martelo", "8"}, {"martelo", "13"}, {"lamina", "8"}, {"escudo", "8"}};
        at(5, () -> server(sp -> { com.lanterna.construct.Affinity.add(sp, 30000); alvos(sp, 3, 10); }));
        for (String[] x : q) {
            at(30, () -> server(sp -> { var r = com.lanterna.capability.ModCapabilities.get(sp).orElse(null); com.lanterna.power.RingPowers.setCharge(sp, r, r.maxCharge());
                com.lanterna.construct.Constructs.cast(sp, x[0]); }));
            at(Integer.parseInt(x[1]), () -> shot("f_" + x[0] + x[1]));
        }
        at(20, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** Porta Estelar: linha dos Guardiões, tela de destinos e a viagem animada até Oa. */
    private static boolean hurtHook;
    private static void sceneReceber() {
        Minecraft mc = Minecraft.getInstance();
        if (!hurtHook) { hurtHook = true; net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.entity.living.LivingHurtEvent e) -> {
            if (e.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp) glog("DANO " + e.getSource().getMsgId() + " " + e.getAmount() + " dim=" + sp.level().dimension().location()
                    + " y=" + (int) sp.getY() + " auto=" + com.lanterna.client.flight.Autopilot.phase() + " hp=" + sp.getHealth()); }); }
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { cmd("gamemode survival"); cmd("difficulty normal"); cmd("lantern reset"); cmd("clear @s"); cmd("time set 6000"); cmd("weather clear");
            cmd("execute in minecraft:overworld run tp @s 300.5 120 300.5 0 0"); });
        at(60, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern choose lanterna:green")));
        for (int i = 0; i < 90; i++) {
            final int k = i;
            at(40, () -> {
                var p = mc.player; if (p == null) return;
                glog("t=" + k * 2 + "s dim=" + p.level().dimension().location().getPath() + " y=" + (int) p.getY() + " hp=" + p.getHealth()
                    + " auto=" + com.lanterna.client.flight.Autopilot.phase() + " fly=" + com.lanterna.client.ClientRingData.flight + " on=" + com.lanterna.client.ClientRingData.active
                    + " carga=" + com.lanterna.client.ClientRingData.charge + " scr=" + (mc.screen == null ? "-" : mc.screen.getClass().getSimpleName()) + " cut=" + com.lanterna.client.ClientCutscene.active());
                if (k == 12 || k == 30) shot("receber_" + k);
            });
        }
        at(20, () -> shot("receber_fim"));
        at(10, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.network.OpenLanternMenuPacket()));
        at(30, () -> shot("tela_k"));
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }

    private static void sceneV22() {
        Minecraft mc = Minecraft.getInstance();
        if (!hurtHook) { hurtHook = true; net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.entity.living.LivingHurtEvent e) -> {
            if (e.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp) glog("DANO " + e.getSource().getMsgId() + " " + e.getAmount() + " dim=" + sp.level().dimension().location()
                    + " y=" + (int) sp.getY() + " auto=" + com.lanterna.client.flight.Autopilot.phase()); }); }
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            cmd("gamemode survival"); cmd("difficulty normal"); cmd("lantern reset"); cmd("clear @s"); cmd("time set 6000"); cmd("weather clear");
            cmd("execute in minecraft:overworld run tp @s 300.5 -60 300.5 0 0"); });
        at(40, () -> cmd("fill 296 -44 296 304 -42 304 minecraft:stone"));
        at(20, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern choose lanterna:green")));
        waitFor(() -> com.lanterna.client.flight.Autopilot.phase() == com.lanterna.client.flight.Autopilot.Phase.ASCEND, 900);
        at(1, () -> glog("comecou a subir em " + String.format("%.1f %.1f %.1f", mc.player.getX(), mc.player.getY(), mc.player.getZ())));
        at(30, () -> { glog("subindo y=" + (int) mc.player.getY()); shot("v22_subindo"); });
        at(60, () -> server(sp -> { int ar = 0; StringBuilder sb = new StringBuilder();
            for (int x = 296; x <= 304; x++) for (int y = -44; y <= -42; y++) for (int z = 296; z <= 304; z++)
                if (sp.serverLevel().getBlockState(new net.minecraft.core.BlockPos(x, y, z)).isAir()) { ar++; if (ar < 12) sb.append(x).append(",").append(y).append(",").append(z).append(" "); }
            glog("teto: blocos quebrados=" + ar + " [" + sb + "] y=" + (int) sp.getY()); }));
        waitFor(() -> mc.level.dimension().location().getPath().equals("oa") && !com.lanterna.client.flight.Autopilot.active() && mc.screen == null, 3000);
        at(60, () -> { glog("chegou y=" + (int) mc.player.getY() + " hp=" + mc.player.getHealth() + "/" + mc.player.getMaxHealth()); shot("v22_missao"); });
        at(10, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.network.OpenLanternMenuPacket()));
        at(30, () -> shot("v22_tela_k"));
        at(5, () -> { mc.player.closeContainer(); com.lanterna.client.visual.PerfilScreen.abrir(com.lanterna.client.visual.PerfilScreen.Aba.ESTATISTICAS); });
        at(40, () -> shot("v22_estatisticas"));
        at(5, () -> com.lanterna.client.visual.PerfilScreen.abrir(com.lanterna.client.visual.PerfilScreen.Aba.VISUAL));
        at(5, () -> ((com.lanterna.client.visual.PerfilScreen) mc.screen).escolher("a", 3));
        at(30, () -> shot("v22_visual_a"));
        at(5, () -> mc.setScreen(null));
        at(5, () -> { camera(CameraType.THIRD_PERSON_FRONT); mc.options.hideGui = true; });
        at(30, () -> shot("v22_traje_a"));
        for (String v : new String[]{"b", "padrao"}) {
            at(5, () -> { var sc = new com.lanterna.client.visual.PerfilScreen(com.lanterna.client.visual.PerfilScreen.Aba.VISUAL); mc.setScreen(sc); sc.escolher(v, 0); mc.setScreen(null); });
            at(30, () -> shot("v22_traje_" + v));
        }
        at(5, () -> server(sp -> glog("visual servidor=" + com.lanterna.visual.Visual.traje(sp) + " mascara=" + com.lanterna.visual.Visual.mascara(sp))));
        at(5, () -> { camera(CameraType.FIRST_PERSON); mc.options.hideGui = false; });
        // ---- voo de combate ----
        at(5, () -> { look(0, 0); if (!com.lanterna.client.ClientRingData.flight) com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.network.ToggleFlightPacket()); });
        at(20, () -> { cmd("tp @s ~ ~25 ~"); });
        at(20, () -> hold(mc.options.keyUp, true));
        at(10, () -> glog("W 10t vel=" + String.format("%.2f", com.lanterna.client.flight.ClientFlight.localSpeed() * 20) + " b/s"));
        at(30, () -> glog("W 40t vel=" + String.format("%.2f", com.lanterna.client.flight.ClientFlight.localSpeed() * 20) + " b/s"));
        at(1, () -> hold(mc.options.keyUp, false));
        at(10, () -> glog("solto 10t vel=" + String.format("%.2f", com.lanterna.client.flight.ClientFlight.localSpeed() * 20) + " b/s"));
        at(5, () -> { hold(mc.options.keyLeft, true); });
        at(15, () -> { glog("A 15t vel=" + String.format("%.2f", com.lanterna.client.flight.ClientFlight.localSpeed() * 20) + " b/s"); hold(mc.options.keyLeft, false); });
        at(5, () -> { hold(mc.options.keyUp, true); hold(mc.options.keySprint, true); });
        at(60, () -> glog("Ctrl+W 60t vel=" + String.format("%.2f", com.lanterna.client.flight.ClientFlight.localSpeed() * 20) + " b/s"));
        at(1, () -> { hold(mc.options.keyUp, false); hold(mc.options.keySprint, false); });
        at(40, () -> glog("parado vel=" + String.format("%.2f", com.lanterna.client.flight.ClientFlight.localSpeed() * 20) + " b/s"));
        // ---- nave pirata x laser e punho ----
        int[] nave = new int[1];
        at(5, () -> server(sp -> {
            var n = com.lanterna.naves.NaveEntity.create(sp.serverLevel(), com.lanterna.naves.NaveTipo.NAVE_PIRATA, "1");
            n.moveTo(sp.getX(), sp.getY() - 1, sp.getZ() + 22, 0, 0);
            sp.serverLevel().addFreshEntity(n); nave[0] = n.getId();
            var r = com.lanterna.capability.ModCapabilities.get(sp).orElse(null); com.lanterna.power.RingPowers.setCharge(sp, r, r.maxCharge());
            com.lanterna.construct.Affinity.add(sp, 30000);
            glog("nave hp=" + n.hp());
        }));
        Runnable mira = () -> { var e = mc.level.getEntity(nave[0]); if (e == null) return;
            var d = e.position().add(0, 2.5, 0).subtract(mc.player.getEyePosition());
            look((float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)))); };
        at(30, () -> { mira.run(); server(sp -> { var e = sp.serverLevel().getEntity(nave[0]); glog("nave y=" + (e == null ? "?" : (int) e.getY()) + " jogador y=" + (int) sp.getY()); }); });
        at(5, () -> { mira.run(); server(sp -> com.lanterna.construct.Constructs.cast(sp, "laser")); });
        for (int i = 0; i < 16; i++) at(5, mira);
        at(1, () -> shot("v22_laser_nave"));
        at(5, () -> server(sp -> { com.lanterna.construct.Constructs.release(sp, null);
            var e = sp.serverLevel().getEntity(nave[0]); glog("depois do laser hp=" + (e instanceof com.lanterna.naves.NaveEntity n ? n.hp() : -1)); }));
        at(20, () -> { mira.run(); server(sp -> { var r = com.lanterna.capability.ModCapabilities.get(sp).orElse(null); com.lanterna.power.RingPowers.setCharge(sp, r, r.maxCharge());
            com.lanterna.construct.Constructs.cast(sp, "punho"); }); });
        at(30, () -> server(sp -> { var e = sp.serverLevel().getEntity(nave[0]); glog("depois do punho hp=" + (e instanceof com.lanterna.naves.NaveEntity n ? n.hp() + " vivo=" + n.isAlive() : "sumiu")); }));
        // ---- galeria dos trajes em suportes de armadura ----
        at(10, () -> server(sp -> { com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); }); }));
        at(10, () -> { cmd("execute in minecraft:overworld run tp @s 320.5 -60 330.5 0 8"); cmd("time set 6000"); });
        waitFor(() -> mc.level.dimension().location().getPath().equals("overworld") && mc.screen == null, 600);
        at(20, () -> cmd("fill 310 -60 326 331 -55 345 minecraft:air"));
        for (String v : new String[]{"a", "b"}) {
            at(30, () -> server(sp -> {
                for (var e : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class, sp.getBoundingBox().inflate(30))) e.discard();
                String[] tr = com.lanterna.armor.ModTrajes.TROPAS;
                for (int i = 0; i < tr.length; i++) {
                    var st = new net.minecraft.world.entity.decoration.ArmorStand(sp.serverLevel(), 320.5 + (i - 4) * 1.6, -60, 337.5);
                    st.setYRot(180); st.setYBodyRot(180); st.setYHeadRot(180);
                    for (var slot : new net.minecraft.world.entity.EquipmentSlot[]{net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
                            net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET})
                        st.setItemSlot(slot, new net.minecraft.world.item.ItemStack(com.lanterna.armor.ModTrajes.peca(tr[i], v, slot)));
                    st.setNoGravity(true);
                    sp.serverLevel().addFreshEntity(st);
                }
                sp.teleportTo(320.5, -60, 330.0); sp.setYRot(0); sp.setXRot(6);
            }));
            at(5, () -> { look(0, 6); mc.options.hideGui = true; });
            at(40, () -> shot("v22_galeria_" + v));
        }
        at(5, () -> mc.options.hideGui = false);
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }

    private static void sceneTeto() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { cmd("gamemode survival"); cmd("lantern reset"); cmd("execute in minecraft:overworld run tp @s 520.5 -60 520.5 0 0"); });
        at(30, () -> { cmd("fill 510 -59 510 530 -50 530 minecraft:air"); });
        at(10, () -> { cmd("fill 516 -55 516 524 -53 524 minecraft:stone"); });
        at(10, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring green")));
        at(20, () -> com.lanterna.client.flight.Autopilot.start(com.lanterna.client.flight.Destinations.byId("oa")));
        for (int i = 0; i < 30; i++) at(5, () -> {
            var p = mc.player;
            int ar = 0; for (int x = 516; x <= 524; x++) for (int y = -55; y <= -53; y++) for (int z = 516; z <= 524; z++)
                if (mc.level.getBlockState(new net.minecraft.core.BlockPos(x, y, z)).isAir()) ar++;
            glog("y=" + String.format("%.2f", p.getY()) + " ar=" + ar + " vcol=" + p.verticalCollision + " fase=" + com.lanterna.client.flight.Autopilot.phase() + " voo=" + com.lanterna.client.ClientRingData.flight + " hp=" + p.getHealth());
        });
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }

    private static void sceneTeto2() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { cmd("gamemode survival"); cmd("lantern reset"); cmd("execute in minecraft:overworld run tp @s 620.5 -60 620.5 0 0"); });
        at(30, () -> { cmd("fill 610 -59 610 630 -40 630 minecraft:air"); });
        at(10, () -> { cmd("fill 616 -50 616 624 -48 624 minecraft:stone"); });
        at(10, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern choose lanterna:green")));
        for (int i = 0; i < 40; i++) at(5, () -> {
            var p = mc.player;
            int ar = 0; for (int x = 616; x <= 624; x++) for (int y = -50; y <= -48; y++) for (int z = 616; z <= 624; z++)
                if (mc.level.getBlockState(new net.minecraft.core.BlockPos(x, y, z)).isAir()) ar++;
            glog("y=" + String.format("%.2f", p.getY()) + " ar=" + ar + " vcol=" + p.verticalCollision + " fase=" + com.lanterna.client.flight.Autopilot.phase() + " voo=" + com.lanterna.client.ClientRingData.flight + " hp=" + p.getHealth());
        });
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }

    private static void sceneCabecas() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { cmd("gamemode creative"); cmd("time set 6000"); cmd("weather clear"); cmd("execute in minecraft:overworld run tp @s 720.5 -60 720.5 0 0"); });
        at(30, () -> cmd("fill 705 -60 715 735 -50 735 minecraft:air"));
        for (String v : new String[]{"padrao", "a", "b"}) {
            at(30, () -> server(sp -> {
                for (var e : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class, sp.getBoundingBox().inflate(30))) e.discard();
                String[] tr = com.lanterna.armor.ModTrajes.TROPAS;
                for (int i = 0; i < tr.length; i++) {
                    var st = new net.minecraft.world.entity.decoration.ArmorStand(sp.serverLevel(), 720.5 + (i - 4) * 1.05, -60, 723.2);
                    st.setYRot(180); st.setYBodyRot(180); st.setYHeadRot(180);
                    for (var slot : new net.minecraft.world.entity.EquipmentSlot[]{net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST}) {
                        var item = v.equals("padrao") ? com.lanterna.armor.ModArmorItems.pieceFor(tr[i], slot) : com.lanterna.armor.ModTrajes.peca(tr[i], v, slot);
                        st.setItemSlot(slot, new net.minecraft.world.item.ItemStack(item));
                    }
                    st.setNoGravity(true); st.setInvisible(false);
                    sp.serverLevel().addFreshEntity(st);
                }
                sp.teleportTo(720.5, -59.3, 719.6); sp.setYRot(0); sp.setXRot(14);
            }));
            at(5, () -> { look(0, 14); mc.options.hideGui = true; });
            at(40, () -> shot("cab_" + v));
        }
        at(10, () -> { mc.options.hideGui = false; LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    private static void sceneV23() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            cmd("gamemode creative"); cmd("time set 6000"); cmd("weather clear"); cmd("lantern reset"); });
        at(10, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring green")));
        at(10, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern level 35")));
        // ---- Palácio: moradores ----
        at(10, () -> cmd("execute in lanterna:oa run tp @s 0 172 -440"));
        waitFor(() -> mc.level.dimension().location().getPath().equals("oa") && mc.screen == null, 900);
        at(20, () -> server(sp -> { var w = com.lanterna.lore.LoreWorldData.get(sp.server); glog("palacio construido=" + w.siteBuilt("oa:palacio") + " cidade=" + w.siteBuilt("oa:cidade2")); }));
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 6000);
        at(200, () -> server(sp -> { int n = 0; for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(120)))
                if (e.funcao().startsWith("capitao_")) n++; glog("capitaes perto=" + n); }));
        at(10, () -> server(sp -> { int n = 0; for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(120)))
                if (e.funcao().equals("capitao_comando")) { e.discard(); n++; } glog("capita qiri removida=" + n); }));
        at(800, () -> server(sp -> { int n = 0; for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(120)))
                if (e.funcao().equals("capitao_comando")) { n++; glog("qiri de volta em " + e.blockPosition()); } glog("qiri vivas=" + n); }));
        // ---- Cidade ----
        at(10, () -> cmd("execute in lanterna:oa run tp @s 0 120 -150"));
        at(700, () -> server(sp -> { glog("altura estimada da cidade=" + com.lanterna.cidade.Moradores.alturaCidade(sp.serverLevel(), com.lanterna.cidade.Cidade.CENTRO));
            for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(100, 80, 100)))
                if (!e.funcao().isEmpty()) glog("  npc " + e.funcao() + " em " + e.blockPosition()); }));
        // ---- uniforme sem a segunda camada da skin ----
        at(10, () -> { cmd("gamemode survival"); cmd("execute in lanterna:oa run tp @s 30 120 -150"); });
        at(60, () -> { mc.options.hideGui = false; shot("v23_hud"); });
        at(10, () -> server(sp -> { com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); }); }));
        at(80, () -> { camera(CameraType.THIRD_PERSON_FRONT); mc.options.hideGui = true; look(0, 0); });
        for (String v : new String[]{"padrao", "a", "b"}) {
            at(5, () -> { var sc = new com.lanterna.client.visual.PerfilScreen(com.lanterna.client.visual.PerfilScreen.Aba.VISUAL); mc.setScreen(sc); sc.escolher(v, 0); mc.setScreen(null); });
            at(40, () -> shot("v23_rosto_" + v));
        }
        at(5, () -> { camera(CameraType.FIRST_PERSON); mc.options.hideGui = false; });
        // ---- hiperpropulsão no planeta ----
        at(5, () -> { cmd("execute in lanterna:oa run tp @s 0 160 -150"); look(0, 0); });
        at(20, () -> { if (!com.lanterna.client.ClientRingData.flight) com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.network.ToggleFlightPacket()); });
        at(40, () -> { look(0, 0); hold(mc.options.keyUp, true); hold(mc.options.keySprint, true); glog("voo=" + com.lanterna.client.ClientRingData.flight + " tela=" + mc.screen); });
        for (int i = 1; i <= 8; i++) { int k = i; at(20, () -> glog("Ctrl+W " + k + "s vel=" + String.format("%.1f", com.lanterna.client.flight.ClientFlight.localSpeed() * 20) + " hiper=" + com.lanterna.client.flight.ClientFlight.hyperOn())); }
        at(1, () -> { camera(CameraType.THIRD_PERSON_BACK); });
        at(3, () -> shot("v23_hiper"));
        at(1, () -> camera(CameraType.FIRST_PERSON));
        at(1, () -> { hold(mc.options.keyUp, false); hold(mc.options.keySprint, false); });
        at(30, () -> glog("soltou vel=" + String.format("%.1f", com.lanterna.client.flight.ClientFlight.localSpeed() * 20) + " hiper=" + com.lanterna.client.flight.ClientFlight.hyperOn()));
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }

    private static void sceneV24b() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { cmd("gamemode creative"); cmd("execute in lanterna:oa run tp @s 0 120 20"); });
        waitFor(() -> mc.level.dimension().location().getPath().equals("oa") && mc.screen == null, 900);
        Runnable conta = () -> server(sp -> { int toran = 0, guard = 0;
            for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, new net.minecraft.world.phys.AABB(-60, -64, -60, 60, 320, 60))) {
                if (e.role().equals("instrutor")) { toran++; glog("  instrutor em " + e.blockPosition() + " vivo=" + e.isAlive()); } if (e.role().equals("guardiao")) guard++; }
            glog("base de Oa: instrutores=" + toran + " guardioes=" + guard + " hub construido=" + com.lanterna.lore.LoreWorldData.get(sp.server).siteBuilt("oa:hub")); });
        at(60, conta);
        at(300, conta);
        at(700, conta);
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }

    private static void sceneV24c() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { cmd("gamemode survival"); cmd("time set 6000"); cmd("execute in minecraft:overworld run tp @s 320.5 -60 330.5 0 0"); });
        for (String t : new String[]{"white", "yellow", "green"}) for (String v : new String[]{"padrao", "a"}) {
            at(10, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring " + t)));
            at(5, () -> cmd("clear @s"));
            at(10, () -> { var sc = new com.lanterna.client.visual.PerfilScreen(com.lanterna.client.visual.PerfilScreen.Aba.VISUAL); mc.setScreen(sc); sc.escolher(v, 0); mc.setScreen(null);
                camera(CameraType.FIRST_PERSON); mc.options.hideGui = false; mc.player.getInventory().selected = 8; look(0, 10); });
            at(40, () -> shot("v24c_" + t + "_" + v));
        }
        at(5, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.network.TogglePowerPacket()));
        at(40, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.network.TogglePowerPacket()));
        at(11, () -> shot("v24c_ligando"));
        at(10, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    private static void sceneAguaVelha() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { cmd("gamemode spectator"); cmd("execute in lanterna:oa run tp @s 0 190 -440"); });
        waitFor(() -> mc.level.dimension().location().getPath().equals("oa") && mc.screen == null, 900);
        Object[][] zonas = {{"palacio", 0, -470, 90, 140, 200}, {"cidade", 0, -150, 75, 30, 110}};
        for (Object[] z : zonas) {
            at(10, () -> cmd("execute in lanterna:oa run tp @s " + z[1] + " " + ((int) z[5] + 20) + " " + z[2]));
            at(300, () -> server(sp -> {
                var l = sp.serverLevel(); int cx = (int) z[1], cz = (int) z[2], r = (int) z[3];
                java.util.Map<String, Integer> grupos = new java.util.TreeMap<>();
                var m = new net.minecraft.core.BlockPos.MutableBlockPos();
                for (int x = cx - r; x <= cx + r; x++) for (int zz = cz - r; zz <= cz + r; zz++) for (int y = (int) z[4]; y <= (int) z[5]; y++) {
                    m.set(x, y, zz); var f = l.getFluidState(m);
                    if (!f.isEmpty() && !f.isSource()) grupos.merge((x >> 3 << 3) + "," + (y >> 3 << 3) + "," + (zz >> 3 << 3), 1, Integer::sum);
                }
                glog(z[0] + ": agua corrente em " + grupos);
                if (z[0].equals("palacio")) for (int y = 167; y <= 171; y++) { StringBuilder sb = new StringBuilder("y=" + y + ": ");
                    for (int x = 16; x <= 28; x++) { var st = l.getBlockState(new net.minecraft.core.BlockPos(x, y, -440)); var f = st.getFluidState();
                        String n = st.isAir() ? "." : !f.isEmpty() ? (f.isSource() ? "W" : "w") : st.getBlock().getDescriptionId().replace("block.minecraft.", "").replace("block.lanterna.", "");
                        sb.append(n.length() > 6 ? n.substring(0, 6) : n).append(" "); } glog(sb.toString()); }
                if (z[0].equals("cidade")) for (int y = 50; y <= 58; y++) { StringBuilder sb = new StringBuilder("y=" + y + ": ");
                    for (int zz = -100; zz <= -88; zz++) { var st = l.getBlockState(new net.minecraft.core.BlockPos(10, y, zz)); var f = st.getFluidState();
                        String n = st.isAir() ? "." : !f.isEmpty() ? (f.isSource() ? "W" : "w") : st.getBlock().getDescriptionId().replace("block.minecraft.", "").replace("block.lanterna.", "");
                        sb.append(n.length() > 6 ? n.substring(0, 6) : n).append(" "); } glog(sb.toString()); }
            }));
        }
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }





    private static void sceneArvore() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.renderDistance().set(8);
            cmd("gamerule doDaylightCycle false"); cmd("weather clear"); cmd("gamemode creative"); cmd("gamerule doMobSpawning false"); });
        at(10, () -> cmd("execute in lanterna:oa run tp @s -300 120 0.5"));
        waitFor(() -> mc.level.dimension().location().getPath().equals("oa") && mc.screen == null, 900);
        at(100, () -> cmd("time set 6000"));
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 60000);
        String[] tropas = System.getProperty("lanterna.planetas", "green,yellow,red,orange,blue,indigo,violet").split(",");
        for (String tr : tropas) {
            at(20, () -> { cmd("lantern ring " + tr); });
            at(20, () -> { cmd("lantern source tree all"); cmd("lantern source seal all"); cmd("lantern full"); cmd("lantern affinity 100000"); });
            at(30, () -> server(sp -> { int h = com.lanterna.cidade.CidadeNativa.altura(sp.serverLevel()); sp.teleportTo(sp.serverLevel(), -300.5, h, 0.5, 90f, 10f); }));
            // a roda com os construtos novos
            at(40, () -> { com.lanterna.client.construct.ConstructWheelScreen.pinned = true; mc.setScreen(new com.lanterna.client.construct.ConstructWheelScreen()); });
            at(30, () -> shot("roda_" + tr));
            at(5, () -> { com.lanterna.client.construct.ConstructWheelScreen.pinned = false; mc.setScreen(new com.lanterna.client.fonte.ArvoreScreen()); });
            at(30, () -> shot("arvore_" + tr));
            at(5, () -> mc.setScreen(null));
            for (var t : com.lanterna.construct.ConstructType.values()) {
                if (!t.arvore || !t.corps.equals(tr)) continue;
                at(10, () -> server(sp -> {
                    var l = sp.serverLevel();
                    for (var e : l.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, sp.getBoundingBox().inflate(40), x -> !(x instanceof net.minecraft.world.entity.player.Player))) e.discard();
                    for (var e : l.getEntitiesOfClass(com.lanterna.construct.ConstructEntity.class, sp.getBoundingBox().inflate(60))) e.discard();
                    int h = com.lanterna.cidade.CidadeNativa.altura(l);
                    for (var q : net.minecraft.core.BlockPos.betweenClosed(-318, h - 1, -10, -290, h + 8, 10))
                        if (l.getBlockState(q).is(com.lanterna.construct.ConstructRegistry.CONSTRUCT_BLOCK.get())) l.setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                    sp.teleportTo(l, -300.5, h, 0.5, 90f, 9f);
                    com.lanterna.construct.Constructs.zerarRecargas(sp.getUUID());
                    for (int i = 0; i < 4; i++) {
                        var z = net.minecraft.world.entity.EntityType.HUSK.create(l);
                        z.moveTo(-305.5 - (i % 2) * 2, h, -1.5 + i * 1.3, 270f, 0);
                        z.setNoAi(true);
                        z.setPersistenceRequired();
                        l.addFreshEntity(z);
                    }
                    var r = com.lanterna.capability.ModCapabilities.get(sp).orElse(null);
                    if (r != null) com.lanterna.power.RingPowers.setCharge(sp, r, r.maxCharge());
                }));
                at(10, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); server(sp -> com.lanterna.construct.Constructs.cast(sp, t.id)); });
                // depois de lançar, vira de lado: a câmera mostra o Lanterna e o alvo ao mesmo tempo
                at(2, () -> { mc.player.setYRot(140f); mc.player.setXRot(18f); });
                at(t.id.endsWith("meteoros") || t.id.endsWith("chuva") || t.id.endsWith("aurora") || t.id.endsWith("coracoes") || t.id.endsWith("lagrimas") ? 26 : 9, () -> shot("cons_" + t.id));
                at(30, () -> server(sp -> {
                    float perdido = 0; int n = 0;
                    for (var e : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Husk.class, sp.getBoundingBox().inflate(30))) { perdido += e.getMaxHealth() - e.getHealth(); n++; }
                    int cons = sp.serverLevel().getEntitiesOfClass(com.lanterna.construct.ConstructEntity.class, sp.getBoundingBox().inflate(60)).size();
                    glog(t.id + ": dano=" + Math.round(perdido) + " mortos=" + (4 - n) + " construtos=" + cons + " vida=" + Math.round(sp.getHealth()));
                }));
            }
            at(5, () -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        }
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }

    private static void sceneChefes() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.renderDistance().set(10);
            cmd("gamerule doDaylightCycle false"); cmd("gamemode creative"); cmd("lantern ring green"); cmd("lantern affinity 100000"); });
        // o evento da Bateria em Oa
        at(10, () -> cmd("execute in lanterna:oa run tp @s -388 120 10"));
        waitFor(() -> mc.level.dimension().location().getPath().equals("oa") && mc.screen == null, 900);
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 60000);
        at(20, () -> server(sp -> { int h = com.lanterna.cidade.CidadeNativa.altura(sp.serverLevel()); sp.teleportTo(sp.serverLevel(), -387.5, h + 6, 2.5, 180f, 20f); }));
        at(20, () -> { cmd("time set 6000"); cmd("lantern source event"); });
        at(80, () -> shot("evento_onda"));
        at(5, () -> server(sp -> glog("evento ativo=" + com.lanterna.fonte.BateriaEnfraquece.ativo() + " recarga=" + com.lanterna.fonte.BateriaEnfraquece.recarga(sp))));
        for (int i = 0; i < 6; i++) at(60, () -> { cmd("kill @e[type=lanterna:lanterna_npc,distance=..80]"); });
        at(60, () -> server(sp -> glog("evento depois ativo=" + com.lanterna.fonte.BateriaEnfraquece.ativo() + " recarga=" + com.lanterna.fonte.BateriaEnfraquece.recarga(sp) + " essencia=" + com.lanterna.fonte.FonteDados.essencia(sp))));
        String[] tropas = System.getProperty("lanterna.planetas", "green,yellow,red,orange,blue,indigo,violet").split(",");
        for (String tr : tropas) {
            at(20, () -> cmd("lantern ring " + tr));
            at(20, () -> { cmd("lantern source seal all"); cmd("lantern source tree all"); cmd("lantern source boss"); });
            at(20, () -> cmd("lantern source go"));
            waitFor(() -> mc.level.dimension().location().getPath().startsWith("fonte_") && mc.screen == null, 900);
            at(60, () -> {});
            waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 60000);
            at(40, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 0.5, 112, -14.5, 180f, 35f)));
            at(40, () -> shot("salas_" + tr));
            at(10, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 0.5, 101, com.lanterna.fonte.FonteMundo.ILHA.getZ() - 8 + 0.5, 0f, 10f)));
            at(40, () -> server(sp -> {
                var pos = com.lanterna.fonte.FonteMundo.ILHA.above();
                var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false);
                net.minecraftforge.common.ForgeHooks.onRightClickBlock(sp, net.minecraft.world.InteractionHand.MAIN_HAND, pos, hit);
            }));
            at(10, () -> { cmd("gamemode survival"); cmd("effect give @s resistance 600 4 true"); cmd("effect give @s regeneration 600 4 true"); });
            at(20, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); });
            at(60, () -> shot("chefe_" + tr));
            at(140, () -> server(sp -> {
                var bs = sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.boss.ChefeFonte.class, sp.getBoundingBox().inflate(80));
                for (var b : bs) { b.setHealth(b.getMaxHealth() * 0.45f); glog(tr + " chefe=" + b.bossId() + " vida=" + Math.round(b.getHealth()) + "/" + Math.round(b.getMaxHealth())); }
                if (bs.isEmpty()) glog(tr + " chefe=NENHUM");
            }));
            at(100, () -> shot("chefe2_" + tr));
            at(10, () -> server(sp -> {
                for (var b : sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.boss.ChefeFonte.class, sp.getBoundingBox().inflate(80)))
                    b.hurt(sp.damageSources().playerAttack(sp), 100000f);
            }));
            at(40, () -> server(sp -> glog(tr + " coracao=" + com.lanterna.lore.entity.boss.ChefeFonte.temCoracao(sp) + " essencia=" + com.lanterna.fonte.FonteDados.essencia(sp) + " vida=" + Math.round(sp.getHealth()))));
            at(10, () -> { cmd("gamemode creative"); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); cmd("kill @e[type=!player,distance=..120,type=!lanterna:alvo_treino]"); });
        }
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }

    private static void sceneForca() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.renderDistance().set(8);
            cmd("gamerule doDaylightCycle false"); cmd("gamemode creative"); cmd("lantern ring green"); });
        at(20, () -> cmd("lantern max"));
        at(20, () -> server(sp -> { var r = com.lanterna.capability.ModCapabilities.get(sp).orElse(null); var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            glog("maximo: nivel_xp=" + (d == null ? -1 : d.xp()) + " afinidade=" + com.lanterna.construct.Affinity.points(com.lanterna.power.EquipmentHelper.ring(sp))
                + " carga=" + (r == null ? -1 : r.charge()) + "/" + (r == null ? -1 : r.maxCharge()) + " sobrecarga=" + com.lanterna.fonte.FonteDados.sobrecarga(sp)
                + " essencia=" + com.lanterna.fonte.FonteDados.essencia(sp) + " nos=" + com.lanterna.fonte.FonteDados.arvore(sp).size() + " coracao=" + com.lanterna.lore.entity.boss.ChefeFonte.temCoracao(sp)); }));
        at(10, () -> cmd("lantern source boss"));
        at(10, () -> cmd("lantern source go island"));
        waitFor(() -> mc.level.dimension().location().getPath().startsWith("fonte_") && mc.screen == null, 900);
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 60000);
        at(40, () -> server(sp -> {
            var pos = com.lanterna.fonte.FonteMundo.ILHA.above();
            var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false);
            net.minecraftforge.common.ForgeHooks.onRightClickBlock(sp, net.minecraft.world.InteractionHand.MAIN_HAND, pos, hit);
        }));
        // sem armadura, sem resistência: mede cada golpe e devolve a vida
        at(10, () -> { cmd("gamemode survival"); cmd("effect clear @s"); cmd("clear @s"); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); });
        float[] ultima = {-1};
        int[] mortes = {0};
        for (int i = 0; i < 160; i++) {
            final int k = i;
            if (i == 80) at(1, () -> server(sp -> { for (var b : sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.boss.ChefeFonte.class, sp.getBoundingBox().inflate(80))) b.setHealth(b.getMaxHealth() * 0.45f); glog("--- fase 2 ---"); }));
            at(10, () -> server(sp -> {
                if (sp.isDeadOrDying()) { mortes[0]++; glog("MORREU t=" + k); return; }
                float h = sp.getHealth();
                if (ultima[0] > 0 && h < ultima[0] - 0.5f) { var src = sp.getLastDamageSource(); glog("t=" + (k / 2) + "s golpe=" + Math.round((ultima[0] - h) * 10) / 10f + " de " + Math.round(sp.getMaxHealth()) + " por=" + (src == null ? "?" : src.getMsgId() + "/" + (src.getDirectEntity() == null ? "-" : src.getDirectEntity().getType().getDescriptionId()))); }
                sp.setHealth(sp.getMaxHealth());
                ultima[0] = sp.getMaxHealth();
                var bs = sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.boss.ChefeFonte.class, sp.getBoundingBox().inflate(80));
                if (!bs.isEmpty() && sp.distanceTo(bs.get(0)) > 10) sp.teleportTo(bs.get(0).getX() + 6, bs.get(0).getY(), bs.get(0).getZ());
            }));
            if (i == 40 || i == 120) at(1, () -> shot("forca_" + k));
        }
        at(10, () -> { glog("mortes=" + mortes[0]); for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }

    private static final int LENTO = Integer.getInteger("lanterna.lento", 8);
    private static boolean gravando;

    private static void relogio(int fator) {
        com.lanterna.Lento.FATOR = fator;
        try {
            var f = Minecraft.class.getDeclaredField("timer"); f.setAccessible(true);
            Object timer = f.get(Minecraft.getInstance());
            var ms = timer.getClass().getDeclaredField("msPerTick"); ms.setAccessible(true);
            ms.setFloat(timer, 50f * fator);
        } catch (Exception e) { LanternaMod.LOGGER.error("lento", e); }
    }

    /** Começa um take: câmera lenta ligada (o vídeo depois é acelerado de volta). */
    private static void take(String nome) {
        if (gravando) corteAgora();
        relogio(LENTO);
        gravando = true;
        LanternaMod.LOGGER.info("TAKE {} {} fps={}", nome, System.currentTimeMillis(), Minecraft.getInstance().getFps());
    }

    private static void corteAgora() {
        LanternaMod.LOGGER.info("CORTE {}", System.currentTimeMillis());
        gravando = false;
        relogio(1);
    }

    private static void corte() { at(1, () -> { if (gravando) corteAgora(); }); }

    /** Caminho de câmera suave: o jogador (a câmera) vai de a até b em "ticks", com aceleração e freio. a/b = {x, y, z, yaw, pitch}. */
    private static void trajeto(int ticks, java.util.function.Supplier<double[]> fa, java.util.function.Supplier<double[]> fb) {
        Minecraft mc = Minecraft.getInstance();
        for (int k = 0; k <= ticks; k++) {
            final double t0 = (double) k / ticks, t = t0 * t0 * (3 - 2 * t0);
            at(1, () -> {
                double[] a = fa.get(), b = fb.get();
                var p = mc.player;
                p.getAbilities().flying = true;
                p.setDeltaMovement(0, 0, 0);
                p.setPos(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t);
                p.setYRot((float) (a[3] + (b[3] - a[3]) * t));
                p.setXRot((float) (a[4] + (b[4] - a[4]) * t));
                p.setYHeadRot(p.getYRot());
                p.yBodyRot = p.getYRot();
            });
        }
    }

    private static double[] v(double x, double y, double z, double yaw, double pitch) { return new double[]{x, y, z, yaw, pitch}; }

    /** Cenas para o trailer: cada "TAKE" marca no log o início de um trecho bom para o vídeo (em câmera lenta). */
    private static void sceneTrailer() {
        Minecraft mc = Minecraft.getInstance();
        Runnable voar = () -> server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); }));
        Runnable parar = () -> { mc.options.keyUp.setDown(false); mc.options.keySprint.setDown(false); mc.options.keyJump.setDown(false); };
        Runnable tempo = () -> { cmd("execute in minecraft:overworld run weather clear 1000000"); cmd("time set 1000"); };
        int[] H = {60};
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.renderDistance().set(12);
            mc.options.hideGui = true; mc.options.bobView().set(false);
            cmd("gamerule doDaylightCycle false"); cmd("gamerule doWeatherCycle false"); cmd("gamemode creative"); cmd("gamerule doMobSpawning false");
            cmd("lantern ring green"); cmd("execute in minecraft:overworld run weather clear 1000000"); });
        at(20, () -> { cmd("lantern max"); cmd("effect give @s resistance 99999 4 true"); });
        at(10, () -> cmd("execute in lanterna:oa run tp @s -480 200 -150 0 20"));
        waitFor(() -> mc.level.dimension().location().getPath().equals("oa") && mc.screen == null, 900);
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 60000);
        at(10, tempo);
        at(5, () -> server(sp -> H[0] = com.lanterna.cidade.CidadeNativa.altura(sp.serverLevel())));
        // pré-carrega o caminho do voo
        at(5, () -> cmd("tp @s -480 170 -330 0 25"));
        at(200, () -> {});
        // ---- 1. voo sobre a megacidade de Oa ----
        at(5, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); voar.run(); take("voo_cidade"); });
        at(1, () -> {});
        trajeto(220, () -> v(-480.5, H[0] + 110, -330.5, 0, 22), () -> v(-470.5, H[0] + 45, -90.5, 12, 14));
        corte();
        // ---- 2. a Bateria Central (vista de baixo, recuando) ----
        at(10, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); cmd("tp @s -388 " + (H[0] + 4) + " 14 0 -14"); });
        at(60, () -> take("bateria"));
        at(1, () -> {});
        trajeto(150, () -> v(-387.5, H[0] + 4, 16.5, 0, -16), () -> v(-396.5, H[0] + 12, 0.5, -12, -12));
        corte();
        // ---- 3. construtos novos contra piratas ----
        String[] cons = {"g_canhao", "g_meteoros", "r_chuva", "b_aurora", "v_jardim", "o_vortice", "y_morcegos", "i_raizes"};
        String[] anel = {"green", "green", "red", "blue", "violet", "orange", "yellow", "indigo"};
        for (int i = 0; i < cons.length; i++) {
            final String id = cons[i], an = anel[i];
            at(10, () -> cmd("lantern ring " + an));
            at(10, () -> server(sp -> {
                var l = sp.serverLevel();
                for (var e : l.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, sp.getBoundingBox().inflate(50), x -> !(x instanceof net.minecraft.world.entity.player.Player))) e.discard();
                for (var e : l.getEntitiesOfClass(com.lanterna.construct.ConstructEntity.class, sp.getBoundingBox().inflate(60))) e.discard();
                int h = H[0];
                for (var q : net.minecraft.core.BlockPos.betweenClosed(-325, h - 1, -12, -290, h + 10, 12))
                    if (l.getBlockState(q).is(com.lanterna.construct.ConstructRegistry.CONSTRUCT_BLOCK.get())) l.setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                sp.teleportTo(l, -300.5, h, 0.5, 90f, 10f);
                com.lanterna.construct.Constructs.zerarRecargas(sp.getUUID());
                for (int j = 0; j < 5; j++) {
                    var z = com.lanterna.especies.LanternaEntity.pirata(l, j == 0);
                    z.moveTo(-311.5 - (j % 2) * 2.5, h, -3.5 + j * 1.8, 270f, 0);
                    z.setNoAi(true);
                    var hp = z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                    if (hp != null) hp.setBaseValue(400);
                    z.setHealth(400);
                    l.addFreshEntity(z);
                }
                var r = com.lanterna.capability.ModCapabilities.get(sp).orElse(null);
                if (r != null) { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); com.lanterna.power.RingPowers.setCharge(sp, r, r.maxCharge()); }
            }));
            at(15, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); mc.player.setYRot(90f); mc.player.setXRot(10f); });
            at(2, () -> { take("cons_" + id); server(sp -> com.lanterna.construct.Constructs.cast(sp, id)); });
            at(3, () -> { mc.player.setYRot(130f); mc.player.setXRot(16f); });
            at(id.endsWith("meteoros") || id.endsWith("chuva") || id.endsWith("aurora") ? 70 : 50, () -> {});
            corte();
        }
        // ---- 4. a roda e a Árvore da Luz ----
        at(5, () -> cmd("lantern ring green"));
        at(15, () -> { take("roda"); com.lanterna.client.construct.ConstructWheelScreen.pinned = true; mc.setScreen(new com.lanterna.client.construct.ConstructWheelScreen()); });
        at(50, () -> { take("arvore"); com.lanterna.client.construct.ConstructWheelScreen.pinned = false; mc.setScreen(new com.lanterna.client.fonte.ArvoreScreen()); });
        at(50, () -> mc.setScreen(null));
        corte();
        // ---- 5. a Fonte: aura e voo até a Ilha do Coração ----
        at(5, () -> cmd("lantern source go"));
        waitFor(() -> mc.level.dimension().location().getPath().startsWith("fonte_") && mc.screen == null, 900);
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 60000);
        at(60, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); voar.run(); });
        at(5, () -> {});
        trajeto(1, () -> v(0.5, 102, 6.5, 180, 8), () -> v(0.5, 102, 6.5, 180, 8));
        at(20, () -> take("fonte_aura"));
        at(1, () -> {});
        trajeto(80, () -> v(0.5, 102, 6.5, 180, 8), () -> v(0.5, 104.5, 6.5, 215, 4));
        corte();
        at(10, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); take("fonte_voo"); });
        at(1, () -> {});
        trajeto(160, () -> v(0.5, 118, -45.5, 0, 24), () -> v(0.5, 110, 95.5, 0, 10));
        corte();
        // ---- 6. os chefes ----
        String[] tr = {"green", "red", "violet", "orange"};
        for (String t : tr) {
            at(5, () -> { cmd("lantern ring " + t); cmd("lantern source boss"); });
            at(10, () -> cmd("lantern source go island"));
            waitFor(() -> mc.level.dimension().location().getPath().startsWith("fonte_") && mc.screen == null, 900);
            waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 60000);
            at(40, () -> server(sp -> {
                for (var b : sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.boss.ChefeFonte.class, sp.getBoundingBox().inflate(120))) b.discard();
                var pos = com.lanterna.fonte.FonteMundo.ILHA.above();
                var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false);
                net.minecraftforge.common.ForgeHooks.onRightClickBlock(sp, net.minecraft.world.InteractionHand.MAIN_HAND, pos, hit);
                var il = com.lanterna.fonte.FonteMundo.ILHA;
                sp.teleportTo(sp.serverLevel(), il.getX() - 7.5, il.getY() + 1, il.getZ() - 2.5, -35f, -6f);
            }));
            at(10, () -> { cmd("gamemode survival"); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); });
            at(30, () -> take("chefe_" + t));
            // o Lanterna ataca com construtos enquanto o chefe responde (câmera olhando para o chefe)
            for (int k = 0; k < 6; k++) {
                final int kk = k;
                at(20, () -> server(sp -> {
                    var bs = sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.boss.ChefeFonte.class, sp.getBoundingBox().inflate(80));
                    if (bs.isEmpty()) return;
                    var b = bs.get(0);
                    var d = b.position().add(0, b.getBbHeight() * 0.5, 0).subtract(sp.getEyePosition());
                    float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
                    float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
                    sp.teleportTo(sp.serverLevel(), sp.getX(), sp.getY(), sp.getZ(), yaw, pitch);
                    if (kk % 2 == 0) {
                        com.lanterna.construct.Constructs.zerarRecargas(sp.getUUID());
                        for (var ct : com.lanterna.construct.ConstructType.values()) if (ct.arvore && ct.corps.equals(t) && (ct.id.endsWith("canhao") || ct.id.endsWith("lanca") || ct.id.endsWith("vomito") || ct.id.endsWith("punho") || ct.id.endsWith("moedas") || ct.id.endsWith("flecha"))) {
                            com.lanterna.construct.Constructs.cast(sp, ct.id);
                            break;
                        }
                    }
                    b.setHealth(Math.max(1, b.getHealth() - b.getMaxHealth() * 0.09f));
                }));
            }
            at(1, () -> { take("chefe_morre_" + t); server(sp -> { for (var b : sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.boss.ChefeFonte.class, sp.getBoundingBox().inflate(80))) b.hurt(sp.damageSources().playerAttack(sp), 100000f); }); });
            at(50, () -> cmd("gamemode creative"));
            corte();
        }
        // ---- 7. viagem no espaço ----
        at(10, () -> { cmd("lantern ring green"); cmd("execute in lanterna:space run tp @s 300 -200 300 90 0"); });
        waitFor(() -> mc.level.dimension().location().getPath().equals("space") && mc.screen == null, 600);
        at(80, () -> { com.lanterna.client.flight.Autopilot.clear(); voar.run(); });
        at(10, () -> { mc.player.setXRot(0); mc.player.setYRot(90); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); mc.options.keyUp.setDown(true); mc.options.keySprint.setDown(true); });
        at(60, () -> take("espaco"));
        for (int k = 0; k < 60; k++) at(3, () -> mc.player.setYRot(mc.player.getYRot() + (float) Math.sin(mc.player.tickCount * 0.03) * 0.8f));
        at(1, parar);
        corte();
        // ---- 8. evento: piratas atacam a Bateria ----
        at(10, () -> cmd("execute in lanterna:oa run tp @s -388 120 10"));
        waitFor(() -> mc.level.dimension().location().getPath().equals("oa") && mc.screen == null, 900);
        at(20, tempo);
        at(20, () -> { cmd("gamemode creative"); cmd("lantern source event"); });
        at(60, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); take("evento"); });
        at(1, () -> {});
        trajeto(140, () -> v(-372.5, H[0] + 10, 6.5, 50, 22), () -> v(-404.5, H[0] + 12, 6.5, -45, 26));
        corte();
        // ---- 9. final: a câmera sobe e revela a megacidade ----
        at(5, () -> { cmd("tp @s -440 " + (H[0] + 40) + " 120 180 20"); });
        at(100, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); take("final"); });
        at(1, () -> {});
        trajeto(180, () -> v(-440.5, H[0] + 40, 130.5, 165, 15), () -> v(-470.5, H[0] + 150, 260.5, 180, 32));
        corte();
        at(20, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    private static float k0() { return 0f; }

    /** Combate contra um Lanterna NPC inimigo: o jogador mira no que vê (posição do cliente) e segura o laser. */
    private static void sceneCombate() {
        Minecraft mc = Minecraft.getInstance();
        int[] npcId = {-1};
        int[] cont = {0, 0};
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.renderDistance().set(8);
            cmd("gamerule doDaylightCycle false"); cmd("execute in minecraft:overworld run weather clear 100000"); cmd("lantern ring green"); });
        at(20, () -> { cmd("lantern max"); });
        at(10, () -> cmd("execute in lanterna:oa run tp @s 40 140 60"));
        waitFor(() -> mc.level.dimension().location().getPath().equals("oa") && mc.screen == null, 900);
        at(60, () -> server(sp -> {
            int h = sp.serverLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 40, 60);
            sp.teleportTo(sp.serverLevel(), 40.5, h, 60.5, 0, 0);
        }));
        at(10, () -> { cmd("gamemode survival"); cmd("effect give @s resistance 9999 4 true"); cmd("effect give @s regeneration 9999 4 true"); });
        String[] fases = {"sem_comp", "com_comp"};
        for (String fase : fases) {
            at(10, () -> server(sp -> {
                com.lanterna.combate.Mira.desligada = fase.equals("sem_comp");
                for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(80))) e.discard();
                var e = new com.lanterna.especies.LanternaEntity(com.lanterna.especies.EspeciesEntities.LANTERNA_NPC.get(), sp.serverLevel());
                e.setup(com.lanterna.especies.Especie.paraTropa(com.lanterna.corps.BuiltinCorps.YELLOW, sp.getRandom()), 1, com.lanterna.especies.Especie.Papel.LANTERNA,
                        com.lanterna.corps.BuiltinCorps.YELLOW, "roupa_tropa_yellow", false, false);
                e.moveTo(sp.getX() + 10, sp.getY() + 3, sp.getZ() + 2, 0, 0);
                var hp = e.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                hp.setBaseValue(100000); e.setHealth(100000);
                sp.serverLevel().addFreshEntity(e);
                e.setTarget(sp);
                npcId[0] = e.getId(); cont[0] = 0; cont[1] = 0;
            }));
            at(60, () -> {});
            // 12 s segurando o laser, mirando onde o cliente mostra o NPC
            at(1, () -> construct("laser", true));
            for (int k = 0; k < 240; k++) {
                at(1, () -> {
                    Entity n = mc.level.getEntity(npcId[0]);
                    if (n != null) mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, n.getPosition(mc.getFrameTime()).add(0, n.getBbHeight() * 0.5, 0));
                    server(sp -> {
                        Entity sn = sp.serverLevel().getEntity(npcId[0]);
                        if (sn instanceof net.minecraft.world.entity.LivingEntity le) { cont[1]++; if (le.hurtTime == 10) cont[0]++; if (cont[1] % 40 == 0) glog(fase + " t=" + cont[1] + " dist=" + Math.round(le.distanceTo(sp)) + " vel=" + Math.round(le.getDeltaMovement().length() * 200) / 10.0 + " vida=" + Math.round(le.getHealth())); } else if (cont[1] >= 0) { glog(fase + " NPC sumiu"); cont[1] = -1000; }
                        com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> com.lanterna.power.RingPowers.setCharge(sp, r, r.maxCharge()));
                    });
                });
                if (k == 120) at(0, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); shot("combate_" + fase); });
                if (k == 125) at(0, () -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
            }
            at(1, () -> construct("laser", false));
            at(5, () -> server(sp -> {
                Entity sn = sp.serverLevel().getEntity(npcId[0]);
                glog(fase + ": acertos " + cont[0] + " de " + (cont[1] / 4) + " pulsos do laser (" + Math.round(400.0 * cont[0] / Math.max(1, cont[1])) + "%)"
                        + (sn != null ? " dist=" + Math.round(sn.distanceTo(sp)) : ""));
            }));
        }
        // regras de nascimento dos Ecos
        at(10, () -> server(sp -> {
            var l = sp.serverLevel();
            java.util.function.BiFunction<Integer, Integer, String> t = (x, z) -> {
                int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                int ok = 0;
                for (int i = 0; i < 200; i++) if (com.lanterna.lore.world.ZonasDeNascimento.ecoPodeNascer(l, new net.minecraft.core.BlockPos(x, y, z), net.minecraft.world.entity.MobSpawnType.NATURAL, l.random)) ok++;
                return ok + "/200 chao=" + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(l.getBlockState(new net.minecraft.core.BlockPos(x, y - 1, z)).getBlock()).getPath();
            };
            glog("eco megacidade(-480,30): " + t.apply(-480, 30));
            glog("eco megacidade(-400,-120): " + t.apply(-400, -120));
            glog("eco cidadeTropa(10,-150): " + t.apply(10, -150));
            glog("eco base(5,5): " + t.apply(5, 5));
            glog("eco campo(40,60): " + t.apply(40, 60));
            glog("eco campo(200,200): " + t.apply(200, 200));
            glog("eco campo(-150,250): " + t.apply(-150, 250));
        }));
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }

    /** Bairro novo das megacidades e moradores a mais. */
    private static void sceneDensa() {
        Minecraft mc = Minecraft.getInstance();
        String[] pls = System.getProperty("lanterna.planetas", "oa").split(",");
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.renderDistance().set(16); mc.options.hideGui = true;
            cmd("gamemode creative"); cmd("execute in minecraft:overworld run weather clear 100000"); cmd("gamerule doDaylightCycle false"); cmd("time set 1000"); });
        for (String pl : pls) {
            at(5, () -> server(sp -> { if (System.getProperty("lanterna.refazer") != null) com.lanterna.lore.LoreWorldData.get(sp.server).resetSite(pl + ":megacidade_densa"); }));
            at(10, () -> cmd("execute in lanterna:" + pl + " run tp @s -480 260 -60 0 60"));
            waitFor(() -> mc.level.dimension().location().getPath().equals(pl) && mc.screen == null, 900);
            at(200, () -> {});
            waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 60000);
            at(100, () -> {});
            waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 60000);
            at(60, () -> server(sp -> {
                var l = sp.serverLevel();
                var c = com.lanterna.cidade.CidadeNativa.CENTRO;
                int n = l.getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, new net.minecraft.world.phys.AABB(c).inflate(210, 400, 210)).size();
                glog(pl + " nativos=" + n + " densa=" + com.lanterna.lore.LoreWorldData.get(sp.server).siteBuilt(pl + ":megacidade_densa"));
                sp.teleportTo(l, -480.5, com.lanterna.cidade.CidadeNativa.altura(l) + 150, -40.5, 0f, 70f);
            }));
            at(80, () -> shot("densa_cima_" + pl));
            at(5, () -> server(sp -> { int h = com.lanterna.cidade.CidadeNativa.altura(sp.serverLevel()); sp.teleportTo(sp.serverLevel(), -480.5 + 86, h + 14, 30.5, 120f, 25f); }));
            at(80, () -> shot("densa_rua_" + pl));
            at(5, () -> cmd("execute in lanterna:" + pl + " run tp @s 0 140 -150 0 60"));
            at(200, () -> server(sp -> {
                int n = sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, new net.minecraft.world.phys.AABB(com.lanterna.cidade.Cidade.CENTRO).inflate(80, 300, 80)).size();
                glog(pl + " npcs cidade da Tropa=" + n);
            }));
            at(700, () -> server(sp -> {
                int n = sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, new net.minecraft.world.phys.AABB(com.lanterna.cidade.Cidade.CENTRO).inflate(80, 300, 80)).size();
                glog(pl + " npcs cidade da Tropa (depois do censo)=" + n);
            }));
        }
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }

    /** Naves: queda ao pousar, dano dos anéis nas naves de Tropa, sair depois de renascer, chave que chama a nave. */

    private static void sceneV30() {
        Minecraft mc = Minecraft.getInstance();
        String miss = com.lanterna.juramento.Juramento.missao(com.lanterna.baterias.Tropa.VERDE);
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.renderDistance().set(10);
            cmd("gamerule doDaylightCycle false"); cmd("execute in minecraft:overworld run weather clear 100000"); cmd("gamemode creative"); cmd("lantern ring green"); });
        at(10, () -> cmd("execute in lanterna:oa run tp @s -388 120 10"));
        waitFor(() -> mc.level.dimension().location().getPath().equals("oa") && mc.screen == null, 900);
        at(100, () -> cmd("time set 6000"));
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 60000);
        // ---- 1. juramento falado ----
        at(20, () -> server(sp -> {
            var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            glog("missao juramento ativa=" + d.isActive(miss) + " ativas=" + d.active().keySet());
            if (!d.isActive(miss)) com.lanterna.mission.MissionManager.start(sp, miss);
            glog("depois de iniciar: ativa=" + d.isActive(miss) + " anel ok=" + com.lanterna.fonte.FonteChamado.tropaDoAnel(sp));
            int h = com.lanterna.cidade.CidadeNativa.altura(sp.serverLevel());
            sp.teleportTo(sp.serverLevel(), -387.5, h, 28.5, 0f, 10f);
        }));
        at(30, () -> { cmd("gamemode survival"); cmd("effect give @s resistance 900 4 true"); });
        at(20, () -> server(sp -> glog("usar bateria=" + com.lanterna.fonte.FonteChamado.usarBateria(sp, new net.minecraft.core.BlockPos(-388, 60, 38)))));
        at(30, () -> glog("tela juramento aberta=" + (mc.screen instanceof com.lanterna.client.juramento.JuramentoScreen)));
        at(5, () -> shot("v30_juramento_inicio"));
        at(5, () -> com.lanterna.client.juramento.JuramentoScreen.autoFalar = true);
        at(120, () -> shot("v30_juramento_meio"));
        waitFor(() -> !(mc.screen instanceof com.lanterna.client.juramento.JuramentoScreen), 4000);
        at(20, () -> { com.lanterna.client.juramento.JuramentoScreen.autoFalar = false; server(sp -> {
            var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            glog("juramento: chamado verde:anel=" + com.lanterna.fonte.FonteDados.chamado(sp, "verde:anel") + " missao ainda ativa=" + d.isActive(miss) + " ativas=" + d.active().keySet());
        }); });
        // ---- 1b. sem falar nada não passa ----
        at(20, () -> server(sp -> { com.lanterna.fonte.FonteDados.chamado(sp, "verde:anel", 0); com.lanterna.juramento.Juramento.abrir(sp, com.lanterna.juramento.Juramento.ANEL, com.lanterna.baterias.Tropa.VERDE, new net.minecraft.core.BlockPos(-388, 60, 38)); }));
        at(200, () -> glog("silencio: tela ainda aberta=" + (mc.screen instanceof com.lanterna.client.juramento.JuramentoScreen)));
        at(5, () -> mc.setScreen(null));
        at(20, () -> server(sp -> { glog("silencio: chamado=" + com.lanterna.fonte.FonteDados.chamado(sp, "verde:anel")); com.lanterna.fonte.FonteDados.chamado(sp, "verde:anel", 1); }));
        // ---- 2. câmera por cima do ombro ----
        at(10, () -> { com.lanterna.client.camera.CameraLanterna.ligada = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            server(sp -> { int h = com.lanterna.cidade.CidadeNativa.altura(sp.serverLevel()); sp.teleportTo(sp.serverLevel(), -387.5, h, 22.5, 0f, -5f); }); });
        at(40, () -> { glog("camera aplicada=" + com.lanterna.client.camera.CameraLanterna.aplicada + " pos=" + mc.gameRenderer.getMainCamera().getPosition() + " player=" + mc.player.getEyePosition()); shot("v30_camera_ombro"); });
        at(10, () -> com.lanterna.client.camera.CameraLanterna.trocarOmbro());
        at(30, () -> shot("v30_camera_ombro_esq"));
        at(10, () -> { com.lanterna.client.camera.CameraLanterna.trocarOmbro(); com.lanterna.client.camera.CameraLanterna.ligada = false; });
        at(20, () -> shot("v30_camera_vanilla"));
        at(10, () -> com.lanterna.client.camera.CameraLanterna.ligada = true);
        // ---- 3. ligação + holograma ----
        at(10, () -> {
            java.util.UUID fake = java.util.UUID.fromString("853c80ef-3c37-49fd-aa49-938b674adae6");
            ClientLigacaoTeste.estado(3, mc.player.getUUID(), mc.player.getGameProfile().getName(), fake, "Kilowog_");
        });
        at(40, () -> shot("v30_ligacao_terceira"));
        at(10, () -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        at(30, () -> shot("v30_ligacao_primeira"));
        at(10, () -> ClientLigacaoTeste.estado(2, java.util.UUID.fromString("853c80ef-3c37-49fd-aa49-938b674adae6"), "Kilowog_", null, null));
        at(30, () -> shot("v30_ligacao_recebendo"));
        at(10, () -> { ClientLigacaoTeste.estado(0, null, null, null, null); mc.setScreen(new com.lanterna.client.voz.ComunicadorScreen()); });
        at(20, () -> shot("v30_comunicador"));
        at(5, () -> mc.setScreen(null));
        at(10, () -> server(sp -> glog("svc presente=" + com.lanterna.voz.Ligacoes.svc() + " voicechat carregado=" + net.minecraftforge.fml.ModList.get().isLoaded("voicechat"))));
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }

    /** Monta um estado de ligação falso no cliente (o teste só tem um jogador). */
    private static final class ClientLigacaoTeste {
        static void estado(int modo, java.util.UUID a, String na, java.util.UUID b, String nb) {
            var C = com.lanterna.client.voz.ClientLigacao.class;
            com.lanterna.client.voz.ClientLigacao.modo = modo;
            com.lanterna.client.voz.ClientLigacao.segundos = 74;
            com.lanterna.client.voz.ClientLigacao.recebidoEm = System.currentTimeMillis();
            var l = new java.util.ArrayList<com.lanterna.client.voz.ClientLigacao.Pessoa>();
            if (a != null) l.add(new com.lanterna.client.voz.ClientLigacao.Pessoa(a, na, false));
            if (b != null) l.add(new com.lanterna.client.voz.ClientLigacao.Pessoa(b, nb, true));
            com.lanterna.client.voz.ClientLigacao.membros = l;
            com.lanterna.client.voz.ClientLigacao.tocando = java.util.List.of();
        }
    }


    private static void sceneInclina() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.renderDistance().set(8);
            cmd("gamerule doDaylightCycle false"); cmd("execute in minecraft:overworld run weather clear 100000"); cmd("lantern ring green"); cmd("gamemode creative"); });
        at(10, () -> cmd("execute in lanterna:oa run tp @s 60 140 60"));
        waitFor(() -> mc.level.dimension().location().getPath().equals("oa") && mc.screen == null, 900);
        at(60, () -> server(sp -> {
            var l = sp.serverLevel();
            for (var n : l.getEntitiesOfClass(com.lanterna.naves.NaveEntity.class, sp.getBoundingBox().inflate(120))) n.discard();
            int h = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 60, 60);
            var n = com.lanterna.naves.NaveEntity.create(l, com.lanterna.naves.NaveTipo.NAVE_LANCEIRA, "green");
            n.moveTo(60.5, h + 40, 60.5, 0, 0);
            n.setDono(sp.getUUID());
            l.addFreshEntity(n);
            sp.teleportTo(l, 60.5, h + 41, 60.5, 0, 0);
            sp.startRiding(n, true);
        }));
        at(40, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); mc.options.keyUp.setDown(true); });
        // curva longa para a direita
        for (int i = 0; i < 50; i++) at(1, () -> { mc.player.setYRot(mc.player.getYRot() + 5f); });
        at(1, () -> { var n = (com.lanterna.naves.NaveEntity) mc.player.getVehicle();
            glog("roll=" + n.visRoll(1) + " pitch=" + n.visPitch(1) + " nave=" + n.position() + " jogador=" + mc.player.position()); shot("inclina_tras"); });
        at(1, () -> mc.getEntityRenderDispatcher().setRenderHitBoxes(true));
        at(1, () -> { com.lanterna.naves.client.NaveRenderer.OCULTA = true; });
        for (int i = 0; i < 20; i++) at(1, () -> { mc.player.setYRot(mc.player.getYRot() + 5f); });
        at(1, () -> { glog("roll sem casco=" + ((com.lanterna.naves.NaveEntity) mc.player.getVehicle()).visRoll(1)); shot("inclina_tras_sem_casco"); });
        for (int i = 0; i < 20; i++) at(1, () -> { mc.player.setYRot(mc.player.getYRot() + 5f); });
        at(1, () -> { com.lanterna.naves.client.NaveRenderer.OCULTA = false; mc.getEntityRenderDispatcher().setRenderHitBoxes(false); });
        for (int i = 0; i < 10; i++) at(1, () -> { mc.player.setYRot(mc.player.getYRot() + 5f); });
        at(1, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); });
        for (int i = 0; i < 6; i++) at(1, () -> { mc.player.setYRot(mc.player.getYRot() + 5f); });
        at(1, () -> shot("inclina_frente"));
        for (int i = 0; i < 6; i++) at(1, () -> { mc.player.setYRot(mc.player.getYRot() + 5f); });
        at(1, () -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        for (int i = 0; i < 6; i++) at(1, () -> { mc.player.setYRot(mc.player.getYRot() + 5f); });
        at(1, () -> { var n = (com.lanterna.naves.NaveEntity) mc.player.getVehicle(); glog("roll 1p=" + n.visRoll(1)); shot("inclina_primeira"); });
        at(1, () -> mc.options.keyUp.setDown(false));
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }


    private static void sceneInclina2() {
        Minecraft mc = Minecraft.getInstance();
        net.minecraft.world.entity.decoration.ArmorStand[] cam = {null};
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.renderDistance().set(8); mc.options.hideGui = true;
            cmd("gamerule doDaylightCycle false"); cmd("execute in minecraft:overworld run weather clear 100000"); cmd("lantern ring green"); cmd("gamemode creative"); });
        at(10, () -> cmd("execute in lanterna:oa run tp @s 60 140 60"));
        waitFor(() -> mc.level.dimension().location().getPath().equals("oa") && mc.screen == null, 900);
        String[] tipos = {"NAVE_LANCEIRA", "NAVE_PATRULHA"};
        for (String tp : tipos) {
            at(40, () -> server(sp -> {
                var l = sp.serverLevel();
                sp.stopRiding();
                for (var n : l.getEntitiesOfClass(com.lanterna.naves.NaveEntity.class, sp.getBoundingBox().inflate(200))) n.discard();
                var n = com.lanterna.naves.NaveEntity.create(l, com.lanterna.naves.NaveTipo.valueOf(tp), "green");
                n.moveTo(60.5, 150, 60.5, 0, 0);
                n.setDono(sp.getUUID());
                l.addFreshEntity(n);
                sp.teleportTo(l, 60.5, 151, 60.5, 0, 0);
                sp.startRiding(n, true);
            }));
            at(30, () -> { mc.player.setXRot(0); mc.options.keyUp.setDown(true); mc.options.keyJump.setDown(true); });
            at(30, () -> {
                var n = mc.player.getVehicle();
                mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
            });
            at(12, () -> {});
            at(1, () -> { var n = (com.lanterna.naves.NaveEntity) mc.player.getVehicle(); glog(tp + " subindo pitch=" + n.visPitch(1)); shot("inclina_sobe_" + tp.toLowerCase()); });
            at(1, () -> com.lanterna.naves.client.NaveRenderer.OCULTA = true);
            at(6, () -> shot("inclina_sobe_oculta_" + tp.toLowerCase()));
            at(1, () -> com.lanterna.naves.client.NaveRenderer.OCULTA = false);
            at(1, () -> { mc.options.keyJump.setDown(false); com.lanterna.client.KeyBindings.NAVE_DESCER.setDown(true); });
            at(40, () -> {});
            at(1, () -> { var n = (com.lanterna.naves.NaveEntity) mc.player.getVehicle(); glog(tp + " descendo pitch=" + n.visPitch(1)); shot("inclina_desce_" + tp.toLowerCase()); });
            at(1, () -> { com.lanterna.client.KeyBindings.NAVE_DESCER.setDown(false); mc.options.keyUp.setDown(false);  });
        }
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }


    private static void sceneCajado() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.renderDistance().set(8); mc.options.hideGui = true;
            cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("execute in minecraft:overworld run weather clear 100000"); cmd("gamemode creative"); cmd("lantern ring indigo"); });
        at(10, () -> cmd("execute in minecraft:overworld run tp @s 0 200 0"));
        at(60, () -> server(sp -> {
            var l = sp.serverLevel();
            for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, 199, z), net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState());
            com.lanterna.power.EquipmentHelper.take(sp, com.lanterna.capability.RingData.BATTERY_SLOT);
            com.lanterna.power.EquipmentHelper.equip(sp, com.lanterna.capability.RingData.BATTERY_SLOT, new net.minecraft.world.item.ItemStack(com.lanterna.registry.ModItems.COMPASSION_STAFF.get()));
            sp.getInventory().clearContent();
            sp.teleportTo(l, 0.5, 200, 0.5, 0, 0);
            glog("bateria=" + com.lanterna.power.EquipmentHelper.battery(sp));
        }));
        at(20, () -> { com.lanterna.client.camera.CameraLanterna.ligada = false; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); });
        at(30, () -> shot("cajado_costas"));
        at(5, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        at(20, () -> shot("cajado_costas_frente"));
        // segurando
        at(5, () -> server(sp -> { sp.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(com.lanterna.registry.ModItems.COMPASSION_STAFF.get())); sp.getInventory().selected = 0; }));
        at(5, () -> mc.player.getInventory().selected = 0);
        at(25, () -> shot("cajado_mao_frente"));
        at(5, () -> { mc.player.setYRot(mc.player.getYRot() + 70); });
        at(20, () -> shot("cajado_mao_lado"));
        at(5, () -> { mc.player.setYRot(mc.player.getYRot() - 70); server(sp -> sp.getInventory().clearContent()); });
        // recarga em terceira pessoa
        for (String modo : new String[]{"first", "front"}) {
            at(20, () -> { mc.options.hideGui = modo.equals("front"); mc.options.setCameraType(modo.equals("front") ? net.minecraft.client.CameraType.THIRD_PERSON_FRONT : net.minecraft.client.CameraType.FIRST_PERSON);
                server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(d -> { d.setLastPocketRecharge(-100000L); d.setCharge(d.maxCharge() / 4); })); });
            at(10, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.network.PocketRechargePacket()));
            at(8, () -> shot("cajado_recarga_" + modo + "_a"));
            at(22, () -> shot("cajado_recarga_" + modo + "_b"));
            at(14, () -> shot("cajado_recarga_" + modo + "_c"));
            at(50, () -> server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(d -> glog(modo + " carga=" + d.charge() + "/" + d.maxCharge()))));
        }
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }


    private static void sceneFavores() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); cmd("gamemode creative"); cmd("lantern ring indigo"); });
        at(10, () -> cmd("execute in lanterna:nok run tp @s 0 120 0"));
        waitFor(() -> mc.level.dimension().location().getPath().equals("nok") && mc.screen == null, 900);
        at(200, () -> server(sp -> {
            var l = sp.serverLevel();
            var vs = l.getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, sp.getBoundingBox().inflate(400), r -> r.race() == com.lanterna.lore.entity.Race.VES_KAI);
            glog("ves_kai perto=" + vs.size());
            var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            int ofertas = 0;
            for (var v : vs) {
                String id = com.lanterna.lore.entity.FavoresVesKai.oferta(sp, v, d);
                if (id == null) continue;
                ofertas++;
                var m = com.lanterna.mission.Missions.get(id);
                glog("favor " + id + " titulo=" + m.title().getString() + " | " + m.description().getString());
                com.lanterna.mission.MissionManager.start(sp, id);
            }
            glog("ofertas=" + ofertas + " ativos=" + d.active().keySet());
            int antes = sp.getInventory().countItem(com.lanterna.lore.LoreItems.GRATIDAO.get());
            for (String id : new java.util.ArrayList<>(d.active().keySet())) {
                if (!id.startsWith("vk_")) continue;
                var o = com.lanterna.mission.Missions.get(id).objectives().get(0);
                if (o.type() == com.lanterna.mission.Objective.Type.COLLECT)
                    sp.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation(o.target())), o.count()));
            }
            glog("moedas antes=" + antes);
        }));
        at(60, () -> server(sp -> {
            var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            glog("depois: ativos=" + d.active().keySet() + " moedas=" + sp.getInventory().countItem(com.lanterna.lore.LoreItems.GRATIDAO.get()));
            var o = com.lanterna.lore.entity.RaceTrades.class;
        }));
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }


    private static volatile boolean FLAG_T;

    private static void sceneTerra() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.renderDistance().set(10);
            cmd("gamerule doDaylightCycle false"); cmd("execute in minecraft:overworld run weather clear 100000"); cmd("gamemode creative"); cmd("time set 6000"); });
        at(20, () -> server(sp -> glog("centro=" + com.lanterna.terra.TerraSite.centro + " pronta=" + com.lanterna.terra.TerraSite.pronta(sp.server))));
        at(10, () -> server(sp -> { var c = com.lanterna.terra.TerraSite.centro; sp.teleportTo(sp.server.overworld(), c.getX() - 26.5, c.getY() + 18, c.getZ() + 0.5, -90, 20); }));
        waitFor(() -> mc.level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD), 600);
        waitFor(() -> { server(sp -> FLAG_T = com.lanterna.terra.TerraSite.pronta(sp.server)); return FLAG_T; }, 20000);
        at(200, () -> { mc.options.hideGui = true; shot("terra_vila"); });
        at(5, () -> server(sp -> {
            var c = com.lanterna.terra.TerraSite.centro;
            var l = sp.serverLevel();
            var npcs = l.getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, new net.minecraft.world.phys.AABB(c).inflate(60));
            StringBuilder b = new StringBuilder();
            for (var n : npcs) b.append(n.role()).append("/").append(n.getCustomName() == null ? "?" : n.getCustomName().getString()).append(" ");
            glog("npcs=" + npcs.size() + " " + b);
            sp.teleportTo(l, c.getX() + 8.5, c.getY() + 1, c.getZ() + 3.5, -100, 0);
        }));
        at(40, () -> shot("terra_observatorio"));
        // missões
        at(5, () -> server(sp -> {
            var d = com.lanterna.mission.MissionManager.data(sp);
            for (String k : new java.util.ArrayList<>(d.active().keySet())) if (k.startsWith("terra_")) d.active().remove(k);
            d.completed().removeIf(k -> k.startsWith("terra_"));
            for (String f : new String[]{"terra:anel", "terra:ritual", "terra:despertou"}) com.lanterna.fonte.FonteDados.chamado(sp, f, 0);
            com.lanterna.mission.MissionManager.start(sp, "terra_1");
            var rui = sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, sp.getBoundingBox().inflate(80), e -> e.role().equals("seguranca"));
            if (!rui.isEmpty()) com.lanterna.lore.entity.NpcDialogs.open(sp, rui.get(0));
        }));
        at(30, () -> { mc.options.hideGui = false; shot("terra_dialogo_rui"); });
        at(5, () -> { mc.setScreen(null); server(sp -> glog("apos rui ativos=" + com.lanterna.mission.MissionManager.data(sp).active().keySet())); });
        at(5, () -> server(sp -> { var c = com.lanterna.terra.TerraSite.centro; sp.teleportTo(sp.serverLevel(), c.getX() + 20.5, c.getY() - 14, c.getZ() + 9.5, 120, 10); }));
        at(40, () -> { mc.options.hideGui = true; shot("terra_base"); });
        at(5, () -> server(sp -> {
            var liv = sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, sp.getBoundingBox().inflate(40), e -> e.role().equals("cientista"));
            glog("livia perto=" + liv.size());
            if (!liv.isEmpty()) com.lanterna.lore.entity.NpcDialogs.open(sp, liv.get(0));
        }));
        at(30, () -> { mc.options.hideGui = false; shot("terra_dialogo_livia"); });
        at(5, () -> { mc.setScreen(null); server(sp -> glog("apos livia ativos=" + com.lanterna.mission.MissionManager.data(sp).active().keySet())); });
        // meteoro
        at(5, () -> server(sp -> { var c = com.lanterna.terra.TerraSite.centro; sp.teleportTo(sp.serverLevel(), c.getX() - 60.5, c.getY() + 30, c.getZ() + 0.5, -90, 15); }));
        at(5, () -> cmd("time set 18000"));
        at(60, () -> server(sp -> glog("meteoro lancado=" + com.lanterna.terra.Meteoros.lancar(sp))));
        at(30, () -> { mc.options.hideGui = true; shot("terra_meteoro_caindo"); });
        at(40, () -> server(sp -> {
            int n = 0; net.minecraft.core.BlockPos achou = null;
            for (var b : net.minecraft.core.BlockPos.betweenClosed(sp.blockPosition().offset(-100, -60, -100), sp.blockPosition().offset(100, 20, 100)))
                if (sp.serverLevel().getBlockState(b).is(com.lanterna.registry.ModBlocks.ROCHA_ESTELAR.get())) { n++; achou = b.immutable(); }
            glog("rochas=" + n + " em " + achou + " contaminados=" + sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(120), m -> m.getPersistentData().getBoolean("lanterna_contaminado")).size());
            if (achou != null) sp.teleportTo(sp.serverLevel(), achou.getX() + 6.5, achou.getY() + 4, achou.getZ() + 6.5, 135, 30);
        }));
        at(40, () -> shot("terra_cratera"));
        // ritual no altar de ensaio
        at(5, () -> server(sp -> {
            var c = com.lanterna.terra.TerraSite.centro;
            var l = sp.serverLevel();
            for (var m : l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(150), m -> m.getPersistentData().getBoolean("lanterna_contaminado"))) m.discard();
            var a = c.offset(22, 0, -11);
            l.setBlockAndUpdate(a, com.lanterna.registry.ModBlocks.CHISELED_BATTERY.get().defaultBlockState());
            sp.teleportTo(l, a.getX() + 0.5, a.getY(), a.getZ() + 2.5, 180, 20);
            cmd("gamemode survival"); cmd("effect give @s resistance 600 4 true"); cmd("effect give @s regeneration 600 3 true");
        }));
        at(20, () -> server(sp -> {
            var a = com.lanterna.terra.TerraSite.centro.offset(22, 0, -11);
            var frag = new net.minecraft.world.item.ItemStack(com.lanterna.registry.ModItems.FRAGMENTO_ESTELAR.get(), 2);
            com.lanterna.terra.RitualBateria.iniciar(sp, a, frag);
            glog("ritual em andamento=" + com.lanterna.terra.RitualBateria.emAndamento(a) + " frag=" + frag.getCount());
        }));
        at(200, () -> { mc.options.hideGui = false; shot("terra_ritual"); });
        at(1, () -> FLAG_T = false);
        waitFor(() -> false, 1050);
        at(1, () -> server(sp -> glog("ritual 1050 ticks: carga=" + sp.serverLevel().getBlockState(com.lanterna.terra.TerraSite.centro.offset(22, 0, -11)).getValue(com.lanterna.block.ChiseledBatteryBlock.CARGA)
                + " andamento=" + com.lanterna.terra.RitualBateria.emAndamento(com.lanterna.terra.TerraSite.centro.offset(22, 0, -11)))));
        waitFor(() -> false, 200);
        at(5, () -> mc.options.keyShift.setDown(true));
        at(130, () -> { mc.options.keyShift.setDown(false); shot("terra_ritual_fim"); server(sp -> {
            var a = com.lanterna.terra.TerraSite.centro.offset(22, 0, -11);
            glog("ritual fim: carga=" + sp.serverLevel().getBlockState(a).getValue(com.lanterna.block.ChiseledBatteryBlock.CARGA) + " flag=" + com.lanterna.fonte.FonteDados.chamado(sp, "terra:ritual") + " vivo=" + sp.isAlive());
        }); });
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }


    private static void sceneAura() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = true;
            cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("execute in minecraft:overworld run weather clear 100000"); cmd("gamemode creative"); cmd("lantern ring green"); });
        at(10, () -> cmd("execute in minecraft:overworld run tp @s 0 200 0"));
        at(60, () -> server(sp -> {
            var l = sp.serverLevel();
            for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) {
                l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, 199, z), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());
                for (int y = 200; y < 206; y++) l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            }
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(d -> { if (!d.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); });
            for (var n : l.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, sp.getBoundingBox().inflate(60), e -> !(e instanceof net.minecraft.world.entity.player.Player))) n.discard();
            for (int x = -30; x <= 30; x++) for (int z = -30; z <= 30; z++) for (int y = 200; y < 230; y++)
                if (!l.getBlockState(new net.minecraft.core.BlockPos(x, y, z)).isAir()) l.setBlock(new net.minecraft.core.BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            sp.teleportTo(l, 0.5, 200, 0.5, 0, 0);
        }));
        at(20, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        at(20, () -> shot("aura_1"));
        at(2, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); server(sp -> sp.teleportTo(sp.serverLevel(), 0.5, 200, 0.5, 180, 10)); });
        at(10, () -> shot("aura_costas"));
        at(2, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        at(4, () -> shot("aura_2"));
        at(4, () -> shot("aura_3"));
        at(2, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 0.5, 200, 0.5, 40, 0)));
        at(6, () -> shot("aura_lado"));
        at(2, () -> cmd("time set 18000"));
        at(30, () -> shot("aura_noite"));
        at(5, () -> shot("aura_noite2"));
    }

    /** Olha (servidor) de um ponto para um alvo no espaço e teleporta para lá. */
    private static void olharDe(net.minecraft.server.level.ServerPlayer sp, net.minecraft.world.phys.Vec3 de, net.minecraft.world.phys.Vec3 alvo) {
        net.minecraft.world.phys.Vec3 d = alvo.subtract(de);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        sp.teleportTo(sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE), de.x, de.y, de.z, yaw, pitch);
    }

    private static com.lanterna.especies.LanternaEntity lenda(net.minecraft.server.level.ServerPlayer sp, com.lanterna.lendarios.Lendario l) {
        var s = com.lanterna.lendarios.ArenaLendaria.estado(sp.server, l);
        return com.lanterna.lendarios.ArenaLendaria.achar(sp.serverLevel(), l, s.centro);
    }

    private static final String[] CHEFES = {"karvhul_forjador_rubro", "vesk_morrath_carcereiro", "ghormaddu_arca_viva", "seraphel_do_vitral",
            "gemeos_velados", "calithe_rainha_do_espelho", "morthaal_coletor_de_lanternas", "verdan_o_arquiteto"};

    private static java.util.List<com.lanterna.lore.entity.boss.ChefesTropa.Base> chefes(net.minecraft.server.level.ServerPlayer sp) {
        return sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.boss.ChefesTropa.Base.class, sp.getBoundingBox().inflate(80));
    }

    private static void sceneBrilhoTropa() {
        Minecraft mc = Minecraft.getInstance();
        String[] ids = {"karvhul_forjador_rubro", "vorgath", "verdan_o_arquiteto"};
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = true;
            cmd("gamerule doDaylightCycle false"); cmd("time set 18000"); cmd("gamemode creative"); cmd("gamerule doMobSpawning false");
            cmd("execute in minecraft:overworld run tp @s 300 200 300"); });
        for (int i = 0; i < ids.length; i++) {
            final int k = i;
            at(30, () -> server(sp -> {
                for (var c : sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.boss.LoreBoss.class, sp.getBoundingBox().inflate(80))) c.discard();
                var e = (com.lanterna.lore.entity.boss.LoreBoss) com.lanterna.lore.LoreEntities.bossType(ids[k]).create(sp.serverLevel());
                e.moveTo(300.5, 200, 300.5, 0, 0);
                e.setYHeadRot(0); e.setYBodyRot(0);
                e.setNoAi(true);
                sp.serverLevel().addFreshEntity(e);
                sp.teleportTo(300.5, 202.5, 307.5);
            }));
            at(30, () -> { look(180, 8); shot("brilho_" + k); });
        }
        at(2, () -> { cmd("time set 6000"); server(sp -> { for (var c : sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.boss.LoreBoss.class, sp.getBoundingBox().inflate(80))) c.hurt(sp.damageSources().genericKill(), 99999); }); });
        at(36, () -> shot("brilho_morte_12"));
        at(14, () -> shot("brilho_morte_27"));
        at(20, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.48: a cidade única de um planeta (geração, desempenho e fotos). Planeta em -Plugar=korugar. */
    private static void sceneCidade() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        String pl = System.getProperty("lanterna.lugar", "korugar");
        long[] t0 = {0};
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = true;
            mc.options.renderDistance().set(16);
            cmd("gamemode creative"); cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("gamerule doMobSpawning false");
            glog("layout novo=" + com.lanterna.cidade.Layout.novo()); });
        at(20, () -> { t0[0] = System.currentTimeMillis(); cmd("execute in lanterna:" + pl + " run tp @s 0 260 150 180 70"); });
        for (int i = 0; i < 30; i++) at(20, () -> server(sp -> glog("tick medio=" + String.format("%.1f", sp.server.getAverageTickTime()) + " ms, t="
                + (System.currentTimeMillis() - t0[0]) / 1000 + "s, chunks=" + sp.serverLevel().getChunkSource().getLoadedChunksCount())));
        at(20, () -> server(sp -> { var p = com.lanterna.cidade.CidadeUnica.planta(sp.serverLevel(), com.lanterna.lore.PlanetLore.byPlanet(pl));
            glog("planta chao=" + p.y + " casas=" + p.casas.size()); }));
        at(5, () -> server(sp -> { var y = com.lanterna.cidade.CidadeUnica.planta(sp.serverLevel(), com.lanterna.lore.PlanetLore.byPlanet(pl)).y;
            sp.teleportTo(sp.serverLevel(), 0.5, y + 120, 175.5, 180, 42); sp.getAbilities().flying = true; sp.onUpdateAbilities(); }));
        at(300, () -> shot("cidade_" + pl + "_geral"));
        at(5, () -> server(sp -> { var y = com.lanterna.cidade.CidadeUnica.planta(sp.serverLevel(), com.lanterna.lore.PlanetLore.byPlanet(pl)).y;
            sp.teleportTo(sp.serverLevel(), 0.5, y + 40, 200.5, 180, 25); }));
        at(260, () -> shot("cidade_" + pl + "_quartel"));
        at(5, () -> server(sp -> { var y = com.lanterna.cidade.CidadeUnica.planta(sp.serverLevel(), com.lanterna.lore.PlanetLore.byPlanet(pl)).y;
            sp.teleportTo(sp.serverLevel(), 0.5, y + 70, 120.5, 180, 30); }));
        at(260, () -> shot("cidade_" + pl + "_centro"));
        at(5, () -> server(sp -> { var y = com.lanterna.cidade.CidadeUnica.planta(sp.serverLevel(), com.lanterna.lore.PlanetLore.byPlanet(pl)).y;
            sp.teleportTo(sp.serverLevel(), 0.5, y + 4, 150.5, 0, 5); }));
        at(80, () -> shot("cidade_" + pl + "_bateria"));
        at(5, () -> server(sp -> { var y = com.lanterna.cidade.CidadeUnica.planta(sp.serverLevel(), com.lanterna.lore.PlanetLore.byPlanet(pl)).y;
            sp.teleportTo(sp.serverLevel(), 250.5, y + 42, 48.5, 180, 48); }));
        at(260, () -> shot("cidade_" + pl + "_arena"));
        // dentro de uma casa
        at(5, () -> server(sp -> { var p = com.lanterna.cidade.CidadeUnica.planta(sp.serverLevel(), com.lanterna.lore.PlanetLore.byPlanet(pl));
            var h = p.casas.get(5);
            sp.teleportTo(sp.serverLevel(), h.getX() + 0.5, p.y + 1, h.getZ() + 0.5, 0, 20);
            sp.getAbilities().flying = true; sp.onUpdateAbilities();
            int baus = 0, moveis = 0;
            for (var q : net.minecraft.core.BlockPos.betweenClosed(h.offset(-9, -1, -9).atY(p.y - 1), h.offset(9, 0, 9).atY(p.y + 10))) {
                var st = sp.serverLevel().getBlockState(q);
                if (st.is(net.minecraft.world.level.block.Blocks.CHEST) || st.is(net.minecraft.world.level.block.Blocks.BARREL)) baus++;
                if (st.is(net.minecraft.world.level.block.Blocks.CRAFTING_TABLE) || st.is(net.minecraft.world.level.block.Blocks.FURNACE) || st.is(net.minecraft.world.level.block.Blocks.SMOKER)) moveis++;
            }
            glog("casa 5 em " + h + ": baus=" + baus + " bancada/fornalha=" + moveis);
            for (int c = 0; c < 6; c++) glog(com.lanterna.cidade.CidadeUnica.testeCasa(sp.serverLevel(), com.lanterna.lore.PlanetLore.byPlanet(pl), c)); }));
        at(60, () -> shot("cidade_" + pl + "_casa"));
        at(5, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        at(20, () -> shot("cidade_" + pl + "_casa2"));
        at(5, () -> server(sp -> glog("moradores perto: " + sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, sp.getBoundingBox().inflate(250)).size())));
        at(20, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.48: a Cidade Aurora nasce com o terreno (mundo novo). */
    private static void sceneAurora() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = true;
            mc.options.renderDistance().set(12);
            cmd("gamemode creative"); cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("gamerule doMobSpawning false");
            glog("layout novo=" + com.lanterna.cidade.Layout.novo() + " aurora=" + com.lanterna.terra.TerraSite.centro); });
        java.util.function.BiConsumer<int[], float[]> ir = (o, r) -> server(sp -> { var c = com.lanterna.terra.TerraSite.centro;
            sp.teleportTo(sp.server.overworld(), c.getX() + o[0] + 0.5, c.getY() + o[1], c.getZ() + o[2] + 0.5, r[0], r[1]);
            sp.getAbilities().flying = true; sp.onUpdateAbilities(); });
        at(10, () -> ir.accept(new int[]{0, 75, 95}, new float[]{180, 38}));
        for (int i = 0; i < 8; i++) at(20, () -> server(sp -> { var c = com.lanterna.terra.TerraSite.centro; var l = sp.serverLevel();
            glog("tick medio=" + String.format("%.1f", sp.server.getAverageTickTime()) + " ms dim=" + l.dimension().location() + " pos=" + sp.blockPosition()
                    + " chunkCentro=" + (l.getChunkSource().getChunkNow(c.getX() >> 4, c.getZ() >> 4) != null) + " carregados=" + l.getChunkSource().getLoadedChunksCount()
                    + " cliente=" + (mc.level == null ? "-" : mc.level.dimension().location() + "/" + mc.level.getChunkSource().getLoadedChunksCount())); }));
        waitFor(() -> { var c = com.lanterna.terra.TerraSite.centro; return mc.level != null && mc.level.getChunkSource().hasChunk((c.getX() >> 4) + 4, c.getZ() >> 4); }, 20 * 60);
        at(300, () -> shot("aurora_geral"));
        at(5, () -> ir.accept(new int[]{0, 22, 40}, new float[]{180, 22}));
        at(200, () -> shot("aurora_praca"));
        at(5, () -> ir.accept(new int[]{-60, 30, 60}, new float[]{225, 25}));
        at(200, () -> shot("aurora_bairro"));
        at(5, () -> ir.accept(new int[]{70, 28, -60}, new float[]{45, 25}));
        at(200, () -> shot("aurora_bairro2"));
        at(5, () -> server(sp -> { var c = com.lanterna.terra.TerraSite.centro; var l = sp.server.overworld();
            int baus = 0, moveis = 0, camas = 0;
            for (var q : net.minecraft.core.BlockPos.betweenClosed(c.offset(-72, -3, -72), c.offset(72, 20, 72))) {
                var st = l.getBlockState(q);
                if (st.is(net.minecraft.world.level.block.Blocks.CHEST) || st.is(net.minecraft.world.level.block.Blocks.BARREL)) baus++;
                if (st.is(net.minecraft.world.level.block.Blocks.CRAFTING_TABLE) || st.is(net.minecraft.world.level.block.Blocks.FURNACE) || st.is(net.minecraft.world.level.block.Blocks.SMOKER)) moveis++;
                if (st.getBlock() instanceof net.minecraft.world.level.block.BedBlock) camas++;
            }
            glog("aurora baus=" + baus + " bancadas=" + moveis + " camas=" + camas);
            glog("moradores: " + l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(c).inflate(80)).stream().filter(e -> e.getTags().contains("lanterna_terra") || e.hasCustomName()).map(e -> e.getName().getString()).toList()); }));
        at(5, () -> ir.accept(new int[]{0, 2, 12}, new float[]{180, 5}));
        at(80, () -> shot("aurora_chao"));
        // de perto: janelas, postes e lampiões
        at(5, () -> ir.accept(new int[]{-14, 4, 26}, new float[]{200, 10}));
        at(120, () -> shot("aurora_perto1"));
        at(5, () -> ir.accept(new int[]{24, 4, -30}, new float[]{20, 10}));
        at(120, () -> shot("aurora_perto2"));
        at(5, () -> ir.accept(new int[]{-40, 5, -20}, new float[]{300, 12}));
        at(120, () -> shot("aurora_perto3"));
        at(5, () -> server(sp -> { var c = com.lanterna.terra.TerraSite.centro; var l = sp.server.overworld();
            int soltos = 0, vidros = 0, ligados = 0;
            for (var q : net.minecraft.core.BlockPos.betweenClosed(c.offset(-72, -2, -72), c.offset(72, 24, 72))) {
                var st = l.getBlockState(q);
                if (st.getBlock() instanceof net.minecraft.world.level.block.LanternBlock) {
                    if (!st.canSurvive(l, q)) { soltos++; if (soltos <= 8) glog("lampiao solto em " + q.subtract(c) + " embaixo=" + l.getBlockState(q.below()).getBlock() + " cima=" + l.getBlockState(q.above()).getBlock()); }
                }
                if (st.getBlock() instanceof net.minecraft.world.level.block.IronBarsBlock) {
                    vidros++;
                    if (st.getValue(net.minecraft.world.level.block.CrossCollisionBlock.NORTH) || st.getValue(net.minecraft.world.level.block.CrossCollisionBlock.EAST)
                            || st.getValue(net.minecraft.world.level.block.CrossCollisionBlock.SOUTH) || st.getValue(net.minecraft.world.level.block.CrossCollisionBlock.WEST)) ligados++;
                }
            }
            glog("aurora acabamento: vidros finos=" + vidros + " ligados=" + ligados + " lampioes soltos=" + soltos); }));
        at(20, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.48: Hanks — superfície mecânica, poços de energia e a cidade viva no núcleo. */
    private static void sceneHanks() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = true;
            mc.options.renderDistance().set(12);
            cmd("gamemode creative"); cmd("gamerule doMobSpawning false"); });
        java.util.function.BiConsumer<int[], float[]> ir = (o, r) -> server(sp -> { var l = sp.server.getLevel(com.lanterna.space.SpaceBodies.byId("hanks").dimension());
            sp.teleportTo(l, o[0] + 0.5, o[1], o[2] + 0.5, r[0], r[1]); sp.getAbilities().flying = true; sp.onUpdateAbilities(); });
        at(10, () -> ir.accept(new int[]{0, 60, 120}, new float[]{180, 30}));
        at(260, () -> shot("hanks_superficie"));
        at(5, () -> ir.accept(new int[]{0, 10, 70}, new float[]{180, 20}));
        at(200, () -> shot("hanks_poco"));
        at(5, () -> ir.accept(new int[]{-90, 30, -40}, new float[]{240, 25}));
        at(200, () -> shot("hanks_maquinas"));
        at(5, () -> ir.accept(new int[]{0, com.lanterna.hanks.HanksGeracao.NUCLEO_Y + 25, 80}, new float[]{180, 18}));
        at(260, () -> shot("hanks_nucleo"));
        at(5, () -> ir.accept(new int[]{40, com.lanterna.hanks.HanksGeracao.NUCLEO_Y + 3, 40}, new float[]{225, 0}));
        at(200, () -> shot("hanks_nucleo_rua"));
        at(5, () -> server(sp -> glog("amarelos no nucleo: " + sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(120))
                .stream().filter(e -> e.getPersistentData().getBoolean("lanterna_nucleo")).count() + ", tick=" + String.format("%.1f", sp.server.getAverageTickTime()))));
        at(20, () -> { glog("FIM"); mc.stop(); });
    }

    private static void sceneBases() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = true;
            cmd("gamemode creative"); cmd("time set 6000"); });
        for (String pl : new String[]{"korugar", "zamaron", "oa"}) {
            at(20, () -> cmd("execute in lanterna:" + pl + " run tp @s 0 200 30"));
            at(100, () -> server(sp -> {
                var lv = sp.serverLevel();
                int y = lv.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 12);
                sp.teleportTo(lv, 0.5, y + 16, 34.5, 180, 35); sp.getAbilities().flying = true; sp.onUpdateAbilities();
            }));
            at(60, () -> shot("est_base2_" + pl));
        }
        at(20, () -> mc.stop());
    }

    /** 0.47.0: arenas, bases e arena lendária com a arquitetura nova. */
    private static void sceneEstruturas() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = true;
            cmd("gamemode creative"); cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("gamerule doMobSpawning false"); });
        String[] planetas = {"korugar", "ysmault", "zamaron", "ryut", "okaara"};
        for (String pl : planetas) {
            at(20, () -> cmd("execute in lanterna:" + pl + " run tp @s 60 200 0"));
            at(200, () -> cmd("execute in lanterna:" + pl + " run tp @s 120 200 0"));
            at(200, () -> server(sp -> {
                var lv = sp.serverLevel();
                int y = lv.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 120, 0);
                sp.teleportTo(lv, 120.5 + 34, y + 22, 34.5, 135, 28); sp.getAbilities().flying = true; sp.onUpdateAbilities();
            }));
            at(60, () -> shot("est_arena_" + pl));
            at(5, () -> server(sp -> {
                var lv = sp.serverLevel();
                int y = lv.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
                sp.teleportTo(lv, 18.5, y + 12, 18.5, 135, 30);
            }));
            at(60, () -> shot("est_base_" + pl));
        }
        at(20, () -> cmd("lantern legendary atrocitus go"));
        at(400, () -> server(sp -> {
            var st = com.lanterna.lendarios.ArenaLendaria.estado(sp.server, com.lanterna.lendarios.Lendario.ATROCITUS);
            var c = st.centro;
            sp.teleportTo(sp.serverLevel(), c.getX() + 30.5, c.getY() + 20, c.getZ() + 30.5, 135, 25); sp.getAbilities().flying = true; sp.onUpdateAbilities();
            glog("lendaria construida=" + st.construida + " centro=" + c);
        }));
        at(80, () -> shot("est_lendaria"));
        at(20, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.48.5: na cidade única, a praça da Bateria tem forja, bateria e alvos; nativos chegam; marcadores no lugar novo. */
    private static void scenePraca() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        String pl = System.getProperty("lanterna.lugar", "zamaron");
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.hideGui = true; cmd("gamemode creative"); cmd("time set 6000"); cmd("gamerule doDaylightCycle false"); });
        at(20, () -> server(sp -> { var l = sp.server.getLevel(com.lanterna.space.SpaceBodies.byId(pl).dimension());
            int y = com.lanterna.cidade.CidadeUnica.planta(l, com.lanterna.lore.PlanetLore.byPlanet(pl)).y;
            sp.teleportTo(l, 0.5, y + 22, 108.5, 0, 50); sp.getAbilities().flying = true; sp.onUpdateAbilities(); }));
        at(20 * 50, () -> server(sp -> { var l = sp.serverLevel(); var h = com.lanterna.lore.PlanetLore.HUB;
            int y = com.lanterna.cidade.CidadeUnica.planta(l, com.lanterna.lore.PlanetLore.byPlanet(pl)).y;
            glog("forja=" + l.getBlockState(new net.minecraft.core.BlockPos(h.getX() - 13, y, h.getZ() - 2)).getBlock()
                + " bateria=" + l.getBlockState(new net.minecraft.core.BlockPos(h.getX() - 13, y, h.getZ() + 2)).getBlock()
                + " alvos=" + l.getEntities(com.lanterna.lore.LoreEntities.ALVO_TREINO.get(), sp.getBoundingBox().inflate(60), e -> true).size()
                + " nativos=" + l.getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, sp.getBoundingBox().inflate(300), e -> e.role().isEmpty()).size()
                + " agua na praca=" + net.minecraft.core.BlockPos.betweenClosedStream(new net.minecraft.core.BlockPos(h.getX() - 14, y - 1, h.getZ() - 14), new net.minecraft.core.BlockPos(h.getX() + 14, y + 1, h.getZ() + 14))
                        .filter(q -> l.getFluidState(q).is(net.minecraft.tags.FluidTags.WATER)).count());
            for (String id : new String[]{"inicio_" + "green" + "_1", "fonte_verde_2", "juramento_green"}) {
                var m = com.lanterna.mission.Missions.get(id);
                if (m != null) for (var o : m.objectives()) glog("missao " + id + " " + o.type() + " -> " + o.pos());
            }
        }));
        at(20, () -> shot("praca_" + pl));
        at(20, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.48.6: o mesmo da "praca", mas conectado a um servidor dedicado (-Pmp=1): tudo conferido pelo cliente. */
    private static void scenePracaMp() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        String pl = System.getProperty("lanterna.lugar", "zamaron");
        waitFor(() -> mc.player != null && mc.level != null, 20 * 120);
        at(60, () -> { glog("conectado: layout novo=" + com.lanterna.cidade.Layout.novo() + " hub=" + com.lanterna.lore.PlanetLore.HUB);
            cmd("gamemode creative"); cmd("time set 6000"); cmd("gamerule doDaylightCycle false");
            cmd("execute in lanterna:" + pl + " run tp @s 0 200 112 0 60"); });
        at(60, () -> { mc.player.getAbilities().flying = true; });
        at(20 * 60, () -> {
            var l = mc.level; int fy = -999;
            for (int y = 250; y > -60; y--) if (l.getBlockState(new net.minecraft.core.BlockPos(-13, y, 128)).is(com.lanterna.lore.LoreBlocks.FORJA.get())) { fy = y; break; }
            int by = -999;
            for (int y = 250; y > -60; y--) if (l.getBlockState(new net.minecraft.core.BlockPos(-13, y, 132)).is(com.lanterna.registry.ModBlocks.POWER_BATTERY.get())) { by = y; break; }
            int alvos = l.getEntities(com.lanterna.lore.LoreEntities.ALVO_TREINO.get(), mc.player.getBoundingBox().inflate(300), e -> e.distanceToSqr(13, e.getY(), 130) < 400).size();
            int nativos = l.getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, mc.player.getBoundingBox().inflate(250), e -> true).size();
            glog("MP " + pl + ": forja y=" + fy + " bateria y=" + by + " alvos=" + alvos + " moradores=" + nativos);
            var m = com.lanterna.mission.Missions.get("juramento_green");
            if (m != null) glog("MP marcador juramento -> " + m.objectives().get(0).pos());
        });
        at(20, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.48.7: /lantern acabar conserta construções já geradas (vidros soltos, lampiões no ar). */
    private static void sceneAcabar() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        java.util.function.Function<String, Runnable> contar = (tag) -> () -> server(sp -> { var c = com.lanterna.terra.TerraSite.centro; var l = sp.server.overworld();
            int soltos = 0, vidros = 0, ligados = 0;
            for (var q : net.minecraft.core.BlockPos.betweenClosed(c.offset(-72, -2, -72), c.offset(72, 24, 72))) {
                var st = l.getBlockState(q);
                if (st.getBlock() instanceof net.minecraft.world.level.block.LanternBlock && !st.canSurvive(l, q)) soltos++;
                if (st.getBlock() instanceof net.minecraft.world.level.block.IronBarsBlock) { vidros++;
                    if (st.getValue(net.minecraft.world.level.block.CrossCollisionBlock.NORTH) || st.getValue(net.minecraft.world.level.block.CrossCollisionBlock.EAST)
                        || st.getValue(net.minecraft.world.level.block.CrossCollisionBlock.SOUTH) || st.getValue(net.minecraft.world.level.block.CrossCollisionBlock.WEST)) ligados++; }
            }
            glog(tag + ": vidros=" + vidros + " ligados=" + ligados + " lampioes soltos=" + soltos); });
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { cmd("gamemode creative"); server(sp -> { var c = com.lanterna.terra.TerraSite.centro;
            sp.teleportTo(sp.server.overworld(), c.getX() + 0.5, c.getY() + 5, c.getZ() + 0.5, 0, 0); }); });
        at(200, contar.apply("antes"));
        at(10, () -> cmd("lantern acabar 80"));
        at(40, contar.apply("depois"));
        at(20, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.48.8: com o anel, respira e voa livre embaixo d'água (Ctrl acelera, sem pose de nado); fome cheia; mira de ponto. */
    private static void sceneAguaAnel() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("gamemode survival"); cmd("gamerule doMobSpawning false");
            cmd("lantern reset"); cmd("execute in minecraft:overworld run tp @s 800 120 800"); });
        at(40, () -> server(sp -> { var l = sp.serverLevel();
            for (int x = 770; x <= 830; x++) for (int z = 770; z <= 830; z++) for (int y = 100; y < 130; y++)
                l.setBlock(new net.minecraft.core.BlockPos(x, y, z), (x == 770 || x == 830 || z == 770 || z == 830 || y == 100) ? net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()
                        : net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 2); }));
        at(20, () -> cmd("lantern ring green"));
        at(60, () -> { cmd("lantern full"); server(sp -> { sp.getFoodData().setFoodLevel(6); sp.getFoodData().setSaturation(0); }); });
        at(20, () -> server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); })));
        at(20, () -> server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); })));
        at(10, () -> { server(sp -> sp.teleportTo(800.5, 110, 790.5)); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); mc.player.setXRot(10); mc.player.setYRot(0); });
        long[] carga0 = {0};
        at(20, () -> { carga0[0] = com.lanterna.client.ClientRingData.charge;
            net.minecraft.client.KeyMapping.set(mc.options.keyUp.getKey(), true); net.minecraft.client.KeyMapping.set(mc.options.keySprint.getKey(), true); });
        at(30, () -> glog("agua: nadando=" + mc.player.isSwimming() + " pose=" + mc.player.getPose() + " sprint=" + mc.player.isSprinting()
                + " vel=" + String.format("%.2f", mc.player.getDeltaMovement().length() * 20) + " b/s"));
        at(5, () -> shot("agua_voo"));
        at(10, () -> { net.minecraft.client.KeyMapping.set(mc.options.keyUp.getKey(), false); net.minecraft.client.KeyMapping.set(mc.options.keySprint.getKey(), false);
            server(sp -> sp.teleportTo(800.5, 110, 800.5)); });
        at(20 * 25, () -> server(sp -> glog("agua 25s: ar=" + sp.getAirSupply() + "/" + sp.getMaxAirSupply() + " vida=" + sp.getHealth()
                + " fome=" + sp.getFoodData().getFoodLevel() + " sat=" + sp.getFoodData().getSaturationLevel()
                + " carga " + carga0[0] + " -> " + com.lanterna.client.ClientRingData.charge)));
        at(10, () -> { mc.options.hideGui = false; server(sp -> sp.teleportTo(800.5, 135, 800.5)); });
        at(40, () -> shot("mira_ponto"));
        at(20, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.50: sair do Mogo (vai-e-volta com a Terra). */
    private static void sceneMogoSair() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(30, () -> { cmd("gamemode survival"); cmd("lantern ring green"); cmd("lantern corrupcao 0"); cmd("effect give @s resistance 1000 4 true"); });
        at(30, () -> { cmd("lantern full"); server(sp -> {
            sp.getPersistentData().putBoolean("lanterna_mogo_oferecida", true);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); if (!r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); });
            var mogo = com.lanterna.space.SpaceBodies.byId("mogo");
            var l = sp.server.getLevel(mogo.dimension());
            sp.teleportTo(l, 0.5, 300, 0.5, 0, -60);
        }); });
        for (int i = 0; i < 30; i++) at(10, () -> {
            mc.options.keyJump.setDown(true);
            server(sp -> glog("t: mundo=" + sp.level().dimension().location() + " pos=" + sp.blockPosition().toShortString() + " vel=" + String.format("%.2f", sp.getDeltaMovement().y)));
        });
        at(5, () -> mc.options.keyJump.setDown(false));
        for (int i = 0; i < 10; i++) at(20, () -> server(sp -> glog("solto: mundo=" + sp.level().dimension().location() + " pos=" + sp.blockPosition().toShortString())));
        // 0.50: do lado do Mogo, piloto automático para a Terra (antes ficava entrando e saindo da Terra sem parar)
        at(20, () -> glog("piloto: " + com.lanterna.client.flight.Autopilot.start(com.lanterna.client.flight.Destinations.byId("earth"))));
        int[] trocas = {0}; String[] ult = {""};
        for (int i = 0; i < 90; i++) at(20, () -> server(sp -> {
            String m = sp.level().dimension().location().toString();
            if (!m.equals(ult[0])) { trocas[0]++; ult[0] = m; }
            glog("auto: mundo=" + m + " pos=" + sp.blockPosition().toShortString() + " fase=" + com.lanterna.client.flight.Autopilot.phase() + " trocas=" + trocas[0]);
        }));
        at(10, () -> { glog("FIM trocas=" + trocas[0]); mc.stop(); });
    }

    /** 0.50: revisão de Hanks — chegar pelo espaço, andar, descer ao Núcleo, sair; conta seres e erros. */
    private static void sceneHanksVisita() {
        System.setProperty("lanterna.debugPouso", "true");
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        java.util.function.Consumer<String> estado = tag -> server(sp -> {
            var l = sp.serverLevel();
            java.util.Map<String, Integer> n = new java.util.TreeMap<>();
            for (var e : l.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, sp.getBoundingBox().inflate(200), x -> !(x instanceof net.minecraft.world.entity.player.Player)))
                n.merge(e.getType().builtInRegistryHolder().key().location().getPath(), 1, Integer::sum);
            glog(tag + ": mundo=" + l.dimension().location() + " pos=" + sp.blockPosition().toShortString() + " vida=" + sp.getHealth() + " seres=" + n
                    + " tps_ms=" + String.format("%.1f", sp.server.getAverageTickTime()));
        });
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(30, () -> { cmd("gamemode survival"); cmd("lantern ring yellow"); cmd("lantern corrupcao 0"); cmd("effect give @s resistance 1000 4 true"); cmd("lantern full"); });
        at(20, () -> server(sp -> {
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); if (!r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); });
            var h = com.lanterna.space.SpaceBodies.byId("hanks");
            var c = h.center().add(h.radius() + 40, 0, 0);
            sp.teleportTo(sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE), c.x, c.y, c.z, 90, 0);
        }));
        at(40, () -> estado.accept("espaco"));
        at(5, () -> server(sp -> { var h = com.lanterna.space.SpaceBodies.byId("hanks"); var c = h.center().add(h.radius() - 20, 0, 0); sp.connection.teleport(c.x, c.y, c.z, 90, 0); }));
        for (int i = 0; i < 6; i++) at(100, () -> estado.accept("hanks"));
        at(10, () -> shot("hanks_visita"));
        at(10, () -> server(sp -> sp.teleportTo(0.5, com.lanterna.hanks.HanksGeracao.CHAO + 2, 30.5)));
        for (int i = 0; i < 4; i++) at(120, () -> estado.accept("nucleo"));
        at(10, () -> shot("hanks_nucleo"));
        at(10, () -> server(sp -> sp.teleportTo(0.5, com.lanterna.space.SpaceTravel.EXIT_HEIGHT + 3, 0.5)));
        for (int i = 0; i < 20; i++) at(2, () -> server(sp -> glog("t: " + sp.level().dimension().location() + " " + sp.blockPosition().toShortString() + " hanks=" + com.lanterna.space.SpaceBodies.byId("hanks").center())));
        for (int i = 0; i < 3; i++) at(40, () -> estado.accept("saida"));
        at(10, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.50: defesa no botão direito, laser no PvP, arremessáveis teleguiados, jaula fechada e corrente que puxa. */
    private static void sceneCombate050() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        Object[] o = new Object[4];
        java.util.function.Function<net.minecraft.server.level.ServerPlayer, Integer> carga = sp -> com.lanterna.capability.ModCapabilities.get(sp).map(com.lanterna.capability.RingData::charge).orElse(-1);
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(30, () -> { cmd("gamemode survival"); cmd("gamerule doMobSpawning false"); cmd("time set day"); cmd("lantern ring green"); cmd("lantern corrupcao 0"); cmd("lantern full"); cmd("lantern max"); cmd("kill @e[type=!player]"); });
        at(20, () -> server(sp -> {
            com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> { d.setXp(com.lanterna.tropa.Nivel.total(60)); d.setMorte(0); });
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); if (r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); });
            var l = sp.serverLevel();
            int y = 150;
            for (int x = -12; x <= 12; x++) for (int z = -4; z <= 30; z++) { l.setBlock(new net.minecraft.core.BlockPos(2000 + x, y - 1, 2000 + z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                for (int h = 0; h < 12; h++) l.setBlock(new net.minecraft.core.BlockPos(2000 + x, y + h, 2000 + z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3); }
            sp.teleportTo(2000.5, y, 2000.5); sp.setYRot(0); sp.setXRot(0); sp.setYHeadRot(0);
            o[0] = y;
        }));
        // 1) defesa: botão direito de verdade (mão vazia), apanha de um zumbi e gasta carga
        at(20, () -> { mc.player.setYRot(0); mc.player.setXRot(0); mc.player.getInventory().selected = 8; mc.player.getInventory().setItem(8, net.minecraft.world.item.ItemStack.EMPTY); });
        at(5, () -> { mc.options.keyUse.setDown(true); net.minecraft.client.KeyMapping.click(mc.options.keyUse.getKey()); });
        at(10, () -> server(sp -> {
            glog("defesa ligada? " + com.lanterna.construct.Constructs.defendendo(sp) + " cliente=" + com.lanterna.client.combate.DefesaCliente.defendendo());
            float v = sp.getHealth(); int c = carga.apply(sp);
            var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(sp.serverLevel());
            z.setPos(sp.getX(), sp.getY(), sp.getZ() + 2); sp.serverLevel().addFreshEntity(z);
            sp.invulnerableTime = 0; sp.hurt(sp.damageSources().mobAttack(z), 6f);
            glog("golpe de 6 com defesa: vida " + v + " -> " + sp.getHealth() + " carga " + c + " -> " + carga.apply(sp));
            z.discard();
        }));
        at(5, () -> mc.options.keyUse.setDown(false));
        at(10, () -> server(sp -> {
            glog("soltou: defesa? " + com.lanterna.construct.Constructs.defendendo(sp));
            float v = sp.getHealth(); sp.invulnerableTime = 0; sp.hurt(sp.damageSources().generic(), 3f);
            glog("golpe de 3 sem defesa: vida " + v + " -> " + sp.getHealth());
            sp.setHealth(sp.getMaxHealth());
            var pr = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            glog("presets: " + pr.preset(0) + "," + pr.preset(1) + "," + pr.preset(2) + "," + pr.preset(3) + " escudo na roda? " + com.lanterna.construct.ConstructType.daRoda(com.lanterna.corps.BuiltinCorps.GREEN.id(), false).contains(com.lanterna.construct.ConstructType.ESCUDO));
        }));
        // 2) laser no PvP: no ritmo do feixe contra jogador (1 acerto a cada 10 ticks), 3 s
        at(10, () -> server(sp -> {
            var fake = net.minecraftforge.common.util.FakePlayerFactory.get(sp.serverLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.fromString("33333333-2222-3333-4444-555555555555"), "Alvo"));
            var g = com.lanterna.corps.BuiltinCorps.RED;
            com.lanterna.capability.ModCapabilities.get(fake).ifPresent(r -> { r.equipment().setStackInSlot(0, com.lanterna.item.PowerRingItem.create(g.id(), g.color(), -1)); r.refresh(g.id(), g.color(), 1000, 1000); });
            com.lanterna.mission.LoreCapability.get(fake).ifPresent(d -> d.setXp(com.lanterna.tropa.Nivel.total(60)));
            for (int nivel : new int[]{1, 60, 150}) {
                com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> d.setXp(com.lanterna.tropa.Nivel.total(nivel)));
                com.lanterna.tropa.Nivel.aplicar(sp);
                sp.setHealth(sp.getMaxHealth());
                float antes = sp.getHealth();
                for (int k = 0; k < 6; k++) { sp.invulnerableTime = 0; com.lanterna.combate.Equilibrio.ferirComLaser(sp, sp.damageSources().playerAttack(fake), 18f); }
                glog("laser 3 s (rival nivel 60) em mim nivel " + nivel + " (vida max " + sp.getMaxHealth() + "): perdeu " + String.format("%.1f", antes - sp.getHealth()) + " = " + String.format("%.2f", (antes - sp.getHealth()) / 3f) + "/s");
            }
            com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> d.setXp(com.lanterna.tropa.Nivel.total(60)));
            com.lanterna.tropa.Nivel.aplicar(sp);
            sp.setHealth(sp.getMaxHealth());
        }));
        // 3) teleguiado: zumbi 25° fora da mira, soco lançado reto
        at(10, () -> server(sp -> {
            var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(sp.serverLevel());
            z.setPos(sp.getX() + 6, sp.getY(), sp.getZ() + 14); z.setNoAi(true); sp.serverLevel().addFreshEntity(z);
            o[1] = z; o[2] = z.getHealth();
            sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), 0, 0);
            com.lanterna.construct.ConstructEntity.spawnProjectile(sp, com.lanterna.construct.ConstructEntity.Kind.FIST, new net.minecraft.world.phys.Vec3(0, 0, 1), 1.5, 0x2BFF4A, 6f, 1f);
        }));
        at(40, () -> server(sp -> { var z = (net.minecraft.world.entity.LivingEntity) o[1]; glog("teleguiado: zumbi fora da mira " + o[2] + " -> " + z.getHealth() + " vivo=" + z.isAlive()); z.discard(); }));
        // 4) jaula: zumbi ao lado (sem mira), jaula fechada
        at(10, () -> server(sp -> {
            var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(sp.serverLevel());
            z.setPos(sp.getX() + 4, sp.getY(), sp.getZ() + 8); z.setNoAi(true); sp.serverLevel().addFreshEntity(z);
            o[1] = z;
            sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), -35, 0); sp.setYRot(-35); sp.setYHeadRot(-35); sp.setXRot(0);
            com.lanterna.construct.Constructs.zerarRecargas(sp.getUUID());
            glog("alvo da jaula (sem mirar): " + com.lanterna.construct.Constructs.lookedEntity(sp, 24));
            com.lanterna.construct.Constructs.cast(sp, "jaula");
        }));
        at(60, () -> server(sp -> {
            var z = (net.minecraft.world.entity.LivingEntity) o[1];
            var l = sp.serverLevel(); int grade = 0, buraco = 0;
            var b = z.getBoundingBox();
            int x0 = (int) Math.floor(b.minX) - 1, x1 = (int) Math.floor(b.maxX) + 1, y0 = (int) Math.floor(b.minY) - 1, y1 = (int) Math.floor(b.maxY) + 1, z0 = (int) Math.floor(b.minZ) - 1, z1 = (int) Math.floor(b.maxZ) + 1;
            for (int x = x0; x <= x1; x++) for (int y = y0 + 1; y <= y1; y++) for (int zz = z0; zz <= z1; zz++) {
                boolean casca = x == x0 || x == x1 || y == y1 || zz == z0 || zz == z1;
                if (!casca) continue;
                var st = l.getBlockState(new net.minecraft.core.BlockPos(x, y, zz));
                if (st.is(com.lanterna.construct.ConstructRegistry.CONSTRUCT_BLOCK.get()) && st.getValue(com.lanterna.construct.ConstructBlock.GRADE)) grade++; else buraco++;
            }
            glog("jaula sem mirar: grades=" + grade + " buracos=" + buraco);
            sp.setYRot(-35); sp.setXRot(10); sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), -35, 10);
        }));
        at(20, () -> shot("jaula_grade"));
        // 5) corrente (gancho) num jogador voando: puxa, corta o voo e devolve
        at(10, () -> server(sp -> {
            var z = (net.minecraft.world.entity.LivingEntity) o[1]; z.discard();
            var ph = net.minecraft.world.entity.EntityType.PHANTOM.create(sp.serverLevel());
            ph.setPos(sp.getX(), sp.getY() + 6, sp.getZ() + 16); ph.setNoGravity(true); sp.serverLevel().addFreshEntity(ph); cmd("time set night");
            o[1] = ph;
            sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), 0, -20); sp.setYRot(0); sp.setYHeadRot(0); sp.setXRot(-20);
            com.lanterna.construct.Constructs.zerarRecargas(sp.getUUID());
            glog("alvo da corrente: " + com.lanterna.construct.Constructs.lookedEntity(sp, 30));
            com.lanterna.construct.Constructs.cast(sp, "gancho");
        }));
        for (int i = 0; i < 4; i++) at(10, () -> server(sp -> { var ph = (net.minecraft.world.entity.LivingEntity) o[1]; glog("corrente no fantasma: dist=" + String.format("%.1f", ph.distanceTo(sp)) + " semGravidade=" + ph.isNoGravity()); }));
        at(60, () -> server(sp -> { var ph = (net.minecraft.world.entity.LivingEntity) o[1]; glog("fim da corrente: dist=" + String.format("%.1f", ph.distanceTo(sp)) + " semGravidade(de volta)=" + ph.isNoGravity()); ph.discard(); }));
        // jogador voando puxado pela corrente da árvore (r_corrente) de um rival
        at(10, () -> server(sp -> {
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); });
            sp.connection.teleport(sp.getX(), sp.getY() + 5, sp.getZ(), 0, 0);
        }));
        at(20, () -> server(sp -> {
            var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(sp.serverLevel());
            z.setPos(sp.getX(), (int) o[0], sp.getZ() + 18); z.setNoAi(true); sp.serverLevel().addFreshEntity(z);
            o[3] = z;
            boolean voa = com.lanterna.capability.ModCapabilities.get(sp).map(com.lanterna.capability.RingData::flightEnabled).orElse(false);
            glog("antes: voando=" + voa + " dist=" + String.format("%.1f", z.distanceTo(sp)));
            var ch = com.lanterna.construct.ConstructEntity.create(z, com.lanterna.construct.ConstructEntity.Kind.GRAPPLE, 0xFF2020, 70, 0, 1f);
            ch.setTarget(sp); ch.setEnd(sp.position()); sp.serverLevel().addFreshEntity(ch);
        }));
        for (int i = 0; i < 4; i++) at(10, () -> server(sp -> { var f = (net.minecraft.world.entity.LivingEntity) o[3];
            glog("puxado: dist=" + String.format("%.1f", f.distanceTo(sp)) + " voando=" + com.lanterna.capability.ModCapabilities.get(sp).map(com.lanterna.capability.RingData::flightEnabled).orElse(false)); }));
        at(80, () -> server(sp -> glog("depois: voando=" + com.lanterna.capability.ModCapabilities.get(sp).map(com.lanterna.capability.RingData::flightEnabled).orElse(false))));
        at(10, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.50.1: resistência a construtos, recarga da defesa, prova da Bateria no lugar certo, missão da Gênese. */
    private static void sceneRev0501() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(30, () -> { cmd("gamemode survival"); cmd("lantern ring green"); cmd("lantern corrupcao 0"); cmd("lantern full"); cmd("effect clear @s"); });
        // 1) quantos golpes de construto (25) um nível 60 aguenta de outro nível 60
        at(20, () -> server(sp -> {
            com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> { d.setXp(com.lanterna.tropa.Nivel.total(60)); d.setMorte(0); });
            com.lanterna.tropa.Nivel.aplicar(sp);
            var fake = net.minecraftforge.common.util.FakePlayerFactory.get(sp.serverLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.fromString("55555555-2222-3333-4444-555555555555"), "Rival"));
            var g = com.lanterna.corps.BuiltinCorps.RED;
            com.lanterna.capability.ModCapabilities.get(fake).ifPresent(r -> { r.equipment().setStackInSlot(0, com.lanterna.item.PowerRingItem.create(g.id(), g.color(), -1)); r.refresh(g.id(), g.color(), 1000, 1000); });
            com.lanterna.mission.LoreCapability.get(fake).ifPresent(d -> d.setXp(com.lanterna.tropa.Nivel.total(60)));
            for (double res : new double[]{0.0, 0.4}) { com.lanterna.LanternaConfig.PVP_RESIST_CONSTRUTOS.set(res); boolean poder = true;
                sp.setHealth(sp.getMaxHealth());
                int n = 0;
                while (sp.isAlive() && sp.getHealth() > 0.5f && n < 200) {
                    sp.invulnerableTime = 0;
                    if (poder) com.lanterna.combate.Equilibrio.ferirComPoder(sp, sp.damageSources().playerAttack(fake), 25f);
                    else sp.hurt(sp.damageSources().generic(), 0); // só conta
                    n++;
                    if (!poder) break;
                }
                if (poder) glog("resistencia " + res + ": construto 25 (rival 60 -> eu 60, vida " + sp.getMaxHealth() + "): " + n + " golpes");
            }
            sp.setHealth(sp.getMaxHealth());
        }));
        // 2) defesa: soltar e apertar de novo na hora não liga; depois de 1,5 s liga
        at(10, () -> { mc.player.getInventory().selected = 8; mc.player.getInventory().setItem(8, net.minecraft.world.item.ItemStack.EMPTY);
            server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); })); });
        at(10, () -> { mc.options.keyUse.setDown(true); net.minecraft.client.KeyMapping.click(mc.options.keyUse.getKey()); });
        at(10, () -> { server(sp -> glog("defesa 1: " + com.lanterna.construct.Constructs.defendendo(sp))); mc.options.keyUse.setDown(false); });
        at(4, () -> { mc.options.keyUse.setDown(true); net.minecraft.client.KeyMapping.click(mc.options.keyUse.getKey()); });
        at(6, () -> { server(sp -> glog("defesa logo depois de soltar (0,5 s): " + com.lanterna.construct.Constructs.defendendo(sp))); mc.options.keyUse.setDown(false); });
        at(36, () -> { mc.options.keyUse.setDown(true); net.minecraft.client.KeyMapping.click(mc.options.keyUse.getKey()); });
        at(6, () -> { server(sp -> glog("defesa depois de 1,5 s: " + com.lanterna.construct.Constructs.defendendo(sp))); mc.options.keyUse.setDown(false); });
        // 3) prova da Bateria (Verde, em Oa): começa e continua ativa
        at(20, () -> server(sp -> {
            var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            d.completed().remove("fonte_verde_2"); d.active().remove("fonte_verde_2");
            com.lanterna.fonte.FonteDados.chamado(sp, "verde:prova", 0);
            com.lanterna.mission.MissionManager.start(sp, "fonte_verde_2");
            var oa = sp.server.getLevel(com.lanterna.space.SpaceBodies.byId("oa").dimension());
            var b = com.lanterna.fonte.FonteChamado.praca();
            oa.getChunkAt(b.offset(0, 0, -14));
            int y = oa.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.getX(), b.getZ() - 14);
            sp.teleportTo(oa, b.getX() + 0.5, y, b.getZ() - 14.5, 180, 0);
            glog("bateria em " + b.toShortString() + " ativa fonte_verde_2? " + d.isActive("fonte_verde_2"));
        }));
        at(100, () -> server(sp -> {
            var b = com.lanterna.fonte.FonteChamado.praca();
            boolean ok = com.lanterna.fonte.FonteChamado.usarBateria(sp, b);
            glog("clicou na Bateria: " + ok + " prova ativa? " + com.lanterna.fonte.ProvaFonte.ativa(sp));
        }));
        at(100, () -> server(sp -> glog("5 s depois: prova ativa? " + com.lanterna.fonte.ProvaFonte.ativa(sp) + " pos=" + sp.blockPosition().toShortString())));
        // 4) completou os anéis e ficou sem missão: a linha da Gênese começa sozinha
        at(10, () -> server(sp -> {
            var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            for (String k : new java.util.ArrayList<>(d.active().keySet())) com.lanterna.mission.MissionManager.abandon(sp, k);
            d.completed().removeIf(k -> k.startsWith("main_genese") || k.startsWith("main_"));
            d.completed().add("inicio_green_4"); d.completed().add("main_oa_1"); d.completed().add("main_oa_2"); d.completed().add("main_oa_4");
            d.setXp(com.lanterna.tropa.Nivel.total(60));
            for (var c : new String[]{"yellow", "red", "orange", "blue", "indigo", "violet"}) {
                var bc = java.util.Arrays.stream(com.lanterna.corps.BuiltinCorps.values()).filter(x -> x.id().getPath().equals(c)).findFirst().get();
                sp.getInventory().add(com.lanterna.item.PowerRingItem.create(bc.id(), bc.color(), -1));
            }
            glog("sem missao: ativas=" + d.active().keySet() + " proximo=" + com.lanterna.mission.MissionManager.nextPlanetLine(sp, d, com.lanterna.corps.BuiltinCorps.GREEN.id()));
        }));
        at(220, () -> server(sp -> { var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null); glog("10 s depois: ativas=" + d.active().keySet());
            d.completed().add("main_genese_0"); d.completed().add("main_genese_1"); d.completed().add("main_genese_2");
            d.active().keySet().removeIf(k -> k.startsWith("main_")); }));
        at(220, () -> server(sp -> { var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null); glog("parou na genese_2: ativas=" + d.active().keySet()); }));
        at(10, () -> { glog("FIM"); mc.stop(); });
    }

    /** Lê os nomes das barras de chefe na tela (teste). */
    interface Barras {
        net.minecraft.client.gui.components.BossHealthOverlay o();
        default java.util.List<String> textos() {
            try {
                var f = net.minecraft.client.gui.components.BossHealthOverlay.class.getDeclaredFields();
                for (var x : f) if (java.util.Map.class.isAssignableFrom(x.getType())) {
                    x.setAccessible(true);
                    java.util.List<String> l = new java.util.ArrayList<>();
                    for (Object ev : ((java.util.Map<?, ?>) x.get(o())).values()) l.add(((net.minecraft.world.BossEvent) ev).getName().getString());
                    return l;
                }
            } catch (Exception e) { return java.util.List.of("erro " + e); }
            return java.util.List.of();
        }
    }

    /** 0.50.2: comandos em inglês. */
    private static void sceneCmdsEn() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(20, () -> { cmd("gamemode creative"); cmd("kill @e[type=!player]"); cmd("lantern ring green"); });
        at(20, () -> { cmd("lantern summon lantern_green"); cmd("lantern summon officer_red"); cmd("lantern summon training_dummy"); cmd("lantern summon pirate"); cmd("lantern summon echo"); });
        at(20, () -> server(sp -> {
            java.util.Map<String, Integer> n = new java.util.TreeMap<>();
            for (var e : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, sp.getBoundingBox().inflate(16), x -> x != sp))
                n.merge(e.getType().builtInRegistryHolder().key().location().getPath(), 1, Integer::sum);
            glog("summon: " + n);
        }));
        at(5, () -> { mc.player.getInventory().clearContent(); cmd("lantern ship pirate_ship"); cmd("lantern technique gaze"); cmd("lantern corruption 0"); });
        at(20, () -> {
            glog("ship item: " + mc.player.getInventory().items.stream().filter(i -> !i.isEmpty()).map(i -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(i.getItem()).getPath()).toList());
            server(sp -> glog("tecnica gaze: " + com.lanterna.mission.LoreCapability.get(sp).map(d -> d.isDone("prov_olhar")).orElse(false)));
        });
        at(5, () -> { cmd("kill @e[type=!player]"); cmd("lantern summon boss_echo_devourer"); });
        at(60, () -> {
            server(sp -> {
                java.util.List<String> n = new java.util.ArrayList<>();
                for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.boss.LoreBoss.class, sp.getBoundingBox().inflate(16))) n.add(e.getType().builtInRegistryHolder().key().location().getPath());
                glog("boss invocado: " + n);
            });
            var barras = ((com.lanterna.client.devtest.DevAutoTest.Barras) () -> mc.gui.getBossOverlay());
            glog("barra do chefe: " + barras.textos());
        });
        at(5, () -> shot("boss_barra"));
        at(5, () -> cmd("guide"));
        at(20, () -> glog("tela depois de /guide: " + (mc.screen == null ? "nenhuma" : mc.screen.getClass().getSimpleName())));
        at(10, () -> { mc.setScreen(null); glog("FIM"); mc.stop(); });
    }

    private static void palco(Minecraft mc) {
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = true;
            cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("execute in minecraft:overworld run weather clear 100000"); cmd("gamemode creative"); cmd("kill @e[type=!player]"); });
        at(10, () -> cmd("execute in minecraft:overworld run tp @s 0 200 0"));
        at(60, () -> server(sp -> {
            var l = sp.serverLevel();
            for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) {
                l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, 199, z), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());
                for (int y = 200; y < 210; y++) l.setBlock(new net.minecraft.core.BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
            sp.teleportTo(l, 0.5, 200, 0.5, 0, 0);
        }));
    }

    /** 0.51: os três estágios da corrupção (anéis e traje) e o prazo de 30 min passando pelo estágio 2; Arauto. */
    private static void sceneEstagios051() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(10, () -> mc.setScreen(new net.minecraft.client.gui.screens.Screen(net.minecraft.network.chat.Component.literal("aneis")) {
            @Override public void render(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float pt) {
                g.fill(0, 0, width, height, 0xFF30343A);
                String[] cs = {"green", "yellow", "red", "blue", "violet", "indigo", "orange"};
                for (int i = 0; i < cs.length; i++) for (int e = 0; e < 4; e++) {
                    var c = com.lanterna.corps.BuiltinCorps.valueOf(cs[i].toUpperCase());
                    var st = com.lanterna.item.PowerRingItem.create(c.id(), c.color(), -1);
                    com.lanterna.item.PowerRingItem.setEstagio(st, e, e == 3 ? c.id() : null);
                    g.pose().pushPose();
                    g.pose().translate(14 + i * 88, 8 + e * 88, 0);
                    g.pose().scale(4.5f, 4.5f, 1f);
                    g.renderItem(st, 0, 0);
                    g.pose().popPose();
                }
            }
        }));
        at(20, () -> { mc.options.guiScale().set(1); mc.resizeDisplay(); });
        at(20, () -> shot("estagios_aneis"));
        at(5, () -> { mc.options.guiScale().set(0); mc.resizeDisplay(); mc.setScreen(null); });
        at(10, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); mc.options.fov().set(40); });
        for (String tropa : new String[]{"green", "red"}) {
            at(10, () -> server(sp -> { sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring " + tropa);
                com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); }); }));
            for (int nivel = 0; nivel <= 3; nivel++) {
                int nv = nivel;
                at(10, () -> server(sp -> { sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern corruption " + nv);
                    sp.removeAllEffects(); }));
                at(30, () -> server(sp -> { sp.removeAllEffects(); com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp);
                    glog("traje " + tropa + " estagio " + nv + ": estagio=" + r.estagio() + " corrupcao=" + r.corrupcao()); }); }));
                at(40, () -> shot("estagio_" + tropa + "_" + nv));
            }
            at(10, () -> server(sp -> { sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern corruption 0");
                com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> { d.setMorte(0); for (String k : new java.util.ArrayList<>(d.active().keySet())) if (k.startsWith("purif_") || k.startsWith("morte_")) d.active().remove(k); }); }));
        }
        // o prazo: 0,2 min (12 s) -> estágio 2 em ~6 s, Portador em ~12 s
        at(10, () -> server(sp -> {
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring green");
            com.lanterna.LanternaConfig.PURIFICACAO_MINUTOS.set(0.2);
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern corruption 1");
        }));
        for (int i = 0; i < 8; i++) at(40, () -> server(sp -> glog("prazo: estagio=" + com.lanterna.item.PowerRingItem.getEstagio(com.lanterna.power.EquipmentHelper.ring(sp))
                + " morte=" + com.lanterna.mission.LoreCapability.get(sp).map(com.lanterna.mission.LoreData::morte).orElse(-1)
                + " restam=" + String.format("%.1f s", com.lanterna.morte.Corrupcao.horasRestantes(sp) * 3600))));
        at(10, () -> server(sp -> {
            com.lanterna.LanternaConfig.PURIFICACAO_MINUTOS.set(30.0);
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern corruption 0");
            com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> { d.setMorte(0); d.active().keySet().removeIf(k -> k.startsWith("purif_") || k.startsWith("morte_")); });
        }));
        // morto pelo Arauto: corrompido na hora, com a linha da Purificação
        at(10, () -> server(sp -> {
            sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> d.setXp(com.lanterna.tropa.Nivel.total(5)));
            var fake = net.minecraftforge.common.util.FakePlayerFactory.get(sp.serverLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.fromString("66666666-2222-3333-4444-555555555555"), "Arauto"));
            var b = com.lanterna.corps.BuiltinCorps.BLACK;
            com.lanterna.capability.ModCapabilities.get(fake).ifPresent(r -> { r.equipment().setStackInSlot(0, com.lanterna.item.PowerRingItem.create(b.id(), b.color(), -1)); r.refresh(b.id(), b.color(), 1000, 1000); });
            com.lanterna.mission.LoreCapability.get(fake).ifPresent(d -> { d.setXp(com.lanterna.tropa.Nivel.total(150)); d.setMorte(3); });
            glog("arauto? " + com.lanterna.morte.AnelPreto.arauto(fake));
            sp.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG).putInt("lanterna_purificado", 5);
            for (int k = 0; k < 12 && sp.isAlive(); k++) { sp.invulnerableTime = 0; sp.hurt(sp.damageSources().playerAttack(fake), 1000f); }
            glog("morreu? " + !sp.isAlive() + " morte=" + com.lanterna.mission.LoreCapability.get(sp).map(com.lanterna.mission.LoreData::morte).orElse(-1));
        }));
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(60, () -> server(sp -> { var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            glog("depois do Arauto: morte=" + d.morte() + " estagio=" + com.lanterna.item.PowerRingItem.getEstagio(com.lanterna.power.EquipmentHelper.ring(sp)) + " purif ativas=" + d.active().keySet().stream().filter(k -> k.startsWith("purif_")).toList()); }));
        at(10, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.52.2: velocidade máxima da propulsão por nível e por anel (espaço e planeta). */
    private static void sceneHiper() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        String[][] casos = {{"green", "1"}, {"green", "40"}, {"green", "75"}, {"green", "150"}, {"black", "75"}, {"white", "75"}};
        for (String[] c : casos) {
            at(20, () -> server(sp -> {
                sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring " + c[0]);
                sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern full");
                com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> { d.setXp(com.lanterna.tropa.Nivel.total(Integer.parseInt(c[1]))); com.lanterna.mission.MissionManager.sync(sp, d); });
                sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); if (!r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); });
                // espaço vazio, longe dos planetas
                sp.teleportTo(sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE), 600000, 100, 600000, 0, 0);
            }));
            at(40, () -> { mc.player.setYRot(0); mc.player.setXRot(0); mc.options.keyUp.setDown(true); mc.options.keySprint.setDown(true); });
            double[] p0 = new double[3];
            for (int k = 0; k < 8; k++) at(50, () -> glog("   " + c[0] + " propulsão " + Math.round(com.lanterna.client.flight.ClientFlight.hyperFraction() * com.lanterna.client.flight.ClientFlight.hyperMax() * 20) + " b/s em " + Math.round(mc.player.getZ())));
            at(1, () -> { p0[0] = mc.player.getX(); p0[1] = mc.player.getZ(); });
            at(20, () -> { double d = Math.hypot(mc.player.getX() - p0[0], mc.player.getZ() - p0[1]);
                glog(c[0] + " nivel " + c[1] + ": " + Math.round(d) + " blocos/s no espaço (máximo calculado " + Math.round(com.lanterna.client.flight.ClientFlight.hyperMax() * 20)
                    + ", propulsão agora " + Math.round(com.lanterna.client.flight.ClientFlight.hyperFraction() * com.lanterna.client.flight.ClientFlight.hyperMax() * 20) + ")"); });
            at(1, () -> { mc.options.keyUp.setDown(false); mc.options.keySprint.setDown(false); });
        }
        at(10, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.61.7: o salto para o hiperespaço: entra, vê o túnel, tenta sair dentro de um planeta e sai depois dele. */
    /** 1.3.1: o túnel não fica preso: trocar de mundo no meio do salto, a Porta Estelar no túnel e o comando de socorro. */
    private static void sceneHiper3() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        Runnable prepara = () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring " + System.getProperty("lanterna.autotest.cor", "white"));
            sp.server.getCommands().performPrefixedCommand(src, "lantern full");
            sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); if (!r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); });
            var b = com.lanterna.space.SpaceBodies.byId("oa");
            sp.teleportTo(sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE), b.center().x + 300, b.center().y, b.center().z - b.radius() - 90000, 0, 0);
        });
        at(20, prepara);
        at(30, () -> { if (!com.lanterna.client.ClientRingData.flight) com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.network.ToggleFlightPacket()); });
        at(40, () -> glog("piloto: " + com.lanterna.client.flight.Autopilot.start(com.lanterna.client.flight.Destinations.byId("oa"))));
        waitFor(() -> com.lanterna.client.flight.HiperespacoCliente.ativo, 20 * 40);
        at(20, () -> glog("1s no túnel: " + Math.round(com.lanterna.client.flight.HiperespacoCliente.distanciaAgora()) + " blocos"));
        // a Porta Estelar no túnel: recusada
        at(5, () -> server(sp -> { com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> d.setPortal(true));
            com.lanterna.portal.PortalEstelar.pedir(sp, "earth");
            glog("porta no túnel: viajando=" + com.lanterna.portal.PortalEstelar.viajando(sp.getUUID())); }));
        // trocar de mundo no meio do salto (como a porta fazia antes)
        at(10, () -> server(sp -> sp.teleportTo(sp.server.overworld(), 0, 120, 0, 0, 0)));
        at(40, () -> glog("depois de trocar de mundo: túnel=" + com.lanterna.client.flight.HiperespacoCliente.ativo + " piloto=" + com.lanterna.client.flight.Autopilot.active()
                + " salto no servidor=" + (mc.getSingleplayerServer() != null && mc.getSingleplayerServer().getPlayerList().getPlayers().stream().anyMatch(com.lanterna.space.Hiperespaco::ativo))));
        at(10, () -> shot("hiper3_mundo"));
        // de novo no espaço; no meio do salto, o comando de socorro
        at(10, prepara);
        at(30, () -> glog("piloto 2: " + com.lanterna.client.flight.Autopilot.start(com.lanterna.client.flight.Destinations.byId("oa"))));
        waitFor(() -> com.lanterna.client.flight.HiperespacoCliente.ativo, 20 * 40);
        at(20, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack(), "lantern hiper sair")));
        at(30, () -> glog("depois do comando: túnel=" + com.lanterna.client.flight.HiperespacoCliente.ativo + " piloto=" + com.lanterna.client.flight.Autopilot.active()
                + " invisível=" + mc.player.isInvisible()));
        at(10, () -> { glog("FIM hiper3"); mc.stop(); });
    }

    private static void sceneHiper2() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        double[] alvo = new double[4];
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "lantern full");
            sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); if (!r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); });
            var b = com.lanterna.space.SpaceBodies.byId("oa");
            alvo[0] = b.center().x; alvo[1] = b.center().y; alvo[2] = b.center().z; alvo[3] = b.radius();
            // 1.500 blocos antes da superfície, olhando para o centro do planeta (+z)
            sp.teleportTo(sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE), alvo[0], alvo[1], alvo[2] - alvo[3] - 7000, 0, 0);
            glog("planeta oa centro z=" + Math.round(alvo[2]) + " raio=" + Math.round(alvo[3]));
        }));
        at(30, () -> { if (!com.lanterna.client.ClientRingData.flight) com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.network.ToggleFlightPacket()); });
        at(30, () -> { glog("anel=" + com.lanterna.client.ClientRingData.hasRing + " voo=" + com.lanterna.client.ClientRingData.flight + " ativo=" + com.lanterna.client.ClientRingData.active
                + " dim=" + mc.player.level().dimension().location() + " z=" + Math.round(mc.player.getZ()));
            mc.player.setYRot(0); mc.player.setXRot(0); mc.options.keyUp.setDown(true); mc.options.keySprint.setDown(true); });
        // 1) voando sozinho: a hiperpropulsão de sempre (sem túnel)
        at(120, () -> glog("um Ctrl só: hyperOn=" + com.lanterna.client.flight.ClientFlight.hyperOn() + String.format(" vel=%.0f b/s", mc.player.getDeltaMovement().length() * 20)));
        at(1, () -> mc.options.keySprint.setDown(false));
        at(3, () -> mc.options.keySprint.setDown(true));
        at(3, () -> mc.options.keySprint.setDown(false));
        at(3, () -> mc.options.keySprint.setDown(true));
        at(100, () -> { glog("dois toques: hyperOn=" + com.lanterna.client.flight.ClientFlight.hyperOn() + " tunel=" + com.lanterna.client.flight.HiperespacoCliente.ativo
                + String.format(" vel=%.0f b/s", mc.player.getDeltaMovement().length() * 20)); shot("hiper_sozinho"); });
        at(2, () -> { mc.options.keyUp.setDown(false); mc.options.keySprint.setDown(false); });
        at(40, () -> server(sp -> sp.teleportTo(sp.serverLevel(), alvo[0] + 300, alvo[1], alvo[2] - alvo[3] - 40000, 0, 0)));
        // 2) piloto automático: o salto com o túnel, direto até perto de Oa
        at(40, () -> glog("piloto: " + com.lanterna.client.flight.Autopilot.start(com.lanterna.client.flight.Destinations.byId("oa")).getString()));
        waitFor(() -> com.lanterna.client.flight.HiperespacoCliente.ativo, 20 * 40);
        at(1, () -> glog("piloto entrou no hiperespaço em z=" + Math.round(mc.player.getZ())));
        at(20, () -> { glog("no túnel: " + Math.round(com.lanterna.client.flight.HiperespacoCliente.distanciaAgora()) + " blocos em ~1 s"); shot("hiper_tunel"); });
        waitFor(() -> !com.lanterna.client.flight.HiperespacoCliente.ativo, 20 * 60);
        at(5, () -> { double d = mc.player.position().distanceTo(new net.minecraft.world.phys.Vec3(alvo[0], alvo[1], alvo[2])) - alvo[3];
            glog("piloto saiu: " + Math.round(com.lanterna.client.flight.HiperespacoCliente.ultimaDistancia) + " blocos; faltam " + Math.round(d) + " até a superfície"); });
        waitFor(() -> !mc.player.level().dimension().equals(com.lanterna.space.SpaceBodies.SPACE), 20 * 60);
        at(10, () -> glog("chegou em " + mc.player.level().dimension().location() + " piloto=" + com.lanterna.client.flight.Autopilot.active()));
        at(10, () -> { glog("FIM hiper2"); mc.stop(); });
    }

    /** 1.0.3: o túnel do hiperespaço é físico (em volta do jogador no mundo): primeira pessoa, F5 de trás, F5 de frente e de lado. */
    private static void sceneTunel3d() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        double[] alvo = new double[4];
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring " + System.getProperty("lanterna.autotest.cor", "green"));
            sp.server.getCommands().performPrefixedCommand(src, "lantern full");
            sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); if (!r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); });
            var b = com.lanterna.space.SpaceBodies.byId("oa");
            alvo[0] = b.center().x; alvo[1] = b.center().y; alvo[2] = b.center().z; alvo[3] = b.radius();
            sp.teleportTo(sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE), alvo[0] + 300, alvo[1], alvo[2] - alvo[3] - 60000, 0, 0);
        }));
        at(30, () -> { if (!com.lanterna.client.ClientRingData.flight) com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.network.ToggleFlightPacket()); });
        at(40, () -> { mc.options.hideGui = true; var erroPiloto = com.lanterna.client.flight.Autopilot.start(com.lanterna.client.flight.Destinations.byId("oa")); glog("piloto: " + (erroPiloto == null ? "ok" : erroPiloto.getString())); });
        waitFor(() -> com.lanterna.client.flight.HiperespacoCliente.ativo, 20 * 40);
        at(1, () -> { glog("entrou no hiperespaço"); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); });
        at(5, () -> shot("tunel3d_entrando"));
        at(20, () -> { glog(String.format("primeira pessoa: olhar=%.1f/%.1f túnel=%.1f/%.1f", mc.player.getYRot(), mc.player.getXRot(),
                com.lanterna.client.flight.HiperespacoCliente.yawEixo(), com.lanterna.client.flight.HiperespacoCliente.pitchEixo())); shot("tunel3d_1p"); });
        at(2, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        at(10, () -> shot("tunel3d_f5"));
        // olhando para o lado: o corpo continua apontado para o fim do túnel (só a câmera vira)
        at(2, () -> { mc.player.setYRot(mc.player.getYRot() + 70); mc.player.setXRot(15); });
        at(30, () -> { glog(String.format("olhando de lado (1,5 s depois, sem o piloto puxar de volta): corpo=%.0f túnel=%.0f olhar=%.0f", mc.player.yBodyRot,
                com.lanterna.client.flight.HiperespacoCliente.yawEixo(), mc.player.getYRot())); shot("tunel3d_f5_olhando"); });
        at(2, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        at(10, () -> shot("tunel3d_f5_frente"));
        at(2, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); com.lanterna.client.camera.CameraTeste.desloc = new double[]{4, 1.5, -3}; });
        at(10, () -> shot("tunel3d_lado"));
        at(2, () -> { com.lanterna.client.camera.CameraTeste.desloc = null; mc.options.hideGui = false; });
        at(10, () -> shot("tunel3d_painel"));
        waitFor(() -> !com.lanterna.client.flight.HiperespacoCliente.ativo, 20 * 60);
        at(5, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); glog("saiu do hiperespaço: " + Math.round(com.lanterna.client.flight.HiperespacoCliente.ultimaDistancia) + " blocos"); });
        at(10, () -> shot("tunel3d_saiu"));
        at(10, () -> { glog("FIM tunel3d"); mc.stop(); });
    }

    /** 1.0.3: a nave salta para o hiperespaço pelo mapa do piloto (túnel para quem está nela, rastro para quem está fora). */
    /** 1.0.3: as estátuas sozinhas no palco (de frente, de lado e de costas), com uma skin de teste. */
    private static void sceneEstatuaPose() {
        Minecraft mc = Minecraft.getInstance();
        palco(mc);
        at(40, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern hall reveal");
            var l = sp.serverLevel();
            String[] h = {"shadow", "pizzaman"};
            for (int i = 0; i < 2; i++) {
                var e = com.lanterna.hall.HallEntities.ESTATUA.get().create(l);
                e.setHeroi(h[i]);
                e.moveTo(-3 + i * 6 + 0.5, 200, 0.5, 0f, 0f);
                l.addFreshEntity(e);
            }
        }));
        at(40, () -> com.lanterna.client.hall.EstatuaRenderer.skinTeste = new net.minecraft.resources.ResourceLocation("textures/entity/player/wide/steve.png"));
        // de frente (as estátuas olham para o sul, +z)
        at(10, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 0.5, 202.5, 8.5, 180f, 8f)));
        at(60, () -> shot("pose_frente"));
        at(10, () -> server(sp -> { for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.hall.EstatuaEntity.class, sp.getBoundingBox().inflate(30))) { e.setYRot(90f); e.yRotO = 90f; } sp.teleportTo(sp.serverLevel(), 0.5, 202.5, 8.5, 180f, 8f); }));
        at(60, () -> shot("pose_lado"));
        at(10, () -> server(sp -> { for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.hall.EstatuaEntity.class, sp.getBoundingBox().inflate(30))) { e.setYRot(180f); e.yRotO = 180f; } sp.teleportTo(sp.serverLevel(), 0.5, 202.5, 8.5, 180f, 8f); }));
        at(60, () -> shot("pose_costas"));
        at(10, () -> { com.lanterna.client.hall.EstatuaRenderer.skinTeste = null; server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern hall hide");
            for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.hall.EstatuaEntity.class, sp.getBoundingBox().inflate(30))) { e.setYRot(0f); e.yRotO = 0f; } sp.teleportTo(sp.serverLevel(), 0.5, 202.5, 8.5, 180f, 8f); }); });
        at(60, () -> shot("pose_sombra"));
        at(10, () -> server(sp -> { for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.hall.EstatuaEntity.class, sp.getBoundingBox().inflate(30))) { e.setYRot(90f); e.yRotO = 90f; } sp.teleportTo(sp.serverLevel(), 0.5, 202.5, 8.5, 180f, 8f); }));
        at(40, () -> shot("pose_sombra_lado"));
        at(10, () -> mc.stop());
    }

    /** 1.0.3: os anéis 3D nas mãos das estátuas, de perto, e a estátua grande. */
    private static void sceneEstatuaAnel() {
        Minecraft mc = Minecraft.getInstance();
        palco(mc);
        at(40, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern hall reveal");
            var l = sp.serverLevel();
            String[] h = {"shadow", "pizzaman"};
            for (int i = 0; i < 2; i++) {
                var e = com.lanterna.hall.HallEntities.ESTATUA.get().create(l);
                e.setHeroi(h[i]);
                e.moveTo(-3 + i * 6 + 0.5, 200, 0.5, 0f, 0f);
                l.addFreshEntity(e);
            }
        }));
        at(10, () -> server(sp -> { sp.getAbilities().flying = true; sp.onUpdateAbilities(); sp.teleportTo(sp.serverLevel(), -4.0, 201.0, 3.0, 180f, 31f); }));
        at(60, () -> shot("anel_shadow_perto"));
        at(10, () -> server(sp -> sp.teleportTo(sp.serverLevel(), -5.6, 200.9, 2.4, 215f, 30f)));
        at(40, () -> shot("anel_shadow_lado"));
        at(10, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 2.9, 202.5, 2.4, 180f, 6f)));
        at(40, () -> shot("anel_pizzaman_frente"));
        at(10, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 2.9, 202.5, -1.6, 0f, 6f)));
        at(40, () -> shot("anel_pizzaman_costas"));
        at(10, () -> server(sp -> {
            for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.hall.EstatuaEntity.class, sp.getBoundingBox().inflate(40))) e.discard();
            var e = com.lanterna.hall.HallEntities.ESTATUA.get().create(sp.serverLevel());
            e.setHeroi("shadow"); e.setTamanho(com.lanterna.hall.HallHerois.GIGANTE);
            e.moveTo(0.5, 200, 0.5, 0f, 0f);
            sp.serverLevel().addFreshEntity(e);
            sp.teleportTo(sp.serverLevel(), 10.5, 203, 12.5, 140f, -14f); }));
        at(80, () -> { glog("camera " + mc.player.position() + " olho " + mc.player.getEyeY()); shot("anel_gigante"); });
        at(10, () -> server(sp -> sp.teleportTo(sp.serverLevel(), -2.5, 208.5, 9.0, 165f, 24f)));
        at(60, () -> shot("anel_gigante_perto"));
        at(10, () -> server(sp -> sp.teleportTo(sp.serverLevel(), -6.0, 205.6, 2.6, 270f, 18f)));
        at(60, () -> shot("anel_gigante_lado"));
        at(10, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 2.2, 205.6, 6.0, 160f, 30f)));
        at(60, () -> shot("anel_gigante_lado2"));
        at(10, () -> server(sp -> sp.teleportTo(sp.serverLevel(), -1.5, 205.0, 8.0, 180f, 20f)));
        at(60, () -> shot("anel_gigante_frente"));
        at(10, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern hall hide"); }));
        at(60, () -> shot("anel_gigante_sombra"));
        at(10, () -> mc.stop());
    }

    /** 1.0.3: o segundo salão do Hall, só na Fonte laranja, com a estátua grande do Shadow. */
    /** 1.1: os setores do universo (o aviso do anel ao entrar em cada setor). */
    private static void sceneSetores() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(20, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); cmd("gamemode creative"); cmd("lantern ring green"); });
        double[][] pontos = {{2000, 2000}, {-205000, -290000}, {-100000, -500000}, {420000, 420000}, {5000, -195000}};
        String[] nomes = {"terra", "korugar", "ryut", "longe", "proibido"};
        for (int i = 0; i < pontos.length; i++) {
            double[] q = pontos[i];
            String n = nomes[i];
            at(20, () -> server(sp -> { sp.teleportTo(sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE), q[0], 1200, q[1], 0f, 0f);
                sp.getAbilities().flying = true; sp.onUpdateAbilities(); }));
            waitFor(() -> mc.level.dimension().location().getPath().equals("space") && mc.screen == null, 900);
            at(70, () -> shot("setor_" + n));
        }
        // o mapa (J) visto da Terra: os planetas das Tropas mais longe ficam marcados na borda
        at(20, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 2000, 1200, 2000, 0f, 0f)));
        at(60, () -> mc.setScreen(new com.lanterna.client.screen.StarMapScreen()));
        at(40, () -> shot("setor_mapa"));
        // filtro: tira os planetas não explorados (ficam Tropas, lendários, explorados, sóis e buracos negros)
        at(10, () -> { try { var f = com.lanterna.client.screen.StarMapScreen.class.getDeclaredField("ATIVOS"); f.setAccessible(true);
            ((java.util.Set<?>) f.get(null)).removeIf(o -> o.toString().equals("OUTROS")); } catch (Exception ex) { glog("filtro: " + ex); }
            mc.setScreen(new com.lanterna.client.screen.StarMapScreen()); });
        at(40, () -> shot("setor_mapa_filtro"));
        at(40, () -> mc.stop());
    }

    /** 1.1: saga do Parallax, Capítulo 1 (O Despertar), do começo ao fim, com fotos. */
    private static void sceneParallax1() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(20, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); cmd("gamemode creative"); cmd("lantern ring green"); });
        at(10, () -> server(sp -> {
            var d = com.lanterna.mission.MissionManager.data(sp);
            for (String k : new java.util.ArrayList<>(d.active().keySet())) if (k.startsWith("necron_") || k.startsWith("parallax_")) com.lanterna.mission.MissionManager.abandon(sp, k);
            d.completed().removeIf(k -> k.startsWith("parallax_"));
            com.lanterna.parallax.Despertar.zerar(sp);
            com.lanterna.necron.SagaNecron.tag(sp).putString("proxima_saga", "heroi");
            com.lanterna.lore.LoreWorldData.get(sp.server).markSite(com.lanterna.necron.ProximaSaga.PARALLAX);
        }));
        // a visão: o olho, as rachaduras e a fuga
        waitFor(() -> com.lanterna.client.necron.CenaMundo.ativa(), 400);
        at(60, () -> shot("par_olho"));
        at(75, () -> shot("par_racha"));
        at(85, () -> shot("par_foge"));
        waitFor(() -> !com.lanterna.client.necron.CenaMundo.ativa(), 400);
        at(10, () -> server(sp -> glog("cap1: parallax_1 ativa=" + com.lanterna.mission.MissionManager.data(sp).isActive("parallax_1"))));
        // Korugar: a prisão vazia
        at(10, () -> server(sp -> { var lv = sp.server.getLevel(com.lanterna.space.SpaceBodies.byId("korugar").dimension());
            var h = com.lanterna.lore.PlanetLore.HUB; sp.teleportTo(lv, h.getX() + 70.5, 160, h.getZ() + 0.5, 90, 20);
            sp.getAbilities().flying = true; sp.onUpdateAbilities(); }));
        waitFor(() -> mc.level.dimension().location().getPath().contains("korugar") && mc.screen == null, 900);
        at(80, () -> server(sp -> { var h = com.lanterna.lore.PlanetLore.HUB; var l = sp.serverLevel();
            int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, h.getX() + 22, h.getZ() + 4);
            sp.teleportTo(l, h.getX() + 22.5, y + 1, h.getZ() + 4.5, 90, 0); }));
        waitFor(() -> com.lanterna.client.necron.CenaMundo.ativa(), 200);
        at(40, () -> shot("par_prisao_1"));
        at(90, () -> shot("par_prisao_2"));
        waitFor(() -> !com.lanterna.client.necron.CenaMundo.ativa(), 400);
        at(30, () -> server(sp -> glog("cap1: parallax_2 ativa=" + com.lanterna.mission.MissionManager.data(sp).isActive("parallax_2"))));
        // as três marcas
        for (int i = 1; i <= 3; i++) {
            int n = i;
            at(10, () -> server(sp -> { var m = com.lanterna.parallax.Despertar.marca(n); var l = sp.serverLevel();
                l.getChunk(m.getX() >> 4, m.getZ() >> 4);
                int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, m.getX() + 3, m.getZ() + 3);
                sp.teleportTo(l, m.getX() + 3.5, y + 6, m.getZ() + 3.5, 135, 35); }));
            at(130, () -> { if (n == 1) shot("par_marca"); });
            at(10, () -> server(sp -> glog("cap1: marca " + n + " lida=" + com.lanterna.fonte.FonteDados.chamado(sp, "parallax:rastro_" + n))));
        }
        at(30, () -> server(sp -> glog("cap1: parallax_3 ativa=" + com.lanterna.mission.MissionManager.data(sp).isActive("parallax_3"))));
        // o ninho: duas ondas
        at(10, () -> server(sp -> { var m = com.lanterna.parallax.Despertar.ninho(); var l = sp.serverLevel();
            l.getChunk(m.getX() >> 4, m.getZ() >> 4);
            int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, m.getX(), m.getZ());
            sp.teleportTo(l, m.getX() + 9.5, y + 9, m.getZ() + 9.5, 135, 38); }));
        at(80, () -> shot("par_ninho"));
        for (int onda = 1; onda <= 2; onda++) {
            int o = onda;
            at(20, () -> server(sp -> { var l = sp.serverLevel();
                var vivas = l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(80), x -> x.getTags().contains(com.lanterna.parallax.Despertar.CRIA));
                glog("cap1: onda " + o + " criaturas=" + vivas.size() + " onda_salva=" + com.lanterna.fonte.FonteDados.chamado(sp, "parallax:onda"));
                for (var x : vivas) x.kill(); }));
            at(40, () -> {});
        }
        at(30, () -> shot("par_fim"));
        at(20, () -> server(sp -> { var d = com.lanterna.mission.MissionManager.data(sp);
            glog("cap1: ninho=" + com.lanterna.fonte.FonteDados.chamado(sp, "parallax:ninho") + " parallax_3 feita=" + d.isDone("parallax_3")); }));
        at(40, () -> mc.stop());
    }

    /** 1.1: saga do Parallax, Capítulo 2 (A Cidade Perdida): Porto Celeste, a tempestade, a busca e a cidade de luz. */
    /** 1.6.1: os feridos no espaço com o corpo da Tropa (deitados, abertos, um sem braço) e o envio a Oa na cúpula. */
    private static void sceneFeridos() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(20, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = true; cmd("gamemode creative"); cmd("lantern ring green"); cmd("lantern full"); });
        at(10, () -> server(sp -> {
            var d = com.lanterna.mission.MissionManager.data(sp);
            for (String k : new java.util.ArrayList<>(d.active().keySet())) if (k.startsWith("necron_") || k.startsWith("parallax_")) com.lanterna.mission.MissionManager.abandon(sp, k);
            d.completed().removeIf(k -> k.startsWith("parallax_"));
            for (int i = 1; i <= 7; i++) d.completed().add("parallax_" + i);
            com.lanterna.necron.SagaNecron.tag(sp).putString("proxima_saga", "heroi");
            com.lanterna.parallax.RastroAneis.zerar(sp);
            com.lanterna.mission.MissionManager.start(sp, "parallax_8");
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); if (!r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); });
        }));
        java.util.function.Supplier<Boolean> emCena = () -> com.lanterna.client.necron.CenaMundo.ativa();
        for (int i = 1; i <= 2; i++) {
            final int n = i;
            // de longe primeiro (fora do raio de socorro), para a foto do corpo
            at(20, () -> server(sp -> { var b = com.lanterna.parallax.RastroAneis.ferido(n);
                sp.teleportTo(sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE), b.getX() + 0.5, b.getY() + 4.2, b.getZ() + 0.5, 0, 90); }));
            at(40, () -> shot("feridos_corpo_" + n));
            at(1, () -> server(sp -> { var b = com.lanterna.parallax.RastroAneis.ferido(n);
                sp.teleportTo(sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE), b.getX() + 3.5, b.getY() + 1.6, b.getZ() + 0.5, 90, 15); }));
            at(15, () -> shot("feridos_lado_" + n));
            at(5, () -> server(sp -> glog("feridos: " + n + " lanternas=" + sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(40),
                    e -> e.getTags().contains("lanterna_ferido")).stream().map(e -> e.getName().getString() + "/" + e.ferido()).toList())));
            at(5, () -> server(sp -> { var b = com.lanterna.parallax.RastroAneis.ferido(n);
                sp.teleportTo(sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE), b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 4.5, 180, 10); }));
            waitFor(emCena::get, 300);
            at(20, () -> shot("feridos_cupula_" + n));
            at(50, () -> shot("feridos_envio_" + n));
            at(30, () -> shot("feridos_envio_b_" + n));
            waitFor(() -> !emCena.get(), 300);
            at(10, () -> server(sp -> { var b = com.lanterna.parallax.RastroAneis.ferido(n);
                glog("feridos: depois do envio " + n + " sobrou=" + sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, new net.minecraft.world.phys.AABB(b).inflate(400),
                    e -> e.getTags().contains("lanterna_ferido")).size()); }));
        }
        at(20, () -> mc.stop());
    }

    /** 1.4: saga do Parallax, Capítulo 3 (O Rastro de Anéis): os feridos no espaço, as sentinelas, a memória e Oa. */
    private static void sceneParallax3() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(20, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); cmd("gamemode creative"); cmd("lantern ring green"); cmd("lantern full"); });
        at(10, () -> server(sp -> {
            var d = com.lanterna.mission.MissionManager.data(sp);
            for (String k : new java.util.ArrayList<>(d.active().keySet())) if (k.startsWith("necron_") || k.startsWith("parallax_")) com.lanterna.mission.MissionManager.abandon(sp, k);
            d.completed().removeIf(k -> k.startsWith("parallax_"));
            for (int i = 1; i <= 7; i++) d.completed().add("parallax_" + i);
            com.lanterna.necron.SagaNecron.tag(sp).putString("proxima_saga", "heroi");
            com.lanterna.necron.SagaNecron.tag(sp).putBoolean("parallax_cap1", true);
            com.lanterna.parallax.RastroAneis.zerar(sp);
            com.lanterna.mission.MissionManager.start(sp, "parallax_8");
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); if (!r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); });
        }));
        java.util.function.Supplier<Boolean> emCena = () -> com.lanterna.client.necron.CenaMundo.ativa();
        for (int i = 1; i <= 2; i++) {
            final int n = i;
            at(20, () -> server(sp -> { var b = com.lanterna.parallax.RastroAneis.ferido(n);
                sp.teleportTo(sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE), b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 4.5, 180, 10); }));
            at(60, () -> { if (n == 1) shot("rastro_corpo"); });
            waitFor(emCena::get, 300);
            at(30, () -> { if (n == 1) shot("rastro_envio_1"); });
            at(70, () -> { if (n == 1) shot("rastro_envio_2"); });
            waitFor(() -> mc.getSingleplayerServer() != null && mc.getSingleplayerServer().getPlayerList().getPlayers().stream()
                    .allMatch(sp -> com.lanterna.fonte.FonteDados.chamado(sp, "parallax:ferido_" + n) >= 1), 400);
            at(5, () -> server(sp -> glog("cap3: corpo " + n + " enviado=" + com.lanterna.fonte.FonteDados.chamado(sp, "parallax:ferido_" + n))));
        }
        at(20, () -> server(sp -> { glog("cap3: parallax_9=" + com.lanterna.mission.MissionManager.data(sp).isActive("parallax_9"));
            var b = com.lanterna.parallax.RastroAneis.ferido(3);
            sp.teleportTo(sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE), b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 4.5, 180, 10); }));
        // as sentinelas: duas ondas (o teste derrota cada uma depois da foto)
        for (int w = 1; w <= 2; w++) {
            final int onda = w;
            at(40, () -> server(sp -> glog("cap3: onda " + onda + " sentinelas=" + sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(60),
                    m -> m.getTags().contains(com.lanterna.parallax.Despertar.CRIA)).size())));
            at(10, () -> { if (onda == 1) shot("rastro_sentinelas"); });
            at(5, () -> server(sp -> sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(120),
                    m -> m.getTags().contains(com.lanterna.parallax.Despertar.CRIA)).forEach(m -> m.kill())));
        }
        at(40, () -> shot("rastro_tavo"));
        waitFor(emCena::get, 400);
        at(60, () -> shot("rastro_memoria_1"));
        at(80, () -> shot("rastro_memoria_2"));
        at(40, () -> shot("rastro_memoria_3"));
        at(70, () -> shot("rastro_memoria_4"));
        waitFor(() -> !emCena.get(), 200);
        waitFor(emCena::get, 100);
        at(80, () -> shot("rastro_tavo_envio"));
        waitFor(() -> mc.getSingleplayerServer() != null && mc.getSingleplayerServer().getPlayerList().getPlayers().stream()
                .allMatch(sp -> com.lanterna.mission.MissionManager.data(sp).isActive("parallax_10")), 400);
        at(5, () -> server(sp -> glog("cap3: memoria=" + com.lanterna.fonte.FonteDados.chamado(sp, "parallax:memoria") + " parallax_10=" + com.lanterna.mission.MissionManager.data(sp).isActive("parallax_10")
                + " projeções=" + sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, sp.getBoundingBox().inflate(300), e -> e.role().startsWith("dario")).size())));
        // Oa: o Mestre Toran
        at(10, () -> server(sp -> { var oa = sp.server.getLevel(com.lanterna.space.SpaceBodies.byId("oa").dimension());
            oa.getChunk(0, 0);
            int y = oa.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 6, 6);
            var h = com.lanterna.parallax.MissoesParallax.mission("parallax_10").objectives().get(0).pos(); oa.getChunk(h.getX() >> 4, h.getZ() >> 4); y = oa.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, h.getX() + 8, h.getZ() + 8); glog("cap3: bateria de oa em " + h.toShortString());
            sp.teleportTo(oa, h.getX() + 8.5, y + 1, h.getZ() + 8.5, 135, 0); }));
        waitFor(() -> mc.getSingleplayerServer() != null && mc.getSingleplayerServer().getPlayerList().getPlayers().stream()
                .allMatch(sp -> com.lanterna.fonte.FonteDados.chamado(sp, "parallax:oa") >= 1), 600);
        at(20, () -> shot("rastro_oa_fim"));
        at(5, () -> server(sp -> glog("cap3: oa=" + com.lanterna.fonte.FonteDados.chamado(sp, "parallax:oa") + " parallax_10 feita=" + com.lanterna.mission.MissionManager.data(sp).isDone("parallax_10"))));
        at(10, () -> { glog("FIM parallax3"); mc.stop(); });
    }

    /** 1.7.0: o anel verde fraco no Capítulo 5 (sobrevivência: o criativo enche o anel). */
    /** 1.8.0: o Setor Proibido: a galáxia, o portão, o salto rápido do Arauto e os biomas da Dimensão das Entidades. */
    private static void sceneProibido() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        net.minecraft.world.phys.Vec3 C = com.lanterna.space.Setores.CENTRO;
        net.minecraft.world.phys.Vec3 terra = com.lanterna.space.SpaceBodies.EARTH.center().subtract(C);
        net.minecraft.world.phys.Vec3 F = new net.minecraft.world.phys.Vec3(terra.x, 0, terra.z).normalize(), Rr = new net.minecraft.world.phys.Vec3(0, 1, 0).cross(F).normalize();
        var espaco = com.lanterna.space.SpaceBodies.SPACE;
        java.util.function.BiConsumer<net.minecraft.world.phys.Vec3, net.minecraft.world.phys.Vec3> ir = (de, alvo) -> server(sp -> {
            net.minecraft.world.phys.Vec3 d = alvo.subtract(de).normalize();
            float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z)), pitch = (float) -Math.toDegrees(Math.asin(d.y));
            sp.teleportTo(sp.server.getLevel(espaco), de.x, de.y, de.z, yaw, pitch);
            sp.getAbilities().flying = true; sp.onUpdateAbilities(); sp.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        });
        java.util.function.BiConsumer<net.minecraft.world.phys.Vec3, net.minecraft.world.phys.Vec3> mirar = (de, alvo) -> { net.minecraft.world.phys.Vec3 d = alvo.subtract(de).normalize();
            look((float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.asin(d.y))); };
        at(40, () -> { cmd("gamemode creative"); mc.options.hideGui = true; server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "time set 18000");
            var d = com.lanterna.arauto.ArautoDados.get(sp.server);
            d.libertar("verde", sp.getUUID(), sp.getGameProfile().getName(), "confianca", 100, 100, sp.serverLevel().getGameTime());
            com.lanterna.proibido.SetorProibido.enviar(sp, true);
            sp.getAbilities().invulnerable = true; sp.onUpdateAbilities();
            glog("proibido: centro=" + C + " dist terra=" + (int) C.distanceTo(com.lanterna.space.SpaceBodies.EARTH.center()) + " arauto=" + com.lanterna.arauto.Arautos.eArauto(sp)
                    + " setor=" + com.lanterna.space.Setores.em(sp.server, C.x, C.z));
            for (var b : com.lanterna.space.SpaceBodies.TODOS) if (b.center().distanceTo(C) < 40000) glog("proibido: PERTO DEMAIS " + b.id());
        }); });
        at(20, () -> glog("proibido: destino no mapa=" + (com.lanterna.client.flight.Destinations.proibido() != null) + " arauto cliente=" + com.lanterna.client.space.ProibidoRender.arauto));
        // a galáxia de longe, mais perto, e por dentro
        net.minecraft.world.phys.Vec3[] pontos = {C.add(F.scale(70000)).add(0, 9000, 0), C.add(F.scale(20000)).add(0, 5000, 0), C.add(F.scale(6000)).add(Rr.scale(3000)).add(0, 1200, 0), C.add(F.scale(2500)).add(0, 400, 0)};
        String[] nomes = {"proibido_galaxia_longe", "proibido_galaxia_perto", "proibido_galaxia_dentro", "proibido_galaxia_miolo"};
        for (int i = 0; i < pontos.length; i++) { int k = i;
            at(10, () -> ir.accept(pontos[k], C));
            at(60, () -> mirar.accept(pontos[k], C));
            at(10, () -> shot(nomes[k])); }
        // o portão
        net.minecraft.world.phys.Vec3[] cams = {C.add(F.scale(420)).add(0, 40, 0), C.add(F.scale(230)).add(Rr.scale(200)).add(0, -30, 0), C.add(F.scale(140)).add(0, 10, 0)};
        String[] cn = {"proibido_portao", "proibido_portao_lado", "proibido_portao_perto"};
        for (int i = 0; i < cams.length; i++) { int k = i;
            at(10, () -> ir.accept(cams[k], C.add(0, k == 1 ? 20 : 0, 0)));
            at(50, () -> mirar.accept(cams[k], C.add(0, k == 1 ? 20 : 0, 0)));
            at(10, () -> shot(cn[k])); }
        // quem não é Arauto é empurrado
        at(5, () -> server(sp -> { com.lanterna.arauto.ArautoDados.get(sp.server).prender("verde"); sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); }));
        at(5, () -> ir.accept(C.add(F.scale(150)), C));
        at(20, () -> server(sp -> glog("proibido: sem arauto, distancia do portao=" + (int) sp.position().distanceTo(C) + " (empurrado se > 420)")));
        at(5, () -> server(sp -> { var d = com.lanterna.arauto.ArautoDados.get(sp.server);
            d.libertar("verde", sp.getUUID(), sp.getGameProfile().getName(), "confianca", 100, 100, sp.serverLevel().getGameTime());
            sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE); sp.getAbilities().invulnerable = true; sp.onUpdateAbilities();
            com.lanterna.proibido.SetorProibido.enviar(sp, true); }));
        // o salto: do lado da Terra até o portão pelo piloto automático
        long[] t0 = new long[1];
        at(10, () -> ir.accept(new net.minecraft.world.phys.Vec3(0, 150, 2500), C));
        at(60, () -> { mc.options.hideGui = false; t0[0] = mc.level.getGameTime();
            glog("proibido: piloto " + com.lanterna.client.flight.Autopilot.start(com.lanterna.client.flight.Destinations.proibido())); });
        at(200, () -> shot("proibido_salto"));
        waitFor(() -> mc.player != null && mc.player.level().dimension().equals(com.lanterna.proibido.SetorProibido.ENTIDADES), 2400);
        at(1, () -> glog("proibido: chegou em " + (mc.level.getGameTime() - t0[0]) / 20.0 + " s, dim=" + mc.player.level().dimension().location()));
        at(80, () -> { mc.options.hideGui = true; look(mc.player.getYRot(), 15); });
        at(20, () -> shot("proibido_chegada"));
        // os sete biomas
        String[] cores = {"verde", "vermelho", "laranja", "amarelo", "azul", "indigo", "violeta"};
        for (String cor : cores) {
            at(5, () -> server(sp -> {
                var l = sp.serverLevel();
                var alvo = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME, com.lanterna.LanternaMod.id("entidades_" + cor));
                var achou = l.findClosestBiome3d(h -> h.is(alvo), sp.blockPosition(), 12000, 64, 64);
                if (achou == null) { glog("proibido: bioma " + cor + " NAO achado"); return; }
                var b = achou.getFirst();
                // um pouco para dentro do bioma
                net.minecraft.world.phys.Vec3 v = com.lanterna.util.LugarSeguro.superficie(l, b.getX() + 40, b.getZ() + 40);
                sp.teleportTo(l, b.getX() + 40.5, v.y + 28, b.getZ() + 40.5, 45, 28);
                sp.getAbilities().flying = true; sp.onUpdateAbilities();
                glog("proibido: bioma " + cor + " em " + b + " dist=" + (int) Math.sqrt(b.distSqr(sp.blockPosition())));
            }));
            at(120, () -> look(45, 28));
            at(10, () -> shot("proibido_bioma_" + cor));
        }
        // voando alto volta para o espaço, ao lado do portão
        at(5, () -> server(sp -> sp.teleportTo(sp.getX(), 335, sp.getZ())));
        at(40, () -> glog("proibido: voltou para " + mc.player.level().dimension().location() + " a " + (int) mc.player.position().distanceTo(C) + " do portao"));
        at(20, () -> { glog("AUTOTEST done"); mc.stop(); });
    }

    /** 1.8.1: o comando de Arauto, a barra das entidades, a escolha (Alt+B) e o tamanho da forma com a câmera F5. */
    private static void sceneArautoBarra() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        java.util.function.Consumer<String> comando = c -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4);
            int r = sp.server.getCommands().performPrefixedCommand(src, c);
            glog("escolha: /" + c + " -> " + r); });
        Runnable estado = () -> server(sp -> glog("escolha: disponiveis=" + com.lanterna.arauto.EscolhaArauto.disponiveis(sp)
                + " escolhida=" + com.lanterna.arauto.EscolhaArauto.escolhida(sp) + " tamanho=" + com.lanterna.arauto.EscolhaArauto.tamanho(sp)
                + " forma=" + sp.getPersistentData().getCompound("lanterna_arauto").getString("forma")));
        at(40, () -> { cmd("gamemode survival"); mc.options.hideGui = false; server(sp -> {
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring green");
            for (String t : new String[]{"verde", "vermelho", "azul"}) com.lanterna.arauto.Arautos.prender(sp.server, t);
            sp.getPersistentData().remove("lanterna_arauto");
            sp.teleportTo(sp.server.overworld(), 0.5, sp.server.overworld().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 0, 0) + 0.2, 0.5, 30, 10);
            sp.getAbilities().invulnerable = true; sp.onUpdateAbilities(); }); });
        at(10, () -> server(sp -> { String n = sp.getGameProfile().getName();
            for (String c : new String[]{"lantern arauto definir " + n + " verde", "lantern arauto definir " + n + " vermelho forca", "lantern arauto definir " + n + " azul confianca"}) {
                int r = sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4), c);
                glog("escolha: /" + c + " -> " + r); } }));
        at(30, estado);
        at(5, () -> shot("escolha_hud"));
        at(5, () -> mc.setScreen(new com.lanterna.client.entidades.EntidadesScreen()));
        at(15, () -> shot("escolha_tela"));
        at(5, () -> { mc.setScreen(null); com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.arauto.EscolhaArauto.Pedido("vermelho", 0)); });
        at(25, () -> shot("escolha_hud_vermelho"));
        at(1, estado);
        // a forma do azul em três tamanhos, com a câmera em terceira pessoa
        at(5, () -> { com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.arauto.EscolhaArauto.Pedido("azul", 1f));
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); });
        at(10, () -> server(sp -> com.lanterna.arauto.PoderesArauto.pedir(sp, 3)));
        at(60, () -> { estado.run(); shot("escolha_forma_1x"); });
        at(5, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.arauto.EscolhaArauto.Pedido("", 0.3f)));
        at(80, () -> shot("escolha_forma_pequena"));
        at(5, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.arauto.EscolhaArauto.Pedido("", 6f)));
        at(100, () -> { estado.run(); glog("escolha: camera a " + String.format("%.1f", mc.gameRenderer.getMainCamera().getPosition().distanceTo(mc.player.position())) + " blocos do jogador"); shot("escolha_forma_gigante"); });
        at(5, () -> { mc.setScreen(new com.lanterna.client.entidades.EntidadesScreen()); });
        at(15, () -> shot("escolha_tela_gigante"));
        at(5, () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); });
        at(5, () -> server(sp -> { String n = sp.getGameProfile().getName();
            glog("escolha: remover -> " + sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4), "lantern arauto remover " + n + " vermelho")); }));
        at(10, estado);
        at(20, () -> { glog("AUTOTEST done"); mc.stop(); });
    }

    /** 1.8.2: Sentir (Alt+F): as entidades e os Arautos no mapa estelar por 1 minuto. */
    private static void sceneSentir() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { cmd("gamemode creative"); mc.options.hideGui = false; server(sp -> {
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring green");
            var d = com.lanterna.arauto.ArautoDados.get(sp.server);
            for (var t : com.lanterna.baterias.Tropa.values()) com.lanterna.arauto.Arautos.prender(sp.server, t.nome);
            sp.getPersistentData().remove("lanterna_arauto");
            com.lanterna.arauto.EscolhaArauto.definir(sp, "verde", "confianca");
            d.abandonar("vermelho", 0);   // vagando pelo espaço
            sp.teleportTo(sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE), 20000, 100, -60000, 0, 0);
            sp.getAbilities().flying = true; sp.onUpdateAbilities(); }); });
        at(30, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.arauto.PoderesArauto.Pedido(4)));
        at(30, () -> server(sp -> glog("sentir: ate=" + sp.getPersistentData().getCompound("lanterna_arauto").getLong("sentir_ate") + " agora=" + sp.serverLevel().getGameTime()
                + " ativo cliente=" + com.lanterna.client.entidades.SentirCliente.ativo())));
        at(5, () -> shot("sentir_hud"));
        at(5, () -> mc.setScreen(new com.lanterna.client.screen.StarMapScreen()));
        at(10, () -> { var s = mc.screen; if (s != null) for (int i = 0; i < 8; i++) s.mouseScrolled(s.width * 0.4, s.height / 2.0, -1); });
        at(15, () -> shot("sentir_mapa"));
        // de novo: ainda na espera
        at(5, () -> { mc.setScreen(null); com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.arauto.PoderesArauto.Pedido(4)); });
        // acaba depois de 1 minuto
        at(5, () -> server(sp -> sp.getPersistentData().getCompound("lanterna_arauto").putLong("sentir_ate", sp.serverLevel().getGameTime() + 20)));
        at(80, () -> glog("sentir: depois de acabar, ativo cliente=" + com.lanterna.client.entidades.SentirCliente.ativo()));
        at(5, () -> shot("sentir_hud_espera"));
        at(20, () -> { glog("AUTOTEST done"); mc.stop(); });
    }

    private static void sceneCarga5() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { cmd("gamemode survival"); cmd("lantern ring green"); });
        at(10, () -> server(sp -> { var d = com.lanterna.mission.MissionManager.data(sp);
            for (String k : new java.util.ArrayList<>(d.active().keySet())) if (k.startsWith("parallax_")) com.lanterna.mission.MissionManager.abandon(sp, k);
            d.completed().removeIf(k -> k.startsWith("parallax_")); for (int i = 1; i <= 12; i++) d.completed().add("parallax_" + i);
            com.lanterna.parallax.TropaSemLuz.zerar(sp);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> com.lanterna.power.RingPowers.setCharge(sp, r, r.maxCharge())); }));
        at(40, () -> server(sp -> glog("carga5: " + com.lanterna.capability.ModCapabilities.get(sp).map(r -> r.charge() + "/" + r.maxCharge()).orElse("?") + " corps=" + com.lanterna.lore.Factions.playerCorps(sp))));
        at(10, () -> server(sp -> { com.lanterna.fonte.FonteDados.chamado(sp, "parallax:ultimo_anel", 1); com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> com.lanterna.power.RingPowers.setCharge(sp, r, r.maxCharge())); }));
        at(40, () -> server(sp -> glog("carga5 depois do ultimo anel: " + com.lanterna.capability.ModCapabilities.get(sp).map(r -> r.charge() + "/" + r.maxCharge()).orElse("?"))));
        at(10, () -> { cmd("gamemode creative"); glog("FIM carga5"); mc.stop(); });
    }

    /** 1.7.0: Capítulos 5 a 9 da saga do Parallax (linha do herói), do começo ao fim. */
    private static void sceneParallax5() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        java.util.function.Function<String, net.minecraft.server.level.ServerLevel> planeta = id -> mc.getSingleplayerServer().getLevel(com.lanterna.space.SpaceBodies.byId(id).dimension());
        Runnable matar = () -> server(sp -> { String mk = com.lanterna.parallax.Despertar.CRIA + ":" + sp.getUUID() + ":";
            for (var e : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(200, 200, 200), m -> m.getTags().stream().anyMatch(t -> t.startsWith(mk)))) {
                e.invulnerableTime = 0; e.hurt(sp.damageSources().playerAttack(sp), 100000); } });
        Runnable estado = () -> server(sp -> { var d = com.lanterna.mission.MissionManager.data(sp);
            glog("p5: ativas=" + d.active().keySet().stream().filter(k -> k.startsWith("parallax_")).toList()
                + " carga=" + com.lanterna.capability.ModCapabilities.get(sp).map(r -> r.charge() + "/" + r.maxCharge()).orElse("?")
                + " mobs=" + sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(200), m -> m.getTags().contains(com.lanterna.parallax.Despertar.CRIA)).size()); });
        java.util.function.BiConsumer<String, net.minecraft.core.BlockPos> ir = (id, h) -> server(sp -> { var l = planeta.apply(id);
            l.getChunk(h.getX() >> 4, h.getZ() >> 4);
            var v = com.lanterna.util.LugarSeguro.superficie(l, h.getX() + 6, h.getZ() + 6);
            sp.teleportTo(l, h.getX() + 6.5, v.y + 0.5, h.getZ() + 6.5, 135, 15); });
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(20, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.FULL); cmd("gamemode creative"); cmd("lantern ring green"); cmd("lantern full"); cmd("time set 6000"); });
        at(10, () -> server(sp -> {
            var d = com.lanterna.mission.MissionManager.data(sp);
            for (String k : new java.util.ArrayList<>(d.active().keySet())) if (k.startsWith("necron_") || k.startsWith("parallax_")) com.lanterna.mission.MissionManager.abandon(sp, k);
            d.completed().removeIf(k -> k.startsWith("parallax_"));
            for (int i = 1; i <= 12; i++) d.completed().add("parallax_" + i);
            com.lanterna.necron.SagaNecron.tag(sp).putString("proxima_saga", "heroi");
            com.lanterna.necron.SagaNecron.tag(sp).putBoolean("parallax_cap1", true);
            com.lanterna.parallax.TropaSemLuz.zerar(sp); com.lanterna.parallax.HoraZero.zerar(sp); com.lanterna.parallax.Confronto.zerar(sp);
            com.lanterna.mission.MissionManager.start(sp, "parallax_13");
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> r.setCharge(r.maxCharge()));
        }));
        at(40, estado);   // a carga cai para 20%
        // Cap. 5: a Fonte, depois as três alianças
        at(5, () -> server(sp -> sp.teleportTo(sp.server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, com.lanterna.LanternaMod.id("fonte_verde"))), 0.5, 103, -40.5, 180, 0)));
        at(60, estado);
        String[][] al = {{"odym", "parallax_14"}, {"nok", "parallax_15"}, {"korugar", "parallax_16"}};
        for (String[] a : al) {
            at(10, () -> ir.accept(a[0], com.lanterna.parallax.MissoesParallax.mission(a[1]).objectives().get(0).pos()));
            at(80, estado);
            if (a[0].equals("odym")) at(5, () -> shot("p5_odym_onda"));
            at(5, matar);
            at(60, estado);
            at(5, matar);
            at(60, () -> server(sp -> glog("p5: alianca " + a[0] + "=" + com.lanterna.fonte.FonteDados.chamado(sp, "parallax:alianca_" + a[0]) + " teto=" + com.lanterna.parallax.TropaSemLuz.teto(sp))));
        }
        at(10, estado);
        // Cap. 6: a Guardiã e o treino
        at(10, () -> server(sp -> { var h = com.lanterna.parallax.MissoesParallax.mission("parallax_17").objectives().get(0).pos(); var l = planeta.apply("oa");
            l.getChunk(h.getX() >> 4, h.getZ() >> 4); var v = com.lanterna.util.LugarSeguro.superficie(l, h.getX() + 4, h.getZ() + 17);
            sp.teleportTo(l, h.getX() + 4.5, v.y + 0.5, h.getZ() + 17.5, 180, 10); }));
        at(160, () -> shot("p6_orvela"));
        at(120, estado);
        for (int w = 0; w < 3; w++) { at(40, matar); }
        at(60, estado);
        // Cap. 7: as fendas e Aurora
        at(10, () -> server(sp -> glog("p7: aurora=" + com.lanterna.terra.TerraSite.centro + " porto=" + com.lanterna.parallax.PortoCeleste.centro)));
        for (int i = 1; i <= 3; i++) { final int ii = i;
            at(10, () -> server(sp -> { var b = com.lanterna.parallax.HoraZero.fenda(ii); if (b == null) return; var l = sp.server.overworld(); l.getChunk(b.getX() >> 4, b.getZ() >> 4);
                var v = com.lanterna.util.LugarSeguro.superficie(l, b.getX(), b.getZ()); sp.teleportTo(l, b.getX() + 10.5, v.y + 4, b.getZ() + 0.5, 90, 0); }));
            at(60, estado);
            if (ii == 1) at(5, () -> shot("p7_fenda"));
            at(5, matar);
            at(20, () -> server(sp -> { var b = com.lanterna.parallax.HoraZero.fenda(ii); if (b == null) return; var v = com.lanterna.util.LugarSeguro.superficie(sp.serverLevel(), b.getX(), b.getZ());
                sp.teleportTo(sp.serverLevel(), b.getX() + 0.5, v.y + 3.5, b.getZ() + 0.5, 0, 0); }));
            at(130, () -> server(sp -> glog("p7: fenda " + ii + "=" + com.lanterna.fonte.FonteDados.chamado(sp, "parallax:fenda_" + ii))));
        }
        at(10, () -> server(sp -> { var b = com.lanterna.parallax.HoraZero.aurora(); if (b == null) return; var l = sp.server.overworld(); l.getChunk(b.getX() >> 4, b.getZ() >> 4);
            var v = com.lanterna.util.LugarSeguro.superficie(l, b.getX(), b.getZ()); sp.teleportTo(l, b.getX() + 0.5, v.y + 1, b.getZ() + 0.5, 0, 10); }));
        for (int w = 0; w < 3; w++) { at(60, estado); at(5, matar); }
        at(60, estado);
        // Cap. 8: o Confronto
        at(10, () -> server(sp -> { com.lanterna.parallax.PortoCeleste.garantir(sp.server); var b = com.lanterna.parallax.CidadePerdida.praca(); if (b == null) return; var l = sp.server.overworld();
            l.getChunk(b.getX() >> 4, b.getZ() >> 4); var v = com.lanterna.util.LugarSeguro.superficie(l, b.getX(), b.getZ() + 25); sp.teleportTo(l, b.getX() + 0.5, v.y + 8, b.getZ() + 25.5, 180, -10);
            sp.getAbilities().flying = true; sp.onUpdateAbilities(); }));
        Runnable bater = () -> server(sp -> { for (var r : sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, sp.getBoundingBox().inflate(80), e -> e.getTags().contains(com.lanterna.parallax.Confronto.CHEFE))) {
            r.invulnerableTime = 0; r.hurt(sp.damageSources().playerAttack(sp), 160); glog("p8: chefe vida=" + (int) r.getHealth() + " fase=" + com.lanterna.fonte.FonteDados.chamado(sp, "parallax:cf_fase")); } });
        at(60, () -> shot("p8_dario"));
        at(5, bater); at(60, bater); at(60, bater);
        at(90, () -> shot("p8_parallax"));
        at(5, bater); at(40, bater);
        at(40, estado);
        // Cap. 9: arrancar o Parallax (agachado) e Oa
        at(40, () -> server(sp -> { var b = com.lanterna.parallax.CidadePerdida.praca(); var v = com.lanterna.util.LugarSeguro.superficie(sp.serverLevel(), b.getX(), b.getZ() + 5);
            sp.getAbilities().flying = false; sp.onUpdateAbilities(); sp.teleportTo(sp.serverLevel(), b.getX() + 0.5, v.y, b.getZ() + 5.5, 180, -25); }));
        for (int k = 0; k < 9; k++) at(20, () -> server(sp -> sp.setShiftKeyDown(true)));
        at(1, () -> shot("p9_puxar"));
        for (int k = 0; k < 4; k++) at(20, () -> server(sp -> sp.setShiftKeyDown(true)));
        at(30, () -> server(sp -> { sp.setShiftKeyDown(false); glog("p9: arrancado=" + com.lanterna.fonte.FonteDados.chamado(sp, "parallax:arrancado") + " forca=" + com.lanterna.fonte.FonteDados.chamado(sp, "parallax:puxa")); }));
        at(20, estado);
        at(10, () -> server(sp -> { var h = com.lanterna.parallax.MissoesParallax.mission("parallax_23").objectives().get(0).pos(); var l = planeta.apply("oa");
            var v = com.lanterna.util.LugarSeguro.superficie(l, h.getX() + 2, h.getZ() + 20); sp.teleportTo(l, h.getX() + 2.5, v.y + 0.5, h.getZ() + 20.5, 180, -20); }));
        at(70, () -> shot("p9_oa_parallax"));
        at(260, () -> shot("p9_fim"));
        at(40, () -> server(sp -> glog("p9: renascimento=" + com.lanterna.fonte.FonteDados.chamado(sp, "parallax:renascimento") + " parallax_23 feita=" + com.lanterna.mission.MissionManager.data(sp).isDone("parallax_23")
                + " marca=" + com.lanterna.lore.LoreWorldData.get(sp.server).siteBuilt("saga:parallax_heroi_fim"))));
        at(10, estado);
        at(10, () -> { glog("FIM parallax5"); mc.stop(); });
    }

    /** 1.5.0: Capítulo 4, A Queda de Oa. */
    private static void sceneParallax4() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(20, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); cmd("gamemode creative"); cmd("lantern ring green"); cmd("lantern full"); });
        at(10, () -> server(sp -> {
            var d = com.lanterna.mission.MissionManager.data(sp);
            for (String k : new java.util.ArrayList<>(d.active().keySet())) if (k.startsWith("necron_") || k.startsWith("parallax_")) com.lanterna.mission.MissionManager.abandon(sp, k);
            d.completed().removeIf(k -> k.startsWith("parallax_"));
            for (int i = 1; i <= 10; i++) d.completed().add("parallax_" + i);
            com.lanterna.necron.SagaNecron.tag(sp).putString("proxima_saga", "heroi");
            com.lanterna.necron.SagaNecron.tag(sp).putBoolean("parallax_cap1", true);
            com.lanterna.parallax.QuedaDeOa.zerar(sp);
            com.lanterna.mission.MissionManager.start(sp, "parallax_11");
        }));
        at(10, () -> server(sp -> { var oa = sp.server.getLevel(com.lanterna.space.SpaceBodies.byId("oa").dimension());
            var h = com.lanterna.parallax.MissoesParallax.mission("parallax_11").objectives().get(0).pos(); oa.getChunk(h.getX() >> 4, h.getZ() >> 4);
            int y = oa.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, h.getX() - 6, h.getZ() + 22);
            glog("cap4: bateria de oa em " + h.toShortString());
            sp.teleportTo(oa, h.getX() - 5.5, y + 1, h.getZ() + 22.5, 200, 10); }));
        java.util.function.Supplier<Boolean> emCena = () -> com.lanterna.client.necron.CenaMundo.ativa();
        Runnable conta = () -> server(sp -> { int toran = 0, guard = 0, copias = 0;
            for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, sp.getBoundingBox().inflate(120, 200, 120), x -> true)) {
                if (e.role().equals("instrutor")) toran++; if (e.role().equals("guardiao")) guard++; if (e.getTags().contains("lanterna_oa_queda")) copias++; }
            glog("cap4: reais toran=" + toran + " guardioes=" + guard + " copias=" + copias + " onda=" + com.lanterna.fonte.FonteDados.chamado(sp, "parallax:oa_onda")
                    + " mobs=" + sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(120, 200, 120), m -> m.getTags().contains(com.lanterna.parallax.Despertar.CRIA)).size()); });
        for (int w = 1; w <= 3; w++) {
            final int onda = w;
            waitFor(() -> mc.getSingleplayerServer() != null && mc.getSingleplayerServer().getPlayerList().getPlayers().stream()
                    .allMatch(sp -> com.lanterna.fonte.FonteDados.chamado(sp, "parallax:oa_solta") >= onda), 400);
            at(50, conta);
            at(5, () -> { if (onda == 1 || onda == 3) shot("oa_onda_" + onda); });
            at(80, () -> { if (onda == 1) shot("oa_toran_luta"); });
            at(5, () -> server(sp -> sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(150, 200, 150),
                    m -> m.getTags().contains(com.lanterna.parallax.Despertar.CRIA)).forEach(m -> m.kill())));
        }
        waitFor(() -> mc.getSingleplayerServer() != null && mc.getSingleplayerServer().getPlayerList().getPlayers().stream()
                .allMatch(sp -> com.lanterna.mission.MissionManager.data(sp).isActive("parallax_12")), 400);
        at(5, () -> server(sp -> glog("cap4: defesa=" + com.lanterna.fonte.FonteDados.chamado(sp, "parallax:defesa") + " parallax_12=" + com.lanterna.mission.MissionManager.data(sp).isActive("parallax_12"))));
        waitFor(emCena::get, 300);
        at(5, conta);
        int[] fotos = {45, 115, 160, 228, 330, 450, 540, 595};
        int antes = 5;
        for (int k : fotos) { final int quando = k; at(k - antes, () -> shot("oa_queda_" + quando)); antes = k; }
        waitFor(() -> mc.getSingleplayerServer() != null && mc.getSingleplayerServer().getPlayerList().getPlayers().stream()
                .allMatch(sp -> com.lanterna.fonte.FonteDados.chamado(sp, "parallax:queda") >= 1), 300);
        at(30, () -> shot("oa_fim"));
        at(5, conta);
        at(5, () -> server(sp -> glog("cap4: queda=" + com.lanterna.fonte.FonteDados.chamado(sp, "parallax:queda") + " parallax_12 feita=" + com.lanterna.mission.MissionManager.data(sp).isDone("parallax_12"))));
        at(10, () -> { glog("FIM parallax4"); mc.stop(); });
    }

    /** 1.6.0: o uniforme 3D do Dario (verde e Parallax). */
    private static void sceneDario3d() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); cmd("gamemode creative"); cmd("time set noon"); mc.options.hideGui = true; });
        at(10, () -> server(sp -> {
            var l = sp.serverLevel();
            sp.teleportTo(l, sp.getX(), sp.getY() + 40, sp.getZ(), 180, 10);
            sp.getAbilities().flying = true; sp.onUpdateAbilities();
            String[] roles = {"dario", "dario_parallax"};
            for (int i = 0; i < 2; i++) {
                var e = com.lanterna.lore.LoreEntities.typeOf(com.lanterna.lore.entity.Race.TERRANO).create(l);
                e.moveTo(sp.getX() + (i == 0 ? 1.1 : -1.1), sp.getY(), sp.getZ() - 3.4, 0, 0);
                e.setRole(roles[i], e.blockPosition());
                e.setNoAi(true); e.setNoGravity(true); e.setInvulnerable(true); e.addTag("teste_dario");
                e.setYHeadRot(0); e.setYBodyRot(0);
                l.addFreshEntity(e);
            }
        }));
        at(40, () -> shot("dario3d_frente"));
        at(5, () -> server(sp -> { for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, sp.getBoundingBox().inflate(8), x -> x.getTags().contains("teste_dario"))) { e.setYRot(180); e.setYHeadRot(180); e.setYBodyRot(180); } }));
        at(20, () -> shot("dario3d_costas"));
        at(5, () -> server(sp -> { for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, sp.getBoundingBox().inflate(8), x -> x.getTags().contains("teste_dario"))) { e.setYRot(60); e.setYHeadRot(60); e.setYBodyRot(60); } }));
        at(20, () -> shot("dario3d_lado"));
        at(10, () -> { glog("FIM dario3d"); mc.stop(); });
    }

    /** 1.6.1: caminhos da prisão, energia infinita, poderes, transformação (confiança e à força), só libertar e a entidade errante. */
    /** 1.6.4: a Ruptura do Selo (romper sem esperar): falha devolve o selo; rompendo, aparece o libertar; na confiança vale 2x. */
    private static void sceneRuptura() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        var fonte = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, com.lanterna.LanternaMod.id("fonte_verde"));
        java.util.function.Consumer<String> estado = r -> server(sp -> glog("ruptura " + r + ": selo=" + Math.round(com.lanterna.fonte.Selo.forca(sp.server, "verde"))
                + " rompendo=" + com.lanterna.arauto.Ruptura.rompendo(sp, "verde")
                + " guardioes=" + sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(120), m -> m.getTags().contains("lanterna_guardiao_selo")).size()
                + " livre=" + com.lanterna.arauto.ArautoDados.get(sp.server).livre("verde")
                + " arauto=" + (com.lanterna.arauto.ArautoDados.get(sp.server).arauto("verde") != null)
                + " missoes=" + com.lanterna.mission.MissionManager.data(sp).active().keySet().stream().filter(k -> k.startsWith("arauto_")).toList()));
        Runnable laser = () -> server(sp -> { var c = com.lanterna.fonte.Prisao.correntes().get(0)[2];
            sp.getPersistentData().putLong("lanterna_selo_ultimo", 0);
            com.lanterna.fonte.Selo.laser(sp, c.add(0, 6, 0), c.add(0, -6, 0)); });
        Runnable limpar = () -> server(sp -> { com.lanterna.arauto.Arautos.prender(sp.server, "verde");
            sp.getPersistentData().remove("lanterna_arauto");
            var md = com.lanterna.mission.MissionManager.data(sp);
            for (String k : new java.util.ArrayList<>(md.active().keySet())) if (k.startsWith("arauto_")) com.lanterna.mission.MissionManager.abandon(sp, k);
            md.completed().removeIf(k -> k.startsWith("arauto_")); });
        at(40, () -> { cmd("gamemode creative"); mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.FULL); server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.teleportTo(sp.server.getLevel(fonte), 0.5, 103, -40.5, 180, 0); sp.getAbilities().invulnerable = true; sp.onUpdateAbilities(); }); });
        at(60, limpar);
        at(10, () -> server(sp -> com.lanterna.fonte.Prisao.falar(sp, "verde")));
        at(20, () -> mc.setScreen(null));
        at(10, () -> shot("ruptura_escolhas"));
        // 1) começa e quebra um pouco; o tempo acaba: as correntes se refazem
        at(5, () -> server(sp -> { try { glog("ruptura romper=" + sp.server.getCommands().getDispatcher().execute("lantern arauto caminho romper", sp.createCommandSourceStack())); } catch (Exception ex) { glog("erro " + ex); } }));
        for (int i = 0; i < 10; i++) at(2, laser);
        at(70, () -> estado.accept("depois de 10 lasers (esperado 90, guardioes>0)"));
        at(5, () -> { mc.options.hideGui = false; server(sp -> { var c = com.lanterna.fonte.Prisao.CELA; sp.teleportTo(sp.serverLevel(), c.getX() + 0.5, c.getY() + 16, c.getZ() + 40, 180, 10); }); });
        at(30, () -> shot("ruptura_guardioes"));
        at(5, () -> server(sp -> sp.getPersistentData().getCompound("lanterna_arauto").putLong("rup_fim", sp.serverLevel().getGameTime())));
        at(30, () -> estado.accept("tempo acabou (esperado 100, rompendo=false, guardioes=0)"));
        // 2) rompe até 0: aparece o [Só libertar]
        at(5, () -> server(sp -> com.lanterna.arauto.ArautoMissoes.caminho(sp, "romper")));
        at(5, () -> server(sp -> com.lanterna.fonte.Selo.somar(sp.server, "verde", -97)));
        for (int i = 0; i < 3; i++) at(2, laser);
        at(10, () -> estado.accept("rompido (esperado 0, rompendo=false)"));
        at(10, () -> shot("ruptura_rompido"));
        at(5, () -> server(sp -> com.lanterna.arauto.ArautoMissoes.caminho(sp, "libertar")));
        at(10, () -> estado.accept("libertou (esperado livre=true arauto=false)"));
        // 3) na confiança: 2% por golpe; com a vigília feita ela sai e vira Arauto
        at(5, limpar);
        at(5, () -> server(sp -> { com.lanterna.arauto.ArautoMissoes.caminho(sp, "confianca"); com.lanterna.arauto.ArautoMissoes.caminho(sp, "romper"); }));
        for (int i = 0; i < 5; i++) at(2, laser);
        at(5, () -> estado.accept("confianca 5 lasers (esperado 90)"));
        at(5, () -> server(sp -> { sp.getPersistentData().getCompound("lanterna_arauto").putInt("vig_verde", com.lanterna.arauto.Arautos.VIGILIA + 1);
            com.lanterna.fonte.Selo.somar(sp.server, "verde", -88); }));
        at(2, laser);
        at(50, () -> estado.accept("confianca rompida (esperado livre=true arauto=true)"));
        at(5, () -> shot("ruptura_confianca"));
        at(5, limpar);
        at(10, () -> { glog("FIM ruptura"); mc.stop(); });
    }

    private static void sceneArauto2() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        java.util.function.Function<String, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>> fonte = t ->
                net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, com.lanterna.LanternaMod.id("fonte_" + t));
        Runnable estado = () -> server(sp -> { var d = com.lanterna.arauto.ArautoDados.get(sp.server);
            var md = com.lanterna.mission.MissionManager.data(sp);
            StringBuilder b = new StringBuilder("arauto2:");
            for (String t : new String[]{"verde", "vermelho", "azul"}) b.append(" ").append(t).append("[livre=").append(d.livre(t)).append(" arauto=").append(d.arauto(t) != null)
                    .append(" modo=").append(d.modo(t)).append(" pct=").append(d.forca(t)).append(" errante=").append(d.errante(t)).append("]");
            b.append(" missoes=").append(md.active().keySet().stream().filter(k -> k.startsWith("arauto_")).toList());
            b.append(" feitas=").append(md.completed().stream().filter(k -> k.startsWith("arauto_")).toList());
            b.append(" tag=").append(sp.getPersistentData().getCompound("lanterna_arauto"));
            glog(b.toString()); });
        at(40, () -> { cmd("gamemode creative"); mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.FULL); server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            for (String t : new String[]{"verde", "vermelho", "azul"}) com.lanterna.arauto.Arautos.prender(sp.server, t);
            sp.getPersistentData().remove("lanterna_arauto");
            var md = com.lanterna.mission.MissionManager.data(sp);
            for (String k : new java.util.ArrayList<>(md.active().keySet())) if (k.startsWith("arauto_")) com.lanterna.mission.MissionManager.abandon(sp, k);
            md.completed().removeIf(k -> k.startsWith("arauto_"));
            sp.teleportTo(sp.server.getLevel(fonte.apply("verde")), 0.5, 103, -40.5, 180, 0); sp.getAbilities().invulnerable = true; sp.onUpdateAbilities(); }); });
        // as escolhas ao falar com a entidade (texto clicável) e o caminho da confiança
        at(80, () -> server(sp -> com.lanterna.fonte.Prisao.falar(sp, "verde")));
        at(20, () -> mc.setScreen(null));
        at(10, () -> shot("arauto2_escolhas"));
        at(5, () -> server(sp -> { try { glog("caminho confianca=" + sp.server.getCommands().getDispatcher().execute("lantern arauto caminho confianca", sp.createCommandSourceStack())); } catch (Exception ex) { glog("erro " + ex); } }));
        at(10, estado);
        at(5, () -> server(sp -> { sp.getPersistentData().getCompound("lanterna_arauto").putInt("vig_verde", com.lanterna.arauto.Arautos.VIGILIA - 3);
            com.lanterna.fonte.Selo.somar(sp.server, "verde", -100); }));
        at(100, estado);
        // energia infinita
        at(5, () -> server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { r.setCharge(0); glog("arauto2: carga zerada=" + r.charge()); })));
        at(30, () -> server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> glog("arauto2: carga depois=" + r.charge() + "/" + r.maxCharge()))));
        // poderes do Íon com zumbis em volta
        at(5, () -> server(sp -> { sp.teleportTo(sp.server.overworld(), 0.5, 150, 0.5, 0, 20); }));
        at(40, () -> server(sp -> { var l = sp.serverLevel(); for (int i = 0; i < 4; i++) { var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(l);
            z.moveTo(sp.getX() + 3 * Math.cos(i * 1.57), sp.getY(), sp.getZ() + 3 + 3 * Math.sin(i * 1.57), 0, 0); z.setNoAi(true); z.addTag("arauto2_teste"); l.addFreshEntity(z); }
            sp.getAbilities().flying = true; sp.onUpdateAbilities(); }));
        at(20, () -> server(sp -> { com.lanterna.arauto.PoderesArauto.pedir(sp, 1);
            glog("arauto2: poder1 zumbis dist=" + sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class, sp.getBoundingBox().inflate(30), z -> z.getTags().contains("arauto2_teste")).stream().map(z -> (int) z.distanceTo(sp)).toList()
                + " resist=" + sp.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE)); }));
        at(4, () -> shot("arauto2_poder1"));
        at(10, () -> server(sp -> { com.lanterna.arauto.PoderesArauto.pedir(sp, 2); glog("arauto2: poder2 absorcao=" + sp.hasEffect(net.minecraft.world.effect.MobEffects.ABSORPTION));
            com.lanterna.arauto.PoderesArauto.pedir(sp, 1); }));
        // a transformação (pela confiança), vista de fora
        at(20, () -> server(sp -> { sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class, sp.getBoundingBox().inflate(60), z -> z.getTags().contains("arauto2_teste")).forEach(z -> z.discard());
            com.lanterna.arauto.PoderesArauto.pedir(sp, 3); }));
        at(20, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); mc.options.hideGui = true; });
        at(30, () -> shot("arauto2_forma_verde"));
        at(5, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        at(20, () -> shot("arauto2_forma_verde_costas"));
        at(5, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); mc.options.hideGui = false;
            server(sp -> { glog("arauto2: forma=" + sp.getPersistentData().getCompound("lanterna_arauto").getString("forma")); com.lanterna.arauto.PoderesArauto.pedir(sp, 3); }); });
        at(10, estado);
        // à força: o Açougueiro (o verde volta para a prisão para o teste usar o vermelho)
        at(5, () -> server(sp -> { com.lanterna.arauto.Arautos.prender(sp.server, "verde");
            com.lanterna.arauto.Arautos.libertar(sp, "vermelho", com.lanterna.arauto.ArautoDados.FORCA, 50, 50);
            sp.getPersistentData().getCompound("lanterna_arauto").remove("espera_forma"); }));
        at(10, () -> server(sp -> { com.lanterna.arauto.PoderesArauto.pedir(sp, 2); com.lanterna.arauto.PoderesArauto.pedir(sp, 1);
            glog("arauto2: vermelho poder1 forca=" + sp.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST)); }));
        for (int i = 1; i <= 3; i++) { final int n = i;
            at(10, () -> server(sp -> { com.lanterna.arauto.PoderesArauto.pedir(sp, 3);
                glog("arauto2: tentativa " + n + " forma=" + sp.getPersistentData().getCompound("lanterna_arauto").getString("forma")); }));
            if (i == 2) at(10, () -> shot("arauto2_aviso"));
        }
        at(20, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); mc.options.hideGui = true; });
        at(30, () -> shot("arauto2_forma_vermelho"));
        at(5, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); mc.options.hideGui = false; server(sp -> com.lanterna.arauto.PoderesArauto.pedir(sp, 3)); });
        at(10, estado);
        at(5, () -> server(sp -> { try { sp.server.getCommands().getDispatcher().execute("lantern arauto", sp.createCommandSourceStack()); } catch (Exception ex) { glog("erro " + ex); } }));
        at(10, () -> shot("arauto2_lista"));
        // a entidade errante: volta já (no teste) e o jogador vai até ela no espaço
        at(5, () -> server(sp -> { var d = com.lanterna.arauto.ArautoDados.get(sp.server); d.abandonar("vermelho", sp.server.overworld().getGameTime());
            var v = com.lanterna.arauto.PoderesArauto.ondeVaga(com.lanterna.baterias.Tropa.VERMELHO, sp.server.overworld().getGameTime() + 100);
            sp.teleportTo(sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE), v.x + 420, v.y + 60, v.z, 90, 8); }));
        at(100, () -> { mc.options.hideGui = true; var v = com.lanterna.arauto.PoderesArauto.ondeVaga(com.lanterna.baterias.Tropa.VERMELHO, mc.level.getGameTime());
            var d = v.subtract(mc.player.getEyePosition()); look((float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)))); });
        at(20, () -> shot("arauto2_errante"));
        at(5, () -> mc.options.hideGui = false);
        // só libertar: a Adara (azul)
        at(5, () -> server(sp -> { sp.teleportTo(sp.server.getLevel(fonte.apply("azul")), 0.5, 103, -40.5, 180, 0); }));
        at(80, () -> server(sp -> { com.lanterna.fonte.Selo.somar(sp.server, "azul", -100); com.lanterna.fonte.Prisao.falar(sp, "azul"); }));
        at(20, () -> mc.setScreen(null));
        at(5, () -> server(sp -> { try { glog("caminho libertar=" + sp.server.getCommands().getDispatcher().execute("lantern arauto caminho libertar", sp.createCommandSourceStack())); } catch (Exception ex) { glog("erro " + ex); } }));
        at(20, () -> shot("arauto2_libertar"));
        at(5, () -> server(sp -> { sp.getPersistentData().getCompound("lanterna_arauto").remove("espera1");
            com.lanterna.arauto.PoderesArauto.pedir(sp, 1); com.lanterna.arauto.PoderesArauto.pedir(sp, 2); com.lanterna.arauto.PoderesArauto.pedir(sp, 3);
            glog("arauto2: bencao regen=" + sp.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION)); }));
        at(10, estado);
        at(5, () -> server(sp -> { for (String t : new String[]{"verde", "vermelho", "azul"}) com.lanterna.arauto.Arautos.prender(sp.server, t);
            sp.getPersistentData().remove("lanterna_arauto"); sp.getAbilities().invulnerable = false; sp.onUpdateAbilities(); sp.teleportTo(sp.server.overworld(), 0.5, 200, 0.5, 0, 0); }));
        at(20, () -> { glog("FIM arauto2"); mc.stop(); });
    }

    /** 1.6.0: os Arautos das entidades (confiança e força) e a prisão quebrada. */
    private static void sceneArauto() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        Runnable estado = () -> server(sp -> { var d = com.lanterna.arauto.ArautoDados.get(sp.server);
            var md = com.lanterna.mission.MissionManager.data(sp);
            glog("arauto: verde livre=" + d.livre("verde") + " nome=" + d.nome("verde") + " pct=" + d.forca("verde") + " | vermelho livre=" + d.livre("vermelho")
                    + " nome=" + d.nome("vermelho") + " pct=" + d.forca("vermelho") + " modo=" + d.modo("vermelho")
                    + " | missoes=" + md.active().keySet().stream().filter(k -> k.startsWith("arauto_")).toList()
                    + " resist=" + sp.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE) + " forca=" + sp.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST)); });
        at(40, () -> { cmd("gamemode creative"); server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            com.lanterna.arauto.Arautos.prender(sp.server, "verde");
            com.lanterna.arauto.Arautos.prender(sp.server, "vermelho");
            var md = com.lanterna.mission.MissionManager.data(sp);
            for (String k : new java.util.ArrayList<>(md.active().keySet())) if (k.startsWith("arauto_")) com.lanterna.mission.MissionManager.abandon(sp, k);
            var k = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, com.lanterna.LanternaMod.id("fonte_verde"));
            sp.teleportTo(sp.server.getLevel(k), 30.5, 112, -30.5, 135, 15); sp.getAbilities().invulnerable = true; sp.getAbilities().flying = true; sp.onUpdateAbilities(); }); });
        at(10, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 48.5, 136, -22.5, 135, 25)));
        at(110, () -> { mc.options.hideGui = true; var alvo = new net.minecraft.world.phys.Vec3(0.5, 108, -92); var d = alvo.subtract(mc.player.getEyePosition());
            look((float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)))); });
        at(10, () -> shot("prisao_inteira"));
        at(2, () -> mc.options.hideGui = false);
        // confiança: a vigília quase completa e o selo cedendo
        at(5, () -> server(sp -> { com.lanterna.arauto.ArautoMissoes.caminho(sp, "confianca"); sp.getPersistentData().getCompound("lanterna_arauto").putInt("vig_verde", com.lanterna.arauto.Arautos.VIGILIA - 3);
            com.lanterna.fonte.Selo.somar(sp.server, "verde", -100); }));
        at(100, estado);
        at(60, () -> { mc.options.hideGui = true; var alvo = new net.minecraft.world.phys.Vec3(0.5, 108, -92); var d = alvo.subtract(mc.player.getEyePosition());
            look((float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)))); });
        at(10, () -> shot("prisao_quebrada"));
        at(5, () -> server(sp -> sp.teleportTo(sp.serverLevel(), -40.5, 122, -20.5, 0, 0)));
        at(30, () -> { var alvo = new net.minecraft.world.phys.Vec3(0.5, 108, -92); var d = alvo.subtract(mc.player.getEyePosition());
            look((float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)))); });
        at(10, () -> shot("prisao_quebrada_2"));
        at(2, () -> mc.options.hideGui = false);
        at(5, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 0.5, 104, -40.5, 180, 12)));
        at(40, () -> shot("prisao_quebrada_frente"));
        at(5, () -> server(sp -> sp.teleportTo(sp.serverLevel(), -32.5, 108, -70.5, -120, 18)));
        at(40, () -> shot("prisao_quebrada_lado"));
        // clique direito na prisão quebrada
        at(5, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.FULL);
            var alvo = new net.minecraft.world.phys.Vec3(0.5, 110, -92); var d = alvo.subtract(mc.player.getEyePosition());
            look((float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)))); });
        at(5, () -> { glog("mira na prisao quebrada=" + com.lanterna.client.entidades.PrisaoCliente.miraCorrente()); net.minecraft.client.KeyMapping.click(mc.options.keyUse.getKey()); });
        at(30, () -> shot("prisao_info"));
        // à força: a prisão do Açougueiro
        at(10, () -> server(sp -> { var k = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, com.lanterna.LanternaMod.id("fonte_vermelho"));
            sp.teleportTo(sp.server.getLevel(k), 0.5, 103, -40.5, 180, 0); }));
        at(80, () -> server(sp -> { sp.setShiftKeyDown(true); com.lanterna.fonte.Prisao.falar(sp, "vermelho"); sp.setShiftKeyDown(false); }));
        at(10, estado);
        at(5, () -> server(sp -> com.lanterna.fonte.Selo.somar(sp.server, "vermelho", -90)));
        at(40, estado);
        at(5, () -> server(sp -> { var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            for (String c : new String[]{"clear @s", "give @s minecraft:nether_star 1", "give @s minecraft:echo_shard 8", "give @s minecraft:crying_obsidian 16"}) sp.server.getCommands().performPrefixedCommand(src, c);
            com.lanterna.mission.MissionManager.evaluate(sp, com.lanterna.mission.MissionManager.data(sp)); }));
        at(20, () -> server(sp -> { estado.run(); glog("lamina=" + sp.getInventory().countItem(com.lanterna.lore.LoreItems.QUEBRA_SELO.get())); }));
        at(60, () -> server(sp -> glog("carcereiro=" + sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(80),
                m -> m.getTags().contains("lanterna_carcereiro")).size())));
        at(20, () -> shot("carcereiro"));
        at(5, () -> server(sp -> sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(120),
                m -> m.getTags().contains("lanterna_carcereiro")).forEach(m -> m.hurt(sp.damageSources().playerAttack(sp), 10000))));
        at(20, estado);
        at(5, () -> server(sp -> { int slot = -1; for (int i = 0; i < 36; i++) if (sp.getInventory().getItem(i).is(com.lanterna.lore.LoreItems.QUEBRA_SELO.get())) slot = i;
            if (slot >= 0) { var it = sp.getInventory().getItem(slot); sp.getInventory().setItem(slot, sp.getInventory().getItem(sp.getInventory().selected)); sp.getInventory().setItem(sp.getInventory().selected, it); }
            com.lanterna.fonte.Prisao.falar(sp, "vermelho"); }));
        at(60, estado);
        at(10, () -> shot("forca_fim"));
        at(5, () -> server(sp -> { try { sp.server.getCommands().getDispatcher().execute("lantern arauto", sp.createCommandSourceStack()); glog("comando arauto ok"); } catch (Exception ex) { glog("comando arauto erro " + ex.getMessage()); } }));
        at(20, () -> shot("lista"));
        at(5, () -> server(sp -> { com.lanterna.arauto.Arautos.prender(sp.server, "verde"); com.lanterna.arauto.Arautos.prender(sp.server, "vermelho");
            sp.getAbilities().invulnerable = false; sp.onUpdateAbilities(); sp.teleportTo(sp.server.overworld(), 0.5, 200, 0.5, 0, 0); }));
        at(20, () -> { glog("FIM arauto"); mc.stop(); });
    }

    /** 1.4.2: o comando /lantern saga pular. */
    private static void scenePular() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        Runnable zera = () -> server(sp -> { var d = com.lanterna.mission.MissionManager.data(sp);
            for (String k : new java.util.ArrayList<>(d.active().keySet())) if (k.startsWith("necron_") || k.startsWith("parallax_")) com.lanterna.mission.MissionManager.abandon(sp, k);
            d.completed().removeIf(k -> k.startsWith("necron_") || k.startsWith("parallax_"));
            com.lanterna.necron.SagaNecron.tag(sp).remove("parallax_cap1"); com.lanterna.necron.SagaNecron.tag(sp).remove("proxima_saga"); });
        Runnable mostra = () -> server(sp -> { var d = com.lanterna.mission.MissionManager.data(sp);
            glog("pular: ativas=" + d.active().keySet().stream().filter(k -> k.startsWith("necron_") || k.startsWith("parallax_")).toList()
                    + " necron feitas=" + d.completed().stream().filter(k -> k.startsWith("necron_")).count()
                    + " parallax feitas=" + d.completed().stream().filter(k -> k.startsWith("parallax_")).sorted().toList()
                    + " caminho=" + com.lanterna.necron.ProximaSaga.caminho(sp)); });
        at(20, () -> server(sp -> { var src = sp.createCommandSourceStack().withPermission(4);
            try { int r1 = sp.server.getCommands().getDispatcher().execute("lantern hiper sair Dev", src);
            glog("comando em outro jogador: hiper sair Dev=" + r1); } catch (Exception ex) { glog("hiper erro: " + ex.getMessage()); } }));
        at(5, () -> server(sp -> { try { int r = sp.server.getCommands().getDispatcher().execute("lantern choose ring:green Dev", sp.createCommandSourceStack().withPermission(4));
            glog("choose ring:green Dev=" + r); } catch (Exception ex) { glog("choose erro: " + ex.getMessage()); } }));
        at(20, zera);
        at(10, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4), "lantern saga pular parallax_cap2")));
        at(10, mostra);
        at(10, zera);
        at(10, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4), "lantern saga pular necron")));
        at(10, mostra);
        at(200, mostra);
        at(10, () -> { glog("FIM pular"); mc.stop(); });
    }

    private static void sceneParallax2() {
        Minecraft mc = Minecraft.getInstance();
        java.util.function.Function<String, Boolean> site = k -> mc.getSingleplayerServer() != null
                && com.lanterna.lore.LoreWorldData.get(mc.getSingleplayerServer()).siteBuilt(k);
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(20, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); cmd("gamemode creative"); cmd("lantern ring green"); cmd("time set day"); });
        at(10, () -> server(sp -> {
            var d = com.lanterna.mission.MissionManager.data(sp);
            for (String k : new java.util.ArrayList<>(d.active().keySet())) if (k.startsWith("necron_") || k.startsWith("parallax_")) com.lanterna.mission.MissionManager.abandon(sp, k);
            d.completed().removeIf(k -> k.startsWith("parallax_"));
            for (String k : new String[]{"parallax_1", "parallax_2", "parallax_3"}) d.completed().add(k);
            com.lanterna.necron.SagaNecron.tag(sp).putString("proxima_saga", "heroi");
            com.lanterna.necron.SagaNecron.tag(sp).putBoolean("parallax_cap1", true);
            com.lanterna.lore.LoreWorldData.get(sp.server).markSite(com.lanterna.necron.ProximaSaga.PARALLAX);
            com.lanterna.parallax.CidadePerdida.zerar(sp);
            com.lanterna.parallax.PortoCeleste.zerar(sp.server);
            com.lanterna.mission.MissionManager.start(sp, "parallax_4");
        }));
        waitFor(() -> site.apply("porto:construida"), 6000);
        at(20, () -> server(sp -> glog("cap2: Porto Celeste em " + com.lanterna.parallax.PortoCeleste.centro + " parallax_4=" + com.lanterna.mission.MissionManager.data(sp).isActive("parallax_4"))));
        // a cidade vista de cima (de longe: o capítulo só começa a 45 blocos)
        at(10, () -> server(sp -> { var c = com.lanterna.parallax.PortoCeleste.centro;
            sp.teleportTo(sp.server.overworld(), c.getX() - 52.5, c.getY() + 30, c.getZ() - 52.5, -45, 25);
            sp.getAbilities().flying = true; sp.onUpdateAbilities(); }));
        at(120, () -> shot("porto_cidade"));
        // a praça: o Dario fala
        at(10, () -> server(sp -> { var c = com.lanterna.parallax.PortoCeleste.centro;
            sp.teleportTo(sp.server.overworld(), c.getX() + 0.5, c.getY(), c.getZ() + 9.5, 180, 5); }));
        at(120, () -> shot("porto_dario"));
        at(5, () -> server(sp -> glog("cap2: darios=" + sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, sp.getBoundingBox().inflate(150, 80, 150), e -> "dario".equals(e.role())).size()
                + " predios=" + com.lanterna.parallax.PortoCeleste.PREDIOS_N)));
        // o Dario de perto (o uniforme e o anel no dedo)
        at(5, () -> server(sp -> { var d = com.lanterna.parallax.PortoCeleste.dario(sp.serverLevel());
            if (d != null) sp.teleportTo(sp.serverLevel(), d.getX() + 1.2, d.getY(), d.getZ() - 2.2, 30, 10); }));
        at(40, () -> shot("porto_dario_perto"));
        waitFor(() -> com.lanterna.client.necron.CenaMundo.ativa(), 600);
        at(60, () -> shot("porto_ataque_1"));
        at(110, () -> shot("porto_ataque_2"));
        at(110, () -> shot("porto_ataque_3"));
        waitFor(() -> !com.lanterna.client.necron.CenaMundo.ativa(), 600);
        at(20, () -> server(sp -> glog("cap2: destruida=" + com.lanterna.lore.LoreWorldData.get(sp.server).siteBuilt("porto:destruida")
                + " parallax_6=" + com.lanterna.mission.MissionManager.data(sp).isActive("parallax_6"))));
        for (int i = 1; i <= 4; i++) {
            int n = i;
            at(10, () -> server(sp -> { var b = com.lanterna.parallax.CidadePerdida.busca(n); var l = sp.serverLevel();
                int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.getX(), b.getZ());
                sp.teleportTo(l, b.getX() + 0.5, y + 1, b.getZ() + 2.5, 180, 20); }));
            at(110, () -> { if (n == 1) shot("porto_ruinas"); });
            at(5, () -> server(sp -> glog("cap2: busca " + n + "=" + com.lanterna.fonte.FonteDados.chamado(sp, "parallax:busca_" + n))));
        }
        at(10, () -> server(sp -> { var c = com.lanterna.parallax.PortoCeleste.centro; var l = sp.serverLevel();
            int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX() + 2, c.getZ() + 10);
            sp.teleportTo(l, c.getX() + 2.5, y, c.getZ() + 10.5, 180, 5); }));
        waitFor(() -> com.lanterna.client.necron.CenaMundo.ativa(), 600);
        at(50, () -> shot("porto_luz_1"));
        at(140, () -> shot("porto_luz_2"));
        at(90, () -> shot("porto_luz_3"));
        waitFor(() -> !com.lanterna.client.necron.CenaMundo.ativa(), 600);
        at(10, () -> server(sp -> { var c = com.lanterna.parallax.PortoCeleste.centro;
            sp.teleportTo(sp.server.overworld(), c.getX() - 52.5, c.getY() + 30, c.getZ() - 52.5, -45, 25); }));
        at(80, () -> shot("porto_luz_cidade"));
        at(10, () -> server(sp -> { var d = com.lanterna.mission.MissionManager.data(sp);
            glog("cap2: luz=" + com.lanterna.fonte.FonteDados.chamado(sp, "parallax:luz") + " parallax_7 feita=" + d.isDone("parallax_7")
                    + " dario_partiu=" + com.lanterna.lore.LoreWorldData.get(sp.server).siteBuilt("porto:dario_partiu")); }));
        at(40, () -> mc.stop());
    }

    private static void sceneSantuario() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = true; });
        at(10, () -> server(sp -> { sp.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            sp.teleportTo(sp.server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                new net.minecraft.resources.ResourceLocation("lanterna", "fonte_laranja"))), 0.5, 103, 0.5, -90f, 0f); }));
        waitFor(() -> mc.level.dimension().location().getPath().equals("fonte_laranja") && mc.screen == null, 900);
        for (int i = 0; i < 4; i++) {
            at(150, () -> {});
            waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 60000);
        }
        at(10, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 45.5, 104, 0.5, -90f, 0f)));
        at(200, () -> {});
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 60000);
        at(100, () -> server(sp -> {
            var st = sp.serverLevel().getEntitiesOfClass(com.lanterna.hall.EstatuaEntity.class, new net.minecraft.world.phys.AABB(com.lanterna.hall.HallHerois.CENTRO).inflate(80, 30, 30));
            StringBuilder sb = new StringBuilder();
            for (var e : st) sb.append(e.heroi()).append("x").append(e.tamanho()).append("@").append(e.blockPosition().toShortString()).append(" ");
            glog("Fonte Laranja: estátuas=" + st.size() + ": " + sb);
            sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            sp.getAbilities().flying = true; sp.onUpdateAbilities();
            sp.teleportTo(sp.serverLevel(), 31.5, 104, 0.5, -90f, 8f); }));
        at(80, () -> shot("santuario_hall"));
        at(5, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 50.5, 103.6, 0.5, -90f, 2f)));
        at(80, () -> shot("santuario_corredor"));
        at(5, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 66.5, 104, 0.5, -90f, -8f)));
        at(80, () -> shot("santuario_estatua"));
        at(5, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 77.5, 106, 6.5, -120f, 15f)));
        at(60, () -> shot("santuario_perto"));
        at(5, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 84.5, 128, -24.5, 0f, 40f)));
        at(80, () -> shot("santuario_cima"));
        at(10, () -> mc.stop());
    }

    /** 1.0.3: o Hall dos Heróis dentro da Bateria Central (na Fonte), e a limpeza do Hall antigo da praça da cidade. */
    private static void sceneHall() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = true;
            cmd("time set 6000"); cmd("gamerule doDaylightCycle false"); cmd("weather clear"); });
        // 1) a praça de Oa (neste mundo de teste havia o Hall antigo): tem que ficar limpa
        at(10, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern hall hide");
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            sp.teleportTo(sp.server.getLevel(com.lanterna.space.SpaceBodies.byId("oa").dimension()), 0.5, 75, 175.5, 180f, 10f); }));
        waitFor(() -> mc.level.dimension().location().getPath().equals("oa") && mc.screen == null, 900);
        at(200, () -> server(sp -> {
            var l = sp.serverLevel();
            int n = l.getEntitiesOfClass(com.lanterna.hall.EstatuaEntity.class, new net.minecraft.world.phys.AABB(-20, 0, 130, 20, 300, 175)).size();
            glog("praça de Oa: estátuas que sobraram=" + n + " limpo=" + com.lanterna.lore.LoreWorldData.get(sp.server).siteBuilt("hall:oa:limpo"));
            int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 157);
            sp.teleportTo(l, 0.5, y + 4, 172.5, 180f, 10f); }));
        at(60, () -> shot("hall_praca_limpa"));
        // 2) dentro da Bateria: a Fonte Verde
        at(10, () -> server(sp -> { sp.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            sp.teleportTo(sp.server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                new net.minecraft.resources.ResourceLocation("lanterna", "fonte_verde"))), 0.5, 103, 0.5, -90f, 0f); }));
        waitFor(() -> mc.level.dimension().location().getPath().equals("fonte_verde") && mc.screen == null, 900);
        at(100, () -> {});
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 60000);
        at(200, () -> {});
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 60000);
        at(100, () -> server(sp -> {
            var st = sp.serverLevel().getEntitiesOfClass(com.lanterna.hall.EstatuaEntity.class, new net.minecraft.world.phys.AABB(com.lanterna.hall.HallHerois.CENTRO).inflate(20));
            StringBuilder sb = new StringBuilder();
            for (var e : st) sb.append(e.heroi()).append("@").append(e.blockPosition().toShortString()).append(" ");
            glog("Fonte Verde: estátuas=" + st.size() + ": " + sb);
            sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            sp.getAbilities().flying = true; sp.onUpdateAbilities();
            sp.teleportTo(sp.serverLevel(), 3.5, 104, 0.5, -90f, 10f); }));
        at(80, () -> shot("hall_ponte"));
        at(5, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 30.5, 103.5, 0.5, -90f, 12f)));
        at(80, () -> shot("hall_dentro"));
        at(5, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 40.5, 102.6, 2.0, 180f, 4f)));
        at(60, () -> shot("hall_sombra"));
        at(5, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 40.5, 103, -1.0, 0f, -6f)));
        at(60, () -> shot("hall_pizzaman"));
        at(5, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 40.5, 104.2, 3.2, 0f, 8f)));
        at(60, () -> shot("hall_pizzaman_perto"));
        at(5, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 43.5, 104.2, 9.8, 135f, 10f)));
        at(60, () -> shot("hall_pizzaman_lado"));
        at(5, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 51.5, 108, 0.5, 90f, 30f)));
        at(60, () -> shot("hall_cima"));
        // clica no pedestal do PizzaMan (o livro abre)
        at(10, () -> {
            var st = mc.level.getEntitiesOfClass(com.lanterna.hall.EstatuaEntity.class, mc.player.getBoundingBox().inflate(30));
            for (var e : st) if (e.heroi().equals("pizzaman")) mc.gameMode.interact(mc.player, e, net.minecraft.world.InteractionHand.MAIN_HAND);
            mc.options.hideGui = false;
        });
        at(30, () -> { glog("tela depois do clique: " + (mc.screen == null ? "nenhuma" : mc.screen.getClass().getSimpleName())); shot("hall_livro_pizzaman"); });
        // a revelação
        at(10, () -> { mc.setScreen(null); mc.options.hideGui = true; server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern hall reveal"); }); });
        at(60, () -> server(sp -> {
            var st = sp.serverLevel().getEntitiesOfClass(com.lanterna.hall.EstatuaEntity.class, sp.getBoundingBox().inflate(30));
            StringBuilder sb = new StringBuilder();
            for (var e : st) sb.append(e.heroi()).append(" livro=").append(e.livro()).append("; ");
            glog("depois da revelação: " + sb);
            sp.teleportTo(sp.serverLevel(), 40.5, 102.6, 2.0, 180f, 4f); }));
        at(60, () -> shot("hall_revelado"));
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }

    private static void sceneTunelNave() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        double[] alvo = new double[4];
        java.util.UUID[] nave = new java.util.UUID[1];
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            var b = com.lanterna.space.SpaceBodies.byId("oa");
            alvo[0] = b.center().x; alvo[1] = b.center().y; alvo[2] = b.center().z; alvo[3] = b.radius();
            sp.teleportTo(sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE), alvo[0] + 300, alvo[1], alvo[2] - alvo[3] - 60000, 0, 0);
        }));
        at(40, () -> server(sp -> {
            var l = sp.serverLevel();
            var n = com.lanterna.naves.NaveEntity.create(l, com.lanterna.naves.NaveTipo.NAVE_LANCEIRA, "green");
            n.moveTo(sp.getX(), sp.getY(), sp.getZ(), 90, 0);
            n.setDono(sp.getUUID());
            l.addFreshEntity(n);
            nave[0] = n.getUUID();
            glog("montou na nave: " + sp.startRiding(n, true) + " piloto=" + (n.getControllingPassenger() == sp));
        }));
        // o botão do mapa (o mesmo pacote que o "Saltar para o hiperespaço" manda)
        at(40, () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.space.Hiperespaco.PedidoNave("oa")); });
        waitFor(() -> com.lanterna.client.flight.HiperespacoCliente.ativo, 20 * 10);
        at(1, () -> server(sp -> { var n = sp.serverLevel().getEntity(nave[0]);
            glog("nave saltou: túnel=" + com.lanterna.client.flight.HiperespacoCliente.ativo + " invisível para os outros=" + (n != null && n.isInvisible())
                    + " salto é da nave=" + (n != null && com.lanterna.space.Hiperespaco.naveEmSalto(n)) + " salto do jogador=" + com.lanterna.space.Hiperespaco.ativo(sp)); }));
        at(20, () -> shot("tunelnave_f5"));
        at(2, () -> { mc.player.setYRot(mc.player.getYRot() + 80); });
        at(10, () -> { var v = mc.player.getVehicle(); glog(String.format("olhando de lado: nave=%.0f túnel=%.0f", v == null ? 0f : v.getYRot(), com.lanterna.client.flight.HiperespacoCliente.yawEixo())); shot("tunelnave_f5_olhando"); });
        at(2, () -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        at(10, () -> shot("tunelnave_1p"));
        at(2, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); com.lanterna.client.camera.CameraTeste.desloc = new double[]{9, 4, -6}; });
        at(10, () -> shot("tunelnave_lado"));
        at(2, () -> { com.lanterna.client.camera.CameraTeste.desloc = null; mc.options.hideGui = false; });
        double[] inicioCli = new double[3];
        at(1, () -> { inicioCli[0] = mc.player.getX(); inicioCli[1] = mc.player.getY(); inicioCli[2] = mc.player.getZ(); });
        waitFor(() -> !com.lanterna.client.flight.HiperespacoCliente.ativo, 20 * 90);
        // logo depois do fim: o jogador não pode aparecer no ponto de partida (o "pulinho")
        for (int k = 0; k < 6; k++) { int kk = k;
            at(2, () -> glog(String.format("chegada +%d ticks: na nave=%s distância da partida=%.0f", kk * 2, mc.player.getVehicle() != null,
                    Math.sqrt(mc.player.distanceToSqr(inicioCli[0], inicioCli[1], inicioCli[2]))))); }
        at(10, () -> server(sp -> { var n = sp.serverLevel().getEntity(nave[0]);
            double d = sp.position().distanceTo(new net.minecraft.world.phys.Vec3(alvo[0], alvo[1], alvo[2])) - alvo[3];
            glog("chegou: " + Math.round(com.lanterna.client.flight.HiperespacoCliente.ultimaDistancia) + " blocos; faltam " + Math.round(d)
                    + " até Oa; ainda na nave=" + (n != null && sp.getVehicle() == n) + " nave visível=" + (n != null && !n.isInvisible())
                    + " nave perto do jogador=" + (n != null && n.distanceTo(sp) < 20)); }));
        at(5, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        at(20, () -> shot("tunelnave_chegou"));
        // perto demais: recusa
        at(5, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.space.Hiperespaco.PedidoNave("oa")));
        at(20, () -> glog("pedido perto do destino: túnel=" + com.lanterna.client.flight.HiperespacoCliente.ativo));
        // saltar de novo e sair no meio com o S
        at(5, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.space.Hiperespaco.PedidoNave("korugar")));
        waitFor(() -> com.lanterna.client.flight.HiperespacoCliente.ativo, 20 * 10);
        at(40, () -> { glog("apertando S no meio do salto"); mc.options.keyDown.setDown(true); });
        waitFor(() -> !com.lanterna.client.flight.HiperespacoCliente.ativo, 20 * 20);
        at(1, () -> { mc.options.keyDown.setDown(false); glog("saiu com o S depois de " + Math.round(com.lanterna.client.flight.HiperespacoCliente.ultimaDistancia) + " blocos (na nave=" + (mc.player.getVehicle() != null) + ")"); });
        // o J sem anel e fora da nave: não abre
        at(10, () -> { glog("depois do S: na nave=" + (mc.player.getVehicle() != null)); mc.setScreen(null);
            net.minecraft.client.KeyMapping.click(com.lanterna.client.KeyBindings.STAR_MAP.getKey()); });
        at(10, () -> { glog("J na nave abre o mapa: " + (mc.screen instanceof com.lanterna.client.screen.StarMapScreen)); mc.setScreen(null); server(sp -> sp.stopRiding()); });
        at(20, () -> { com.lanterna.client.ClientRingData.hasRing = false; net.minecraft.client.KeyMapping.click(com.lanterna.client.KeyBindings.STAR_MAP.getKey()); });
        at(10, () -> { glog("J sem anel e fora da nave abre o mapa: " + (mc.screen instanceof com.lanterna.client.screen.StarMapScreen)); mc.setScreen(null); });
        at(10, () -> { glog("FIM tunelnave"); mc.stop(); });
    }

    private static void sceneHiper2Fim() {
        Minecraft mc = Minecraft.getInstance();
        double[] alvo = new double[4];
        // voo normal no espaço: vira a mira e vê se a direção acompanha (sem deslizar)
        at(10, () -> { mc.player.setYRot(90); mc.options.keyUp.setDown(true); });
        at(40, () -> { var v = mc.player.getDeltaMovement(); var l = mc.player.getLookAngle();
            glog(String.format("voo espaço: vel=%.2f alinhamento=%.3f", v.length(), v.normalize().dot(l))); mc.player.setYRot(180); });
        at(6, () -> { var v = mc.player.getDeltaMovement(); var l = mc.player.getLookAngle();
            glog(String.format("depois de virar: alinhamento=%.3f", v.normalize().dot(l))); mc.options.keyUp.setDown(false); });
        at(20, () -> glog(String.format("soltou: vel=%.3f", mc.player.getDeltaMovement().length())));
        at(10, () -> { glog("FIM hiper2"); mc.stop(); });
    }

    /** A ponta do salto (calculada como o servidor) está dentro do planeta? */
    private static boolean dentroAgora(double[] alvo) {
        var mc = Minecraft.getInstance();
        double d = com.lanterna.client.flight.HiperespacoCliente.distanciaAgora();
        double z = mc.player.getZ() + d;
        return Math.abs(z - alvo[2]) < alvo[3] * 0.6;
    }

    /** 0.53: Árvore das Emoções do Anel da Vida, treino (traje da Tropa) e Dois Anéis (metade do traje). */
    /** 0.56.5: Capítulo 5 (os três tipos de socorro: prisioneiros em Ysmault, ladrões em Korugar, sobreviventes em Okaara). */
    private static boolean SO_OKAARA = System.getProperty("lanterna.so_okaara") != null || SCENE.equals("cap5b");
    private static void sceneCap5() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        String[][] alvos = SO_OKAARA ? new String[][]{{"orange", "okaara"}} : new String[][]{{"red", "ysmault"}, {"yellow", "korugar"}, {"orange", "okaara"}};
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode creative");
            com.lanterna.necron.SagaNecron.zerar(sp);
            var t = com.lanterna.necron.SagaNecron.tag(sp);
            t.putBoolean("dividido", true); t.putString("tropa", "green"); t.putBoolean("fugiu", true);
            var azul = com.lanterna.item.PowerRingItem.create(com.lanterna.corps.BuiltinCorps.BLUE.id(), com.lanterna.corps.BuiltinCorps.BLUE.color(), -1);
            com.lanterna.item.PowerRingItem.setOwner(azul, sp);
            com.lanterna.vida.Emocoes.tag2(sp);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> r.segundoSlot().setStackInSlot(0, azul));
            sp.getInventory().clearOrCountMatchingItems(x -> x.is(com.lanterna.lore.LoreItems.FRAGMENTO_BATERIA.get()), -1, sp.inventoryMenu.getCraftSlots());
            for (int sl = 9; sl < 36; sl++) sp.getInventory().items.set(sl, net.minecraft.world.item.ItemStack.EMPTY); // espaço para os fragmentos
            var d = com.lanterna.mission.MissionManager.data(sp);
            for (String[] a2 : alvos) {
                com.lanterna.necron.Socorro.zerar(sp.server, com.lanterna.lore.PlanetLore.byPlanet(a2[1]));
                for (String m : new String[]{"necron_s_" + a2[0], "necron_4_" + a2[0]}) { d.completed().remove(m); d.active().remove(m); }
                com.lanterna.mission.MissionManager.start(sp, "necron_s_" + a2[0]);
            }
            glog("missoes: " + d.isActive("necron_s_red") + " " + d.isActive("necron_s_yellow") + " " + d.isActive("necron_s_orange"));
        }));
        if (!SO_OKAARA) {
        // ---- Ysmault: as jaulas ----
        at(10, () -> server(sp -> { var lv = sp.server.getLevel(com.lanterna.space.SpaceBodies.byId("ysmault").dimension()); var h = com.lanterna.lore.PlanetLore.HUB; sp.teleportTo(lv, h.getX() + 0.5, 140, h.getZ() + 0.5, 0, 0); }));
        for (int i = 1; i <= 3; i++) {
            int ii = i;
            at(40, () -> server(sp -> { var b = com.lanterna.necron.Socorro.ponto(ii); sp.connection.teleport(b.getX() + 12.5, 140, b.getZ() + 0.5, 90, 40); }));
            at(80, () -> server(sp -> {
                var l = sp.serverLevel();
                var b = com.lanterna.necron.Socorro.ponto(ii);
                int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.getX() + 3, b.getZ() + 3) + 4;
                var tr = new net.minecraft.core.BlockPos(b.getX(), y, b.getZ());
                var g = l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(100, 200, 100), m -> m.getTags().contains("lanterna_guarda_jaula:ysmault:" + ii));
                glog("jaula " + ii + ": trava=" + l.getBlockState(tr).getBlock() + " guardas=" + g.size()
                        + " preso=" + l.getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(100, 200, 100), x -> x.getTags().contains("lanterna_preso_jaula:" + ii)).size());
                if (ii == 1) sp.connection.teleport(tr.getX() + 7.5, tr.getY() - 2, tr.getZ() + 0.5, 90, 10);
                sp.gameMode.destroyBlock(tr);
                glog("  com guardas: trava=" + l.getBlockState(tr).getBlock());
                for (var m : g) { m.invulnerableTime = 0; m.hurt(sp.damageSources().playerAttack(sp), 10000); }
            }));
            if (i == 1) at(5, () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); shot("cap5_jaula"); });
            at(20, () -> server(sp -> {
                var l = sp.serverLevel();
                var b = com.lanterna.necron.Socorro.ponto(ii);
                int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.getX() + 3, b.getZ() + 3) + 4;
                sp.gameMode.destroyBlock(new net.minecraft.core.BlockPos(b.getX(), y, b.getZ()));
                glog("  solto=" + com.lanterna.fonte.FonteDados.chamado(sp, "necron:preso_red_" + ii));
            }));
        }
        at(40, () -> server(sp -> { var d = com.lanterna.mission.MissionManager.data(sp); glog("prisioneiros feita=" + d.completed().contains("necron_s_red") + " defesa red ativa=" + d.isActive("necron_4_red")); }));
        // ---- Korugar: os ladrões ----
        at(10, () -> server(sp -> { var lv = sp.server.getLevel(com.lanterna.space.SpaceBodies.byId("korugar").dimension()); var b = com.lanterna.necron.Socorro.ponto(2); sp.teleportTo(lv, b.getX() + 0.5, 150, b.getZ() + 0.5, 0, 50); }));
        for (int k = 0; k < 4; k++) {
            if (k == 0) {
                at(90, () -> server(sp -> {
                    var la = sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(300, 250, 300), x -> x.getTags().contains(com.lanterna.necron.Socorro.LADRAO));
                    if (!la.isEmpty()) { var x = la.get(0); sp.connection.teleport(x.getX() + 6, x.getY() + 2, x.getZ(), 90, 15); }
                }));
                at(10, () -> { mc.options.hideGui = false; shot("cap5_ladrao"); });
            }
            at(k == 0 ? 2 : 100, () -> server(sp -> {
                var l = sp.serverLevel();
                var la = l.getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(300, 250, 300), x -> x.getTags().contains(com.lanterna.necron.Socorro.LADRAO));
                glog("ladroes=" + la.size());
                for (var x : la) { x.invulnerableTime = 0; x.hurt(sp.damageSources().playerAttack(sp), 100000); }
            }));
            at(20, () -> server(sp -> {
                for (var it : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, sp.getBoundingBox().inflate(300, 250, 300),
                        x -> x.getItem().is(com.lanterna.lore.LoreItems.FRAGMENTO_BATERIA.get()))) { sp.getInventory().add(it.getItem().copy()); it.discard(); }
            }));
        }
        at(40, () -> server(sp -> { var d = com.lanterna.mission.MissionManager.data(sp); glog("ladroes feita=" + d.completed().contains("necron_s_yellow") + " defesa yellow ativa=" + d.isActive("necron_4_yellow")); }));
        }
        // ---- Okaara: os sobreviventes ----
        at(10, () -> server(sp -> { var lv = sp.server.getLevel(com.lanterna.space.SpaceBodies.byId("okaara").dimension()); var h = com.lanterna.lore.PlanetLore.HUB; sp.teleportTo(lv, h.getX() + 0.5, 140, h.getZ() + 0.5, 0, 0); }));
        for (int i = 1; i <= 3; i++) {
            int ii = i;
            for (int tent = 0; tent < 3; tent++) {
                at(40, () -> server(sp -> {
                    if (com.lanterna.fonte.FonteDados.chamado(sp, "necron:sobrev_orange_" + ii) >= 1) return;
                    var b = com.lanterna.necron.Socorro.ponto(ii);
                    var v = sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(b).inflate(30, 300, 30),
                            x -> x.getTags().contains(com.lanterna.necron.Socorro.CIVIL + ":okaara:" + ii)).stream().findFirst().orElse(null);
                    glog("posto " + ii + ": civil=" + (v != null) + " feito=" + com.lanterna.lore.LoreWorldData.get(sp.server).siteBuilt("saga:socorro:okaara:posto:" + ii)
                            + " carregado=" + sp.serverLevel().areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(b.getX() >> 4, b.getZ() >> 4))
                            + " ativa=" + com.lanterna.mission.MissionManager.data(sp).isActive("necron_s_orange") + " dim=" + sp.level().dimension().location());
                    if (v == null) { sp.connection.teleport(b.getX() + 0.5, 140, b.getZ() + 0.5, 0, 60); return; }
                    if (v.isNoGravity()) return;
                    sp.connection.teleport(v.getX() + 2.5, v.getY(), v.getZ(), 90, 10);
                    sp.interactOn(v, net.minecraft.world.InteractionHand.MAIN_HAND);
                }));
                if (ii == 1 && tent == 0) { at(8, () -> shot("cap5_civil")); at(40, () -> shot("cap5_bolha")); at(22, () -> {}); }
                else at(70, () -> {});
            }
        }
        at(120, () -> server(sp -> { var d = com.lanterna.mission.MissionManager.data(sp); glog("sobreviventes feita=" + d.completed().contains("necron_s_orange") + " defesa orange ativa=" + d.isActive("necron_4_orange")); }));
        at(20, () -> { glog("FIM cap5"); mc.stop(); });
    }

    /** 0.56.9: Capítulos 8 e 9 (chamar as Tropas, o Despertar, os corrompidos de Zamaron, o Ritual da Terra). */
    private static void sceneCap89() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        final com.lanterna.lore.PlanetLore[] VI = {null};
        for (var x : com.lanterna.lore.PlanetLore.values()) if (x.corps.id().getPath().equals("violet")) VI[0] = x;
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode creative");
            sp.server.getCommands().performPrefixedCommand(src, "time set day");
            com.lanterna.necron.SagaNecron.zerar(sp);
            var t = com.lanterna.necron.SagaNecron.tag(sp);
            t.putBoolean("dividido", true); t.putString("tropa", "green"); t.putBoolean("fugiu", true);
            com.lanterna.vida.Emocoes.tag2(sp);
            var azul = com.lanterna.item.PowerRingItem.create(com.lanterna.corps.BuiltinCorps.BLUE.id(), com.lanterna.corps.BuiltinCorps.BLUE.color(), -1);
            com.lanterna.item.PowerRingItem.setOwner(azul, sp);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> r.segundoSlot().setStackInSlot(0, azul));
            com.lanterna.necron.Purificacao.zerar(sp.server);
            var d = com.lanterna.mission.MissionManager.data(sp);
            for (String m : new String[]{"necron_6a", "necron_6", "necron_7", "necron_8", "necron_9"}) { d.completed().remove(m); d.active().remove(m); }
            com.lanterna.mission.MissionManager.start(sp, "necron_6a");
            glog("6a ativa=" + d.isActive("necron_6a") + " caidas=" + com.lanterna.necron.Queda.caidas(sp.server));
        }));
        String[][] chamar = {{"red", "ysmault"}, {"yellow", "korugar"}, {"green", "oa"}, {"orange", "okaara"}};
        for (int i = 0; i < chamar.length; i++) {
            String pl = chamar[i][1]; int ii = i;
            at(20, () -> server(sp -> { var lv = sp.server.getLevel(com.lanterna.space.SpaceBodies.byId(pl).dimension()); var h = com.lanterna.lore.PlanetLore.HUB;
                lv.getChunk(h.getX() >> 4, h.getZ() >> 4);
                int y = lv.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, h.getX() + 14, h.getZ() + 4);
                sp.teleportTo(lv, h.getX() + 14.5, y + 1, h.getZ() + 4.5, 90, -20); }));
            if (i == 0) { at(60, () -> { mc.options.hideGui = false; shot("cap8_chamando"); }); at(70, () -> shot("cap8_chamado")); }
            else at(140, () -> {});
            at(10, () -> server(sp -> glog("chamou " + pl + ": " + com.lanterna.necron.UltimaLuz.chamadas(sp) + " 6 ativa=" + com.lanterna.mission.MissionManager.data(sp).isActive("necron_6"))));
        }
        at(10, () -> server(sp -> {
            var ex = com.lanterna.necron.UltimaLuz.exercito(sp.server, java.util.List.of(sp));
            glog("exercito na batalha=" + ex.size() + " " + ex);
            // a batalha já foi testada (cena final); aqui o Necron cai direto
            com.lanterna.lore.LoreWorldData.get(sp.server).markSite(com.lanterna.necron.BatalhaFinal.DERROTADO);
            var d = com.lanterna.mission.MissionManager.data(sp);
            d.active().remove("necron_6"); d.completed().add("necron_6");
            com.lanterna.mission.MissionManager.start(sp, "necron_7");
            var c = com.lanterna.necron.Escurece.camara(sp.server);
            glog("7 ativa=" + d.isActive("necron_7") + " camara=" + c + " cratera=" + com.lanterna.necron.Cratera.centro(sp.server));
            sp.teleportTo(sp.server.overworld(), c.getX() + 4.5, c.getY() - 4, c.getZ() + 0.5, 90, -10);
        }));
        at(80, () -> shot("cap9_desperta"));
        if (SCENE.equals("cap9voo")) {
            at(170, () -> server(sp -> { var cr = com.lanterna.necron.Cratera.centro(sp.server); var o = sp.server.overworld(); var cm = com.lanterna.necron.Escurece.camara(sp.server);
                double dx = cm.getX() - cr.getX(), dz = cm.getZ() - cr.getZ(), n = Math.sqrt(dx * dx + dz * dz);
                float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
                sp.teleportTo(o, cr.getX() - dx / n * 60 + 0.5, cr.getY() + 40, cr.getZ() - dz / n * 60 + 0.5, yaw, -25); }));
            at(110, () -> shot("cap9_voo"));
            at(20, () -> server(sp -> { var cr = com.lanterna.necron.Cratera.centro(sp.server); sp.connection.teleport(cr.getX() + 70.5, cr.getY() + 55, cr.getZ() + 0.5, 90, 22); }));
            at(50, () -> shot("cap9_onda"));
            at(60, () -> shot("cap9_onda2"));
            at(20, () -> { glog("FIM cap9voo"); mc.stop(); });
            return;
        }
        // olhando da borda da cratera para o lado de onde o Embrião vem
        at(170, () -> server(sp -> { var cr = com.lanterna.necron.Cratera.centro(sp.server); var o = sp.server.overworld(); var cm = com.lanterna.necron.Escurece.camara(sp.server);
            double dx = cm.getX() - cr.getX(), dz = cm.getZ() - cr.getZ(), n = Math.sqrt(dx * dx + dz * dz);
            float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            sp.teleportTo(o, cr.getX() - dx / n * 60 + 0.5, cr.getY() + 40, cr.getZ() - dz / n * 60 + 0.5, yaw, -25); }));
        at(110, () -> shot("cap9_voo"));
        at(20, () -> server(sp -> { var cr = com.lanterna.necron.Cratera.centro(sp.server); sp.connection.teleport(cr.getX() + 70.5, cr.getY() + 55, cr.getZ() + 0.5, 90, 22); }));
        at(70, () -> shot("cap9_onda"));
        for (int k = 0; k < 30; k++) at(60, () -> {});
        at(10, () -> server(sp -> glog("purificada=" + com.lanterna.necron.Purificacao.purificada(sp.server) + " 7 feita=" + com.lanterna.mission.MissionManager.data(sp).completed().contains("necron_7")
                + " 8 ativa=" + com.lanterna.mission.MissionManager.data(sp).isActive("necron_8"))));
        at(10, () -> server(sp -> { var cr = com.lanterna.necron.Cratera.centro(sp.server); var o = sp.server.overworld();
            sp.teleportTo(o, cr.getX() + 34.5, cr.getY() + 22, cr.getZ() + 0.5, 90, 20); }));
        at(40, () -> shot("cap9_terra_curada"));
        // Zamaron: os corrompidos e a líder
        at(10, () -> server(sp -> {
            if (!com.lanterna.necron.Queda.caida(sp.server, VI[0])) com.lanterna.necron.Queda.cair(sp.server, VI[0]);
            var lv = sp.server.getLevel(com.lanterna.space.SpaceBodies.byId(VI[0].planet).dimension()); var h = com.lanterna.lore.PlanetLore.HUB;
            sp.teleportTo(lv, h.getX() + 20.5, 150, h.getZ() + 0.5, 90, 30);
            // as outras duas Tropas: dadas como restauradas para o teste
            com.lanterna.lore.LoreWorldData.get(sp.server).markSite(com.lanterna.necron.Purificacao.RESTAURADA + "nok");
            com.lanterna.lore.LoreWorldData.get(sp.server).markSite(com.lanterna.necron.Purificacao.RESTAURADA + "odym");
        }));
        at(300, () -> server(sp -> glog("zamaron pronta=" + com.lanterna.necron.Queda.pronta(sp.server, VI[0]) + " corrompidos=" + sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(150, 250, 150), x -> x.getTags().contains(com.lanterna.necron.Purificacao.CORR)).size())));
        at(5, () -> server(sp -> { var c = sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(150, 250, 150), x -> x.getTags().contains(com.lanterna.necron.Purificacao.CORR)).stream().findFirst().orElse(null);
            if (c != null) sp.connection.teleport(c.getX() + 6, c.getY() + 2, c.getZ(), 90, 15); }));
        at(20, () -> shot("cap9_corrompido"));
        for (int k = 0; k < 4; k++) at(50, () -> server(sp -> {
            for (var c : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(150, 250, 150), x -> x.getTags().contains(com.lanterna.necron.Purificacao.CORR))) {
                c.invulnerableTime = 0; c.hurt(sp.damageSources().playerAttack(sp), 100000); }
        }));
        at(80, () -> server(sp -> { var c = sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(150, 250, 150), x -> x.getTags().contains(com.lanterna.necron.Purificacao.LIDER)).stream().findFirst().orElse(null);
            glog("lider=" + (c != null));
            if (c != null) sp.connection.teleport(c.getX() + 7, c.getY() + 2, c.getZ(), 90, 12); }));
        at(20, () -> shot("cap9_lider"));
        at(5, () -> server(sp -> {
            for (var c : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(150, 250, 150), x -> x.getTags().contains(com.lanterna.necron.Purificacao.LIDER))) {
                c.invulnerableTime = 0; c.hurt(sp.damageSources().playerAttack(sp), 100000); }
        }));
        at(60, () -> server(sp -> glog("zamaron caida=" + com.lanterna.necron.Queda.caida(sp.server, VI[0]) + " 8 feita=" + com.lanterna.mission.MissionManager.data(sp).completed().contains("necron_8")
                + " 9 ativa=" + com.lanterna.mission.MissionManager.data(sp).isActive("necron_9"))));
        at(40, () -> shot("cap9_restaurada"));
        // o Ritual
        at(10, () -> server(sp -> { var cr = com.lanterna.necron.Cratera.centro(sp.server); var o = sp.server.overworld();
            sp.teleportTo(o, cr.getX() + 0.5, cr.getY() + 2, cr.getZ() + 14.5, 180, -30); }));
        at(200, () -> server(sp -> { var cr = com.lanterna.necron.Cratera.centro(sp.server); sp.connection.teleport(cr.getX() + 0.5, cr.getY() + 20, cr.getZ() + 48.5, 180, -32); }));
        at(60, () -> shot("cap9_ritual"));
        at(120, () -> shot("cap9_partida"));
        at(300, () -> shot("cap9_parallax"));
        at(20, () -> server(sp -> glog("fim=" + com.lanterna.necron.Purificacao.fim(sp.server) + " 9 feita=" + com.lanterna.mission.MissionManager.data(sp).completed().contains("necron_9"))));
        at(20, () -> { glog("FIM cap89"); mc.stop(); });
    }

    /** 0.57.0: a Tentação (recusar e enfrentar o Espectro; aceitar e seguir a linha corrompida até a Noite Eterna). */
    private static void sceneTentacao() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        java.util.function.Consumer<String> matar = tag -> server(sp -> {
            for (var m : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(150, 150, 150), x -> x.getTags().contains(tag))) {
                m.invulnerableTime = 0; m.hurt(sp.damageSources().playerAttack(sp), 100000); }
        });
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode creative");
            sp.server.getCommands().performPrefixedCommand(src, "time set day");
            com.lanterna.necron.SagaNecron.zerar(sp);
            com.lanterna.necron.LinhaCorrompida.zerar(sp.server);
            com.lanterna.lore.LoreWorldData.get(sp.server).resetSite(com.lanterna.necron.BatalhaFinal.DERROTADO);
            com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> d.setMorte(0));
            var dd = com.lanterna.mission.MissionManager.data(sp);
            for (String m : new String[]{"necron_espectro", "necron_c1", "necron_c2", "necron_c3", "necron_c4"}) { dd.completed().remove(m); dd.active().remove(m); }
            var t = com.lanterna.necron.SagaNecron.tag(sp);
            t.putBoolean("dividido", true); t.putString("tropa", "green"); t.putBoolean("fugiu", true);
            com.lanterna.vida.Emocoes.tag2(sp);
            var azul = com.lanterna.item.PowerRingItem.create(com.lanterna.corps.BuiltinCorps.BLUE.id(), com.lanterna.corps.BuiltinCorps.BLUE.color(), -1);
            com.lanterna.item.PowerRingItem.setOwner(azul, sp);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> r.segundoSlot().setStackInSlot(0, azul));
            var cr = com.lanterna.necron.Cratera.centro(sp.server);
            sp.teleportTo(sp.server.overworld(), cr.getX() + 120.5, sp.server.overworld().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cr.getX() + 120, cr.getZ()) + 1, cr.getZ() + 0.5, 90, 0);
            com.lanterna.necron.Tentacao.forcar(sp);
        }));
        at(90, () -> { mc.options.hideGui = false; shot("tent_pergunta"); });
        at(5, () -> { if (com.lanterna.client.necron.TentacaoScreen.ultima != null) com.lanterna.client.necron.TentacaoScreen.ultima.responder(false); });
        at(20, () -> server(sp -> {
            var r = com.lanterna.capability.ModCapabilities.get(sp).orElse(null);
            glog("NAO: anel=" + com.lanterna.power.EquipmentHelper.ring(sp).isEmpty() + "(vazio) segundo=" + r.segundoSlot().getStackInSlot(0).isEmpty()
                    + " presos=" + com.lanterna.necron.SagaNecron.tag(sp).getList("aneis_presos", 10).size() + " lugar=" + com.lanterna.necron.Tentacao.lugar(sp)
                    + " missao=" + com.lanterna.mission.MissionManager.data(sp).isActive("necron_espectro"));
            sp.connection.teleport(sp.getX() + 40, sp.getY() + 10, sp.getZ(), 90, 10);
        }));
        at(40, () -> server(sp -> { var b = com.lanterna.necron.Tentacao.lugar(sp); var l = sp.serverLevel();
            int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.getX() + 2, b.getZ());
            sp.connection.teleport(b.getX() + 2.5, y + 0.1, b.getZ() + 0.5, 90, 0); }));
        at(40, () -> server(sp -> {
            var esp = sp.serverLevel().getEntitiesOfClass(com.lanterna.necron.EspectroEntity.class, sp.getBoundingBox().inflate(40));
            glog("devolvidos: anel=" + !com.lanterna.power.EquipmentHelper.ring(sp).isEmpty() + " espectros=" + esp.size() + (esp.isEmpty() ? "" : " vida=" + esp.get(0).getMaxHealth()));
            if (!esp.isEmpty()) { var e = esp.get(0); e.setNoAi(true); e.moveTo(sp.getX() - 4, sp.getY(), sp.getZ(), -90, 0); e.setYHeadRot(-90); e.yBodyRot = -90; sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), 90, 5); }
            sp.getAbilities().flying = false; sp.onUpdateAbilities();
        }));
        at(20, () -> shot("tent_espectro"));
        at(5, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        at(10, () -> shot("tent_espectro_lado"));
        at(5, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); });
        at(5, () -> server(sp -> {
            for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.necron.EspectroEntity.class, sp.getBoundingBox().inflate(40))) {
                e.hurt(sp.serverLevel().damageSources().generic(), 5); glog("  outro dano (deve ignorar): vida=" + e.getHealth());
                e.invulnerableTime = 0; e.hurt(sp.damageSources().playerAttack(sp), 100000); }
        }));
        at(20, () -> server(sp -> glog("espectro vencido=" + com.lanterna.mission.MissionManager.data(sp).completed().contains("necron_espectro")
                + " imune=" + com.lanterna.necron.SagaNecron.tag(sp).getInt("tentacao_imune"))));
        // SIM: a linha corrompida
        at(10, () -> server(sp -> { com.lanterna.necron.SagaNecron.tag(sp).putInt("tentacao_imune", 0); com.lanterna.necron.Tentacao.forcar(sp); }));
        at(80, () -> { if (com.lanterna.client.necron.TentacaoScreen.ultima != null) com.lanterna.client.necron.TentacaoScreen.ultima.responder(true); });
        at(30, () -> server(sp -> {
            var anel = com.lanterna.power.EquipmentHelper.ring(sp);
            glog("SIM: corrompido=" + com.lanterna.necron.Tentacao.corrompido(sp) + " anel corrupcao=" + com.lanterna.item.PowerRingItem.getCorrupcao(anel)
                    + " c1=" + com.lanterna.mission.MissionManager.data(sp).isActive("necron_c1"));
            var cr = com.lanterna.necron.Cratera.centro(sp.server); var n = com.lanterna.necron.Cratera.lugarDoNecron(cr);
            sp.connection.teleport(n.getX() + 0.5, n.getY(), n.getZ() - 8.5, 0, 0);
        }));
        at(40, () -> shot("tent_juramento"));
        at(240, () -> server(sp -> { var d = com.lanterna.mission.MissionManager.data(sp); glog("c1 feita=" + d.completed().contains("necron_c1") + " c2=" + d.isActive("necron_c2")); }));
        at(10, () -> server(sp -> { var lv = sp.server.getLevel(com.lanterna.space.SpaceBodies.byId("ysmault").dimension()); var h = com.lanterna.lore.PlanetLore.HUB;
            com.lanterna.necron.Queda.zerar(sp.server, com.lanterna.lore.PlanetLore.byPlanet("ysmault"));
            lv.getChunk(h.getX() >> 4, h.getZ() >> 4);
            int y = lv.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, h.getX() + 14, h.getZ() + 4);
            sp.teleportTo(lv, h.getX() + 14.5, y + 1, h.getZ() + 4.5, 90, -20); }));
        at(300, () -> { shot("tent_apagando"); server(sp -> glog("defensores=" + sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(50), x -> x.getTags().contains(com.lanterna.necron.LinhaCorrompida.DEFENSOR)).size())); });
        at(340, () -> server(sp -> {
            glog("ysmault caida=" + com.lanterna.necron.Queda.caida(sp.server, com.lanterna.lore.PlanetLore.byPlanet("ysmault")) + " apagou1=" + com.lanterna.fonte.FonteDados.chamado(sp, "necron:apagou_1"));
            com.lanterna.fonte.FonteDados.chamado(sp, "necron:apagou_2", 1); com.lanterna.fonte.FonteDados.chamado(sp, "necron:apagou_3", 1);
        }));
        at(30, () -> server(sp -> {
            glog("c3=" + com.lanterna.mission.MissionManager.data(sp).isActive("necron_c3"));
            var c = com.lanterna.necron.Escurece.camara(sp.server);
            sp.teleportTo(sp.server.overworld(), c.getX() + 5.5, c.getY() - 4, c.getZ() + 0.5, 90, 0);
        }));
        at(60, () -> { shot("tent_guardioes"); server(sp -> glog("guardioes=" + sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(40), x -> x.getTags().contains(com.lanterna.necron.LinhaCorrompida.GUARDIAO)).size())); });
        at(5, () -> matar.accept(com.lanterna.necron.LinhaCorrompida.GUARDIAO));
        at(40, () -> server(sp -> { glog("guardioes vencidos=" + com.lanterna.fonte.FonteDados.chamado(sp, "necron:guardioes")); var c = com.lanterna.necron.Escurece.camara(sp.server); sp.connection.teleport(c.getX() + 3.5, c.getY() - 4, c.getZ() + 0.5, 90, -10); }));
        at(260, () -> { shot("tent_embriao_preso"); server(sp -> glog("preso=" + com.lanterna.fonte.FonteDados.chamado(sp, "necron:embriao_preso") + " c4=" + com.lanterna.mission.MissionManager.data(sp).isActive("necron_c4"))); });
        at(10, () -> server(sp -> { var cr = com.lanterna.necron.Cratera.centro(sp.server); var n = com.lanterna.necron.Cratera.lugarDoNecron(cr);
            sp.connection.teleport(n.getX() + 0.5, n.getY() + 30, n.getZ() - 60.5, 0, 25); }));
        at(10, () -> server(sp -> { var cr = com.lanterna.necron.Cratera.centro(sp.server); var n = com.lanterna.necron.Cratera.lugarDoNecron(cr);
            sp.connection.teleport(n.getX() + 0.5, n.getY(), n.getZ() - 12.5, 0, 0); }));
        at(250, () -> server(sp -> { var cr = com.lanterna.necron.Cratera.centro(sp.server); sp.connection.teleport(cr.getX() + 70.5, cr.getY() + 55, cr.getZ() + 0.5, 90, 22); }));
        at(30, () -> shot("tent_noite"));
        at(400, () -> server(sp -> {
            var d = com.lanterna.mission.MissionManager.data(sp);
            int caidas = com.lanterna.necron.Queda.caidas(sp.server).size();
            glog("venceu=" + com.lanterna.necron.LinhaCorrompida.venceu(sp.server) + " c4 feita=" + d.completed().contains("necron_c4") + " tropas caidas=" + caidas
                    + " caminho=" + com.lanterna.necron.ProximaSaga.caminho(sp) + " parallax=" + com.lanterna.necron.ProximaSaga.parallaxDesperto(sp.server)
                    + " purificadores=" + com.lanterna.necron.ProximaSaga.purificadoresJuraram(sp.server));
        }));
        at(20, () -> shot("tent_depois"));
        at(10, () -> server(sp -> { com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> d.setMorte(0)); com.lanterna.necron.Tentacao.zerar(sp); }));
        at(20, () -> { glog("FIM tentacao"); mc.stop(); });
    }

    /** 0.57.2: o resgate dos moradores de Okaara como um jogador de verdade (sobrevivência, voando, sem clicar). */
    private static void sceneCap5c() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode survival");
            sp.server.getCommands().performPrefixedCommand(src, "time set day");
            com.lanterna.necron.SagaNecron.zerar(sp);
            var t = com.lanterna.necron.SagaNecron.tag(sp);
            t.putBoolean("dividido", true); t.putString("tropa", "green"); t.putBoolean("fugiu", true);
            com.lanterna.vida.Emocoes.tag2(sp);
            var azul = com.lanterna.item.PowerRingItem.create(com.lanterna.corps.BuiltinCorps.BLUE.id(), com.lanterna.corps.BuiltinCorps.BLUE.color(), -1);
            com.lanterna.item.PowerRingItem.setOwner(azul, sp);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> r.segundoSlot().setStackInSlot(0, azul));
            var d = com.lanterna.mission.MissionManager.data(sp);
            com.lanterna.necron.Socorro.zerar(sp.server, com.lanterna.lore.PlanetLore.byPlanet("okaara"));
            for (String m : new String[]{"necron_s_orange", "necron_4_orange"}) { d.completed().remove(m); d.active().remove(m); }
            com.lanterna.mission.MissionManager.start(sp, "necron_s_orange");
            // tira os moradores velhos de outras rodadas
            var lv = sp.server.getLevel(com.lanterna.space.SpaceBodies.byId("okaara").dimension());
            var h = com.lanterna.lore.PlanetLore.HUB;
            sp.teleportTo(lv, h.getX() + 0.5, 140, h.getZ() + 0.5, 0, 0);
            sp.getAbilities().mayfly = true; sp.getAbilities().flying = true; sp.getAbilities().invulnerable = true; sp.onUpdateAbilities();
        }));
        for (int i = 1; i <= 3; i++) {
            int ii = i;
            at(30, () -> server(sp -> { var b = com.lanterna.necron.Socorro.ponto(ii); sp.connection.teleport(b.getX() + 0.5, 150, b.getZ() + 0.5, 0, 60); }));
            at(60, () -> server(sp -> {
                for (var m : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(60, 300, 60), x -> x.getTags().contains(com.lanterna.necron.Socorro.CERCO))) {
                    m.invulnerableTime = 0; m.hurt(sp.damageSources().playerAttack(sp), 100000); }
                var vs = sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(40, 300, 40),
                        x -> x.getTags().contains(com.lanterna.necron.Socorro.CIVIL + ":okaara:" + ii));
                // sobras de rodadas antigas: fica só o mais novo
                vs.sort(java.util.Comparator.comparingInt(x -> x.tickCount));
                for (int k = 1; k < vs.size(); k++) vs.get(k).discard();
                var v = vs.isEmpty() ? null : vs.get(0);
                glog("posto " + ii + ": civil=" + (v != null) + " (havia " + vs.size() + ")");
                if (ii == 3) { com.lanterna.mission.MissionManager.data(sp).active().remove("necron_s_orange"); glog("  (missao desligada para o teste)"); }
                // pairando com o anel: 3 blocos ao lado e 2,5 acima, sem clicar
                if (v != null) sp.connection.teleport(v.getX() + 3, v.getY() + 2.5, v.getZ(), 90, 30);
            }));
            at(30, () -> { if (ii == 1) { mc.options.hideGui = false; shot("cap5c_pairando"); } });
            at(120, () -> server(sp -> glog("  salvo=" + com.lanterna.lore.LoreWorldData.get(sp.server).siteBuilt("saga:socorro:okaara:posto:" + ii + ":salvo")
                    + " fonte=" + com.lanterna.fonte.FonteDados.chamado(sp, "necron:sobrev_orange_" + ii))));
        }
        at(20, () -> server(sp -> { sp.getAbilities().invulnerable = false; sp.onUpdateAbilities(); }));
        at(20, () -> { glog("FIM cap5c"); mc.stop(); });
    }

    /** 0.57.3: o anel da Morte não gasta carga (Anel Preto e Portador Negro); um anel comum continua gastando. */
    private static void sceneMorteCarga() {
        Minecraft mc = Minecraft.getInstance();
        palco(mc);
        String[] casos = {"green", "black", "portador"};
        for (String caso : casos) {
            at(30, () -> server(sp -> {
                var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
                com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> d.setMorte(0));
                sp.server.getCommands().performPrefixedCommand(src, "lantern ring " + (caso.equals("black") ? "black" : "green"));
                sp.server.getCommands().performPrefixedCommand(src, "gamemode survival");
            }));
            at(20, () -> server(sp -> {
                if (caso.equals("portador")) com.lanterna.morte.Corrupcao.marcarAnel(sp, 3);
                var r = com.lanterna.capability.ModCapabilities.get(sp).orElse(null);
                com.lanterna.power.RingPowers.setCharge(sp, r, r.maxCharge() / 2);
            }));
            at(20, () -> server(sp -> {
                var r = com.lanterna.capability.ModCapabilities.get(sp).orElse(null);
                int antes = r.charge();
                for (int k = 0; k < 5; k++) { com.lanterna.construct.Constructs.cast(sp, "punho"); }
                com.lanterna.power.RingPowers.setCharge(sp, r, r.charge() - 30);
                glog(caso + ": corps=" + r.corps() + " corrupcao=" + com.lanterna.item.PowerRingItem.getCorrupcao(com.lanterna.power.EquipmentHelper.ring(sp))
                        + " carga depois de metade=" + antes + " depois de gastar=" + r.charge() + " max=" + r.maxCharge());
            }));
        }
        at(20, () -> server(sp -> {
            com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> d.setMorte(0));
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode creative");
        }));
        at(20, () -> { glog("FIM mortecarga"); mc.stop(); });
    }

    /** 0.58.0: as cutscenes novas (queda, despertar, juramento, noite, parallax, espectro). */
    private static void sceneCenas() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode creative");
            sp.server.getCommands().performPrefixedCommand(src, "time set day");
            com.lanterna.necron.SagaNecron.zerar(sp);
            com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> d.setMorte(0));
            com.lanterna.necron.Purificacao.zerar(sp.server);
            com.lanterna.necron.LinhaCorrompida.zerar(sp.server);
            com.lanterna.lore.LoreWorldData.get(sp.server).resetSite(com.lanterna.necron.BatalhaFinal.DERROTADO);
            var t = com.lanterna.necron.SagaNecron.tag(sp);
            t.putBoolean("dividido", true); t.putString("tropa", "green"); t.putBoolean("fugiu", true);
            com.lanterna.vida.Emocoes.tag2(sp);
            var azul = com.lanterna.item.PowerRingItem.create(com.lanterna.corps.BuiltinCorps.BLUE.id(), com.lanterna.corps.BuiltinCorps.BLUE.color(), -1);
            com.lanterna.item.PowerRingItem.setOwner(azul, sp);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> r.segundoSlot().setStackInSlot(0, azul));
            var d = com.lanterna.mission.MissionManager.data(sp);
            for (String m : new String[]{"necron_7", "necron_8", "necron_9", "necron_10", "necron_espectro", "necron_c1", "necron_c2", "necron_c2b", "necron_c2c", "necron_c3", "necron_c3b", "necron_c4"}) { d.completed().remove(m); d.active().remove(m); }
            var cr = com.lanterna.necron.Cratera.centro(sp.server); var n = com.lanterna.necron.Cratera.lugarDoNecron(cr);
            sp.teleportTo(sp.server.overworld(), n.getX() + 0.5, n.getY(), n.getZ() - 12.5, 0, 0);
        }));
        // 1) a queda do Necron (com o Necron vivo, para ter onde ele está)
        at(40, () -> server(sp -> { var cr = com.lanterna.necron.Cratera.centro(sp.server); var n = sp.serverLevel().getEntitiesOfClass(com.lanterna.necron.NecronEntity.class, sp.getBoundingBox().inflate(60)).stream().findFirst().orElse(null);
            glog("necron=" + (n != null));
            var pos = n != null ? n.position() : net.minecraft.world.phys.Vec3.atBottomCenterOf(com.lanterna.necron.Cratera.lugarDoNecron(cr));
            // como no jogo: o Necron vencido some na hora e a cena desenha a queda dele
            com.lanterna.lore.LoreWorldData.get(sp.server).markSite(com.lanterna.necron.BatalhaFinal.DERROTADO);
            if (n != null) n.discard();
            com.lanterna.necron.Cenas.mostrar(sp, "queda", pos, net.minecraft.world.phys.Vec3.atBottomCenterOf(cr), sp.position()); }));
        at(50, () -> { mc.options.hideGui = false; shot("cena_queda_1"); });
        at(65, () -> shot("cena_queda_2"));
        at(60, () -> shot("cena_queda_3"));
        at(70, () -> server(sp -> com.lanterna.lore.LoreWorldData.get(sp.server).resetSite(com.lanterna.necron.BatalhaFinal.DERROTADO)));
        if (SCENE.equals("cenaqueda")) { at(20, () -> { glog("FIM cenaqueda"); mc.stop(); }); return; }
        // 2) a visão de Parallax
        at(10, () -> server(sp -> com.lanterna.necron.Cenas.mostrar(sp, "parallax")));
        at(110, () -> shot("cena_parallax"));
        at(100, () -> {});
        // 3) o Juramento (linha corrompida)
        at(10, () -> server(sp -> com.lanterna.necron.Tentacao.forcar(sp)));
        at(70, () -> { if (com.lanterna.client.necron.TentacaoScreen.ultima != null) com.lanterna.client.necron.TentacaoScreen.ultima.responder(true); });
        at(20, () -> server(sp -> { var cr = com.lanterna.necron.Cratera.centro(sp.server); var n = com.lanterna.necron.Cratera.lugarDoNecron(cr);
            sp.connection.teleport(n.getX() + 0.5, n.getY(), n.getZ() - 9.5, 0, 0); glog("c1=" + com.lanterna.mission.MissionManager.data(sp).isActive("necron_c1")); }));
        at(50, () -> shot("cena_juramento_1"));
        at(70, () -> shot("cena_juramento_2"));
        at(80, () -> shot("cena_juramento_3"));
        at(60, () -> server(sp -> glog("c1 feita=" + com.lanterna.mission.MissionManager.data(sp).completed().contains("necron_c1"))));
        // 4) a Noite Eterna
        at(10, () -> server(sp -> {
            var d = com.lanterna.mission.MissionManager.data(sp);
            for (String m : new String[]{"necron_c2", "necron_c2b", "necron_c2c", "necron_c3", "necron_c3b"}) { d.active().remove(m); d.completed().add(m); }
            com.lanterna.mission.MissionManager.start(sp, "necron_c4");
            var cr = com.lanterna.necron.Cratera.centro(sp.server); var n = com.lanterna.necron.Cratera.lugarDoNecron(cr);
            sp.connection.teleport(n.getX() + 0.5, n.getY(), n.getZ() - 6.5, 0, 0);
        }));
        at(70, () -> shot("cena_noite_1"));
        at(60, () -> shot("cena_noite_2"));
        at(120, () -> shot("cena_noite_3"));
        at(330, () -> shot("cena_parallax_anel"));
        at(80, () -> server(sp -> glog("noite: venceu=" + com.lanterna.necron.LinhaCorrompida.venceu(sp.server))));
        // 5) o Despertar (linha do herói)
        at(10, () -> server(sp -> {
            com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> d.setMorte(0));
            com.lanterna.necron.Tentacao.zerar(sp);
            com.lanterna.necron.LinhaCorrompida.zerar(sp.server);
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            com.lanterna.lore.LoreWorldData.get(sp.server).markSite(com.lanterna.necron.BatalhaFinal.DERROTADO);
            com.lanterna.necron.Purificacao.zerar(sp.server);
            com.lanterna.mission.MissionManager.start(sp, "necron_7");
            var c = com.lanterna.necron.Escurece.camara(sp.server);
            sp.teleportTo(sp.server.overworld(), c.getX() + 4.5, c.getY() - 4, c.getZ() + 0.5, 90, -10);
        }));
        at(60, () -> shot("cena_despertar_1"));
        at(90, () -> shot("cena_despertar_2"));
        at(150, () -> { shot("cena_despertar_3"); server(sp -> glog("despertar: jogador perto da cratera=" + (sp.blockPosition().distSqr(com.lanterna.necron.Cratera.centro(sp.server)) < 80 * 80))); });
        at(110, () -> shot("cena_despertar_4"));
        at(60, () -> shot("cena_despertar_5"));
        at(40, () -> {});
        // 6) o Espectro
        at(10, () -> server(sp -> { com.lanterna.necron.SagaNecron.tag(sp).putInt("tentacao_imune", 0); com.lanterna.lore.LoreWorldData.get(sp.server).resetSite(com.lanterna.necron.BatalhaFinal.DERROTADO);
            var cr = com.lanterna.necron.Cratera.centro(sp.server); var o = sp.server.overworld();
            o.getChunk((cr.getX() + 120) >> 4, cr.getZ() >> 4);
            sp.teleportTo(o, cr.getX() + 120.5, o.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cr.getX() + 120, cr.getZ()) + 0.2, cr.getZ() + 0.5, 90, 0); }));
        at(20, () -> server(sp -> com.lanterna.necron.Tentacao.forcar(sp)));
        at(70, () -> { if (com.lanterna.client.necron.TentacaoScreen.ultima != null) com.lanterna.client.necron.TentacaoScreen.ultima.responder(false); });
        at(20, () -> server(sp -> sp.connection.teleport(sp.getX() + 30, sp.getY() + 5, sp.getZ(), 90, 0)));
        at(30, () -> server(sp -> { var b = com.lanterna.necron.Tentacao.lugar(sp);
            sp.connection.teleport(b.getX() + 1.5, b.getY() + 0.5, b.getZ() + 0.5, 90, 0); }));
        at(45, () -> shot("cena_espectro_1"));
        at(45, () -> shot("cena_espectro_2"));
        at(40, () -> server(sp -> {
            for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.necron.EspectroEntity.class, sp.getBoundingBox().inflate(40))) {
                glog("espectro de pe: y=" + e.getY() + " ai=" + !e.isNoAi()); e.discard(); }
            com.lanterna.necron.Tentacao.zerar(sp);
            com.lanterna.lore.LoreWorldData.get(sp.server).markSite(com.lanterna.necron.BatalhaFinal.DERROTADO);
        }));
        at(20, () -> { glog("FIM cenas"); mc.stop(); });
    }

    /** 0.58.0: as missões novas (A Caçada, Aurora Apagada, A Última Resistência, O Dia Seguinte). */
    private static void sceneMissoes58() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        java.util.function.Consumer<String> matar = tag -> server(sp -> {
            for (var m : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(150, 150, 150), x -> x.getTags().contains(tag))) {
                m.invulnerableTime = 0; m.hurt(sp.damageSources().playerAttack(sp), 100000); }
        });
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode creative");
            sp.server.getCommands().performPrefixedCommand(src, "time set day");
            com.lanterna.necron.SagaNecron.zerar(sp);
            com.lanterna.necron.CorrompidaMeio.zerar(sp.server);
            com.lanterna.necron.LinhaCorrompida.zerar(sp.server);
            var t = com.lanterna.necron.SagaNecron.tag(sp);
            t.putBoolean("dividido", true); t.putString("tropa", "green"); t.putBoolean("fugiu", true); t.putBoolean("corrompido", true);
            var d = com.lanterna.mission.MissionManager.data(sp);
            for (String m : new String[]{"necron_c2b", "necron_c2c", "necron_c3", "necron_c3b", "necron_c4", "necron_10"}) { d.completed().remove(m); d.active().remove(m); }
            com.lanterna.mission.MissionManager.start(sp, "necron_c2b");
            glog("c2b ativa=" + d.isActive("necron_c2b"));
        }));
        for (int i = 1; i <= 4; i++) {
            int ii = i;
            at(20, () -> server(sp -> { var b = com.lanterna.necron.CorrompidaMeio.fuga(ii); var o = sp.server.overworld(); o.getChunk(b.getX() >> 4, b.getZ() >> 4);
                sp.teleportTo(o, b.getX() + 20.5, o.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.getX() + 20, b.getZ()) + 6, b.getZ() + 0.5, 90, 20); }));
            at(60, () -> server(sp -> glog("fugitivo " + ii + ": vivos=" + sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(100), x -> x.getTags().contains(com.lanterna.necron.CorrompidaMeio.FUGITIVO + ":" + ii)).size())));
            if (i == 1) at(5, () -> { mc.options.hideGui = false; shot("m58_fugitivo"); });
            at(5, () -> matar.accept(com.lanterna.necron.CorrompidaMeio.FUGITIVO + ":" + ii));
            at(20, () -> server(sp -> glog("  caca_" + ii + "=" + com.lanterna.fonte.FonteDados.chamado(sp, "necron:caca_" + ii))));
        }
        at(30, () -> server(sp -> {
            var d = com.lanterna.mission.MissionManager.data(sp);
            glog("c2b feita=" + d.completed().contains("necron_c2b") + " c2c=" + d.isActive("necron_c2c"));
            com.lanterna.mission.MissionManager.onTalk(sp, "seguranca", "earth");
            var a = com.lanterna.terra.TerraSite.centro; var o = sp.server.overworld();
            sp.teleportTo(o, a.getX() + 20.5, o.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, a.getX(), a.getZ()) + 8, a.getZ() + 0.5, 90, 20);
        }));
        at(60, () -> { shot("m58_guardas"); server(sp -> glog("guardas=" + sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.IronGolem.class, sp.getBoundingBox().inflate(80), x -> x.getTags().contains(com.lanterna.necron.CorrompidaMeio.GUARDA)).size())); });
        at(5, () -> matar.accept(com.lanterna.necron.CorrompidaMeio.GUARDA));
        at(30, () -> server(sp -> { var a = com.lanterna.terra.TerraSite.centro; var o = sp.server.overworld();
            sp.connection.teleport(a.getX() + 2.5, o.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, a.getX(), a.getZ()) + 0.2, a.getZ() + 0.5, 90, 10);
            glog("golens=" + com.lanterna.fonte.FonteDados.chamado(sp, "necron:aurora_golens")); }));
        at(340, () -> server(sp -> { var d = com.lanterna.mission.MissionManager.data(sp);
            glog("apagada=" + com.lanterna.fonte.FonteDados.chamado(sp, "necron:aurora_apagada") + " c2c feita=" + d.completed().contains("necron_c2c") + " c3=" + d.isActive("necron_c3"));
            d.active().remove("necron_c3"); d.completed().add("necron_c3");
            com.lanterna.mission.MissionManager.start(sp, "necron_c3b");
            var cr = com.lanterna.necron.Cratera.centro(sp.server); var o = sp.server.overworld();
            o.getChunk((cr.getX() + 24) >> 4, cr.getZ() >> 4);
            int yy = Math.max(cr.getY(), o.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cr.getX() + 24, cr.getZ()));
            sp.teleportTo(o, cr.getX() + 24.5, yy + 0.2, cr.getZ() + 0.5, 90, -10);
            sp.getAbilities().flying = true; sp.onUpdateAbilities();
        }));
        at(200, () -> server(sp -> glog("resistencia ativa=" + com.lanterna.necron.Resistencia.ativa())));
        for (int k = 0; k < 8; k++) at(80, () -> matar.accept(com.lanterna.necron.Resistencia.TAG));
        at(120, () -> shot("m58_lideres"));
        for (int k = 0; k < 4; k++) at(60, () -> matar.accept(com.lanterna.necron.Resistencia.TAG));
        // a onda dos líderes: espera eles descerem e tira a foto antes do fim
        at(5, () -> {});
        at(60, () -> server(sp -> { var d = com.lanterna.mission.MissionManager.data(sp);
            glog("resistencia feita=" + com.lanterna.fonte.FonteDados.chamado(sp, "necron:resistencia") + " c3b feita=" + d.completed().contains("necron_c3b") + " c4=" + d.isActive("necron_c4")); }));
        // o epílogo do herói
        at(10, () -> server(sp -> {
            com.lanterna.necron.SagaNecron.tag(sp).remove("corrompido");
            com.lanterna.necron.Epilogo.zerar(sp);
            var d = com.lanterna.mission.MissionManager.data(sp);
            d.active().remove("necron_c4");
            com.lanterna.mission.MissionManager.start(sp, "necron_10");
            var a = com.lanterna.terra.TerraSite.centro; var o = sp.server.overworld();
            sp.teleportTo(o, a.getX() + 30.5, o.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, a.getX(), a.getZ()) + 18, a.getZ() + 0.5, 90, -10);
        }));
        at(70, () -> shot("m58_fogos"));
        at(5, () -> server(sp -> { com.lanterna.mission.MissionManager.onTalk(sp, "seguranca", "earth"); com.lanterna.mission.MissionManager.onTalk(sp, "cientista", "earth"); }));
        at(40, () -> server(sp -> {
            boolean tem = false;
            for (var s : sp.getInventory().items) if (s.is(com.lanterna.lore.LoreItems.MEDALHA_ULTIMA_LUZ.get())) tem = true;
            glog("necron_10 feita=" + com.lanterna.mission.MissionManager.data(sp).completed().contains("necron_10") + " medalha=" + tem);
        }));
        at(20, () -> { glog("FIM missoes58"); mc.stop(); });
    }

    /** 0.58.1: fotos do modelo novo do Necron (crânio de perto, corpo inteiro, lados e costas). */
    private static void sceneNecronModelo() {
        Minecraft mc = Minecraft.getInstance();
        palco(mc);
        final double[] base = new double[3];
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "gamemode creative");
            sp.server.getCommands().performPrefixedCommand(src, "time set noon");
            com.lanterna.lore.LoreWorldData.get(sp.server).resetSite(com.lanterna.necron.BatalhaFinal.DERROTADO);
            var cr = com.lanterna.necron.Cratera.centro(sp.server); var n = com.lanterna.necron.Cratera.lugarDoNecron(cr);
            sp.teleportTo(sp.server.overworld(), n.getX() + 0.5, n.getY() + 2, n.getZ() + 8.5, 180, 0);
            sp.getAbilities().flying = true; sp.onUpdateAbilities();
        }));
        at(80, () -> server(sp -> {
            var n = sp.serverLevel().getEntitiesOfClass(com.lanterna.necron.NecronEntity.class, sp.getBoundingBox().inflate(60)).stream().findFirst().orElse(null);
            glog("necron=" + (n != null));
            if (n == null) return;
            n.setNoAi(true);
            n.setYRot(0); n.yBodyRot = 0; n.yHeadRot = 0; n.yBodyRotO = 0; n.yHeadRotO = 0;
            base[0] = n.getX(); base[1] = n.getY(); base[2] = n.getZ();
        }));
        mc.options.hideGui = true;
        // (dx, dy, dz, yaw, pitch, nome): a câmera é o olho do jogador
        double[][] tomadas = {
                {0, 3.0, 2.3, 180, 8}, {0.9, 3.2, 1.9, 155, 10}, {0, 1.9, 7.5, 180, -8}, {6.5, 2.2, 0, 90, -5},
                {0, 2.2, -6.5, 0, -5}, {2.2, 0.2, 3.2, 145, -38}, {-1.6, 2.7, 1.4, 228, 2}};
        String[] nomes = {"nec_cranio", "nec_cranio_lado", "nec_corpo", "nec_lado", "nec_costas", "nec_baixo", "nec_rosto_esq"};
        for (int i = 0; i < tomadas.length; i++) {
            int ii = i;
            at(15, () -> server(sp -> {
                double[] t = tomadas[ii];
                var n = sp.serverLevel().getEntitiesOfClass(com.lanterna.necron.NecronEntity.class, sp.getBoundingBox().inflate(60)).stream().findFirst().orElse(null);
                if (n != null) { n.setYRot(0); n.yBodyRot = 0; n.yHeadRot = 0; }
                sp.connection.teleport(base[0] + t[0], base[1] + t[1] - sp.getEyeHeight(), base[2] + t[2], (float) t[3], (float) t[4]);
            }));
            at(25, () -> shot(nomes[ii]));
        }
        at(10, () -> server(sp -> { var n = sp.serverLevel().getEntitiesOfClass(com.lanterna.necron.NecronEntity.class, sp.getBoundingBox().inflate(60)).stream().findFirst().orElse(null); if (n != null) n.setNoAi(false); }));
        at(10, () -> { mc.options.hideGui = false; glog("FIM necronmodelo"); mc.stop(); });
    }

    /** 0.58.2: a Forma do Necron (o Arauto vira o Necron). */
    private static void sceneNecroforma() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> d.setMorte(0));
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring black");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode survival");
            sp.server.getCommands().performPrefixedCommand(src, "time set noon");
            sp.getAbilities().invulnerable = true; sp.getAbilities().mayfly = true; sp.onUpdateAbilities();
            glog("arauto=" + com.lanterna.morte.AnelPreto.arauto(sp) + " nivel afinidade=" + com.lanterna.construct.Constructs.level(sp));
        }));
        at(20, () -> server(sp -> {
            com.lanterna.construct.Constructs.cast(sp, "necroforma");
            glog("pelo construto: ativa=" + com.lanterna.morte.Necroforma.ativa(sp));
            if (!com.lanterna.morte.Necroforma.ativa(sp)) com.lanterna.morte.Necroforma.ativar(sp, 1f);
            glog("ativa=" + com.lanterna.morte.Necroforma.ativa(sp));
        }));
        at(30, () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); });
        at(20, () -> shot("nf_frente"));
        at(5, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        at(15, () -> shot("nf_costas"));
        at(5, () -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        at(15, () -> shot("nf_1p"));
        // a foice e a aura
        at(5, () -> server(sp -> {
            var l = sp.serverLevel();
            for (int i = 0; i < 3; i++) {
                var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(l);
                double a = Math.toRadians(sp.getYRot() + 90 + (i - 1) * 25);
                z.moveTo(sp.getX() + Math.cos(a) * 2.5, sp.getY(), sp.getZ() + Math.sin(a) * 2.5, 0, 0);
                z.setNoAi(true); z.addTag("nf_alvo"); l.addFreshEntity(z);
            }
        }));
        at(30, () -> server(sp -> {
            var zs = sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class, sp.getBoundingBox().inflate(6), x -> x.getTags().contains("nf_alvo"));
            String antes = ""; for (var z : zs) antes += (int) z.getHealth() + "(" + z.hasEffect(net.minecraft.world.effect.MobEffects.WITHER) + ") ";
            sp.setHealth(sp.getMaxHealth() * 0.5f);
            float vida0 = sp.getHealth();
            if (!zs.isEmpty()) sp.attack(zs.get(0));
            String depois = ""; for (var z : zs) depois += (int) z.getHealth() + " ";
            glog("zumbis antes=" + antes + " depois do golpe=" + depois + " vida do jogador " + vida0 + " -> " + sp.getHealth());
            for (var z : zs) z.discard();
        }));
        at(10, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); server(sp -> { sp.getAbilities().flying = true; sp.onUpdateAbilities(); }); });
        for (int k = 0; k < 20; k++) at(1, () -> server(sp -> { var v = sp.getViewVector(1f).multiply(1, 0, 1).normalize().scale(0.6); sp.setDeltaMovement(v.x, 0.05, v.z); sp.hurtMarked = true; }));
        at(1, () -> shot("nf_voando"));
        at(20, () -> server(sp -> {
            com.lanterna.morte.Necroforma.encerrar(sp);
            glog("encerrada: ativa=" + com.lanterna.morte.Necroforma.ativa(sp));
            sp.getAbilities().invulnerable = false; sp.onUpdateAbilities();
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode creative");
        }));
        at(20, () -> shot("nf_depois"));
        at(10, () -> { glog("FIM necroforma"); mc.stop(); });
    }

    /** 0.58.3: as animações da Forma do Necron (andar, voar, golpe da foice) e do chefe. */
    private static void sceneNecronAnim() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> d.setMorte(0));
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring black");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode survival");
            sp.server.getCommands().performPrefixedCommand(src, "time set noon");
            sp.getAbilities().invulnerable = true; sp.onUpdateAbilities();
        }));
        at(20, () -> server(sp -> { com.lanterna.morte.Necroforma.ativar(sp, 1f); glog("ativa=" + com.lanterna.morte.Necroforma.ativa(sp)); }));
        at(20, () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); });
        at(20, () -> shot("na_parado"));
        // andando
        at(1, () -> hold(mc.options.keyUp, true));
        at(14, () -> shot("na_andando"));
        at(1, () -> hold(mc.options.keyUp, false));
        // o golpe: zumbis na frente, ataque no ar
        at(10, () -> server(sp -> {
            var l = sp.serverLevel();
            for (int i = 0; i < 3; i++) {
                var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(l);
                double a = Math.toRadians(sp.getYRot() + 90 + (i - 1) * 30);
                z.moveTo(sp.getX() + Math.cos(a) * 3.2, sp.getY(), sp.getZ() + Math.sin(a) * 3.2, 0, 0);
                z.setNoAi(true); z.addTag("na_alvo"); z.setHealth(20); l.addFreshEntity(z);
            }
        }));
        at(20, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); look(0, 10); });
        at(10, () -> mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND));
        at(3, () -> shot("na_golpe_1"));
        at(3, () -> shot("na_golpe_2"));
        at(3, () -> shot("na_golpe_3"));
        at(10, () -> server(sp -> {
            String v = ""; for (var z : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class, sp.getBoundingBox().inflate(8), x -> x.getTags().contains("na_alvo"))) { v += (int) z.getHealth() + " "; }
            glog("zumbis depois do corte no ar: " + v);
        }));
        at(5, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        at(5, () -> mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND));
        at(4, () -> shot("na_golpe_frente"));
        at(20, () -> server(sp -> { for (var z : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class, sp.getBoundingBox().inflate(8), x -> x.getTags().contains("na_alvo"))) z.discard(); }));
        // voando com o voo do anel
        at(5, () -> { look(0, 0); if (!com.lanterna.client.ClientRingData.flight) com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.network.ToggleFlightPacket()); });
        at(20, () -> cmd("tp @s ~ ~12 ~"));
        at(20, () -> { glog("voo do anel=" + com.lanterna.client.flight.ClientFlight.isFlying(mc.player)); look(0, 0); hold(mc.options.keyUp, true); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); });
        at(12, () -> { glog("voando vel=" + String.format("%.2f", com.lanterna.client.flight.ClientFlight.localSpeed() * 20) + " b/s tilt=" + com.lanterna.client.flight.ClientFlight.tilt(mc.player, 0)); shot("na_voando"); });
        at(1, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        at(2, () -> shot("na_voando_frente"));
        at(1, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        at(1, () -> hold(mc.options.keyUp, false));
        // o chefe: perto da cratera, ele golpeia
        at(20, () -> server(sp -> {
            com.lanterna.morte.Necroforma.encerrar(sp);
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode creative");
            com.lanterna.lore.LoreWorldData.get(sp.server).resetSite(com.lanterna.necron.BatalhaFinal.DERROTADO);
            var cr = com.lanterna.necron.Cratera.centro(sp.server); var n = com.lanterna.necron.Cratera.lugarDoNecron(cr);
            sp.teleportTo(sp.server.overworld(), n.getX() + 0.5, n.getY() + 2, n.getZ() + 9.5, 180, 0);
        }));
        at(60, () -> server(sp -> {
            var n = sp.serverLevel().getEntitiesOfClass(com.lanterna.necron.NecronEntity.class, sp.getBoundingBox().inflate(40)).stream().findFirst().orElse(null);
            glog("necron=" + (n != null));
            if (n != null) n.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        }));
        at(5, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); shot("na_chefe_golpe"); });
        at(30, () -> shot("na_chefe_parado"));
        at(10, () -> server(sp -> { sp.getAbilities().invulnerable = false; sp.onUpdateAbilities(); }));
        at(10, () -> { mc.options.hideGui = false; glog("FIM necronanim"); mc.stop(); });
    }

    /** depuração: o que tem de água/azul pela Fonte. */
    private static void sceneAchaAgua() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> server(sp -> {
            var k = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, com.lanterna.LanternaMod.id("fonte_vermelho"));
            sp.teleportTo(sp.server.getLevel(k), 0.5, 101, 3.5, 0, 0); }));
        at(200, () -> server(sp -> { var l = sp.serverLevel(); var m = new net.minecraft.core.BlockPos.MutableBlockPos();
            java.util.Map<String, Integer> conta = new java.util.HashMap<>(); java.util.Map<String, String> ex = new java.util.HashMap<>();
            for (int x = -120; x <= 120; x += 1) for (int z = -170; z <= 200; z += 1) for (int y = 0; y <= 99; y++) {
                m.set(x, y, z); if (!l.hasChunkAt(m)) continue; var st = l.getBlockState(m); if (st.isAir()) continue;
                String n = st.getBlock().toString(); if (n.contains("deepslate") || n.contains("concrete") || n.contains("blackstone") || n.contains("barrier")) continue;
                conta.merge(n, 1, Integer::sum); ex.putIfAbsent(n, m.toShortString()); }
            glog("abaixo de 100: " + conta + " exemplos " + ex); }));
        at(20, () -> { glog("FIM achaagua"); mc.stop(); });
    }

    /** 0.61.0: as Fontes reformadas (só o essencial, no estilo de cada emoção), a corrida, os fragmentos e o altar. */
    private static void sceneFonte061() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        String[] tropas = System.getProperty("lanterna.autotest.cor", "verde,amarelo,vermelho,laranja,azul,indigo,violeta").split(",");
        java.util.function.Consumer<String> ir = t -> server(sp -> {
            var k = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, com.lanterna.LanternaMod.id("fonte_" + t));
            sp.teleportTo(sp.server.getLevel(k), 0.5, 101, 3.5, 0, 0); sp.getAbilities().flying = true; sp.getAbilities().invulnerable = true; sp.onUpdateAbilities(); });
        at(40, () -> { cmd("gamemode creative"); server(sp -> { var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green"); }); });
        for (String t : tropas) {
            at(10, () -> ir.accept(t));
            waitFor(() -> false, 60);
            waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 20 * 120);
            at(40, () -> { mc.options.hideGui = true; server(sp -> sp.teleportTo(sp.serverLevel(), 70.5, 175, 40.5, 120, 38)); });
            at(80, () -> shot("f061_" + t + "_geral"));
            at(5, () -> server(sp -> sp.teleportTo(sp.serverLevel(), -6.5, 112, 14.5, 120, 25)));
            at(60, () -> shot("f061_" + t + "_arena"));
            at(5, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 30.5, 118, 112.5, 135, 25)));
            at(60, () -> shot("f061_" + t + "_chefe"));
        }
        // a corrida (na última Fonte): passa pelos anéis em ordem
        at(10, () -> { mc.options.hideGui = false; com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.fonte.AtividadesFonte.Pedido("corrida")); });
        for (int i = 0; i < com.lanterna.fonte.AtividadesFonte.ANEIS.length; i++) {
            int ii = i;
            at(i == 0 ? 20 : 30, () -> server(sp -> { var a = com.lanterna.fonte.AtividadesFonte.ANEIS[ii]; sp.teleportTo(sp.serverLevel(), a.x, a.y - 0.9, a.z, 0, 0); }));
            if (i == 3) at(2, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); shot("f061_corrida"); });
        }
        at(30, () -> server(sp -> glog("corrida: melhor=" + com.lanterna.fonte.AtividadesFonte.melhor(sp, tropas[tropas.length - 1]) + " essencia=" + com.lanterna.fonte.FonteDados.essencia(sp))));
        // um fragmento: espera aparecer e vai até ele
        waitFor(() -> !com.lanterna.client.fonte.AtividadesCliente.fragmentos.isEmpty(), 20 * 70);
        at(5, () -> { var f = com.lanterna.client.fonte.AtividadesCliente.fragmentos.get(0);
            server(sp -> { glog("fragmento em " + f + " essencia antes=" + com.lanterna.fonte.FonteDados.essencia(sp)); sp.teleportTo(sp.serverLevel(), f.x + 3, f.y - 0.5, f.z, 90, 10); }); });
        at(20, () -> { mc.options.hideGui = true; shot("f061_fragmento"); });
        at(5, () -> { var f = com.lanterna.client.fonte.AtividadesCliente.fragmentos.get(0); server(sp -> sp.teleportTo(sp.serverLevel(), f.x, f.y - 0.9, f.z, 0, 0)); });
        at(20, () -> server(sp -> glog("fragmento: essencia depois=" + com.lanterna.fonte.FonteDados.essencia(sp))));
        // o altar
        at(5, () -> { mc.options.hideGui = false; server(sp -> com.lanterna.fonte.Desafios.abrir(sp, tropas[tropas.length - 1])); });
        at(30, () -> shot("f061_altar"));
        at(5, () -> { mc.setScreen(null); server(sp -> { sp.getAbilities().invulnerable = false; sp.onUpdateAbilities(); sp.teleportTo(sp.server.overworld(), 0.5, 200, 0.5, 0, 0); }); });
        at(20, () -> { glog("FIM fonte061"); mc.stop(); });
    }

    /** 0.61.1: as sete atividades das Tropas no palco acima da arena. */
    private static void sceneAtividades() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        String[] tropas = System.getProperty("lanterna.autotest.cor", "verde,amarelo,vermelho,laranja,azul,indigo,violeta").split(",");
        at(40, () -> { cmd("gamemode creative"); server(sp -> { var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green"); }); });
        for (String t : tropas) {
            at(10, () -> server(sp -> {
                var k = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, com.lanterna.LanternaMod.id("fonte_" + t));
                sp.teleportTo(sp.server.getLevel(k), -26.5, 101, 5.5, 180, 0); sp.getAbilities().invulnerable = true; sp.onUpdateAbilities(); }));
            waitFor(() -> false, 60);
            waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 20 * 120);
            at(10, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.fonte.AtividadesFonte.Pedido("tropa")));
            at(200, () -> { mc.options.hideGui = false; server(sp -> glog("atividade " + t + " pontos=" + com.lanterna.fonte.AtividadeTropa.pontos(sp))); shot("ativ_" + t + "_1p"); });
            at(5, () -> server(sp -> { sp.getAbilities().flying = true; sp.onUpdateAbilities(); sp.teleportTo(sp.serverLevel(), -26.5 + 14, 136, 14.5, 135, 50); }));
            at(40, () -> shot("ativ_" + t + "_cima"));
            at(5, () -> server(sp -> { com.lanterna.fonte.AtividadeTropa.encerrar(sp); glog("encerrou " + t + " essencia=" + com.lanterna.fonte.FonteDados.essencia(sp)); }));
            at(20, () -> server(sp -> glog("palco limpo " + t + ": " + sp.serverLevel().getBlockState(com.lanterna.fonte.AtividadeTropa.PALCO).isAir())));
        }
        at(20, () -> { glog("FIM atividades"); mc.stop(); });
    }

    /** 0.60.8: o laser e um construto na frente do caixão da prisão precisam aparecer. */
    private static void sceneLaserPrisao() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { cmd("gamemode creative"); server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            var k = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, com.lanterna.LanternaMod.id("fonte_verde"));
            sp.teleportTo(sp.server.getLevel(k), 0.5, 108, -40.5, 180, 4); sp.getAbilities().flying = true; sp.getAbilities().invulnerable = true; sp.onUpdateAbilities(); }); });
        at(200, () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); look(180, 4); });
        at(10, () -> construct("laser", true));
        at(40, () -> shot("laser_prisao"));
        at(2, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); });
        at(10, () -> shot("laser_prisao_1p"));
        at(2, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        at(5, () -> construct("laser", false));
        at(10, () -> construct("parede", true));
        at(5, () -> construct("parede", false));
        at(20, () -> shot("parede_prisao"));
        at(10, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); mc.options.hideGui = false;
            server(sp -> { sp.getAbilities().invulnerable = false; sp.onUpdateAbilities(); sp.teleportTo(sp.server.overworld(), 0.5, 200, 0.5, 0, 0); }); });
        at(20, () -> { glog("FIM laserprisao"); mc.stop(); });
    }

    /** 0.60.8: botão direito: na corrente abre a fala; num bloco não levanta o escudo; no vazio levanta. */
    private static void sceneBotaoDireito() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { cmd("gamemode survival"); server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring red");
            sp.getInventory().selected = 8; sp.getInventory().setItem(8, net.minecraft.world.item.ItemStack.EMPTY);
            var k = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, com.lanterna.LanternaMod.id("fonte_vermelho"));
            sp.teleportTo(sp.server.getLevel(k), 0.5, 101, -48.5, 180, 0); sp.getAbilities().invulnerable = true; sp.onUpdateAbilities(); }); });
        at(120, () -> {
            // mira uma corrente (o meio da primeira que cruza por cima)
            var c = com.lanterna.fonte.Prisao.correntes().get(0);
            var alvo = c[0].add(c[1]).scale(0.5);
            var d = alvo.subtract(mc.player.getEyePosition());
            look((float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))));
        });
        at(5, () -> glog("mirando a corrente: miraCorrente=" + com.lanterna.client.entidades.PrisaoCliente.miraCorrente()));
        at(2, () -> net.minecraft.client.KeyMapping.click(mc.options.keyUse.getKey()));
        at(15, () -> { glog("corrente: fala aberta=" + (mc.screen instanceof com.lanterna.client.fonte.PrisaoScreen) + " escudo=" + com.lanterna.client.combate.DefesaCliente.defendendo()); mc.setScreen(null); });
        // um bloco (o chão à frente)
        at(10, () -> look(180, 60));
        at(5, () -> { glog("mira no bloco: " + mc.hitResult.getType()); net.minecraft.client.KeyMapping.click(mc.options.keyUse.getKey()); });
        at(10, () -> glog("bloco: escudo=" + com.lanterna.client.combate.DefesaCliente.defendendo()));
        // o vazio (o céu, para longe da prisão)
        at(10, () -> look(0, -70));
        at(5, () -> { glog("mira no vazio: " + mc.hitResult.getType() + " corrente=" + com.lanterna.client.entidades.PrisaoCliente.miraCorrente());
            mc.options.keyUse.setDown(true); net.minecraft.client.KeyMapping.click(mc.options.keyUse.getKey()); });
        at(10, () -> { glog("vazio: escudo=" + com.lanterna.client.combate.DefesaCliente.defendendo()); mc.options.keyUse.setDown(false); });
        at(20, () -> server(sp -> { sp.getAbilities().invulnerable = false; sp.onUpdateAbilities();
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode creative");
            sp.teleportTo(sp.server.overworld(), 0.5, 200, 0.5, 0, 0); }));
        at(20, () -> { glog("FIM botao"); mc.stop(); });
    }

    /** 0.60.8: o selo (laser nas correntes, dois anéis = aviso e expulsão) e a calma da instabilidade. */
    private static void sceneSelo() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { cmd("gamemode creative"); server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring red");
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> r.segundoSlot().setStackInSlot(0, net.minecraft.world.item.ItemStack.EMPTY));
            sp.getPersistentData().remove("lanterna_selo_banido"); sp.getPersistentData().remove("lanterna_selo_avisos");
            var k = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, com.lanterna.LanternaMod.id("fonte_vermelho"));
            sp.teleportTo(sp.server.getLevel(k), 0.5, 112, -40.5, 180, 4); sp.getAbilities().flying = true; sp.getAbilities().invulnerable = true; sp.onUpdateAbilities(); }); });
        at(200, () -> server(sp -> { com.lanterna.fonte.Selo.somar(sp.server, "vermelho", -60); glog("selo antes=" + Math.round(com.lanterna.fonte.Selo.forca(sp.server, "vermelho")) + " essencia=" + com.lanterna.fonte.FonteDados.essencia(sp)); }));
        at(110, () -> { mc.options.hideGui = true; shot("selo_fraco"); });
        // laser: do olho até um ponto de uma corrente (a do meio, por cima do caixão)
        java.util.function.Consumer<net.minecraft.server.level.ServerPlayer> laser = sp -> {
            var c = com.lanterna.fonte.Prisao.correntes().get(1);
            net.minecraft.world.phys.Vec3 alvo = c[2].add(c[3]).scale(0.5);
            com.lanterna.fonte.Selo.laser(sp, sp.getEyePosition(), alvo.add(alvo.subtract(sp.getEyePosition()).normalize().scale(3)));
        };
        for (int i = 0; i < 20; i++) at(11, () -> server(laser));
        at(5, () -> server(sp -> glog("selo depois do laser=" + Math.round(com.lanterna.fonte.Selo.forca(sp.server, "vermelho")) + " essencia=" + com.lanterna.fonte.FonteDados.essencia(sp))));
        at(30, () -> shot("selo_reforcado"));
        // dois anéis: quatro "vezes" (avisos 1..3 e a expulsão)
        at(5, () -> server(sp -> { var azul = com.lanterna.item.PowerRingItem.create(com.lanterna.corps.BuiltinCorps.BLUE.id(), com.lanterna.corps.BuiltinCorps.BLUE.color(), -1);
            com.lanterna.item.PowerRingItem.setOwner(azul, sp); com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> r.segundoSlot().setStackInSlot(0, azul)); }));
        for (int v = 1; v <= 4; v++) {
            int vv = v;
            at(130, () -> server(sp -> { laser.accept(sp);
                glog("dois aneis, vez " + vv + ": avisos=" + sp.getPersistentData().getInt("lanterna_selo_avisos") + " banido=" + com.lanterna.fonte.Selo.banido(sp)
                        + " dim=" + sp.level().dimension().location() + " selo=" + Math.round(com.lanterna.fonte.Selo.forca(sp.server, "vermelho"))); }));
        }
        // a calma da instabilidade: no limite, mas atacado agora: não pode abrir a prova
        at(20, () -> server(sp -> { com.lanterna.necron.SagaNecron.tag(sp).putBoolean("dividido", true);
            com.lanterna.emocao.Instabilidade.provocar(sp);
            sp.getPersistentData().getCompound("lanterna_emocao").putLong("atacado", sp.serverLevel().getGameTime()); }));
        at(80, () -> glog("instabilidade logo depois de um ataque: prova aberta=" + (mc.screen instanceof com.lanterna.client.juramento.JuramentoScreen)));
        at(5, () -> server(sp -> sp.getPersistentData().getCompound("lanterna_emocao").putLong("atacado", sp.serverLevel().getGameTime() - 20 * 60 * 11)));
        at(60, () -> { glog("depois de 11 min sem ataque: prova aberta=" + (mc.screen instanceof com.lanterna.client.juramento.JuramentoScreen)); mc.setScreen(null); });
        at(10, () -> server(sp -> { com.lanterna.necron.SagaNecron.tag(sp).putBoolean("dividido", false); sp.getPersistentData().remove("lanterna_emocao");
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> r.segundoSlot().setStackInSlot(0, net.minecraft.world.item.ItemStack.EMPTY));
            sp.getPersistentData().remove("lanterna_selo_banido"); sp.getAbilities().invulnerable = false; sp.onUpdateAbilities();
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.teleportTo(sp.server.overworld(), 0.5, 200, 0.5, 0, 0); }));
        at(20, () -> { mc.options.hideGui = false; glog("FIM selo"); mc.stop(); });
    }

    /** 1.6.3: as ações das entidades: parada, rugindo e dando o bote; e a reação de quem chega perto. */
    private static void sceneAcoes() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> { cmd("time set 6000"); server(sp -> { sp.teleportTo(sp.serverLevel(), 0.5, 203, 11.5, 180, 8); sp.getAbilities().flying = true; sp.onUpdateAbilities(); }); });
        at(20, () -> { mc.options.hideGui = true; com.lanterna.client.entidades.EntidadesBateria.vitrinePele = true; });
        for (var t : com.lanterna.baterias.Tropa.values()) {
            at(10, () -> { com.lanterna.client.entidades.EntidadesBateria.vitrine = t; com.lanterna.client.entidades.EntidadesBateria.vitrineGiro = 140;
                com.lanterna.client.entidades.EntidadesBateria.vitrinePos = new net.minecraft.world.phys.Vec3(0.5, 201.5, 0.5);
                server(sp -> sp.teleportTo(sp.serverLevel(), 0.5, 201.2, 6.5, 180, 8)); });
            at(20, () -> shot("acao_parada_" + t.nome));
            at(1, () -> com.lanterna.client.entidades.EntidadesBateria.vitrineAnim.agir(com.lanterna.client.entidades.Animador.RUGIR, mc.level.getGameTime()));
            at(22, () -> shot("acao_rugido_" + t.nome));
            at(45, () -> com.lanterna.client.entidades.EntidadesBateria.vitrineAnim.agir(com.lanterna.client.entidades.Animador.ATACAR, mc.level.getGameTime()));
            at(9, () -> shot("acao_bote_" + t.nome));
            at(20, () -> {});
        }
        at(5, () -> { com.lanterna.client.entidades.EntidadesBateria.vitrine = null; com.lanterna.client.entidades.EntidadesBateria.vitrinePele = false; });
        // /lantern entity: chega perto e ela vira, ruge; mais perto, dá o bote
        at(10, () -> server(sp -> { sp.teleportTo(sp.serverLevel(), 0.5, 201.2, 30.5, 180, 5);
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4), "lantern entity predator 1"); }));
        at(30, () -> shot("acao_longe"));
        at(5, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 6.5, 201.2, 25.5, 135, 5)));
        at(20, () -> shot("acao_reage"));
        at(70, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 0.5, 201.6, 25.3, 180, 12)));
        at(8, () -> shot("acao_bote_perto"));
        // a errante: quanto anda por segundo
        at(5, () -> { var t = com.lanterna.baterias.Tropa.VERDE; var a = com.lanterna.arauto.PoderesArauto.ondeVaga(t, 100000); var b = com.lanterna.arauto.PoderesArauto.ondeVaga(t, 100020);
            glog("errante anda " + (int) a.distanceTo(b) + " blocos/s"); });
        at(5, () -> { cmd("lantern entity clear"); mc.options.hideGui = false; glog("FIM acoes"); mc.stop(); });
    }

    /** 1.6.2: as sete entidades em carne (Pele3D): de lado (3/4), de dia, e o rosto de perto. */
    private static void sceneCarne() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> { cmd("time set 6000"); server(sp -> { sp.teleportTo(sp.serverLevel(), 0.5, 203, 11.5, 180, 8); sp.getAbilities().flying = true; sp.onUpdateAbilities(); }); });
        at(20, () -> { mc.options.hideGui = true; com.lanterna.client.entidades.EntidadesBateria.vitrinePele = true; });
        for (var t : com.lanterna.baterias.Tropa.values()) {
            at(10, () -> { com.lanterna.client.entidades.EntidadesBateria.vitrine = t; com.lanterna.client.entidades.EntidadesBateria.vitrineGiro = 140;
                com.lanterna.client.entidades.EntidadesBateria.vitrinePos = new net.minecraft.world.phys.Vec3(0.5, 201.5, 0.5);
                server(sp -> sp.teleportTo(sp.serverLevel(), 0.5, 201.2, 6.0, 180, 8)); });
            at(25, () -> shot("pele_" + t.nome));
            // o rosto: de frente (a frente é -z no desenho, girado 140 graus)
            at(2, () -> { com.lanterna.client.entidades.EntidadesBateria.vitrineGiro = 220;
                server(sp -> sp.teleportTo(sp.serverLevel(), 0.5, 202.2, 4.8, 180, 14)); });
            at(20, () -> shot("pele_rosto_" + t.nome));
        }
        at(5, () -> { com.lanterna.client.entidades.EntidadesBateria.vitrine = null; com.lanterna.client.entidades.EntidadesBateria.vitrinePele = false; mc.options.hideGui = false; });
        at(10, () -> { glog("FIM pele"); mc.stop(); });
    }

    /** 0.60.6: as sete criaturas de luz (vitrine), de lado (3/4). */
    private static void sceneCriaturas() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> { cmd("time set 18000"); server(sp -> { sp.teleportTo(sp.serverLevel(), 0.5, 203, 11.5, 180, 8); sp.getAbilities().flying = true; sp.onUpdateAbilities(); }); });
        at(20, () -> mc.options.hideGui = true);
        for (var t : com.lanterna.baterias.Tropa.values()) {
            at(10, () -> { com.lanterna.client.entidades.EntidadesBateria.vitrine = t; com.lanterna.client.entidades.EntidadesBateria.vitrineGiro = 140;
                com.lanterna.client.entidades.EntidadesBateria.vitrinePos = new net.minecraft.world.phys.Vec3(0.5, 199.5, 0.5); });
            at(25, () -> shot("criatura_" + t.nome));
        }
        at(5, () -> { com.lanterna.client.entidades.EntidadesBateria.vitrine = null; mc.options.hideGui = false; cmd("time set 6000"); });
        at(10, () -> { glog("FIM criaturas"); mc.stop(); });
    }

    /** 1.0.3: a saga do Necron compartilhada em multiplayer (heróis juntos, corrompidos juntos, Anel da Vida atrasado). */
    private static void sceneSagaGrupo() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        java.util.List<net.minecraftforge.common.util.FakePlayer> amigos = new java.util.ArrayList<>();
        java.util.function.Function<net.minecraft.server.level.ServerPlayer, String> ms = q -> {
            var d = com.lanterna.mission.MissionManager.data(q);
            return q.getGameProfile().getName() + "[" + com.lanterna.necron.SagaGrupo.lado(q) + "] ativas=" + d.active().keySet().stream().filter(k -> k.startsWith("necron_")).sorted().toList()
                    + " feitas=" + d.completed().stream().filter(k -> k.startsWith("necron_")).sorted().toList();
        };
        java.util.function.Consumer<String> estado = o -> server(sp -> {
            for (var q : com.lanterna.necron.SagaGrupo.jogadores(sp.server)) com.lanterna.mission.MissionManager.tick(q);
            glog(o); for (var q : com.lanterna.necron.SagaGrupo.jogadores(sp.server)) glog("   " + ms.apply(q)); });
        at(20, () -> server(sp -> {
            var l = sp.serverLevel();
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring white");
            com.lanterna.necron.SagaGrupo.zerar(sp.server);
            for (String n : new String[]{"Amigo", "Atrasado", "Novato"}) {
                var a = net.minecraftforge.common.util.FakePlayerFactory.get(l, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(n.getBytes()), n));
                a.moveTo(sp.getX() + 3, sp.getY(), sp.getZ(), 0, 0);
                com.lanterna.necron.SagaGrupo.TESTE.add(a);
                amigos.add(a);
            }
            // o "Atrasado" ainda está com o Anel da Vida (sem dominar)
            sp.server.getCommands().performPrefixedCommand(amigos.get(1).createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring white");
            for (int k = 0; k < 2; k++) sp.server.getCommands().performPrefixedCommand(amigos.get(k).createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring white");
            com.lanterna.capability.ModCapabilities.get(amigos.get(0)).ifPresent(r -> r.refresh(com.lanterna.corps.BuiltinCorps.WHITE.id(), com.lanterna.corps.BuiltinCorps.WHITE.color(), 100, 100));
            com.lanterna.capability.ModCapabilities.get(amigos.get(1)).ifPresent(r -> r.refresh(com.lanterna.corps.BuiltinCorps.WHITE.id(), com.lanterna.corps.BuiltinCorps.WHITE.color(), 100, 100));
            // o jogador começa a saga (a divisão do Anel da Vida, como na cena)
        }));
        at(20, () -> server(sp -> {
            com.lanterna.vida.Emocoes.dominarTeste(sp);
            glog("anel da vida=" + com.lanterna.vida.Emocoes.comAnelDaVida(sp) + " dividido=" + com.lanterna.necron.SagaNecron.dividido(sp)
                    + " comecou=" + com.lanterna.necron.SagaGrupo.comecou(sp.server)
                    + " cena=" + com.lanterna.necron.SagaNecron.comecar(sp, false)
                    + " Atrasado anel da vida=" + com.lanterna.vida.Emocoes.comAnelDaVida(amigos.get(1)));
        }));
        waitFor(() -> { var s = mc.getSingleplayerServer(); return s != null && com.lanterna.necron.SagaGrupo.comecou(s); }, 20 * 60);
        at(10, () -> server(sp -> glog("a saga começou no mundo; o Amigo está vendo a cena: " + com.lanterna.necron.SagaNecron.assistindo(amigos.get(0))
                + " o Atrasado também: " + com.lanterna.necron.SagaNecron.assistindo(amigos.get(1)))));
        at(10, () -> server(sp -> { com.lanterna.necron.SagaNecron.pularCenaTeste(sp); com.lanterna.mission.MissionManager.start(sp, "necron_a1");
            var a = amigos.get(0); com.lanterna.necron.SagaNecron.pularCenaTeste(a); com.lanterna.vida.Emocoes.dominarTeste(a); com.lanterna.necron.SagaNecron.tick(a);
            com.lanterna.necron.SagaNecron.pularCenaTeste(amigos.get(2));
            glog("Novato (saga antiga) vendo a cena: " + com.lanterna.necron.SagaNecron.assistindo(amigos.get(2))); }));
        at(40, () -> estado.accept("1. o jogador recebeu a primeira missão"));
        // o Amigo fala com o Sgt. Rui: conta para todos
        at(5, () -> server(sp -> com.lanterna.mission.MissionManager.onTalk(amigos.get(0), "seguranca", "earth")));
        at(45, () -> estado.accept("2. o Amigo falou com o Sgt. Rui"));
        // chave pessoal (usar dois anéis) não passa para os outros
        at(5, () -> server(sp -> { com.lanterna.fonte.FonteDados.chamado(sp, "necron:dois", 1); com.lanterna.fonte.FonteDados.chamado(sp, "necron:resgate_1", 1); }));
        at(45, () -> server(sp -> { for (var a : amigos) glog("3. " + a.getGameProfile().getName() + ": resgate_1=" + com.lanterna.fonte.FonteDados.chamado(a, "necron:resgate_1") + " dois(pessoal)=" + com.lanterna.fonte.FonteDados.chamado(a, "necron:dois")); }));
        // o Atrasado domina o Anel da Vida agora: sem cena, ganha o segundo anel
        at(5, () -> server(sp -> { var a = amigos.get(1); com.lanterna.necron.SagaNecron.pularCenaTeste(a); com.lanterna.vida.Emocoes.dominarTeste(a); com.lanterna.necron.SagaNecron.tick(a);
            glog("4. Atrasado dominou a Vida: dividido=" + com.lanterna.necron.SagaNecron.dividido(a) + " vendo cena=" + com.lanterna.necron.SagaNecron.assistindo(a)
                    + " dois anéis=" + com.lanterna.vida.Emocoes.doisAneis(a)); }));
        // o Amigo aceita a Morte: vai para o lado corrompido (as missões dele não passam para os heróis)
        at(5, () -> server(sp -> { var a = amigos.get(0); com.lanterna.necron.SagaNecron.tag(a); com.lanterna.necron.Tentacao.aceitarTeste(a); }));
        at(45, () -> estado.accept("5. o Amigo aceitou a Morte"));
        at(5, () -> server(sp -> { com.lanterna.necron.SagaGrupo.TESTE.clear(); }));
        at(10, () -> { glog("FIM sagagrupo"); mc.stop(); });
    }

    /** 1.0.2: as dúvidas do guia, esconder as missões e o autocompletar do mission_complete. */
    private static void sceneAjuda102() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> server(sp -> { var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            com.lanterna.mission.MissionManager.start(sp, "prova_green"); }));
        at(40, () -> shot("ajuda_missao_visivel"));
        at(5, () -> { if (com.lanterna.client.mission.MissionHud.escondidas()) com.lanterna.client.mission.MissionHud.alternarEscondidas();
            com.lanterna.client.mission.MissionHud.alternarEscondidas(); glog("escondidas=" + com.lanterna.client.mission.MissionHud.escondidas()); });
        at(20, () -> shot("ajuda_missao_escondida"));
        at(5, () -> { com.lanterna.client.mission.MissionHud.alternarEscondidas(); glog("escondidas depois=" + com.lanterna.client.mission.MissionHud.escondidas()); });
        // o autocompletar: só as ativas
        at(5, () -> server(sp -> {
            var d = sp.server.getCommands().getDispatcher();
            var parse = d.parse("lantern mission_complete ", sp.createCommandSourceStack().withPermission(4));
            d.getCompletionSuggestions(parse).thenAccept(sg -> glog("sugestões do mission_complete: " + sg.getList().stream().map(x -> x.getText()).toList()));
        }));
        for (int i = 0; i < 7; i++) { int ii = i;
            at(15, () -> { var s = com.lanterna.client.guia.GuiaScreen.em("duvidas"); mc.setScreen(s); for (int k = 0; k < ii; k++) s.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT, 0, 0); });
            at(20, () -> shot("ajuda_guia_" + ii)); }
        at(10, () -> { mc.setScreen(null); glog("FIM ajuda102"); mc.stop(); });
    }

    /** 1.8.3: as sete entidades com pele, cada uma no seu bioma da Dimensão das Entidades, e o capítulo novo do guia. */
    private static void sceneDimEntidades() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { cmd("gamemode creative"); mc.options.hideGui = true; server(sp -> {
            var d = com.lanterna.arauto.ArautoDados.get(sp.server);
            d.libertar("verde", sp.getUUID(), sp.getGameProfile().getName(), "confianca", 100, 100, sp.serverLevel().getGameTime());
            sp.getAbilities().invulnerable = true; sp.getAbilities().flying = true; sp.onUpdateAbilities();
            sp.teleportTo(sp.server.getLevel(com.lanterna.proibido.SetorProibido.ENTIDADES), 0.5, 200, 0.5, 0, 20);
        }); });
        at(80, () -> glog("dim: em " + mc.player.level().dimension().location()));
        for (com.lanterna.baterias.Tropa t : com.lanterna.baterias.Tropa.values()) {
            net.minecraft.world.phys.Vec3[] cam = new net.minecraft.world.phys.Vec3[2];
            at(10, () -> server(sp -> {
                var e = com.lanterna.proibido.EntidadesDimensao.centro(sp.server, t);
                var l = sp.serverLevel();
                double ang = t.ordinal() * 1.3;
                var de = e.add(Math.cos(ang) * 30, 0, Math.sin(ang) * 30);
                int chao = l.getChunkSource().getGenerator().getBaseHeight((int) de.x, (int) de.z, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, l, l.getChunkSource().randomState());
                de = new net.minecraft.world.phys.Vec3(de.x, Math.max(chao, e.y) + 9, de.z);
                cam[0] = de; cam[1] = e.add(0, 3, 0);
                var bioma = l.getBiome(net.minecraft.core.BlockPos.containing(e)).unwrapKey().map(k -> k.location().getPath()).orElse("?");
                glog("dim: " + t.nome + " em " + (int) e.x + "," + (int) e.y + "," + (int) e.z + " bioma=" + bioma);
                sp.teleportTo(l, de.x, de.y, de.z, 0, 0); sp.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            }));
            at(90, () -> { var d = cam[1].subtract(mc.player.getEyePosition()).normalize();
                look((float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.asin(d.y))); });
            at(5, () -> shot("dim_entidade_" + t.nome));
        }
        for (int i = 0; i < 6; i++) { int ii = i;
            at(15, () -> { var s = com.lanterna.client.guia.GuiaScreen.em("arautos"); mc.setScreen(s); for (int k = 0; k < ii; k++) s.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT, 0, 0); });
            at(20, () -> shot("dim_guia_" + ii)); }
        at(10, () -> { mc.setScreen(null); glog("FIM dimentidades"); mc.stop(); });
    }

    /** 1.9.4: o Sentir dentro da Dimensão: o feixe e a seta para a sua entidade. */
    private static void sceneSentirDim() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern arauto definir " + sp.getGameProfile().getName() + " amarelo confianca");
            com.lanterna.arauto.Arautos.tag(sp).remove("espera_sentir");
            sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            var l = sp.server.getLevel(com.lanterna.proibido.SetorProibido.ENTIDADES);
            sp.teleportTo(l, 0.5, 200, 0.5, 0, 0);
            sp.getAbilities().flying = true; sp.onUpdateAbilities();
        }));
        at(100, () -> server(sp -> { var l = sp.serverLevel(); sp.teleportTo(l, 0.5, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 0, 0) + 30, 0.5, 0, 0);
            com.lanterna.arauto.PoderesArauto.pedir(sp, 4); }));
        at(60, () -> look(mc.player.getYRot() + 140, 0));
        at(20, () -> shot("sentir_dim_1"));
        at(5, () -> server(sp -> { var e = com.lanterna.proibido.EntidadesDimensao.maisPerto(sp.server, com.lanterna.baterias.Tropa.AMARELO, sp.position(), 1000);
            glog("sentir: amarelo mais perto=" + e + " jogador=" + sp.position()); if (e != null) { var d = e.subtract(sp.position()); sp.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z))); sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), (float) Math.toDegrees(Math.atan2(-d.x, d.z)), 5); } }));
        at(30, () -> shot("sentir_dim_2"));
        at(10, () -> { glog("FIM sentir"); mc.stop(); });
    }

    /** 1.9.3: quantas entidades passeiam pela Dimensão (50% por bioma) e uma delas de perto. */
    private static void sceneDimChance() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        net.minecraft.world.phys.Vec3[] alvo = new net.minecraft.world.phys.Vec3[1];
        at(40, () -> server(sp -> {
            sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            var l = sp.server.getLevel(com.lanterna.proibido.SetorProibido.ENTIDADES);
            long t0 = System.nanoTime();
            var todas = com.lanterna.proibido.EntidadesDimensao.perto(l, net.minecraft.world.phys.Vec3.ZERO, 2000);
            glog("chance: " + todas.size() + " entidades num raio de 2000 blocos (" + (System.nanoTime() - t0) / 1000000 + " ms para achar)");
            java.util.Map<String, Integer> por = new java.util.TreeMap<>();
            for (var i : todas) por.merge(i.t().nome, 1, Integer::sum);
            glog("chance: por Tropa " + por);
            var extra = todas.stream().filter(i -> i.c().length() > 600).findFirst().orElse(todas.get(0));
            alvo[0] = extra.c();
            glog("chance: indo ver " + extra.t().nome + " em " + (int) extra.c().x + "," + (int) extra.c().z);
            sp.teleportTo(l, extra.c().x + 40, 200, extra.c().z + 40, 0, 0);
            sp.getAbilities().flying = true; sp.onUpdateAbilities();
        }));
        at(200, () -> server(sp -> { var l = sp.serverLevel();
            net.minecraft.world.phys.Vec3 e = alvo[0];
            for (var t : com.lanterna.baterias.Tropa.values()) { var v = com.lanterna.proibido.EntidadesDimensao.maisPerto(sp.server, t, sp.position(), 200); if (v != null) e = v; }
            alvo[0] = e;
            int h = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) e.x + 30, (int) e.z + 20);
            sp.teleportTo(l, e.x + 30, Math.max(h, e.y) + 10, e.z + 20, 0, 0); }));
        at(80, () -> { var d = alvo[0].add(0, 3, 0).subtract(mc.player.getEyePosition()).normalize();
            look((float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.asin(d.y))); });
        at(10, () -> { glog("chance: fps=" + mc.getFps()); shot("dim_chance"); });
        at(10, () -> { glog("FIM chance"); mc.stop(); });
    }

    /** Desempenho na Dimensão das Entidades: FPS, tempo do tique do servidor e onde as duas linhas gastam tempo. */
    private static void scenePerfDim() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        java.util.Map<String, Integer> cli = new java.util.HashMap<>(), srv = new java.util.HashMap<>();
        Thread[] render = {Thread.currentThread()};
        at(40, () -> server(sp -> {
            sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            var l = sp.server.getLevel(com.lanterna.proibido.SetorProibido.ENTIDADES);
            var e = com.lanterna.proibido.EntidadesDimensao.centro(sp.server, com.lanterna.baterias.Tropa.AMARELO);
            sp.teleportTo(l, e.x + 30, e.y + 15, e.z + 20, 0, 0);
            sp.getAbilities().flying = true; sp.onUpdateAbilities();
        }));
        at(300, () -> glog("perf: fps=" + mc.getFps() + " mspt=" + String.format("%.1f", mc.getSingleplayerServer().getAverageTickTime())));
        at(1, () -> { Thread rt = Thread.currentThread(); new Thread(() -> {
            for (int k = 0; k < 400; k++) {
                try { Thread.sleep(13); } catch (InterruptedException ignored) {}
                var pilha = rt.getStackTrace();
                StringBuilder sb = new StringBuilder();
                int n = 0;
                for (var f : pilha) {
                    String c = f.getClassName();
                    if (true) { sb.append(c.substring(c.lastIndexOf('.') + 1)).append('.').append(f.getMethodName()).append(':').append(f.getLineNumber()).append(" < "); n++; }
                    if (n >= 16) break;
                }
                synchronized (cli) { cli.merge(sb.toString(), 1, Integer::sum); }
            } }).start(); });
        at(110, () -> {});
        at(20, () -> {
            glog("perf: fps=" + mc.getFps() + " mspt=" + String.format("%.1f", mc.getSingleplayerServer().getAverageTickTime()));
            for (var par : new Object[][]{{"cliente", cli}, {"servidor", srv}}) {
                @SuppressWarnings("unchecked") var mapa = (java.util.Map<String, Integer>) par[1];
                mapa.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(12).forEach(en -> glog("perf " + par[0] + ": " + en.getValue() + "x " + en.getKey()));
            }
            shot("perf_dim");
        });
        at(10, () -> { glog("FIM perf"); mc.stop(); });
    }

    /** 1.9.2: os três poderes da Forma Verdadeira do Açougueiro e o laser saindo da boca. */
    private static void scenePoderes(String E) {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern arauto definir " + sp.getGameProfile().getName() + " " + E + " pleno");
            var tg = com.lanterna.arauto.Arautos.tag(sp); for (String k : new String[]{"espera_verdadeira", "v_espera1", "v_espera2", "v_espera3"}) tg.remove(k);
            sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(40)).forEach(m -> m.discard());
            sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            com.lanterna.arauto.EscolhaArauto.escolher(sp, E, 1f);
            var l = sp.serverLevel(); int x = (int) sp.getX() + 300, z = (int) sp.getZ();
            l.getChunk(x >> 4, z >> 4);
            sp.teleportTo(l, x + 0.5, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) + 1, z + 0.5, -90, 0);
        }));
        at(40, () -> server(sp -> { var l = sp.serverLevel(); sp.teleportTo(l, sp.getX(), l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) sp.getX(), (int) sp.getZ()) + 1, sp.getZ(), -90, 0); }));
        at(20, () -> server(sp -> { var l = sp.serverLevel();
            for (int i = 0; i < 6; i++) { var z = (i % 2 == 0 ? net.minecraft.world.entity.EntityType.ZOMBIE : net.minecraft.world.entity.EntityType.SKELETON).create(l);
                z.moveTo(sp.getX() + 7 + i % 3 * 2, sp.getY(), sp.getZ() - 3 + i * 1.3, 90, 0); l.addFreshEntity(z); }
            com.lanterna.arauto.FormaVerdadeira.pedir(sp); glog("poderes: forma=" + com.lanterna.arauto.FormaVerdadeira.ativa(sp)); }));
        String[] nomes = {"", "1", "2", "3"};
        for (int n = 1; n <= 3; n++) { int nn = n;
            at(50, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); look(-90 + 25, 22);
                server(sp -> { sp.setYRot(-90); sp.setXRot(5); com.lanterna.arauto.FormaVerdadeira.poder(sp, E, nn);
                    glog("poderes: " + nomes[nn] + " espera=" + com.lanterna.arauto.Arautos.tag(sp).getLong("v_espera" + nn)); }); });
            at(nn == 3 ? 20 : 5, () -> { glog("poderes: efeitos na tela=" + com.lanterna.client.entidades.EfeitosEnergia.ativos()); shot(E + "_poder_" + nn + "_" + nomes[nn]); });
        }
        at(20, () -> server(sp -> { sp.teleportTo(sp.getX() - 12, sp.getY(), sp.getZ()); }));
        at(20, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); look(-90 + 35, 3); construct("laser", true); });
        at(12, () -> shot(E + "_poder_4_laser"));
        at(2, () -> { construct("laser", false); glog("FIM poderes"); mc.stop(); });
    }

    /** 1.9.8: o corpo da forma: hitbox do tamanho da criatura, flechas acertando nela e o voo/hiperpropulsão saindo dela. */
    private static void sceneFusao() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern arauto definir " + sp.getGameProfile().getName() + " indigo confianca");
        }));
        at(100, () -> server(sp -> glog("fusao: indigo vida max=" + sp.getMaxHealth() + " vida=" + sp.getHealth() + " efeito=" + sp.hasEffect(net.minecraft.world.effect.MobEffects.HEALTH_BOOST))));
        at(200, () -> server(sp -> glog("fusao: indigo 5s depois vida=" + sp.getHealth() + " max=" + sp.getMaxHealth())));
        at(5, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern arauto definir " + sp.getGameProfile().getName() + " amarelo pleno");
            var t = com.lanterna.arauto.Arautos.tag(sp);
            t.remove("espera_verdadeira"); t.remove("fusao"); t.putInt("fusao_vezes", com.lanterna.arauto.Fusao.VEZES - 1);
            if (com.lanterna.arauto.FormaVerdadeira.ativa(sp) != null) com.lanterna.arauto.FormaVerdadeira.terminar(sp);
            t.remove("espera_verdadeira");
            com.lanterna.arauto.FormaVerdadeira.pedir(sp);
            glog("fusao: quebra etapa=" + t.getInt("fusao"));
        }));
        at(300, () -> server(sp -> {
            com.lanterna.arauto.Fusao.fundir(sp, "amarelo");
            glog("fusao: fundido=" + com.lanterna.arauto.Fusao.fundido(sp, "amarelo"));
        }));
        at(1400, () -> server(sp -> glog("fusao: 70s depois forma=" + com.lanterna.arauto.FormaVerdadeira.ativa(sp))));
        at(5, () -> server(sp -> {
            com.lanterna.arauto.FormaVerdadeira.terminar(sp);
            com.lanterna.arauto.Fusao.soltarBebe(sp, sp, "amarelo");
            var d = com.lanterna.arauto.ArautoDados.get(sp.server);
            glog("fusao: bebe=" + d.bebe("amarelo") + " arauto=" + d.arauto("amarelo"));
        }));
        at(420, () -> server(sp -> {
            var d = com.lanterna.arauto.ArautoDados.get(sp.server);
            var v = com.lanterna.arauto.PoderesArauto.ondeVaga(d, com.lanterna.baterias.Tropa.AMARELO, sp.server.overworld().getGameTime() + 20);
            var esp = sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE);
            sp.teleportTo(esp, v.x + 6, v.y, v.z + 6, 0, 0);
            sp.getAbilities().flying = true; sp.onUpdateAbilities();
        }));
        at(60, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); server(sp -> {
            var d = com.lanterna.arauto.ArautoDados.get(sp.server);
            var v = com.lanterna.arauto.PoderesArauto.ondeVaga(d, com.lanterna.baterias.Tropa.AMARELO, sp.server.overworld().getGameTime());
            sp.teleportTo(v.x + 5, v.y + 1, v.z + 5); sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, v);
        }); });
        at(20, () -> shot("fusao_bebe"));
        for (int i = 0; i < 6; i++) at(20, () -> server(sp -> {
            var d = com.lanterna.arauto.ArautoDados.get(sp.server);
            var v = com.lanterna.arauto.PoderesArauto.ondeVaga(d, com.lanterna.baterias.Tropa.AMARELO, sp.server.overworld().getGameTime());
            sp.teleportTo(v.x + 5, v.y + 1, v.z + 5);
        }));
        at(20, () -> server(sp -> {
            var d = com.lanterna.arauto.ArautoDados.get(sp.server);
            glog("fusao: adotou=" + sp.getUUID().equals(d.arauto("amarelo")) + " bebe=" + d.bebe("amarelo") + " pct=" + d.forca("amarelo") + " recarga=" + d.recarga("amarelo"));
            glog("AUTOTEST G fusao fim");
        }));
        at(10, () -> mc.stop());
    }

    private static void sceneAuraArauto() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "lantern full");
            sp.server.getCommands().performPrefixedCommand(src, "lantern arauto definir " + sp.getGameProfile().getName() + " amarelo pleno");
            sp.server.getCommands().performPrefixedCommand(src, "time set 18000");
            if (com.lanterna.arauto.FormaVerdadeira.ativa(sp) != null) com.lanterna.arauto.FormaVerdadeira.terminar(sp);
            com.lanterna.arauto.Arautos.tag(sp).putBoolean("ativo", false);
            sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(40)).forEach(m -> m.discard());
            var l = sp.serverLevel(); int x = (int) sp.getX() + 300, z = (int) sp.getZ();
            l.getChunk(x >> 4, z >> 4);
            sp.teleportTo(l, x + 0.5, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) + 1, z + 0.5, -90, 0);
        }));
        at(40, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); mc.options.fov().set(40); look(-90, 5); });
        at(20, () -> shot("aura_0_desligado"));
        at(5, () -> server(sp -> { com.lanterna.arauto.PoderesArauto.pedir(sp, 6); glog("aura: ativo=" + com.lanterna.arauto.Arautos.tag(sp).getBoolean("ativo")); }));
        at(30, () -> { glog("aura: cliente cor=" + com.lanterna.client.aura.AuraArautoLayer.cor(mc.player.getId())); shot("aura_1_ligado"); });
        at(13, () -> shot("aura_2_ligado"));
        at(5, () -> { mc.options.fov().set(18); });
        at(20, () -> shot("aura_3_olhos"));
        at(5, () -> { mc.options.fov().set(40); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); look(-90 + 150, 8); });
        at(25, () -> shot("aura_4_costas"));
        at(5, () -> server(sp -> { com.lanterna.arauto.PoderesArauto.pedir(sp, 6); com.lanterna.arauto.PoderesArauto.pedir(sp, 1);
            glog("aura: desligou ativo=" + com.lanterna.arauto.Arautos.tag(sp).getBoolean("ativo")); }));
        at(20, () -> { glog("aura: cliente cor depois=" + com.lanterna.client.aura.AuraArautoLayer.cor(mc.player.getId())); glog("AUTOTEST G aura fim"); });
        at(10, () -> mc.stop());
    }

    private static void sceneHitbox() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "lantern full");
            sp.server.getCommands().performPrefixedCommand(src, "lantern arauto definir " + sp.getGameProfile().getName() + " azul pleno");
            var tg = com.lanterna.arauto.Arautos.tag(sp); for (String k : new String[]{"espera_verdadeira", "v_espera1", "v_espera2", "v_espera3"}) tg.remove(k);
            sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(40)).forEach(m -> m.discard());
            sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            com.lanterna.arauto.EscolhaArauto.escolher(sp, "azul", 1f);
            var l = sp.serverLevel(); int x = (int) sp.getX() + 500, z = (int) sp.getZ();
            l.getChunk(x >> 4, z >> 4);
            sp.teleportTo(l, x + 0.5, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) + 1, z + 0.5, -90, 0);
        }));
        at(40, () -> server(sp -> { var l = sp.serverLevel(); sp.teleportTo(l, sp.getX(), l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) sp.getX(), (int) sp.getZ()) + 1, sp.getZ(), -90, 0);
            glog("hitbox: antes servidor " + sp.getBbWidth() + "x" + sp.getBbHeight());
            com.lanterna.arauto.FormaVerdadeira.pedir(sp); }));
        at(80, () -> {
            server(sp -> glog("hitbox: forma=" + com.lanterna.arauto.FormaVerdadeira.ativa(sp) + " servidor " + sp.getBbWidth() + "x" + sp.getBbHeight() + " olhos " + sp.getEyeHeight()
                + " alcance " + sp.getAttributeValue(net.minecraftforge.common.ForgeMod.ENTITY_REACH.get())));
            glog("hitbox: cliente " + mc.player.getBbWidth() + "x" + mc.player.getBbHeight() + " olhos " + mc.player.getEyeHeight() + " escala " + com.lanterna.client.entidades.FormaArautoCliente.escalaVisual(mc.player.getId()));
            mc.getEntityRenderDispatcher().setRenderHitBoxes(true);
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); look(-90 + 30, 15);
        });
        at(30, () -> shot("hitbox_1_caixa"));
        at(5, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); look(-90 - 40, 10); });
        at(30, () -> shot("hitbox_2_caixa_lado"));
        int[] acertos = new int[2];
        at(5, () -> server(sp -> { var l = sp.serverLevel();
            // flechas disparadas de 12 blocos direto no peito da criatura (bem acima de onde fica o jogador escondido)
            for (int i = 0; i < 4; i++) { var a = new net.minecraft.world.entity.projectile.Arrow(l, sp.getX() + 12, sp.getY() + sp.getBbHeight() * 0.5 + (i - 1.5) * 0.8, sp.getZ() + (i - 1.5));
                a.shoot(-1, 0, -(i - 1.5) / 12.0, 2.5f, 0); l.addFreshEntity(a); acertos[1]++; } }));
        at(40, () -> server(sp -> { var l = sp.serverLevel();
            long noAr = l.getEntitiesOfClass(net.minecraft.world.entity.projectile.Arrow.class, sp.getBoundingBox().inflate(30)).stream().filter(a -> !a.onGround() && a.getDeltaMovement().length() > 0.5).count();
            glog("hitbox: flechas no peito disparadas=" + acertos[1] + " cravadas=" + sp.getArrowCount() + " passando ainda=" + noAr);
            sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.projectile.Arrow.class, sp.getBoundingBox().inflate(60)).forEach(a -> a.discard()); }));
        at(5, () -> shot("hitbox_3_flechas"));
        // o voo no espaço, transformado
        at(10, () -> server(sp -> {
            sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            sp.teleportTo(sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE), 600000, 100, 600000, 0, 0);
        }));
        at(40, () -> server(sp -> { com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); if (!r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); });
            glog("hitbox: no espaço servidor " + sp.getBbWidth() + "x" + sp.getBbHeight() + " forma=" + com.lanterna.arauto.FormaVerdadeira.ativa(sp)); }));
        at(20, () -> { glog("hitbox: no espaço cliente " + mc.player.getBbWidth() + "x" + mc.player.getBbHeight());
            mc.getEntityRenderDispatcher().setRenderHitBoxes(false);
            mc.player.setYRot(0); mc.player.setXRot(0); mc.options.keyUp.setDown(true); mc.options.keySprint.setDown(true);
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); });
        at(60, () -> mc.options.keySprint.setDown(false));
        at(3, () -> mc.options.keySprint.setDown(true));
        at(3, () -> mc.options.keySprint.setDown(false));
        at(3, () -> mc.options.keySprint.setDown(true));
        at(80, () -> { glog("hitbox: hiperpropulsao=" + com.lanterna.client.flight.ClientFlight.hyperOn() + " vel=" + Math.round(mc.player.getDeltaMovement().length() * 20)); shot("hitbox_4_hiperpropulsao"); });
        at(5, () -> { mc.options.keyUp.setDown(false); mc.options.keySprint.setDown(false);
            glog("piloto: " + com.lanterna.client.flight.Autopilot.start(com.lanterna.client.flight.Destinations.byId("oa")).getString()); });
        waitFor(() -> com.lanterna.client.flight.HiperespacoCliente.ativo, 20 * 40);
        at(40, () -> { glog("hitbox: no tunel"); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); });
        at(20, () -> shot("hitbox_5_tunel_tras"));
        at(5, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        at(20, () -> shot("hitbox_6_tunel_frente"));
        at(5, () -> { mc.options.keyUp.setDown(false); mc.options.keySprint.setDown(false); glog("FIM hitbox"); mc.stop(); });
    }

    /** 1.9.9: a Forma Cósmica no espaço, do tamanho de planetas, ao lado de Mogo. */
    private static void sceneCosmico() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "lantern full");
            sp.server.getCommands().performPrefixedCommand(src, "lantern arauto definir " + sp.getGameProfile().getName() + " amarelo pleno");
            var tg = com.lanterna.arauto.Arautos.tag(sp); for (String k : new String[]{"espera_verdadeira", "v_espera1", "v_espera2", "v_espera3", "cosmico"}) tg.remove(k);
            sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            com.lanterna.arauto.EscolhaArauto.escolher(sp, "amarelo", 1f);
            var b = com.lanterna.space.SpaceBodies.byId("oa");
            sp.teleportTo(sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE), b.center().x + 1400, b.center().y, b.center().z - 700, 90, 0);
        }));
        at(40, () -> server(sp -> { com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); if (!r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); });
            com.lanterna.arauto.FormaVerdadeira.pedir(sp); }));
        at(60, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); look(90 + 18, 0); });
        at(60, () -> { glog("cosmico: normal " + mc.player.getBbWidth() + "x" + mc.player.getBbHeight() + " escala " + com.lanterna.client.entidades.FormaArautoCliente.escalaVisual(mc.player.getId())); shot("cosmico_1_normal"); });
        at(5, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.arauto.EscolhaArauto.Pedido("!cosmico", 0)));
        at(200, () -> { glog("cosmico: ligado " + mc.player.getBbWidth() + "x" + mc.player.getBbHeight() + " escala " + com.lanterna.client.entidades.FormaArautoCliente.escalaVisual(mc.player.getId())
                + " fps " + mc.getFps()); shot("cosmico_2_ligado"); });
        at(5, () -> look(90 - 30, -10));
        at(40, () -> shot("cosmico_3_outro_angulo"));
        at(5, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        at(40, () -> { glog("cosmico: fps " + mc.getFps()); shot("cosmico_4_frente"); });
        at(5, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); look(90 + 18, 0); mc.player.setYRot(90 + 18); mc.options.keyUp.setDown(true); mc.options.keySprint.setDown(true); });
        at(100, () -> shot("cosmico_5_voando"));
        at(5, () -> { mc.options.keyUp.setDown(false); mc.options.keySprint.setDown(false);
            server(sp -> sp.teleportTo(sp.server.overworld(), sp.server.overworld().getSharedSpawnPos().getX(), 200, sp.server.overworld().getSharedSpawnPos().getZ(), 0, 0)); });
        at(80, () -> { glog("cosmico: fora do espaco " + mc.player.getBbWidth() + "x" + mc.player.getBbHeight() + " escala " + com.lanterna.client.entidades.FormaArautoCliente.escalaVisual(mc.player.getId())); shot("cosmico_6_fora"); });
        at(5, () -> { glog("FIM cosmico"); mc.stop(); });
    }

    /** 1.9.1: a Possessão (Forma Verdadeira do Parallax, Alt+V) num mob: a câmera nos olhos dele e o controle. */
    private static void scenePossessao() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern arauto definir " + sp.getGameProfile().getName() + " amarelo pleno");
            var tg = com.lanterna.arauto.Arautos.tag(sp); for (String k : new String[]{"espera_verdadeira", "v_espera1", "v_espera2", "v_espera3"}) tg.remove(k);
            sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(40)).forEach(m -> m.discard());
            sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            var l = sp.serverLevel();
            sp.teleportTo(l, sp.getX(), l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) sp.getX(), (int) sp.getZ()) + 1, sp.getZ(), -90, 0);
        }));
        at(40, () -> server(sp -> { var l = sp.serverLevel();
            var z = net.minecraft.world.entity.EntityType.IRON_GOLEM.create(l);
            z.moveTo(sp.getX() + 6, sp.getY(), sp.getZ(), 90, 0); l.addFreshEntity(z);
            var v = net.minecraft.world.entity.EntityType.VILLAGER.create(l);
            v.moveTo(sp.getX() + 11, sp.getY(), sp.getZ() + 2, 90, 0); v.setNoAi(true); l.addFreshEntity(v);
            com.lanterna.arauto.FormaVerdadeira.pedir(sp); }));
        at(40, () -> { look(-90, 10); });
        at(5, () -> server(sp -> { sp.setYRot(-90); sp.setXRot(10); com.lanterna.arauto.FormaVerdadeira.poder(sp, "amarelo", 3); }));
        at(6, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); shot("possessao_1_tentaculos"); });
        at(40, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); shot("possessao_2_olhos"); });
        at(5, () -> { com.mojang.blaze3d.platform.InputConstants.Key k = mc.options.keyUp.getKey(); net.minecraft.client.KeyMapping.set(k, true); });
        at(40, () -> { net.minecraft.client.KeyMapping.set(mc.options.keyUp.getKey(), false); shot("possessao_3_andou");
            server(sp -> glog("possessao: possuindo=" + com.lanterna.arauto.Possessao.possuindo(sp) + " invisivel=" + sp.isInvisible() + " forma=" + com.lanterna.arauto.FormaVerdadeira.ativa(sp))); });
        at(10, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); });
        at(10, () -> shot("possessao_4_fora"));
        at(10, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            });
        at(10, () -> { glog("FIM possessao"); mc.stop(); });
    }

    /** 1.9.0: as Provas do Parallax (Altar, Poço, Sombra) e a Forma Verdadeira (Alt+T). */
    private static void sceneProvas(com.lanterna.baterias.Tropa T) {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        java.util.function.BiConsumer<net.minecraft.world.phys.Vec3, net.minecraft.world.phys.Vec3> mirar = (de, para) -> server(sp -> {
            sp.teleportTo(sp.serverLevel(), de.x, de.y, de.z, 0, 0); sp.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO); });
        net.minecraft.world.phys.Vec3[] alvo = new net.minecraft.world.phys.Vec3[1];
        Runnable olhar = () -> { var d = alvo[0].subtract(mc.player.getEyePosition()).normalize();
            look((float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.asin(d.y))); };
        at(40, () -> server(sp -> {
            var d = com.lanterna.arauto.ArautoDados.get(sp.server);
            d.libertar(T.nome, sp.getUUID(), sp.getGameProfile().getName(), "confianca", 75, 75, sp.serverLevel().getGameTime());
            var tg = com.lanterna.arauto.Arautos.tag(sp); for (String k : new String[]{"espera_verdadeira", "v_espera1", "v_espera2", "v_espera3"}) tg.remove(k);
            sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            sp.getAbilities().invulnerable = true; sp.getAbilities().mayfly = true; sp.getAbilities().flying = true; sp.onUpdateAbilities();
            sp.teleportTo(sp.server.getLevel(com.lanterna.proibido.SetorProibido.ENTIDADES), 0.5, 200, 0.5, 0, 20);
        }));
        // 1) perto do Parallax: ele chama e passa as provas
        at(60, () -> server(sp -> { var e = com.lanterna.proibido.EntidadesDimensao.centro(sp.server, T);
            alvo[0] = e.add(0, 4, 0); var l0 = sp.serverLevel(); int h0 = l0.getChunkSource().getGenerator().getBaseHeight((int) e.x + 22, (int) e.z + 14, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, l0, l0.getChunkSource().randomState());
            sp.teleportTo(l0, e.x + 22, Math.max(h0, e.y) + 8, e.z + 14, 0, 0); glog("provas: perto do Parallax em " + (int) e.x + "," + (int) e.z); }));
        at(80, olhar);
        at(200, () -> { olhar.run(); shot(T.nome + "_provas_1_chamado"); });
        at(10, () -> server(sp -> glog("provas: missao ativa=" + com.lanterna.mission.MissionManager.data(sp).isActive("arauto_" + T.nome + "_6"))));
        // 2) o Altar do Pavor
        for (int n = 1; n <= 2; n++) { int nn = n;
            at(20, () -> server(sp -> { var c = com.lanterna.proibido.Provas.lugar(sp.serverLevel(), T, nn);
                alvo[0] = net.minecraft.world.phys.Vec3.atCenterOf(c); sp.teleportTo(sp.serverLevel(), c.getX() + 16, c.getY() + 14, c.getZ() + 16, 0, 0); glog("provas: lugar" + nn + " em " + c); }));
            at(120, () -> { olhar.run(); });
            at(20, () -> { olhar.run(); shot(T.nome + "_provas_" + (nn + 1) + "_lugar" + nn); });
            at(10, () -> server(sp -> { var c = com.lanterna.proibido.Provas.lugar(sp.serverLevel(), T, nn);
                sp.teleportTo(sp.serverLevel(), c.getX() + 0.5, nn == 1 ? c.getY() + 2.2 : (T == com.lanterna.baterias.Tropa.VERMELHO ? c.getY() + 20.2 : T == com.lanterna.baterias.Tropa.LARANJA ? c.getY() + 17.2 : T == com.lanterna.baterias.Tropa.AZUL ? c.getY() + 21.2 : T == com.lanterna.baterias.Tropa.INDIGO ? c.getY() + 19.2 : T == com.lanterna.baterias.Tropa.VERDE ? c.getY() + 23.2 : T == com.lanterna.baterias.Tropa.VIOLETA ? c.getY() + 16.2 : c.getY() - 10.5), c.getZ() + 0.5, 0, 0);
                if (nn == 2) { sp.getAbilities().flying = false; sp.onUpdateAbilities(); } }));
            at(60, () -> { if (nn == 2) { look(mc.player.getYRot(), -70); shot(T.nome + "_provas_4_fundo_poco"); } });
            at(10, () -> server(sp -> glog("provas: lugar" + nn + " feito=" + com.lanterna.fonte.FonteDados.chamado(sp, "prova_lugar" + nn + ":" + T.nome))));
        }
        // 3) volta ao Parallax: a Sombra
        at(20, () -> server(sp -> { sp.getAbilities().flying = true; sp.onUpdateAbilities(); var e = com.lanterna.proibido.EntidadesDimensao.centro(sp.server, T);
            sp.teleportTo(sp.serverLevel(), e.x + 18, sp.serverLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) e.x + 18, (int) e.z) + 1, e.z, 90, 0);
            sp.getAbilities().flying = false; sp.onUpdateAbilities(); }));
        at(60, () -> server(sp -> { var m = sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(60), x -> x.getTags().contains(com.lanterna.proibido.Provas.SOMBRA));
            glog("provas: sombras=" + m.size()); if (!m.isEmpty()) alvo[0] = m.get(0).position().add(0, 2, 0); }));
        at(5, () -> { if (alvo[0] != null) olhar.run(); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); });
        at(40, () -> shot(T.nome + "_provas_5_sombra"));
        at(90, () -> shot(T.nome + "_provas_6_sombra_poder"));
        at(60, () -> shot(T.nome + "_provas_7_sombra_poder2"));
        at(10, () -> server(sp -> { for (var m : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(80), x -> x.getTags().contains(com.lanterna.proibido.Provas.SOMBRA)))
                m.hurt(sp.damageSources().playerAttack(sp), 5000); }));
        at(30, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); shot(T.nome + "_provas_8_100"); });
        at(10, () -> server(sp -> glog("provas: pleno=" + com.lanterna.arauto.ArautoDados.get(sp.server).pleno(T.nome))));
        // 4) a Forma Verdadeira e os 3 poderes, num grupo de zumbis
        at(80, () -> server(sp -> { var l = sp.serverLevel();
            sp.teleportTo(l, sp.getX() + 40, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) sp.getX() + 40, (int) sp.getZ()) + 1, sp.getZ(), -90, 0);
            for (int i = 0; i < 5; i++) { var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(l);
                z.moveTo(sp.getX() + 8 + i % 3 * 2, sp.getY(), sp.getZ() - 3 + i * 1.5, 90, 0); z.setNoAi(true); l.addFreshEntity(z); }
            com.lanterna.arauto.FormaVerdadeira.pedir(sp); }));
        at(40, () -> { look(-90, 5); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); shot(T.nome + "_provas_9_verdadeira"); });
        at(10, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); });
        at(10, () -> shot(T.nome + "_provas_10_verdadeira_frente"));
        for (int n = 1; n <= 3; n++) { int nn = n;
            at(10, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); look(-60, 8); server(sp -> { sp.setYRot(-60); sp.setXRot(8); com.lanterna.arauto.FormaVerdadeira.poder(sp, T.nome, nn); }); });
            at(nn == 2 ? 14 : 8, () -> shot(T.nome + "_provas_" + (10 + nn) + "_poder" + nn));
            at(40, () -> {});
        }
        at(20, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); look(-60, 3); construct("laser", true); });
        at(12, () -> shot(T.nome + "_provas_14_laser"));
        at(1, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); });
        at(8, () -> shot(T.nome + "_provas_15_laser_frente"));
        at(2, () -> { construct("laser", false); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); });
        at(10, () -> { glog("FIM provas"); mc.stop(); });
    }

    /** 1.8.4: os companheiros do mesmo hiperespaço aparecem ao lado, dentro do túnel. */
    private static void sceneHiperJuntos() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "lantern full");
            sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); if (!r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); });
            var b = com.lanterna.space.SpaceBodies.byId("oa");
            sp.teleportTo(sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE), b.center().x + 300, b.center().y, b.center().z - b.radius() - 450000, 0, 0);
        }));
        at(30, () -> { if (!com.lanterna.client.ClientRingData.flight) com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.network.ToggleFlightPacket()); });
        at(40, () -> glog("piloto: " + com.lanterna.client.flight.Autopilot.start(com.lanterna.client.flight.Destinations.byId("oa"))));
        waitFor(() -> com.lanterna.client.flight.HiperespacoCliente.ativo, 20 * 40);
        java.util.UUID a = java.util.UUID.nameUUIDFromBytes("Lider".getBytes()), c = java.util.UUID.nameUUIDFromBytes("Amigo".getBytes());
        Runnable grupo = () -> com.lanterna.client.flight.JuntosNoTunel.receber(new com.lanterna.space.Hiperespaco.Juntos(
                new java.util.UUID[]{a, mc.player.getUUID(), c}, new String[]{"Lider", "Dev", "Amigo"}, new int[]{0, 1, 2}, new int[]{0x40FF60, 0x40FF60, 0xFFD040}));
        for (int i = 0; i < 12; i++) at(20, grupo);
        at(1, () -> { glog("juntos: no tunel=" + com.lanterna.client.flight.JuntosNoTunel.quantos()); mc.options.hideGui = true; });
        at(5, () -> shot("hiperjuntos_1pessoa"));
        at(5, () -> look(mc.player.getYRot() + 60, 10));
        at(5, () -> shot("hiperjuntos_lado"));
        at(5, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); look(com.lanterna.client.flight.HiperespacoCliente.yawEixo(), 15); });
        at(10, () -> shot("hiperjuntos_f5"));
        at(10, () -> { glog("FIM hiperjuntos"); mc.stop(); });
    }

    /** 1.0.2: o presente dos Zaëlith (a pista da missão de Zamaron). */
    private static void sceneZaelith() {
        Minecraft mc = Minecraft.getInstance();
        palco(mc);
        at(20, () -> server(sp -> {
            var l = sp.serverLevel();
            var z = (com.lanterna.lore.entity.RaceEntity) com.lanterna.lore.LoreEntities.typeOf(com.lanterna.lore.entity.Race.ZAELITH).create(l);
            z.moveTo(sp.getX() + 2, sp.getY(), sp.getZ() + 2, 0, 0); z.setNoAi(true); l.addFreshEntity(z);
            var fav = z.favorite();
            var errado = fav == net.minecraft.world.item.Items.POPPY ? net.minecraft.world.item.Items.DIAMOND : net.minecraft.world.item.Items.POPPY;
            int r0 = com.lanterna.mission.LoreCapability.get(sp).map(d -> d.rep("zaelith")).orElse(0);
            sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(errado));
            z.mobInteract(sp, net.minecraft.world.InteractionHand.MAIN_HAND);
            int r1 = com.lanterna.mission.LoreCapability.get(sp).map(d -> d.rep("zaelith")).orElse(0);
            sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(fav));
            z.mobInteract(sp, net.minecraft.world.InteractionHand.MAIN_HAND);
            int r2 = com.lanterna.mission.LoreCapability.get(sp).map(d -> d.rep("zaelith")).orElse(0);
            glog("favorito=" + new net.minecraft.world.item.ItemStack(fav).getHoverName().getString() + " | presente errado: rep " + r0 + "->" + r1 + " | presente certo: rep " + r1 + "->" + r2
                    + " | objetivo: " + com.lanterna.mission.Missions.get("main_zamaron_2").objectives().stream().filter(o -> o.target().equals("zaelith")).findFirst().map(o -> o.label(r2).getString()).orElse("?"));
        }));
        at(10, () -> { glog("FIM zaelith"); mc.stop(); });
    }

    /** 1.0.2: o Liel (líder de Odym) não duplica quando se afasta da base, e cópias antigas são apagadas. */
    private static void sceneLiel() {
        Minecraft mc = Minecraft.getInstance();
        java.util.function.Consumer<String> conta = (o) -> server(sp -> {
            int n = 0; StringBuilder sb = new StringBuilder();
            for (var e : sp.serverLevel().getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(com.lanterna.lore.entity.RaceEntity.class), e -> e.role().equals("lider"))) {
                n++; sb.append(Math.round(e.getX())).append(",").append(Math.round(e.getZ())).append(" ");
            }
            glog(o + ": líderes em Odym=" + n + " (" + sb + ")");
        });
        at(40, () -> { cmd("gamemode creative"); cmd("execute in lanterna:odym run tp @s 0 120 130"); });
        waitFor(() -> mc.level.dimension().location().getPath().equals("odym"), 600);
        at(20 * 25, () -> conta.accept("chegou"));
        // o Liel foge para longe da base (como no ataque à Bateria) e o vigia passa
        at(5, () -> server(sp -> {
            for (var e : sp.serverLevel().getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(com.lanterna.lore.entity.RaceEntity.class), e -> e.role().equals("lider")))
                e.teleportTo(e.getX() + 90, e.getY(), e.getZ());
            com.lanterna.lore.world.PlanetSites.vigiarBase(sp.serverLevel(), com.lanterna.lore.PlanetLore.ODYM);
        }));
        at(5, () -> conta.accept("o Liel se afastou e o vigia passou"));
        // uma cópia antiga (como nos mundos afetados): o vigia apaga
        at(5, () -> server(sp -> {
            var l = sp.serverLevel();
            for (var e : l.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(com.lanterna.lore.entity.RaceEntity.class), e -> e.role().equals("lider"))) {
                var copia = e.getType().create(l); var tag = new net.minecraft.nbt.CompoundTag(); e.saveWithoutId(tag); tag.remove("UUID");
                copia.load(tag); copia.setUUID(java.util.UUID.randomUUID()); copia.moveTo(e.getX() + 2, e.getY(), e.getZ()); l.addFreshEntity(copia); break;
            }
        }));
        at(5, () -> conta.accept("cópia criada (mundo afetado)"));
        at(5, () -> server(sp -> com.lanterna.lore.world.PlanetSites.vigiarBase(sp.serverLevel(), com.lanterna.lore.PlanetLore.ODYM)));
        at(5, () -> conta.accept("depois do vigia"));
        at(10, () -> { glog("FIM liel"); mc.stop(); });
    }

    /** 1.0.2: o canteiro do Pulso da Vida sobre a água vira ilhota (antes ficava vazio). */
    private static void sceneCanteiro() {
        Minecraft mc = Minecraft.getInstance();
        palco(mc);
        at(20, () -> server(sp -> {
            var l = sp.serverLevel();
            var c = sp.blockPosition().offset(0, 0, 8);
            // um lago de 3 de fundo
            for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) for (int dy = -3; dy <= -1; dy++)
                l.setBlockAndUpdate(c.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
            int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ());
            com.lanterna.necron.Escurece.canteiroTeste(l, new net.minecraft.core.BlockPos(c.getX(), y, c.getZ()));
            int grama = 0, flores = 0;
            for (var q : net.minecraft.core.BlockPos.betweenClosed(c.offset(-3, -3, -3), c.offset(3, 1, 3))) {
                var b = l.getBlockState(q);
                if (b.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)) grama++;
                if (b.is(net.minecraft.tags.BlockTags.FLOWERS) || b.is(net.minecraft.world.level.block.Blocks.FLOWERING_AZALEA)) flores++;
            }
            glog("canteiro sobre a água: grama=" + grama + " flores=" + flores);
            sp.teleportTo(l, c.getX() + 0.5, c.getY() + 4, c.getZ() - 6.5, 0, 35);
        }));
        at(30, () -> { mc.options.hideGui = true; shot("canteiro_agua"); });
        at(10, () -> { glog("FIM canteiro"); mc.stop(); });
    }

    /** 1.0.2: o que existe nos planetas ao chegar (cidade e moradores), no desenho do mundo atual. */
    private static void scenePlanetas() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { cmd("gamemode creative"); server(sp -> glog("desenho dos planetas: " + (com.lanterna.cidade.Layout.novo() ? "cidade única" : "ANTIGO"))); });
        for (String pl : new String[]{"korugar", "oa", "okaara"}) {
            at(10, () -> server(sp -> {
                var b = com.lanterna.space.SpaceBodies.byId(pl);
                var pos = com.lanterna.space.SpaceTravel.landingPoint(b, b.center().add(b.radius() + 10, 0, 0));
                sp.teleportTo(sp.server.getLevel(b.dimension()), pos.x, pos.y, pos.z, 0, 30);
            }));
            at(20 * 30, () -> server(sp -> {
                var l = sp.serverLevel(); int cons = 0;
                var m = new net.minecraft.core.BlockPos.MutableBlockPos();
                for (int x = -60; x <= 60; x += 3) for (int z = 70; z <= 190; z += 3) for (int y = 40; y < 200; y++) {
                    var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(l.getBlockState(m.set(x, y, z)).getBlock()).toString();
                    if (id.contains("brick") || id.contains("polished") || id.contains("glass") || id.startsWith("lanterna:") || id.contains("quartz") || id.contains("concrete")) cons++;
                }
                var mobs = new java.util.TreeMap<String, Integer>();
                for (var e : l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(160)))
                    mobs.merge(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath(), 1, Integer::sum);
                glog(pl + ": chegou em " + sp.blockPosition() + " | blocos de construção (amostra)=" + cons + " | " + mobs);
            }));
            at(2, () -> { mc.options.hideGui = true; mc.player.setXRot(20); });
            at(10, () -> shot("planeta_" + pl));
        }
        at(10, () -> { glog("FIM planetas"); mc.stop(); });
    }

    /** 1.0.2: multiplayer: Ryut partida por outro jogador não expulsa quem tem missão em Ryut; Necron vencido por outro libera a Última Luz. */
    private static void sceneRyutMp() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode creative");
            com.lanterna.mission.MissionManager.start(sp, "ryut_1");
            com.lanterna.necron.SagaNecron.partirRyut(sp.server);   // "o amigo" partiu Ryut
            glog("Ryut partida=" + com.lanterna.necron.SagaNecron.ryutPartida(sp.server) + " ryut_1 ativa=" + com.lanterna.mission.MissionManager.data(sp).isActive("ryut_1")
                    + " precisa de Ryut=" + com.lanterna.necron.SagaNecron.precisaDeRyut(sp));
            var k = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, com.lanterna.LanternaMod.id("ryut"));
            sp.teleportTo(sp.server.getLevel(k), 0.5, 150, 0.5, 0, 0);
        }));
        at(100, () -> server(sp -> glog("com a missão de Ryut, depois de 5 s: está em " + sp.level().dimension().location())));
        at(5, () -> server(sp -> { com.lanterna.mission.MissionManager.abandon(sp, "ryut_1"); }));
        at(60, () -> server(sp -> glog("sem missão em Ryut, depois de 3 s: está em " + sp.level().dimension().location())));
        // o Necron vencido por outro: a Última Luz deste jogador não trava
        at(10, () -> server(sp -> {
            com.lanterna.lore.LoreWorldData.get(sp.server).markSite(com.lanterna.necron.BatalhaFinal.DERROTADO);
            var t = com.lanterna.necron.SagaNecron.tag(sp); t.putBoolean("dividido", true);
            com.lanterna.fonte.FonteDados.chamado(sp, "necron:vitoria", 0);
            com.lanterna.mission.MissionManager.start(sp, "necron_6a");
        }));
        at(80, () -> server(sp -> { var d = com.lanterna.mission.MissionManager.data(sp);
            glog("Necron vencido por outro: necron_6a feita=" + d.completed().contains("necron_6a") + " necron_6 feita=" + d.completed().contains("necron_6") + " necron_7 ativa=" + d.isActive("necron_7")); }));
        at(10, () -> { glog("FIM ryutmp"); mc.stop(); });
    }

    /** 1.0.2: a vitória sobre o Necron com dois jogadores no mundo (um lutando, outro morto e outro longe). */
    private static void sceneVitoriaMp() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> server(sp -> {
            var l = sp.serverLevel();
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            com.lanterna.necron.BatalhaFinal.zerar(sp.server);
            var n = com.lanterna.lore.LoreEntities.NECRON.get().create(l);
            n.moveTo(sp.getX(), sp.getY() + 2, sp.getZ() + 10, 180, 0); n.setNoAi(true); l.addFreshEntity(n);
            String[] nomes = {"Amigo", "Caido", "Longe"};
            for (int i = 0; i < 3; i++) {
                var a = net.minecraftforge.common.util.FakePlayerFactory.get(l, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(nomes[i].getBytes()), nomes[i]));
                a.moveTo(sp.getX() + 3 + i, sp.getY(), sp.getZ() + (i == 2 ? 400 : 0), 0, 0);
                l.addNewPlayer(a);
                if (i == 1) a.setHealth(0);
            }
            com.lanterna.necron.BatalhaFinal.ativaParaTeste(true);
            glog("jogadores no mundo=" + l.players().size());
        }));
        at(20, () -> server(sp -> {
            var n = sp.serverLevel().getEntitiesOfClass(com.lanterna.necron.NecronEntity.class, sp.getBoundingBox().inflate(30)).stream().findFirst().orElse(null);
            if (System.getProperty("lanterna.autotest.cor", "").contains("morto")) { sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); sp.hurt(sp.damageSources().genericKill(), 10000); glog("o jogador morreu antes da vitória: vivo=" + sp.isAlive()); }
            n.setHealth(0);
            n.die(sp.damageSources().playerAttack(sp));   // o golpe final (o dano da batalha é reduzido pelo nível)
            glog("necron derrotado: vivo=" + n.isAlive());
        }));
        at(5, () -> shot("vitoria_mp_cena"));
        at(120, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); glog("renasceu no meio da cena"); } });
        at(130, () -> { shot("vitoria_mp_fim"); server(sp -> glog("depois da cena: servidor ok, derrotado=" + com.lanterna.necron.BatalhaFinal.derrotado(sp.server)
                + " necron_7 ativa=" + com.lanterna.mission.MissionManager.data(sp).isActive("necron_7"))); });
        at(20, () -> { glog("FIM vitoriamp"); mc.stop(); });
    }

    /** 1.0.2: teleporte da borda da cratera (Despertar) para um pedaço do mundo que não estava carregado. */
    private static void sceneLugarSeguro() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> server(sp -> {
            var l = sp.server.overworld();
            var sp0 = l.getSharedSpawnPos();
            int x = sp0.getX() + 2500, z = sp0.getZ();
            int antes = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            glog("jeito antigo (sem carregar): y=" + antes + " (fundo do mundo = " + l.getMinBuildHeight() + ")");
            com.lanterna.util.LugarSeguro.levar(sp, l, x, z, 90, -20);
            var pes = sp.blockPosition();
            glog("jeito novo: y=" + Math.round(sp.getY()) + " chão=" + l.getBlockState(pes.below()).getBlock() + " ar=" + l.getBlockState(pes).isAir() + "/" + l.getBlockState(pes.above()).isAir()
                    + " líquido=" + !l.getFluidState(pes).isEmpty());
            // sobre o mar: procura terra perto (ou fica bem alto)
            var mar = l.findClosestBiome3d(b -> b.is(net.minecraft.tags.BiomeTags.IS_DEEP_OCEAN), sp.blockPosition(), 3000, 32, 64);
            if (mar != null) { com.lanterna.util.LugarSeguro.levar(sp, l, mar.getFirst().getX(), mar.getFirst().getZ(), 0, 0);
                glog("no meio do oceano: y=" + Math.round(sp.getY()) + " líquido nos pés=" + !l.getFluidState(sp.blockPosition()).isEmpty()); }
        }));
        at(40, () -> { glog("FIM lugarseguro"); mc.stop(); });
    }

    /** 1.0.2: a Prova Índigo com o Anel da Vida: curar Ves'Kai feridos (item), um golem (construto/cura) e um aldeão conta. */
    private static void sceneProvaIndigo() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        java.util.function.Consumer<String> st = (o) -> server(sp -> {
            var d = com.lanterna.mission.MissionManager.data(sp);
            var m = com.lanterna.mission.Missions.get("prova_indigo");
            glog(o + ": ativa=" + d.isActive("prova_indigo") + " emoção=" + d.emocao() + " objetivo='" + m.objectives().get(0).label(d.emocao()).getString() + "'");
        });
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring indigo");
            var d = com.lanterna.mission.MissionManager.data(sp);
            d.addEmocao(-d.emocao());
            com.lanterna.mission.MissionManager.start(sp, "prova_indigo");
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring white");   // agora com o Anel da Vida
            sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        }));
        at(10, () -> st.accept("início, com o Anel da Vida"));
        for (int k = 0; k < 3; k++) {
            int kk = k;
            at(10, () -> server(sp -> {
                var l = sp.serverLevel();
                var v = (com.lanterna.lore.entity.RaceEntity) com.lanterna.lore.LoreEntities.typeOf(com.lanterna.lore.entity.Race.VES_KAI).create(l);
                v.moveTo(sp.getX() + 2, sp.getY(), sp.getZ() + 1 + kk, 0, 0); l.addFreshEntity(v);
                v.setFlag(com.lanterna.lore.entity.RaceEntity.WOUNDED, true); v.setHealth(v.getMaxHealth() * 0.3f);
                var item = kk == 0 ? new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLDEN_APPLE)
                        : kk == 1 ? new net.minecraft.world.item.ItemStack(com.lanterna.lore.LoreItems.ERVA_TALEUN.get())
                        : net.minecraft.world.item.alchemy.PotionUtils.setPotion(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.POTION), net.minecraft.world.item.alchemy.Potions.HEALING);
                sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, item);
                v.mobInteract(sp, net.minecraft.world.InteractionHand.MAIN_HAND);
            }));
            at(5, () -> st.accept("curou Ves'Kai " + (kk + 1) + " com item"));
        }
        // o mesmo Ves'Kai de novo não conta duas vezes; um golem e um aldeão feridos curados (como um construto de cura faz)
        at(10, () -> server(sp -> {
            var l = sp.serverLevel();
            var g = net.minecraft.world.entity.EntityType.IRON_GOLEM.create(l); g.moveTo(sp.getX() - 3, sp.getY(), sp.getZ(), 0, 0); l.addFreshEntity(g);
            g.setHealth(30); g.heal(10); g.heal(10);
            var a = net.minecraft.world.entity.EntityType.VILLAGER.create(l); a.moveTo(sp.getX() - 3, sp.getY(), sp.getZ() + 3, 0, 0); l.addFreshEntity(a);
            a.setHealth(5); a.heal(8);
        }));
        at(5, () -> st.accept("curou um golem (2x) e um aldeão"));
        at(30, () -> st.accept("depois do tick das missões"));
        // abandonar com o Anel da Vida e reaceitar
        at(5, () -> server(sp -> {
            com.lanterna.mission.MissionManager.abandon(sp, "prova_indigo");
            var tp = com.lanterna.tropa.Prova.tropaDaProva(sp);
            glog("abandonou com o Anel da Vida: a Prova oferecida pelo Guardião seria a de " + (tp == null ? "NENHUMA" : tp.id().getPath()));
            com.lanterna.tropa.Prova.comecar(sp);
        }));
        at(5, () -> st.accept("reaceitou"));
        at(10, () -> { glog("FIM provaindigo"); mc.stop(); });
    }

    /** 1.0.1: a nave perdida no espaço: para onde foi deixada, aparece no mapa, volta pelo anel com os itens, volta pela cópia
     *  quando some e, destruída, devolve o que tinha dentro. */
    private static void sceneNaveChamar() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        java.util.UUID[] minha = {null};
        net.minecraft.core.BlockPos[] bau = {null};
        java.util.function.Consumer<String> info = (o) -> server(sp -> {
            var n = com.lanterna.naves.NaveInterior.posicao(sp.server, minha[0]);
            var e = sp.serverLevel().getEntity(minha[0]);
            String itens = "?";
            var dim = sp.server.getLevel(com.lanterna.naves.NaveInterior.DIM);
            if (bau[0] != null && dim.getBlockEntity(bau[0]) instanceof net.minecraft.world.Container c) {
                int q = 0; StringBuilder sb = new StringBuilder();
                for (int i = 0; i < c.getContainerSize(); i++) if (!c.getItem(i).isEmpty()) { q++; sb.append(c.getItem(i).getHoverName().getString()).append(";"); }
                itens = q + " [" + sb + "]";
            }
            glog(o + ": nave " + (e != null ? "aqui a " + Math.round(e.distanceTo(sp)) + " blocos" : "não está neste mundo") + " | salva em " + (n == null ? "-" : n.dim() + " " + Math.round(n.x()) + "," + Math.round(n.z()))
                    + " | baú de dentro: " + itens);
        });
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(20, () -> { cmd("lantern ring green"); cmd("lantern max"); });
        at(20, () -> server(sp -> {
            var l = sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE);
            sp.teleportTo(l, 50000.5, 100, 50000.5, 0, 0);
            sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            sp.getAbilities().invulnerable = true; sp.getAbilities().mayfly = true; sp.getAbilities().flying = true; sp.onUpdateAbilities();
            sp.setNoGravity(true);
        }));
        at(60, () -> server(sp -> {
            var l = sp.serverLevel();
            var n = com.lanterna.naves.NaveEntity.create(l, com.lanterna.naves.NaveTipo.NAVE_LANCEIRA, "green");
            n.moveTo(50010.5, 100, 50000.5, 0, 0);
            n.setDono(sp.getUUID());
            l.addFreshEntity(n);
            minha[0] = n.getUUID();
            com.lanterna.naves.NaveInterior.entrar(sp, n);
        }));
        // dentro da sala: um baú com os anéis e diamantes
        at(60, () -> server(sp -> {
            var dim = sp.serverLevel();
            var q = sp.blockPosition().relative(sp.getDirection());
            dim.setBlockAndUpdate(q, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
            if (dim.getBlockEntity(q) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity c) {
                c.setItem(0, com.lanterna.item.PowerRingItem.create(com.lanterna.corps.BuiltinCorps.BLUE.id(), com.lanterna.corps.BuiltinCorps.BLUE.color(), -1));
                c.setItem(1, com.lanterna.item.PowerRingItem.create(com.lanterna.corps.BuiltinCorps.RED.id(), com.lanterna.corps.BuiltinCorps.RED.color(), -1));
                c.setItem(2, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 20));
            }
            bau[0] = q.immutable();
            glog("dentro da sala em " + dim.dimension().location() + "; baú em " + q);
        }));
        at(10, () -> server(sp -> com.lanterna.naves.NaveInterior.sair(sp, minha[0])));
        at(40, () -> info.accept("1. saiu da nave"));
        // 2. a nave deixada com embalo: para logo (antes seguia à deriva)
        double[] x0 = new double[1];
        at(5, () -> server(sp -> { var n = sp.serverLevel().getEntity(minha[0]); if (n != null) { x0[0] = n.getX(); n.setDeltaMovement(4, 0, 0); } }));
        at(100, () -> server(sp -> { var n = sp.serverLevel().getEntity(minha[0]); glog("2. deriva depois de um empurrão de 80 blocos/s: andou " + (n == null ? "?" : Math.round(n.getX() - x0[0])) + " blocos e parou"); }));
        // 3. o jogador vai embora, 30 mil blocos
        at(10, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 80000.5, 100, 50000.5, 0, 0)));
        at(100, () -> { info.accept("3. longe"); server(sp -> glog("   no mapa: " + com.lanterna.naves.ChamadoNave.noMapa(sp).stream().map(a -> Math.round(a[0]) + "," + Math.round(a[1])).toList())); });
        at(5, () -> mc.setScreen(new com.lanterna.client.screen.StarMapScreen()));
        at(30, () -> shot("nave_mapa"));
        at(5, () -> mc.setScreen(null));
        // 4. "anel, chame minha nave"
        at(5, () -> { var lida = com.lanterna.ia.Intencao.ler("anel chame minha nave"); var lida2 = com.lanterna.ia.Intencao.ler("ring call my ship");
            glog("4. o anel entende: '" + lida.intencao() + "' e '" + lida2.intencao() + "'");
            com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.naves.ChamadoNave.PedidoChamar()); });
        at(240, () -> { info.accept("   chegou"); mc.options.hideGui = true; mc.player.setYRot(60); mc.player.setXRot(10); });
        at(5, () -> shot("nave_chegou"));
        at(5, () -> { mc.options.hideGui = false; server(sp -> glog("5. chamar de novo logo depois: " + com.lanterna.naves.ChamadoNave.chamarPorDono(sp))); });
        // 6. a nave some do mundo (apagada): volta pela cópia
        at(10, () -> server(sp -> { var n = sp.serverLevel().getEntity(minha[0]); if (n != null) n.discard(); sp.getPersistentData().remove("lanterna_nave_chamado");
            sp.teleportTo(sp.serverLevel(), 81000.5, 100, 50000.5, 0, 0); }));
        at(20, () -> { info.accept("6. nave apagada"); server(sp -> glog("   chamar: " + com.lanterna.naves.ChamadoNave.chamarPorDono(sp))); });
        at(260, () -> info.accept("   voltou pela cópia"));
        // 7. destruída: os itens de dentro vão para um baú ao lado do dono
        at(10, () -> server(sp -> { if (sp.serverLevel().getEntity(minha[0]) instanceof com.lanterna.naves.NaveEntity n) {
            sp.teleportTo(sp.serverLevel(), n.getX() + 8, n.getY(), n.getZ() + 8, 135, 30); sp.setNoGravity(true); n.destruir(null, false); } }));
        at(10, () -> server(sp -> {
            var l = sp.serverLevel(); StringBuilder sb = new StringBuilder();
            var b0 = com.lanterna.naves.ChamadoNave.ultimoBau;
            glog("   jogador em " + sp.blockPosition() + ", baú em " + b0);
            if (b0 != null) for (var q : net.minecraft.core.BlockPos.betweenClosed(b0.offset(-8, -2, -8), b0.offset(8, 2, 8)))
                if (l.getBlockEntity(q) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity c)
                    for (int i = 0; i < 27; i++) if (!c.getItem(i).isEmpty()) sb.append(c.getItem(i).getCount()).append("x ").append(c.getItem(i).getHoverName().getString()).append("; ");
            int an = 0, di = 0;
            for (var st : sp.getInventory().items) { if (st.getItem() instanceof com.lanterna.item.PowerRingItem) an += st.getCount(); if (st.is(net.minecraft.world.item.Items.DIAMOND)) di += st.getCount(); }
            glog("7. nave destruída no espaço; baú=" + sb + " | no inventário: " + an + " anéis e " + di + " diamantes");
            info.accept("   e o baú de dentro");
        }));
        // 8. num planeta: a nave destruída deixa um baú ao lado do dono
        at(10, () -> cmd("execute in lanterna:korugar run tp @s 30 150 30"));
        waitFor(() -> mc.level.dimension().location().getPath().equals("korugar") && mc.screen == null, 900);
        at(60, () -> server(sp -> {
            var l = sp.serverLevel(); sp.setNoGravity(false);
            int h = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 30, 30);
            sp.teleportTo(l, 30.5, h, 30.5, 0, 30);
            var n = com.lanterna.naves.NaveEntity.create(l, com.lanterna.naves.NaveTipo.NAVE_LANCEIRA, "green");
            n.moveTo(40.5, h, 30.5, 0, 0); n.setDono(sp.getUUID()); l.addFreshEntity(n);
            minha[0] = n.getUUID();
            com.lanterna.naves.NaveInterior.entrar(sp, n);
        }));
        at(60, () -> server(sp -> {
            var dim = sp.serverLevel();
            var q = sp.blockPosition().relative(sp.getDirection());
            dim.setBlockAndUpdate(q, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
            if (dim.getBlockEntity(q) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity c) {
                c.setItem(0, com.lanterna.item.PowerRingItem.create(com.lanterna.corps.BuiltinCorps.YELLOW.id(), com.lanterna.corps.BuiltinCorps.YELLOW.color(), -1));
                c.setItem(1, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLD_INGOT, 32));
            }
            bau[0] = q.immutable();
        }));
        at(10, () -> server(sp -> com.lanterna.naves.NaveInterior.sair(sp, minha[0])));
        at(40, () -> server(sp -> { if (sp.serverLevel().getEntity(minha[0]) instanceof com.lanterna.naves.NaveEntity n) n.destruir(null, false); }));
        at(10, () -> server(sp -> {
            var l = sp.serverLevel(); StringBuilder sb = new StringBuilder();
            var b0 = com.lanterna.naves.ChamadoNave.ultimoBau;
            if (b0 != null && l.getBlockEntity(b0) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity c)
                for (int i = 0; i < 27; i++) if (!c.getItem(i).isEmpty()) sb.append(c.getItem(i).getCount()).append("x ").append(c.getItem(i).getHoverName().getString()).append("; ");
            glog("8. nave destruída em Korugar; baú a " + (b0 == null ? "?" : Math.round(Math.sqrt(b0.distSqr(sp.blockPosition())))) + " blocos do jogador: " + sb);
            if (b0 != null) sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, net.minecraft.world.phys.Vec3.atCenterOf(b0));
        }));
        at(5, () -> mc.options.hideGui = true);
        at(10, () -> shot("nave_bau"));
        at(10, () -> { glog("FIM navechamar"); mc.stop(); });
    }

    /** 1.0.1: o Chamado do Mogo nos chefes: no Necron e no Nulo tira no máximo 15%; no Boss da Tropa continua como antes. */
    private static void sceneMogoChefe() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        int[] alvo = new int[1];
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "time set 6000");
            sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            var bat = com.lanterna.item.PowerBatteryItem.create(com.lanterna.corps.BuiltinCorps.GREEN.id(), com.lanterna.corps.BuiltinCorps.GREEN.color());
            com.lanterna.mogo.JadeViva.definir(bat, 3);
            sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, bat);
        }));
        String[] casos = {"necron", "nulo", "karvhul"};
        for (String caso : casos) {
            at(20, () -> server(sp -> {
                var l = sp.serverLevel();
                for (var e : l.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, sp.getBoundingBox().inflate(60), x -> x != sp)) e.discard();
                net.minecraft.world.entity.LivingEntity b = switch (caso) {
                    case "necron" -> com.lanterna.lore.LoreEntities.NECRON.get().create(l);
                    case "nulo" -> com.lanterna.lore.LoreEntities.NULO.get().create(l);
                    default -> (net.minecraft.world.entity.LivingEntity) com.lanterna.lore.LoreEntities.bosses().get("karvhul_forjador_rubro").get().create(l);
                };
                b.moveTo(0.5, 200, 16.5, 180, 0);
                if (b instanceof net.minecraft.world.entity.Mob m) { m.setNoAi(true); m.setPersistenceRequired(); }
                l.addFreshEntity(b);
                com.lanterna.necron.BatalhaFinal.ativaParaTeste(caso.equals("necron"));   // na batalha final ele sangra
                b.setHealth(b.getMaxHealth() * 0.55f);   // um pouco mais da metade, como no relato
                alvo[0] = b.getId();
                sp.teleportTo(l, 0.5, 200, 0.5, 0, 0);
                com.lanterna.capability.ModCapabilities.get(sp).ifPresent(d -> com.lanterna.power.RingPowers.setCharge(sp, d, d.maxCharge()));
                sp.getPersistentData().remove(com.lanterna.mogo.ChamadoMogo.TAG_ULTIMO);
            }));
            at(10, () -> { var e = mc.level.getEntity(alvo[0]); if (e != null) { double dy = e.getY() + e.getBbHeight() * 0.5 - mc.player.getEyeY(), dz = e.getZ() - mc.player.getZ();
                mc.player.setYRot(0); mc.player.setXRot((float) -Math.toDegrees(Math.atan2(dy, dz))); } });
            at(5, () -> server(sp -> {
                var b = (net.minecraft.world.entity.LivingEntity) sp.serverLevel().getEntity(alvo[0]);
                sp.setXRot(mc.player.getXRot()); sp.setYRot(0);
                glog(caso + " antes: vida=" + Math.round(b.getHealth()) + "/" + Math.round(b.getMaxHealth()) + " chefe=" + com.lanterna.mogo.ChamadoMogo.chefe(b));
                com.lanterna.mogo.ChamadoMogo.usar(sp, sp.getMainHandItem());
            }));
            at(83, () -> shot("mogochefe_" + caso + "_raio"));
            at(30, () -> server(sp -> {
                var b = (net.minecraft.world.entity.LivingEntity) sp.serverLevel().getEntity(alvo[0]);
                glog(caso + " depois: " + (b == null || !b.isAlive() ? "MORTO" : "vida=" + Math.round(b.getHealth()) + "/" + Math.round(b.getMaxHealth())
                        + String.format(" (%.0f%%)", 100 * b.getHealth() / b.getMaxHealth())));
            }));
            at(2, () -> shot("mogochefe_" + caso + "_depois"));
        }
        at(10, () -> { glog("FIM mogochefe"); mc.stop(); });
    }

    /** 1.0.1: o que aparece nos planetas no modo pacífico (e no normal, para comparar). */
    private static void scenePacifico() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        String dif = System.getProperty("lanterna.autotest.cor", "peaceful");
        at(40, () -> { cmd("difficulty " + dif); cmd("gamemode creative"); });
        for (String pl : new String[]{"ysmault"}) {
            at(20, () -> server(sp -> {
                var k = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, com.lanterna.LanternaMod.id(pl));
                var l = sp.server.getLevel(k);
                sp.teleportTo(l, 0.5, 200, 0.5, 0, 0); sp.getAbilities().flying = true; sp.onUpdateAbilities();
            }));
            at(20 * 40, () -> server(sp -> {
                var l = sp.serverLevel();
                var cont = new java.util.TreeMap<String, Integer>();
                for (var e : l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(256))) {
                    String n = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
                    cont.merge(n + (e instanceof net.minecraft.world.entity.monster.Enemy ? "(hostil)" : ""), 1, Integer::sum);
                }
                glog(dif + " " + pl + ": " + cont);
            }));
        }
        // no meio dos Brakkari e dos Lanternas Vermelhos (Ysmault), em sobrevivência, sem anel: leva dano?
        at(10, () -> server(sp -> {
            var k = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, com.lanterna.LanternaMod.id("ysmault"));
            var l = sp.server.getLevel(k);
            var b0 = l.getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, new net.minecraft.world.phys.AABB(-300, -64, -300, 300, 320, 300));
            var alvo = b0.isEmpty() ? new net.minecraft.world.phys.Vec3(0.5, 120, 0.5) : b0.get(0).position();
            sp.teleportTo(l, alvo.x, alvo.y, alvo.z, 0, 0);
            sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            sp.getAbilities().flying = false; sp.onUpdateAbilities();
            for (var r : l.getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, sp.getBoundingBox().inflate(40))) r.setTarget(sp);
            glog("vida antes=" + sp.getHealth() + " brakkari perto=" + l.getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, sp.getBoundingBox().inflate(16)).size());
        }));
        for (int k = 0; k < 4; k++) at(100, () -> server(sp -> glog("vida=" + sp.getHealth() + " fome=" + sp.getFoodData().getFoodLevel()
                + " perto=" + sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, sp.getBoundingBox().inflate(4)).size())));
        at(10, () -> { glog("FIM pacifico"); mc.stop(); });
    }

    /** 0.62.1: encarar o Skrell'Vath mirando o rosto (e a barriga, para comparar). */
    private static void sceneSkrell() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        int[] id = new int[1];
        String[][] casos = {{"rosto", "2.55", "6.5"}, {"rosto_perto", "2.55", "2.3"}, {"rosto_longe", "2.55", "12.5"}, {"barriga", "1.4", "6.5"}, {"ceu", "6", "6.5"}};
        for (String[] c : casos) {
            at(20, () -> server(sp -> {
                var l = sp.serverLevel();
                sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                sp.teleportTo(l, 0.5, 201, 0.5, 0, 0);
                var e = com.lanterna.lore.LoreEntities.typeOf(com.lanterna.lore.entity.Race.SKRELL_VATH).create(l);
                e.moveTo(0.5, 201, Double.parseDouble(c[2]), 180, 0);
                e.setTarget(sp);
                l.addFreshEntity(e);
                id[0] = e.getId();
            }));
            // olha para a altura pedida (o Skrell está a 6 blocos)
            for (int k = 0; k < 40; k++) at(2, () -> { var e = mc.level.getEntity(id[0]);
                double dy = (e == null ? 201 : e.getY()) + Double.parseDouble(c[1]) - mc.player.getEyeY(); double dz = e == null ? 6 : e.getZ() - mc.player.getZ(); double dx = e == null ? 0 : e.getX() - mc.player.getX();
                mc.player.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz))); mc.player.setXRot((float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))); });
            at(1, () -> shot("skrell_" + c[0]));
            at(2, () -> server(sp -> { var e = (com.lanterna.lore.entity.RaceEntity) sp.serverLevel().getEntity(id[0]);
                glog(c[0] + ": recuou=" + (e != null && e.hasFlag(com.lanterna.lore.entity.RaceEntity.FLEE)) + " dist=" + (e == null ? -1 : Math.round(e.distanceTo(sp) * 10) / 10.0));
                if (e != null) e.discard(); }));
        }
        at(10, () -> { glog("FIM skrell"); mc.stop(); });
    }

    /** 0.61.6: /lantern entity. */
    private static void sceneEntCmd() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> { cmd("time set 18000"); server(sp -> { sp.teleportTo(sp.serverLevel(), 0.5, 201, 0.5, 0, 10); }); });
        at(20, () -> { mc.options.hideGui = true; cmd("lantern entity all"); });
        at(30, () -> shot("entcmd_all"));
        at(5, () -> { cmd("lantern entity clear"); cmd("lantern entity ion 1.5"); });
        at(30, () -> shot("entcmd_ion"));
        at(5, () -> { cmd("lantern entity clear"); cmd("lantern entity xyz"); });
        at(20, () -> shot("entcmd_clear"));
        at(10, () -> { glog("FIM entcmd"); mc.stop(); });
    }

    /** 0.61.4: o Íon de perto (de lado, de três-quartos e de frente). */
    private static void sceneIon() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> { cmd("time set 18000"); server(sp -> { sp.teleportTo(sp.serverLevel(), 0.5, 203, 9.5, 180, 12); sp.getAbilities().flying = true; sp.onUpdateAbilities(); }); });
        String[] tropas = System.getProperty("lanterna.autotest.cor", "verde").split(",");
        at(20, () -> { mc.options.hideGui = true; com.lanterna.client.entidades.EntidadesBateria.vitrinePos = new net.minecraft.world.phys.Vec3(0.5, 200.5, 0.5); });
        float[] giros = {90, 140, 180};
        for (String t : tropas) for (int i = 0; i < 3; i++) { int ii = i;
            at(10, () -> { com.lanterna.client.entidades.EntidadesBateria.vitrine = com.lanterna.baterias.Tropa.valueOf(t.toUpperCase());
                com.lanterna.client.entidades.EntidadesBateria.vitrineGiro = giros[ii]; });
            at(15, () -> shot("ent_" + t + "_" + ii)); }
        at(10, () -> { glog("FIM ion"); mc.stop(); });
    }

    /** 0.60.5: /lantern rebuild na Fonte, num planeta e na Terra. */
    private static void sceneRebuild() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        long[] t0 = new long[1];
        java.util.function.Consumer<String> dim = (d) -> server(sp -> {
            var k = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, new net.minecraft.resources.ResourceLocation(d));
            sp.teleportTo(sp.server.getLevel(k), 0.5, 160, 0.5, 0, 0); sp.getAbilities().flying = true; sp.onUpdateAbilities(); });
        at(40, () -> cmd("gamemode creative"));
        // 1) a Fonte: quebra o altar e o selo e manda refazer
        at(10, () -> dim.accept("lanterna:fonte_vermelho"));
        at(200, () -> server(sp -> { var l = sp.serverLevel();
            l.setBlockAndUpdate(com.lanterna.fonte.Desafios.ALTAR, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            l.setBlockAndUpdate(new net.minecraft.core.BlockPos(0, 105, com.lanterna.fonte.Prisao.GRADES_Z + 1), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            glog("fonte antes: altar=" + l.getBlockState(com.lanterna.fonte.Desafios.ALTAR).getBlock());
            t0[0] = System.currentTimeMillis();
            com.lanterna.command.Reconstruir.executar(sp); }));
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 20 * 60);
        at(10, () -> server(sp -> { var l = sp.serverLevel();
            glog("fonte depois (" + (System.currentTimeMillis() - t0[0]) + " ms): altar=" + l.getBlockState(com.lanterna.fonte.Desafios.ALTAR).getBlock()
                    + " selo=" + l.getBlockState(new net.minecraft.core.BlockPos(0, 105, com.lanterna.fonte.Prisao.GRADES_Z + 1)).getBlock()
                    + " alvos=" + l.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new net.minecraft.world.phys.AABB(new net.minecraft.core.BlockPos(24, 100, 0)).inflate(12),
                    e -> e.getType() == com.lanterna.lore.LoreEntities.ALVO_TREINO.get()).size()); }));
        // 2) um planeta
        at(10, () -> dim.accept("lanterna:ysmault"));
        at(100, () -> server(sp -> { glog("planeta: layout novo=" + com.lanterna.cidade.Layout.novo()); t0[0] = System.currentTimeMillis(); com.lanterna.command.Reconstruir.executar(sp); }));
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 20 * 400);
        at(10, () -> server(sp -> glog("planeta pronto em " + (System.currentTimeMillis() - t0[0]) + " ms; tick medio " + String.format("%.1f", sp.server.getAverageTickTime()))));
        // 3) a Terra
        at(10, () -> dim.accept("minecraft:overworld"));
        at(60, () -> server(sp -> { t0[0] = System.currentTimeMillis(); com.lanterna.command.Reconstruir.executar(sp); }));
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 20 * 200);
        at(10, () -> server(sp -> glog("terra pronta em " + (System.currentTimeMillis() - t0[0]) + " ms")));
        at(10, () -> server(sp -> sp.teleportTo(sp.server.overworld(), 0.5, 200, 0.5, 0, 0)));
        at(20, () -> { glog("FIM rebuild"); mc.stop(); });
    }

    /** 0.60.4: a prisão da entidade dentro da Fonte (-Pcor=vermelho...): de longe, de perto e o diálogo. */
    private static void scenePrisao() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        String[] tropas = System.getProperty("lanterna.autotest.cor", "vermelho").split(",");
        at(40, () -> { cmd("gamemode creative"); server(sp -> { var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green"); }); });
        for (String t : tropas) {
            at(10, () -> server(sp -> {
                var k = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, com.lanterna.LanternaMod.id("fonte_" + t));
                sp.teleportTo(sp.server.getLevel(k), 0.5, 101, -10.5, 180, 0);
                sp.getAbilities().flying = true; sp.getAbilities().invulnerable = true; sp.onUpdateAbilities(); }));
            at(500, () -> { mc.options.hideGui = true; server(sp -> sp.teleportTo(sp.serverLevel(), 40.5, 140, -30.5, 145, 22)); });
            at(80, () -> shot("prisao_" + t + "_longe"));
            at(5, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 0.5, 112, -40.5, 180, 4)));
            at(200, () -> shot("prisao_" + t + "_perto"));
            at(5, () -> { mc.options.hideGui = false; server(sp -> sp.teleportTo(sp.serverLevel(), 0.5, 108, -34.5, 180, -8));
                com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.fonte.Prisao.Pedido()); });
            at(80, () -> shot("prisao_" + t + "_fala1"));
            for (int i = 2; i <= 5; i++) { int ii = i; at(5, () -> { if (mc.screen != null) { mc.screen.mouseClicked(0, 0, 0); mc.screen.mouseClicked(0, 0, 0); } }); if (i == 5) at(70, () -> shot("prisao_" + t + "_fala5")); }
            at(5, () -> mc.setScreen(null));
        }
        at(10, () -> server(sp -> { sp.getAbilities().invulnerable = false; sp.onUpdateAbilities(); sp.teleportTo(sp.server.overworld(), 0.5, 200, 0.5, 0, 0); }));
        at(20, () -> { mc.options.hideGui = false; glog("FIM prisao"); mc.stop(); });
    }

    /** 0.60.3: a Fonte por dentro: Salão das Memórias, o Altar dos Desafios e as entidades em tamanho real no céu. */
    private static void sceneFonteDesafio() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        java.util.function.Consumer<String> ir = (tropa) -> server(sp -> {
            var k = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, com.lanterna.LanternaMod.id("fonte_" + tropa));
            sp.teleportTo(sp.server.getLevel(k), -4.5, 101, 0.5, 90, 0);
            sp.getAbilities().flying = true; sp.getAbilities().invulnerable = true; sp.onUpdateAbilities();
        });
        at(40, () -> { cmd("gamemode creative"); server(sp -> { var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring red");
            sp.getPersistentData().remove("lanterna_emocao"); com.lanterna.necron.SagaNecron.tag(sp).putBoolean("dividido", false); }); });
        at(10, () -> ir.accept("vermelho"));
        at(400, () -> { mc.options.hideGui = true; server(sp -> sp.teleportTo(sp.serverLevel(), -6.5, 112, 6.5, 120, 30)); });
        at(60, () -> shot("fonte_salao"));
        at(5, () -> server(sp -> sp.teleportTo(sp.serverLevel(), -26.5, 101, -6.5, 180, 15)));
        at(40, () -> shot("fonte_altar"));
        at(5, () -> { mc.options.hideGui = false; server(sp -> com.lanterna.fonte.Desafios.abrir(sp, "vermelho")); });
        at(30, () -> shot("fonte_altar_tela"));
        at(5, () -> { mc.setScreen(null); server(sp -> {
            glog("essencia antes=" + com.lanterna.fonte.FonteDados.essencia(sp));
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "gamemode survival"); }); });
        at(5, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.fonte.Desafios.Desafiar("vermelho", 0)));
        at(40, () -> { mc.options.hideGui = false; shot("fonte_eco"); });
        at(5, () -> server(sp -> sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(40), com.lanterna.fonte.Desafios::eco)
                .forEach(e -> { glog("eco: " + e.getCustomName().getString() + " vida=" + e.getMaxHealth()); e.hurt(sp.damageSources().playerAttack(sp), 9999); })));
        at(20, () -> server(sp -> glog("essencia depois=" + com.lanterna.fonte.FonteDados.essencia(sp) + " vencido=" + com.lanterna.fonte.Desafios.vencido(sp, "vermelho", 0))));
        // as entidades em tamanho real, uma Fonte de cada vez (fontedesafio2: só elas)
        for (String t : new String[]{"vermelho", "verde", "amarelo", "laranja", "violeta"}) {
            at(10, () -> ir.accept(t));
            at(60, () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); });
            at(1, () -> {
                // olha para onde a entidade está (mesma conta do EntidadesBateria.naFonte)
                double ang = mc.level.getGameTime() * 0.0016, x = Math.cos(ang) * 95, z = 70 + Math.sin(ang) * 95, y = 160;
                var p = mc.player;
                // vai para 60 blocos dela, olhando para ela
                double dx = x - 0, dz = z - 70, d = Math.sqrt(dx * dx + dz * dz);
                double cx = x - dx / d * 80, cz = z - dz / d * 80;
                server(sp -> sp.teleportTo(sp.serverLevel(), cx, 150, cz, 0, 0));
            });
            at(15, () -> { double ang = mc.level.getGameTime() * 0.0016, x = Math.cos(ang) * 95, z = 70 + Math.sin(ang) * 95, y = 160;
                var p = mc.player; double dx = x - p.getX(), dy = y - p.getEyeY(), dz = z - p.getZ();
                look((float) Math.toDegrees(Math.atan2(-dx, dz)), (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)))); });
            at(10, () -> shot("fonte_entidade_" + t));
        }
        at(10, () -> server(sp -> { sp.getAbilities().invulnerable = false; sp.onUpdateAbilities();
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode creative");
            sp.teleportTo(sp.server.overworld(), 0.5, 200, 0.5, 0, 0); }));
        at(20, () -> { mc.options.hideGui = false; glog("FIM fontedesafio"); mc.stop(); });
    }

    /** 0.60.0: as entidades emocionais dentro das Baterias Centrais (uma de cada vez, -Pang=distância). */
    private static void sceneEntidades() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        double dist = Double.parseDouble(System.getProperty("lanterna.autotest.ang", "13"));
        at(20, () -> server(sp -> { sp.getAbilities().flying = true; sp.getAbilities().invulnerable = true; sp.onUpdateAbilities();
            sp.teleportTo(sp.serverLevel(), dist * 0.6 + 0.5, 219.5, dist * 0.8 + 0.5, 143, 12); }));
        at(10, () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); });
        for (var t : com.lanterna.baterias.Tropa.values()) {
            at(10, () -> server(sp -> sp.serverLevel().setBlockAndUpdate(new net.minecraft.core.BlockPos(0, 200, 0),
                    com.lanterna.baterias.ModBaterias.NUCLEO.get().defaultBlockState().setValue(com.lanterna.baterias.BateriaNucleoBlock.TROPA, t))));
            at(60, () -> shot("entidade_" + t.nome));
            at(25, () -> shot("entidade_" + t.nome + "_b"));
        }
        at(5, () -> server(sp -> { sp.serverLevel().setBlockAndUpdate(new net.minecraft.core.BlockPos(0, 200, 0), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            sp.getAbilities().invulnerable = false; sp.onUpdateAbilities(); sp.teleportTo(sp.serverLevel(), 0.5, 202.6, 11.5, 180, 6); }));
        // vitrine: cada uma de perto, de lado (3/4)
        for (var t : com.lanterna.baterias.Tropa.values()) {
            at(15, () -> { com.lanterna.client.entidades.EntidadesBateria.vitrine = t; com.lanterna.client.entidades.EntidadesBateria.vitrineGiro = 125;
                com.lanterna.client.entidades.EntidadesBateria.vitrinePos = new net.minecraft.world.phys.Vec3(0.5, 201.5, 0.5); });
            at(25, () -> shot("vitrine_" + t.nome));
        }
        at(5, () -> com.lanterna.client.entidades.EntidadesBateria.vitrine = null);
        at(10, () -> { mc.options.hideGui = false; glog("FIM entidades"); mc.stop(); });
    }

    /** 1.0.3: a aura de chama acompanha o corpo deitado no voo e tem física (o vento estica e ela balança). */
    private static void sceneAuraVoo() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring " + System.getProperty("lanterna.autotest.cor", "green"));
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) r.setPowerActive(true); });
            com.lanterna.fonte.FonteDados.sobrecarga(sp, 50000);
        }));
        at(40, () -> { mc.options.hideGui = true; look(0, 0); if (!com.lanterna.client.ClientRingData.flight) com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.network.ToggleFlightPacket()); });
        at(20, () -> cmd("tp @s ~ ~10 ~"));
        // parado no ar, de lado
        at(30, () -> com.lanterna.client.camera.CameraTeste.desloc = new double[]{4.5, 0.3, 0});
        at(20, () -> shot("auravoo_parado"));
        // voando para a frente (para o norte): deitado, a chama estica para trás
        at(5, () -> { look(180, 0); hold(mc.options.keyUp, true); });
        at(25, () -> { glog("voando vel=" + String.format("%.2f", com.lanterna.client.flight.ClientFlight.localSpeed() * 20) + " b/s tilt=" + com.lanterna.client.flight.ClientFlight.tilt(mc.player, 0)); shot("auravoo_voando"); });
        at(8, () -> shot("auravoo_voando2"));
        at(25, () -> shot("auravoo_rapido"));
        // para de repente: a chama passa do ponto e volta (balança)
        at(2, () -> hold(mc.options.keyUp, false));
        at(4, () -> shot("auravoo_freio_1"));
        at(6, () -> shot("auravoo_freio_2"));
        at(30, () -> shot("auravoo_parou"));
        // de cima, voando (vista de outro ângulo)
        at(5, () -> { com.lanterna.client.camera.CameraTeste.desloc = new double[]{3, 3.5, 0.01}; hold(mc.options.keyUp, true); });
        at(25, () -> shot("auravoo_cima"));
        at(2, () -> { hold(mc.options.keyUp, false); com.lanterna.client.camera.CameraTeste.desloc = null; mc.options.hideGui = false; glog("FIM auravoo"); mc.stop(); });
    }

    /** 0.59.2: a aura de vapor (banhado pela luz), sobre a grama para enxergar bem. */
    private static void sceneVapor() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring " + System.getProperty("lanterna.autotest.cor", "green"));
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) r.setPowerActive(true); });
            com.lanterna.fonte.FonteDados.sobrecarga(sp, 5000);
        }));
        at(60, () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); look(0, 10); });
        at(30, () -> shot("vapor_1"));
        at(17, () -> shot("vapor_2"));
        at(5, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        at(20, () -> shot("vapor_3"));
        at(5, () -> server(sp -> com.lanterna.fonte.FonteDados.sobrecarga(sp, 0)));
        // 0.61.2: o banho na Bateria Central (corpo todo na cor da Tropa) e com dois anéis (levemente puxado)
        at(40, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
            com.lanterna.client.fonte.ClientFonte.aura(new com.lanterna.fonte.FontePackets.Aura(mc.player.getId(), com.lanterna.client.ClientRingData.color, true, 1f)); });
        at(20, () -> shot("vapor_banho"));
        at(5, () -> com.lanterna.client.fonte.ClientFonte.aura(new com.lanterna.fonte.FontePackets.Aura(mc.player.getId(), com.lanterna.client.ClientRingData.color, true, 0.35f)));
        at(20, () -> shot("vapor_banho2"));
        at(10, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); mc.options.hideGui = false; glog("FIM vapor"); mc.stop(); });
    }

    /** 0.59.1: emoções instáveis (juramento contra o frenesi, maestria, frenesi) e a imersão na Bateria Central. */
    private static void sceneEmocao() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        boolean[] antes = new boolean[1];
        java.util.function.Consumer<String> st = (o) -> server(sp -> glog(o + ": " + com.lanterna.emocao.Instabilidade.status(sp).getString()
                + " frenesi=" + com.lanterna.emocao.Instabilidade.emFrenesi(sp) + " poder=" + String.format("%.2f", com.lanterna.emocao.Instabilidade.poder(sp))));
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring red");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode survival");
            sp.getAbilities().invulnerable = true; sp.onUpdateAbilities();
            var t = com.lanterna.necron.SagaNecron.tag(sp);
            antes[0] = t.getBoolean("dividido");
            t.putBoolean("dividido", true);
            sp.getPersistentData().remove("lanterna_emocao");
        }));
        at(10, () -> st.accept("inicio"));
        // 1) recita a tempo
        at(10, () -> { com.lanterna.client.juramento.JuramentoScreen.autoFalar = true; server(com.lanterna.emocao.Instabilidade::provocar); });
        waitFor(() -> mc.screen instanceof com.lanterna.client.juramento.JuramentoScreen, 100);
        at(20, () -> { mc.options.hideGui = false; shot("frenesi_prova"); });
        waitFor(() -> mc.screen == null, 400);
        at(10, () -> st.accept("depois de resistir"));
        // 2) não recita: o tempo acaba
        at(10, () -> { com.lanterna.client.juramento.JuramentoScreen.autoFalar = false; server(com.lanterna.emocao.Instabilidade::provocar); });
        waitFor(() -> mc.screen instanceof com.lanterna.client.juramento.JuramentoScreen, 100);
        at(180, () -> shot("frenesi_acabando"));
        waitFor(() -> mc.screen == null, 400);
        at(10, () -> { st.accept("sem recitar"); mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); });
        at(30, () -> shot("frenesi_aura"));
        at(5, () -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        // 3) imersão: perto da Bateria Central de Ysmault (Tropa Vermelha)
        at(10, () -> server(sp -> {
            var k = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, com.lanterna.LanternaMod.id("ysmault"));
            sp.teleportTo(sp.server.getLevel(k), 6.5, 200, 136.5, 0, 0);
        }));
        at(120, () -> server(sp -> { int y = sp.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 6, 136);
            sp.teleportTo(sp.serverLevel(), 6.5, y, 136.5, 160, 10); glog("chao ysmault y=" + y); }));
        at(20, () -> server(sp -> { var b = com.lanterna.emocao.Instabilidade.bateriaPerto(sp, com.lanterna.baterias.Tropa.VERMELHO);
            glog("bateria perto=" + (b == null ? "nenhuma" : b.getBlockPos().toShortString())); }));
        at(140, () -> server(sp -> glog("perto da bateria (7 s): imersao=" + com.lanterna.emocao.Instabilidade.imersao(sp, com.lanterna.baterias.Tropa.VERMELHO) + " s")));
        at(5, () -> server(sp -> com.lanterna.emocao.Instabilidade.somarImersao(sp, 900)));
        at(110, () -> { st.accept("com 15 min de imersão"); mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); });
        at(40, () -> shot("vapor_bateria"));
        at(20, () -> shot("vapor_bateria2"));
        // frenesi de propósito: sem domínio, recusa; com domínio, entra
        at(5, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.emocao.Instabilidade.Pedido()));
        at(10, () -> st.accept("Alt+G sem dominio"));
        at(5, () -> server(sp -> com.lanterna.emocao.Instabilidade.definirMaestria(sp, 10)));
        at(5, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.emocao.Instabilidade.Pedido()));
        at(10, () -> st.accept("Alt+G com dominio"));
        at(30, () -> shot("frenesi_vol"));
        at(5, () -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        at(10, () -> server(sp -> {
            com.lanterna.necron.SagaNecron.tag(sp).putBoolean("dividido", antes[0]);
            sp.getPersistentData().remove("lanterna_emocao");
            sp.removeAllEffects();
            sp.getAbilities().invulnerable = false; sp.onUpdateAbilities();
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode creative");
            sp.teleportTo(sp.server.overworld(), 0.5, 200, 0.5, 0, 0);
        }));
        at(20, () -> { mc.options.hideGui = false; glog("FIM frenesi"); mc.stop(); });
    }

    /** 0.59.1: o Necron parado como bengala e se alimentando de uma caveira (ângulo -Pang=graus em volta dele). */
    private static void sceneNecronAlimento() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        float ang = Float.parseFloat(System.getProperty("lanterna.autotest.ang", "60"));
        at(20, () -> server(sp -> {
            sp.getAbilities().invulnerable = true; sp.onUpdateAbilities();
            var n = com.lanterna.lore.LoreEntities.NECRON.get().create(sp.serverLevel());
            n.moveTo(0.5, 200, 0.5, 0, 0);
            n.setNoAi(true); n.setInvulnerable(true); n.setYBodyRot(0); n.setYHeadRot(0);
            sp.serverLevel().addFreshEntity(n);
            // a câmera: a 8 blocos, girada "ang" graus a partir da frente dele (ele olha para +z)
            double a = Math.toRadians(ang);
            double x = 0.5 + Math.sin(a) * 5.5, z = 0.5 + Math.cos(a) * 5.5;
            sp.teleportTo(sp.serverLevel(), x, 202.5, z, (float) Math.toDegrees(Math.atan2(x - 0.5, -(z - 0.5))), 0);
            sp.getAbilities().flying = true; sp.onUpdateAbilities();
        }));
        at(20, () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); });
        at(5, () -> { var p = mc.player; p.setXRot(8); });
        java.util.function.Supplier<com.lanterna.necron.NecronEntity> nec = () -> mc.level.getEntitiesOfClass(com.lanterna.necron.NecronEntity.class, mc.player.getBoundingBox().inflate(30)).stream().findFirst().orElse(null);
        at(20, () -> shot("nal_parado"));
        waitFor(() -> { var n = nec.get(); float g = n == null ? -1 : com.lanterna.client.necron.PoseNecron.alimento(n); return g > 0.1f && g < 0.13f; }, 600);
        int[] quando = {0, 14, 30, 50, 66, 78};
        for (int i = 0; i < quando.length; i++) { int ii = i; at(i == 0 ? 1 : quando[i] - quando[i - 1], () -> shot("nal_" + ii)); }
        at(30, () -> { mc.options.hideGui = false; glog("FIM necronalimento"); mc.stop(); });
    }

    /** 0.59.1: a cena do segundo anel (não dispara ao entrar no mundo, fecha o menu, sem a mão de primeira pessoa). */
    private static void sceneAnel2() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        waitFor(() -> com.lanterna.client.vida.CenaEmocoes.ativa(), 200);
        at(1, () -> glog("ao entrar: cena ativa=" + com.lanterna.client.vida.CenaEmocoes.ativa() + " segundo=" + com.lanterna.client.ClientVisibleRings.of(mc.player.getId()).segundo()));
        palco(mc);
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            com.lanterna.vida.Emocoes.tag2(sp);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> r.segundoSlot().setStackInSlot(0, net.minecraft.world.item.ItemStack.EMPTY));
        }));
        at(40, () -> { mc.options.hideGui = true; mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)); });
        at(10, () -> server(sp -> {
            var azul = com.lanterna.item.PowerRingItem.create(com.lanterna.corps.BuiltinCorps.BLUE.id(), com.lanterna.corps.BuiltinCorps.BLUE.color(), -1);
            com.lanterna.item.PowerRingItem.setOwner(azul, sp);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> r.segundoSlot().setStackInSlot(0, azul));
        }));
        waitFor(() -> com.lanterna.client.vida.CenaEmocoes.ativa(), 100);
        at(2, () -> glog("cena começou=" + com.lanterna.client.vida.CenaEmocoes.ativa() + " menu=" + (mc.screen == null ? "fechado" : mc.screen.getClass().getSimpleName())));
        at(12, () -> shot("anel2_a"));
        at(20, () -> shot("anel2_b"));
        at(12, () -> shot("anel2_c"));
        at(8, () -> shot("anel2_d"));
        at(25, () -> shot("anel2_e"));
        at(20, () -> shot("anel2_f"));
        at(30, () -> { mc.options.hideGui = false; glog("FIM anel2"); mc.stop(); });
    }

    /** O Respeito dos Ghallos: troca de verdade pela tela de comércio, com o anel laranja. */
    private static void sceneGhallosTroca() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        int[] id = new int[1];
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring orange");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode survival");
            sp.getAbilities().invulnerable = true; sp.onUpdateAbilities();
            var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            d.completed().remove("main_okaara_2"); d.active().remove("main_okaara_2");
            d.reps().put("ghallos", 0);
            com.lanterna.mission.MissionManager.start(sp, "main_okaara_2");
            sp.getInventory().clearContent();
            sp.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLD_INGOT, 64));
            var g = com.lanterna.lore.LoreEntities.typeOf(com.lanterna.lore.entity.Race.GHALLOS).create(sp.serverLevel());
            g.moveTo(sp.getX() + 2, sp.getY(), sp.getZ(), 0, 0); g.setNoAi(true);
            sp.serverLevel().addFreshEntity(g); id[0] = g.getId();
            glog("missao ativa=" + d.isActive("main_okaara_2") + " rep=" + d.rep("ghallos"));
        }));
        at(20, () -> server(sp -> com.lanterna.lore.entity.NpcDialogs.action(sp, id[0], "trade")));
        at(20, () -> glog("tela=" + (mc.screen == null ? "nenhuma" : mc.screen.getClass().getSimpleName())));
        for (int k = 0; k < 3; k++) {
            at(10, () -> { if (mc.player.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu mm) {
                mm.setSelectionHint(0); mm.tryMoveItems(0);
                mc.getConnection().send(new net.minecraft.network.protocol.game.ServerboundSelectTradePacket(0)); } });
            at(10, () -> { var mm = mc.player.containerMenu;
                mc.gameMode.handleInventoryMouseClick(mm.containerId, 2, 0, net.minecraft.world.inventory.ClickType.PICKUP, mc.player);
                mc.gameMode.handleInventoryMouseClick(mm.containerId, -999, 0, net.minecraft.world.inventory.ClickType.PICKUP, mc.player); });
            at(30, () -> server(sp -> { var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
                glog("depois da troca: rep=" + d.rep("ghallos") + " esmeraldas=" + sp.getInventory().countItem(net.minecraft.world.item.Items.EMERALD)
                        + " progresso=" + (d.isActive("main_okaara_2") ? java.util.Arrays.toString(d.active().get("main_okaara_2")) : "concluida=" + d.isDone("main_okaara_2"))); }));
        }
        at(10, () -> { mc.setScreen(null); shot("ghallos_troca"); });
        at(10, () -> server(sp -> { sp.getAbilities().invulnerable = false; sp.onUpdateAbilities();
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode creative"); }));
        at(10, () -> { glog("FIM ghallos"); mc.stop(); });
    }

    /** 0.59.0: as versões de teste (rodar com -Pfase=1, depois com -Pfase=2 no mesmo mundo, depois -Pfase=0 para limpar). */
    private static void sceneFaseTeste() {
        Minecraft mc = Minecraft.getInstance();
        at(60, () -> server(sp -> {
            var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            glog("fase liberada=" + com.lanterna.necron.Fases.LIBERADA + " necron_3 ativa ao entrar=" + d.isActive("necron_3") + " feita=" + d.isDone("necron_3")
                    + " pendentes=" + sp.getPersistentData().getString("lanterna_fase_pendentes"));
            if (com.lanterna.necron.Fases.LIBERADA == 0) { d.active().remove("necron_3"); d.completed().remove("necron_3"); sp.getPersistentData().remove("lanterna_fase_pendentes"); glog("limpo"); return; }
            if (!d.isActive("necron_3")) d.completed().remove("necron_3");
            d.completed().remove("necron_a1");
            com.lanterna.mission.MissionManager.start(sp, "necron_3");
            glog("depois de tentar: necron_3 ativa=" + d.isActive("necron_3") + " feita=" + d.isDone("necron_3") + " pendentes=" + sp.getPersistentData().getString("lanterna_fase_pendentes"));
            com.lanterna.mission.MissionManager.start(sp, "necron_a1");
            glog("necron_a1 (fase 1) ativa=" + d.isActive("necron_a1"));
            d.active().remove("necron_a1");
        }));
        at(20, () -> { mc.options.hideGui = false; shot("fase_aviso"); });
        at(20, () -> { glog("FIM fasetest"); mc.stop(); });
    }

    /** Mede quanto a cidade de um planeta (Korugar) demora para aparecer. */
    private static void sceneCidadeTempo() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        long[] t0 = new long[1];
        at(40, () -> { mc.options.renderDistance().set(10); cmd("gamemode creative"); });
        at(20, () -> { t0[0] = System.currentTimeMillis(); server(sp -> {
            var k = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, com.lanterna.LanternaMod.id("korugar"));
            sp.teleportTo(sp.server.getLevel(k), 0.5, 160, 0.5, 0, 30); sp.getAbilities().flying = true; sp.onUpdateAbilities(); }); });
        waitFor(() -> { if (mc.level == null || !mc.level.dimension().location().getPath().equals("korugar")) return false;
            for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) if (!mc.level.getChunkSource().hasChunk(x, z)) return false;
            return true; }, 20 * 240);
        at(1, () -> glog("TEMPO chunks da cidade de Korugar (9x9) = " + (System.currentTimeMillis() - t0[0]) + " ms"));
        at(60, () -> shot("korugar_tempo"));
        at(10, () -> { glog("FIM cidadetempo"); mc.stop(); });
    }

    /** Mede quanto a Cidade Aurora demora para aparecer (mundo normal novo: -Pmundo=normalN). */
    private static void sceneAuroraTempo() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        long[] t0 = new long[1];
        at(40, () -> { mc.options.renderDistance().set(10); cmd("gamemode creative"); glog("aurora=" + com.lanterna.terra.TerraSite.centro); });
        at(20, () -> { t0[0] = System.currentTimeMillis(); server(sp -> { var c = com.lanterna.terra.TerraSite.centro;
            sp.teleportTo(sp.server.overworld(), c.getX() + 0.5, c.getY() + 30, c.getZ() + 0.5, 0, 30); sp.getAbilities().flying = true; sp.onUpdateAbilities(); }); });
        waitFor(() -> { var c = com.lanterna.terra.TerraSite.centro; if (mc.level == null) return false;
            for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) if (!mc.level.getChunkSource().hasChunk((c.getX() >> 4) + x, (c.getZ() >> 4) + z)) return false;
            return true; }, 20 * 180);
        at(1, () -> glog("TEMPO chunks da cidade (9x9) = " + (System.currentTimeMillis() - t0[0]) + " ms"));
        waitFor(() -> mc.level != null && mc.level.getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, mc.player.getBoundingBox().inflate(80)).size() >= 5, 20 * 120);
        at(1, () -> glog("TEMPO moradores (5+) = " + (System.currentTimeMillis() - t0[0]) + " ms; tick medio " + String.format("%.1f", mc.getSingleplayerServer().getAverageTickTime()) + " ms"));
        at(40, () -> shot("aurora_tempo"));
        // comparação: um lugar longe, só com o terreno do Minecraft
        at(5, () -> { t0[0] = System.currentTimeMillis(); server(sp -> sp.teleportTo(sp.server.overworld(), 3000.5, 140, 3000.5, 0, 30)); });
        waitFor(() -> { if (mc.level == null) return false;
            for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) if (!mc.level.getChunkSource().hasChunk((3000 >> 4) + x, (3000 >> 4) + z)) return false;
            return true; }, 20 * 180);
        at(1, () -> glog("TEMPO chunks de um lugar comum (9x9) = " + (System.currentTimeMillis() - t0[0]) + " ms"));
        at(10, () -> { glog("FIM auroratempo"); mc.stop(); });
    }

    /** 0.58.5: o golpe do Necron visto de lado (para conferir a pegada da foice). */
    private static void sceneNecronLado() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> server(sp -> {
            sp.getAbilities().invulnerable = true; sp.onUpdateAbilities();
            var n = com.lanterna.lore.LoreEntities.NECRON.get().create(sp.serverLevel());
            n.moveTo(0.5, 200, 10.5, 90, 0);
            n.setNoAi(true); n.setInvulnerable(true); n.setYBodyRot(90); n.setYHeadRot(90);
            sp.serverLevel().addFreshEntity(n);
            sp.teleportTo(sp.serverLevel(), 0.5, 200, 0.5, 0, 0);
        }));
        at(20, () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); look(0, -12); });
        at(30, () -> shot("nl_parado"));
        for (int g = 1; g <= 2; g++) {
            int gg = g;
            at(10, () -> server(sp -> sp.serverLevel().getEntitiesOfClass(com.lanterna.necron.NecronEntity.class, sp.getBoundingBox().inflate(30)).forEach(n -> n.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true))));
            for (int k = 1; k <= 8; k++) { int kk = k; at(2, () -> shot("nl_g" + gg + "_" + kk)); }
            at(20, () -> {});
        }
        // andando: o servidor empurra o Necron devagar (sem IA) e a câmera vê as pernas de lado
        for (int k = 0; k < 40; k++) {
            int kk = k;
            at(1, () -> server(sp -> sp.serverLevel().getEntitiesOfClass(com.lanterna.necron.NecronEntity.class, sp.getBoundingBox().inflate(30))
                    .forEach(n -> { n.moveTo(n.getX() - 0.09, n.getY(), n.getZ(), 90, 0); n.setYBodyRot(90); n.setYHeadRot(90); })));
            if (k >= 16 && k % 3 == 0) at(0, () -> shot("nl_andar_" + kk));
        }
        at(30, () -> shot("nl_parado2"));
        at(10, () -> { mc.options.hideGui = false; glog("FIM necronlado"); mc.stop(); });
    }

    /** 0.58.4: as animações novas do Necron (surgir, girar a foice, dois golpes, conjurar, curva). */
    private static void sceneNecronAnim2() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> d.setMorte(0));
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring black");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode survival");
            sp.server.getCommands().performPrefixedCommand(src, "time set noon");
            sp.getAbilities().invulnerable = true; sp.onUpdateAbilities();
        }));
        at(20, () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); look(0, 5); });
        at(5, () -> server(sp -> com.lanterna.morte.Necroforma.ativar(sp, 1f)));
        at(9, () -> shot("n2_surge_1"));
        at(9, () -> shot("n2_surge_2"));
        at(30, () -> shot("n2_parado"));
        // espera o giro da foice (a cada 180 ticks, de 148 a 180)
        at(1, () -> { int falta = Math.floorMod(158 - mc.player.tickCount, 180); glog("esperando o giro: " + falta + " ticks"); ESPERA_GIRO = falta; });
        if (!SCENE.endsWith("b")) {
        waitFor(() -> Math.floorMod(mc.player.tickCount, 180) == 158, 200);
        at(1, () -> shot("n2_giro_1"));
        at(8, () -> shot("n2_giro_2"));
        at(30, () -> {});
        }
        // os dois golpes
        at(5, () -> mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND));
        for (int k = 1; k <= 8; k++) { int kk = k; at(1, () -> shot("n2_g1_" + kk)); }
        at(18, () -> mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND));
        at(4, () -> shot("n2_golpe2_prep"));
        at(3, () -> shot("n2_golpe2_corte"));
        // conjurar
        at(20, () -> com.lanterna.client.construct.CastAnim.receber(new com.lanterna.construct.CastAnimPacket(mc.player.getId(), "ceifa", 0x2C2C34)));
        at(7, () -> shot("n2_conjurar"));
        // a curva
        at(25, () -> { for (int k = 0; k < 1; k++) mc.player.setYRot(mc.player.getYRot()); });
        for (int k = 0; k < 6; k++) at(1, () -> { mc.player.setYRot(mc.player.getYRot() + 14); mc.player.yBodyRot += 14; });
        at(1, () -> shot("n2_curva"));
        at(20, () -> server(sp -> { com.lanterna.morte.Necroforma.encerrar(sp); sp.getAbilities().invulnerable = false; sp.onUpdateAbilities();
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode creative"); }));
        at(10, () -> { mc.options.hideGui = false; glog("FIM necronanim2"); mc.stop(); });
    }
    private static int ESPERA_GIRO;

    private static boolean AJ_DERROTADO;

    /** 0.56.8: ajustes (laser com dois anéis, abas da roda, Lanternas contra os servos). */
    private static void sceneAjustes() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode creative");
            sp.server.getCommands().performPrefixedCommand(src, "time set midnight");
            com.lanterna.vida.Emocoes.tag2(sp);
            var lar = com.lanterna.item.PowerRingItem.create(com.lanterna.corps.BuiltinCorps.ORANGE.id(), com.lanterna.corps.BuiltinCorps.ORANGE.color(), -1);
            com.lanterna.item.PowerRingItem.setOwner(lar, sp);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> r.segundoSlot().setStackInSlot(0, lar));
            sp.connection.teleport(sp.getX(), sp.getY() + 6, sp.getZ(), 0, 25);
            sp.getAbilities().flying = true; sp.onUpdateAbilities();
            sp.getInventory().selected = 8; sp.getInventory().items.set(8, net.minecraft.world.item.ItemStack.EMPTY);
        }));
        at(40, () -> server(sp -> { com.lanterna.construct.Constructs.cast(sp, "laser"); }));
        at(30, () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); });
        at(15, () -> shot("aj_laser_frente"));
        at(5, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        at(15, () -> shot("aj_laser_costas"));
        at(5, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); mc.options.hideGui = false; });
        at(15, () -> shot("aj_laser_1p"));
        at(5, () -> server(sp -> { com.lanterna.construct.Constructs.release(sp, null);
            glog("feixes vivos depois de soltar=" + sp.serverLevel().getEntitiesOfClass(com.lanterna.construct.ConstructEntity.class, sp.getBoundingBox().inflate(60), x -> x.kind() == com.lanterna.construct.ConstructEntity.Kind.BEAM).size()); }));
        at(20, () -> { com.lanterna.client.construct.ConstructWheelScreen.pinned = true; mc.setScreen(new com.lanterna.client.construct.ConstructWheelScreen()); });
        at(20, () -> shot("aj_roda_1"));
        at(5, () -> { if (mc.screen != null) mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_TAB, 0, 0); });
        at(15, () -> shot("aj_roda_2"));
        at(5, () -> { if (mc.screen != null) mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_TAB, 0, 0); com.lanterna.client.construct.ConstructWheelScreen.pinned = false; mc.setScreen(null); });
        // Lanternas NPC durante a guerra contra o Necron
        at(20, () -> server(sp -> {
            var l = sp.serverLevel();
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "gamemode survival");
            AJ_DERROTADO = com.lanterna.necron.BatalhaFinal.derrotado(sp.server);
            com.lanterna.lore.LoreWorldData.get(sp.server).resetSite(com.lanterna.necron.BatalhaFinal.DERROTADO);
            var ver = com.lanterna.especies.LanternaEntity.lanterna(l, com.lanterna.corps.BuiltinCorps.RED, true);
            ver.moveTo(sp.getX() + 3, sp.getY(), sp.getZ(), 0, 0); l.addFreshEntity(ver);
            var amarelo = com.lanterna.especies.LanternaEntity.lanterna(l, com.lanterna.corps.BuiltinCorps.YELLOW, true);
            amarelo.moveTo(sp.getX() - 3, sp.getY(), sp.getZ(), 0, 0); l.addFreshEntity(amarelo);
            var servo = com.lanterna.necron.Cratera.novoServo(l);
            servo.addTag(com.lanterna.necron.Cratera.SERVO);
            servo.moveTo(sp.getX(), sp.getY(), sp.getZ() + 6, 0, 0); l.addFreshEntity(servo);
            glog("ryut partida=" + com.lanterna.necron.SagaNecron.ryutPartida(sp.server) + " necron derrotado=" + com.lanterna.necron.BatalhaFinal.derrotado(sp.server));
            glog("vermelho hostil ao jogador verde=" + ver.hostilA(sp) + " ao amarelo=" + ver.hostilA(amarelo) + " ao servo=" + ver.hostilA(servo));
            glog("amarelo hostil ao jogador=" + amarelo.hostilA(sp) + " ao servo=" + amarelo.hostilA(servo));
            if (servo instanceof com.lanterna.especies.LanternaEntity sl) glog("servo (lanterna negro) hostil ao jogador=" + sl.hostilA(sp));
            ver.addTag("aj_teste"); amarelo.addTag("aj_teste"); servo.addTag("aj_teste");
        }));
        at(100, () -> server(sp -> {
            var l = sp.serverLevel();
            for (var x : l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(30), m -> m.getTags().contains("aj_teste")))
                glog("  " + x.getName().getString() + " alvo=" + (x.getTarget() == null ? "nenhum" : x.getTarget().getName().getString()) + " vida=" + x.getHealth());
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "gamemode creative");
            for (var x : l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(30), m -> m.getTags().contains("aj_teste"))) x.discard();
            if (AJ_DERROTADO) com.lanterna.lore.LoreWorldData.get(sp.server).markSite(com.lanterna.necron.BatalhaFinal.DERROTADO);
        }));
        at(20, () -> { glog("FIM ajustes"); mc.stop(); });
    }

    /** 0.56.7: Capítulo 7 (fendas na Terra, cerco de Aurora, pulsos, Santuário, Embrião). */
    private static void sceneCap7() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        java.util.function.Consumer<String> matar = tag -> server(sp -> {
            for (var m : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(150, 150, 150), x -> x.getTags().contains(tag))) {
                m.invulnerableTime = 0; m.hurt(sp.damageSources().playerAttack(sp), 100000);
            }
        });
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode creative");
            com.lanterna.necron.SagaNecron.zerar(sp);
            var t = com.lanterna.necron.SagaNecron.tag(sp);
            t.putBoolean("dividido", true); t.putString("tropa", "green"); t.putBoolean("fugiu", true);
            com.lanterna.vida.Emocoes.tag2(sp);
            var azul = com.lanterna.item.PowerRingItem.create(com.lanterna.corps.BuiltinCorps.BLUE.id(), com.lanterna.corps.BuiltinCorps.BLUE.color(), -1);
            com.lanterna.item.PowerRingItem.setOwner(azul, sp);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> r.segundoSlot().setStackInSlot(0, azul));
            com.lanterna.necron.Escurece.zerar(sp.server);
            com.lanterna.necron.Cratera.zerarEstagio(sp.server);
            var d = com.lanterna.mission.MissionManager.data(sp);
            for (String m : new String[]{"necron_5", "necron_5b", "necron_5c", "necron_5d", "necron_5e", "necron_5f", "necron_6"}) { d.completed().remove(m); d.active().remove(m); }
            com.lanterna.mission.MissionManager.start(sp, "necron_5");
            glog("aurora=" + com.lanterna.terra.TerraSite.centro + " necron_5 ativa=" + d.isActive("necron_5"));
        }));
        for (int i = 1; i <= 3; i++) {
            int ii = i;
            at(20, () -> server(sp -> { var f = com.lanterna.necron.Escurece.fenda(ii); var l = sp.serverLevel(); l.getChunk(f.getX() >> 4, f.getZ() >> 4);
                sp.teleportTo(l, f.getX() + 14.5, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, f.getX() + 14, f.getZ()) + 2, f.getZ() + 0.5, 90, -35); }));
            at(150, () -> server(sp -> glog("fenda " + ii + ": servos=" + sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(100), x -> x.getTags().contains(com.lanterna.necron.Escurece.FENDA + ":" + ii)).size())));
            if (i == 1) at(5, () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); shot("cap7_fenda"); });
            for (int k = 0; k < 5; k++) { at(5, () -> matar.accept(com.lanterna.necron.Escurece.FENDA + ":" + ii)); at(130, () -> {}); }
            at(5, () -> matar.accept(com.lanterna.necron.Escurece.FENDA + ":" + ii));
            at(20, () -> server(sp -> glog("  fechada=" + com.lanterna.necron.Escurece.fendaFechada(sp.server, ii) + " fonte=" + com.lanterna.fonte.FonteDados.chamado(sp, "necron:fenda_terra_" + ii))));
        }
        at(40, () -> server(sp -> { var d = com.lanterna.mission.MissionManager.data(sp);
            glog("necron_5 feita=" + d.completed().contains("necron_5") + " 5b ativa=" + d.isActive("necron_5b") + " estagio=" + com.lanterna.necron.Cratera.estagio(sp.server));
            com.lanterna.mission.MissionManager.onTalk(sp, "seguranca", "earth"); }));
        at(20, () -> server(sp -> {
            glog("5c ativa=" + com.lanterna.mission.MissionManager.data(sp).isActive("necron_5c"));
            var a = com.lanterna.terra.TerraSite.centro; var l = sp.serverLevel();
            sp.teleportTo(l, a.getX() + 30.5, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, a.getX(), a.getZ()) + 22, a.getZ() + 0.5, 90, 35);
        }));
        at(200, () -> shot("cap7_cerco"));
        for (int k = 0; k < 24; k++) at(60, () -> matar.accept(com.lanterna.necron.Escurece.CERCO + ":aurora"));
        at(20, () -> server(sp -> { var d = com.lanterna.mission.MissionManager.data(sp);
            glog("5c feita=" + d.completed().contains("necron_5c") + " 5d ativa=" + d.isActive("necron_5d") + " estagio=" + com.lanterna.necron.Cratera.estagio(sp.server));
            com.lanterna.mission.MissionManager.onTalk(sp, "cientista", "earth"); }));
        for (int i = 1; i <= 3; i++) {
            int ii = i;
            at(20, () -> server(sp -> { var b = com.lanterna.necron.Escurece.pulso(ii); var l = sp.serverLevel(); l.getChunk(b.getX() >> 4, b.getZ() >> 4);
                sp.teleportTo(l, b.getX() + 2.5, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.getX() + 2, b.getZ()) + 0.2, b.getZ() + 0.5, 90, 30); }));
            if (i == 1) at(40, () -> server(sp -> sp.connection.teleport(sp.getX() + 5, sp.getY() + 3, sp.getZ(), 90, 30)));
            if (i == 1) at(10, () -> shot("cap7_pulso"));
            if (i == 1) at(5, () -> server(sp -> sp.connection.teleport(sp.getX() - 5, sp.getY() - 3, sp.getZ(), 90, 30)));
            at(130, () -> server(sp -> glog("pulso " + ii + "=" + com.lanterna.fonte.FonteDados.chamado(sp, "necron:pulso_" + ii))));
        }
        at(20, () -> server(sp -> { var b = com.lanterna.necron.Escurece.santuario(); sp.connection.teleport(b.getX() + 30.5, 150, b.getZ() + 0.5, 90, 40); }));
        at(80, () -> server(sp -> {
            var c = com.lanterna.necron.Escurece.camara(sp.server);
            glog("camara=" + c);
            if (c != null) sp.connection.teleport(c.getX() + 5.5, c.getY() - 4, c.getZ() + 0.5, 90, -5);
        }));
        at(40, () -> server(sp -> glog("santuario=" + com.lanterna.fonte.FonteDados.chamado(sp, "necron:santuario") + " 5f ativa=" + com.lanterna.mission.MissionManager.data(sp).isActive("necron_5f"))));
        at(20, () -> shot("cap7_embriao"));
        at(100, () -> shot("cap7_embriao_cerco"));
        for (int k = 0; k < 22; k++) at(60, () -> matar.accept(com.lanterna.necron.Escurece.CERCO + ":embriao"));
        at(40, () -> server(sp -> { var d = com.lanterna.mission.MissionManager.data(sp);
            glog("5f feita=" + d.completed().contains("necron_5f") + " estagio=" + com.lanterna.necron.Cratera.estagio(sp.server) + " necron_6 ativa=" + d.isActive("necron_6")); }));
        at(20, () -> { glog("FIM cap7"); mc.stop(); });
    }

    /** 0.56.6: Capítulo 6 (as ruínas da Tropa Violeta caída: escombros, Carcereiro, núcleo). */
    private static void sceneCap6() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        final com.lanterna.lore.PlanetLore[] VI = {null};
        for (var x : com.lanterna.lore.PlanetLore.values()) if (x.corps.id().getPath().equals("violet")) VI[0] = x;
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode creative");
            com.lanterna.necron.SagaNecron.zerar(sp);
            var t = com.lanterna.necron.SagaNecron.tag(sp);
            t.putBoolean("dividido", true); t.putString("tropa", "green"); t.putBoolean("fugiu", true);
            com.lanterna.vida.Emocoes.tag2(sp);
            var azul = com.lanterna.item.PowerRingItem.create(com.lanterna.corps.BuiltinCorps.BLUE.id(), com.lanterna.corps.BuiltinCorps.BLUE.color(), -1);
            com.lanterna.item.PowerRingItem.setOwner(azul, sp);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> r.segundoSlot().setStackInSlot(0, azul));
            for (int sl = 9; sl < 36; sl++) sp.getInventory().items.set(sl, net.minecraft.world.item.ItemStack.EMPTY);
            com.lanterna.necron.Ruinas.zerar(sp.server, VI[0]);
            if (!com.lanterna.necron.Queda.caida(sp.server, VI[0])) com.lanterna.necron.Queda.cair(sp.server, VI[0]);
            var d = com.lanterna.mission.MissionManager.data(sp);
            d.completed().remove("necron_q_violet"); d.active().remove("necron_q_violet");
            com.lanterna.mission.MissionManager.start(sp, "necron_q_violet");
            var lv = sp.server.getLevel(com.lanterna.space.SpaceBodies.byId(VI[0].planet).dimension());
            var h = com.lanterna.lore.PlanetLore.HUB;
            sp.teleportTo(lv, h.getX() + 0.5, 150, h.getZ() + 0.5, 0, 30);
            glog("missao ativa=" + d.isActive("necron_q_violet") + " planeta=" + VI[0].planet);
        }));
        at(400, () -> server(sp -> glog("pronta=" + com.lanterna.necron.Queda.pronta(sp.server, VI[0]))));
        for (int i = 1; i <= 3; i++) {
            int ii = i;
            at(20, () -> server(sp -> { var b = com.lanterna.necron.Ruinas.ponto(ii); sp.connection.teleport(b.getX() + 8.5, 140, b.getZ() + 0.5, 90, 40); }));
            at(60, () -> server(sp -> {
                var l = sp.serverLevel();
                var c = com.lanterna.necron.Ruinas.centro(l, VI[0], ii);
                var fer = l.getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, new net.minecraft.world.phys.AABB(c).inflate(5), x -> x.getTags().contains(com.lanterna.necron.Ruinas.CAIDO + ":" + ii));
                glog("monte " + ii + ": centro=" + c + " ferido=" + fer.size() + (fer.isEmpty() ? "" : " pose=" + fer.get(0).getPose()));
                sp.connection.teleport(c.getX() + 6.5, c.getY() + 3, c.getZ() + 0.5, 90, 25);
            }));
            if (i == 1) at(10, () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); shot("cap6_monte"); });
            at(10, () -> server(sp -> {
                var l = sp.serverLevel();
                var c = com.lanterna.necron.Ruinas.centro(l, VI[0], ii);
                var m = new java.util.ArrayList<>(com.lanterna.necron.Ruinas.monte(c));
                m.sort((a, b) -> b.getY() - a.getY());
                for (int k = 0; k < m.size() * 6 / 10; k++) l.setBlock(m.get(k), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }));
            at(25, () -> server(sp -> glog("  60%: servos perto=" + sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(20), com.lanterna.necron.Cratera::servo).size())));
            if (i == 1) at(1, () -> server(sp -> { var c = com.lanterna.necron.Ruinas.centro(sp.serverLevel(), VI[0], ii); sp.connection.teleport(c.getX() + 0.5, c.getY() + 4.5, c.getZ() + 3.5, 180, 55); }));
            if (i == 1) at(6, () -> shot("cap6_ferido"));
            at(10, () -> server(sp -> {
                var l = sp.serverLevel();
                var c = com.lanterna.necron.Ruinas.centro(l, VI[0], ii);
                for (var q : com.lanterna.necron.Ruinas.monte(c)) l.setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                for (var mb : l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(40), com.lanterna.necron.Cratera::servo)) mb.discard();
            }));
            if (i == 1) at(25, () -> shot("cap6_solto"));
            at(30, () -> server(sp -> glog("  livre=" + com.lanterna.fonte.FonteDados.chamado(sp, "necron:caido_violet_" + ii))));
        }
        at(20, () -> server(sp -> { var h = com.lanterna.lore.PlanetLore.HUB; sp.connection.teleport(h.getX() + 30.5, sp.serverLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, h.getX() + 30, h.getZ()) + 3, h.getZ() + 0.5, 90, 10); }));
        at(80, () -> server(sp -> {
            var cs = sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(100, 200, 100), x -> x.getTags().contains(com.lanterna.necron.Ruinas.CARC));
            glog("carcereiro=" + cs.size() + (cs.isEmpty() ? "" : " vida=" + cs.get(0).getHealth() + "/" + cs.get(0).getMaxHealth()));
            if (!cs.isEmpty()) { var c = cs.get(0); sp.connection.teleport(c.getX() + 7, c.getY() + 2, c.getZ(), 90, 12); }
        }));
        at(20, () -> shot("cap6_carcereiro"));
        at(10, () -> server(sp -> {
            for (var c : sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(100, 200, 100), x -> x.getTags().contains(com.lanterna.necron.Ruinas.CARC))) {
                c.invulnerableTime = 0; c.hurt(sp.damageSources().playerAttack(sp), 300);
                glog("  depois de 300: vida=" + c.getHealth());
                c.invulnerableTime = 0; c.hurt(sp.damageSources().playerAttack(sp), 100000);
            }
        }));
        at(30, () -> server(sp -> {
            glog("guardiao=" + com.lanterna.fonte.FonteDados.chamado(sp, "necron:guardiao_violet"));
            var its = sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, sp.getBoundingBox().inflate(100, 200, 100), x -> x.getItem().is(com.lanterna.lore.LoreItems.NUCLEO_BATERIA.get()));
            glog("nucleos no chao=" + its.size());
            for (var it : its) { sp.getInventory().add(it.getItem().copy()); it.discard(); }
            var oa = sp.server.getLevel(com.lanterna.space.SpaceBodies.byId("oa").dimension());
            var h = com.lanterna.lore.PlanetLore.HUB;
            sp.teleportTo(oa, h.getX() + 8.5, oa.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, h.getX() + 8, h.getZ()) + 2, h.getZ() + 0.5, 0, 0);
        }));
        at(80, () -> server(sp -> {
            var d = com.lanterna.mission.MissionManager.data(sp);
            glog("nucleo=" + com.lanterna.fonte.FonteDados.chamado(sp, "necron:nucleo_violet") + " guardado=" + com.lanterna.necron.Ruinas.nucleoGuardado(sp.server, "violet")
                    + " missao feita=" + d.completed().contains("necron_q_violet"));
        }));
        at(20, () -> { glog("FIM cap6"); mc.stop(); });
    }

    /** 0.56.4: Capítulo 4 (as três âncoras da Morte antes da defesa). */
    private static void sceneCap4() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode creative");
            com.lanterna.necron.SagaNecron.zerar(sp);
            var t = com.lanterna.necron.SagaNecron.tag(sp);
            t.putBoolean("dividido", true); t.putString("tropa", "green"); t.putBoolean("fugiu", true);
            com.lanterna.necron.Ancoras.zerar(sp.server, com.lanterna.lore.PlanetLore.OA);
            com.lanterna.necron.Defesa.zerar(sp.server, com.lanterna.lore.PlanetLore.OA);
            com.lanterna.necron.Defesa.abrirFenda(sp.serverLevel(), com.lanterna.corps.BuiltinCorps.GREEN);
            var d = com.lanterna.mission.MissionManager.data(sp);
            for (String m : new String[]{"necron_4a_green", "necron_4_green"}) { d.completed().remove(m); d.active().remove(m); }
            d.completed().add("necron_3d");
            var oa = sp.server.getLevel(com.lanterna.space.SpaceBodies.byId("oa").dimension());
            var h = com.lanterna.lore.PlanetLore.HUB;
            sp.teleportTo(oa, h.getX() + 0.5, 100, h.getZ() + 0.5, 0, 0);
        }));
        at(60, () -> server(sp -> glog("ancoras ativa=" + com.lanterna.mission.MissionManager.data(sp).isActive("necron_4a_green"))));
        for (int i = 1; i <= 3; i++) {
            int ii = i;
            at(20, () -> server(sp -> { var b = com.lanterna.necron.Ancoras.posicao(ii); sp.connection.teleport(b.getX() + 14.5, 110, b.getZ() + 0.5, 90, 30); }));
            at(100, () -> server(sp -> {
                var b = com.lanterna.necron.Ancoras.posicao(ii);
                int y = sp.serverLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.getX() + 4, b.getZ() + 4);
                var n = new net.minecraft.core.BlockPos(b.getX(), y + 6, b.getZ());
                var guardas = sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(80), m -> m.getTags().contains("lanterna_guarda_ancora:oa:" + ii));
                glog("ancora " + ii + ": nucleo=" + sp.serverLevel().getBlockState(n).getBlock() + " guardas=" + guardas.size());
                if (ii == 1) { sp.connection.teleport(n.getX() + 8.5, n.getY(), n.getZ() + 0.5, 90, 10); }
                sp.gameMode.destroyBlock(n);
                glog("  com guardas vivos, o nucleo continua: " + sp.serverLevel().getBlockState(n).getBlock());
                for (var m : guardas) { m.invulnerableTime = 0; m.hurt(sp.damageSources().playerAttack(sp), 10000); }
            }));
            if (i == 1) at(10, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); shot("cap4_ancora"); });
            if (i == 2) at(1, () -> server(sp -> { var b = com.lanterna.necron.Ancoras.posicao(2); sp.connection.teleport(b.getX() + 10.5, sp.getY() + 2, b.getZ() + 0.5, 90, 15); }));
            if (i == 2) at(10, () -> shot("cap4_ancora2"));
            at(30, () -> server(sp -> {
                var b = com.lanterna.necron.Ancoras.posicao(ii);
                int y = sp.serverLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.getX() + 4, b.getZ() + 4);
                var n = new net.minecraft.core.BlockPos(b.getX(), y + 6, b.getZ());
                sp.gameMode.destroyBlock(n);
                glog("  sem guardas: destruida=" + com.lanterna.necron.Ancoras.destruida(sp.server, com.lanterna.lore.PlanetLore.OA, ii)
                        + " objetivo=" + com.lanterna.fonte.FonteDados.chamado(sp, "necron:ancora_" + ii));
            }));
        }
        at(60, () -> server(sp -> {
            var d = com.lanterna.mission.MissionManager.data(sp);
            glog("ancoras feita=" + d.completed().contains("necron_4a_green") + " defesa ativa=" + d.isActive("necron_4_green"));
        }));
        at(20, () -> { glog("FIM cap4"); mc.stop(); });
    }

    /** 0.56.3: Capítulo 3 (o treino, o duelo com o Mestre e a primeira fenda na Terra) e os sons de fala. */
    private static void sceneCap3() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> {
            com.lanterna.client.voz.Falas.falar("necron.lanterna.mestre_1", "lanterna");
            server(sp -> {
                var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
                sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
                sp.server.getCommands().performPrefixedCommand(src, "gamemode creative");
                com.lanterna.necron.SagaNecron.zerar(sp);
                var t = com.lanterna.necron.SagaNecron.tag(sp);
                t.putBoolean("dividido", true); t.putString("tropa", "green"); t.putBoolean("fugiu", true);
                com.lanterna.vida.Emocoes.tag2(sp);
                var azul = com.lanterna.item.PowerRingItem.create(com.lanterna.corps.BuiltinCorps.BLUE.id(), com.lanterna.corps.BuiltinCorps.BLUE.color(), -1);
                com.lanterna.item.PowerRingItem.setOwner(azul, sp);
                com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> r.segundoSlot().setStackInSlot(0, azul));
                var d = com.lanterna.mission.MissionManager.data(sp);
                for (String m : new String[]{"necron_3b_green", "necron_3c_green", "necron_3d", "necron_4_green"}) { d.completed().remove(m); d.active().remove(m); }
                d.completed().add("necron_3");
                var oa = sp.server.getLevel(com.lanterna.space.SpaceBodies.byId("oa").dimension());
                var h = com.lanterna.lore.PlanetLore.HUB;
                sp.teleportTo(oa, h.getX() + 0.5, 90, h.getZ() + 20.5, 180, 0);
            });
        });
        at(80, () -> server(sp -> {
            var d = com.lanterna.mission.MissionManager.data(sp);
            glog("treino ativo=" + d.isActive("necron_3b_green"));
            for (int i = 0; i < 6; i++) com.lanterna.mission.MissionManager.onConstruct(sp, "parede");
            var apoio = java.util.Arrays.stream(com.lanterna.construct.ConstructType.values()).filter(x -> "blue".equals(x.corps)).findFirst().orElse(null);
            if (apoio != null) com.lanterna.necron.Treino.construto(sp, apoio);
            for (int i = 0; i < 4; i++) com.lanterna.mission.MissionManager.onDummy(sp);
        }));
        at(40, () -> server(sp -> {
            var d = com.lanterna.mission.MissionManager.data(sp);
            glog("treino feito=" + d.completed().contains("necron_3b_green") + " duelo ativo=" + d.isActive("necron_3c_green"));
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "gamemode survival");
            var h = com.lanterna.lore.PlanetLore.HUB;
            int y = sp.serverLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, h.getX(), h.getZ() + 22);
            sp.connection.teleport(h.getX() + 0.5, y, h.getZ() + 22.5, 180, 0);
        }));
        at(60, () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); });
        at(20, () -> { shot("cap3_duelo"); server(sp -> {
            var m = sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(30), x -> x.getTags().contains(com.lanterna.necron.Treino.MESTRE)).stream().findFirst().orElse(null);
            glog("mestre=" + (m != null) + " vida jogador=" + sp.getHealth());
            if (m != null) { m.invulnerableTime = 0; m.hurt(sp.damageSources().playerAttack(sp), 10000); }
        }); });
        at(30, () -> server(sp -> {
            var d = com.lanterna.mission.MissionManager.data(sp);
            glog("duelo feito=" + d.completed().contains("necron_3c_green") + " fenda ativa=" + d.isActive("necron_3d"));
            var f = com.lanterna.necron.Treino.fendaPequena(sp.server.overworld());
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "gamemode creative");
            sp.teleportTo(sp.server.overworld(), f.getX() + 0.5, f.getY() - 10, f.getZ() + 18.5, 180, -25);
        }));
        for (int k = 0; k < 14; k++) {
            int kk = k;
            at(70, () -> server(sp -> {
                if (kk == 3) shot("cap3_fenda");
                for (var m : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(70),
                        x -> x.getTags().contains(com.lanterna.necron.Treino.PRIMEIRA))) { m.invulnerableTime = 0; m.hurt(sp.damageSources().playerAttack(sp), 10000); }
            }));
        }
        at(40, () -> server(sp -> {
            var d = com.lanterna.mission.MissionManager.data(sp);
            glog("primeira fenda: mortos=" + com.lanterna.fonte.FonteDados.chamado(sp, "necron:primeira") + " feita=" + d.completed().contains("necron_3d")
                    + " defesa da tropa ativa=" + d.isActive("necron_4_green"));
        }));
        at(20, () -> { glog("FIM cap3"); mc.stop(); });
    }

    /** 0.56.2: Capítulo 2 na Vila Aurora (Rui, os quatro resgates, a Dra. Lívia e o rastro do cometa). */
    private static void sceneAuroraNecron() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode creative");
            com.lanterna.necron.SagaNecron.zerar(sp);
            var t = com.lanterna.necron.SagaNecron.tag(sp);
            t.putBoolean("dividido", true); t.putString("tropa", "green");
            com.lanterna.necron.SagaNecron.partirRyut(sp.server);
            var d = com.lanterna.mission.MissionManager.data(sp);
            for (String m : new String[]{"necron_a1", "necron_a2", "necron_a3", "necron_a4", "necron_1"}) { d.completed().remove(m); d.active().remove(m); }
            com.lanterna.mission.MissionManager.start(sp, "necron_a1");
            glog("aurora=" + com.lanterna.terra.TerraSite.centro + " cratera=" + com.lanterna.necron.MissoesNecron.centro + " a1 ativa=" + d.isActive("necron_a1"));
            com.lanterna.mission.MissionManager.onTalk(sp, "seguranca", "earth");
            glog("depois do Rui: a2 ativa=" + d.isActive("necron_a2"));
            var c = com.lanterna.terra.TerraSite.centro;
            sp.teleportTo(sp.server.overworld(), c.getX() + 0.5, c.getY() + 40, c.getZ() + 0.5, 0, 30);
        }));
        // limpa o que sobrou de testes anteriores (o cerco nasce de novo, sem repetir)
        at(80, () -> server(sp -> {
            var area = sp.getBoundingBox().inflate(200, 300, 200);
            for (var v : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, area,
                    m -> m.getTags().contains(com.lanterna.necron.Aurora.REFEM) || m.getTags().contains(com.lanterna.necron.Aurora.CERCO))) v.discard();
        }));
        at(160, () -> server(sp -> glog("presos=" + sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, sp.getBoundingBox().inflate(150, 200, 150),
                v -> v.getTags().contains(com.lanterna.necron.Aurora.REFEM)).size()
                + " cerco=" + sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(150, 200, 150), m -> m.getTags().contains(com.lanterna.necron.Aurora.CERCO)).size())));
        for (int i = 1; i <= 4; i++) {
            int ii = i;
            for (int tent = 0; tent < 3; tent++) {
                at(10, () -> server(sp -> {
                    if (com.lanterna.fonte.FonteDados.chamado(sp, "necron:resgate_" + ii) >= 1) return;
                    var v = sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, sp.getBoundingBox().inflate(150, 200, 150),
                            x -> x.getTags().contains(com.lanterna.necron.Aurora.REFEM + ":" + sp.getUUID() + ":" + ii)).stream().findFirst().orElse(null);
                    if (v == null) { glog("morador " + ii + " nao achado"); return; }
                    if (v.isNoGravity()) return;   // já voando
                    sp.connection.teleport(v.getX() + 2.5, v.getY(), v.getZ(), 90, 10);
                    sp.interactOn(v, net.minecraft.world.InteractionHand.MAIN_HAND);
                }));
                if (ii == 1 && tent == 0) at(30, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); shot("aurora_resgate"); });
                at(70, () -> {});
            }
        }
        at(100, () -> {});
        at(20, () -> server(sp -> {
            var d = com.lanterna.mission.MissionManager.data(sp);
            glog("resgates: a2 feita=" + d.completed().contains("necron_a2") + " a3 ativa=" + d.isActive("necron_a3"));
            com.lanterna.mission.MissionManager.onTalk(sp, "cientista", "earth");
            glog("depois da Livia: a4 ativa=" + d.isActive("necron_a4"));
        }));
        for (int i = 1; i <= 3; i++) {
            int ii = i;
            at(20, () -> server(sp -> {
                var m = com.lanterna.necron.Aurora.marca(ii);
                sp.server.overworld().getChunk(m.getX() >> 4, m.getZ() >> 4);
                int y = sp.server.overworld().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, m.getX(), m.getZ());
                sp.connection.teleport(m.getX() + 3.5, y + 1, m.getZ() + 0.5, 90, 20);
            }));
            if (i == 1) at(40, () -> shot("aurora_marca"));
            at(i == 1 ? 60 : 100, () -> {});
        }
        at(20, () -> server(sp -> {
            var d = com.lanterna.mission.MissionManager.data(sp);
            glog("rastro: a4 feita=" + d.completed().contains("necron_a4") + " necron_1 ativa=" + d.isActive("necron_1"));
        }));
        at(20, () -> { glog("FIM aurora"); mc.stop(); });
    }

    /** 0.56.1: o nível cai para 90 na divisão; o servo fere um nível 150 de verdade. */
    private static void sceneNivel() {
        Minecraft mc = Minecraft.getInstance();
        palco(mc);
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "gamemode survival");
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> d.setXp(com.lanterna.tropa.Nivel.total(150)));
            com.lanterna.tropa.Nivel.aplicar(sp);
            sp.setHealth(sp.getMaxHealth());
            glog("antes: nivel=" + com.lanterna.tropa.Nivel.nivel(sp) + " vida max=" + sp.getMaxHealth() + " xp 150->250=" + (com.lanterna.tropa.Nivel.total(250) - com.lanterna.tropa.Nivel.total(150))
                    + " xp 50->150=" + (com.lanterna.tropa.Nivel.total(150) - com.lanterna.tropa.Nivel.total(50)));
            var m = com.lanterna.necron.Cratera.novoServo(sp.serverLevel());
            m.moveTo(sp.getX() + 2, sp.getY(), sp.getZ(), 0, 0);
            m.addTag(com.lanterna.necron.Cratera.SERVO);
            sp.serverLevel().addFreshEntity(m);
            float v0 = sp.getHealth();
            sp.invulnerableTime = 0;
            sp.hurt(sp.damageSources().mobAttack(m), 3);
            glog("nivel 150: servo tirou " + (v0 - sp.getHealth()) + " de " + sp.getMaxHealth());
            m.discard();
            com.lanterna.tropa.Nivel.limitar(sp, 90);
            sp.setHealth(sp.getMaxHealth());
            glog("depois da divisao: nivel=" + com.lanterna.tropa.Nivel.nivel(sp) + " vida max=" + sp.getMaxHealth());
        }));
        at(20, () -> { glog("FIM nivel"); mc.stop(); });
    }

    /** 0.56.0: a Terra Escurece (uma etapa) e a batalha final contra o Necron (quatro fases e a vitória). */
    private static void sceneFinal() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            var t = com.lanterna.necron.SagaNecron.tag(sp);
            t.putBoolean("dividido", true); t.putString("tropa", "green"); t.putBoolean("fugiu", true);
            com.lanterna.necron.BatalhaFinal.zerar(sp.server);
            com.lanterna.necron.Cratera.zerarEstagio(sp.server);
            com.lanterna.necron.SagaNecron.partirRyut(sp.server);
            com.lanterna.vida.Emocoes.tag2(sp);
            var azul = com.lanterna.item.PowerRingItem.create(com.lanterna.corps.BuiltinCorps.BLUE.id(), com.lanterna.corps.BuiltinCorps.BLUE.color(), -1);
            com.lanterna.item.PowerRingItem.setOwner(azul, sp);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> r.segundoSlot().setStackInSlot(0, azul));
            var d = com.lanterna.mission.MissionManager.data(sp);
            d.completed().remove("necron_5"); d.completed().remove("necron_6"); d.completed().remove("necron_7");
            com.lanterna.fonte.FonteDados.chamado(sp, "necron:vitoria", 0);
            com.lanterna.mission.MissionManager.start(sp, "necron_5");
        }));
        waitFor(() -> { var s = mc.getSingleplayerServer(); return s != null && com.lanterna.necron.Cratera.pronta(s); }, 20 * 120);
        // uma etapa da Terra Escurece
        at(10, () -> server(sp -> { com.lanterna.necron.TerraEscurece.avancar(sp, 1); glog("estagio=" + com.lanterna.necron.Cratera.estagio(sp.server) + " raio=" + com.lanterna.necron.Cratera.raioAtual); }));
        waitFor(() -> { var s = mc.getSingleplayerServer(); return s != null && com.lanterna.necron.Cratera.pronta(s); }, 20 * 120);
        at(5, () -> server(sp -> {
            glog("terra morta cresceu: pronta=" + com.lanterna.necron.Cratera.pronta(sp.server));
            var c = com.lanterna.necron.Cratera.centro(sp.server);
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "gamemode creative");
            sp.teleportTo(sp.serverLevel(), c.getX() + 0.5, c.getY() + 90, c.getZ() + 200.5, 180, 25);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); });
        }));
        at(160, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); });
        at(40, () -> shot("terra_escurece"));
        // a batalha final
        at(5, () -> server(sp -> {
            for (int e = 2; e <= 3; e++) { com.lanterna.necron.Cratera.crescer(sp.server, e); }
            com.lanterna.fonte.FonteDados.chamado(sp, "necron:terra", 1);
            com.lanterna.mission.MissionManager.start(sp, "necron_6");
            var n = com.lanterna.necron.Cratera.lugarDoNecron(com.lanterna.necron.Cratera.centro(sp.server));
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "gamemode survival");
            sp.teleportTo(sp.serverLevel(), n.getX() + 0.5, n.getY() - 1, n.getZ() - 14.5, 0, -5);
        }));
        waitFor(com.lanterna.necron.BatalhaFinal::ativa, 20 * 30);
        at(1, () -> { mc.options.hideGui = false; glog("batalha ativa=" + com.lanterna.necron.BatalhaFinal.ativa()); });
        // 1.0.2: um segundo jogador no mundo (multiplayer): um perto lutando e outro (o mesmo) depois morto/longe
        if (System.getProperty("lanterna.autotest.cor", "").contains("amigo")) at(2, () -> server(sp -> {
            var l = sp.serverLevel();
            var amigo = net.minecraftforge.common.util.FakePlayerFactory.get(l, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("amigo".getBytes()), "Amigo"));
            amigo.moveTo(sp.getX() + 3, sp.getY(), sp.getZ(), 0, 0);
            l.addNewPlayer(amigo);
            glog("amigo no mundo: jogadores=" + l.players().size());
        }));
        at(50, () -> { shot("final_aliados"); server(sp -> glog("aliados=" + sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(60), x -> x.getTags().contains(com.lanterna.necron.BatalhaFinal.ALIADO)).size())); });
        for (int f = 1; f <= 4; f++) {
            int ff = f;
            at(90, () -> { shot("final_fase" + ff); server(sp -> {
                var n = sp.serverLevel().getEntitiesOfClass(com.lanterna.necron.NecronEntity.class, sp.getBoundingBox().inflate(60)).stream().findFirst().orElse(null);
                if (n == null) { glog("sem necron"); return; }
                glog("fase " + ff + ": necron vida=" + (int) n.getHealth() + "/" + (int) n.getMaxHealth() + " jogador vida=" + sp.getHealth());
                sp.setHealth(sp.getMaxHealth());
                n.invulnerableTime = 0;
                if (ff < 4) n.hurt(sp.damageSources().playerAttack(sp), 160);
            }); });
            at(70, () -> {});
        }
        at(20, () -> server(sp -> {
            var n = sp.serverLevel().getEntitiesOfClass(com.lanterna.necron.NecronEntity.class, sp.getBoundingBox().inflate(60)).stream().findFirst().orElse(null);
            if (n != null) { n.invulnerableTime = 0; n.hurt(sp.damageSources().playerAttack(sp), 1000); }
        }));
        at(5, () -> server(sp -> { for (var q : sp.serverLevel().players()) if (q != sp) { q.setHealth(0); glog("o amigo caiu antes da vitória"); } }));
        at(40, () -> { shot("final_vitoria"); server(sp -> {
            var d = com.lanterna.mission.MissionManager.data(sp);
            glog("vitoria: derrotado=" + com.lanterna.necron.BatalhaFinal.derrotado(sp.server) + " ativa=" + com.lanterna.necron.BatalhaFinal.ativa()
                    + " necron_6 feita=" + d.completed().contains("necron_6") + " necron_7 ativa=" + d.active().containsKey("necron_7"));
        }); });
        at(260, () -> { shot("final_depois_cena"); glog("cutscene da queda terminou sem erro"); });
        at(20, () -> { glog("FIM final"); mc.stop(); });
    }

    /** 0.55.1: uma Tropa caída (Zamaron) vista de perto. */
    private static void sceneQueda() {
        Minecraft mc = Minecraft.getInstance();
        palco(mc);
        at(20, () -> server(sp -> {
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "gamemode creative");
            com.lanterna.necron.Queda.zerar(sp.server, com.lanterna.lore.PlanetLore.ZAMARON);
            com.lanterna.necron.Queda.cair(sp.server, com.lanterna.lore.PlanetLore.ZAMARON);
        }));
        at(400, () -> server(sp -> {
            var z = sp.server.getLevel(com.lanterna.space.SpaceBodies.byId("zamaron").dimension());
            var h = com.lanterna.lore.PlanetLore.HUB;
            sp.teleportTo(z, h.getX() + 22.5, 95, h.getZ() + 28.5, 140, 18);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); });
        }));
        at(200, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); mc.options.hideGui = true; });
        at(40, () -> shot("zamaron_caida2"));
        at(20, () -> { glog("FIM queda"); mc.stop(); });
    }

    /** 0.55.1: o primeiro pedido de ajuda (Tropa Vermelha), a queda de Zamaron e Zamaron caída. */
    private static void scenePedidos() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode creative");
            var t = com.lanterna.necron.SagaNecron.tag(sp);
            t.putBoolean("dividido", true); t.putString("tropa", "green"); t.putBoolean("fugiu", true);
            com.lanterna.necron.Pedidos.zerar(sp);
            for (var pl : com.lanterna.lore.PlanetLore.values()) { com.lanterna.necron.Queda.zerar(sp.server, pl); com.lanterna.necron.Defesa.zerar(sp.server, pl); }
            var d = com.lanterna.mission.MissionManager.data(sp);
            d.completed().add("necron_3"); d.completed().add("necron_4_green");
            d.completed().remove("necron_4_red"); d.active().remove("necron_4_red");
            glog("sequencia=" + com.lanterna.necron.Pedidos.sequencia("green"));
            var oa = sp.server.getLevel(com.lanterna.space.SpaceBodies.byId("oa").dimension());
            var h = com.lanterna.lore.PlanetLore.HUB;
            sp.teleportTo(oa, h.getX() + 0.5, 90, h.getZ() + 30.5, 180, 0);
        }));
        waitFor(com.lanterna.client.necron.CenaPedido::ativa, 20 * 40);
        at(1, () -> mc.options.hideGui = false);
        at(40, () -> shot("pedido_chega"));
        at(110, () -> shot("pedido_fala"));
        waitFor(() -> !com.lanterna.client.necron.CenaPedido.ativa(), 20 * 30);
        at(20, () -> server(sp -> {
            var d = com.lanterna.mission.MissionManager.data(sp);
            glog("depois do pedido: necron_4_red ativa=" + d.active().containsKey("necron_4_red")
                    + " fenda ysmault=" + com.lanterna.necron.Defesa.fendaAberta(sp.server, com.lanterna.lore.PlanetLore.YSMAULT));
            // a defesa de Ysmault vencida (simulada)
            com.lanterna.fonte.FonteDados.chamado(sp, "necron:defesa_red", 1);
            com.lanterna.necron.Pedidos.defendeu(sp, com.lanterna.lore.PlanetLore.YSMAULT);
        }));
        waitFor(() -> mc.screen instanceof com.lanterna.client.necron.CinemaQueda, 20 * 40);
        at(60, () -> shot("queda_1"));
        at(70, () -> shot("queda_2"));
        waitFor(() -> !(mc.screen instanceof com.lanterna.client.necron.CinemaQueda), 20 * 20);
        at(20, () -> server(sp -> glog("zamaron caida=" + com.lanterna.necron.Queda.caida(sp.server, com.lanterna.lore.PlanetLore.ZAMARON)
                + " etapa=" + com.lanterna.necron.SagaNecron.tag(sp).getCompound("pedidos").getInt("etapa"))));
        at(400, () -> server(sp -> {
            var z = sp.server.getLevel(com.lanterna.space.SpaceBodies.byId("zamaron").dimension());
            var h = com.lanterna.lore.PlanetLore.HUB;
            sp.teleportTo(z, h.getX() + 30.5, 110, h.getZ() + 40.5, 145, 25);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); });
        }));
        at(200, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); });
        at(60, () -> shot("zamaron_caida"));
        at(20, () -> { glog("FIM pedidos"); mc.stop(); });
    }

    /** 0.55.0: a defesa da Bateria Central da Tropa (três ondas caindo da fenda). */
    private static void sceneDefesa() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            var t = com.lanterna.necron.SagaNecron.tag(sp);
            t.putBoolean("dividido", true); t.putString("tropa", "green"); t.putBoolean("fugiu", true);
            com.lanterna.necron.Defesa.zerar(sp.server, com.lanterna.lore.PlanetLore.OA);
            com.lanterna.necron.Defesa.abrirFenda(sp.serverLevel(), com.lanterna.corps.BuiltinCorps.GREEN);
            var d = com.lanterna.mission.MissionManager.data(sp);
            d.completed().add("necron_3");
            d.completed().remove("necron_4_green");
            com.lanterna.fonte.FonteDados.chamado(sp, "necron:defesa_green", 0);
            com.lanterna.mission.MissionManager.start(sp, "necron_4_green");
            com.lanterna.vida.Emocoes.tag2(sp);
            var azul = com.lanterna.item.PowerRingItem.create(com.lanterna.corps.BuiltinCorps.BLUE.id(), com.lanterna.corps.BuiltinCorps.BLUE.color(), -1);
            com.lanterna.item.PowerRingItem.setOwner(azul, sp);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> r.segundoSlot().setStackInSlot(0, azul));
            var oa = sp.server.getLevel(com.lanterna.space.SpaceBodies.byId("oa").dimension());
            var h = com.lanterna.lore.PlanetLore.HUB;
            sp.teleportTo(oa, h.getX() + 0.5, 90, h.getZ() + 30.5, 180, 0);
            sp.server.getCommands().performPrefixedCommand(src, "gamemode creative");
        }));
        at(100, () -> server(sp -> { var b = com.lanterna.necron.Defesa.bateria(sp.serverLevel());
            sp.connection.teleport(b.getX() + 0.5, b.getY() + 6, b.getZ() + 26.5, 180, -18); }));
        at(60, () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); });
        at(40, () -> server(sp -> glog("batalha=" + com.lanterna.necron.Defesa.emBatalha(com.lanterna.lore.PlanetLore.OA))));
        at(120, () -> shot("defesa_fenda"));
        // simula o jogador vencendo cada onda: espera os servos caírem e derrota todos
        for (int onda = 1; onda <= 3; onda++) {
            int o = onda;
            at(onda == 1 ? 60 : 260, () -> server(sp -> {
                var l = sp.serverLevel();
                var lista = l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(140), m -> m.getTags().contains(com.lanterna.necron.Defesa.ONDA_TAG));
                glog("onda " + o + ": servos=" + lista.size());
                if (o == 2) shot("defesa_onda");
                for (var m : lista) m.kill();
            }));
            at(120, () -> server(sp -> {
                var l = sp.serverLevel();
                for (var m : l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(140), m -> m.getTags().contains(com.lanterna.necron.Defesa.ONDA_TAG))) m.kill();
            }));
        }
        at(200, () -> server(sp -> glog("depois: batalha=" + com.lanterna.necron.Defesa.emBatalha(com.lanterna.lore.PlanetLore.OA)
                + " defendida=" + com.lanterna.necron.Defesa.defendida(sp.server, com.lanterna.lore.PlanetLore.OA)
                + " fenda=" + com.lanterna.necron.Defesa.fendaAberta(sp.server, com.lanterna.lore.PlanetLore.OA)
                + " missao feita=" + com.lanterna.mission.MissionManager.data(sp).completed().contains("necron_4_green"))));
        at(20, () -> { glog("FIM defesa"); mc.stop(); });
    }

    /** 0.54.3: o Necron derruba o jogador; a fuga com o Lanterna da Tropa; a conversa no planeta; a missão do 2º anel. */
    private static void sceneFuga() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            com.lanterna.necron.SagaNecron.zerar(sp);
            var t = com.lanterna.necron.SagaNecron.tag(sp);
            t.putBoolean("dividido", true); t.putString("tropa", "green"); t.putString("origem", "green");
            com.lanterna.necron.SagaNecron.partirRyut(sp.server);
            com.lanterna.necron.Defesa.zerar(sp.server, com.lanterna.lore.PlanetLore.OA);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> r.segundoSlot().setStackInSlot(0, net.minecraft.world.item.ItemStack.EMPTY));
        }));
        waitFor(() -> { var s = mc.getSingleplayerServer(); return s != null && com.lanterna.necron.Cratera.pronta(s); }, 20 * 120);
        at(5, () -> server(sp -> {
            com.lanterna.mission.MissionManager.start(sp, "necron_2");
            var n = com.lanterna.necron.Cratera.lugarDoNecron(com.lanterna.necron.Cratera.centro(sp.server));
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "gamemode survival");
            sp.teleportTo(sp.serverLevel(), n.getX() + 0.5, n.getY() - 2, n.getZ() - 4.5, 0, 0);
            sp.setHealth(sp.getMaxHealth());
        }));
        waitFor(com.lanterna.client.necron.CenaFuga::ativa, 20 * 60);
        at(1, () -> { mc.options.hideGui = false; server(sp -> glog("fuga comecou: vida=" + sp.getHealth() + " emFuga=" + com.lanterna.necron.Fuga.emFuga(sp))); });
        at(20, () -> shot("fuga_caido"));
        at(35, () -> shot("fuga_escudo"));
        at(25, () -> shot("fuga_sobe"));
        at(15, () -> shot("fuga_sobe2"));
        at(60, () -> server(sp -> glog("subindo: y=" + (int) sp.getY() + " vida=" + sp.getHealth())));
        at(80, () -> server(sp -> glog("em casa? dim=" + sp.level().dimension().location() + " pos=" + sp.blockPosition() + " vida=" + sp.getHealth())));
        at(60, () -> shot("fuga_conversa_1"));
        at(240, () -> shot("fuga_conversa_2"));
        at(400, () -> shot("fuga_alerta"));
        waitFor(() -> !com.lanterna.client.necron.CenaFuga.ativa(), 20 * 60);
        at(40, () -> server(sp -> {
            var d = com.lanterna.mission.MissionManager.data(sp);
            glog("depois: fugiu=" + com.lanterna.necron.Fuga.fugiu(sp) + " necron_2 feita=" + d.completed().contains("necron_2") + " necron_3 ativa=" + d.active().containsKey("necron_3")
                    + " aliados por perto=" + sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(16)).size());
            // segundo anel: a missão Duas Luzes
            com.lanterna.vida.Emocoes.tag2(sp);
            var azul = com.lanterna.item.PowerRingItem.create(com.lanterna.corps.BuiltinCorps.BLUE.id(), com.lanterna.corps.BuiltinCorps.BLUE.color(), -1);
            com.lanterna.item.PowerRingItem.setOwner(azul, sp);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> r.segundoSlot().setStackInSlot(0, azul));
        }));
        at(60, () -> server(sp -> glog("duas luzes: necron_3 feita=" + com.lanterna.mission.MissionManager.data(sp).completed().contains("necron_3"))));
        at(20, () -> { glog("FIM fuga"); mc.stop(); });
    }

    /** 0.54.2: a cratera do Necron na Terra (terra morta, Bateria Central da Morte, Necron, servos e a imunidade). */
    private static void sceneCratera() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            com.lanterna.necron.Cratera.esquecer(sp.server);
            com.lanterna.lore.LoreWorldData.get(sp.server).resetSite("saga:ryut_partida");
            var t = com.lanterna.necron.SagaNecron.tag(sp);
            t.putBoolean("dividido", true); t.putString("tropa", "green");
            com.lanterna.necron.SagaNecron.partirRyut(sp.server);
            glog("centro=" + com.lanterna.necron.Cratera.centro(sp.server));
        }));
        waitFor(() -> { var s = mc.getSingleplayerServer(); return s != null && com.lanterna.necron.Cratera.pronta(s); }, 20 * 120);
        at(5, () -> server(sp -> {
            glog("pronta=" + com.lanterna.necron.Cratera.pronta(sp.server));
            com.lanterna.mission.MissionManager.start(sp, "necron_1");
            var c = com.lanterna.necron.Cratera.centro(sp.server);
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "gamemode creative");
            sp.teleportTo(sp.serverLevel(), c.getX() + 0.5, c.getY() + 55, c.getZ() + 75.5, 180, 30);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); });
        }));
        at(100, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); });
        at(60, () -> shot("cratera_vista"));
        at(5, () -> server(sp -> { var c = com.lanterna.necron.Cratera.centro(sp.server); sp.connection.teleport(c.getX() + 30.5, c.getY() + 18, c.getZ() - 30.5, 45, 10); }));
        at(80, () -> shot("cratera_bateria"));
        at(5, () -> server(sp -> { var c = com.lanterna.necron.Cratera.centro(sp.server); sp.connection.teleport(c.getX() + 60.5, c.getY() + 16, c.getZ() + 50.5, 135, 18); }));
        at(80, () -> shot("cratera_cemiterio"));
        // o Necron de perto
        at(5, () -> server(sp -> { var n = com.lanterna.necron.Cratera.lugarDoNecron(com.lanterna.necron.Cratera.centro(sp.server));
            sp.connection.teleport(n.getX() + 0.5, n.getY() + 2.5, n.getZ() - 6.5, 0, 12); }));
        at(80, () -> { shot("cratera_necron"); server(sp -> glog("necrons=" + sp.serverLevel().getEntitiesOfClass(com.lanterna.necron.NecronEntity.class, sp.getBoundingBox().inflate(40)).size()
                + " servos=" + sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(120), m -> com.lanterna.necron.Cratera.servo(m)).size()
                + " missao necron_1 feita=" + com.lanterna.mission.MissionManager.data(sp).completed().contains("necron_1"))); });
        // imunidade: com um anel só, o servo não leva dano; com dois, leva
        at(5, () -> server(sp -> {
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "gamemode survival");
            var l = sp.serverLevel();
            var m = l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(120), x -> com.lanterna.necron.Cratera.servo(x)).stream().findFirst().orElse(null);
            var n = l.getEntitiesOfClass(com.lanterna.necron.NecronEntity.class, sp.getBoundingBox().inflate(40)).stream().findFirst().orElse(null);
            if (m == null) { glog("sem servo para testar"); return; }
            float v0 = m.getHealth();
            m.hurt(sp.damageSources().playerAttack(sp), 6);
            float v1 = m.getHealth();
            com.lanterna.vida.Emocoes.tag2(sp);
            var r = com.lanterna.capability.ModCapabilities.get(sp).orElse(null);
            var azul = com.lanterna.item.PowerRingItem.create(com.lanterna.corps.BuiltinCorps.BLUE.id(), com.lanterna.corps.BuiltinCorps.BLUE.color(), -1);
            com.lanterna.item.PowerRingItem.setOwner(azul, sp);
            r.segundoSlot().setStackInSlot(0, azul);
            glog("servo " + m.getType().getDescriptionId() + " vida " + v0 + " -> " + v1 + " (um anel: não muda)");
            if (n != null) { float a = n.getHealth(); n.hurt(sp.damageSources().playerAttack(sp), 6); glog("necron vida " + a + " -> " + n.getHealth()); }
        }));
        at(20, () -> server(sp -> {
            var l = sp.serverLevel();
            var m = l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(120), x -> com.lanterna.necron.Cratera.servo(x)).stream().findFirst().orElse(null);
            if (m == null) return;
            float v0 = m.getHealth();
            m.invulnerableTime = 0;
            m.hurt(sp.damageSources().playerAttack(sp), 6);
            glog("dois aneis=" + com.lanterna.necron.Cratera.doisAneis(sp) + " servo vida " + v0 + " -> " + m.getHealth());
            glog("vida do jogador perto do Necron: " + sp.getHealth());
        }));
        at(100, () -> server(sp -> glog("vida do jogador depois de 5 s perto do Necron: " + sp.getHealth())));
        at(20, () -> { glog("FIM cratera"); mc.stop(); });
    }

    /** 0.54.1: o chamado de Ryut (piloto travado), a cena ao chegar, e Ryut partida e fechada depois. */
    private static void sceneChamado() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "gamemode survival");
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring white");
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); });
            sp.getInventory().clearContent();
            var pers = sp.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
            pers.remove("lanterna_emocoes");
            pers.remove("lanterna_saga_necron");
            sp.getPersistentData().put(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG, pers);
            com.lanterna.lore.LoreWorldData.get(sp.server).resetSite("saga:ryut_partida");
            for (var l : com.lanterna.lendarios.Lendario.values()) sp.getInventory().add(new net.minecraft.world.item.ItemStack(com.lanterna.lore.LoreItems.INSIGNIAS.get(l).get()));
            for (int i = 0; i < 6; i++) sp.getInventory().add(new net.minecraft.world.item.ItemStack(com.lanterna.lore.LoreItems.FRAGMENTO_LENDARIO.get(), 64));
            com.lanterna.necron.SagaNecron.tag(sp).putString("origem", "green");
        }));
        at(10, () -> server(sp -> {
            for (String a : com.lanterna.vida.Emocoes.ASPECTOS) for (int i = 0; i < 6; i++) com.lanterna.vida.Emocoes.subir(sp, a);
            glog("dominada=" + com.lanterna.vida.Emocoes.dominada(sp));
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        }));
        at(140, () -> mc.options.hideGui = false);
        at(10, () -> shot("chamado_painel"));
        at(2, () -> mc.options.hideGui = true);
        at(5, () -> server(sp -> com.lanterna.power.RingPowers.toggleFlight(sp)));   // tenta desligar o voo (não pode)
        at(80, () -> { glog("piloto ativo=" + com.lanterna.client.flight.Autopilot.active() + " travado=" + com.lanterna.client.flight.Autopilot.travado()
                + " alvo=" + (com.lanterna.client.flight.Autopilot.target() == null ? null : com.lanterna.client.flight.Autopilot.target().id()));
            com.lanterna.client.flight.Autopilot.stop(net.minecraft.network.chat.Component.literal("teste: cancelar"));
            glog("depois de tentar cancelar: ativo=" + com.lanterna.client.flight.Autopilot.active()); });
        at(200, () -> { shot("chamado_viagem"); glog("dim=" + mc.player.level().dimension().location() + " pos=" + mc.player.position()); });
        waitFor(com.lanterna.client.necron.CinemaNecron::ativa, 20 * 240);
        at(1, () -> glog("cena aberta? " + com.lanterna.client.necron.CinemaNecron.ativa() + " dim=" + mc.player.level().dimension().location() + " pos=" + mc.player.position()));
        at(1000, () -> shot("chamado_rosto"));
        at(40, () -> shot("chamado_rosto2"));
        waitFor(() -> !com.lanterna.client.necron.CinemaNecron.ativa(), 20 * 40);
        at(60, () -> server(sp -> {
            glog("ryut partida=" + com.lanterna.necron.SagaNecron.ryutPartida(sp.server) + " cliente=" + com.lanterna.client.necron.ClientSaga.ryutPartida
                    + " anel=" + com.lanterna.item.PowerRingItem.getCorps(com.lanterna.power.EquipmentHelper.ring(sp)) + " chamado=" + com.lanterna.necron.SagaNecron.noChamado(sp));
            var ryut = com.lanterna.space.SpaceBodies.byId("ryut");
            var c = ryut.center();
            sp.teleportTo(sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE), c.x + 260, c.y + 90, c.z + 330, 140f, 12f);
        }));
        at(80, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); });
        at(20, () -> { var c = com.lanterna.space.SpaceBodies.byId("ryut").center(); var p = mc.player.position();
            look((float) Math.toDegrees(Math.atan2(-(c.x - p.x), c.z - p.z)), 12f); });
        at(20, () -> shot("ryut_partida"));
        // tenta pousar: entra no raio de Ryut
        at(5, () -> server(sp -> { var c = com.lanterna.space.SpaceBodies.byId("ryut").center(); sp.teleportTo(c.x + 100, c.y, c.z); }));
        at(30, () -> server(sp -> glog("depois de tentar pousar: dim=" + sp.level().dimension().location() + " dist=" + (int) sp.position().distanceTo(com.lanterna.space.SpaceBodies.byId("ryut").center()))));
        // entra no mundo de Ryut por fora (comando): é expulso
        at(5, () -> cmd("execute in lanterna:ryut run tp @s 0 120 0"));
        at(200, () -> server(sp -> glog("depois de entrar em Ryut: dim=" + sp.level().dimension().location())));
        at(20, () -> { glog("FIM chamado"); mc.stop(); });
    }

    /** 0.54: a cutscene do Necron (a divisão do Anel da Vida) do começo ao fim, com fotos de cada plano. */
    private static void sceneNecron() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring white");
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); });
            sp.getInventory().clearContent();
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> r.equipment().setStackInSlot(com.lanterna.capability.RingData.BATTERY_SLOT, net.minecraft.world.item.ItemStack.EMPTY));
            var pers = sp.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
            pers.remove("lanterna_emocoes");
            pers.remove("lanterna_saga_necron");
            sp.getPersistentData().put(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG, pers);
            // a Árvore inteira no 6 (o farm feito) e a Tropa do começo: azul
            for (var l : com.lanterna.lendarios.Lendario.values()) sp.getInventory().add(new net.minecraft.world.item.ItemStack(com.lanterna.lore.LoreItems.INSIGNIAS.get(l).get()));
            for (int i = 0; i < 6; i++) sp.getInventory().add(new net.minecraft.world.item.ItemStack(com.lanterna.lore.LoreItems.FRAGMENTO_LENDARIO.get(), 64));
            com.lanterna.necron.SagaNecron.tag(sp).putString("origem", "blue");
        }));
        at(10, () -> server(sp -> {
            for (String a : com.lanterna.vida.Emocoes.ASPECTOS) for (int i = 0; i < 6; i++) com.lanterna.vida.Emocoes.subir(sp, a);
            glog("dominada=" + com.lanterna.vida.Emocoes.dominada(sp) + " anel=" + com.lanterna.power.EquipmentHelper.ring(sp).getTag());
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        }));
        // a cena começa sozinha 6 segundos depois do título
        waitFor(com.lanterna.client.necron.CinemaNecron::ativa, 400);
        at(1, () -> glog("cena aberta? " + com.lanterna.client.necron.CinemaNecron.ativa() + " t=" + com.lanterna.client.necron.CinemaNecron.tempoAtual()));
        int[] fotos = {1090, 1140, 1190, 1240};
        int antes = 1;
        for (int f : fotos) {
            int ff = f;
            at(f - antes, () -> { glog("foto " + ff + " t=" + com.lanterna.client.necron.CinemaNecron.tempoAtual()); shot(String.format("necron_%04d", ff)); });
            antes = f;
        }
        at(80, () -> server(sp -> {
            var anel = com.lanterna.power.EquipmentHelper.ring(sp);
            glog("depois: aberta=" + com.lanterna.client.necron.CinemaNecron.ativa() + " dividido=" + com.lanterna.necron.SagaNecron.dividido(sp)
                    + " anel=" + com.lanterna.item.PowerRingItem.getCorps(anel) + " afinidade=" + com.lanterna.construct.Affinity.points(anel)
                    + " bateria=" + com.lanterna.power.EquipmentHelper.battery(sp).getItem() + " vida? " + com.lanterna.vida.Emocoes.comAnelDaVida(sp)
                    + " tropa=" + com.lanterna.necron.SagaNecron.tag(sp));
        }));
        at(40, () -> shot("necron_depois"));
        at(5, () -> cmd("lantern saga replay"));
        at(60, () -> glog("replay aberto=" + com.lanterna.client.necron.CinemaNecron.ativa()));
        at(5, () -> { if (mc.screen != null) mc.screen.onClose(); });
        at(20, () -> { glog("FIM necron"); mc.stop(); });
    }

    private static void sceneEmocoes() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        java.util.function.Supplier<String> roda = () -> {
            StringBuilder b = new StringBuilder();
            for (String a : com.lanterna.vida.Emocoes.ASPECTOS) {
                int n = 0;
                for (var t : com.lanterna.construct.ConstructType.daRoda(com.lanterna.client.ClientRingData.corps, false)) if (a.equals(t.corps)) n++;
                b.append(a).append('=').append(n).append('/').append(com.lanterna.vida.Emocoes.daTropa(a).size()).append(' ');
            }
            return b.toString();
        };
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring white");
            sp.server.getCommands().performPrefixedCommand(src, "lantern full");
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); });
            sp.getInventory().clearContent();
            sp.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG).remove("lanterna_emocoes");
            for (var l : com.lanterna.lendarios.Lendario.values()) sp.getInventory().add(new net.minecraft.world.item.ItemStack(com.lanterna.lore.LoreItems.INSIGNIAS.get(l).get()));
            for (int i = 0; i < 4; i++) sp.getInventory().add(new net.minecraft.world.item.ItemStack(com.lanterna.lore.LoreItems.FRAGMENTO_LENDARIO.get(), 64));
        }));
        at(60, () -> glog("roda antes (anel branco, nada desperto): " + roda.get()));
        at(5, () -> server(sp -> {
            com.lanterna.vida.Emocoes.subir(sp, "green"); // sem fragmentos? usa a insígnia
            for (String a : com.lanterna.vida.Emocoes.ASPECTOS) if (!a.equals("green")) com.lanterna.vida.Emocoes.subir(sp, a);
            for (int i = 0; i < 5; i++) com.lanterna.vida.Emocoes.subir(sp, "green");
            for (int i = 0; i < 2; i++) com.lanterna.vida.Emocoes.subir(sp, "red");
            int frag = 0;
            for (var st : sp.getInventory().items) if (st.is(com.lanterna.lore.LoreItems.FRAGMENTO_LENDARIO.get())) frag += st.getCount();
            StringBuilder b = new StringBuilder();
            for (String a : com.lanterna.vida.Emocoes.ASPECTOS) b.append(a).append('=').append(com.lanterna.vida.Emocoes.nivel(sp, a)).append(' ');
            glog("niveis " + b + "fragmentos sobrando " + frag + " (256 - 44 - 8 = 204 esperado) treino=" + com.lanterna.vida.Emocoes.treino(sp)
                    + " forca x" + com.lanterna.vida.Emocoes.bonusForca(sp, com.lanterna.capability.ModCapabilities.get(sp).orElse(null)));
            com.lanterna.vida.Emocoes.treinar(sp, "red");
        }));
        at(14, () -> shot("cena_treino_1"));
        at(16, () -> shot("cena_treino_2"));
        at(14, () -> shot("cena_treino_3"));
        at(60, () -> {
            glog("roda depois (verde 6, vermelho 3, resto 1): " + roda.get());
            glog("treino cliente=" + com.lanterna.client.vida.ClientEmocoes.treino() + " cor anel(hud)=" + Integer.toHexString(com.lanterna.client.ClientRingData.color)
                    + " traje=" + com.lanterna.client.uniform.UniformTransition.corpsOf(mc.player) + " anel visivel=" + Integer.toHexString(com.lanterna.item.PowerRingItem.getColor(com.lanterna.client.ClientVisibleRings.get(mc.player.getId()))));
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        });
        at(60, () -> shot("emocoes_treino_raiva"));
        at(5, () -> { mc.options.hideGui = false; mc.setScreen(new com.lanterna.client.vida.EmocoesScreen(null)); });
        at(30, () -> shot("emocoes_arvore"));
        at(5, () -> { mc.setScreen(null); server(sp -> { com.lanterna.vida.Emocoes.treinar(sp, ""); com.lanterna.vida.Emocoes.prepararDois(sp); glog("dois aneis=" + com.lanterna.vida.Emocoes.doisAneis(sp)); }); });
        // agora com o anel verde de Tropa e o azul no segundo slot
        at(20, () -> server(sp -> {
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring green");
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> {
                var azul = com.lanterna.item.PowerRingItem.create(com.lanterna.corps.BuiltinCorps.BLUE.id(), com.lanterna.corps.BuiltinCorps.BLUE.color(), -1);
                com.lanterna.item.PowerRingItem.setOwner(azul, sp);
                r.segundoSlot().setStackInSlot(0, azul);
                if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp);
            });
        }));
        at(28, () -> shot("cena_segundo_1"));
        at(20, () -> shot("cena_segundo_2"));
        at(26, () -> shot("cena_segundo_3"));
        at(60, () -> {
            server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> glog("servidor: primario=" + r.corps() + " segundo=" + r.segundo() + " cor2=" + Integer.toHexString(r.segundoCor()))));
            StringBuilder b = new StringBuilder();
            for (var t : com.lanterna.construct.ConstructType.daRoda(com.lanterna.client.ClientRingData.corps, false)) if ("blue".equals(t.corps)) b.append(t.id).append('(').append(t.category).append(") ");
            glog("cliente: segundo=" + com.lanterna.client.vida.ClientEmocoes.segundo() + " construtos azuis na roda: " + b);
            mc.options.hideGui = true;
        });
        at(40, () -> shot("dois_aneis_frente"));
        at(5, () -> mc.player.setYRot(mc.player.getYRot() + 180));
        at(30, () -> shot("dois_aneis_costas"));
        at(5, () -> { mc.player.setYRot(mc.player.getYRot() + 90); mc.player.yBodyRot = mc.player.getYRot(); });
        at(30, () -> shot("dois_aneis_lado"));
        at(5, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); mc.options.hideGui = false; com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.network.OpenLanternMenuPacket()); });
        at(40, () -> shot("dois_aneis_slot"));
        at(5, () -> { mc.setScreen(null); glog("FIM"); mc.stop(); });
    }

    /** 0.52.3: piloto automático com e sem rota (mesma viagem, mede a velocidade média e quantas vezes freou). */
    private static void sceneRota() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        String[] destino = new String[1];
        for (int caso = 0; caso < 2; caso++) {
            final boolean sem = caso == 0;
            at(20, () -> server(sp -> {
                sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring green");
                sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern full");
                com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> { d.setXp(com.lanterna.tropa.Nivel.total(75)); com.lanterna.mission.MissionManager.sync(sp, d); });
                sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); if (!r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); });
                sp.teleportTo(sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE), -14000, 100, -14000, 0, 0);
            }));
            at(60, () -> {
                com.lanterna.client.flight.Autopilot.semRota = sem;
                if (destino[0] == null) {
                    // o destino mais longe que o mapa mostra (a linha reta passa por vários planetas)
                    var l = com.lanterna.client.flight.Destinations.all(4);
                    var best = l.get(0); double bd = 0;
                    for (var d : l) { double dd = d.center().distanceTo(mc.player.position()); if (dd > bd && d.dimension() != null) { bd = dd; best = d; } }
                    destino[0] = best.id();
                    glog("destino " + best.id() + " a " + Math.round(bd) + " blocos");
                }
                var rota = com.lanterna.client.flight.Rota.tracar(mc.player.position(), com.lanterna.client.flight.Destinations.byId(destino[0]).center(), destino[0], com.lanterna.client.flight.ClientFlight.hyperMax());
                glog((sem ? "SEM" : "COM") + " rota: pontos=" + rota.size());
                net.minecraft.world.phys.Vec3 ant = mc.player.position(); double tot = 0;
                for (var w : rota) { tot += ant.distanceTo(w); glog("   ponto " + Math.round(w.x) + " " + Math.round(w.y) + " " + Math.round(w.z) + " trecho " + Math.round(ant.distanceTo(w))); ant = w; }
                glog("   total da rota " + Math.round(tot) + " (reto " + Math.round(mc.player.position().distanceTo(rota.get(rota.size() - 1))) + ")");
                glog("inicio " + com.lanterna.client.flight.Autopilot.start(com.lanterna.client.flight.Destinations.byId(destino[0])));
            });
            double[] st = new double[6];
            at(1, () -> { st[0] = com.lanterna.client.flight.Autopilot.remaining(mc.player); });
            for (int k = 0; k < 90; k++) at(10, () -> {
                if (st[5] > 0) return;
                if (!sem && st[2] == 16) mc.setScreen(new com.lanterna.client.screen.StarMapScreen());
                if (!sem && st[2] == 18) shot("rota_mapa");
                if (!sem && st[2] == 19) mc.setScreen(null);
                if (!mc.player.level().dimension().equals(com.lanterna.space.SpaceBodies.SPACE)) { st[5] = st[2] / 2.0; glog((sem ? "SEM" : "COM") + " rota: CHEGOU em " + st[5] + " s"); return; }
                double f = com.lanterna.client.flight.ClientFlight.hyperFraction();
                st[1] += f; st[2]++; if (f < 0.9) st[3]++;
                if (!sem && f < 0.97) glog("   t pos " + Math.round(mc.player.getX()) + " " + Math.round(mc.player.getY()) + " " + Math.round(mc.player.getZ()) + " prop " + Math.round(f * 100) + "% hyper " + com.lanterna.client.flight.ClientFlight.hyperOn() + " vel " + Math.round(com.lanterna.client.flight.ClientFlight.localSpeed() * 20) + " pontos " + com.lanterna.client.flight.Autopilot.rota().size() + " freio " + Math.round(com.lanterna.client.flight.ClientFlight.freioAqui(mc.player.position())));
            });
            at(1, () -> {
                double feito = st[0] - com.lanterna.client.flight.Autopilot.remaining(mc.player);
                glog((sem ? "SEM" : "COM") + " rota: avançou " + Math.round(feito) + " blocos em 30 s (" + Math.round(feito / 30) + " b/s rumo ao destino), propulsão média "
                        + Math.round(100 * st[1] / st[2]) + "%, meios segundos abaixo de 90%: " + (int) st[3] + ", piloto " + com.lanterna.client.flight.Autopilot.phase());
            });
            at(5, () -> { mc.setScreen(null); com.lanterna.client.flight.Autopilot.clear(); });
        }
        at(10, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.52.1: Cápsula Estelar (cada jogador com o seu Anel Apagado) e a cratera de mundo antigo. */
    private static void sceneCapsula() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        Object[] o = new Object[2];
        java.util.function.Function<net.minecraft.world.inventory.AbstractContainerMenu, String> lista = m -> {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 27; i++) { var it = m.getSlot(i).getItem(); if (!it.isEmpty()) sb.append(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(it.getItem()).getPath()).append("x").append(it.getCount()).append(" "); }
            return sb.toString();
        };
        at(10, () -> server(sp -> {
            sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            var l = sp.serverLevel();
            var pos = new net.minecraft.core.BlockPos(0, 200, 3);
            l.setBlockAndUpdate(pos, com.lanterna.registry.ModBlocks.CAPSULA_ESTELAR.get().defaultBlockState());
            var be = (com.lanterna.block.CapsulaEstelarBlockEntity) l.getBlockEntity(pos);
            be.abrir(sp);
            glog("jogador 1 abre: " + lista.apply(sp.containerMenu));
            // pega o anel (tira do baú)
            for (int i = 0; i < 27; i++) if (sp.containerMenu.getSlot(i).getItem().is(com.lanterna.registry.ModItems.DORMANT_RING.get())) { sp.getInventory().add(sp.containerMenu.getSlot(i).getItem().copy()); sp.containerMenu.getSlot(i).set(net.minecraft.world.item.ItemStack.EMPTY); }
            sp.closeContainer();
            var fake = net.minecraftforge.common.util.FakePlayerFactory.get(l, new com.mojang.authlib.GameProfile(java.util.UUID.fromString("88888888-2222-3333-4444-555555555555"), "Amigo"));
            fake.moveTo(0.5, 200, 1.5);
            be.abrir(fake);
            glog("jogador 2 abre a mesma cápsula: " + lista.apply(fake.containerMenu));
            fake.closeContainer();
            be.abrir(sp);
            glog("jogador 1 de novo (já pegou o anel): " + lista.apply(sp.containerMenu));
            sp.closeContainer();
            o[0] = pos;
        }));
        at(5, () -> server(sp -> sp.connection.teleport(2.5, 201, 5.5, 140, 35)));
        at(30, () -> { mc.options.hideGui = true; shot("capsula"); });
        // cratera de mundo antigo: o baú comum vira cápsula para quem está em "O Sinal"
        at(10, () -> server(sp -> {
            var l = sp.serverLevel();
            var alvo = l.findNearestMapStructure(com.lanterna.worldgen.FallenRingTrades.MAP_TAG, sp.blockPosition(), 300, false);
            glog("cratera mais perto: " + alvo);
            if (alvo == null) return;
            l.getChunk(alvo);
            var est = l.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).get(com.lanterna.LanternaMod.id("anel_caido"));
            var start = l.structureManager().getStructureWithPieceAt(alvo.atY(l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, alvo.getX(), alvo.getZ()) - 2), est);
            net.minecraft.core.BlockPos cap = null;
            var bb = start.isValid() ? start.getBoundingBox() : null;
            if (bb != null) for (var b : net.minecraft.core.BlockPos.betweenClosed(bb.minX(), bb.minY(), bb.minZ(), bb.maxX(), bb.maxY(), bb.maxZ()))
                if (l.getBlockState(b).is(com.lanterna.registry.ModBlocks.CAPSULA_ESTELAR.get()) || l.getBlockState(b).is(net.minecraft.world.level.block.Blocks.CHEST)) { cap = b.immutable(); break; }
            glog("na cratera: " + (cap == null ? "nada" : l.getBlockState(cap).getBlock().getDescriptionId() + " em " + cap.toShortString()));
            if (cap == null) return;
            // simula a cratera antiga: põe um baú comum no lugar
            l.setBlockAndUpdate(cap, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
            var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            for (var it : sp.getInventory().items) if (it.is(com.lanterna.registry.ModItems.DORMANT_RING.get())) it.setCount(0);
            com.lanterna.fonte.FonteDados.chamado(sp, "terra:anel", 0);
            d.completed().remove("terra_4"); d.active().remove("terra_4");
            com.lanterna.mission.MissionManager.start(sp, "terra_4");
            sp.teleportTo(cap.getX() + 2.5, cap.getY() + 1, cap.getZ() + 0.5);
            o[1] = cap;
        }));
        at(60, () -> server(sp -> { var cap = (net.minecraft.core.BlockPos) o[1]; if (cap == null) return;
            glog("depois de chegar perto (terra_4 ativa): " + sp.serverLevel().getBlockState(cap).getBlock().getDescriptionId()); }));
        at(10, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.52.1: Nulo mais longo e mais leve; o convite do Mogo e de Hanks não volta. */
    private static void sceneRev0521() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        Object[] o = new Object[1];
        at(10, () -> server(sp -> {
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring white");
            com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> d.setXp(com.lanterna.tropa.Nivel.total(60)));
            com.lanterna.tropa.Nivel.aplicar(sp);
            sp.setHealth(sp.getMaxHealth());
            sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            var n = com.lanterna.lore.LoreEntities.NULO.get().create(sp.serverLevel());
            n.moveTo(0.5, 200, 9.5, 180, 0); n.setNoAi(true);
            sp.serverLevel().addFreshEntity(n);
            o[0] = n;
            glog("roda do Branco tem construtos da Morte? " + com.lanterna.construct.ConstructType.daRoda(com.lanterna.corps.BuiltinCorps.WHITE.id(), false).stream().anyMatch(t -> "black".equals(t.corps)));
        }));
        at(10, () -> server(sp -> {
            var n = (com.lanterna.lore.entity.boss.LoreBoss) o[0];
            for (int fase = 1; fase <= 5; fase++) {
                sp.setHealth(sp.getMaxHealth()); float v0 = sp.getHealth(); sp.invulnerableTime = 0; n.doHurtTarget(sp);
                float por = v0 - sp.getHealth();
                glog("fase " + n.phase() + ": golpe tira " + String.format("%.1f", por) + " de " + sp.getMaxHealth() + " (~" + (int) Math.ceil(sp.getMaxHealth() / Math.max(0.1f, por)) + " golpes)");
                float h0 = n.getHealth(); n.invulnerableTime = 0; n.hurt(sp.damageSources().playerAttack(sp), 30f);
                glog("   golpe de 30 do Branco tira " + String.format("%.2f", h0 - n.getHealth()) + " (~" + Math.round(n.getMaxHealth() / Math.max(0.01f, h0 - n.getHealth())) + " golpes para a vida toda)");
                // tenta passar de fase na hora: um golpe enorme
                n.invulnerableTime = 0; n.hurt(sp.damageSources().playerAttack(sp), 100000f);
                glog("   golpe enorme logo no começo da fase: vida " + String.format("%.0f%%", n.getHealth() / n.getMaxHealth() * 100) + " fase=" + n.phase() + " vivo=" + n.isAlive());
                if (fase < 5) { float[] lim = {0.79f, 0.54f, 0.29f, 0.11f}; n.setHealth(n.getMaxHealth() * lim[fase - 1]); n.tick(); }
            }
            sp.setHealth(sp.getMaxHealth());
            n.discard();
        }));
        // Mogo: já fez a linha; a marca antiga some (como ao morrer ou trocar de anel): o convite não volta
        at(10, () -> server(sp -> {
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring green");
            var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            d.completed().add("mogo_1"); d.completed().add("hanks_1");
            d.active().keySet().removeIf(k -> k.startsWith("mogo_") || k.startsWith("hanks_"));
            sp.getPersistentData().remove("lanterna_mogo_oferecida");
            sp.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG).remove("lanterna_mogo_oferecida");
            d.setXp(com.lanterna.tropa.Nivel.total(150));
        }));
        at(260, () -> server(sp -> { var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            glog("Mogo depois de 13 s: ativas mogo=" + d.active().keySet().stream().filter(k -> k.startsWith("mogo_")).toList()); }));
        at(10, () -> server(sp -> {
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring yellow");
            sp.getPersistentData().remove("lanterna_hanks_oferecida");
            sp.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG).remove("lanterna_hanks_oferecida");
        }));
        at(260, () -> server(sp -> { var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            glog("Hanks depois de 13 s: ativas hanks=" + d.active().keySet().stream().filter(k -> k.startsWith("hanks_")).toList()); }));
        at(10, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.52.1: mundo recém-criado: o servidor trava no primeiro minuto? (tempo de cada tick, segundo a segundo) */
    private static void sceneMspt() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        long[] t0 = {0};
        at(1, () -> { t0[0] = System.currentTimeMillis(); });
        for (int i = 0; i < 60; i++) at(20, () -> server(sp -> {
            long[] ts = sp.server.tickTimes;
            long max = 0; for (long x : ts) max = Math.max(max, x);
            glog(String.format("t=%3ds media=%.1fms pior=%.0fms chunks=%d", (System.currentTimeMillis() - t0[0]) / 1000, sp.server.getAverageTickTime(), max / 1e6,
                    sp.serverLevel().getChunkSource().getLoadedChunksCount()));
        }));
        at(10, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.52: anel da Vida com todos os construtos e o dom de Purificar outro jogador. */
    private static void sceneVida052() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        Object[] o = new Object[2];
        at(10, () -> server(sp -> {
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring white");
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern full");
            sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            sp.getPersistentData().remove("lanterna_purificar_pronto_em");
            var roda = com.lanterna.construct.ConstructType.daRoda(com.lanterna.corps.BuiltinCorps.WHITE.id(), false);
            long pretos = roda.stream().filter(t -> "black".equals(t.corps)).count();
            glog("roda do Branco: " + roda.size() + " construtos de " + (com.lanterna.construct.ConstructType.values().length - 1) + " (da Morte: " + pretos + ") nivel=" + com.lanterna.construct.Constructs.level(sp)
                + " liberado mortalha=" + com.lanterna.construct.fonte.ArvoreDaLuz.liberado(sp, com.lanterna.construct.ConstructType.MORTALHA));
            // o alvo: um jogador com o anel Verde corrompido (estágio 2)
            var fake = net.minecraftforge.common.util.FakePlayerFactory.get(sp.serverLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.fromString("77777777-2222-3333-4444-555555555555"), "Corrompido"));
            var g = com.lanterna.corps.BuiltinCorps.GREEN;
            var anel = com.lanterna.item.PowerRingItem.create(g.id(), g.color(), -1);
            com.lanterna.item.PowerRingItem.setEstagio(anel, 2, null);
            com.lanterna.capability.ModCapabilities.get(fake).ifPresent(r -> { r.equipment().setStackInSlot(0, anel); r.refresh(g.id(), g.color(), 1000, 1000); });
            com.lanterna.mission.LoreCapability.get(fake).ifPresent(d -> d.setMorte(2));
            fake.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            sp.serverLevel().addFreshEntity(fake);
            fake.moveTo(0.5, 200, 7.5, 180, 0);
            o[0] = fake;
            sp.connection.teleport(0.5, 200, 0.5, 0, 5);
        }));
        at(20, () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); });
        at(10, () -> server(sp -> { var f = (net.minecraft.server.level.ServerPlayer) o[0];
            glog("alvo em " + f.blockPosition().toShortString() + " morte=" + com.lanterna.mission.LoreCapability.get(f).map(com.lanterna.mission.LoreData::morte).orElse(-1));
            com.lanterna.construct.Constructs.zerarRecargas(sp.getUUID());
            com.lanterna.construct.Constructs.cast(sp, "purificar");
            glog("purificando? " + com.lanterna.morte.PurificacaoBranca.emCena(sp)); }));
        at(45, () -> { server(sp -> { var f = (net.minecraft.server.level.ServerPlayer) o[0]; glog("meio: alvo y=" + String.format("%.2f", f.getY())); }); shot("purificar_1"); });
        at(52, () -> shot("purificar_2_explosao"));
        at(30, () -> server(sp -> { var f = (net.minecraft.server.level.ServerPlayer) o[0];
            glog("depois: alvo morte=" + com.lanterna.mission.LoreCapability.get(f).map(com.lanterna.mission.LoreData::morte).orElse(-1)
                + " estagio=" + com.lanterna.item.PowerRingItem.getEstagio(com.lanterna.power.EquipmentHelper.ring(f)) + " em cena=" + com.lanterna.morte.PurificacaoBranca.emCena(sp));
            com.lanterna.mission.LoreCapability.get(f).ifPresent(d -> d.setMorte(2));
            com.lanterna.construct.Constructs.zerarRecargas(sp.getUUID());
            com.lanterna.construct.Constructs.cast(sp, "purificar");
            glog("de novo logo depois (recarga de 10 min): comecou=" + com.lanterna.morte.PurificacaoBranca.emCena(sp)
                + " falta=" + (sp.getPersistentData().getLong("lanterna_purificar_pronto_em") - sp.server.overworld().getGameTime()) / 20 + " s");
            // construto da Morte no anel Branco
            float c0 = com.lanterna.capability.ModCapabilities.get(sp).map(com.lanterna.capability.RingData::charge).orElse(0);
            com.lanterna.construct.Constructs.cast(sp, "drenar");
            float c1 = com.lanterna.capability.ModCapabilities.get(sp).map(com.lanterna.capability.RingData::charge).orElse(0);
            glog("Drenar Vida no Branco: carga " + c0 + " -> " + c1);
            f.discard();
        }));
        at(10, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.52: o Nulo maior, com cinco fases. */
    private static void sceneNulo052() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        Object[] o = new Object[1];
        at(10, () -> server(sp -> {
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring white");
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern full");
            com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> d.setXp(com.lanterna.tropa.Nivel.total(60)));
            com.lanterna.tropa.Nivel.aplicar(sp);
            sp.setHealth(sp.getMaxHealth());
            sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            var n = com.lanterna.lore.LoreEntities.NULO.get().create(sp.serverLevel());
            n.moveTo(0.5, 200, 9.5, 180, 0);
            sp.serverLevel().addFreshEntity(n);
            o[0] = n;
            sp.connection.teleport(0.5, 200, -3.5, 0, -8);
            glog("Nulo: tamanho " + n.getBbWidth() + " x " + n.getBbHeight() + " vida " + n.getMaxHealth());
        }));
        at(30, () -> { mc.options.hideGui = false; shot("nulo_tamanho"); });
        // golpes do Nulo num Branco nível 60 (vida cheia)
        at(5, () -> server(sp -> {
            var n = (com.lanterna.lore.entity.boss.LoreBoss) o[0];
            float v0 = sp.getHealth();
            sp.invulnerableTime = 0; n.doHurtTarget(sp);
            glog("golpe do Nulo no Branco 60: " + v0 + " -> " + sp.getHealth() + " (vida max " + sp.getMaxHealth() + ")");
            sp.setHealth(sp.getMaxHealth());
            // quanto o anel da Vida tira por golpe de 30
            float h0 = n.getHealth();
            n.invulnerableTime = 0; n.hurt(sp.damageSources().playerAttack(sp), 30f);
            glog("golpe de 30 do Branco: Nulo " + h0 + " -> " + n.getHealth());
        }));
        for (float f : new float[]{0.79f, 0.54f, 0.29f, 0.11f}) {
            at(20, () -> server(sp -> { var n = (com.lanterna.lore.entity.boss.LoreBoss) o[0]; n.setHealth(n.getMaxHealth() * f); sp.setHealth(sp.getMaxHealth()); }));
            at(30, () -> server(sp -> { var n = (com.lanterna.lore.entity.boss.LoreBoss) o[0];
                sp.setHealth(sp.getMaxHealth()); float v0 = sp.getHealth(); sp.invulnerableTime = 0; n.doHurtTarget(sp);
                int golpes = 1; float por = v0 - sp.getHealth();
                glog("vida " + Math.round(f * 100) + "%: fase=" + n.phase() + " semVoo=" + com.lanterna.lore.entity.boss.Controle.semVoo(sp) + " golpe tira " + String.format("%.1f", por) + " de " + sp.getMaxHealth()
                    + " (~" + (int) Math.ceil(sp.getMaxHealth() / Math.max(0.1f, por)) + " golpes para cair)"); sp.setHealth(sp.getMaxHealth()); }));
        }
        at(5, () -> shot("nulo_fase5"));
        at(200, () -> server(sp -> { var n = (com.lanterna.lore.entity.boss.LoreBoss) o[0];
            glog("10 s na fase 5: vida jogador=" + sp.getHealth() + "/" + sp.getMaxHealth() + " vivo=" + sp.isAlive() + " fase=" + n.phase()); n.discard(); }));
        at(10, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.51: o Ritual da Purificação no altar. */
    private static void sceneRitual051() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        palco(mc);
        at(10, () -> server(sp -> {
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "gamemode survival");
            var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            d.setMorte(0);
            com.lanterna.morte.Corrupcao.corromper(sp, d);
            com.lanterna.morte.Corrupcao.marcarAnel(sp, 1);
            com.lanterna.morte.Corrupcao.marcarAnel(sp, 2);
            for (String k : new java.util.ArrayList<>(d.active().keySet())) if (k.startsWith("purif_")) d.active().remove(k);
            d.completed().remove("purif_6");
            com.lanterna.mission.MissionManager.start(sp, "purif_6");
            sp.removeAllEffects();
            sp.getInventory().clearContent();
            sp.getInventory().add(new net.minecraft.world.item.ItemStack(com.lanterna.lore.LoreItems.PEROLA_DO_AMANHA.get(), 3));
            sp.getInventory().add(new net.minecraft.world.item.ItemStack(com.lanterna.lore.LoreItems.LAGRIMA_INDIGO.get(), 2));
            sp.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLDEN_APPLE, 1));
            var l = sp.serverLevel();
            l.setBlockAndUpdate(new net.minecraft.core.BlockPos(0, 200, -3), com.lanterna.lore.LoreBlocks.ALTAR_PURIFICACAO.get().defaultBlockState()
                    .setValue(com.lanterna.lore.block.AltarPurificacao.FACING, net.minecraft.core.Direction.NORTH));
            sp.connection.teleport(4.5, 201, 3.5, 135, 25);
            glog("antes: morte=" + d.morte() + " estagio=" + com.lanterna.item.PowerRingItem.getEstagio(com.lanterna.power.EquipmentHelper.ring(sp)) + " purif_6 ativa=" + d.isActive("purif_6"));
        }));
        at(5, () -> server(sp -> sp.connection.teleport(2.5, 201.6, 1.8, 150, 32)));
        at(40, () -> shot("altar_purificacao"));
        at(5, () -> server(sp -> sp.connection.teleport(-3.5, 202.2, -3.5, -90, 30)));
        at(30, () -> shot("altar_lado"));
        at(5, () -> server(sp -> { sp.connection.teleport(0.5, 200, 0.5, 180, 10);
            com.lanterna.morte.RitualPurificacao.usar(sp, new net.minecraft.core.BlockPos(0, 200, -3), net.minecraft.core.Direction.NORTH); }));
        at(10, () -> { mc.options.hideGui = false; mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.FULL); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); });
        for (int i = 0; i < 9; i++) { int ii = i; at(20, () -> { if (ii == 2) shot("ritual_1"); if (ii == 4) shot("ritual_2b"); if (ii == 7) shot("ritual_3_clarao"); }); at(0, () -> server(sp -> glog("pos: " + String.format("%.2f %.2f %.2f", sp.getX(), sp.getY(), sp.getZ()) + " cliente=" + String.format("%.2f %.2f %.2f", mc.player.getX(), mc.player.getY(), mc.player.getZ()) + " deitado=" + sp.isSleeping() + " pose=" + mc.player.getPose()))); }
        at(1, () -> { glog("tela=" + (mc.screen == null ? "nenhuma" : mc.screen.getClass().getSimpleName())); });
        at(1, () -> shot("ritual_2_resiste"));
        at(1, () -> {});
        at(40, () -> server(sp -> { var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            int sobrou = 0; for (var it : sp.getInventory().items) sobrou += it.getCount();
            glog("depois: morte=" + d.morte() + " estagio=" + com.lanterna.item.PowerRingItem.getEstagio(com.lanterna.power.EquipmentHelper.ring(sp)) + " purif_6 feita=" + d.isDone("purif_6")
                + " deitado=" + sp.isSleeping() + " itens no inventario=" + sobrou + " anel ligado=" + com.lanterna.capability.ModCapabilities.get(sp).map(com.lanterna.capability.RingData::powerActive).orElse(false)); }));
        at(10, () -> shot("ritual_4_fim"));
        at(10, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.50: Ryut só com o Santuário da Forja e o Coletor. */
    private static void sceneRyut() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(30, () -> { cmd("gamemode creative"); cmd("lantern ring green"); cmd("effect give @s night_vision 1000 0 true"); });
        at(30, () -> server(sp -> {
            var l = sp.server.getLevel(com.lanterna.space.SpaceBodies.byId("ryut").dimension());
            var h = com.lanterna.lore.PlanetLore.HUB;
            sp.teleportTo(l, h.getX() + 0.5, 200, h.getZ() + 40.5, 180, 35);
            sp.getAbilities().flying = true; sp.onUpdateAbilities();
        }));
        at(400, () -> server(sp -> {
            var l = sp.serverLevel();
            var h = com.lanterna.lore.PlanetLore.HUB;
            int y = com.lanterna.cidade.CidadeUnica.planta(l, com.lanterna.lore.PlanetLore.RYUT).y;
            sp.teleportTo(h.getX() + 0.5, y + 22, h.getZ() + 30.5);
            glog("ryut chao=" + y + " hub=" + h.toShortString());
        }));
        at(300, () -> server(sp -> {
            var l = sp.serverLevel();
            var h = com.lanterna.lore.PlanetLore.HUB;
            var area = new net.minecraft.world.phys.AABB(h).inflate(300, 200, 300);
            java.util.Map<String, Integer> n = new java.util.TreeMap<>();
            for (var e : l.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, area, x -> !(x instanceof net.minecraft.world.entity.player.Player)))
                n.merge(e.getType().builtInRegistryHolder().key().location().getPath() + (e instanceof com.lanterna.lore.entity.RaceEntity re ? ":" + re.role() : ""), 1, Integer::sum);
            glog("seres: " + n);
            int forjas = 0, tijolos = 0;
            int y = com.lanterna.cidade.CidadeUnica.planta(l, com.lanterna.lore.PlanetLore.RYUT).y;
            var m = new net.minecraft.core.BlockPos.MutableBlockPos();
            for (int x = -230; x <= 230; x += 1) for (int z = -100; z <= 360; z += 1) for (int dy = -1; dy <= 3; dy++) {
                m.set(x, y + dy, z);
                if (!l.isLoaded(m)) continue;
                var st = l.getBlockState(m);
                if (st.is(com.lanterna.lore.LoreBlocks.FORJA.get())) forjas++;
                if (st.is(net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE_BRICKS) && Math.hypot(x - h.getX(), z - h.getZ()) > 40) tijolos++;
            }
            glog("forjas=" + forjas + " tijolos_fora_do_santuario=" + tijolos);
        }));
        at(20, () -> shot("ryut_santuario"));
        at(10, () -> server(sp -> { var h = com.lanterna.lore.PlanetLore.HUB; sp.teleportTo(h.getX() + 0.5, sp.getY() + 80, h.getZ() + 120.5); sp.setXRot(40); }));
        at(120, () -> shot("ryut_longe"));
        at(10, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.49.6: linha da Purificação, prazo, Arauto ceifa 100%, Arauto no PvP. */
    private static void scenePurificacao() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        Object[] arauto = {null};
        java.util.function.Function<net.minecraft.server.level.ServerPlayer, String> estado = sp -> {
            var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            var anel = com.lanterna.power.EquipmentHelper.ring(sp);
            return "morte=" + d.morte() + " anel=" + com.lanterna.item.PowerRingItem.getCorps(anel).getPath() + " corrupcao=" + com.lanterna.item.PowerRingItem.getCorrupcao(anel)
                    + " purif_1=" + d.isActive("purif_1") + " morte_1=" + d.isActive("morte_1") + " restam=" + String.format("%.4f", com.lanterna.morte.Corrupcao.horasRestantes(sp)) + "h";
        };
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(20, () -> { cmd("gamemode survival"); cmd("lantern ring green"); cmd("effect clear @s"); });
        // 1) corrompido: as duas linhas e o prazo; prazo curtinho para ver a Morte tomar
        at(30, () -> server(sp -> {
            var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            d.setMorte(0); d.completed().removeIf(k -> k.startsWith("purif_") || k.startsWith("morte_"));
            com.lanterna.LanternaConfig.PURIFICACAO_MINUTOS.set(0.24);   // ~14 s
            com.lanterna.morte.Corrupcao.corromper(sp, d);
        }));
        at(60, () -> server(sp -> glog("corrompido: " + estado.apply(sp))));
        at(400, () -> server(sp -> glog("prazo acabou: " + estado.apply(sp))));
        // 2) de novo, agora purificando
        at(10, () -> cmd("lantern corrupcao 0"));
        at(20, () -> server(sp -> {
            var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            d.setMorte(0); d.completed().removeIf(k -> k.startsWith("purif_") || k.startsWith("morte_"));
            com.lanterna.LanternaConfig.PURIFICACAO_MINUTOS.set(30.0);
            com.lanterna.morte.Corrupcao.corromper(sp, d);
        }));
        at(60, () -> server(sp -> { glog("corrompido de novo: " + estado.apply(sp)); com.lanterna.morte.Corrupcao.purificar(sp, com.lanterna.mission.LoreCapability.get(sp).orElse(null)); }));
        at(60, () -> server(sp -> glog("purificado: " + estado.apply(sp) + " protecao=" + sp.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG).getInt("lanterna_purificado"))));
        // 3) o Arauto mata: 100%, mesmo protegido e de nível baixo
        at(10, () -> server(sp -> {
            com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> d.setXp(com.lanterna.tropa.Nivel.total(5)));
            var fake = net.minecraftforge.common.util.FakePlayerFactory.get(sp.serverLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.fromString("22222222-2222-3333-4444-555555555555"), "Arauto"));
            fake.setPos(sp.getX() + 2, sp.getY(), sp.getZ());
            var negra = com.lanterna.corps.BuiltinCorps.BLACK;
            com.lanterna.capability.ModCapabilities.get(fake).ifPresent(r -> { r.equipment().setStackInSlot(0, com.lanterna.item.PowerRingItem.create(negra.id(), negra.color(), -1)); r.refresh(negra.id(), negra.color(), 1000, 1000); });
            com.lanterna.mission.LoreCapability.get(fake).ifPresent(d -> { d.setMorte(3); d.setXp(com.lanterna.tropa.Nivel.total(150)); });
            arauto[0] = fake;
            glog("arauto? " + com.lanterna.morte.AnelPreto.arauto(fake));
            for (int i = 0; i < 8 && sp.isAlive(); i++) { sp.invulnerableTime = 0; sp.hurt(sp.damageSources().playerAttack(fake), 99999f); }
            glog("morreu? " + !sp.isAlive());
        }));
        at(40, () -> { mc.player.respawn(); mc.setScreen(null); });
        at(80, () -> server(sp -> glog("ceifado pelo Arauto: " + estado.apply(sp))));
        // 4) PvP contra o Arauto: sem anel e de nível menor não fere; de nível igual fere pouco; o Branco fere mais
        at(10, () -> cmd("lantern ring black"));
        at(10, () -> cmd("lantern corrupcao 0"));
        Object[][] casos = {{100, null, 150}, {149, "green", 150}, {150, "green", 150}, {150, "white", 150}, {150, "green", 150, "alvoVerde"}};
        for (Object[] c : casos) {
            at(30, () -> server(sp -> {
                if (c.length > 3) sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring green");
                com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> d.setXp(com.lanterna.tropa.Nivel.total((int) c[2])));
                com.lanterna.tropa.Nivel.aplicar(sp);
                var fake = (net.minecraft.server.level.ServerPlayer) arauto[0];
                com.lanterna.mission.LoreCapability.get(fake).ifPresent(d -> { d.setMorte(0); d.setXp(com.lanterna.tropa.Nivel.total((int) c[0])); });
                com.lanterna.capability.ModCapabilities.get(fake).ifPresent(r -> {
                    if (c[1] == null) { r.equipment().setStackInSlot(0, net.minecraft.world.item.ItemStack.EMPTY); r.unequip(); }
                    else { var co = com.lanterna.corps.BuiltinCorps.valueOf(((String) c[1]).toUpperCase()); r.equipment().setStackInSlot(0, com.lanterna.item.PowerRingItem.create(co.id(), co.color(), -1)); r.refresh(co.id(), co.color(), 1000, 1000); }
                });
            }));
            at(30, () -> server(sp -> {
                sp.setHealth(sp.getMaxHealth());
                sp.invulnerableTime = 0;
                float h0 = sp.getHealth();
                com.lanterna.combate.Equilibrio.ferirComPoder(sp, sp.damageSources().playerAttack((net.minecraft.world.entity.player.Player) arauto[0]), 25f);
                float tirou = h0 - sp.getHealth();
                glog(String.format("PVP %s nv%s -> %s nv%s | tira %.2f de %.0f | golpes %s", c[1] == null ? "sem anel" : c[1], c[0], c.length > 3 ? "verde" : "ARAUTO", c[2],
                        tirou, sp.getMaxHealth(), tirou <= 0 ? "IMUNE" : String.valueOf((int) Math.ceil(sp.getMaxHealth() / tirou))));
            }));
        }
        at(10, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.49.5: marcador e colunas de luz dos três núcleos de Hanks. */
    private static void sceneHanksNucleos() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.renderDistance().set(12); cmd("gamemode creative"); cmd("gamerule doMobSpawning false"); cmd("lantern ring yellow"); });
        at(20, () -> server(sp -> {
            sp.getPersistentData().putInt("lanterna_hanks_nucleos", 0);
            com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> { d.completed().remove("hanks_2"); d.completed().remove("hanks_3"); });
            com.lanterna.fonte.FonteDados.chamado(sp, "hanks:nucleos", 0);
            com.lanterna.mission.MissionManager.start(sp, "hanks_2");
            com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> { d.setTracked("hanks_2"); com.lanterna.mission.MissionManager.sync(sp, d); });
            var l = sp.server.getLevel(com.lanterna.space.SpaceBodies.byId("hanks").dimension());
            sp.teleportTo(l, -40.5, 60, -60.5, 0, 10); sp.getAbilities().flying = true; sp.onUpdateAbilities();
        }));
        at(300, () -> {
            glog("mundo=" + mc.level.dimension().location() + " ativa hanks_2? " + com.lanterna.client.mission.ClientLoreData.DATA.isActive("hanks_2") + " acompanhada=" + com.lanterna.client.mission.ClientLoreData.DATA.tracked()
                    + " missao=" + com.lanterna.mission.Missions.get("hanks_2"));
            var t = com.lanterna.client.mission.Waypoints.current();
            glog("marcador: " + (t == null ? "nenhum" : t.hint().getString() + " em " + t.pos() + " a " + Math.round(t.distance()) + " blocos"));
        });
        at(5, () -> shot("hanks_nucleos_marcador"));
        // liga o núcleo apontado e vê o marcador pular para o próximo
        at(5, () -> server(sp -> { var t = com.lanterna.client.mission.Waypoints.current(); if (t != null) sp.teleportTo(t.pos().x, t.pos().y - 1, t.pos().z); }));
        at(200, () -> { var t = com.lanterna.client.mission.Waypoints.current();
            server(sp -> glog("servidor: nucleos=" + sp.getPersistentData().getInt("lanterna_hanks_nucleos") + " pos=" + sp.blockPosition().toShortString()));
            glog("depois de ligar um: " + (t == null ? "nenhum" : t.hint().getString() + " a " + Math.round(t.distance()) + " blocos")); });
        at(10, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.49.4: a Terra inteira acima do chão do espaço; sair e voltar. */
    private static void sceneTerraEspaco() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(30, () -> { cmd("gamemode creative"); cmd("lantern ring green"); cmd("lantern corrupcao 0"); });
        at(30, () -> { cmd("lantern full"); server(sp -> { com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); if (!r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); });
            sp.teleportTo(sp.server.overworld(), 0.5, com.lanterna.space.SpaceTravel.EXIT_HEIGHT + 5, 0.5, 0, 0); }); });
        at(80, () -> server(sp -> { var e = com.lanterna.space.SpaceBodies.EARTH;
            glog("no espaco: mundo=" + sp.level().dimension().location() + " pos=" + sp.blockPosition().toShortString() + " distancia ao centro da Terra=" + Math.round(sp.position().distanceTo(e.center()))
                    + " (raio " + e.radius() + ") fundo da Terra y=" + (e.center().y - e.radius()));
            sp.connection.teleport(sp.getX() + 900, e.center().y + 120, sp.getZ() + 900, 135, 8); }));
        at(80, () -> { mc.options.hideGui = true; shot("terra_espaco_lado"); });
        at(5, () -> server(sp -> { var a = com.lanterna.space.SpaceBodies.arrivalFromEarth(0, 0); sp.connection.teleport(a.x, a.y, a.z, 90, 55); }));
        at(60, () -> shot("terra_espaco_cima"));
        at(5, () -> { mc.options.hideGui = false; server(sp -> sp.connection.teleport(0.5, 760, 0.5, 0, 90)); });
        at(10, () -> server(sp -> sp.connection.teleport(0.5, 740, 0.5, 0, 90)));
        at(60, () -> server(sp -> glog("desceu na Terra: mundo=" + sp.level().dimension().location() + " pos=" + sp.blockPosition().toShortString())));
        at(10, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.49.3: Portador Negro (convertido pelo Arauto) e o Anel Preto único. */
    private static void scenePortador() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("gamemode creative"); cmd("lantern corrupcao 0"); });
        at(10, () -> cmd("execute in minecraft:overworld run tp @s 0 200 0"));
        at(40, () -> server(sp -> {
            var l = sp.serverLevel();
            for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) {
                l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, 199, z), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());
                for (int y = 200; y < 210; y++) l.setBlock(new net.minecraft.core.BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
            sp.teleportTo(l, 0.5, 200, 0.5, 0, 0);
            com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> { d.setMorte(0); d.setXp(com.lanterna.tropa.Nivel.total(60)); });
            com.lanterna.tropa.Nivel.aplicar(sp);
        }));
        at(10, () -> cmd("lantern ring red"));
        at(30, () -> server(sp -> { var r = com.lanterna.capability.ModCapabilities.get(sp).orElse(null); if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp);
            glog("antes: vida max " + sp.getMaxHealth() + " cor " + Integer.toHexString(r.color()) + " roda=" + com.lanterna.construct.ConstructType.daRoda(r.corps(), r.corrupcao() == 2).size()); }));
        at(10, () -> cmd("lantern converter Dev"));
        at(60, () -> server(sp -> {
            var r = com.lanterna.capability.ModCapabilities.get(sp).orElse(null);
            var anel = com.lanterna.power.EquipmentHelper.ring(sp);
            var roda = com.lanterna.construct.ConstructType.daRoda(r.corps(), r.corrupcao() == 2);
            glog("portador: tropa=" + r.corps() + " corrupcao=" + r.corrupcao() + " cor=" + Integer.toHexString(r.color()) + " morte=" + com.lanterna.mission.LoreCapability.get(sp).map(d -> d.morte()).orElse(-1)
                    + " vida max " + sp.getMaxHealth() + " dano x" + com.lanterna.combate.Supremos.dano(r.corps(), sp) + " roda=" + roda.size()
                    + " farejar=" + roda.contains(com.lanterna.construct.ConstructType.FAREJAR) + " drenar=" + roda.contains(com.lanterna.construct.ConstructType.DRENAR)
                    + " ceifa=" + roda.contains(com.lanterna.construct.ConstructType.CEIFA) + " mortalha=" + roda.contains(com.lanterna.construct.ConstructType.MORTALHA)
                    + " napalm(vermelho)=" + roda.contains(com.lanterna.construct.ConstructType.NAPALM) + " arauto=" + com.lanterna.morte.AnelPreto.arauto(sp) + " portador=" + com.lanterna.morte.AnelPreto.portador(sp));
        }));
        // anel único: outro dono registrado bloqueia a forja
        at(10, () -> server(sp -> {
            var fake = net.minecraftforge.common.util.FakePlayerFactory.get(sp.serverLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.fromString("11111111-2222-3333-4444-555555555555"), "Arauto"));
            com.lanterna.morte.AnelPreto.registrar(fake);
            com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> d.setMorte(3));
            glog("anel unico: dono=" + com.lanterna.morte.AnelPreto.nomeDono(sp.server) + " eu posso forjar? " + com.lanterna.morte.Corrupcao.podeForjar(sp));
            com.lanterna.morte.AnelPreto.liberar(sp.server);
            glog("liberado: dono=" + com.lanterna.morte.AnelPreto.nomeDono(sp.server) + " eu posso forjar? " + com.lanterna.morte.Corrupcao.podeForjar(sp));
            com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> d.setMorte(com.lanterna.morte.Corrupcao.PORTADOR));
        }));
        // visual: traje preto, construto preto, roda
        at(10, () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); mc.options.fov().set(40); });
        at(40, () -> shot("portador_traje"));
        at(5, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); });
        at(10, () -> server(sp -> { sp.setYRot(0); sp.setXRot(-10); sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), 0, -10); }));
        at(10, () -> { cmd("lantern affinity 3000"); cmd("lantern full"); });
        at(20, () -> server(sp -> { com.lanterna.construct.Constructs.cast(sp, "martelo"); }));
        at(4, () -> server(sp -> glog("construtos: " + sp.serverLevel().getEntitiesOfClass(com.lanterna.construct.ConstructEntity.class, sp.getBoundingBox().inflate(20)).stream()
                .map(e -> Integer.toHexString(e.color())).toList())));
        at(2, () -> shot("portador_construto"));
        at(10, () -> server(sp -> com.lanterna.construct.Constructs.cast(sp, "drenar")));
        at(30, () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            com.lanterna.client.construct.ConstructWheelScreen.pinned = true; mc.setScreen(new com.lanterna.client.construct.ConstructWheelScreen()); });
        at(20, () -> shot("portador_roda"));
        at(5, () -> { com.lanterna.client.construct.ConstructWheelScreen.pinned = false; mc.setScreen(null); });
        at(10, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.49.2: PvP medido com um rival simulado (FakePlayer): golpes para matar em cada nível e a imunidade do Negro. */
    private static void scenePvpNivel() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        Object[] rival = {null};
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(20, () -> { cmd("gamemode survival"); cmd("lantern corrupcao 0"); cmd("effect clear @s"); });
        at(20, () -> server(sp -> {
            var fake = net.minecraftforge.common.util.FakePlayerFactory.get(sp.serverLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.fromString("11111111-2222-3333-4444-555555555555"), "Rival"));
            fake.setPos(sp.getX() + 2, sp.getY(), sp.getZ());
            rival[0] = fake;
            glog("rival: anel cap=" + com.lanterna.capability.ModCapabilities.get(fake).isPresent() + " lore cap=" + com.lanterna.mission.LoreCapability.get(fake).isPresent());
        }));
        // {nível do rival, Tropa do rival, nível meu, minha Tropa, dano cru}
        Object[][] casos = {
                {30, "red", 30, "green", 13f}, {150, "red", 150, "green", 25f}, {150, "red", 30, "green", 25f}, {30, "red", 150, "green", 13f},
                {60, "red", 60, "green", 16f}, {100, "red", 100, "green", 20f},
                {150, "green", 150, "black", 25f}, {100, "green", 150, "black", 20f}, {10, "white", 150, "black", 11f}, {150, "white", 150, "black", 25f}};
        for (Object[] c : casos) {
            at(10, () -> cmd("lantern ring " + c[3]));
            at(30, () -> server(sp -> {
                com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> d.setXp(com.lanterna.tropa.Nivel.total((int) c[2])));
                com.lanterna.tropa.Nivel.aplicar(sp);
                var fake = (net.minecraft.server.level.ServerPlayer) rival[0];
                com.lanterna.mission.LoreCapability.get(fake).ifPresent(d -> d.setXp(com.lanterna.tropa.Nivel.total((int) c[0])));
                var corps = com.lanterna.corps.BuiltinCorps.valueOf(((String) c[1]).toUpperCase());
                com.lanterna.capability.ModCapabilities.get(fake).ifPresent(r -> { r.equipment().setStackInSlot(0, com.lanterna.item.PowerRingItem.create(corps.id(), corps.color(), -1)); r.refresh(corps.id(), corps.color(), 1000, 1000); });
            }));
            at(30, () -> server(sp -> {
                sp.setHealth(sp.getMaxHealth());
                float antes = sp.getHealth();
                float soma = 0; int n = 0;
                for (int i = 0; i < 5; i++) {
                    sp.invulnerableTime = 0;
                    float h0 = sp.getHealth();
                    com.lanterna.combate.Equilibrio.ferirComPoder(sp, sp.damageSources().playerAttack((net.minecraft.world.entity.player.Player) rival[0]), (float) c[4]);
                    soma += h0 - sp.getHealth(); n++;
                    sp.setHealth(sp.getMaxHealth());
                }
                float media = soma / n;
                glog(String.format("PVP rival nv%s %s -> eu nv%s %s | dano cru %.0f | tira %.2f de %.0f (%.1f%%) | golpes p/ matar %s",
                        c[0], c[1], c[2], c[3], (float) c[4], media, sp.getMaxHealth(), 100 * media / sp.getMaxHealth(), media <= 0 ? "IMUNE" : String.valueOf((int) Math.ceil(sp.getMaxHealth() / media))));
            }));
        }
        at(10, () -> server(sp -> glog("perfil: dano preto x" + com.lanterna.combate.Supremos.dano(com.lanterna.corps.BuiltinCorps.BLACK.id(), sp) + " branco x" + com.lanterna.combate.Supremos.dano(com.lanterna.corps.BuiltinCorps.WHITE.id(), sp)
                + " vida max agora " + sp.getMaxHealth() + " armadura " + sp.getArmorValue())));
        at(10, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.49.1: morto por um Lanterna Negro (NPC) com chance 100%: renasce convertido. */
    private static void sceneConversao() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(30, () -> { cmd("gamemode survival"); cmd("lantern ring blue"); cmd("lantern corrupcao 0"); cmd("time set 6000"); });
        at(30, () -> { cmd("lantern full"); server(sp -> {
            com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> d.setMorte(0));
            com.lanterna.LanternaConfig.MORTE_CHANCE_CEIFADOR.set(1.0);
            com.lanterna.LanternaConfig.MORTE_CHANCE.set(1.0);
            var npc = com.lanterna.especies.EspeciesEntities.LANTERNA_NPC.get().create(sp.serverLevel());
            npc.setup(com.lanterna.especies.Especie.values()[0], 1, com.lanterna.especies.Especie.Papel.values()[0], com.lanterna.corps.BuiltinCorps.BLACK, null, false, false);
            npc.moveTo(sp.getX() + 3, sp.getY(), sp.getZ(), 0, 0);
            sp.serverLevel().addFreshEntity(npc);
            glog("antes: morte=" + com.lanterna.mission.LoreCapability.get(sp).map(d -> d.morte()).orElse(-1) + " npc=" + npc.tropa());
            sp.hurt(sp.damageSources().mobAttack(npc), 99999f);
        }); });
        at(40, () -> { mc.player.respawn(); mc.setScreen(null); });
        at(80, () -> server(sp -> {
            var anel = com.lanterna.power.EquipmentHelper.ring(sp);
            glog("depois: morte=" + com.lanterna.mission.LoreCapability.get(sp).map(d -> d.morte()).orElse(-1) + " anel=" + com.lanterna.item.PowerRingItem.getCorps(anel)
                    + " corrupcao=" + com.lanterna.item.PowerRingItem.getCorrupcao(anel) + " origem=" + com.lanterna.item.PowerRingItem.getOrigem(anel));
        }));
        at(10, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.49.1: anel e traje corrompidos (1) e convertidos em Lanterna Negro (2). */
    private static void sceneCorrupcao() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = true;
            cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("execute in minecraft:overworld run weather clear 100000"); cmd("gamemode creative"); });
        at(10, () -> cmd("execute in minecraft:overworld run tp @s 0 200 0"));
        at(60, () -> server(sp -> {
            var l = sp.serverLevel();
            for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) {
                l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, 199, z), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());
                for (int y = 200; y < 210; y++) l.setBlock(new net.minecraft.core.BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
            sp.teleportTo(l, 0.5, 200, 0.5, 0, 0);
        }));
        // 1) os anéis de perto: limpo, corrompido e convertido, de algumas Tropas
        at(10, () -> mc.setScreen(new net.minecraft.client.gui.screens.Screen(net.minecraft.network.chat.Component.literal("aneis")) {
            @Override public void render(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float pt) {
                g.fill(0, 0, width, height, 0xFF30343A);
                String[] cs = {"green", "yellow", "red", "blue", "violet", "indigo", "orange"};
                for (int i = 0; i < cs.length; i++) for (int e = 0; e < 3; e++) {
                    var c = com.lanterna.corps.BuiltinCorps.valueOf(cs[i].toUpperCase());
                    var st = e == 2 ? com.lanterna.item.PowerRingItem.create(com.lanterna.corps.BuiltinCorps.BLACK.id(), com.lanterna.corps.BuiltinCorps.BLACK.color(), -1)
                            : com.lanterna.item.PowerRingItem.create(c.id(), c.color(), -1);
                    if (e > 0) com.lanterna.item.PowerRingItem.setCorrupcao(st, e, e == 2 ? c.id() : null);
                    g.pose().pushPose();
                    g.pose().translate(14 + i * 88, 14 + e * 110, 0);
                    g.pose().scale(4.5f, 4.5f, 1f);
                    g.renderItem(st, 0, 0);
                    g.pose().popPose();
                }
            }
        }));
        at(20, () -> { mc.options.guiScale().set(1); mc.resizeDisplay(); });
        at(20, () -> shot("corrupcao_aneis"));
        at(5, () -> { mc.options.guiScale().set(0); mc.resizeDisplay(); });
        at(5, () -> mc.setScreen(null));
        at(10, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); mc.options.fov().set(40); });
        float[] giro = {0};
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.RenderPlayerEvent.Pre ev) -> {
            var pl = ev.getEntity();
            pl.yBodyRot = pl.yBodyRotO = pl.getYRot() + giro[0];
            pl.yHeadRot = pl.yHeadRotO = pl.getYRot() + giro[0];
        });
        String[][] casos = {{"green", "padrao"}, {"red", "a"}};
        for (String[] c : casos) {
            at(10, () -> server(sp -> { sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring " + c[0]);
                com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); }); }));
            at(5, () -> { var sc = new com.lanterna.client.visual.PerfilScreen(com.lanterna.client.visual.PerfilScreen.Aba.VISUAL); mc.setScreen(sc); sc.escolher(c[1], 0); mc.setScreen(null); });
            for (int nivel = 0; nivel <= 2; nivel++) {
                int nv = nivel;
                at(10, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern corrupcao " + nv)));
                at(30, () -> server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp);
                    glog("corrupcao " + c[0] + " nivel " + nv + ": tropa=" + r.corps() + " corrupcao=" + r.corrupcao() + " origem=" + r.origem()); })));
                for (int ang : new int[]{0, 180}) {
                    at(5, () -> giro[0] = ang);
                    at(40, () -> shot("corrupcao_" + c[0] + "_" + c[1] + "_n" + nv + "_" + ang));
                }
            }
            at(10, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern corrupcao 0")));
        }
        // primeira pessoa com o anel convertido
        at(10, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern corrupcao 2")));
        at(30, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); mc.player.getInventory().selected = 8; });
        at(30, () -> shot("corrupcao_braco"));
        at(10, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.49: Guia do Portador, capítulo por capítulo. */
    private static void sceneGuia() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(30, () -> { cmd("time set 6000"); cmd("lantern ring " + System.getProperty("lanterna.lugar", "green")); com.lanterna.client.guia.GuiaProgresso.zerar(); });
        at(140, () -> shot("guia_aviso"));
        java.util.List<com.lanterna.client.guia.GuiaDados.Capitulo> caps = new java.util.ArrayList<>();
        at(5, () -> { caps.addAll(com.lanterna.client.guia.GuiaDados.capitulos()); glog("guia: capitulos=" + caps.size()); mc.setScreen(new com.lanterna.client.guia.GuiaScreen()); });
        at(20, () -> shot("guia_00_inicio"));
        String[] alvos = System.getProperty("lanterna.guiaPaginas", "inicio:1,anel:1,voo:1,construtos:0,chefes:1,chefes:2,lendarios:0,receitas:0,receitas:2,receitas:3,branco:1,morte:1,prepare:0,noite:0").split(",");
        int n = 0;
        for (String a : alvos) {
            String[] cp = a.split(":");
            int idx = ++n;
            at(15, () -> { var s = com.lanterna.client.guia.GuiaScreen.em(cp[0]); mc.setScreen(s);
                for (int i = 0; i < Integer.parseInt(cp[1]); i++) s.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT, 0, 0); });
            at(25, () -> shot(String.format("guia_%02d_%s_%s", idx, cp[0], cp[1])));
        }
        at(10, () -> { mc.screen.mouseScrolled(400, 150, -10); });
        at(15, () -> shot("guia_99_rolado"));
        at(10, () -> { mc.setScreen(null); glog("FIM"); mc.stop(); });
    }

    /** 0.49: luz da aura no chão debaixo d'água e em blocos que não são inteiros. */
    private static void sceneLuzAgua() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { cmd("gamerule doDaylightCycle false"); cmd("time set 18000"); cmd("gamemode creative"); cmd("kill @e[type=!player]"); });
        at(20, () -> cmd("lantern ring red"));
        at(30, () -> { cmd("lantern full"); server(sp -> {
            var l = sp.serverLevel();
            int y0 = -52;
            for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) for (int y = y0 - 8; y <= y0 + 6; y++)
                l.setBlock(new net.minecraft.core.BlockPos(500 + x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            // piscina: chão de areia, 7 de fundo, com capim marinho
            for (int x = -12; x <= 0; x++) for (int z = -12; z <= 12; z++) {
                for (int y = y0 - 12; y <= y0 - 8; y++) l.setBlock(new net.minecraft.core.BlockPos(500 + x, y, z), net.minecraft.world.level.block.Blocks.SMOOTH_SANDSTONE.defaultBlockState(), 2);
                for (int y = y0 - 7; y <= y0 - 1; y++) l.setBlock(new net.minecraft.core.BlockPos(500 + x, y, z), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 2);
                if ((x * 7 + z * 3) % 5 == 0) l.setBlock(new net.minecraft.core.BlockPos(500 + x, y0 - 7, z), net.minecraft.world.level.block.Blocks.SEAGRASS.defaultBlockState(), 2);
            }
            for (int x = -13; x <= 1; x++) for (int z = -13; z <= 13; z++) for (int y = y0 - 12; y <= y0 - 1; y++)
                if (x == -13 || x == 1 || z == -13 || z == 13) l.setBlock(new net.minecraft.core.BlockPos(500 + x, y, z), net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState(), 2);
            // margem: caminho de terra, lajes e terra arada
            for (int x = 2; x <= 12; x++) for (int z = -12; z <= 12; z++) {
                l.setBlock(new net.minecraft.core.BlockPos(500 + x, y0 - 2, z), net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(), 2);
                var b = z < -4 ? net.minecraft.world.level.block.Blocks.DIRT_PATH : z < 4 ? net.minecraft.world.level.block.Blocks.SMOOTH_STONE_SLAB : net.minecraft.world.level.block.Blocks.FARMLAND;
                l.setBlock(new net.minecraft.core.BlockPos(500 + x, y0 - 1, z), b.defaultBlockState(), 2);
            }
            com.lanterna.visual.Visual.definir(sp, com.lanterna.visual.Visual.traje(sp), com.lanterna.visual.Visual.mascara(sp), com.lanterna.visual.Visual.ILUMINAR);
            sp.connection.teleport(494.5, y0 - 4, 0.5, -90, 60);
        }); });
        at(20, () -> server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); })));
        at(20, () -> server(sp -> sp.connection.teleport(494.5, -56, 0.5, -90, 60)));
        for (int i = 0; i < 60; i++) at(10, () -> { mc.player.setXRot(60); mc.player.setYRot(-90); mc.player.xRotO = 60; mc.player.yRotO = -90; });
        at(1, () -> cmd("time set 6000"));
        at(20, () -> { mc.player.setXRot(60); mc.player.setYRot(-90); shot("luz_agua_dia"); });
        at(1, () -> cmd("time set 18000"));
        at(20, () -> { mc.player.setXRot(60); mc.player.setYRot(-90); });
        at(1, () -> { glog("agua: pos=" + mc.player.position() + " pitch=" + mc.player.getXRot() + " cam=" + mc.options.getCameraType() + " bloco=" + mc.level.getBlockState(mc.player.blockPosition()) + " abaixo=" + mc.level.getBlockState(mc.player.blockPosition().below(3)) + " chao4=" + mc.level.getBlockState(mc.player.blockPosition().below(4)) + " chao5=" + mc.level.getBlockState(mc.player.blockPosition().below(5))
                + " faces=" + com.lanterna.client.aura.ClienteLuzAura.faces + " luzChao=" + mc.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, mc.player.blockPosition().below(3))
                + " luzCabeca=" + mc.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, mc.player.blockPosition().above()) + " blocoLuz=" + net.minecraft.core.BlockPos.betweenClosedStream(mc.player.blockPosition().offset(-1,-2,-1), mc.player.blockPosition().offset(1,3,1)).filter(q -> mc.level.getBlockState(q).is(net.minecraft.world.level.block.Blocks.LIGHT)).map(net.minecraft.core.BlockPos::toShortString).toList()
                + " particulas=" + mc.particleEngine.countParticles()); shot("luz_agua_fundo"); });
        at(20, () -> server(sp -> sp.connection.teleport(493.5, -58.5, 0.5, 30, 75)));
        at(50, () -> shot("luz_agua_capim"));
        at(20, () -> server(sp -> sp.connection.teleport(506.5, -51, 0.5, 0, 55)));
        at(50, () -> { glog("chao: faces=" + com.lanterna.client.aura.ClienteLuzAura.faces); shot("luz_chao_parcial"); });
        at(20, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.48.12: poderes de controle dos chefes, faróis do Morrow, lendários (nível 50), construtos da Morte e do Branco. */
    private static void sceneV4812() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        Object[] boss = {null};
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("gamemode survival"); cmd("gamerule doMobSpawning false");
            cmd("lantern reset"); cmd("execute in minecraft:overworld run tp @s 0 -60 0"); cmd("kill @e[type=!player]"); });
        at(20, () -> cmd("lantern ring green"));
        at(40, () -> { cmd("lantern full"); cmd("effect give @s resistance 100000 4 true"); cmd("effect give @s regeneration 100000 4 true"); });
        at(20, () -> server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); })));
        at(20, () -> server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); })));
        // ---- 1) chefe comum: Silêncio, Prisão, Queda ----
        at(10, () -> server(sp -> { var b = com.lanterna.lore.LoreEntities.VORGATH.get().create(sp.serverLevel());
            b.moveTo(sp.getX() + 8, sp.getY(), sp.getZ(), 0, 0); sp.serverLevel().addFreshEntity(b); b.setTarget(sp); boss[0] = b;
            glog("vorgath vida max=" + b.getMaxHealth() + " armadura=" + b.getArmorValue()); }));
        for (int i = 0; i < 12; i++) at(60, () -> server(sp -> {
            var t = sp.getPersistentData(); long g = sp.level().getGameTime();
            boolean voo = com.lanterna.capability.ModCapabilities.get(sp).map(r -> r.flightEnabled()).orElse(false);
            com.lanterna.construct.Constructs.cast(sp, "punho");
            glog("controle: silencio=" + com.lanterna.lore.entity.boss.Controle.silenciado(sp) + " preso=" + (g < t.getLong(com.lanterna.lore.entity.boss.Controle.PRESO))
                    + " semVoo=" + com.lanterna.lore.entity.boss.Controle.semVoo(sp) + " voo=" + voo + " pos=" + sp.blockPosition().toShortString() + " vida=" + sp.getHealth());
            if (boss[0] instanceof net.minecraft.world.entity.LivingEntity b) b.setPos(sp.getX() + 8, sp.getY(), sp.getZ());
        }));
        at(10, () -> server(sp -> { if (boss[0] instanceof net.minecraft.world.entity.Entity b) b.discard(); }));
        // ---- 2) Morrow: cinco faróis ----
        at(20, () -> server(sp -> { var b = com.lanterna.lore.LoreEntities.MORROW.get().create(sp.serverLevel());
            b.moveTo(sp.getX() + 6, sp.getY(), sp.getZ(), 0, 0); sp.serverLevel().addFreshEntity(b); b.setTarget(sp); boss[0] = b; }));
        at(40, () -> server(sp -> { if (boss[0] instanceof net.minecraft.world.entity.LivingEntity b) b.setHealth(b.getMaxHealth() * 0.45f); }));
        at(60, () -> server(sp -> glog("morrow farois=" + net.minecraft.core.BlockPos.betweenClosedStream(sp.blockPosition().offset(-30, -12, -30), sp.blockPosition().offset(30, 12, 30))
                .filter(q -> sp.level().getBlockState(q).is(com.lanterna.lore.LoreBlocks.FAROL_PEROLA.get())).count())));
        at(10, () -> shot("v4812_morrow"));
        at(10, () -> server(sp -> { if (boss[0] instanceof net.minecraft.world.entity.Entity b) b.discard(); }));
        // ---- 3) lendário: inimigo abaixo do 50 é jogado para fora ----
        at(20, () -> server(sp -> { boss[0] = com.lanterna.lendarios.Lendarios.surgir(sp.serverLevel(), com.lanterna.lendarios.Lendario.MAO_NEGRA, sp.blockPosition().offset(12, 0, 0));
            glog("nivel antes=" + com.lanterna.tropa.Nivel.nivel(sp)); }));
        at(40, () -> server(sp -> glog("inimigo fraco: mundo=" + sp.level().dimension().location() + " vida=" + sp.getHealth())));
        at(20, () -> cmd("lantern ring black"));
        at(30, () -> server(sp -> sp.teleportTo(sp.server.overworld(), 0.5, -60, 0.5, 0, 0)));
        at(40, () -> server(sp -> { var r = com.lanterna.lendarios.Lendarios.interagir(sp, (com.lanterna.especies.LanternaEntity) boss[0]);
            glog("aliado fraco: interagir=" + r + " mundo=" + sp.level().dimension().location()); }));
        at(10, () -> server(sp -> com.lanterna.tropa.Nivel.addXp(sp, com.lanterna.tropa.Nivel.total(61), null)));
        at(10, () -> cmd("lantern ring green"));
        at(30, () -> { cmd("lantern full"); server(sp -> { glog("nivel agora=" + com.lanterna.tropa.Nivel.nivel(sp));
            var le = (com.lanterna.especies.LanternaEntity) boss[0]; sp.teleportTo(le.getX() - 8, le.getY(), le.getZ());
            le.setTarget(sp); glog("lendario em " + le.blockPosition().toShortString() + " jogador em " + sp.blockPosition().toShortString()); }); });
        int[] construtos = {0};
        for (int i = 0; i < 15; i++) at(20, () -> server(sp -> {
            construtos[0] += sp.serverLevel().getEntitiesOfClass(com.lanterna.construct.ConstructEntity.class, sp.getBoundingBox().inflate(40)).size();
            ((com.lanterna.especies.LanternaEntity) boss[0]).setTarget(sp); }));
        at(10, () -> server(sp -> glog("lendario nivel 60: mundo=" + sp.level().dimension().location() + " construtos vistos=" + construtos[0] + " vida=" + sp.getHealth())));
        at(5, () -> shot("v4812_lendario"));
        at(10, () -> server(sp -> { ((net.minecraft.world.entity.Entity) boss[0]).discard(); cmd("kill @e[type=!player]"); }));
        // ---- 4) construtos da Morte ----
        at(20, () -> cmd("lantern ring black"));
        at(10, () -> server(sp -> sp.teleportTo(sp.server.overworld(), 300.5, -60, 300.5, -90, 5)));
        at(30, () -> { cmd("lantern full"); cmd("lantern affinity 3000"); cmd("summon minecraft:husk ~6 ~ ~ {NoAI:1b}"); cmd("summon minecraft:husk ~6 ~ ~3 {NoAI:1b}"); });
        at(20, () -> server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); })));
        at(10, () -> { server(sp -> { sp.setYRot(-90); sp.setXRot(5); sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), -90, 5); }); });
        for (String id : new String[]{"farejar", "drenar", "mortalha", "tumulo", "ceifa"})
            at(30, () -> server(sp -> { var z = sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class, sp.getBoundingBox().inflate(12));
                float antes = z.isEmpty() ? -1 : z.get(0).getHealth();
                var rr = com.lanterna.capability.ModCapabilities.get(sp).orElse(null);
                glog("  pre " + id + ": poder=" + rr.powerActive() + " tropa=" + rr.corps() + " carga=" + rr.charge() + " nivelAfin=" + com.lanterna.construct.Constructs.level(sp)
                        + " olhando=" + (com.lanterna.construct.Constructs.lookedEntity(sp, 24) == null ? "-" : com.lanterna.construct.Constructs.lookedEntity(sp, 24).getType().toShortString()));
                com.lanterna.construct.Constructs.cast(sp, id);
                glog("morte " + id + ": zumbi " + antes + " -> " + (z.isEmpty() ? -1 : z.get(0).getHealth()) + " efeitos=" + (z.isEmpty() ? "" : z.get(0).getActiveEffectsMap().keySet().size())); }));
        at(20, () -> shot("v4812_morte"));
        // ---- 5) anel Branco ----
        at(20, () -> cmd("lantern ring white"));
        at(40, () -> server(sp -> { var w = new net.minecraft.resources.ResourceLocation("lanterna", "white");
            var roda = com.lanterna.construct.ConstructType.daRoda(w);
            glog("branco: roda=" + roda.size() + " ceifa=" + roda.contains(com.lanterna.construct.ConstructType.CEIFA) + " farejar=" + roda.contains(com.lanterna.construct.ConstructType.FAREJAR)
                    + " napalm=" + roda.contains(com.lanterna.construct.ConstructType.NAPALM) + " g_canhao liberado=" + com.lanterna.construct.fonte.ArvoreDaLuz.liberado(sp, com.lanterna.construct.ConstructType.G_CANHAO)
                    + " daTropa=" + com.lanterna.construct.ConstructType.daTropa(w)); }));
        at(10, () -> { com.lanterna.client.construct.ConstructWheelScreen.pinned = true; mc.setScreen(new com.lanterna.client.construct.ConstructWheelScreen()); });
        at(20, () -> shot("v4812_branco_p1"));
        at(5, () -> mc.screen.mouseScrolled(0, 0, -1));
        at(5, () -> mc.screen.mouseScrolled(0, 0, -1));
        at(15, () -> shot("v4812_branco_p3"));
        at(10, () -> { com.lanterna.client.construct.ConstructWheelScreen.pinned = false; mc.setScreen(null); });
        at(20, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.48.12: muro em volta da arena (sem resetar o mundo). -Plugar=planeta, -PcidadeUnica=1. */
    private static void sceneArenaMuro() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        String pl = System.getProperty("lanterna.lugar", "odym");
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { cmd("gamemode creative"); cmd("time set 6000"); cmd("gamerule doDaylightCycle false"); });
        at(20, () -> server(sp -> { var l = sp.server.getLevel(com.lanterna.space.SpaceBodies.byId(pl).dimension());
            var a = com.lanterna.cidade.Layout.ARENA_NOVA;
            sp.teleportTo(l, a.getX() - 45.5, 140, a.getZ() + 0.5, -90, 35); sp.getAbilities().flying = true; sp.onUpdateAbilities(); }));
        at(20 * 40, () -> server(sp -> { var l = sp.serverLevel(); var a = com.lanterna.cidade.Layout.ARENA_NOVA;
            int y = com.lanterna.cidade.CidadeUnica.planta(l, com.lanterna.lore.PlanetLore.byPlanet(pl)).y;
            long muro = 0, agua = 0;
            for (int dx = -30; dx <= 30; dx++) for (int dz = -30; dz <= 30; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                for (int dy = -2; dy <= 8; dy++) {
                    var q = new net.minecraft.core.BlockPos(a.getX() + dx, y + dy, a.getZ() + dz);
                    if (dy <= 3 && d > 25.6 && d <= 27.4 && !l.getBlockState(q).isAir() && !l.getFluidState(q).is(net.minecraft.tags.FluidTags.WATER)) muro++;
                    if (dy >= 0 && d <= 25 && l.getFluidState(q).is(net.minecraft.tags.FluidTags.WATER)) agua++;
                }
            }
            glog("arena " + pl + ": y=" + y + " blocos de muro=" + muro + " agua dentro=" + agua
                    + " marcado=" + com.lanterna.lore.LoreWorldData.get(sp.server).siteBuilt("arena_muro:" + pl));
            sp.teleportTo(l, a.getX() - 42.5, y + 30, a.getZ() + 0.5, -90, 35);
        }));
        at(40, () -> shot("arena_muro_" + pl));
        at(20, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.48.10: dá para entrar no cargueiro mercador e negociar com o mercador lá dentro. */
    private static void sceneCargueiro() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { cmd("gamemode survival"); cmd("lantern ring green"); cmd("execute in lanterna:space run tp @s 5000 0 5000"); });
        at(60, () -> cmd("lantern encounter cargueiro"));
        at(100, () -> server(sp -> {
            var naves = sp.serverLevel().getEntitiesOfClass(com.lanterna.naves.NaveEntity.class, sp.getBoundingBox().inflate(200), n -> n.ia().equals("cargueiro"));
            glog("cargueiros perto: " + naves.size());
            if (!naves.isEmpty()) glog("clique: " + naves.get(0).interact(sp, net.minecraft.world.InteractionHand.MAIN_HAND));
        }));
        at(60, () -> server(sp -> glog("depois: dim=" + sp.level().dimension().location() + " mercadores a bordo="
                + sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(30), e -> e.getPersistentData().getBoolean("lanterna_mercador_nave")).size())));
        at(40, () -> shot("cargueiro_dentro"));
        at(20, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.48.3: /lantern choose funciona (o argumento se chama "corps"). */
    private static void sceneChoose() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { cmd("lantern reset"); glog("antes: anel=" + com.lanterna.client.ClientRingData.hasRing); });
        at(20, () -> cmd("lantern choose lanterna:red"));
        at(20 * 25, () -> glog("depois do choose: anel=" + com.lanterna.client.ClientRingData.hasRing + " tropa=" + com.lanterna.client.ClientRingData.corps));
        at(20, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.48.2: o anel tira dúvidas (receitas, missões e assuntos do mod). -Plugar=en para inglês. */
    private static void sceneDuvidas() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { cmd("gamemode creative"); cmd("lantern reset"); });
        at(20, () -> cmd("lantern ring green"));
        at(20, () -> cmd("lantern full"));
        at(20, () -> cmd("lantern mission juramento_green"));
        String[] frases = System.getProperty("lanterna.lugar", "pt").startsWith("en")
                ? new String[]{"how do I craft the empty ring", "chiseled battery recipe", "how do I get the green ring", "how do I recharge",
                "how do I do this mission", "where do I find star fragments", "how do i make a furnace", "what is the source", "how do I get a ship",
                "how are you", "where am i", "how do I make iron ingot"}
                : new String[]{"qual a receita do anel vazio", "o que eu preciso pra forjar o anel", "como que eu pego o anel verde",
                "onde fica a cidade aurora", "pra que serve a jade viva", "como faz pra ir pro espaço", "tem como eu voar", "o que faço agora",
                "como funciona a afinidade", "como eu subo de nível rápido", "onde eu acho minério de jade estelar", "quais são as tropas",
                "quem são os inimigos da tropa verde", "o que é o mogo", "como mato o boss de oa", "o que dropa o vigia partido",
                "qual tecla abre o diário", "como eu faço contratos", "como eu tiro a máscara", "como recarrego sem bateria", "como faço a nave",
                "me ajuda com a missão do juramento", "o que fazer na fonte", "como uso construtos", "receita da bandeira da guilda",
                "como craftar bateria vermelha", "como eu entro no palácio", "jade viva", "bateria cinzelada", "lendários",
                "qual a minha carga", "procure perigos", "voar", "me leve para oa", "pare", "obrigado"};
        for (String f : frases) at(6, () -> { com.lanterna.client.ia.AnelIA.ouvir(f, false); glog("anel <" + f + "> -> " + com.lanterna.client.ia.AnelIA.ultimaResposta); });
        at(20, () -> { glog("FIM"); mc.stop(); });
    }

    /** 0.47.0: conversa com o anel (chat), viagem por pedido, NPC respondendo, juramento escrito, chefes espertos e lendário escalando. */
    private static void sceneIA() {
        Minecraft mc = Minecraft.getInstance();
        com.lanterna.client.ia.VozAnel.mudo = true;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("gamemode survival"); cmd("gamerule doMobSpawning false");
            cmd("effect give @s resistance 99999 3 true"); cmd("lantern reset"); cmd("execute in minecraft:overworld run tp @s 600 200 600"); });
        at(40, () -> server(sp -> {
            var l = sp.serverLevel();
            for (int x = 570; x <= 630; x++) for (int z = 570; z <= 630; z++) {
                l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, 199, z), net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState());
                for (int y = 200; y < 216; y++) l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            }
            for (var e : l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(80))) e.discard();
        }));
        at(20, () -> cmd("lantern ring green"));
        at(20, () -> cmd("lantern full"));
        String[] frases = {"qual a minha carga", "onde estou", "quem é você", "conte uma piada", "fale sobre korugar", "missão",
                "procure perigos", "what is my level", "help", "recite o juramento"};
        for (String f : frases) at(10, () -> { com.lanterna.client.ia.AnelIA.ouvir(f, false); glog("anel <" + f + "> -> " + com.lanterna.client.ia.AnelIA.ultimaResposta); });
        // pedido de viagem pelo chat (com prefixo) e com erro de digitação
        at(10, () -> { net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.client.event.ClientChatEvent("anel, me leve para zamarom"));
            glog("chat viagem -> " + com.lanterna.client.ia.AnelIA.ultimaResposta + " | ativo=" + com.lanterna.client.flight.Autopilot.active()
                    + " alvo=" + (com.lanterna.client.flight.Autopilot.target() == null ? null : com.lanterna.client.flight.Autopilot.target().id())); });
        at(60, () -> glog("subindo: fase=" + com.lanterna.client.flight.Autopilot.phase() + " y=" + (int) mc.player.getY()));
        at(10, () -> { com.lanterna.client.ia.AnelIA.ouvir("pare", false); glog("pare -> " + com.lanterna.client.ia.AnelIA.ultimaResposta + " | ativo=" + com.lanterna.client.flight.Autopilot.active()); });
        at(10, () -> { com.lanterna.client.ia.AnelIA.ouvir("take me to korugar", false); glog("en viagem -> alvo=" + (com.lanterna.client.flight.Autopilot.target() == null ? null : com.lanterna.client.flight.Autopilot.target().id())); });
        at(5, () -> { com.lanterna.client.ia.AnelIA.ouvir("stop", false); com.lanterna.client.ia.AnelIA.ouvir("me leve para casa", false);
            glog("casa -> alvo=" + (com.lanterna.client.flight.Autopilot.target() == null ? null : com.lanterna.client.flight.Autopilot.target().id())); });
        at(5, () -> { com.lanterna.client.ia.AnelIA.ouvir("cancelar", false); com.lanterna.client.ia.AnelIA.ouvir("pousar", false); });
        at(60, () -> cmd("execute in minecraft:overworld run tp @s 600 200 600 0 0"));
        // chat comum sem prefixo não é interceptado
        at(10, () -> { var ev = new net.minecraftforge.client.event.ClientChatEvent("anel verde é o melhor de todos");
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(ev); glog("frase comum cancelada=" + ev.isCanceled()); });
        // NPC: um Veltari na frente
        at(10, () -> server(sp -> {
            var n = com.lanterna.lore.LoreEntities.typeOf(com.lanterna.lore.entity.Race.BRAKKARI).create(sp.serverLevel());
            n.moveTo(600.5, 200, 603.5, 180, 0); n.setNoAi(true); sp.serverLevel().addFreshEntity(n);
            sp.teleportTo(600.5, 200, 600.5); sp.setYRot(0); sp.setXRot(0); }));
        at(10, () -> { mc.player.setYRot(0); mc.player.setXRot(0); });
        String[] npc = {"olá", "oi de novo", "quem é você?", "fale sobre zamaron", "você é incrível", "hello there", "what is up"};
        for (String f : npc) {
            at(5, () -> mc.player.connection.sendChat(f));
            at(40, () -> glog("npc <" + f + "> -> " + com.lanterna.ia.NpcConversa.ultimaFala));
        }
        // juramento escrito
        at(10, () -> { com.lanterna.client.juramento.JuramentoScreen.abrir("anel", "verde", 0x2BFF4A); });
        at(10, () -> { var sc = mc.screen; sc.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_TAB, 0, 0);
            String texto = net.minecraft.client.resources.language.I18n.get("juramento_anel.lanterna.verde.1") + " x";
            for (char ch : texto.toCharArray()) sc.charTyped(ch, 0); });
        at(10, () -> shot("ia_juramento_escrito"));
        at(5, () -> mc.setScreen(null));
        // chefe esperto: jogador longe e no alto
        at(10, () -> server(sp -> {
            var e = (com.lanterna.lore.entity.boss.LoreBoss) com.lanterna.lore.LoreEntities.bossType("karvhul_forjador_rubro").create(sp.serverLevel());
            e.moveTo(580.5, 200, 580.5, 0, 0); sp.serverLevel().addFreshEntity(e); e.setTarget(sp);
            sp.teleportTo(600.5, 200, 600.5); }));
        at(5, () -> cmd("lantern level 150"));
        at(5, () -> server(sp -> { sp.getAbilities().mayfly = true; sp.getAbilities().flying = true; sp.onUpdateAbilities(); sp.teleportTo(600.5, 214, 600.5); }));
        for (int i = 0; i < 10; i++) at(20, () -> server(sp -> {
            var b = sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.boss.LoreBoss.class, sp.getBoundingBox().inflate(80)).stream().findFirst().orElse(null);
            glog("chefe: dist=" + (b == null ? -1 : (int) b.distanceTo(sp)) + " jogadorY=" + (int) sp.getY() + " vida=" + (int) sp.getHealth() + " reacao=" + com.lanterna.ia.BossIA.ultimo);
        }));
        at(10, () -> server(sp -> { for (var b : sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.boss.LoreBoss.class, sp.getBoundingBox().inflate(80))) b.discard();
            sp.getAbilities().flying = false; sp.onUpdateAbilities(); }));
        // lendário escalando com o nível
        at(10, () -> server(sp -> {
            var le = com.lanterna.lendarios.Lendarios.surgir(sp.serverLevel(), com.lanterna.lendarios.Lendario.ATROCITUS, sp.blockPosition().offset(0, 0, 14));
            le.setTarget(sp);
        }));
        at(5, () -> cmd("lantern ring green"));
        at(60, () -> server(sp -> {
            var le = sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(60)).stream()
                    .filter(x -> com.lanterna.lendarios.Lendarios.de(x) != null).findFirst().orElse(null);
            if (le != null) { float[] k = com.lanterna.lendarios.Lendarios.escala(le);
                glog("lendario escala vida=" + k[0] + " dano=" + k[1] + " nivel=" + com.lanterna.tropa.Nivel.nivel(sp));
                float antes = le.getHealth(); le.hurt(sp.damageSources().playerAttack(sp), 100); glog("lendario 100 de dano -> perdeu " + (antes - le.getHealth()));
                le.discard(); }
        }));
        at(20, () -> { glog("FIM"); mc.stop(); });
    }

    private static void sceneChefesTropa() {
        Minecraft mc = Minecraft.getInstance();
        String[] extra = {"smash", "legs", "coins", "light", "hook", "shards", "reap", "build"};
        double[] dist = {13, 10, 12, 10, 9, 8, 11, 10};
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = true;
            cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("gamemode creative"); cmd("gamerule doMobSpawning false");
            cmd("execute in minecraft:overworld run tp @s 300 200 300"); });
        at(60, () -> server(sp -> {
            var l = sp.serverLevel();
            for (int x = 280; x <= 320; x++) for (int z = 280; z <= 330; z++) {
                l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, 199, z), net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState());
                for (int y = 200; y < 214; y++) l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            }
        }));
        for (int i = 0; i < CHEFES.length; i++) {
            final int k = i;
            at(4, () -> { cmd("time set 6000"); server(sp -> {
                for (var c : chefes(sp)) c.discard();
                var e = (com.lanterna.lore.entity.boss.ChefesTropa.Base) com.lanterna.lore.LoreEntities.bossType(CHEFES[k]).create(sp.serverLevel());
                e.moveTo(300.5, 200, 300.5, 0, 0);
                e.setYHeadRot(0); e.setYBodyRot(0);
                e.setNoAi(true);
                sp.serverLevel().addFreshEntity(e);
                sp.teleportTo(300.5, 201.5 + dist[k] * 0.12, 300.5 + dist[k]);
            }); });
            at(30, () -> { look(180, 6); shot("tropa_" + k + "_a"); });
            at(2, () -> server(sp -> { for (var c : chefes(sp)) c.triggerAnim("attack", extra[k]); }));
            at(10, () -> shot("tropa_" + k + "_b"));
            at(2, () -> cmd("time set 18000"));
            at(30, () -> shot("tropa_" + k + "_c"));
            at(2, () -> server(sp -> { for (var c : chefes(sp)) c.hurt(sp.damageSources().genericKill(), 99999); }));
            at(50, () -> shot("tropa_" + k + "_d"));
            at(30, () -> server(sp -> glog(CHEFES[k] + " depois da morte restam=" + chefes(sp).size())));
        }
        at(20, () -> { glog("FIM"); mc.stop(); });
    }

    private static void sceneHud() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = false;
            cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("gamemode survival"); cmd("lantern ring green");
            cmd("execute in minecraft:overworld run tp @s 0 200 0"); });
        at(40, () -> server(sp -> {
            var l = sp.serverLevel();
            for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, 199, z), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());
            sp.teleportTo(0.5, 200, 0.5);
            sp.setHealth(sp.getMaxHealth() * 0.62f);
            sp.setAbsorptionAmount(6);
            glog("vida max=" + sp.getMaxHealth() + " armadura=" + sp.getArmorValue() + " dureza=" + sp.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS) + " nivel=" + com.lanterna.tropa.Nivel.nivel(sp));
        }));
        at(40, () -> shot("hud_planeta"));
        at(2, () -> cmd("lantern level 120"));
        at(40, () -> server(sp -> { sp.setHealth(sp.getMaxHealth() * 0.8f); glog("nivel 120 vida max=" + sp.getMaxHealth()); }));
        at(30, () -> shot("hud_nivel120"));
        at(2, () -> server(sp -> sp.teleportTo(sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE), 1500, 100, 1500, 0, 0)));
        at(60, () -> shot("hud_espaco"));
        at(20, () -> { glog("FIM"); mc.stop(); });
    }

    private static void sceneRetratos() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = true;
            cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("gamemode creative"); cmd("gamerule doMobSpawning false");
            cmd("execute in minecraft:overworld run tp @s 0 200 0"); });
        at(60, () -> server(sp -> {
            var l = sp.serverLevel();
            for (int x = -14; x <= 14; x++) for (int z = -8; z <= 8; z++) {
                l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, 199, z), net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState());
                for (int y = 200; y < 206; y++) l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            }
            var ls = com.lanterna.lendarios.Lendario.values();
            for (int i = 0; i < ls.length; i++) {
                var le = com.lanterna.lendarios.Lendarios.surgir(l, ls[i], new net.minecraft.core.BlockPos(-10 + i * 3, 199, 6));
                le.setNoAi(true);
                le.moveTo(-10.5 + i * 3, 200, 0.5, 0, 0);
                le.setYHeadRot(0); le.setYBodyRot(0);
            }
            sp.teleportTo(0.5, 201, 9.5);
            sp.setYRot(180); sp.setXRot(5);
        }));
        at(60, () -> { look(180, 8); shot("retratos"); });
        for (int k = 0; k < 4; k++) {
            double px = -9.0 + k * 6;
            String nome = "retratos_perto" + (k + 1);
            at(2, () -> server(sp -> sp.teleportTo(px, 199.6, 4.6)));
            at(20, () -> { look(180, -6); shot(nome); });
        }
        at(2, () -> server(sp -> { for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(30))) e.discard(); }));
        at(20, () -> { glog("FIM"); mc.stop(); });
    }

    private static void sceneHanksDbg() {
        Minecraft mc = Minecraft.getInstance();
        at(60, () -> { cmd("gamemode spectator"); cmd("lantern hanks go"); });
        at(100, () -> server(sp -> glog("antes servidor=" + com.lanterna.hanks.HanksOrbita.agora() + " dim=" + sp.level().dimension().location())));
        at(2, () -> server(sp -> { var h = com.lanterna.space.SpaceBodies.byId("hanks"); olharDe(sp, h.center().add(0, 120, h.radius() * 2.4), h.center()); }));
        at(60, () -> { shot("hanks_espaco"); glog("cliente=" + com.lanterna.hanks.HanksOrbita.agora() + " eu=" + mc.player.position()); });
        at(1, () -> server(sp -> glog("depois servidor=" + com.lanterna.hanks.HanksOrbita.agora())));
        at(20, () -> { glog("FIM"); mc.stop(); });
    }

    private static void sceneLendarios() {
        Minecraft mc = Minecraft.getInstance();
        var HAL = com.lanterna.lendarios.Lendario.HAL;
        var ATRO = com.lanterna.lendarios.Lendario.ATROCITUS;
        var SIN = com.lanterna.lendarios.Lendario.SINESTRO;
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = false;
            mc.options.renderDistance().set(8);
            cmd("gamerule doMobSpawning false"); cmd("gamerule doDaylightCycle false"); cmd("gamemode creative"); cmd("lantern ring green"); });
        // 1. Vigília (Hal Jordan, mesma Tropa: duelo)
        at(20, () -> { cmd("lantern legendary hal_jordan revive"); cmd("lantern legendary hal_jordan go"); });
        waitFor(() -> mc.player != null && mc.player.onGround(), 600);
        at(60, () -> server(sp -> glog("arena hal=" + com.lanterna.lendarios.ArenaLendaria.estado(sp.server, HAL).construida + " centro=" + com.lanterna.lendarios.ArenaLendaria.estado(sp.server, HAL).centro + " corpo=" + com.lanterna.space.SpaceBodies.bodyAt(sp.level().dimension(), sp.getX(), sp.getZ()))));
        at(5, () -> cmd("gamemode survival"));
        waitFor(() -> { boolean[] ok = {false}; return false; }, 1);
        at(140, () -> server(sp -> {
            var le = lenda(sp, HAL);
            glog("hal vivo=" + (le != null) + (le != null ? " hp=" + le.getHealth() + "/" + le.getMaxHealth() + " nome=" + le.getDisplayName().getString() : ""));
            var s = com.lanterna.lendarios.ArenaLendaria.estado(sp.server, HAL);
            sp.teleportTo(s.centro.getX() + 0.5, s.centro.getY() + 0.2, s.centro.getZ() + 10.5);
            sp.setYRot(180); sp.setXRot(5);
        }));
        at(2, () -> server(sp -> {
            var le = lenda(sp, HAL);
            if (le == null) return;
            le.setNoAi(true);
            le.moveTo(sp.getX(), sp.getY(), sp.getZ() - 5, 0, 0);
            le.setYHeadRot(0); le.setYBodyRot(0);
        }));
        at(20, () -> { look(180, 8); shot("lend_hal"); });
        at(2, () -> server(sp -> { var le = lenda(sp, HAL); if (le != null) le.setNoAi(false); }));
        at(2, () -> server(sp -> {
            var le = lenda(sp, HAL);
            if (le == null) return;
            var r = com.lanterna.lendarios.Lendarios.interagir(sp, le);
            glog("duelo=" + r + " alvo=" + (le.getTarget() == sp));
        }));
        at(80, () -> server(sp -> glog("durante duelo jogador hp=" + sp.getHealth())));
        at(2, () -> server(sp -> {
            var le = lenda(sp, HAL);
            int xp = com.lanterna.mission.LoreCapability.get(sp).map(d -> d.xp()).orElse(-1);
            le.hurt(sp.damageSources().playerAttack(sp), 5000);
            glog("depois do golpe hal hp=" + le.getHealth() + " xp antes=" + xp + " depois=" + com.lanterna.mission.LoreCapability.get(sp).map(d -> d.xp()).orElse(-1)
                + " insignia=" + sp.getInventory().countItem(com.lanterna.lore.LoreItems.INSIGNIAS.get(HAL).get()) + " frag=" + sp.getInventory().countItem(com.lanterna.lore.LoreItems.FRAGMENTO_LENDARIO.get())
                + " alvo=" + (le.getTarget()));
        }));
        // 2. Fornalha (Atrocitus, inimigo: luta de verdade)
        at(10, () -> { cmd("gamemode creative"); cmd("lantern legendary atrocitus revive"); cmd("lantern legendary atrocitus go"); });
        waitFor(() -> mc.player != null && mc.player.onGround(), 600);
        at(200, () -> server(sp -> {
            var s = com.lanterna.lendarios.ArenaLendaria.estado(sp.server, ATRO);
            sp.teleportTo(s.centro.getX() + 0.5, s.centro.getY() + 0.2, s.centro.getZ() + 12.5);
            sp.setYRot(180); sp.setXRot(5);
        }));
        at(2, () -> server(sp -> {
            var le = lenda(sp, ATRO);
            if (le == null) return;
            le.setNoAi(true);
            le.moveTo(sp.getX(), sp.getY(), sp.getZ() - 6, 0, 0);
            le.setYHeadRot(0); le.setYBodyRot(0);
        }));
        at(20, () -> { look(180, 5); shot("lend_atrocitus"); });
        at(2, () -> server(sp -> { var le = lenda(sp, ATRO); if (le != null) le.setNoAi(false); }));
        at(40, () -> cmd("gamemode survival"));
        at(60, () -> server(sp -> { var le = lenda(sp, ATRO); glog("atrocitus vivo=" + (le != null) + (le != null ? " alvo=" + le.getTarget() + " hp jogador=" + sp.getHealth() : "")); }));
        at(2, () -> server(sp -> {
            var le = lenda(sp, ATRO);
            if (le == null) return;
            le.hurt(sp.damageSources().playerAttack(sp), le.getMaxHealth() * 0.4f);
        }));
        at(40, () -> server(sp -> glog("ajudantes=" + sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(40), x -> x.getPersistentData().getBoolean("lanterna_encontro")).size())));
        at(2, () -> server(sp -> {
            var le = lenda(sp, ATRO);
            if (le == null) return;
            le.hurt(sp.damageSources().playerAttack(sp), 99999);
            glog("atrocitus morto=" + !le.isAlive() + " insignia=" + sp.getInventory().countItem(com.lanterna.lore.LoreItems.INSIGNIAS.get(ATRO).get()) + " volta=" + com.lanterna.lendarios.ArenaLendaria.estado(sp.server, ATRO).volta);
        }));
        // 3. Hanks
        at(20, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(20, () -> { cmd("gamemode creative"); cmd("lantern ring yellow"); cmd("lantern hanks go"); });
        waitFor(() -> mc.player != null && mc.player.onGround(), 600);
        at(300, () -> server(sp -> {
            var d = com.lanterna.hanks.HanksMundo.dados(sp.serverLevel());
            glog("hanks pronto=" + d.pronto + " y=" + d.y + " dim=" + sp.level().dimension().location());
            sp.teleportTo(30.5, d.y + 25, 30.5);
            sp.setYRot(135); sp.setXRot(25);
        }));
        at(40, () -> shot("hanks_distrito"));
        at(2, () -> cmd("lantern hanks mission 3"));
        at(10, () -> server(sp -> {
            var d = com.lanterna.hanks.HanksMundo.dados(sp.serverLevel());
            sp.teleportTo(0.5, d.y + 0.2, com.lanterna.hanks.HanksMundo.CIDADELA_Z + 14.5);
            sp.setYRot(180); sp.setXRot(-5);
        }));
        at(5, () -> cmd("gamemode survival"));
        at(100, () -> server(sp -> {
            var le = lenda(sp, SIN);
            if (le == null) return;
            le.setNoAi(true);
            le.moveTo(sp.getX(), sp.getY(), sp.getZ() - 5, 0, 0);
            le.setYHeadRot(0); le.setYBodyRot(0);
        }));
        at(20, () -> { look(180, 5); shot("hanks_sinestro"); });
        at(2, () -> server(sp -> { var le = lenda(sp, SIN); if (le != null) le.setNoAi(false); var d = com.lanterna.hanks.HanksMundo.dados(sp.serverLevel()); sp.teleportTo(0.5, d.y + 12, com.lanterna.hanks.HanksMundo.CIDADELA_Z + 34.5); sp.setYRot(180); sp.setXRot(15); }));
        at(20, () -> shot("hanks_cidadela"));
        at(2, () -> server(sp -> {
            var le = lenda(sp, SIN);
            glog("sinestro vivo=" + (le != null));
            if (le == null) return;
            com.lanterna.lendarios.Lendarios.interagir(sp, le);
            le.hurt(sp.damageSources().playerAttack(sp), 99999);
            var dd = com.lanterna.mission.MissionManager.data(sp);
            glog("hanks_3 feita=" + (dd != null && dd.isDone("hanks_3")) + " sinestro hp=" + le.getHealth());
        }));
        at(40, () -> server(sp -> { var dd = com.lanterna.mission.MissionManager.data(sp); var le = lenda(sp, SIN);
            glog("depois: hanks_3 feita=" + (dd != null && dd.isDone("hanks_3")) + " sinestro hp=" + (le != null ? le.getHealth() : -1)); }));
        // 4. do espaço: Hanks e um planeta lendário
        at(20, () -> { cmd("gamemode spectator"); });
        at(10, () -> server(sp -> {
            var h = com.lanterna.space.SpaceBodies.byId("hanks");
            olharDe(sp, h.center().add(0, 120, h.radius() * 2.4), h.center());
        }));
        at(80, () -> { shot("hanks_espaco"); glog("hanks cliente=" + com.lanterna.hanks.HanksOrbita.agora()); });
        at(1, () -> server(sp -> glog("hanks servidor=" + com.lanterna.hanks.HanksOrbita.agora())));
        at(2, () -> server(sp -> {
            var b = com.lanterna.space.SpaceBodies.byId("lend_fornalha");
            olharDe(sp, b.center().add(b.radius() * 2.5, 60, 0), b.center());
        }));
        at(80, () -> shot("lend_espaco"));
        at(20, () -> { glog("FIM"); mc.stop(); });
    }

    private static void sceneVisao() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = false;
            cmd("gamemode creative"); cmd("lantern ring green"); });
        at(20, () -> server(sp -> sp.teleportTo(sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE), 1500, 100, 1500, 0, 0)));
        java.util.UUID a = java.util.UUID.fromString("00000000-0000-0000-0000-00000000000a"), b = java.util.UUID.fromString("00000000-0000-0000-0000-00000000000b"),
                c = java.util.UUID.fromString("00000000-0000-0000-0000-00000000000c"), d = java.util.UUID.fromString("00000000-0000-0000-0000-00000000000d");
        int[] tt = {0};
        for (int i = 0; i < 70; i++) at(2, () -> {
            tt[0] += 2;
            mc.player.setPos(1500, 100, 1500); mc.player.setDeltaMovement(0, 0, 0); look(0, 0);
            double k = tt[0];
            var base = new net.minecraft.world.phys.Vec3(1500, 100, 1500);
            java.util.List<com.lanterna.space.VisaoLonge.Visto> l = new java.util.ArrayList<>();
            l.add(new com.lanterna.space.VisaoLonge.Visto(a, "Perto", base.x + 3, base.y + 1, base.z + 22, 0, 0, 0, 160, 0x2BFF4A, "", ""));
            l.add(new com.lanterna.space.VisaoLonge.Visto(b, "Medio", base.x - 60 + k * 1.2, base.y + 25, base.z + 200, 1.2f, 0, 0, 90, 0xFFE01A, "", ""));
            l.add(new com.lanterna.space.VisaoLonge.Visto(c, "Longe", base.x + 1400 - k * 40, base.y + 200, base.z + 1500, -40f, 0, 0, 90, 0xE01010, "", ""));
            l.add(new com.lanterna.space.VisaoLonge.Visto(d, "Nave", base.x - 30, base.y - 8, base.z + 110, 0, 0, 0.5f, 200, 0x2A7BFF, "nave_lanceira", "blue"));
            com.lanterna.client.space.VisaoLongeCliente.testar(l);
        });
        at(1, () -> { shot("visao_1"); glog(com.lanterna.client.space.VisaoLongeCliente.depurar()); });
        at(1, () -> mc.options.hideGui = true);
        at(3, () -> shot("visao_1b"));
        at(1, () -> mc.options.hideGui = false);
        for (int i = 0; i < 20; i++) at(2, () -> {
            tt[0] += 2;
            mc.player.setPos(1500, 100, 1500); mc.player.setDeltaMovement(0, 0, 0); look(0, 0);
            double k = tt[0];
            var base = new net.minecraft.world.phys.Vec3(1500, 100, 1500);
            java.util.List<com.lanterna.space.VisaoLonge.Visto> l = new java.util.ArrayList<>();
            l.add(new com.lanterna.space.VisaoLonge.Visto(c, "Longe", base.x + 1400 - k * 40, base.y + 200, base.z + 1500, -40f, 0, 0, 90, 0xE01010, "", ""));
            l.add(new com.lanterna.space.VisaoLonge.Visto(b, "Bem longe", base.x + 300, base.y - 300, base.z + 6000, 0, 0, 0, 90, 0xC23BFF, "", ""));
            com.lanterna.client.space.VisaoLongeCliente.testar(l);
        });
        at(1, () -> shot("visao_2"));
        at(20, () -> { glog("FIM"); mc.stop(); });
    }

    private static void scenePerigos() {
        Minecraft mc = Minecraft.getInstance();
        net.minecraft.world.phys.Vec3[] sol = {null}, bur = {null};
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = false;
            cmd("gamerule doMobSpawning false"); cmd("gamerule doImmediateRespawn true"); cmd("gamemode spectator"); cmd("lantern ring green"); });
        at(20, () -> server(sp -> {
            glog("mogo centro=" + com.lanterna.space.SpaceBodies.byId("mogo").center() + " dist=" + (int) com.lanterna.space.SpaceBodies.byId("mogo").center().length());
            // primeiro sol e buraco negro gerados perto da origem
            outer:
            for (int r = 1; r < 8; r++) for (int sx = -r; sx <= r; sx++) for (int sz = -r; sz <= r; sz++) {
                var h = com.lanterna.space.Perigos.inSector(sx, sz);
                if (h == null) continue;
                if (h.tipo() == com.lanterna.space.Perigos.Tipo.SOL && sol[0] == null) { sol[0] = h.centro(); glog("sol gerado " + h); }
                if (h.tipo() == com.lanterna.space.Perigos.Tipo.BURACO && bur[0] == null) { bur[0] = h.centro(); glog("buraco gerado " + h); }
                if (sol[0] != null && bur[0] != null) break outer;
            }
            int n = 0; for (int sx = -6; sx <= 6; sx++) for (int sz = -6; sz <= 6; sz++) if (com.lanterna.space.Perigos.inSector(sx, sz) != null) n++;
            glog("perigos em 13x13 setores=" + n);
            java.util.List<com.lanterna.space.Perigos.Perigo> todos = new java.util.ArrayList<>();
            java.util.Map<Integer, Integer> cores = new java.util.TreeMap<>();
            for (int sx = -12; sx <= 12; sx++) for (int sz = -12; sz <= 12; sz++) {
                var h = com.lanterna.space.Perigos.inSector(sx, sz);
                if (h == null) continue;
                todos.add(h);
                if (h.tipo() == com.lanterna.space.Perigos.Tipo.SOL) cores.merge(h.cor(), 1, Integer::sum);
            }
            double min = 1e9;
            for (int i = 0; i < todos.size(); i++) for (int j = i + 1; j < todos.size(); j++) min = Math.min(min, todos.get(i).centro().distanceTo(todos.get(j).centro()));
            StringBuilder cs = new StringBuilder();
            cores.forEach((k, v) -> cs.append(String.format("%06X", k)).append('=').append(v).append(' '));
            glog("25x25: perigos=" + todos.size() + " menor distancia=" + (int) min + " cores=" + cs);
            var a = com.lanterna.space.Perigos.ABISMO;
            olharDe(sp, a.centro().add(0, 60, 420), a.centro());
        }));
        at(80, () -> shot("perigo_abismo_longe"));
        at(2, () -> server(sp -> { var a = com.lanterna.space.Perigos.ABISMO; olharDe(sp, a.centro().add(40, 25, 150), a.centro()); }));
        at(20, () -> shot("perigo_abismo_perto"));
        // Sol central
        at(2, () -> server(sp -> { var s = SOL_TESTE; olharDe(sp, s.centro().add(-9000, -2000, -9000), s.centro()); }));
        at(80, () -> shot("perigo_sol_longe"));
        at(2, () -> server(sp -> { var s = SOL_TESTE; olharDe(sp, s.centro().add(-4200 * 1.45, 0, 0), s.centro().add(0, 1500, 3000)); }));
        at(30, () -> shot("perigo_sol_perto"));
        at(2, () -> server(sp -> { if (sol[0] != null) olharDe(sp, sol[0].add(0, 300, 3500), sol[0]); }));
        at(80, () -> shot("perigo_sol_gerado"));
        at(2, () -> server(sp -> { if (bur[0] != null) olharDe(sp, bur[0].add(200, 120, 500), bur[0]); }));
        at(80, () -> shot("perigo_buraco_gerado"));
        // um planeta gerado (textura nova com relevo)
        at(2, () -> server(sp -> {
            var b = com.lanterna.space.ProceduralPlanets.near(new net.minecraft.world.phys.Vec3(14000, 0, 0), 1).get(0);
            olharDe(sp, b.center().add(0, 0, -b.radius() * 2.6), b.center());
        }));
        at(80, () -> shot("perigo_planeta_gerado"));
        at(2, () -> server(sp -> { var b = com.lanterna.space.SpaceBodies.byId("korugar"); olharDe(sp, b.center().add(b.radius() * 2.2, 50, 0), b.center()); }));
        at(60, () -> shot("perigo_korugar"));
        at(2, () -> server(sp -> { var b = com.lanterna.space.SpaceBodies.byId("oa"); olharDe(sp, b.center().add(0, 80, b.radius() * 2.3), b.center()); }));
        at(60, () -> shot("perigo_oa"));
        // física: sobrevivência com o anel ligado, solto perto do Abismo (sem voar)
        at(2, () -> { cmd("gamemode survival"); });
        at(10, () -> server(sp -> {
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(d -> { if (!d.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); });
            var a = com.lanterna.space.Perigos.ABISMO;
            olharDe(sp, a.centro().add(0, 0, 300), a.centro());
        }));
        for (int i = 0; i < 12; i++) at(20, () -> server(sp -> glog("abismo d=" + (int) sp.position().distanceTo(com.lanterna.space.Perigos.ABISMO.centro()) + " hp=" + sp.getHealth() + " vivo=" + sp.isAlive())));
        at(40, () -> { if (mc.player.isDeadOrDying()) { glog("morreu no abismo"); mc.player.respawn(); mc.setScreen(null); } });
        // sol: queimando a 1,4 raio
        at(40, () -> server(sp -> {
            sp.setHealth(sp.getMaxHealth());
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(d -> { if (!d.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); });
            var s = SOL_TESTE;
            olharDe(sp, s.centro().add(0, 0, -s.raio() * 1.4), s.centro());
        }));
        at(10, () -> shot("perigo_queimando"));
        at(2, () -> server(sp -> glog("modo=" + sp.gameMode.getGameModeForPlayer() + " invul=" + sp.getAbilities().invulnerable + " invT=" + sp.invulnerableTime
                + " hurt=" + sp.hurt(new net.minecraft.world.damagesource.DamageSource(sp.level().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getHolderOrThrow(com.lanterna.space.PerigosEspaco.SOL)), 3f)
                + " hp=" + sp.getHealth() + " absorc=" + sp.getAbsorptionAmount() + " efeitos=" + sp.getActiveEffects())));
        for (int i = 0; i < 8; i++) at(20, () -> server(sp -> glog("sol d/R=" + String.format("%.2f", sp.position().distanceTo(SOL_TESTE.centro()) / SOL_TESTE.raio()) + " hp=" + sp.getHealth() + " fogo=" + sp.getRemainingFireTicks() + " vivo=" + sp.isAlive())));
        at(10, () -> server(sp -> { sp.setHealth(sp.getMaxHealth()); sp.clearFire(); var a = com.lanterna.space.Perigos.ABISMO; olharDe(sp, a.centro().add(0, 0, 110), a.centro()); }));
        for (int i = 0; i < 6; i++) at(10, () -> server(sp -> glog("horizonte d=" + (int) sp.position().distanceTo(com.lanterna.space.Perigos.ABISMO.centro()) + " hp=" + sp.getHealth() + " vivo=" + sp.isAlive())));
        at(20, () -> { glog("FIM"); mc.stop(); });
    }

    private static void sceneMogo() {
        Minecraft mc = Minecraft.getInstance();
        int[] alvoId = {-1};
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.renderDistance().set(12); mc.options.hideGui = true;
            cmd("gamerule doDaylightCycle false"); cmd("gamerule doMobSpawning false"); cmd("time set 6000"); cmd("execute in minecraft:overworld run weather clear 100000");
            cmd("gamemode creative"); cmd("lantern ring green"); });
        at(10, () -> cmd("execute in minecraft:overworld run tp @s 0 200 0"));
        at(60, () -> server(sp -> {
            var l = sp.serverLevel();
            for (int x = -40; x <= 40; x++) for (int z = -40; z <= 40; z++) {
                for (int y = 190; y < 200; y++) l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y, z), y == 199 ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState() : net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                for (int y = 200; y < 214; y++) l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            }
            for (var z : l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(80))) z.discard();
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(d -> { if (!d.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); });
            sp.teleportTo(l, 0.5, 200, 0.5, 0, 0);
        }));
        // aura de fumaça (de frente)
        at(30, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        at(30, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 0.5, 200, 0.5, 0, 0)));
        at(30, () -> shot("mogo_aura_dia"));
        at(2, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 0.5, 200, 0.5, 30, 0)));
        at(6, () -> shot("mogo_aura_lado"));
        at(2, () -> cmd("time set 18000"));
        at(30, () -> shot("mogo_aura_noite"));
        at(2, () -> { cmd("time set 6000"); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); });
        // a bateria com o Selo e o alvo
        at(10, () -> server(sp -> {
            var l = sp.serverLevel();
            var bat = com.lanterna.item.PowerBatteryItem.create(com.lanterna.corps.BuiltinCorps.GREEN.id(), com.lanterna.corps.BuiltinCorps.GREEN.color());
            com.lanterna.mogo.JadeViva.definir(bat, 3);
            sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, bat);
            var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(l);
            z.moveTo(0.5, 200, 22.5, 180, 0);
            z.setNoAi(true);
            z.setPersistenceRequired();
            l.addFreshEntity(z);
            alvoId[0] = z.getId();
            sp.teleportTo(l, 0.5, 200, 0.5, 0, 1);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(d -> com.lanterna.power.RingPowers.setCharge(sp, d, d.maxCharge()));
            glog("bateria jade=" + com.lanterna.mogo.JadeViva.nivel(sp.getMainHandItem()) + " carga=" + com.lanterna.capability.ModCapabilities.get(sp).map(d -> d.charge() + "/" + d.maxCharge()).orElse("?"));
        }));
        at(10, () -> server(sp -> {
            sp.getPersistentData().remove(com.lanterna.mogo.ChamadoMogo.TAG_ULTIMO);
            boolean ok = com.lanterna.mogo.ChamadoMogo.usar(sp, sp.getMainHandItem());
            glog("chamado usar=" + ok + " restante=" + com.lanterna.mogo.ChamadoMogo.restante(sp) + " carga=" + com.lanterna.capability.ModCapabilities.get(sp).map(d -> d.charge() + "/" + d.maxCharge()).orElse("?"));
        }));
        at(4, () -> shot("mogo_jaula"));
        at(26, () -> shot("mogo_chega"));
        at(30, () -> shot("mogo_carga"));
        at(22, () -> shot("mogo_raio"));
        at(4, () -> shot("mogo_impacto"));
        at(10, () -> shot("mogo_raio2"));
        at(30, () -> server(sp -> {
            var e = sp.serverLevel().getEntity(alvoId[0]);
            glog("alvo vivo=" + (e != null && e.isAlive()) + " bloco no poco=" + sp.serverLevel().getBlockState(new net.minecraft.core.BlockPos(0, 195, 22)));
            boolean ok = com.lanterna.mogo.ChamadoMogo.usar(sp, sp.getMainHandItem());
            glog("segundo uso restante=" + com.lanterna.mogo.ChamadoMogo.restante(sp));
        }));
        at(5, () -> cmd("lantern mogo reset"));
        at(5, () -> server(sp -> glog("depois do reset restante=" + com.lanterna.mogo.ChamadoMogo.restante(sp))));
        at(5, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 8.5, 203, 12.5, 150, 35)));
        at(20, () -> shot("mogo_cratera"));
        at(5, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); });
    }


    private static com.lanterna.mogo.MogoMundo.Dados md(net.minecraft.server.level.ServerPlayer sp) {
        return com.lanterna.mogo.MogoMundo.dados(sp.server.getLevel(com.lanterna.mogo.MogoMundo.DIM));
    }

    private static void tpm(net.minecraft.server.level.ServerPlayer sp, double x, double y, double z, float yaw, float pitch) {
        sp.teleportTo(sp.server.getLevel(com.lanterna.mogo.MogoMundo.DIM), x, y, z, yaw, pitch);
    }

    private static String flag(net.minecraft.server.level.ServerPlayer sp, String f) {
        return f + "=" + com.lanterna.fonte.FonteDados.chamado(sp, f);
    }

    private static void sceneMogoPlaneta() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.renderDistance().set(10); mc.options.hideGui = false;
            cmd("gamerule doDaylightCycle false"); cmd("gamerule doMobSpawning false"); cmd("time set 6000");
            cmd("gamemode creative"); cmd("lantern ring green"); });
        // 1. cinturão
        at(20, () -> cmd("lantern mogo mission 1"));
        at(10, () -> server(sp -> {
            var mogo = com.lanterna.space.SpaceBodies.byId("mogo");
            var space = sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE);
            var p = mogo.center().add(mogo.radius() + 120, 0, 0);
            sp.teleportTo(space, p.x, p.y, p.z, 90, 0);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(d -> { if (!d.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); });
        }));
        at(120, () -> shot("mp_cinturao"));
        at(2, () -> server(sp -> glog("rochas=" + sp.serverLevel().getEntitiesOfClass(com.lanterna.mogo.RochaMogo.class, sp.getBoundingBox().inflate(120)).size())));
        // pousar
        at(10, () -> cmd("lantern mogo go"));
        at(400, () -> server(sp -> { var d = md(sp); glog("pronto=" + d.pronto + " pouso=" + d.pouso + " dim=" + sp.level().dimension().location() + " " + flag(sp, "mogo:cinturao")); }));
        at(10, () -> server(sp -> { var d = md(sp); tpm(sp, d.pouso.getX() + 14.5, d.pouso.getY() + 6, d.pouso.getZ() + 14.5, 135, 15); }));
        at(40, () -> shot("mp_pouso"));
        // 2. corrida
        at(5, () -> cmd("lantern mogo mission 2"));
        at(5, () -> server(sp -> { var d = md(sp); tpm(sp, d.pouso.getX() + 0.5, d.pouso.getY() + 1, d.pouso.getZ() + 3.5, -90, 0); }));
        at(10, () -> server(sp -> tpm(sp, 60, sp.getY() + 14, 14, 60, 30)));
        at(60, () -> shot("mp_corrida"));
        at(5, () -> server(sp -> {
            var l = sp.server.getLevel(com.lanterna.mogo.MogoMundo.DIM);
            int n = 0;
            for (int x = 30; x < 340; x++) for (int z = -8; z <= 8; z++) for (int y = 40; y < 200; y++) {
                var b = new net.minecraft.core.BlockPos(x, y, z);
                if (l.getBlockState(b).is(com.lanterna.mogo.MogoBlocos.FOCO.get())) { l.setBlock(b, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3); n++; }
            }
            glog("focos quebrados=" + n);
        }));
        at(20, () -> server(sp -> glog(flag(sp, "mogo:corrida"))));
        // 3. ponte
        at(5, () -> cmd("lantern mogo mission 3"));
        at(5, () -> server(sp -> { var d = md(sp); tpm(sp, d.ponteIni.getX() + 0.5, d.ponteIni.getY(), d.ponteIni.getZ() + 0.5, 0, 10); }));
        at(70, () -> server(sp -> { var d = md(sp); tpm(sp, d.ponteIni.getX() + 6.5, d.ponteY + 5, d.ponteZ0 + 30, 160, 25); }));
        at(20, () -> shot("mp_ponte"));
        at(5, () -> server(sp -> { var d = md(sp); tpm(sp, d.ponteFim.getX() + 0.5, d.ponteY, d.ponteFim.getZ() + 0.5, 0, 0); }));
        at(10, () -> server(sp -> glog(flag(sp, "mogo:ponte") + " mayfly=" + sp.getAbilities().mayfly)));
        at(2, () -> cmd("gamemode creative"));
        // 4. prova
        at(5, () -> cmd("lantern mogo mission 4"));
        at(5, () -> server(sp -> { var d = md(sp); tpm(sp, d.arena.getX() + 0.5, d.arena.getY() + 1, d.arena.getZ() + 0.5, 0, 0); }));
        at(10, () -> cmd("gamemode survival"));
        at(60, () -> server(sp -> { var d = md(sp); tpm(sp, d.arena.getX() + 0.5, d.arena.getY() + 1, d.arena.getZ() + 12.5, 180, 10); }));
        at(40, () -> shot("mp_prova"));
        at(5, () -> server(sp -> { sp.hurt(sp.damageSources().generic(), 500); glog("prova nao morre vivo=" + sp.isAlive() + " hp=" + sp.getHealth()); }));
        at(5, () -> server(sp -> {
            int n = 0;
            for (var o : sp.serverLevel().getEntitiesOfClass(com.lanterna.mogo.OlhoMogo.class, sp.getBoundingBox().inflate(60))) { o.kill(); n++; }
            glog("olhos=" + n);
        }));
        at(10, () -> server(sp -> glog(flag(sp, "mogo:prova"))));
        at(2, () -> cmd("gamemode creative"));
        // 5. cerco
        at(5, () -> cmd("lantern mogo mission 5"));
        at(5, () -> server(sp -> { var d = md(sp); tpm(sp, d.torres[1].getX() + 12.5, d.torres[1].getY() + 4, d.torres[1].getZ() + 12.5, 135, 20); }));
        at(100, () -> shot("mp_cerco"));
        for (int i = 0; i < 4; i++) at(160, () -> server(sp -> {
            int n = 0;
            for (var e : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, sp.getBoundingBox().inflate(150),
                    e -> e instanceof com.lanterna.especies.LanternaEntity)) { e.kill(); n++; }
            for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.naves.NaveEntity.class, sp.getBoundingBox().inflate(150))) { e.discard(); n++; }
            glog("cerco mortos=" + n + " " + flag(sp, "mogo:cerco"));
        }));
        // 6. núcleo
        at(5, () -> cmd("lantern mogo mission 6"));
        at(5, () -> server(sp -> { var d = md(sp); tpm(sp, d.fenda.getX() + 0.5, d.fenda.getY() - 20, d.fenda.getZ() + 0.5, 0, 60); }));
        at(30, () -> shot("mp_fenda"));
        at(5, () -> server(sp -> { var d = md(sp); tpm(sp, d.camara.getX() + 9.5, d.camara.getY() + 1, d.camara.getZ() + 0.5, 90, -10); }));
        at(40, () -> shot("mp_ferida"));
        at(5, () -> server(sp -> {
            var f = sp.serverLevel().getEntitiesOfClass(com.lanterna.mogo.Ferida.class, sp.getBoundingBox().inflate(40));
            glog("feridas=" + f.size());
            for (var x : f) x.hurt(sp.damageSources().playerAttack(sp), 300);
        }));
        at(20, () -> server(sp -> {
            var bat = com.lanterna.item.PowerBatteryItem.create(com.lanterna.corps.BuiltinCorps.GREEN.id(), com.lanterna.corps.BuiltinCorps.GREEN.color());
            sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, bat);
            var f = sp.serverLevel().getEntitiesOfClass(com.lanterna.mogo.Ferida.class, sp.getBoundingBox().inflate(40));
            glog("casulo=" + (f.isEmpty() ? "?" : f.get(0).casulo) + " chamado=" + com.lanterna.mogo.MogoMissoes.tentarChamadoNucleo(sp));
        }));
        at(30, () -> shot("mp_chamado1"));
        at(52, () -> shot("mp_chamado2"));
        at(40, () -> server(sp -> glog(flag(sp, "mogo:nucleo") + " " + flag(sp, "mogo:vinculo") + " feridas=" + sp.serverLevel().getEntitiesOfClass(com.lanterna.mogo.Ferida.class, sp.getBoundingBox().inflate(80)).size())));
        // Segunda Chance
        at(20, () -> cmd("execute in minecraft:overworld run tp @s 0 120 0"));
        at(60, () -> { cmd("gamemode survival"); cmd("lantern mogo second"); });
        at(10, () -> server(sp -> { sp.hurt(sp.damageSources().generic(), 500); glog("segunda vivo=" + sp.isAlive()); }));
        at(70, () -> shot("mp_segunda1"));
        at(30, () -> shot("mp_segunda2"));
        at(40, () -> server(sp -> glog("segunda dim=" + sp.level().dimension().location() + " restante=" + com.lanterna.mogo.SegundaChance.restante(sp))));
        at(60, () -> shot("mp_segunda_chegou"));
        // inimigo não entra
        at(10, () -> { cmd("gamemode creative"); cmd("lantern ring yellow"); });
        at(10, () -> cmd("gamemode survival"));
        at(30, () -> server(sp -> glog("amarelo dim=" + sp.level().dimension().location())));
        at(5, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); });
    }


    private static void sceneNaves3() {
        Minecraft mc = Minecraft.getInstance();
        int[] nave = {-1};
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.renderDistance().set(8);
            cmd("gamerule doDaylightCycle false"); cmd("gamerule doMobSpawning false"); cmd("time set 6000"); cmd("execute in minecraft:overworld run weather clear 100000");
            cmd("gamemode survival"); cmd("lantern ring green"); });
        at(10, () -> cmd("execute in minecraft:overworld run tp @s 0 200 0"));
        at(60, () -> server(sp -> {
            var l = sp.serverLevel();
            for (int x = -40; x <= 40; x++) for (int z = -40; z <= 40; z++) {
                for (int y = 190; y < 200; y++) l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y, z), y == 199 ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState() : net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                for (int y = 200; y < 224; y++) l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            }
            // um degrau para testar terreno irregular
            for (int x = 2; x <= 6; x++) for (int z = 4; z <= 8; z++) l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, 200, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            sp.teleportTo(l, 0.5, 200, 0.5, 0, 0);
        }));
        for (String tipo : new String[]{"NAVE_LANCEIRA", "NAVE_PATRULHA", "NAVE_PIRATA"}) for (float yaw : new float[]{0f, 45f}) {
            at(20, () -> server(sp -> {
                var l = sp.serverLevel();
                for (var n : l.getEntitiesOfClass(com.lanterna.naves.NaveEntity.class, sp.getBoundingBox().inflate(80))) n.discard();
                sp.teleportTo(l, 0.5, 200, 0.5, yaw, 30);
                var t = com.lanterna.naves.NaveTipo.valueOf(tipo);
                var stack = com.lanterna.naves.NaveItem.of(t, "green");
                sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
                var hit = new net.minecraft.world.phys.BlockHitResult(new net.minecraft.world.phys.Vec3(0.5, 200, 2.5), net.minecraft.core.Direction.UP, new net.minecraft.core.BlockPos(0, 199, 2), false);
                var r = stack.useOn(new net.minecraft.world.item.context.UseOnContext(sp, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
                var ns = l.getEntitiesOfClass(com.lanterna.naves.NaveEntity.class, sp.getBoundingBox().inflate(80));
                if (ns.isEmpty()) { glog(tipo + " yaw" + yaw + " colocar=" + r + " (nenhuma)"); return; }
                var n = ns.get(0);
                nave[0] = n.getId();
                glog(tipo + " yaw" + yaw + " colocar=" + r + " nave=" + String.format("%.1f %.1f %.1f", n.getX(), n.getY(), n.getZ()) + " jogadorPreso=" + n.bateNaNave(sp.getBoundingBox()));
            }));
            at(10, () -> { mc.getEntityRenderDispatcher().setRenderHitBoxes(true); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); });
            at(10, () -> server(sp -> {
                var n = (com.lanterna.naves.NaveEntity) sp.serverLevel().getEntity(nave[0]);
                double a = Math.toRadians(yaw + 150);
                double r = n.alcance() + 9;
                tpm2(sp, n.getX() - Math.sin(a) * r, n.getY() + 6, n.getZ() + Math.cos(a) * r, n);
            }));
            at(15, () -> shot("n3_" + tipo.toLowerCase() + "_" + (int) yaw));
            // entrar e sair no chão
            at(5, () -> server(sp -> {
                var n = sp.serverLevel().getEntity(nave[0]);
                sp.startRiding(n, true);
            }));
            at(10, () -> server(sp -> {
                var n = (com.lanterna.naves.NaveEntity) sp.serverLevel().getEntity(nave[0]);
                sp.stopRiding();
                glog(tipo + " yaw" + yaw + " saiu chao em " + String.format("%.1f %.1f %.1f", sp.getX(), sp.getY(), sp.getZ()) + " naveY=" + String.format("%.1f", n.getY())
                        + " preso=" + n.bateNaNave(sp.getBoundingBox()) + " blocos=" + !sp.serverLevel().noCollision(sp));
            }));
            // entrar, subir 6 blocos (pairando) e sair
            at(5, () -> server(sp -> {
                var n = sp.serverLevel().getEntity(nave[0]);
                sp.startRiding(n, true);
            }));
            at(10, () -> server(sp -> {
                var n = (com.lanterna.naves.NaveEntity) sp.serverLevel().getEntity(nave[0]);
                n.setPos(n.getX(), n.getY() + 8, n.getZ());
                double ny = n.getY();
                sp.stopRiding();
                glog(tipo + " yaw" + yaw + " saiu no ar em " + String.format("%.1f %.1f %.1f", sp.getX(), sp.getY(), sp.getZ()) + " naveY=" + String.format("%.1f", ny)
                        + " embaixo=" + (sp.getY() < ny - 0.5 && Math.abs(sp.getX() - n.getX()) < n.alcance() && Math.abs(sp.getZ() - n.getZ()) < n.alcance()) + " preso=" + n.bateNaNave(sp.getBoundingBox()));
            }));
        }
        // Odym: acha uma ilha pelo gerador (sem gerar o mapa todo) e testa os Ecos subindo do mar
        int[] ilhaXZ = {0, 0, 0};
        at(20, () -> server(sp -> {
            var odym = sp.server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, com.lanterna.LanternaMod.id("odym")));
            var gen = odym.getChunkSource().getGenerator();
            var rs = odym.getChunkSource().randomState();
            int mar = gen.getSeaLevel();
            outer:
            for (int r = 200; r < 3000; r += 40) for (int k = 0; k < 64; k++) {
                double a = k * Math.PI * 2 / 64;
                int x = (int) (Math.cos(a) * r), z = (int) (Math.sin(a) * r);
                int h = gen.getBaseHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, odym, rs);
                if (h > mar + 4) { ilhaXZ[0] = x; ilhaXZ[1] = z; ilhaXZ[2] = h; break outer; }
            }
            glog("odym mar=" + mar + " ilha em " + ilhaXZ[0] + "," + ilhaXZ[1] + " h=" + ilhaXZ[2]);
            int sub = 0, ok = 0, agua = 0;
            for (int i = 0; i < 3000; i++) {
                int x = ilhaXZ[0] + odym.random.nextInt(161) - 80, z = ilhaXZ[1] + odym.random.nextInt(161) - 80;
                odym.getChunk(x >> 4, z >> 4);
                var p = new net.minecraft.core.BlockPos(x, odym.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, x, z), z);
                boolean w = !odym.getFluidState(p).isEmpty();
                boolean pode = com.lanterna.lore.world.ZonasDeNascimento.ecoPodeNascer(odym, p, net.minecraft.world.entity.MobSpawnType.NATURAL, odym.random);
                if (w) agua++;
                if (pode && w) sub++;
                if (pode && !w) ok++;
            }
            glog("odym perto da ilha: agua=" + agua + " podeNaAgua=" + sub + " podeNaIlha=" + ok);
            sp.teleportTo(odym, ilhaXZ[0] + 0.5, ilhaXZ[2] + 2, ilhaXZ[1] + 0.5, 0, 20);
        }));
        at(60, () -> { cmd("gamemode survival"); cmd("difficulty normal"); });
        at(20, () -> server(sp -> {
            int total = 0;
            for (int i = 0; i < 40; i++) total += com.lanterna.lore.world.EcosOdym.tentar(sp);
            var ecos = sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.LoreCreatures.Eco.class, sp.getBoundingBox().inflate(60));
            StringBuilder sb = new StringBuilder();
            for (var e : ecos) sb.append(String.format(" [%.0f %.0f %.0f agua=%s chao=%s]", e.getX(), e.getY(), e.getZ(), e.isInWater(),
                    net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(sp.serverLevel().getBlockState(e.blockPosition().below()).getBlock()).getPath()));
            glog("ecos odym nasceram=" + total + " perto=" + ecos.size() + sb);
            if (!ecos.isEmpty()) { var e = ecos.get(0); tpm3(sp, e); }
        }));
        at(30, () -> shot("n3_odym_eco"));
        at(5, () -> cmd("gamemode creative"));
        at(5, () -> { cmd("lantern orange"); cmd("lantern orange many"); });
        at(5, () -> server(sp -> glog("laranja unico=" + com.lanterna.selection.OrangeClaim.get(sp.server).unico() + " taken=" + com.lanterna.selection.OrangeClaim.get(sp.server).isTaken())));
        at(5, () -> cmd("lantern orange single"));
        at(5, () -> server(sp -> glog("laranja unico=" + com.lanterna.selection.OrangeClaim.get(sp.server).unico())));
        at(5, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); });
    }

    private static void tpm3(net.minecraft.server.level.ServerPlayer sp, net.minecraft.world.entity.Entity alvo) {
        sp.teleportTo(sp.serverLevel(), alvo.getX() + 6, alvo.getY() + 3, alvo.getZ() + 6, 135, 20);
    }

    private static void tpm2(net.minecraft.server.level.ServerPlayer sp, double x, double y, double z, net.minecraft.world.entity.Entity alvo) {
        double dx = alvo.getX() - x, dy = alvo.getY() + 1 - y, dz = alvo.getZ() - z;
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        sp.teleportTo(sp.serverLevel(), x, y, z, yaw, pitch);
    }


    private static void sceneFluxo() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = true;
            cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("execute in minecraft:overworld run weather clear 100000"); cmd("gamemode creative"); cmd("lantern ring green"); });
        at(10, () -> cmd("execute in minecraft:overworld run tp @s 0 200 0"));
        at(60, () -> server(sp -> {
            var l = sp.serverLevel();
            for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) {
                l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, 199, z), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());
                for (int y = 200; y < 210; y++) l.setBlock(new net.minecraft.core.BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
            for (var n : l.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, sp.getBoundingBox().inflate(60), e -> !(e instanceof net.minecraft.world.entity.player.Player))) n.discard();
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(d -> { if (d.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); });
            sp.teleportTo(l, 0.5, 200, 0.5, 0, 0);
        }));
        at(20, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); mc.options.fov().set(45); });
        at(60, () -> server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(d -> { if (!d.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); })));
        for (int i = 0; i < 22; i++) { int k = i; at(2, () -> shot("fluxo_" + String.format("%02d", k))); }
        at(20, () -> shot("fluxo_fim"));
        at(5, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); });
    }


    private static void sceneTrajes3() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = true;
            cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("execute in minecraft:overworld run weather clear 100000"); cmd("gamemode creative"); cmd("lantern ring green"); });
        at(10, () -> cmd("execute in minecraft:overworld run tp @s 0 200 0"));
        at(60, () -> server(sp -> {
            var l = sp.serverLevel();
            for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) {
                l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, 199, z), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());
                for (int y = 200; y < 210; y++) l.setBlock(new net.minecraft.core.BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
            sp.teleportTo(l, 0.5, 200, 0.5, 0, 0);
        }));
        at(10, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); mc.options.fov().set(40); });
        for (String t : new String[]{"green", "yellow", "red", "orange", "blue", "indigo", "violet", "black", "white"}) {
            at(10, () -> server(sp -> { sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring " + t);
                com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); });
                sp.teleportTo(sp.serverLevel(), 0.5, 200, 0.5, 0, 0); }));
            for (String v : new String[]{"a", "b", "energia"}) {
                at(5, () -> { var sc = new com.lanterna.client.visual.PerfilScreen(com.lanterna.client.visual.PerfilScreen.Aba.VISUAL); mc.setScreen(sc); sc.escolher(v, 0); mc.setScreen(null); });
                at(45, () -> shot("t3_" + t + "_" + v));
            }
        }
        at(5, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); });
    }


    private static void sceneLuzAura() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = true;
            cmd("gamerule doDaylightCycle false"); cmd("gamerule doMobSpawning false"); cmd("time set 18000"); cmd("execute in minecraft:overworld run weather clear 100000"); cmd("gamemode creative"); cmd("lantern ring red"); });
        at(10, () -> cmd("execute in minecraft:overworld run tp @s 0 200 0"));
        at(60, () -> server(sp -> {
            var l = sp.serverLevel();
            for (int x = -16; x <= 16; x++) for (int z = -16; z <= 16; z++) {
                l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, 199, z), (x + z) % 7 == 0 ? net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState() : net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());
                for (int y = 200; y < 210; y++) l.setBlock(new net.minecraft.core.BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
            // uma parede e uma coluna para ver a luz nas paredes
            for (int x = -6; x <= 6; x++) for (int y = 200; y < 204; y++) l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y, 5), net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState());
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); });
            sp.teleportTo(l, 0.5, 200, 0.5, 0, 0);
        }));
        at(10, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); });
        at(30, () -> shot("luz_0_semluz"));
        at(5, () -> { var sc = new com.lanterna.client.visual.PerfilScreen(com.lanterna.client.visual.PerfilScreen.Aba.VISUAL); mc.setScreen(sc); sc.escolher("padrao", 0, com.lanterna.visual.Visual.ILUMINAR); mc.setScreen(null); });
        at(30, () -> server(sp -> glog("luz ativa=" + com.lanterna.power.LuzAura.ativa(sp) + " bloco=" + sp.serverLevel().getBlockState(net.minecraft.core.BlockPos.containing(sp.getEyePosition())) + " luzCliente=" + mc.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, mc.player.blockPosition().offset(3, 0, 0)))));
        at(5, () -> shot("luz_1_vermelha"));
        at(5, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); });
        at(15, () -> shot("luz_2_frente"));
        for (String t : new String[]{"green", "blue", "violet", "yellow"}) {
            at(5, () -> cmd("lantern ring " + t));
            at(5, () -> server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); })));
            at(30, () -> shot("luz_3_" + t));
        }
        at(5, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 4.5, 200, 0.5, 0, 0)));
        at(30, () -> server(sp -> glog("andou: bloco cabeca=" + sp.serverLevel().getBlockState(net.minecraft.core.BlockPos.containing(sp.getEyePosition())).getBlock() + " antigo=" + sp.serverLevel().getBlockState(new net.minecraft.core.BlockPos(0, 201, 0)).getBlock())));
        // desliga a aura: some a luz e o halo
        at(5, () -> { var sc = new com.lanterna.client.visual.PerfilScreen(com.lanterna.client.visual.PerfilScreen.Aba.VISUAL); mc.setScreen(sc); sc.escolher("padrao", 0, com.lanterna.visual.Visual.SEM_AURA); mc.setScreen(null); });
        at(30, () -> server(sp -> glog("sem aura: luz=" + com.lanterna.power.LuzAura.ativa(sp) + " cabeca=" + sp.serverLevel().getBlockState(net.minecraft.core.BlockPos.containing(sp.getEyePosition())).getBlock() + " halo=" + com.lanterna.client.flight.AuraOutline.shouldOutline(mc.player))));
        at(5, () -> shot("luz_4_semaura"));
        at(5, () -> { mc.options.hideGui = false; mc.setScreen(new com.lanterna.client.visual.PerfilScreen(com.lanterna.client.visual.PerfilScreen.Aba.VISUAL)); });
        at(20, () -> shot("luz_5_tela"));
        at(5, () -> { mc.setScreen(null); var sc = new com.lanterna.client.visual.PerfilScreen(com.lanterna.client.visual.PerfilScreen.Aba.VISUAL); mc.setScreen(sc); sc.escolher("padrao", 0, 0); mc.setScreen(null); });
        at(5, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); });
    }


    private static void sceneIntegra() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = true; mc.options.renderDistance().set(10);
            cmd("gamerule doDaylightCycle false"); cmd("gamerule doMobSpawning false"); cmd("time set 6000"); cmd("execute in minecraft:overworld run weather clear 100000"); cmd("gamemode creative"); });
        at(10, () -> cmd("execute in minecraft:overworld run tp @s 0 200 0"));
        at(60, () -> server(sp -> {
            var l = sp.serverLevel();
            for (int x = -40; x <= 40; x++) for (int z = -30; z <= 60; z++) {
                l.setBlock(new net.minecraft.core.BlockPos(x, 199, z), net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState(), 2);
                for (int y = 200; y < 240; y++) l.setBlock(new net.minecraft.core.BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
            for (var n : l.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, sp.getBoundingBox().inflate(80), e -> !(e instanceof net.minecraft.world.entity.player.Player))) n.discard();
            // baterias de mão: uma de cada forma
            int i = 0;
            for (var sh : com.lanterna.block.BatteryShape.values()) {
                l.setBlock(new net.minecraft.core.BlockPos(-6 + i * 2, 200, -6), com.lanterna.registry.ModBlocks.POWER_BATTERY.get().defaultBlockState().setValue(com.lanterna.block.PowerBatteryBlock.CORPS, sh), 3);
                i++;
            }
            // anéis em molduras numa parede
            for (int x = -6; x <= 4; x++) for (int y = 200; y < 203; y++) l.setBlock(new net.minecraft.core.BlockPos(x, y, -12), net.minecraft.world.level.block.Blocks.BLACK_CONCRETE.defaultBlockState(), 2);
            int k = 0;
            for (var c : com.lanterna.corps.BuiltinCorps.values()) {
                var fr = new net.minecraft.world.entity.decoration.ItemFrame(l, new net.minecraft.core.BlockPos(-5 + k, 201, -11), net.minecraft.core.Direction.SOUTH);
                fr.setItem(com.lanterna.item.PowerRingItem.create(c.id(), c.color(), 100), false);
                fr.setInvisible(true);
                l.addFreshEntity(fr);
                k++;
            }
            // 3 Baterias Centrais
            int[][] onde = {{-28, 30}, {0, 30}, {28, 30}};
            var ts = new com.lanterna.baterias.Tropa[]{com.lanterna.baterias.Tropa.VERDE, com.lanterna.baterias.Tropa.AZUL, com.lanterna.baterias.Tropa.LARANJA};
            for (int j = 0; j < 3; j++) {
                var t = ts[j];
                int[] o = com.lanterna.baterias.BateriaCentralItem.origem(t);
                var nucleo = new net.minecraft.core.BlockPos(onde[j][0], 200, onde[j][1]);
                var canto = nucleo.offset(-o[0], -o[1], -o[2]);
                boolean ok = l.getStructureManager().get(new net.minecraft.resources.ResourceLocation("lanterna", "bateria_central_" + t.nome)).map(st -> {
                    st.placeInWorld(l, canto, canto, new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings(), l.random, 2); return true; }).orElse(false);
                glog("central " + t.nome + " ok=" + ok + " no nucleo=" + l.getBlockState(nucleo).getBlock());
            }
            sp.teleportTo(l, -0.5, 201.5, -3.5, 180, 25);
        }));
        at(60, () -> shot("int_aneis"));
        at(5, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 0.5, 202, 0, 180, 30)));
        at(30, () -> shot("int_bat_mao"));
        at(5, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 0.5, 215, 0, 0, 12)));
        at(80, () -> shot("int_centrais"));
        at(5, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 12.5, 212, 12, 40, 15)));
        at(60, () -> shot("int_central_azul"));
        // máscara por cima da segunda camada, com o ajuste de altura
        at(5, () -> { cmd("lantern ring green"); server(sp -> { sp.teleportTo(sp.serverLevel(), 0.5, 200, -2.5, 0, 0);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); }); }); });
        at(10, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); mc.options.fov().set(30); });
        String[][] casos = {{"green", "a"}, {"green", "b"}, {"red", "a"}, {"yellow", "energia"}, {"black", "a"}, {"orange", "b"}};
        for (String[] cs : casos) {
            at(5, () -> cmd("lantern ring " + cs[0]));
            at(5, () -> server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); })));
            for (int m : new int[]{0, -4, 4}) {
                at(5, () -> { var sc = new com.lanterna.client.visual.PerfilScreen(com.lanterna.client.visual.PerfilScreen.Aba.VISUAL); mc.setScreen(sc); sc.escolher(cs[1], m); mc.setScreen(null); look(0, -5); });
                at(40, () -> shot("int_masc_" + cs[0] + "_" + cs[1] + "_" + (m < 0 ? "m" : "p") + Math.abs(m)));
            }
        }
        at(5, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); });
    }


    private static void scenePele() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = true;
            cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("execute in minecraft:overworld run weather clear 100000"); cmd("gamemode creative"); cmd("lantern ring green"); });
        at(10, () -> cmd("execute in minecraft:overworld run tp @s 0 200 0"));
        at(60, () -> server(sp -> {
            var l = sp.serverLevel();
            for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) {
                l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, 199, z), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());
                for (int y = 200; y < 210; y++) l.setBlock(new net.minecraft.core.BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); });
            sp.teleportTo(l, 0.5, 200, 0.5, 0, 0);
        }));
        at(10, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); mc.options.fov().set(40); });
        float[] giro = {0};
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.RenderPlayerEvent.Pre ev) -> {
            var pl = ev.getEntity();
            pl.yBodyRot = pl.yBodyRotO = pl.getYRot() + giro[0];
            pl.yHeadRot = pl.yHeadRotO = pl.getYRot() + giro[0];
        });
        String[][] casos = {{"green", "energia"}, {"blue", "a"}};
        for (String[] c : casos) {
            at(10, () -> server(sp -> { sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring " + c[0]);
                com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); }); }));
            at(5, () -> { var sc = new com.lanterna.client.visual.PerfilScreen(com.lanterna.client.visual.PerfilScreen.Aba.VISUAL); mc.setScreen(sc); sc.escolher(c[1], 0); mc.setScreen(null); });
            for (int modo = 0; modo < 2; modo++) {
                int mm = modo;
                at(5, () -> com.lanterna.client.uniform.PeleTraje.desligado = mm == 0);
                for (int ang : new int[]{0, 90, 180, 270}) {
                    at(5, () -> giro[0] = ang);
                    at(25, () -> shot("pele_" + c[0] + "_" + c[1] + "_" + (mm == 0 ? "3d" : "skin") + "_" + ang));
                }
            }
        }
        at(5, () -> { com.lanterna.client.uniform.PeleTraje.desligado = false; giro[0] = 0; });
        // transformação na skin
        at(5, () -> { server(sp -> sp.teleportTo(sp.serverLevel(), 0.5, 200, 0.5, 0, 0)); var sc = new com.lanterna.client.visual.PerfilScreen(com.lanterna.client.visual.PerfilScreen.Aba.VISUAL); mc.setScreen(sc); sc.escolher("a", 0); mc.setScreen(null); });
        at(10, () -> server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); })));
        at(60, () -> server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); })));
        for (int i = 0; i < 12; i++) { int k = i; at(3, () -> shot("pele_fluxo_" + String.format("%02d", k))); }
        // primeira pessoa
        at(20, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); mc.player.getInventory().selected = 8; });
        at(20, () -> shot("pele_braco"));
        at(5, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); });
    }


    private static void scenePeleBraco() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = false;
            cmd("time set 6000"); cmd("gamemode creative"); cmd("lantern ring blue"); cmd("execute in minecraft:overworld run tp @s 0 200 0 0 20"); });
        at(40, () -> server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); })));
        at(5, () -> { var sc = new com.lanterna.client.visual.PerfilScreen(com.lanterna.client.visual.PerfilScreen.Aba.VISUAL); mc.setScreen(sc); sc.escolher("a", 0); mc.setScreen(null);
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); mc.player.getInventory().selected = 8; mc.player.getInventory().setItem(8, net.minecraft.world.item.ItemStack.EMPTY); });
        at(40, () -> shot("pele_braco"));
        at(5, () -> server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> com.lanterna.power.RingPowers.togglePower(sp))));
        at(40, () -> server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> com.lanterna.power.RingPowers.togglePower(sp))));
        at(12, () -> shot("pele_braco_flui"));
    }


    private static void scenePele2() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = true;
            cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("execute in minecraft:overworld run weather clear 100000"); cmd("gamemode creative"); cmd("lantern ring white"); });
        at(10, () -> cmd("execute in minecraft:overworld run tp @s 0 200 0"));
        at(60, () -> server(sp -> {
            var l = sp.serverLevel();
            for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) {
                l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, 199, z), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());
                for (int y = 200; y < 214; y++) l.setBlock(new net.minecraft.core.BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); });
            sp.teleportTo(l, 0.5, 200, 0.5, 0, 0);
        }));
        at(10, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); mc.options.fov().set(40); });
        float[] giro = {0};
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.RenderPlayerEvent.Pre ev) -> {
            var pl = ev.getEntity();
            pl.yBodyRot = pl.yBodyRotO = pl.getYRot() + giro[0];
            pl.yHeadRot = pl.yHeadRotO = pl.getYRot() + giro[0];
        });
        String[][] casos = {{"white", "b"}, {"green", "padrao"}, {"yellow", "a"}, {"white", "a"}, {"red", "padrao"}};
        for (String[] c : casos) {
            at(10, () -> server(sp -> { sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring " + c[0]);
                com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); }); }));
            at(5, () -> { var sc = new com.lanterna.client.visual.PerfilScreen(com.lanterna.client.visual.PerfilScreen.Aba.VISUAL); mc.setScreen(sc); sc.escolher(c[1], 0); mc.setScreen(null); });
            for (int ang : new int[]{0, 135, 180, 270}) {
                at(5, () -> giro[0] = ang);
                at(30, () -> shot("p2_" + c[0] + "_" + c[1] + "_" + ang));
            }
        }
        at(5, () -> giro[0] = 0);
        at(5, () -> { cmd("lantern ring green"); });
        for (String v : new String[]{"energia", "padrao"}) for (int m : new int[]{-8, 0, 8}) {
            at(5, () -> { var sc = new com.lanterna.client.visual.PerfilScreen(com.lanterna.client.visual.PerfilScreen.Aba.VISUAL); mc.setScreen(sc); sc.escolher(v, m); mc.setScreen(null); });
            at(30, () -> shot("p2_masc_" + v + "_" + (m + 10)));
        }
        at(5, () -> { var sc = new com.lanterna.client.visual.PerfilScreen(com.lanterna.client.visual.PerfilScreen.Aba.VISUAL); mc.setScreen(sc); sc.escolher("padrao", 0); mc.setScreen(null); });
    }


    private static void sceneMogo2() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = false;
            cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("gamemode creative"); cmd("lantern ring green"); });
        // 1) waypoint no mundo: altura do chão que o marcador usa x a altura real
        at(10, () -> cmd("execute in minecraft:overworld run tp @s 100 120 100"));
        at(80, () -> server(sp -> {
            var l = sp.serverLevel();
            int real = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 110, 110);
            int cli = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 110, 110);
            int cliAntigo = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 110, 110);
            glog("waypoint: chao real=" + real + " cliente(novo)=" + cli + " cliente(antigo)=" + cliAntigo);
        }));
        at(5, () -> server(sp -> { com.lanterna.mission.MissionManager.start(sp, "terra_1"); }));
        at(40, () -> { var t = com.lanterna.client.mission.Waypoints.current(); glog("waypoint terra_1=" + (t == null ? "nulo" : t.pos())); });
        at(5, () -> shot("m2_waypoint"));
        // 2) o Mogo muda de lugar ao entrar no espaço e anda
        at(5, () -> server(sp -> glog("mogo antes=" + com.lanterna.space.SpaceBodies.byId("mogo").center())));
        at(5, () -> server(sp -> { var sp2 = sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE); sp.teleportTo(sp2, 0, 0, 0, 0, 0); }));
        at(20, () -> server(sp -> glog("mogo depois de entrar=" + com.lanterna.space.SpaceBodies.byId("mogo").center() + " cliente=" + com.lanterna.mogo.MogoOrbita.agora())));
        at(100, () -> server(sp -> glog("mogo 5s depois=" + com.lanterna.space.SpaceBodies.byId("mogo").center())));
        // olhar o Mogo de perto
        at(5, () -> server(sp -> {
            var m = com.lanterna.space.SpaceBodies.byId("mogo"); var c = m.center();
            var pos = c.add(m.radius() + 220, 40, 0);
            sp.teleportTo(sp.serverLevel(), pos.x, pos.y, pos.z, 90, 5);
        }));
        at(40, () -> shot("m2_mogo"));
        // 3) Rastro do Mogo (de longe)
        at(5, () -> server(sp -> {
            var m = com.lanterna.space.SpaceBodies.byId("mogo"); var c = m.center();
            var pos = c.add(m.radius() + 1400, 100, 600);
            sp.teleportTo(sp.serverLevel(), pos.x, pos.y, pos.z, 0, 0);
        }));
        at(20, () -> server(sp -> com.lanterna.mogo.MogoRastro.usar(sp, 0x3CFF7A)));
        at(20, () -> shot("m2_rastro"));
        // 4) Morte: o Mogo atira sempre (sem matar)
        at(5, () -> { cmd("gamemode survival"); cmd("lantern ring black"); });
        at(5, () -> server(sp -> {
            var m = com.lanterna.space.SpaceBodies.byId("mogo"); var c = m.center();
            var pos = c.add(m.radius() + 90, 30, 0);
            sp.teleportTo(sp.serverLevel(), pos.x, pos.y, pos.z, 90, 0);
            sp.setHealth(20);
        }));
        at(32, () -> shot("m2_morte_raio"));
        at(120, () -> server(sp -> glog("morte: vida=" + sp.getHealth() + " vivo=" + sp.isAlive())));
        // 5) amarelo: não atira; só se for atacado
        at(5, () -> { cmd("lantern ring yellow"); server(sp -> sp.setHealth(20)); });
        at(100, () -> server(sp -> glog("amarelo sem atirar: vida=" + sp.getHealth())));
        at(5, () -> server(sp -> {
            var m = com.lanterna.space.SpaceBodies.byId("mogo"); var c = m.center();
            var pos = c.add(m.radius() + 25, 0, 0);
            sp.teleportTo(sp.serverLevel(), pos.x, pos.y, pos.z, 90, 0);
        }));
        at(10, () -> server(sp -> {
            var m = com.lanterna.space.SpaceBodies.byId("mogo"); var c = m.center();
            var dir = c.subtract(sp.getEyePosition()).normalize();
            com.lanterna.construct.ConstructEntity.spawnProjectile(sp, com.lanterna.construct.ConstructEntity.Kind.BOLT, dir, 2.2, 0xFFD040, 4f, 1f);
        }));
        at(80, () -> server(sp -> glog("amarelo depois de atirar: vida=" + sp.getHealth())));
        at(5, () -> { cmd("gamemode creative"); cmd("lantern ring green"); });
        at(5, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); });
    }


    private static void sceneFrenesi() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = false;
            cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("gamemode survival"); cmd("lantern ring black"); cmd("difficulty normal"); });
        at(10, () -> cmd("execute in minecraft:overworld run tp @s 0 120 0"));
        // o Mogo novo de perto (no espaço)
        at(40, () -> server(sp -> {
            var m = com.lanterna.space.SpaceBodies.byId("mogo"); var c = m.center();
            var pos = c.add(m.radius() + 260, 60, 0);
            sp.teleportTo(sp.server.getLevel(com.lanterna.space.SpaceBodies.SPACE), pos.x, pos.y, pos.z, 90, 8);
        }));
        at(5, () -> cmd("gamemode creative"));
        at(50, () -> shot("fr_mogo"));
        at(5, () -> server(sp -> {
            var m = com.lanterna.space.SpaceBodies.byId("mogo"); var c = m.center();
            var pos = c.add(0, 60, m.radius() + 260);
            sp.teleportTo(sp.serverLevel(), pos.x, pos.y, pos.z, 180, 8);
        }));
        at(40, () -> shot("fr_mogo2"));
        at(5, () -> cmd("gamemode survival"));
        // o frenesi
        at(10, () -> cmd("lantern frenzy"));
        at(60, () -> server(sp -> glog("frenesi: dim=" + sp.level().dimension().location() + " ativo=" + com.lanterna.morte.Frenesi.ativo(sp))));
        at(5, () -> shot("fr_1"));
        // garante gente para caçar perto
        at(5, () -> server(sp -> { for (int i = 0; i < 6; i++) { var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(sp.serverLevel()); z.moveTo(sp.getX() + 6 + i * 2, sp.getY(), sp.getZ() + 4, 0, 0); sp.serverLevel().addFreshEntity(z); } }));
        at(80, () -> shot("fr_2"));
        at(200, () -> shot("fr_3"));
        at(200, () -> server(sp -> glog("frenesi depois de 25s: ativo=" + com.lanterna.morte.Frenesi.ativo(sp) + " vivo=" + sp.isAlive() + " pos=" + sp.blockPosition())));
        at(400, () -> server(sp -> glog("frenesi depois de 45s: ativo=" + com.lanterna.morte.Frenesi.ativo(sp) + " pos=" + sp.blockPosition())));
        at(5, () -> shot("fr_4"));
        at(1200, () -> server(sp -> glog("frenesi depois de 105s: ativo=" + com.lanterna.morte.Frenesi.ativo(sp) + " dim=" + sp.level().dimension().location() + " pos=" + sp.blockPosition())));
        at(5, () -> shot("fr_5"));
        at(5, () -> cmd("lantern frenzy stop"));
        at(20, () -> glog("cliente solto=" + !com.lanterna.client.morte.ClienteFrenesi.ativo()));
        at(5, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); });
    }

    /** Textos que estouram a tela: HUDs e menus em interface grande (escala 4 em 1920x1080 e escala 3 em 1280x720). */
    private static void sceneTextos() {
        Minecraft mc = Minecraft.getInstance();
        int[][] cfgs = {{1920, 1080, 4}, {1280, 720, 3}};
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.renderDistance().set(6); mc.options.hideGui = false;
            cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("gamemode creative"); cmd("lantern ring green"); });
        at(10, () -> cmd("execute in minecraft:overworld run tp @s 0 120 0"));
        at(40, () -> server(sp -> {
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(d -> { if (!d.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); });
            var ms = com.lanterna.mission.Missions.all();
            String id = System.getProperty("lanterna.missao", ms.iterator().next().id());
            com.lanterna.mission.MissionManager.start(sp, id);
            glog("missoes=" + ms.stream().map(com.lanterna.mission.Mission::id).toList());
        }));
        for (int[] c : cfgs) {
            String tag = c[0] + "x" + c[1] + "_s" + c[2];
            at(20, () -> { mc.setScreen(null); mc.getWindow().setWindowed(c[0], c[1]); });
            at(10, () -> { mc.options.guiScale().set(c[2]); mc.resizeDisplay(); glog(tag + " gui=" + mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight()); });
            at(10, () -> { mc.gui.getChat().clearMessages(false); server(sp -> {
                com.lanterna.terra.RitualBateria.explicar(sp, 0);
                sp.displayClientMessage(net.minecraft.network.chat.Component.literal("Mensagem longa de teste na barra de ação que não cabe na tela com interface grande de jeito nenhum mesmo"), true);
                sp.displayClientMessage(net.minecraft.network.chat.Component.literal("Curta na barra"), true);
            }); });
            at(20, () -> shot("tx_hud_" + tag));
            at(5, () -> { com.lanterna.client.construct.ConstructWheelScreen.pinned = true; mc.setScreen(new com.lanterna.client.construct.ConstructWheelScreen()); });
            at(15, () -> shot("tx_roda_" + tag));
            at(5, () -> mc.setScreen(new com.lanterna.client.mission.JournalScreen()));
            at(15, () -> shot("tx_diario_" + tag));
            at(5, () -> mc.setScreen(com.lanterna.client.mission.JournalScreen.ringTab()));
            at(15, () -> shot("tx_diarioanel_" + tag));
            at(5, () -> mc.setScreen(new com.lanterna.client.visual.PerfilScreen(com.lanterna.client.visual.PerfilScreen.Aba.ESTATISTICAS)));
            at(15, () -> shot("tx_perfil_" + tag));
            at(5, () -> mc.setScreen(new com.lanterna.client.visual.PerfilScreen(com.lanterna.client.visual.PerfilScreen.Aba.VISUAL)));
            at(15, () -> shot("tx_visual_" + tag));
            at(5, () -> mc.setScreen(new com.lanterna.client.fonte.ArvoreScreen()));
            at(15, () -> shot("tx_arvore_" + tag));
            at(5, () -> mc.setScreen(new com.lanterna.client.screen.StarMapScreen()));
            at(15, () -> shot("tx_mapa_" + tag));
            at(5, () -> mc.setScreen(new com.lanterna.client.voz.ComunicadorScreen()));
            at(15, () -> shot("tx_comunicador_" + tag));
            at(5, () -> mc.setScreen(new com.lanterna.client.oficina.OficinaScreen()));
            at(15, () -> shot("tx_oficina_" + tag));
            at(5, () -> { com.lanterna.client.construct.ConstructWheelScreen.pinned = false; mc.setScreen(null); });
        }
        at(5, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); });
        at(5, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** Respostas dos comandos de teste, nomes de guildas e trajes com o jogo em inglês. */
    private static void sceneIngles() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { cmd("gamemode creative"); cmd("lantern ring indigo"); });
        at(20, () -> { mc.gui.getChat().clearMessages(false); cmd("lantern help"); });
        at(20, () -> shot("en_ajuda"));
        at(5, () -> { mc.gui.getChat().clearMessages(false); cmd("lantern full"); cmd("lantern level 12"); cmd("lantern death hungry"); cmd("lantern mission_complete xyz"); cmd("lantern power genesis"); });
        at(20, () -> shot("en_cmds"));
        at(5, () -> server(sp -> {
            glog("guilda=" + com.lanterna.guilda.Guilda.exibir("Tropa Verde").getString() + " / " + com.lanterna.guilda.Guilda.exibir("Conselho da Tropa").getString() + " / " + com.lanterna.guilda.Guilda.exibir("Meus Amigos").getString());
        }));
        at(5, () -> glog("traje=" + net.minecraft.network.chat.Component.translatable("traje.lanterna.indigo_b").getString() + " / " + net.minecraft.network.chat.Component.translatable("item.lanterna.traje_preto_a_helmet").getString()
                + " / npc=" + net.minecraft.network.chat.Component.translatable("terra.lanterna.titulo.dra", "Lívia Andrade").getString()
                + " / cmd=" + net.minecraft.network.chat.Component.translatable("cmd.lanterna.maximo", 50).getString()));
        at(5, () -> mc.setScreen(new com.lanterna.client.visual.PerfilScreen(com.lanterna.client.visual.PerfilScreen.Aba.VISUAL)));
        at(15, () -> shot("en_visual"));
        at(5, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); });
        at(5, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** Ves'Kai ferido (ajoelhado no cajado, textura machucada) ao lado de um saudável; traje sem máscara; anel sem energia. */
    private static void sceneVesKai() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.hideGui = true; cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("gamemode creative"); cmd("gamerule doMobSpawning false"); });
        at(10, () -> cmd("execute in minecraft:overworld run tp @s 0 100 0 0 0"));
        at(10, () -> cmd("fill -6 99 -2 6 99 10 minecraft:smooth_stone"));
        at(10, () -> cmd("kill @e[type=!player]"));
        at(10, () -> server(sp -> {
            var l = sp.serverLevel();
            var e = com.lanterna.lore.LoreEntities.typeOf(com.lanterna.lore.entity.Race.VES_KAI).create(l);
            e.moveTo(0, 100, 4, 180, 0);
            e.setYHeadRot(180); e.setYBodyRot(180);
            e.setNoAi(true);
            l.addFreshEntity(e);
            e.setFlag(com.lanterna.lore.entity.RaceEntity.WOUNDED, true);
        }));
        at(10, () -> { cmd("tp @s 0 100.0 2.0 0 18"); cmd("effect give @s minecraft:night_vision 999 0 true"); });
        at(80, () -> shot("vk_frente"));
        at(5, () -> cmd("tp @s 2 100.0 4 90 18"));
        at(30, () -> shot("vk_lado"));
        at(5, () -> server(sp -> sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, sp.getBoundingBox().inflate(10)).forEach(v -> v.setFlag(com.lanterna.lore.entity.RaceEntity.WOUNDED, false))));
        at(30, () -> shot("vk_curado"));
        // traje sem máscara e anel sem energia (aura e brilho apagados)
        at(5, () -> { mc.options.hideGui = false; cmd("kill @e[type=!player]"); cmd("tp @s 10 100 10 0 0"); cmd("lantern ring green"); cmd("lantern full"); });
        at(10, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.visual.VisualPackets.Pedido("a", 0, com.lanterna.visual.Visual.SEM_MASCARA)));
        at(60, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); cmd("time set 18000");
            glog("look=" + com.lanterna.client.visual.ClientVisual.of(mc.player.getId()) + " semMascara=" + com.lanterna.client.visual.ClientVisual.of(mc.player.getId()).semMascara()); });
        at(20, () -> shot("vk_semmascara_cheio"));
        for (int i = 0; i < 30; i++) at(1, () -> server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(d -> com.lanterna.power.RingPowers.setCharge(sp, d, 0))));
        at(1, () -> { glog("vazio=" + com.lanterna.client.ClientVisibleRings.semEnergia(mc.player) + " carga=" + com.lanterna.client.ClientRingData.charge); shot("vk_semmascara_vazio"); });
        at(1, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.visual.VisualPackets.Pedido("a", 0, 0)));
        for (int i = 0; i < 20; i++) at(1, () -> server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(d -> com.lanterna.power.RingPowers.setCharge(sp, d, 0))));
        at(1, () -> shot("vk_commascara_vazio"));
        at(5, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); });
        at(5, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** Nok: feridos em volta da base; Odym: Ecos subindo nas ilhas. */
    private static void sceneNokFeridos() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { cmd("gamemode survival"); cmd("lantern ring indigo"); cmd("effect give @s minecraft:resistance 9999 4 true"); cmd("effect give @s minecraft:night_vision 9999 0 true"); });
        at(10, () -> cmd("execute in lanterna:nok run tp @s 0 120 0"));
        waitFor(() -> mc.level.dimension().location().getPath().equals("nok") && mc.screen == null, 900);
        at(100, () -> { cmd("tp @s 0 ~ 0"); server(sp -> sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, sp.getBoundingBox().inflate(48, 200, 48), r -> r.race() == com.lanterna.lore.entity.Race.VES_KAI && r.role().isEmpty()).forEach(net.minecraft.world.entity.Entity::discard)); });
        at(200, () -> server(sp -> {
            var l = sp.serverLevel();
            glog("vigia=" + com.lanterna.lore.world.PlanetSites.vigiarBase(l, com.lanterna.lore.PlanetLore.NOK) + " obra=" + com.lanterna.cidade.Obra.ocupada());
            for (int k = 0; k < 8; k++) {
                double a = k * Math.PI / 4; int x = (int) Math.round(Math.cos(a) * 17), z = (int) Math.round(Math.sin(a) * 17);
                int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                var at = new net.minecraft.core.BlockPos(x, y, z);
                glog("p" + k + " " + at + " below=" + l.getBlockState(at.below()) + " fluid=" + l.getFluidState(at).getType() + " sturdy=" + l.getBlockState(at.below()).isFaceSturdy(l, at.below(), net.minecraft.core.Direction.UP));
            }
        }));
        at(100, () -> server(sp -> {
            var vs = sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, sp.getBoundingBox().inflate(48, 200, 48), r -> r.race() == com.lanterna.lore.entity.Race.VES_KAI);
            glog("nok vk=" + vs.size() + " feridos=" + vs.stream().filter(v -> v.hasFlag(com.lanterna.lore.entity.RaceEntity.WOUNDED)).count());
            var f = vs.stream().filter(v -> v.hasFlag(com.lanterna.lore.entity.RaceEntity.WOUNDED)).findFirst().orElse(null);
            if (f != null) sp.teleportTo(f.getX() + 2.5, f.getY() + 0.5, f.getZ() + 0.5);
        }));
        at(40, () -> { mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
                mc.level.getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, mc.player.getBoundingBox().inflate(6), r -> r.hasFlag(com.lanterna.lore.entity.RaceEntity.WOUNDED)).stream().findFirst().map(e -> e.position().add(0, 0.8, 0)).orElse(mc.player.position())); });
        at(10, () -> shot("nok_ferido"));
        at(5, () -> cmd("execute in lanterna:odym run tp @s 0 120 0"));
        waitFor(() -> mc.level.dimension().location().getPath().equals("odym") && mc.screen == null, 900);
        at(200, () -> server(sp -> {
            int t = 0; for (int i = 0; i < 12; i++) t += com.lanterna.lore.world.EcosOdym.tentar(sp);
            glog("odym ecos nascidos em 12 tentativas=" + t + " perto=" + sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.LoreCreatures.Eco.class, sp.getBoundingBox().inflate(64)).size());
        }));
        at(5, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); });
        at(5, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** Parede se formando com o fio do anel, picareta na frente da mão e a broca abrindo túnel. */
    private static void sceneConstrutos2() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("gamemode creative"); cmd("gamerule doMobSpawning false");
            cmd("lantern ring green"); cmd("lantern max"); cmd("effect give @s minecraft:night_vision 9999 0 true"); });
        at(10, () -> cmd("execute in minecraft:overworld run tp @s 0 100 0 0 0"));
        at(10, () -> { cmd("fill -10 99 -10 10 99 30 minecraft:smooth_stone"); cmd("fill -10 100 -10 10 110 30 minecraft:air"); cmd("fill -4 100 14 4 106 20 minecraft:stone"); });
        at(30, () -> { cmd("tp @s 0 100 0 0 0"); });
        at(10, () -> { mc.options.hideGui = true; mc.gui.getChat().clearMessages(false); mc.gui.clear(); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); cmd("tp @s 0 100 0 -35 25"); });
        at(5, () -> server(sp -> com.lanterna.construct.Constructs.cast(sp, "parede")));
        at(3, () -> shot("c2_parede_04"));
        at(4, () -> { shot("c2_parede_08"); if (false) {
            int n = 0, f = 0; long fd = -1;
            for (var q : net.minecraft.core.BlockPos.betweenClosed(-6, 99, -6, 6, 108, 6)) {
                var st = mc.level.getBlockState(q);
                if (st.is(com.lanterna.construct.ConstructRegistry.CONSTRUCT_BLOCK.get())) { n++; if (st.getValue(com.lanterna.construct.ConstructBlock.FORMANDO)) f++;
                    if (mc.level.getBlockEntity(q) instanceof com.lanterna.construct.ConstructBlock.Entity be) fd = be.formaDe(); }
            }
            glog("cliente: blocos=" + n + " formando=" + f + " formaDe=" + fd + " agora=" + mc.level.getGameTime()); }
        });
        at(4, () -> shot("c2_parede_14"));
        at(20, () -> shot("c2_parede_fim"));
        at(2, () -> mc.options.hideGui = false);
        // picareta: olhando para a pedra
        at(5, () -> { cmd("fill -10 100 -10 10 110 10 minecraft:air"); cmd("tp @s 0 100 10 0 10"); });
        at(10, () -> { mc.options.hideGui = true; server(sp -> com.lanterna.construct.Constructs.cast(sp, "picareta")); });
        at(2, () -> mc.options.particles().set(net.minecraft.client.ParticleStatus.MINIMAL));
        at(14, () -> shot("c2_picareta_3p"));
        at(2, () -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        at(6, () -> shot("c2_picareta_1p"));
        at(2, () -> server(sp -> com.lanterna.construct.Constructs.release(sp, null)));
        // broca
        at(5, () -> { mc.options.particles().set(net.minecraft.client.ParticleStatus.MINIMAL); cmd("fill -4 100 12 4 106 20 minecraft:stone"); cmd("tp @s 0 101 9.5 0 8"); server(sp -> com.lanterna.construct.Constructs.cast(sp, "broca")); });
        at(12, () -> shot("c2_broca_1p"));
        at(2, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        at(10, () -> shot("c2_broca_3p"));
        at(60, () -> { glog("tunel: ar em 0,101,15=" + mc.level.getBlockState(new net.minecraft.core.BlockPos(0, 101, 15)).isAir() + " 1,102,15=" + mc.level.getBlockState(new net.minecraft.core.BlockPos(1, 102, 15)).isAir()); shot("c2_broca_tunel"); });
        at(2, () -> server(sp -> com.lanterna.construct.Constructs.release(sp, null)));
        // broca no ar, vista de lado e de frente
        at(5, () -> { cmd("tp @s 0 101 -6 90 0"); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); server(sp -> com.lanterna.construct.Constructs.cast(sp, "broca")); });
        at(12, () -> shot("c2_broca_ar_frente"));
        at(2, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        at(2, () -> server(sp -> com.lanterna.construct.Constructs.release(sp, null)));
        // de lado: broca e picareta seguradas por um suporte de armadura virado para +x
        at(4, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); cmd("fill -6 100 12 6 107 13 minecraft:stone"); cmd("tp @s 0.5 101 7.5 0 8");
            server(sp -> {
                var l = sp.serverLevel();
                for (int k = 0; k < 2; k++) {
                    var st = new net.minecraft.world.entity.decoration.ArmorStand(l, -1.5, 100.6, 11 - k * 1.6);
                    st.setYRot(-90); st.setYHeadRot(-90); st.setYBodyRot(-90); st.setNoGravity(true); st.setInvisible(true);
                    l.addFreshEntity(st);
                    var c = com.lanterna.construct.ConstructEntity.create(st, k == 0 && !Boolean.getBoolean("lanterna.dbgbroca") ? com.lanterna.construct.ConstructEntity.Kind.DRILL : com.lanterna.construct.ConstructEntity.Kind.PICKAXE, 0x2BFF4A, 400, 0, 1f);
                    c.setEnd(st.getEyePosition().add(10, 0, 0));
                    l.addFreshEntity(c);
                }
            }); });
        at(20, () -> shot("c2_lado"));
        at(5, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); });
        at(5, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    private static void sceneEscolha() {
        Minecraft mc = Minecraft.getInstance();
        String only = System.getProperty("lanterna.tropas", "green,red,yellow,blue,violet,indigo,orange,black,white");
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.renderDistance().set(8); mc.options.hideGui = true;
            cmd("gamerule doDaylightCycle false"); cmd("gamerule doMobSpawning false"); cmd("time set 6000"); cmd("execute in minecraft:overworld run weather clear 100000"); cmd("gamemode creative"); });
        at(10, () -> cmd("execute in minecraft:overworld run tp @s 0 200 0"));
        at(60, () -> server(sp -> {
            var l = sp.serverLevel();
            for (int x = -30; x <= 30; x++) for (int z = -30; z <= 30; z++) {
                l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, 199, z), (x * 7 + z * 13) % 11 == 0 ? net.minecraft.world.level.block.Blocks.MOSS_BLOCK.defaultBlockState() : net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());
                for (int y = 200; y < 210; y++) l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            }
            for (var z : l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(80))) z.discard();
            com.lanterna.power.RingPowers.removeRing(sp);
            sp.teleportTo(l, 0.5, 200, 0.5, 0, 0);
        }));
        for (String tropa : only.split(",")) {
            at(10, () -> server(sp -> {
                com.lanterna.capability.ModCapabilities.get(sp).ifPresent(d -> { d.clearPending(); });
                com.lanterna.power.RingPowers.removeRing(sp);
                sp.teleportTo(sp.serverLevel(), 0.5, 200, 0.5, 0, 0);
                sp.removeAllEffects();
                boolean ok = com.lanterna.selection.SelectionManager.startSelection(sp, new net.minecraft.resources.ResourceLocation("lanterna", tropa));
                glog("escolha " + tropa + " ok=" + ok);
            }));
            at(50, () -> { glog(tropa + " shot1 yaw=" + mc.player.getYRot() + " body=" + mc.player.yBodyRot + " head=" + mc.player.yHeadRot + " cam=" + mc.gameRenderer.getMainCamera().getYRot()); shot("escolha_" + tropa + "_1"); });
            at(60, () -> { glog(tropa + " shot2 yaw=" + mc.player.getYRot() + " body=" + mc.player.yBodyRot + " head=" + mc.player.yHeadRot + " cam=" + mc.gameRenderer.getMainCamera().getYRot()); shot("escolha_" + tropa + "_2"); });
            at(46, () -> { glog(tropa + " shot3 yaw=" + mc.player.getYRot() + " body=" + mc.player.yBodyRot + " head=" + mc.player.yHeadRot + " cam=" + mc.gameRenderer.getMainCamera().getYRot()); shot("escolha_" + tropa + "_3"); });
            at(22, () -> { glog(tropa + " shot4 yaw=" + mc.player.getYRot() + " body=" + mc.player.yBodyRot + " head=" + mc.player.yHeadRot + " cam=" + mc.gameRenderer.getMainCamera().getYRot()); shot("escolha_" + tropa + "_4"); });
            at(14, () -> { glog(tropa + " shot5 yaw=" + mc.player.getYRot() + " body=" + mc.player.yBodyRot + " head=" + mc.player.yHeadRot + " cam=" + mc.gameRenderer.getMainCamera().getYRot()); shot("escolha_" + tropa + "_5"); });
            at(2, () -> server(sp -> com.lanterna.capability.ModCapabilities.get(sp).ifPresent(d -> d.clearPending())));
            at(20, () -> {});
        }
        at(5, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); });
    }

    private static void sceneEnergia() {
        Minecraft mc = Minecraft.getInstance();
        net.minecraft.core.BlockPos MIN = new net.minecraft.core.BlockPos(0, 200, 10), CONV = MIN.east(), GER = new net.minecraft.core.BlockPos(-7, 200, 3), REF = GER.east();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.renderDistance().set(8);
            cmd("gamerule doDaylightCycle false"); cmd("gamerule doMobSpawning false"); cmd("time set 6000"); cmd("execute in minecraft:overworld run weather clear 100000"); cmd("gamemode creative"); });
        at(10, () -> cmd("execute in minecraft:overworld run tp @s 0 200 0"));
        at(60, () -> server(sp -> {
            var l = sp.serverLevel();
            for (int x = -24; x <= 24; x++) for (int z = -20; z <= 34; z++) {
                l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, 199, z), (x + z) % 7 == 0 ? net.minecraft.world.level.block.Blocks.COARSE_DIRT.defaultBlockState() : net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());
                for (int y = 200; y < 214; y++) l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            }
            for (var z : l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(80))) z.discard();
            var E = com.lanterna.energia.EnergiaRegistro.class;
            l.setBlockAndUpdate(MIN, com.lanterna.energia.EnergiaRegistro.MINERADORA.get().defaultBlockState().setValue(com.lanterna.energia.MaquinaBlock.FACING, net.minecraft.core.Direction.NORTH));
            l.setBlockAndUpdate(CONV, com.lanterna.energia.EnergiaRegistro.CONVERSOR.get().defaultBlockState().setValue(com.lanterna.energia.MaquinaBlock.FACING, net.minecraft.core.Direction.NORTH));
            l.setBlockAndUpdate(GER, com.lanterna.energia.EnergiaRegistro.GERADOR.get().defaultBlockState().setValue(com.lanterna.energia.GeradorEmocionalBlock.EMOCAO, com.lanterna.baterias.Tropa.VERMELHO));
            l.setBlockAndUpdate(REF, com.lanterna.energia.EnergiaRegistro.REFINARIA.get().defaultBlockState());
            if (l.getBlockEntity(MIN) instanceof com.lanterna.energia.MineradoraBE m) m.instalar("", l.getGameTime());
            if (l.getBlockEntity(CONV) instanceof com.lanterna.energia.ConversorBE c)
                c.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER).ifPresent(h -> h.insertItem(0, new net.minecraft.world.item.ItemStack(com.lanterna.energia.EnergiaRegistro.NUCLEO.get(), 8), false));
            if (l.getBlockEntity(REF) instanceof com.lanterna.energia.RefinariaBE r)
                r.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER).ifPresent(h -> h.insertItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.REDSTONE, 16), false));
            sp.teleportTo(l, -3.5, 203.0, -3.5, -20, 12);
        }));
        at(2, () -> mc.options.hideGui = true);
        at(26, () -> shot("energia_montando"));
        at(100, () -> server(sp -> {
            var l = sp.serverLevel();
            if (l.getBlockEntity(MIN) instanceof com.lanterna.energia.MineradoraBE m) glog("mineradora estado=" + m.estado + " energia=" + m.energia() + " progresso=" + m.progresso + " ciclo=" + m.ciclo());
            if (l.getBlockEntity(CONV) instanceof com.lanterna.energia.ConversorBE c) glog("conversor energia=" + c.energia());
        }));
        at(30, () -> shot("energia_mineradora"));
        at(37, () -> shot("energia_mineradora2"));
        at(2, () -> server(sp -> sp.teleportTo(sp.serverLevel(), -6.5, 204.5, 0.5, -122, 18)));
        at(20, () -> shot("energia_lateral"));
        at(2, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 7.5, 202.5, 4.5, 40, 10)));
        at(20, () -> shot("energia_braco"));
        at(2, () -> server(sp -> sp.teleportTo(sp.serverLevel(), -8.5, 201.6, -1.5, -15, 25)));
        // gerador de raiva: criaturas morrendo perto
        at(5, () -> server(sp -> {
            var l = sp.serverLevel();
            for (int i = 0; i < 4; i++) {
                var z = net.minecraft.world.entity.EntityType.PIG.create(l);
                z.moveTo(GER.getX() + 2.5, 200, GER.getZ() + 0.5 + i, 0, 0);
                l.addFreshEntity(z);
                z.kill();
            }
        }));
        at(45, () -> server(sp -> {
            var l = sp.serverLevel();
            if (l.getBlockEntity(GER) instanceof com.lanterna.energia.GeradorEmocionalBE g) glog("gerador raiva mb=" + g.quantidade() + " ritmo=" + g.ritmo);
            if (l.getBlockEntity(REF) instanceof com.lanterna.energia.RefinariaBE r) { glog("refinaria recebeu=" + r.quantidade()); r.encher(2000); }
        }));
        at(15, () -> shot("energia_gerador"));
        at(340, () -> server(sp -> {
            var l = sp.serverLevel();
            if (l.getBlockEntity(REF) instanceof com.lanterna.energia.RefinariaBE r)
                r.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER).ifPresent(h -> glog("refinaria cristais=" + h.getStackInSlot(1).getCount() + " mb=" + r.quantidade()));
            if (l.getBlockEntity(MIN) instanceof com.lanterna.energia.MineradoraBE m) { glog("antes offline essencias=" + m.essencias() + " energia=" + m.energia()); m.fingirAusencia(3_600_000L); }
        }));
        at(5, () -> server(sp -> {
            var l = sp.serverLevel();
            if (l.getBlockEntity(MIN) instanceof com.lanterna.energia.MineradoraBE m) glog("depois de 1h offline essencias=" + m.essencias() + " energia=" + m.energia());
        }));
        // ataque (à noite, para os zumbis não queimarem)
        at(5, () -> { cmd("time set 18000"); server(sp -> com.lanterna.energia.MineradoraAtaques.ataque(sp.serverLevel(), MIN)); });
        at(400, () -> server(sp -> {
            var l = sp.serverLevel();
            long n = l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(MIN).inflate(30), e -> e.getPersistentData().contains(com.lanterna.energia.MineradoraAtaques.TAG)).size();
            if (l.getBlockEntity(MIN) instanceof com.lanterna.energia.MineradoraBE m) glog("ataque: atacantes=" + n + " integridade=" + m.integridade + " estado=" + m.estado);
            sp.teleportTo(l, -4.5, 203.5, -5.5, -16, 14);
        }));
        at(20, () -> shot("energia_ataque"));
        at(5, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); });
    }

    private static void sceneOficina() {
        Minecraft mc = Minecraft.getInstance();
        String[] mods = {"espada", "escudo", "flecha", "martelo", "carro", "muralha"};
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.renderDistance().set(8);
            cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("execute in minecraft:overworld run weather clear 100000"); cmd("gamemode creative"); cmd("lantern ring green"); });
        at(10, () -> cmd("execute in minecraft:overworld run tp @s 0 200 0"));
        at(60, () -> server(sp -> {
            var l = sp.serverLevel();
            for (int x = -20; x <= 20; x++) for (int z = -20; z <= 30; z++) l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, 199, z), net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState());
            sp.teleportTo(l, 0.5, 200, 0.5, 0, 0);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(d -> { if (!d.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); });
            for (var z : l.getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class, sp.getBoundingBox().inflate(60))) z.discard();
        }));
        for (int i = 0; i < mods.length; i++) {
            int s = i;
            at(2, () -> { var p = com.lanterna.construct.oficina.Modelos.TODOS.get(mods[s]).get(); p.nome = mods[s];
                com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.construct.oficina.MeusConstrutos.Salvar(s, p)); });
        }
        // editor
        at(20, () -> { var t = new com.lanterna.client.oficina.OficinaScreen(); mc.setScreen(t); });
        at(20, () -> shot("oficina_editor_espada"));
        at(2, () -> { if (mc.screen instanceof com.lanterna.client.oficina.OficinaScreen o) o.carregar(com.lanterna.construct.oficina.Modelos.TODOS.get("carro").get()); });
        at(10, () -> shot("oficina_editor_carro"));
        at(2, () -> { if (mc.screen instanceof com.lanterna.client.oficina.OficinaScreen o) { o.carregar(com.lanterna.construct.oficina.Modelos.TODOS.get("martelo").get()); o.testar(true); } });
        at(12, () -> shot("oficina_editor_teste"));
        at(2, () -> { if (mc.screen instanceof com.lanterna.client.oficina.OficinaScreen o) { o.testar(false); var p = com.lanterna.construct.oficina.Modelos.TODOS.get("espada").get(); p.liso = false; o.carregar(p); } });
        at(10, () -> shot("oficina_editor_quadrado"));
        // 0.61.5: montar com formas prontas: uma bola no chão, um cilindro em cima e um cone no topo
        at(2, () -> { if (mc.screen instanceof com.lanterna.client.oficina.OficinaScreen o) {
            o.carregar(new com.lanterna.construct.oficina.Projeto()); int[] c = o.centroVista();
            o.formaTeste("bola", 8); o.mouseClicked(c[0], c[1], 0); o.mouseReleased(c[0], c[1], 0); } });
        at(5, () -> shot("oficina_formas1"));
        at(2, () -> { if (mc.screen instanceof com.lanterna.client.oficina.OficinaScreen o) { int[] c = o.centroVista();
            o.formaTeste("cilindro", 5); for (int k = 0; k < 40; k++) { o.mouseClicked(c[0], c[1] - k * 2, 0); o.mouseReleased(c[0], c[1] - k * 2, 0); }
            glog("formas: cubinhos=" + com.lanterna.client.oficina.OficinaCliente.class.getSimpleName()); } });
        at(5, () -> shot("oficina_formas2"));
        at(2, () -> mc.setScreen(null));
        at(10, () -> glog("meus=" + java.util.Arrays.stream(com.lanterna.client.oficina.OficinaCliente.MEUS).map(p -> p == null ? "-" : p.nome + "/" + p.comp + "/" + p.quantos()).toList()));
        // no mundo
        at(5, () -> { com.lanterna.client.camera.CameraLanterna.ligada = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); mc.options.hideGui = true; });
        at(5, () -> server(sp -> com.lanterna.construct.oficina.MeusConstrutos.lancar(sp, 0)));
        at(14, () -> shot("oficina_arma"));
        at(2, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.construct.oficina.MeusConstrutos.Golpe()));
        at(3, () -> shot("oficina_arma_golpe"));
        at(14, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        at(4, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.construct.oficina.MeusConstrutos.Golpe()));
        at(3, () -> shot("oficina_arma_golpe_costas"));
        at(14, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); server(sp -> com.lanterna.construct.oficina.MeusConstrutos.lancar(sp, 0)); });
        at(15, () -> server(sp -> com.lanterna.construct.oficina.MeusConstrutos.lancar(sp, 1)));
        at(4, () -> shot("oficina_escudo_montando"));
        at(10, () -> shot("oficina_escudo"));
        at(5, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); server(sp -> { com.lanterna.construct.oficina.MeusConstrutos.lancar(sp, 1); }); });
        at(10, () -> { mc.player.setXRot(2); server(sp -> { sp.setXRot(2); com.lanterna.construct.oficina.MeusConstrutos.lancar(sp, 2); }); });
        at(3, () -> shot("oficina_flecha"));
        at(20, () -> { mc.player.setXRot(8); server(sp -> { sp.setXRot(8); com.lanterna.construct.oficina.MeusConstrutos.lancar(sp, 3); }); });
        at(22, () -> shot("oficina_martelo_alto"));
        at(7, () -> shot("oficina_martelo_queda"));
        at(3, () -> shot("oficina_martelo_onda"));
        at(30, () -> { mc.player.setXRot(10); server(sp -> { sp.setXRot(10); com.lanterna.construct.oficina.MeusConstrutos.lancar(sp, 5); }); });
        at(20, () -> shot("oficina_muralha"));
        at(20, () -> server(sp -> com.lanterna.construct.oficina.MeusConstrutos.lancar(sp, 4)));
        at(5, () -> mc.options.keyUp.setDown(true));
        at(20, () -> { mc.options.keyUp.setDown(false); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); });
        at(5, () -> shot("oficina_carro"));
        at(5, () -> glog("montado=" + (mc.player.getVehicle() != null ? mc.player.getVehicle().getClass().getSimpleName() : "nao") + " pos=" + mc.player.position()));
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }

    private static void sceneNaves2() {
        Minecraft mc = Minecraft.getInstance();
        java.util.UUID[] minha = {null};
        int[] alvoId = {-1};
        float[] hp0 = {0};
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.renderDistance().set(8);
            cmd("gamerule doDaylightCycle false"); cmd("gamerule keepInventory false"); cmd("execute in minecraft:overworld run weather clear 100000"); cmd("lantern ring green"); });
        at(20, () -> cmd("lantern max"));
        at(10, () -> cmd("execute in lanterna:oa run tp @s 60 140 60"));
        waitFor(() -> mc.level.dimension().location().getPath().equals("oa") && mc.screen == null, 900);
        // ---- 1. pousar descendo devagar de ~50 blocos ----
        at(60, () -> server(sp -> {
            var l = sp.serverLevel();
            for (var n : l.getEntitiesOfClass(com.lanterna.naves.NaveEntity.class, sp.getBoundingBox().inflate(120))) n.discard();
            int h = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 60, 60);
            var n = com.lanterna.naves.NaveEntity.create(l, com.lanterna.naves.NaveTipo.NAVE_LANCEIRA, "green");
            n.moveTo(60.5, h + 50, 60.5, 0, 0);
            n.setDono(sp.getUUID());
            l.addFreshEntity(n);
            minha[0] = n.getUUID();
            sp.getInventory().add(com.lanterna.tropa.TropaItems.ChaveNave.forShip(n.getUUID(), "nave_lanceira", "green"));
            sp.teleportTo(l, 60.5, h + 51, 60.5, 0, 0);
            sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            sp.removeAllEffects();
            sp.setHealth(sp.getMaxHealth());
            sp.startRiding(n, true);
            hp0[0] = sp.getHealth();
        }));
        at(20, () -> com.lanterna.client.KeyBindings.NAVE_DESCER.setDown(true));
        at(400, () -> com.lanterna.client.KeyBindings.NAVE_DESCER.setDown(false));
        at(40, () -> server(sp -> glog("queda: vida antes=" + hp0[0] + " depois=" + sp.getHealth() + " montado=" + (sp.getVehicle() != null) + " y=" + Math.round(sp.getY())
                + " ultimo dano=" + (sp.getLastDamageSource() == null ? "nenhum" : sp.getLastDamageSource().getMsgId()) + " comida=" + sp.getFoodData().getFoodLevel())));
        at(5, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); shot("nave_pousada"); });
        at(10, () -> { server(sp -> sp.stopRiding()); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); });
        // ---- 2. nave de Tropa contra os poderes do anel ----
        String[] poderes = {"laser", "martelo", "g_canhao", "g_meteoros"};
        for (String pd : poderes) {
            at(10, () -> server(sp -> {
                var l = sp.serverLevel();
                for (var n : l.getEntitiesOfClass(com.lanterna.naves.NaveEntity.class, sp.getBoundingBox().inflate(60), x -> !x.getUUID().equals(minha[0]))) n.discard();
                var n = com.lanterna.naves.NaveEntity.create(l, com.lanterna.naves.NaveTipo.NAVE_PATRULHA, "yellow");
                sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                sp.getAbilities().flying = true; sp.onUpdateAbilities();
                sp.teleportTo(l, 60.5, 110, 20.5, 0, 0);
                n.moveTo(60.5, 108, 38.5, 0, 0);
                n.setIa("patrulha");
                l.addFreshEntity(n);
                alvoId[0] = n.getId();
                hp0[0] = n.hp();
                sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, n.position().add(0, 1.5, 0));
                com.lanterna.construct.Constructs.zerarRecargas(sp.getUUID());
            }));
            at(10, () -> { if (pd.equals("laser")) construct("laser", true); else server(sp -> { var n = sp.serverLevel().getEntity(alvoId[0]); if (n != null) sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, n.position().add(0, 1.5, 0)); com.lanterna.construct.Constructs.cast(sp, pd); }); });
            for (int k = 0; k < 70; k++) at(1, () -> { var n = mc.level.getEntity(alvoId[0]); if (n != null) mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, n.getPosition(mc.getFrameTime()).add(0, 1.5, 0)); });
            at(1, () -> { if (pd.equals("laser")) construct("laser", false); });
            at(5, () -> server(sp -> {
                var e = sp.serverLevel().getEntity(alvoId[0]);
                glog("nave de Tropa x " + pd + ": vida " + hp0[0] + " -> " + (e instanceof com.lanterna.naves.NaveEntity n ? n.hp() : "destruída"));
            }));
        }
        // ---- 3. morrer com a chave, renascer dentro da nave e sair ----
        at(10, () -> server(sp -> {
            var l = sp.serverLevel();
            if (!(l.getEntity(minha[0]) instanceof com.lanterna.naves.NaveEntity n)) { glog("minha nave sumiu"); return; }
            com.lanterna.naves.NaveInterior.entrar(sp, n);
        }));
        at(60, () -> server(sp -> {
            sp.setRespawnPosition(sp.level().dimension(), sp.blockPosition(), sp.getYRot(), true, false);
            glog("dentro da nave: " + sp.level().dimension().location() + " chaves=" + sp.getInventory().countItem(com.lanterna.tropa.TropaItems.CHAVE_NAVE.get()));
            sp.kill();
        }));
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(80, () -> server(sp -> {
            glog("renasceu em: " + sp.level().dimension().location() + " chaves=" + sp.getInventory().countItem(com.lanterna.tropa.TropaItems.CHAVE_NAVE.get()));
            com.lanterna.naves.NaveInterior.sair(sp, minha[0]);
        }));
        at(60, () -> server(sp -> {
            var n = sp.serverLevel().getEntity(minha[0]);
            glog("saiu em: " + sp.level().dimension().location() + " perto da nave=" + (n != null ? Math.round(n.distanceTo(sp)) + " blocos" : "NAO"));
        }));
        // ---- 4. a chave chama a nave para outro planeta ----
        at(10, () -> cmd("execute in lanterna:korugar run tp @s 30 150 30"));
        waitFor(() -> mc.level.dimension().location().getPath().equals("korugar") && mc.screen == null, 900);
        at(80, () -> server(sp -> {
            int h = sp.serverLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 30, 30);
            for (var old : sp.serverLevel().getEntitiesOfClass(com.lanterna.naves.NaveEntity.class, new net.minecraft.world.phys.AABB(30, 0, 30, 31, 300, 31).inflate(150))) old.discard();
            sp.teleportTo(sp.serverLevel(), 30.5, h, 30.5, 0, -10);
            sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            net.minecraft.world.item.ItemStack chave = net.minecraft.world.item.ItemStack.EMPTY;
            for (net.minecraft.world.item.ItemStack st : sp.getInventory().items) if (st.getItem() instanceof com.lanterna.tropa.TropaItems.ChaveNave) chave = st;
            glog("chamar: " + com.lanterna.naves.ChamadoNave.chamar(sp, chave));
        }));
        at(5, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); mc.options.hideGui = true; mc.player.setYRot(70); mc.player.setXRot(-25); });
        at(15, () -> shot("chamado_1"));
        at(20, () -> shot("chamado_2"));
        at(20, () -> { shot("chamado_3"); });
        at(20, () -> { shot("chamado_4"); mc.player.setXRot(-10); });
        at(30, () -> { shot("chamado_5"); mc.player.setXRot(5); });
        at(80, () -> shot("chamado_6"));
        at(40, () -> { mc.options.hideGui = false; });
        at(10, () -> server(sp -> {
            var n = sp.serverLevel().getEntity(minha[0]);
            glog("nave chamada: " + (n != null ? "em " + sp.level().dimension().location() + " a " + Math.round(n.distanceTo(sp)) + " blocos, pousada=" + ((com.lanterna.naves.NaveEntity) n).pousada() + " chegando=" + ((com.lanterna.naves.NaveEntity) n).chegando() + " y=" + Math.round(n.getY()) + " chao=" + sp.serverLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, n.getBlockX(), n.getBlockZ()) : "NAO chegou"));
        }));
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }

    private static void sceneFonte() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.renderDistance().set(10);
            cmd("gamerule doDaylightCycle false"); cmd("weather clear"); cmd("gamemode creative"); cmd("lantern source reset"); });
        at(10, () -> cmd("execute in lanterna:oa run tp @s -388 120 10"));
        waitFor(() -> mc.level.dimension().location().getPath().equals("oa") && mc.screen == null, 900);
        at(100, () -> cmd("time set 6000"));
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 60000);
        at(20, () -> server(sp -> {
            var r = com.lanterna.capability.ModCapabilities.get(sp).orElse(null);
            glog("anel=" + (r != null && r.hasRing() ? r.corps() : "nenhum") + " tropa=" + com.lanterna.fonte.FonteChamado.tropaDoAnel(sp));
            int h = com.lanterna.cidade.CidadeNativa.altura(sp.serverLevel());
            sp.teleportTo(sp.serverLevel(), -387.5, h, 25.5, 0f, 0f);
        }));
        at(20, () -> { cmd("gamemode survival"); cmd("effect give @s resistance 600 4 true"); cmd("lantern source trial"); });
        at(20, () -> server(sp -> glog("selo antes=" + com.lanterna.fonte.FonteDados.temSelo(sp, "verde") + " usar=" + com.lanterna.fonte.FonteChamado.usarBateria(sp, new net.minecraft.core.BlockPos(-388, 60, 38)))));
        at(60, () -> shot("fonte_prova"));
        for (int i = 0; i < 4; i++) {
            at(80, () -> { cmd("kill @e[type=lanterna:eco_cinzento,distance=..60]"); cmd("kill @e[type=lanterna:lanterna_npc,distance=..60]"); });
            at(60, () -> server(sp -> glog("prova ativa=" + com.lanterna.fonte.ProvaFonte.ativa(sp) + " chamado=" + com.lanterna.fonte.FonteDados.chamado(sp, "verde:prova"))));
        }
        at(20, () -> server(sp -> { var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            glog("missao 3 ativa=" + d.isActive("fonte_verde_3")); com.lanterna.fonte.FonteChamado.usarBateria(sp, new net.minecraft.core.BlockPos(-388, 60, 38)); }));
        at(320, () -> server(sp -> glog("selo depois=" + com.lanterna.fonte.FonteDados.temSelo(sp, "verde") + " essencia=" + com.lanterna.fonte.FonteDados.essencia(sp))));
        // atravessa o campo
        at(20, () -> server(sp -> { int h = com.lanterna.cidade.CidadeNativa.altura(sp.serverLevel()); sp.teleportTo(sp.serverLevel(), -387.5, h, 38.5, 0f, 0f); }));
        at(120, () -> server(sp -> glog("dim=" + sp.level().dimension().location())));
        at(20, () -> cmd("lantern source bath 10"));
        at(60, () -> server(sp -> { var r = com.lanterna.capability.ModCapabilities.get(sp).orElse(null);
            glog("sobrecarga=" + com.lanterna.fonte.FonteDados.sobrecarga(sp) + " carga=" + (r == null ? -1 : r.charge()) + "/" + (r == null ? -1 : r.maxCharge())); }));
        at(20, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); });
        at(60, () -> shot("fonte_aura"));
        at(20, () -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        at(30, () -> shot("fonte_hud"));
        at(10, () -> cmd("lantern source pressure 119"));
        at(20, () -> server(sp -> com.lanterna.fonte.FonteDados.pressao(sp, com.lanterna.fonte.Fonte.PRESSAO_MAX - 30)));
        at(80, () -> server(sp -> glog("depois da pressao: dim=" + sp.level().dimension().location() + " bloqueado=" + com.lanterna.fonte.FonteDados.bloqueado(sp)
                + " sobrecarga=" + com.lanterna.fonte.FonteDados.sobrecarga(sp))));
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }

    private static void sceneBateria() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = true;
            mc.options.renderDistance().set(10); cmd("gamerule doDaylightCycle false"); cmd("weather clear"); });
        String only = System.getProperty("lanterna.planetas", "oa");
        for (String pl : only.split(",")) {
            at(10, () -> server(sp -> { var w = com.lanterna.lore.LoreWorldData.get(sp.server); if (System.getProperty("lanterna.refazer") != null) w.resetSite(pl + ":megacidade"); }));
            at(10, () -> { cmd("gamemode spectator"); cmd("execute in lanterna:" + pl + " run tp @s -388 200 -20"); });
            waitFor(() -> mc.level.dimension().location().getPath().equals(pl) && mc.screen == null, 900);
            at(10, () -> cmd("time set 6000"));
            for (int rep = 0; rep < 3; rep++) {
                at(100, () -> cmd("execute in lanterna:" + pl + " run tp @s -388 200 -20"));
                waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 60000);
            }
            // a praça e a Bateria vistas do norte
            at(20, () -> server(sp -> { int h = com.lanterna.cidade.CidadeNativa.altura(sp.serverLevel());
                sp.teleportTo(sp.serverLevel(), -387.5, h + 8, 38 - 30.0, 0f, 8f); }));
            at(200, () -> shot("bat_" + pl + "_frente"));
            at(20, () -> server(sp -> { int h = com.lanterna.cidade.CidadeNativa.altura(sp.serverLevel());
                sp.teleportTo(sp.serverLevel(), -387.5 + 24, h + 20, 38 - 24.0, 45f, 22f); }));
            at(120, () -> shot("bat_" + pl + "_lado"));
            // atravessa o campo (sobrevivência, com a tag da Bateria)
            at(20, () -> server(sp -> {
                int h = com.lanterna.cidade.CidadeNativa.altura(sp.serverLevel());
                var t = com.lanterna.baterias.Tropa.doPlaneta(com.lanterna.lore.PlanetLore.byPlanet(pl));
                sp.addTag("bateria_" + t.nome);
                sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                var l = sp.serverLevel(); int portais = 0;
                for (var q : net.minecraft.core.BlockPos.betweenClosed(-394, h - 2, 32, -382, h + 8, 44)) if (l.getBlockState(q).is(com.lanterna.baterias.ModBaterias.PORTAL.get())) portais++;
                glog(pl + ": blocos de portal na camara=" + portais + " nucleo=" + l.getBlockState(new net.minecraft.core.BlockPos(-388, h - 1, 38)).getBlock());
                sp.teleportTo(l, -387.5, h, 38.5, 180f, 0f);
            }));
            at(120, () -> server(sp -> glog(pl + ": depois do campo -> " + sp.level().dimension().location() + " em " + sp.blockPosition())));
            at(60, () -> shot("bat_" + pl + "_fonte"));
            at(10, () -> server(sp -> sp.teleportTo(sp.serverLevel(), 0.5, 101, 0.5, 0f, 0f)));
            at(140, () -> server(sp -> glog(pl + ": volta -> " + sp.level().dimension().location() + " em " + sp.blockPosition())));
            at(40, () -> shot("bat_" + pl + "_volta"));
        }
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }

    private static void scenePovos() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = true;
            mc.options.renderDistance().set(16); cmd("gamemode spectator"); cmd("gamerule doDaylightCycle false"); cmd("weather clear"); });
        String only = System.getProperty("lanterna.planetas", "oa,korugar,ysmault,odym,okaara,nok,zamaron,ryut");
        for (String pl : only.split(",")) {
            at(10, () -> server(sp -> { var w = com.lanterna.lore.LoreWorldData.get(sp.server); if (System.getProperty("lanterna.refazer") != null) w.resetSite(pl + ":megacidade"); }));
            at(10, () -> cmd("execute in lanterna:" + pl + " run tp @s -480 200 -300"));
            waitFor(() -> mc.level.dimension().location().getPath().equals(pl) && mc.screen == null, 900);
            at(10, () -> cmd("time set 6000"));
            for (int rep = 0; rep < 3; rep++) {
                at(100, () -> cmd("execute in lanterna:" + pl + " run tp @s -480 200 -300"));
                waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 60000);
            }
            at(200, () -> server(sp -> { int nat = 0;
                for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, new net.minecraft.world.phys.AABB(-700, -64, -220, -260, 320, 220))) if (e.role().isEmpty()) nat++;
                glog(pl + ": chao=" + com.lanterna.cidade.CidadeNativa.altura(sp.serverLevel()) + " nativos=" + nat);
                var l = sp.serverLevel(); int h = com.lanterna.cidade.CidadeNativa.altura(l);
                for (int[] q : new int[][]{{0, 0}, {20, 0}, {44, 0}, {60, 0}, {100, 0}, {160, 0}, {190, 0}, {0, 100}, {-100, 0}, {0, -150}}) {
                    int x = -480 + q[0], z = q[1]; l.getChunk(x >> 4, z >> 4);
                    StringBuilder sb = new StringBuilder();
                    for (int dy = -1; dy <= 8; dy += 3) sb.append(dy).append('=').append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(l.getBlockState(new net.minecraft.core.BlockPos(x, h + dy, z)).getBlock()).getPath()).append(' ');
                    glog("  " + q[0] + "," + q[1] + " topo=" + l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) + " " + sb);
                } }));
            Object[][] fotos = {{"alto", -480.5, 130.0, -175.0, 0f, 32f}, {"rua", -320.0, 3.0, 0.5, 90f, -14f}, {"bairro", -480 + 172 * 0.866, 9.0, 172 * 0.5, 150f, 2f},
                    {"lado", -480 - 150.0, 95.0, 150.0, -135f, 20f}};
            for (Object[] f : fotos) {
                at(10, () -> server(sp -> {
                    int h = com.lanterna.cidade.CidadeNativa.altura(sp.serverLevel());
                    sp.teleportTo(sp.serverLevel(), ((Number) f[1]).doubleValue(), h + (double) f[2], ((Number) f[3]).doubleValue(), (float) f[4], (float) f[5]);
                }));
                at(f[0].equals("alto") || f[0].equals("lado") ? 500 : 200, () -> shot("povo_" + pl + "_" + f[0]));
            }
        }
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }

    private static void sceneNativa() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.hideGui = true;
            cmd("gamemode spectator"); cmd("time set 6000"); cmd("gamerule doDaylightCycle false"); cmd("weather clear"); });
        // palácio: fontes refeitas e a Capitã no lugar
        at(10, () -> cmd("execute in lanterna:oa run tp @s 0 190 -440"));
        waitFor(() -> mc.level.dimension().location().getPath().equals("oa") && mc.screen == null, 900);
        at(100, () -> {});
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 3000);
        at(700, () -> server(sp -> { for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, sp.getBoundingBox().inflate(150)))
                if (e.funcao().equals("capitao_comando")) glog("Qiri em " + e.blockPosition() + " (posto 34,170,-448)"); }));
        // cidade: bordas fechadas
        at(10, () -> cmd("execute in lanterna:oa run tp @s 0 120 -150"));
        at(100, () -> {});
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 3000);
        // cidade dos nativos (refaz)
        at(5, () -> server(sp -> { var w = com.lanterna.lore.LoreWorldData.get(sp.server); w.resetSite("oa:nativa"); w.resetSite("oa:cidade2_agua"); }));
        at(10, () -> cmd("execute in lanterna:oa run tp @s 0 120 -150"));
        at(100, () -> {});
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 3000);
        at(10, () -> cmd("execute in lanterna:oa run tp @s -210 160 -60"));
        at(100, () -> {});
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 12000);
        at(100, () -> server(sp -> {
            var l = sp.serverLevel(); java.util.Map<String, Integer> g = new java.util.TreeMap<>();
            var m = new net.minecraft.core.BlockPos.MutableBlockPos();
            for (int[] z : new int[][]{{0, -470, 90, 150, 200}, {0, -150, 75, 30, 110}}) for (int x = z[0] - z[2]; x <= z[0] + z[2]; x++) for (int zz = z[1] - z[2]; zz <= z[1] + z[2]; zz++) for (int y = z[3]; y <= z[4]; y++) {
                m.set(x, y, zz); var f = l.getFluidState(m); if (!f.isEmpty() && !f.isSource()) g.merge(z[1] == -470 ? "palacio" : "cidade", 1, Integer::sum); }
            glog("agua corrente depois do conserto: " + g);
            int h = com.lanterna.cidade.CidadeNativa.altura(l); int nat = 0;
            for (var e : l.getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, new net.minecraft.world.phys.AABB(-270, -64, -60, -150, 320, 60))) if (e.role().isEmpty()) nat++;
            glog("cidade nativa: chao=" + h + " nativos=" + nat);
        }));
        at(700, () -> server(sp -> { int nat = 0;
            for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, new net.minecraft.world.phys.AABB(-270, -64, -60, -150, 320, 60))) if (e.role().isEmpty()) nat++;
            glog("nativos depois do vigia=" + nat); }));
        Object[][] fotos = {{"nat_alto", -210.5, 90.0, -75.0, 0f, 30f}, {"nat_lado", -150.0, 70.0, 60.5, 135f, 22f}, {"nat_rua", -210.5, 0.0, 45.0, 180f, -12f},
                {"nat_torre", -195.0, 0.0, 8.0, 120f, -40f}, {"nat_casulo", -210.5, 0.0, 0.0, 0f, 0f}, {"nat_casa", -210.5, 0.0, 0.0, 0f, 0f}};
        for (Object[] f : fotos) {
            at(10, () -> server(sp -> {
                int h = com.lanterna.cidade.CidadeNativa.altura(sp.serverLevel());
                double y = (double) f[2];
                double x = (double) f[1], z = (double) f[3];
                if (f[0].equals("nat_rua") || f[0].equals("nat_torre")) y += h + 3;
                if (f[0].equals("nat_casulo")) { double a = Math.toRadians(22.5); x = -210 + Math.cos(a) * 34 - 2; z = Math.sin(a) * 34 + 0.5; y = h + 44 - 1; }
                if (f[0].equals("nat_casa")) { double a = Math.toRadians(11.25 + 22.5 * 3); x = -210 + Math.cos(a) * 48 + 0.5; z = Math.sin(a) * 48 + 0.5; y = h + 1; }
                sp.teleportTo(sp.serverLevel(), x, y, z, (float) f[4], (float) f[5]);
            }));
            at(60, () -> shot((String) f[0]));
        }
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }

    private static void sceneV24() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            cmd("gamemode survival"); cmd("time set 6000"); cmd("weather clear"); cmd("lantern reset"); cmd("execute in minecraft:overworld run tp @s 320.5 -60 330.5 0 0"); });
        at(30, () -> cmd("fill 310 -60 320 331 -50 345 minecraft:air"));
        String[] tropas = {"white", "green", "yellow", "black"};
        for (String t : tropas) {
            at(10, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring " + t)));
            at(10, () -> server(sp -> { com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp); }); }));
            for (String v : new String[]{"padrao", "a", "b"}) {
                at(5, () -> { var sc = new com.lanterna.client.visual.PerfilScreen(com.lanterna.client.visual.PerfilScreen.Aba.VISUAL); mc.setScreen(sc); sc.escolher(v, 0); mc.setScreen(null);
                    camera(CameraType.THIRD_PERSON_FRONT); mc.options.hideGui = true; look(0, 10); });
                at(40, () -> shot("v24_" + t + "_" + v));
            }
        }
        // ---- primeira pessoa: braço com o uniforme e a transformação ----
        at(5, () -> { camera(CameraType.FIRST_PERSON); mc.options.hideGui = false; var sc = new com.lanterna.client.visual.PerfilScreen(com.lanterna.client.visual.PerfilScreen.Aba.VISUAL); mc.setScreen(sc); sc.escolher("padrao", 0); mc.setScreen(null); });
        at(5, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring green")));
        at(10, () -> { mc.player.getInventory().selected = 8; look(0, 10); });
        at(30, () -> shot("v24_braco"));
        at(5, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.network.TogglePowerPacket()));
        at(40, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.network.TogglePowerPacket()));
        at(9, () -> shot("v24_ligando"));
        at(30, () -> shot("v24_ligado"));
        // ---- laser em terceira pessoa ----
        at(5, () -> { camera(CameraType.THIRD_PERSON_BACK); look(30, 0); });
        at(5, () -> server(sp -> com.lanterna.construct.Constructs.cast(sp, "laser")));
        at(15, () -> shot("v24_laser_f5"));
        at(5, () -> { camera(CameraType.THIRD_PERSON_FRONT); });
        at(5, () -> shot("v24_laser_frente"));
        at(5, () -> { server(sp -> com.lanterna.construct.Constructs.release(sp, null)); camera(CameraType.FIRST_PERSON); });
        // ---- base de Oa: sem Mestres Toran repetidos ----
        at(5, () -> cmd("execute in lanterna:oa run tp @s 0 120 20"));
        waitFor(() -> mc.level.dimension().location().getPath().equals("oa") && mc.screen == null, 900);
        Runnable conta = () -> server(sp -> { int toran = 0, guard = 0;
            for (var e : sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, new net.minecraft.world.phys.AABB(-60, -64, -60, 60, 320, 60))) {
                if (e.role().equals("instrutor")) toran++; if (e.role().equals("guardiao")) guard++; }
            glog("base de Oa: instrutores=" + toran + " guardioes=" + guard); });
        at(60, conta);
        at(700, conta);
        at(700, conta);
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }

    private static void opc(String c) {
        server(sp -> {
            int r = sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), c);
            glog("/" + c + " -> " + r);
        });
    }

    private static void sceneComandos() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { cmd("gamemode creative"); cmd("lantern reset"); cmd("clear @s"); cmd("time set 6000");
            cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5 0 5"); });
        at(40, () -> opc("lantern help"));
        at(10, () -> opc("lantern ring white"));
        at(20, () -> server(sp -> glog("anel=" + com.lanterna.power.EquipmentHelper.ring(sp).getHoverName().getString())));
        at(10, () -> opc("lantern ring black"));
        at(20, () -> server(sp -> glog("anel=" + com.lanterna.power.EquipmentHelper.ring(sp).getHoverName().getString()
                + " morte=" + com.lanterna.mission.LoreCapability.get(sp).orElse(null).morte())));
        at(10, () -> opc("lantern ring green"));
        at(10, () -> opc("lantern level 37"));
        at(10, () -> server(sp -> glog("nivel=" + com.lanterna.tropa.Nivel.nivel(com.lanterna.mission.LoreCapability.get(sp).orElse(null).xp()))));
        at(10, () -> opc("lantern level 5"));
        at(10, () -> server(sp -> glog("nivel=" + com.lanterna.tropa.Nivel.nivel(com.lanterna.mission.LoreCapability.get(sp).orElse(null).xp()))));
        at(10, () -> opc("lantern affinity_level 4"));
        at(10, () -> server(sp -> glog("afin=" + com.lanterna.construct.Affinity.points(com.lanterna.power.EquipmentHelper.ring(sp)))));
        at(10, () -> opc("lantern technique all"));
        at(10, () -> opc("lantern power portal"));
        at(10, () -> opc("lantern power honor"));
        at(10, () -> server(sp -> { var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            glog("portal=" + d.portal() + " honra=" + d.honra() + " slots=" + com.lanterna.cidade.Tecnicas.slots(d)); }));
        at(10, () -> opc("lantern death corrupt"));
        at(10, () -> server(sp -> { var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null); glog("morte=" + d.morte() + " ativas=" + d.active().keySet()); }));
        at(10, () -> opc("lantern death clear"));
        at(10, () -> opc("lantern mission_start ryut_1"));
        at(10, () -> opc("lantern mission_complete ryut_1"));
        at(10, () -> server(sp -> { var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null); glog("ryut_1 feita=" + d.completed().contains("ryut_1") + " ativas=" + d.active().keySet()); }));
        at(10, () -> opc("lantern mission_complete portal_3"));
        at(10, () -> opc("lantern mission_clear"));
        at(10, () -> opc("lantern visit all"));
        at(10, () -> opc("lantern hostile_corps yellow"));
        at(10, () -> opc("lantern hostile_corps clear"));
        at(10, () -> opc("lantern summon pirate 2"));
        at(10, () -> opc("lantern summon oficial_yellow"));
        at(10, () -> opc("lantern summon lanterna_red"));
        at(10, () -> opc("lantern summon eco"));
        at(10, () -> opc("lantern summon merchant"));
        at(10, () -> opc("lantern summon alvo_treino"));
        at(10, () -> server(sp -> { for (String b : com.lanterna.lore.LoreEntities.bosses().keySet()) {
            int r = sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern summon boss_" + b);
            glog("boss_" + b + " -> " + r); } }));
        at(10, () -> opc("lantern ship nave_lanceira yellow"));
        at(10, () -> opc("lantern kit all"));
        at(10, () -> opc("lantern power all"));
        at(10, () -> opc("lantern full"));
        at(10, () -> opc("lantern death master"));
        at(10, () -> opc("lantern summon nada"));
        at(40, () -> shot("comandos"));
        at(10, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); mc.stop(); });
    }

    private static void scenePortal() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            cmd("gamemode survival"); cmd("effect clear @s"); cmd("time set 6000"); cmd("weather clear"); cmd("lantern reset"); cmd("clear @s");
            cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5 0 5"); });
        at(40, () -> server(sp -> sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern choose lanterna:green")));
        waitFor(() -> com.lanterna.client.ClientRingData.hasRing, 400);
        for (int k = 0; k < 6; k++) at(20, () -> { com.lanterna.client.flight.Autopilot.clear(); cmd("execute in minecraft:overworld run tp @s 900.5 -60 900.5 0 5"); });
        at(20, () -> server(sp -> {
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> { if (r.flightEnabled()) com.lanterna.power.RingPowers.toggleFlight(sp); });
            var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            for (String id : new java.util.ArrayList<>(d.active().keySet())) d.abandon(id);
            d.setPortal(false); d.completed().removeIf(x -> x.startsWith("portal_"));
            glog("antes: pode abrir? " + d.portal());
            com.lanterna.tropa.Nivel.addXp(sp, com.lanterna.tropa.Nivel.total(33), null);
            com.lanterna.construct.Affinity.add(sp, 7000);
        }));
        at(120, () -> server(sp -> { var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null); glog("linha liberada: portal_1 ativa=" + d.isActive("portal_1"));
            com.lanterna.mission.MissionManager.onTalk(sp, "guardiao", "oa"); }));
        at(20, () -> server(sp -> { var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            glog("portal_2 ativa=" + d.isActive("portal_2") + " objetivos=" + com.lanterna.mission.Missions.get("portal_2").objectives().size());
            for (int i = 0; i < 3; i++) d.setProgress("portal_2", i, 1);
            for (String pl : new String[]{"odym", "korugar", "zamaron", "oa", "nok"}) d.visitar(pl);
            com.lanterna.mission.MissionManager.evaluate(sp, d); }));
        at(20, () -> server(sp -> { var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null);
            glog("portal_3 ativa=" + d.isActive("portal_3")); com.lanterna.mission.MissionManager.onTalk(sp, "guardiao", "oa"); }));
        at(20, () -> server(sp -> { var d = com.lanterna.mission.LoreCapability.get(sp).orElse(null); glog("aprendeu=" + d.portal());
            var r = com.lanterna.capability.ModCapabilities.get(sp).orElse(null); if (!r.powerActive()) com.lanterna.power.RingPowers.togglePower(sp);
            com.lanterna.power.RingPowers.setCharge(sp, r, r.maxCharge()); }));
        at(20, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.portal.PortalPackets.Pedido("")));
        at(20, () -> { glog("tela=" + (mc.screen == null ? null : mc.screen.getClass().getSimpleName())); shot("p1_tela"); });
        at(5, () -> { if (mc.screen instanceof com.lanterna.client.portal.PortalScreen ps) ps.escolher("oa"); });
        at(5, () -> shot("p2_escolhido"));
        at(5, () -> { mc.setScreen(null); com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.portal.PortalPackets.Pedido("oa")); });
        int[] quando = {5, 11, 9, 8, 6, 3};
        String[] nomes = {"p3_sobe", "p4_porta_nasce", "p5_porta_aberta", "p6_voando", "p7_dentro", "p8_clarao"};
        for (int i = 0; i < quando.length; i++) { int k = i; at(quando[i], () -> shot(nomes[k])); }
        waitFor(() -> !(mc.screen instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen) && mc.level.dimension().location().getPath().equals("oa"), 400);
        at(3, () -> shot("p9_chega"));
        at(5, () -> shot("p10_saindo"));
        at(7, () -> shot("p11_fora"));
        at(30, () -> { shot("p12_fim"); server(sp -> glog("chegou em " + sp.level().dimension().location() + " " + sp.blockPosition().toShortString()
                + " camera=" + mc.options.getCameraType() + " carga=" + com.lanterna.capability.ModCapabilities.get(sp).map(r -> r.charge()).orElse(-1))); });
        // a mesma viagem vista de lado (outro destino), com a câmera parada
        at(20, () -> server(sp -> { sp.teleportTo(sp.server.overworld(), 900.5, -60, 900.5, 0, 5);
            com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> d.setPortalCd(0)); }));
        at(40, () -> { CAM_DX = 7; CAM_DZ = 10; camLateral(true); });
        at(10, () -> com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.portal.PortalPackets.Pedido("nok")));
        at(1, () -> { var e = mc.level.getEntity(CAM.get()); if (e != null) mc.setCameraEntity(e); });
        at(8, () -> shot("pl1_sobe"));
        at(14, () -> shot("pl2_porta"));
        at(14, () -> shot("pl3_voando"));
        at(5, () -> camLateral(false));
        at(60, () -> { for (String l : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", l); LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** 0.52.5: guardas de Nok x pirata ferido, faróis do Morrow dentro da arena, bichos e ritual de Zamaron. */
    private static void sceneV0525() {
        Minecraft mc = Minecraft.getInstance();
        Object[] ref = {null};
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("weather clear"); cmd("gamemode creative"); cmd("lantern ring indigo"); });
        // ---- 1) Nok: prova Índigo com guardas em volta ----
        at(20, () -> cmd("execute in lanterna:nok run tp @s 0 150 100"));
        waitFor(() -> mc.level.dimension().location().getPath().equals("nok") && mc.screen == null, 900);
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 60000);
        at(60, () -> server(sp -> {
            var l = sp.serverLevel();
            var b = com.lanterna.fonte.FonteChamado.praca();
            l.getChunkAt(b.offset(0, 0, -20));
            int h = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.getX(), b.getZ() - 20);
            sp.teleportTo(l, b.getX() + 0.5, h, b.getZ() - 20.5, 0f, 0f);
            sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 20 * 600, 4, false, false));
            com.lanterna.fonte.ProvaFonte.comecar(sp, com.lanterna.baterias.Tropa.INDIGO, b);
            var f = l.getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, new net.minecraft.world.phys.AABB(b).inflate(60, 400, 60), com.lanterna.fonte.ProvaFonte::protegido).stream().findFirst().orElse(null);
            glog("nok: jogador em " + sp.blockPosition().toShortString() + " praca=" + b.toShortString());
            if (f != null) sp.teleportTo(l, f.getX(), f.getY(), f.getZ() - 8, 0f, 0f);
            ref[0] = f;
            glog("nok: pirata ferido=" + (f != null) + " vida=" + (f == null ? -1 : f.getHealth()));
            if (f == null) return;
            for (int i = 0; i < 4; i++) {
                var g = com.lanterna.especies.LanternaEntity.lanterna(l, com.lanterna.corps.BuiltinCorps.INDIGO, false);
                g.moveTo(f.getX() + 3 - i * 2, f.getY(), f.getZ() + 3, 0, 0);
                g.finalizeSpawn(l, l.getCurrentDifficultyAt(g.blockPosition()), net.minecraft.world.entity.MobSpawnType.EVENT, null, null);
                l.addFreshEntity(g);
                if (i == 0) g.setTarget(f); // um guarda "já mirando" o pirata: tem que largar
            }
            glog("nok: guarda hostil ao pirata? " + l.getEntitiesOfClass(com.lanterna.especies.LanternaEntity.class, f.getBoundingBox().inflate(10), x -> !x.isPirata()).stream().anyMatch(x -> x.hostilA(f)));
        }));
        for (int i = 0; i < 6; i++) at(50, () -> { cmd("kill @e[type=lanterna:eco_cinzento,distance=..80]"); server(sp -> {
            var f = (net.minecraft.world.entity.LivingEntity) ref[0];
            if (f == null) return;
            long mirando = sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, f.getBoundingBox().inflate(48), m -> m.getTarget() == f).size();
            glog("nok: pirata vivo=" + f.isAlive() + " vida=" + f.getHealth() + " mirando nele=" + mirando + " prova=" + com.lanterna.fonte.ProvaFonte.ativa(sp));
        }); });
        at(10, () -> shot("v0525_nok"));
        at(10, () -> server(sp -> { var f = (net.minecraft.world.entity.LivingEntity) ref[0]; if (f != null && f.isAlive()) f.heal(100); }));
        at(20, () -> server(sp -> glog("nok: prova ativa=" + com.lanterna.fonte.ProvaFonte.ativa(sp) + " chamado=" + com.lanterna.fonte.FonteDados.chamado(sp, "indigo:prova"))));
        // ---- 2) Odym: faróis do Morrow ----
        at(20, () -> { cmd("gamemode creative"); cmd("execute in lanterna:odym run tp @s 250 150 0"); });
        waitFor(() -> mc.level.dimension().location().getPath().equals("odym") && mc.screen == null, 900);
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 60000);
        at(80, () -> server(sp -> {
            var l = sp.serverLevel();
            int y = com.lanterna.cidade.CidadeUnica.planta(l, com.lanterna.lore.PlanetLore.ODYM).y;
            var c = com.lanterna.cidade.Layout.ARENA_NOVA.atY(y);
            var altar = c.offset(0, 0, 15);
            glog("odym: altar=" + l.getBlockState(altar).getBlock() + " agua no lago=" + l.getFluidState(c.below(3)).isSource());
            // um farol "velho" (0.52.4) fora da arena, e um na água: têm que sumir
            var velho = altar.offset(0, 1, 15);
            l.setBlockAndUpdate(velho, net.minecraft.world.level.block.Blocks.PRISMARINE_BRICKS.defaultBlockState());
            l.setBlockAndUpdate(velho.above(), net.minecraft.world.level.block.Blocks.PRISMARINE_BRICKS.defaultBlockState());
            l.setBlockAndUpdate(velho.above(2), com.lanterna.lore.LoreBlocks.FAROL_PEROLA.get().defaultBlockState());
            l.setBlockAndUpdate(c.offset(5, -5, 0), com.lanterna.lore.LoreBlocks.FAROL_PEROLA.get().defaultBlockState());
            var b = com.lanterna.lore.entity.boss.Bosses.summon(l, com.lanterna.lore.LoreEntities.MORROW.get(), net.minecraft.world.phys.Vec3.atCenterOf(altar).add(0, 0, -9), altar);
            ref[0] = b;
            sp.teleportTo(l, c.getX() + 0.5, y + 30, c.getZ() + 0.5, 0f, 90f);
        }));
        at(40, () -> server(sp -> { if (ref[0] instanceof net.minecraft.world.entity.LivingEntity b) b.setHealth(b.getMaxHealth() * 0.45f); }));
        at(60, () -> server(sp -> {
            var l = sp.serverLevel();
            int y = com.lanterna.cidade.CidadeUnica.planta(l, com.lanterna.lore.PlanetLore.ODYM).y;
            var c = com.lanterna.cidade.Layout.ARENA_NOVA.atY(y);
            StringBuilder sb = new StringBuilder();
            int n = 0, fora = 0, agua = 0;
            for (var q : net.minecraft.core.BlockPos.betweenClosed(c.offset(-40, -12, -40), c.offset(40, 14, 40))) {
                if (!l.getBlockState(q).is(com.lanterna.lore.LoreBlocks.FAROL_PEROLA.get())) continue;
                double d = Math.sqrt(Math.pow(q.getX() - c.getX(), 2) + Math.pow(q.getZ() - c.getZ(), 2));
                n++; if (d > 25.5) fora++; if (!l.getFluidState(q.above()).isEmpty()) agua++;
                sb.append(" (").append(q.getX() - c.getX()).append(",").append(q.getY() - y).append(",").append(q.getZ() - c.getZ()).append(")");
            }
            glog("odym: farois=" + n + " fora do muro=" + fora + " na agua=" + agua + " posicoes(rel. centro)=" + sb);
            if (ref[0] instanceof net.minecraft.world.entity.LivingEntity b) glog("odym: morrow dist do centro=" + Math.round(Math.sqrt(b.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(c)))));
        }));
        at(10, () -> { mc.options.hideGui = true; mc.player.setXRot(90); });
        at(30, () -> shot("v0525_odym"));
        at(10, () -> { mc.options.hideGui = false; server(sp -> { if (ref[0] instanceof net.minecraft.world.entity.Entity b) b.discard(); }); });
        // ---- 3) Zamaron: bichos para domar e o ritual ----
        at(20, () -> cmd("execute in lanterna:zamaron run tp @s 0 150 130"));
        waitFor(() -> mc.level.dimension().location().getPath().equals("zamaron") && mc.screen == null, 900);
        waitFor(() -> !com.lanterna.cidade.Obra.ocupada(), 60000);
        at(80, () -> server(sp -> {
            var l = sp.serverLevel();
            var c = com.lanterna.lore.PlanetLore.HUB;
            int h = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ() - 8);
            sp.teleportTo(l, c.getX() + 0.5, h, c.getZ() - 7.5, 0f, 0f);
            sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            int n = com.lanterna.lore.world.PlanetSites.vigiarBase(l, com.lanterna.lore.PlanetLore.ZAMARON);
            var area = new net.minecraft.world.phys.AABB(c).inflate(48, 200, 48);
            glog("zamaron: vigia=" + n + " lobos=" + l.getEntities(net.minecraft.world.entity.EntityType.WOLF, area, x -> true).size()
                    + " gatos=" + l.getEntities(net.minecraft.world.entity.EntityType.CAT, area, x -> true).size()
                    + " papagaios=" + l.getEntities(net.minecraft.world.entity.EntityType.PARROT, area, x -> true).size());
            glog("zamaron: segunda vigia (nao repete)=" + com.lanterna.lore.world.PlanetSites.vigiarBase(l, com.lanterna.lore.PlanetLore.ZAMARON));
            glog("zamaron: ritual sozinho=" + com.lanterna.lore.ritual.ForgeRituals.amadoPerto(sp));
            var lobo = l.getEntities(net.minecraft.world.entity.EntityType.WOLF, area, x -> !x.isTame()).stream().findFirst().orElse(null);
            if (lobo != null) { lobo.tame(sp); lobo.setOrderedToSit(true); lobo.teleportTo(sp.getX() + 10, sp.getY(), sp.getZ()); ref[0] = lobo; }
        }));
        at(10, () -> server(sp -> {
            glog("zamaron: ritual com lobo a 10 blocos=" + com.lanterna.lore.ritual.ForgeRituals.amadoPerto(sp));
            if (ref[0] instanceof net.minecraft.world.entity.Entity lobo) lobo.teleportTo(sp.getX() + 20, sp.getY(), sp.getZ());
        }));
        at(10, () -> server(sp -> {
            glog("zamaron: ritual com lobo a 20 blocos=" + com.lanterna.lore.ritual.ForgeRituals.amadoPerto(sp));
            var area = new net.minecraft.world.phys.AABB(com.lanterna.lore.PlanetLore.HUB).inflate(48, 200, 48);
            var pap = sp.serverLevel().getEntities(net.minecraft.world.entity.EntityType.PARROT, area, x -> !x.isTame()).stream().findFirst().orElse(null);
            if (pap != null) { pap.tame(sp); pap.teleportTo(sp.getX(), sp.getY() + 1, sp.getZ()); glog("zamaron: papagaio no ombro=" + pap.setEntityOnShoulder(sp)); }
        }));
        at(10, () -> server(sp -> glog("zamaron: ritual com papagaio no ombro=" + com.lanterna.lore.ritual.ForgeRituals.amadoPerto(sp))));
        at(20, () -> shot("v0525_zamaron"));
        at(20, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** 0.60.1: o Lanterna Negro servo do Necron ataca o jogador (resgate de Aurora). */
    private static void sceneV0601() {
        Minecraft mc = Minecraft.getInstance();
        Object[] ref = new Object[2];
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(40, () -> { cmd("gamerule doDaylightCycle false"); cmd("time set 6000"); cmd("gamemode creative"); cmd("lantern ring green");
            cmd("execute in minecraft:overworld run tp @s 0 120 0"); cmd("kill @e[type=!player,distance=..60]"); });
        for (String tropa : new String[]{"green", "yellow", "blue"}) {
            at(40, () -> server(sp -> {
                sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "lantern ring " + tropa);
                var l = sp.serverLevel();
                int h = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
                sp.teleportTo(l, 0.5, h, 0.5, 0f, 0f);
                sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                sp.setHealth(sp.getMaxHealth());
                var g = com.lanterna.especies.LanternaEntity.lanterna(l, com.lanterna.corps.BuiltinCorps.BLACK, false);
                g.moveTo(4.5, h, 0.5, 90, 0);
                g.finalizeSpawn(l, l.getCurrentDifficultyAt(g.blockPosition()), net.minecraft.world.entity.MobSpawnType.EVENT, null, null);
                g.addTag(com.lanterna.necron.Cratera.SERVO);
                g.addTag(com.lanterna.necron.Aurora.CERCO);
                l.addFreshEntity(g);
                ref[0] = g;
                ref[1] = sp.getHealth();
                glog(tropa + ": servo Lanterna Negro hostil ao jogador? " + g.hostilA(sp));
            }));
            at(100, () -> server(sp -> {
                var g = (com.lanterna.especies.LanternaEntity) ref[0];
                glog(tropa + ": 5 s depois o servo mira no jogador? " + (g.getTarget() == sp) + " | vida do jogador " + Math.round((float) ref[1]) + " -> " + Math.round(sp.getHealth()));
                g.discard();
                sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            }));
        }
        at(20, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    /** 0.60.5: "Duas Luzes" com o corpo não preparado (Anel da Vida já partido) e com o segundo anel da mesma Tropa. */
    private static void sceneV0604() {
        Minecraft mc = Minecraft.getInstance();
        at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
        at(20, () -> server(sp -> {
            var src = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            sp.server.getCommands().performPrefixedCommand(src, "lantern ring green");
            sp.server.getCommands().performPrefixedCommand(src, "gamemode survival");
            com.lanterna.necron.SagaNecron.zerar(sp);
            var t = com.lanterna.necron.SagaNecron.tag(sp);
            t.putBoolean("dividido", true); t.putString("tropa", "green"); t.putBoolean("fugiu", true); t.putBoolean("nivel_cortado", true);
            { var pers = sp.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG); for (String k : pers.getAllKeys()) if (pers.get(k) instanceof net.minecraft.nbt.CompoundTag c && c.contains("dois")) c.putBoolean("dois", false); }
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> r.segundoSlot().setStackInSlot(0, net.minecraft.world.item.ItemStack.EMPTY));
            com.lanterna.fonte.FonteDados.chamado(sp, "necron:dois", 0);
            var d = com.lanterna.mission.MissionManager.data(sp);
            d.completed().remove("necron_3");
            if (d.isActive("necron_3")) com.lanterna.mission.MissionManager.abandon(sp, "necron_3");
            com.lanterna.mission.MissionManager.start(sp, "necron_3");
            glog("antes: corpo preparado=" + com.lanterna.vida.Emocoes.doisAneis(sp) + " missao ativa=" + d.isActive("necron_3"));
        }));
        at(60, () -> server(sp -> glog("3 s depois: corpo preparado (automatico)=" + com.lanterna.vida.Emocoes.doisAneis(sp))));
        at(10, () -> server(sp -> {
            var verde = com.lanterna.item.PowerRingItem.create(com.lanterna.corps.BuiltinCorps.GREEN.id(), com.lanterna.corps.BuiltinCorps.GREEN.color(), -1);
            com.lanterna.item.PowerRingItem.setOwner(verde, sp);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> r.segundoSlot().setStackInSlot(0, verde));
        }));
        at(80, () -> server(sp -> glog("verde no punho (mesma Tropa): dois aneis valendo=" + com.lanterna.necron.Cratera.doisAneis(sp)
                + " missao concluida=" + com.lanterna.mission.MissionManager.data(sp).isDone("necron_3"))));
        at(10, () -> server(sp -> {
            var amarelo = com.lanterna.item.PowerRingItem.create(com.lanterna.corps.BuiltinCorps.YELLOW.id(), com.lanterna.corps.BuiltinCorps.YELLOW.color(), -1);
            com.lanterna.item.PowerRingItem.setOwner(amarelo, sp);
            com.lanterna.capability.ModCapabilities.get(sp).ifPresent(r -> r.segundoSlot().setStackInSlot(0, amarelo));
        }));
        at(80, () -> server(sp -> glog("amarelo no punho: dois aneis valendo=" + com.lanterna.necron.Cratera.doisAneis(sp)
                + " necron:dois=" + com.lanterna.fonte.FonteDados.chamado(sp, "necron:dois") + " missao concluida=" + com.lanterna.mission.MissionManager.data(sp).isDone("necron_3"))));
        at(20, () -> { for (String g : GLOG) LanternaMod.LOGGER.info("AUTOTEST RES {}", g); LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
    }

    static {
        if (ENABLED && SCENE.equals("portal")) scenePortal();
        else if (ENABLED && SCENE.equals("v0604")) sceneV0604();
        else if (ENABLED && SCENE.equals("v0601")) sceneV0601();
        else if (ENABLED && SCENE.equals("v0525")) sceneV0525();
        else if (ENABLED && SCENE.equals("comandos")) sceneComandos();
        else if (ENABLED && SCENE.equals("receber")) sceneReceber();
        else if (ENABLED && SCENE.equals("v22")) sceneV22();
        else if (ENABLED && SCENE.equals("teto")) sceneTeto();
        else if (ENABLED && SCENE.equals("v24")) sceneV24();
        else if (ENABLED && SCENE.equals("nativa")) sceneNativa();
        else if (ENABLED && SCENE.equals("povos")) scenePovos();
        else if (ENABLED && SCENE.equals("bateria")) sceneBateria();
        else if (ENABLED && SCENE.equals("fonte")) sceneFonte();
        else if (ENABLED && SCENE.equals("arvore")) sceneArvore();
        else if (ENABLED && SCENE.equals("chefes")) sceneChefes();
        else if (ENABLED && SCENE.equals("forca")) sceneForca();
        else if (ENABLED && SCENE.equals("trailer")) sceneTrailer();
        else if (ENABLED && SCENE.equals("combate")) sceneCombate();
        else if (ENABLED && SCENE.equals("densa")) sceneDensa();
        else if (ENABLED && SCENE.equals("naves2")) sceneNaves2();
        else if (ENABLED && SCENE.equals("ia")) sceneIA();
        else if (ENABLED && SCENE.equals("duvidas")) sceneDuvidas();
        else if (ENABLED && SCENE.equals("choose")) sceneChoose();
        else if (ENABLED && SCENE.equals("praca")) scenePraca();
        else if (ENABLED && SCENE.equals("agua")) sceneAguaVelha();
        else if (ENABLED && SCENE.equals("acabar")) sceneAcabar();
        else if (ENABLED && SCENE.equals("pracamp")) scenePracaMp();
        else if (ENABLED && SCENE.equals("estruturas")) sceneEstruturas();
        else if (ENABLED && SCENE.equals("bases")) sceneBases();
        else if (ENABLED && SCENE.equals("cidade")) sceneCidade();
        else if (ENABLED && SCENE.equals("aurora_necron")) sceneAuroraNecron();
        else if (ENABLED && SCENE.equals("cap3")) sceneCap3();
        else if (ENABLED && SCENE.equals("cap4")) sceneCap4();
        else if (ENABLED && (SCENE.equals("cap5") || SCENE.equals("cap5b"))) sceneCap5();
        else if (ENABLED && SCENE.equals("cap6")) sceneCap6();
        else if (ENABLED && SCENE.equals("cap7")) sceneCap7();
        else if (ENABLED && SCENE.equals("ajustes")) sceneAjustes();
        else if (ENABLED && (SCENE.equals("cap89") || SCENE.equals("cap9voo"))) sceneCap89();
        else if (ENABLED && SCENE.equals("tentacao")) sceneTentacao();
        else if (ENABLED && SCENE.equals("cap5c")) sceneCap5c();
        else if (ENABLED && SCENE.equals("mortecarga")) sceneMorteCarga();
        else if (ENABLED && (SCENE.equals("cenas") || SCENE.equals("cenaqueda"))) sceneCenas();
        else if (ENABLED && SCENE.equals("missoes58")) sceneMissoes58();
        else if (ENABLED && SCENE.equals("necronmodelo")) sceneNecronModelo();
        else if (ENABLED && SCENE.equals("necroforma")) sceneNecroforma();
        else if (ENABLED && SCENE.equals("necronanim")) sceneNecronAnim();
        else if (ENABLED && SCENE.equals("achaagua")) sceneAchaAgua();
        else if (ENABLED && SCENE.equals("fonte061")) sceneFonte061();
        else if (ENABLED && SCENE.equals("atividades")) sceneAtividades();
        else if (ENABLED && SCENE.equals("laserprisao")) sceneLaserPrisao();
        else if (ENABLED && SCENE.equals("botao")) sceneBotaoDireito();
        else if (ENABLED && SCENE.equals("selo")) sceneSelo();
        else if (ENABLED && SCENE.equals("criaturas")) sceneCriaturas();
        else if (ENABLED && SCENE.equals("ion")) sceneIon();
        else if (ENABLED && SCENE.equals("entcmd")) sceneEntCmd();
        else if (ENABLED && SCENE.equals("skrell")) sceneSkrell();
        else if (ENABLED && SCENE.equals("pacifico")) scenePacifico();
        else if (ENABLED && SCENE.equals("mogochefe")) sceneMogoChefe();
        else if (ENABLED && SCENE.equals("navechamar")) sceneNaveChamar();
        else if (ENABLED && SCENE.equals("provaindigo")) sceneProvaIndigo();
        else if (ENABLED && SCENE.equals("lugarseguro")) sceneLugarSeguro();
        else if (ENABLED && SCENE.equals("vitoriamp")) sceneVitoriaMp();
        else if (ENABLED && SCENE.equals("ryutmp")) sceneRyutMp();
        else if (ENABLED && SCENE.equals("planetas")) scenePlanetas();
        else if (ENABLED && SCENE.equals("canteiro")) sceneCanteiro();
        else if (ENABLED && SCENE.equals("liel")) sceneLiel();
        else if (ENABLED && SCENE.equals("zaelith")) sceneZaelith();
        else if (ENABLED && SCENE.equals("ajuda102")) sceneAjuda102();
        else if (ENABLED && SCENE.equals("sagagrupo")) sceneSagaGrupo();
        else if (ENABLED && SCENE.equals("auravoo")) sceneAuraVoo();
        else if (ENABLED && SCENE.equals("tunel3d")) sceneTunel3d();
        else if (ENABLED && SCENE.equals("tunelnave")) sceneTunelNave();
        else if (ENABLED && SCENE.equals("hall")) sceneHall();
        else if (ENABLED && SCENE.equals("estatuapose")) sceneEstatuaPose();
        else if (ENABLED && SCENE.equals("estatuaanel")) sceneEstatuaAnel();
        else if (ENABLED && SCENE.equals("santuario")) sceneSantuario();
        else if (ENABLED && SCENE.equals("setores")) sceneSetores();
        else if (ENABLED && SCENE.equals("parallax1")) sceneParallax1();
        else if (ENABLED && SCENE.equals("parallax2")) sceneParallax2();
        else if (ENABLED && SCENE.equals("rebuild")) sceneRebuild();
        else if (ENABLED && SCENE.equals("prisao")) scenePrisao();
        else if (ENABLED && SCENE.equals("fontedesafio")) sceneFonteDesafio();
        else if (ENABLED && SCENE.equals("entidades")) sceneEntidades();
        else if (ENABLED && SCENE.equals("vapor")) sceneVapor();
        else if (ENABLED && SCENE.equals("emocao")) sceneEmocao();
        else if (ENABLED && SCENE.equals("necronalimento")) sceneNecronAlimento();
        else if (ENABLED && SCENE.equals("anel2")) sceneAnel2();
        else if (ENABLED && SCENE.equals("ghallos")) sceneGhallosTroca();
        else if (ENABLED && SCENE.equals("fasetest")) sceneFaseTeste();
        else if (ENABLED && SCENE.equals("cidadetempo")) sceneCidadeTempo();
        else if (ENABLED && SCENE.equals("auroratempo")) sceneAuroraTempo();
        else if (ENABLED && SCENE.equals("necronlado")) sceneNecronLado();
        else if (ENABLED && (SCENE.equals("necronanim2") || SCENE.equals("necronanim2b"))) sceneNecronAnim2();
        else if (ENABLED && SCENE.equals("hanks")) sceneHanks();
        else if (ENABLED && SCENE.equals("v30")) sceneV30();
        else if (ENABLED && SCENE.equals("inclina")) sceneInclina();
        else if (ENABLED && SCENE.equals("inclina2")) sceneInclina2();
        else if (ENABLED && SCENE.equals("cajado")) sceneCajado();
        else if (ENABLED && SCENE.equals("favores")) sceneFavores();
        else if (ENABLED && SCENE.equals("terra")) sceneTerra();
        else if (ENABLED && SCENE.equals("oficina")) sceneOficina();
        else if (ENABLED && SCENE.equals("energia")) sceneEnergia();
        else if (ENABLED && SCENE.equals("arautobarra")) sceneArautoBarra();
        else if (ENABLED && SCENE.equals("sentirarauto")) sceneSentir();
        else if (ENABLED && SCENE.equals("dimentidades")) sceneDimEntidades();
        else if (ENABLED && SCENE.equals("provas")) sceneProvas(com.lanterna.baterias.Tropa.AMARELO);
        else if (ENABLED && SCENE.equals("provas_vermelho")) sceneProvas(com.lanterna.baterias.Tropa.VERMELHO);
        else if (ENABLED && SCENE.equals("provas_laranja")) sceneProvas(com.lanterna.baterias.Tropa.LARANJA);
        else if (ENABLED && SCENE.equals("provas_azul")) sceneProvas(com.lanterna.baterias.Tropa.AZUL);
        else if (ENABLED && SCENE.equals("provas_verde")) sceneProvas(com.lanterna.baterias.Tropa.VERDE);
        else if (ENABLED && SCENE.equals("provas_indigo")) sceneProvas(com.lanterna.baterias.Tropa.INDIGO);
        else if (ENABLED && SCENE.equals("provas_violeta")) sceneProvas(com.lanterna.baterias.Tropa.VIOLETA);
        else if (ENABLED && SCENE.equals("hitbox")) sceneHitbox();
        else if (ENABLED && SCENE.equals("aura")) sceneAuraArauto();
        else if (ENABLED && SCENE.equals("fusao")) sceneFusao();
        else if (ENABLED && SCENE.equals("cosmico")) sceneCosmico();
        else if (ENABLED && SCENE.equals("possessao")) scenePossessao();
        else if (ENABLED && SCENE.startsWith("poderes_")) scenePoderes(SCENE.substring(8));
        else if (ENABLED && SCENE.equals("perfdim")) scenePerfDim();
        else if (ENABLED && SCENE.equals("dimchance")) sceneDimChance();
        else if (ENABLED && SCENE.equals("sentirdim")) sceneSentirDim();
        else if (ENABLED && SCENE.equals("hiperjuntos")) sceneHiperJuntos();
        else if (ENABLED && SCENE.equals("mogo")) sceneMogo();
        else if (ENABLED && SCENE.equals("perigos")) scenePerigos();
        else if (ENABLED && SCENE.equals("visao")) sceneVisao();
        else if (ENABLED && SCENE.equals("lendarios")) sceneLendarios();
        else if (ENABLED && SCENE.equals("hanksdbg")) sceneHanksDbg();
        else if (ENABLED && SCENE.equals("retratos")) sceneRetratos();
        else if (ENABLED && SCENE.equals("hud")) sceneHud();
        else if (ENABLED && SCENE.equals("chefestropa")) sceneChefesTropa();
        else if (ENABLED && SCENE.equals("brilhotropa")) sceneBrilhoTropa();
        else if (ENABLED && SCENE.equals("aura")) sceneAura();
        else if (ENABLED && SCENE.equals("mogoplaneta")) sceneMogoPlaneta();
        else if (ENABLED && SCENE.equals("naves3")) sceneNaves3();
        else if (ENABLED && SCENE.equals("fluxo")) sceneFluxo();
        else if (ENABLED && SCENE.equals("trajes3")) sceneTrajes3();
        else if (ENABLED && SCENE.equals("luzaura")) sceneLuzAura();
        else if (ENABLED && SCENE.equals("carne")) sceneCarne();
        else if (ENABLED && SCENE.equals("acoes")) sceneAcoes();
        else if (ENABLED && SCENE.equals("ruptura")) sceneRuptura();
        else if (ENABLED && SCENE.equals("pelebraco")) scenePeleBraco();
        else if (ENABLED && SCENE.equals("pele2")) scenePele2();
        else if (ENABLED && SCENE.equals("mogo2")) sceneMogo2();
        else if (ENABLED && SCENE.equals("frenesi")) sceneFrenesi();
        else if (ENABLED && SCENE.equals("textos")) sceneTextos();
        else if (ENABLED && SCENE.equals("ingles")) sceneIngles();
        else if (ENABLED && SCENE.equals("veskai")) sceneVesKai();
        else if (ENABLED && SCENE.equals("nokferidos")) sceneNokFeridos();
        else if (ENABLED && SCENE.equals("feridos")) sceneFeridos();
        else if (ENABLED && SCENE.equals("carne")) sceneCarne();
        else if (ENABLED && SCENE.equals("acoes")) sceneAcoes();
        else if (ENABLED && SCENE.equals("ruptura")) sceneRuptura();
        else if (ENABLED && SCENE.equals("arauto2")) sceneArauto2();
        else if (ENABLED && SCENE.equals("construtos2")) sceneConstrutos2();
        else if (ENABLED && SCENE.equals("integra")) sceneIntegra();
        else if (ENABLED && SCENE.equals("aguaanel")) sceneAguaAnel();
        else if (ENABLED && SCENE.equals("v4812")) sceneV4812();
        else if (ENABLED && SCENE.equals("luzagua")) sceneLuzAgua();
        else if (ENABLED && SCENE.equals("guia")) sceneGuia();
        else if (ENABLED && SCENE.equals("corrupcao")) sceneCorrupcao();
        else if (ENABLED && SCENE.equals("conversao")) sceneConversao();
        else if (ENABLED && SCENE.equals("pvpnivel")) scenePvpNivel();
        else if (ENABLED && SCENE.equals("portador")) scenePortador();
        else if (ENABLED && SCENE.equals("terraespaco")) sceneTerraEspaco();
        else if (ENABLED && SCENE.equals("hanksnucleos")) sceneHanksNucleos();
        else if (ENABLED && SCENE.equals("purificacao")) scenePurificacao();
        else if (ENABLED && SCENE.equals("mogosair")) sceneMogoSair();
        else if (ENABLED && SCENE.equals("ryut")) sceneRyut();
        else if (ENABLED && SCENE.equals("estagios051")) sceneEstagios051();
        else if (ENABLED && SCENE.equals("ritual051")) sceneRitual051();
        else if (ENABLED && SCENE.equals("vida052")) sceneVida052();
        else if (ENABLED && SCENE.equals("mspt")) sceneMspt();
        else if (ENABLED && SCENE.equals("rev0521")) sceneRev0521();
        else if (ENABLED && SCENE.equals("capsula")) sceneCapsula();
        else if (ENABLED && SCENE.equals("hiper")) sceneHiper();
        else if (ENABLED && SCENE.equals("hiper2")) sceneHiper2();
        else if (ENABLED && SCENE.equals("hiper3")) sceneHiper3();
        else if (ENABLED && SCENE.equals("parallax3")) sceneParallax3();
        else if (ENABLED && SCENE.equals("parallax4")) sceneParallax4();
        else if (ENABLED && SCENE.equals("parallax5")) sceneParallax5();
        else if (ENABLED && SCENE.equals("proibido")) sceneProibido();
        else if (ENABLED && SCENE.equals("escolha")) sceneEscolha();
        else if (ENABLED && SCENE.equals("carga5")) sceneCarga5();
        else if (ENABLED && SCENE.equals("dario3d")) sceneDario3d();
        else if (ENABLED && SCENE.equals("arauto")) sceneArauto();
        else if (ENABLED && SCENE.equals("pular")) scenePular();
        else if (ENABLED && SCENE.equals("rota")) sceneRota();
        else if (ENABLED && SCENE.equals("emocoes")) sceneEmocoes();
        else if (ENABLED && SCENE.equals("necron")) sceneNecron();
        else if (ENABLED && SCENE.equals("chamado")) sceneChamado();
        else if (ENABLED && SCENE.equals("cratera")) sceneCratera();
        else if (ENABLED && SCENE.equals("fuga")) sceneFuga();
        else if (ENABLED && SCENE.equals("defesa")) sceneDefesa();
        else if (ENABLED && SCENE.equals("pedidos")) scenePedidos();
        else if (ENABLED && SCENE.equals("queda")) sceneQueda();
        else if (ENABLED && SCENE.equals("final")) sceneFinal();
        else if (ENABLED && SCENE.equals("nivel")) sceneNivel();
        else if (ENABLED && SCENE.equals("aurora")) sceneAurora();
        else if (ENABLED && SCENE.equals("nulo052")) sceneNulo052();
        else if (ENABLED && SCENE.equals("cmdsen")) sceneCmdsEn();
        else if (ENABLED && SCENE.equals("rev0501")) sceneRev0501();
        else if (ENABLED && SCENE.equals("combate050")) sceneCombate050();
        else if (ENABLED && SCENE.equals("hanksvisita")) sceneHanksVisita();
        else if (ENABLED && SCENE.equals("arenamuro")) sceneArenaMuro();
        else if (ENABLED && SCENE.equals("cargueiro")) sceneCargueiro();
        else if (ENABLED && SCENE.equals("v24c")) sceneV24c();
        else if (ENABLED && SCENE.equals("v24b")) sceneV24b();
        else if (ENABLED && SCENE.equals("v23")) sceneV23();
        else if (ENABLED && SCENE.equals("cabecas")) sceneCabecas();
        else if (ENABLED && SCENE.equals("teto2")) sceneTeto2();
        else if (ENABLED && SCENE.equals("fist")) sceneFist();
        else if (ENABLED && SCENE.equals("construtos")) sceneConstrutos();
        else if (ENABLED && SCENE.equals("v18")) sceneV18();
        else if (ENABLED && SCENE.equals("guilda")) sceneGuilda();
        else if (ENABLED && SCENE.equals("pvp")) scenePvp();
        else if (ENABLED && SCENE.equals("miraeth")) sceneMiraeth();
        else if (ENABLED && SCENE.equals("auditoria")) sceneAuditoria();
        else if (ENABLED && SCENE.equals("fotos15")) sceneFotos15();
        else if (ENABLED && SCENE.equals("barreira")) sceneBarreira();
        else if (ENABLED && SCENE.equals("trono")) sceneTrono();
        else if (ENABLED && SCENE.equals("cidade2")) sceneCidade2();
        else if (ENABLED && SCENE.equals("piloto")) scenePiloto();
        else if (ENABLED && (SCENE.equals("novidades") || SCENE.equals("auto"))) sceneNovidades();
        else if (ENABLED && SCENE.equals("cidades")) sceneCidades();
        else if (ENABLED && SCENE.equals("contrato")) sceneContrato();
        else if (ENABLED && SCENE.equals("voo")) sceneVoo();
        else if (ENABLED && SCENE.equals("blocos")) sceneBlocos();
        else if (ENABLED && SCENE.equals("quadro")) sceneQuadro();
        else if (ENABLED && SCENE.equals("pilotar")) scenePilotar();
        else if (ENABLED && SCENE.equals("encontro")) sceneEncontro();
        else if (ENABLED && SCENE.equals("navesfoto")) sceneNavesFoto();
        else if (ENABLED && SCENE.equals("naves")) sceneNaves();
        else if (ENABLED && SCENE.equals("morte")) sceneMorte();
        else if (ENABLED && SCENE.equals("caido")) sceneCaido();
        else if (ENABLED) {
            Minecraft mc = Minecraft.getInstance();
            at(40, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); mc.setScreen(null); } });
            at(60, () -> {
                mc.options.hideGui = false;
                mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
                cmd("gamemode survival"); cmd("time set 6000"); cmd("weather clear");
                cmd("effect give @s resistance 99999 4 true"); cmd("effect give @s saturation 99999 1 true");
                cmd("gamerule doMobSpawning false"); cmd("kill @e[type=!player]");
                cmd("lantern reset"); cmd("clear @s");
                cmd("execute in minecraft:overworld run tp @s 0.5 150 0.5"); cmd("effect give @s slow_falling 30 0 true");
                look(0, 0);
            });
            at(15, () -> { cmd("fill -8 149 -8 8 149 8 minecraft:smooth_stone"); cmd("fill -8 150 -8 8 160 8 minecraft:air"); cmd("tp @s 0.5 150 0.5"); });
            // ---- O anel verde escolhe: cerimônia e piloto automático até Oa ----
            at(20, () -> cmd("lantern choose lanterna:green"));
            at(60, () -> shot("g1_ceremony"));
            waitFor(() -> com.lanterna.client.flight.Autopilot.active(), 600);
            at(20, () -> { logState("after_choose"); shot("g2_autopilot_start"); });
            at(60, () -> shot("g3_autopilot_climb"));
            waitFor(() -> mc.player.level().dimension().location().getPath().equals("space"), 1200);
            at(30, () -> shot("g4_space_hud"));
            at(60, () -> shot("g5_space_hyper"));
            waitFor(() -> mc.player.level().dimension().location().getPath().equals("oa"), 2400);
            at(40, () -> shot("g6_landing_oa"));
            waitFor(() -> !com.lanterna.client.flight.Autopilot.active(), 1200);
            at(60, () -> { logState("arrived"); shot("g7_arrived"); });
            // Mundo de teste reaproveitado: reconstrói a cidadela (e os NPCs) para começar do zero
            at(5, () -> server(sp -> {
                sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.RaceEntity.class, sp.getBoundingBox().inflate(200)).forEach(e -> e.discard());
                sp.serverLevel().getEntitiesOfClass(com.lanterna.lore.entity.LoreCreatures.Dummy.class, sp.getBoundingBox().inflate(200)).forEach(e -> e.discard());
                com.lanterna.lore.world.PlanetSites.rebuild(sp.serverLevel(), com.lanterna.lore.PlanetLore.OA);
            }));
            at(60, () -> {});
            // ---- Cidadela de Oa ----
            at(10, () -> server(sp -> {
                int y = sp.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, -14);
                sp.teleportTo(0.5, y + 1, -16.5);
            }));
            at(30, () -> { look(0, -10); shot("c1_citadel"); });
            at(10, () -> { cmd("tp @s 0.5 ~ 2.5 180 0"); });
            at(30, () -> shot("c2_guardians"));
            // Falar com o Instrutor
            at(10, () -> server(sp -> {
                var npc = nearest(com.lanterna.lore.entity.RaceEntity.class, sp, 40, r -> r.role().equals("instrutor"));
                LanternaMod.LOGGER.info("AUTOTEST instrutor={}", npc);
                if (npc != null) { sp.teleportTo(npc.getX(), npc.getY(), npc.getZ() - 3); com.lanterna.lore.entity.NpcDialogs.open(sp, npc); }
            }));
            waitFor(() -> mc.screen != null, 200);
            at(20, () -> shot("d1_dialog_instrutor"));
            at(5, () -> { mc.setScreen(null); logState("talked"); });
            // ---- Construtos ----
            at(10, () -> { cmd("lantern charge 1000"); com.lanterna.client.construct.ConstructWheelScreen.pinned = true; mc.setScreen(new com.lanterna.client.construct.ConstructWheelScreen()); });
            at(10, () -> shot("k1_wheel"));
            at(2, () -> { com.lanterna.client.construct.ConstructWheelScreen.pinned = false; mc.setScreen(null); });
            at(5, () -> server(sp -> {
                var d = nearest(com.lanterna.lore.entity.LoreCreatures.Dummy.class, sp, 60, x -> true);
                LanternaMod.LOGGER.info("AUTOTEST dummy={}", d);
                if (d != null) { sp.teleportTo(d.getX() - 8, d.getY(), d.getZ()); sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, d.position().add(0, 1.2, 0)); }
            }));
            at(10, () -> construct("parede", true));
            at(15, () -> { camera(CameraType.THIRD_PERSON_BACK); shot("k2_wall"); });
            at(5, () -> { cmd("fill ~-6 ~-1 ~-6 ~6 ~6 ~6 air replace lanterna:construct_block"); camera(CameraType.FIRST_PERSON); });
            at(5, () -> server(sp -> {
                var d = nearest(com.lanterna.lore.entity.LoreCreatures.Dummy.class, sp, 60, x -> true);
                if (d != null) sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, d.position().add(0, 1.2, 0));
            }));
            at(5, () -> construct("laser", true));
            at(20, () -> { camera(CameraType.THIRD_PERSON_BACK); shot("k3_laser"); });
            at(60, () -> construct("laser", false));
            at(10, () -> { camera(CameraType.FIRST_PERSON); construct("punho", true); });
            at(4, () -> shot("k4_fist"));
            at(30, () -> server(sp -> Affinity5(sp)));
            at(10, () -> construct("martelo", true));
            at(6, () -> { camera(CameraType.THIRD_PERSON_BACK); shot("k5_hammer_a"); });
            at(6, () -> shot("k6_hammer_b"));
            at(20, () -> construct("escudo", true));
            at(10, () -> shot("k7_shield"));
            at(10, () -> construct("lamina", true));
            at(10, () -> shot("k8_blades"));
            at(40, () -> { construct("rajada", true); });
            at(3, () -> shot("k9_bolts"));
            at(20, () -> construct("mao", true));
            at(6, () -> shot("k10_hand"));
            at(30, () -> { look(mc.player.getYRot(), 20); construct("ponte", true); });
            at(10, () -> shot("k11_bridge"));
            at(10, () -> { camera(CameraType.FIRST_PERSON); logState("constructs"); shot("k12_hud"); });
            at(20, () -> { mc.setScreen(new com.lanterna.client.mission.JournalScreen()); });
            at(10, () -> shot("j1_journal"));
            at(2, () -> mc.setScreen(null));
            // Guardiões
            at(5, () -> server(sp -> {
                var npc = nearest(com.lanterna.lore.entity.RaceEntity.class, sp, 60, r -> r.role().equals("guardiao"));
                if (npc != null) { sp.teleportTo(npc.getX(), npc.getY() - 0.5, npc.getZ() - 4); com.lanterna.lore.entity.NpcDialogs.open(sp, npc); }
            }));
            waitFor(() -> mc.screen != null, 200);
            at(20, () -> shot("d2_dialog_guardiao"));
            at(5, () -> { mc.setScreen(null); logState("guardians"); });
            // ---- Arena de Oa: Altar do Desafio e o Vigia Partido ----
            at(10, () -> server(sp -> {
                sp.teleportTo(120.5, sp.getY() + 40, -14.5);
            }));
            at(60, () -> server(sp -> {
                int y = sp.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 120, -14);
                sp.teleportTo(120.5, y, -16.5);
                sp.getInventory().add(new net.minecraft.world.item.ItemStack(com.lanterna.lore.LoreItems.JADE_ESTELAR.get(), 4));
                for (var p : net.minecraft.core.BlockPos.betweenClosed(100, y - 6, -20, 140, y + 6, 20)) {
                    if (sp.level().getBlockState(p).is(com.lanterna.lore.LoreBlocks.ALTAR_DESAFIO.get())) {
                        LanternaMod.LOGGER.info("AUTOTEST altar at {}", p);
                        com.lanterna.lore.entity.boss.BossAltar.use(sp, p.immutable());
                        break;
                    }
                }
            }));
            at(40, () -> { look(0, -15); shot("x1_vigia"); });
            at(40, () -> shot("x2_vigia_fight"));
            // ---- Todos os bosses e raças lado a lado (planeta plano de teste) ----
            at(10, () -> cmd("execute in minecraft:overworld run tp @s 0.5 150 -20"));
            at(20, () -> cmd("kill @e[type=!player]"));
            at(20, () -> {
                cmd("fill -40 149 -30 40 149 40 minecraft:smooth_stone"); cmd("fill -40 150 -30 40 175 40 minecraft:air");
                String[] bosses = {"vorgath", "mammok", "thessara", "vigia_partido", "morrow", "penitente", "nyrielle", "devorador_de_ecos", "nulo"};
                for (int i = 0; i < bosses.length; i++) cmd("summon lanterna:" + bosses[i] + " " + (-32 + i * 8) + " 150 20 {NoAI:1b,Rotation:[180f,0f]}");
                String[] races = {"brakkari", "ghallos", "skrell_vath", "veltari", "aelinos", "ves_kai", "zaelith", "silente", "coletor", "guardiao", "eco_cinzento", "broto", "alvo_treino"};
                for (int i = 0; i < races.length; i++) cmd("summon lanterna:" + races[i] + " " + (-18 + i * 3) + " 150 0 {NoAI:1b,Rotation:[180f,0f],Role:\"x\"}");
            });
            at(40, () -> { cmd("tp @s 0.5 152 -14 0 5"); });
            at(20, () -> shot("e1_races"));
            at(5, () -> cmd("tp @s -16 154 -8 0 5"));
            at(20, () -> shot("e2_races_left"));
            at(5, () -> cmd("tp @s 14 154 -8 0 5"));
            at(20, () -> shot("e3_races_right"));
            at(5, () -> cmd("tp @s -20 160 -6 0 12"));
            at(20, () -> shot("e4_bosses_left"));
            at(5, () -> cmd("tp @s 12 160 -6 0 12"));
            at(20, () -> shot("e5_bosses_right"));
            at(60, () -> { LanternaMod.LOGGER.info("AUTOTEST done"); mc.stop(); });
        }
    }

    private static void Affinity5(net.minecraft.server.level.ServerPlayer sp) {
        com.lanterna.construct.Affinity.add(sp, 30000);
    }

    private static boolean criouMundo;

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (!ENABLED || event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        // Mundo superplano de teste: aceita o aviso de "configurações experimentais" sozinho
        if (mc.screen instanceof net.minecraft.client.gui.screens.ConfirmScreen confirm) {
            for (var child : confirm.children()) {
                if (child instanceof net.minecraft.client.gui.components.Button button
                        && (button.getMessage().getString().equals("Proceed") || button.getMessage().getString().equals("Continuar"))) {
                    button.onPress();
                    return;
                }
            }
        }
        // Máquina nova sem o mundo "test" (o quickPlay não acha e para no menu): cria um superplano com comandos
        if (!criouMundo && mc.level == null && mc.getOverlay() == null && mc.getSingleplayerServer() == null
                && (mc.screen instanceof net.minecraft.client.gui.screens.TitleScreen || mc.screen instanceof net.minecraft.client.gui.screens.DisconnectedScreen)
                && !mc.getLevelSource().levelExists(System.getProperty("lanterna.autotest.mundo", "test"))) {
            criouMundo = true;
            String nomeMundo = System.getProperty("lanterna.autotest.mundo", "test");
            // mundos "normal..." usam o gerador normal (para medir a geração da Cidade Aurora); os outros, superplano
            var preset = nomeMundo.startsWith("normal") ? net.minecraft.world.level.levelgen.presets.WorldPresets.NORMAL : net.minecraft.world.level.levelgen.presets.WorldPresets.FLAT;
            var settings = new net.minecraft.world.level.LevelSettings(nomeMundo, net.minecraft.world.level.GameType.CREATIVE, false,
                    net.minecraft.world.Difficulty.NORMAL, true, new net.minecraft.world.level.GameRules(), net.minecraft.world.level.WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel(nomeMundo, settings, new net.minecraft.world.level.levelgen.WorldOptions(12345L, nomeMundo.startsWith("normal"), false),
                    reg -> reg.registryOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET)
                            .getHolderOrThrow(preset).value().createWorldDimensions());
            return;
        }
        if (mc.player == null || mc.level == null) return;
        tick++;
        updateSideCam();
        if (waitCond != null) {
            if (waitCond.getAsBoolean() || tick > waitLimit) {
                if (tick > waitLimit) LanternaMod.LOGGER.warn("AUTOTEST wait timeout at step {}", stepIndex);
                waitCond = null;
            } else return;
        }
        if (PENDING.get() > 0) return;
        if (stepIndex >= STEPS.size()) return;
        if (waitUntil == 0) waitUntil = tick + STEPS.get(stepIndex).delay();
        if (tick >= waitUntil) {
            try {
                STEPS.get(stepIndex).action().run();
            } catch (Exception e) {
                LanternaMod.LOGGER.error("AUTOTEST step {} failed", stepIndex, e);
            }
            stepIndex++;
            waitUntil = 0;
        }
    }

    private DevAutoTest() {}
}
