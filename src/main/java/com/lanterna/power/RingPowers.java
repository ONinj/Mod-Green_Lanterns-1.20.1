package com.lanterna.power;

import com.lanterna.LanternaConfig;
import com.lanterna.block.PowerBatteryBlock;
import com.lanterna.capability.ModCapabilities;
import com.lanterna.capability.RingData;
import com.lanterna.corps.CorpsDefinition;
import com.lanterna.corps.CorpsManager;
import com.lanterna.item.PowerBatteryItem;
import com.lanterna.item.PowerRingItem;
import com.lanterna.network.ModNetwork;
import com.lanterna.network.SyncRingDataPacket;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.item.ItemStack;
import com.lanterna.network.SyncVisibleRingPacket;
import com.lanterna.network.RechargeAnimPacket;
import net.minecraftforge.network.PacketDistributor;

import java.util.Optional;

/**
 * Lógica de servidor do anel.
 *
 * O anel vive no slot de anel da aba "Lanterna", e a carga fica gravada no próprio item.
 * A cada tick o RingData do jogador é atualizado a partir do slot, então o
 * resto do mod (HUD, voo, bateria, seleção) só olha o RingData.
 */
public final class RingPowers {

    // ===================== Leitura do slot =====================

    public static Optional<ItemStack> wornRing(ServerPlayer player) {
        ItemStack ring = EquipmentHelper.ring(player);
        return ring.isEmpty() ? Optional.empty() : Optional.of(ring);
    }

    // ---- Primeira viagem: o anel novo leva o portador ao planeta da Tropa sem gastar carga ----
    private static final String HOMING = "lanterna_homing";

    public static void setHoming(ServerPlayer player, boolean value) {
        if (value) player.getPersistentData().putBoolean(HOMING, true);
        else player.getPersistentData().remove(HOMING);
    }

    public static boolean homing(ServerPlayer player) {
        if (!player.getPersistentData().getBoolean(HOMING)) return false;
        // Chegou em casa (ou o anel não é mais o mesmo): a viagem grátis acabou
        RingData data = com.lanterna.capability.ModCapabilities.get(player).orElse(null);
        com.lanterna.lore.PlanetLore home = data != null && data.hasRing() ? com.lanterna.lore.PlanetLore.byCorps(data.corps()) : null;
        if (home == null || com.lanterna.lore.PlanetLore.byDimension(player.level().dimension()) == home) {
            setHoming(player, false);
            return false;
        }
        return true;
    }

    /** Roda a cada tick no servidor. */
    public static void tick(ServerPlayer player, RingData data) {
        Optional<ItemStack> ringOpt = wornRing(player);

        if (ringOpt.isPresent()) {
            ItemStack ring = ringOpt.get();
            CorpsDefinition def = CorpsManager.get(PowerRingItem.getCorps(ring));

            int max = maxCharge(player, def);
            int charge = PowerRingItem.getStoredCharge(ring);
            // 0.57.3: o anel da Morte (Arauto ou Portador Negro) não tem bateria: está sempre cheio
            if (charge < 0 || charge > max || (daMorte(ring) && charge < max)) {
                charge = max; // -1 = anel novo, vem cheio
                PowerRingItem.setStoredCharge(ring, charge);
            }
            int corrup = PowerRingItem.getCorrupcao(ring);
            // Portador Negro: os mesmos poderes da Tropa, mas a luz é preta (construtos, aura, painel)
            int estagio = PowerRingItem.getEstagio(ring);
            // 0.53: treinando um aspecto no Anel da Vida, a luz (traje e construtos) é a daquela Tropa
            String treino = com.lanterna.corps.BuiltinCorps.WHITE.id().equals(def.id()) ? com.lanterna.vida.Emocoes.trajeDoTreino(player) : null;
            int corLuz = treino != null ? com.lanterna.vida.Emocoes.cor(treino) : def.color();
            data.refresh(def.id(), corrup == 2 ? com.lanterna.morte.Corrupcao.COR_PORTADOR : estagio == 2 ? com.lanterna.morte.Corrupcao.corCinza(corLuz, 0.65f) : corLuz, charge, max);
            ItemStack seg = data.segundoSlot().getStackInSlot(0);
            boolean segOk = com.lanterna.vida.Emocoes.segundoValido(player, data, seg);
            String segCorps = segOk ? PowerRingItem.getCorps(seg).getPath() : "";
            data.visual(treino, segCorps, segOk ? com.lanterna.vida.Emocoes.cor(segCorps) : 0);
            data.espelharCorrupcao(PowerRingItem.getEstagio(ring), PowerRingItem.getOrigem(ring)); // 0.51: o estágio vai junto
            data.setEverChosen(true);
        } else if (data.hasRing()) {
            data.visual("", "", 0);
            data.unequip();
            applyFlightAbility(player, data);
        }

        com.lanterna.lore.entity.boss.Controle.tick(player);
        com.lanterna.vida.Emocoes.tick(player);
        com.lanterna.necron.SagaNecron.tick(player);
        if (!data.hasRing() && data.flightEnabled() && vooArauto(player)) tickFlight(player, data);   // 2.7.2: voo do Arauto
        if (data.hasRing()) {
            tickFlight(player, data);
            tickSustento(player, data);
            if (data.corps().equals(com.lanterna.corps.BuiltinCorps.WHITE.id()) && data.charge() < data.maxCharge()) {
                setCharge(player, data, data.maxCharge());
            }
            data.setPocketStatus(pocketStatus(player, data));
        } else {
            data.setPocketStatus(-1);
        }

        tickRecharge(player, data);
        if (data.isDirty()) sync(player, data);
        syncVisibleRing(player, data, false);
    }

    /**
     * Com o anel no dedo:
     *  - a fome e a saturação ficam sempre cheias (o anel sustenta o corpo);
     *  - ligado, embaixo d'água o anel dá o ar (como no espaço): o fôlego não acaba e gasta 1 de carga a cada segundo
     *    submerso, além do gasto do voo. Sem carga, volta a afogar como qualquer um.
     */
    private static void tickSustento(ServerPlayer player, RingData data) {
        var fome = player.getFoodData();
        if (fome.getFoodLevel() < 20) fome.setFoodLevel(20);
        if (fome.getSaturationLevel() < 20f) fome.setSaturation(20f);
        fome.setExhaustion(0f);

        if (player.isCreative() || player.isSpectator() || !data.powerActive() || data.charge() <= 0) return;
        if (player.isEyeInFluid(net.minecraft.tags.FluidTags.WATER)) {
            player.setAirSupply(player.getMaxAirSupply());
            if (player.tickCount % 20 == 0 && !homing(player)) setCharge(player, data, data.charge() - 1);
        }
    }

    /** Carga máxima: a bateria melhorada com o drop do boss da Tropa dá 50% a mais. */
    public static int maxCharge(ServerPlayer player, CorpsDefinition def) {
        ItemStack battery = EquipmentHelper.battery(player);
        boolean upgraded = !battery.isEmpty() && battery.hasTag() && battery.getTag().getBoolean("Upgraded")
                && com.lanterna.item.BatteryItems.corpsOf(battery).equals(def.id());
        int base = upgraded ? def.maxCharge() * 3 / 2 : def.maxCharge();
        // Jade Viva do Mogo (só na bateria verde): +25% por nível
        if (!battery.isEmpty() && com.lanterna.mogo.JadeViva.aceita(battery) && com.lanterna.item.BatteryItems.corpsOf(battery).equals(def.id()))
            base = Math.round(base * com.lanterna.mogo.JadeViva.bonusCarga(com.lanterna.mogo.JadeViva.nivel(battery)));
        return Math.round(base * com.lanterna.construct.fonte.ArvoreDaLuz.carga(player));
    }

    // ===================== Anel visível para os outros =====================

    /** Avisa quem está vendo este jogador (e ele mesmo) qual anel desenhar na mão. */
    public static void syncVisibleRing(ServerPlayer player, RingData data, boolean force) {
        // Cajado da Compaixão no slot de bateria: aparece na mão esquerda para todos
        boolean staff = com.lanterna.item.BatteryItems.isStaff(EquipmentHelper.battery(player));
        String key = (data.hasRing()
                ? data.corps() + "|" + data.color() + "|" + data.powerActive() + "|" + data.flightEnabled()
                + "|" + data.hyper() + "|" + data.autopilot() + "|" + (data.charge() <= 0) + "|" + data.corrupcao() + "|" + data.origem() + "|" + data.traje() + "|" + data.segundo() : "") + "|" + staff;
        if (!data.visibleRingChanged(key) && !force) return;
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                SyncVisibleRingPacket.of(player.getId(), data, staff));
    }

    // ===================== Carga =====================

    /** Muda a carga gravando no anel do slot. */
    /**
     * 0.57.3: um anel da Morte não tem bateria e nunca precisa recarregar: o Anel Preto do Arauto da Morte e o anel do
     * Portador Negro (o anel da Tropa corrompido, inclusive o de quem aceitou a Morte na saga do Necron).
     */
    public static boolean daMorte(ItemStack ring) {
        return com.lanterna.combate.Supremos.preto(PowerRingItem.getCorps(ring)) || PowerRingItem.getCorrupcao(ring) == 2;
    }

    public static void setCharge(ServerPlayer player, RingData data, int value) {
        // O anel da Vida (branco) não descarrega: fica sempre cheio
        // a sobrecarga do Banho de Luz é gasta antes da carga normal
        if (value < data.charge()) value += com.lanterna.fonte.Fonte.gastarSobrecarga(player, data.charge() - value);
        int wanted = data.corps().equals(com.lanterna.corps.BuiltinCorps.WHITE.id()) || wornRing(player).map(RingPowers::daMorte).orElse(false)
                ? data.maxCharge() : value;
        wornRing(player).ifPresent(ring -> {
            int clamped = Math.max(0, Math.min(wanted, data.maxCharge()));
            PowerRingItem.setStoredCharge(ring, clamped);
            data.setCharge(clamped);
        });
    }

    /** Recarga total. Devolve false se não tem anel ou se a Tropa não bate. */
    public static boolean recharge(ServerPlayer player, RingData data, CorpsDefinition batteryCorps) {
        if (!data.hasRing() || !data.corps().equals(batteryCorps.id())) return false;
        setCharge(player, data, data.maxCharge());
        sync(player, data);
        return true;
    }

    // ===================== Bateria de bolso =====================

    private static int cooldownTicks() {
        return LanternaConfig.POCKET_RECHARGE_COOLDOWN_SECONDS.get() * 20;
    }

    /** -1 sem bateria compatível no slot, 0 pronta, >0 segundos de espera. */
    private static int pocketStatus(ServerPlayer player, RingData data) {
        ItemStack battery = EquipmentHelper.battery(player);
        if (battery.isEmpty() || !com.lanterna.item.BatteryItems.corpsOf(battery).equals(data.corps())) return -1;
        long elapsed = player.level().getGameTime() - data.lastPocketRecharge();
        long remaining = cooldownTicks() - elapsed;
        return remaining <= 0 ? 0 : (int) ((remaining + 19) / 20);
    }

    /** Tecla R: recarrega usando a bateria do slot. */
    public static void pocketRecharge(ServerPlayer player) {
        RingData data = ModCapabilities.get(player).orElse(null);
        if (data == null || !data.hasRing()) return;

        if (data.corps().equals(com.lanterna.corps.BuiltinCorps.WHITE.id())) {
            player.displayClientMessage(Component.translatable("message.lanterna.white_never_drains"), true);
            return;
        }
        int status = pocketStatus(player, data);
        if (status < 0) {
            player.displayClientMessage(Component.translatable("message.lanterna.no_pocket_battery"), true);
            return;
        }
        if (status > 0) {
            player.displayClientMessage(Component.translatable("message.lanterna.pocket_cooldown", status), true);
            return;
        }

        if (data.rechargeAnim() >= 0) return; // já está recarregando

        // Começa a animação: o portal abre na cintura e a bateria sobe dele.
        // A carga entra quando a mão encosta na bateria (RechargeTimeline.CHARGE_AT).
        data.setRechargeAnim(0);
        data.setLastPocketRecharge(player.level().getGameTime());
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new RechargeAnimPacket(player.getId(), data.corps().toString(), data.color()));
    }

    /** Avança a animação de recarga (chamado todo tick). */
    private static void tickRecharge(ServerPlayer player, RingData data) {
        int t = data.rechargeAnim();
        if (t < 0) return;
        if (!data.hasRing()) {
            data.setRechargeAnim(-1);
            return;
        }
        t++;
        data.setRechargeAnim(t);
        if (t == RechargeTimeline.CHARGE_AT) {
            CorpsDefinition def = CorpsManager.get(data.corps());
            if (recharge(player, data, def)) playRechargeEffects(player, def);
        }
        if (t >= RechargeTimeline.TOTAL) data.setRechargeAnim(-1);
    }

    public static void playRechargeEffects(ServerPlayer player, CorpsDefinition def) {
        player.sendSystemMessage(Component.translatable("oath." + def.id().getNamespace() + "." + def.id().getPath())
                .withStyle(s -> s.withColor(def.color()).withItalic(true)));
        player.displayClientMessage(Component.translatable("message.lanterna.recharged")
                .withStyle(s -> s.withColor(def.color())), true);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0f, 1.0f);
        player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0f, 1.4f);
        player.serverLevel().sendParticles(new DustParticleOptions(PowerBatteryBlock.rgb(def.color()), 1.3f),
                player.getX(), player.getY() + 1.0, player.getZ(), 40, 0.5, 0.8, 0.5, 0.02);
    }

    // ===================== Tirar o anel (comandos) =====================

    public static ItemStack removeRing(ServerPlayer player) {
        RingData data = ModCapabilities.get(player).orElse(null);
        if (data == null || EquipmentHelper.ring(player).isEmpty()) return ItemStack.EMPTY;

        ItemStack ring = EquipmentHelper.take(player, RingData.RING_SLOT);
        data.unequip();
        applyFlightAbility(player, data);
        sync(player, data);
        return ring;
    }

    // ===================== Ligar / desligar o anel =====================

    /** Tecla G: liga ou desliga os poderes (a aura acende e apaga). */
    public static void togglePower(ServerPlayer player) {
        RingData data = ModCapabilities.get(player).orElse(null);
        if (data == null || !data.hasRing()) return;

        boolean enable = !data.powerActive();
        if (!enable && com.lanterna.necron.SagaNecron.noChamado(player)) {
            player.displayClientMessage(Component.translatable("necron.lanterna.anel_nao_obedece").withStyle(net.minecraft.ChatFormatting.DARK_PURPLE), true);
            return;
        }
        if (enable && data.charge() <= 0) {
            player.displayClientMessage(Component.translatable("message.lanterna.no_charge"), true);
            return;
        }
        data.setPowerActive(enable);
        applyFlightAbility(player, data);

        CorpsDefinition def = CorpsManager.get(data.corps());
        player.displayClientMessage(Component.translatable(enable ? "message.lanterna.power_on" : "message.lanterna.power_off")
                .withStyle(s -> s.withColor(def.color())), true);
        player.level().playSound(null, player.blockPosition(),
                enable ? SoundEvents.BEACON_POWER_SELECT : SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.8f, 1.4f);
        // (sem nuvem de pó: o uniforme escorrendo pelo corpo já mostra a transformação)
        sync(player, data);
        syncVisibleRing(player, data, false);
    }

    // ===================== Voo =====================

    /** 2.7.2: o Arauto com os poderes ligados (Alt+G) voa (V) e respira no espaço, mesmo sem anel e sem gastar carga. */
    public static boolean vooArauto(ServerPlayer p) {
        return com.lanterna.arauto.Arautos.tag(p).getBoolean("ativo") && com.lanterna.arauto.PoderesArauto.entidade(p) != null;
    }

    public static void toggleFlight(ServerPlayer player) {
        RingData data = ModCapabilities.get(player).orElse(null);
        if (data == null) return;
        boolean arauto = vooArauto(player);
        if (!data.hasRing() && !arauto) return;

        if (!arauto && !data.powerActive()) {
            player.displayClientMessage(Component.translatable("message.lanterna.power_needed"), true);
            return;
        }

        if (!arauto && !data.flightEnabled() && data.charge() <= 0) {
            player.displayClientMessage(Component.translatable("message.lanterna.no_charge"), true);
            return;
        }

        boolean enable = !data.flightEnabled();
        if (!enable && com.lanterna.necron.SagaNecron.noChamado(player)) {
            player.displayClientMessage(Component.translatable("necron.lanterna.anel_nao_obedece").withStyle(net.minecraft.ChatFormatting.DARK_PURPLE), true);
            return;
        }
        if (enable && com.lanterna.lore.entity.boss.Controle.semVoo(player)) {
            player.displayClientMessage(Component.translatable("boss.lanterna.controle.sem_voo"), true);
            return;
        }
        data.setFlightEnabled(enable);
        applyFlightAbility(player, data);

        player.displayClientMessage(Component.translatable(
                enable ? "message.lanterna.flight_on" : "message.lanterna.flight_off"), true);
        player.level().playSound(null, player.blockPosition(),
                enable ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE,
                SoundSource.PLAYERS, 0.6f, 1.6f);
        sync(player, data);
    }

    /** Liga ou desliga a permissão de voar sem estragar o modo criativo. */
    public static void applyFlightAbility(ServerPlayer player, RingData data) {
        Abilities abilities = player.getAbilities();
        boolean canFlyNaturally = player.isCreative() || player.isSpectator();
        boolean shouldFly = canFlyNaturally || (data.hasRing() && data.powerActive() && data.flightEnabled())
                || (data.flightEnabled() && vooArauto(player));

        if (abilities.mayfly != shouldFly) {
            abilities.mayfly = shouldFly;
            if (!shouldFly || !canFlyNaturally) abilities.flying = false;
            player.onUpdateAbilities();
        }
    }

    /** O cliente avisa que entrou/saiu da hiperpropulsão ou do piloto automático. */
    public static void setFlightMode(ServerPlayer player, boolean hyper, boolean autopilot) {
        RingData data = ModCapabilities.get(player).orElse(null);
        if (data == null) return;
        boolean canFly = (data.hasRing() && data.powerActive() || vooArauto(player)) && data.flightEnabled();
        boolean inSpace = player.level().dimension().equals(com.lanterna.space.SpaceBodies.SPACE);
        data.setFlightMode(canFly && hyper, canFly && autopilot);
        syncVisibleRing(player, data, false);
    }

    private static void tickFlight(ServerPlayer player, RingData data) {
        if (!data.flightEnabled()) return;
        if (data.autopilot()) abrirCaminho(player);

        // Outro mod ou troca de modo de jogo pode ter tirado a permissão de voo
        if (!player.getAbilities().mayfly) applyFlightAbility(player, data);

        // O voo é controlado pelo anel (cliente); aqui só zera a queda e cobra a carga
        player.fallDistance = 0;
        if (!player.onGround() && !player.isCreative() && !player.isSpectator()
                && data.nextFlightTick() % 20 == 0 && !homing(player) && data.hasRing() && !vooArauto(player)) {
            CorpsDefinition def = CorpsManager.get(data.corps());
            // Hiperpropulsão gasta o triplo
            setCharge(player, data, data.charge() - com.lanterna.tropa.Nivel.custoComDesconto(player, def.flightDrain() * (data.hyper() ? 3 : 1)));
            if (data.charge() <= 0) {
                data.setFlightEnabled(false);
                applyFlightAbility(player, data);
                player.displayClientMessage(Component.translatable("message.lanterna.charge_depleted"), true);
                player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE,
                        SoundSource.PLAYERS, 1.0f, 0.7f);
            }
        }
    }

    /**
     * Piloto automático: o anel abre caminho quebrando os blocos que estão na frente (teto de caverna, árvore, morro).
     * Não quebra baús e outros blocos com conteúdo, nem blocos inquebráveis, nem nas cidades e no Palácio dos
     * planetas da lore. A quebra passa pelas proteções (guildas, spawn) como se o jogador quebrasse.
     */
    private static void abrirCaminho(ServerPlayer player) {
        var level = player.serverLevel();
        if (level.dimension().equals(com.lanterna.space.SpaceBodies.SPACE) || player.isSpectator()) return;
        if (com.lanterna.lore.PlanetLore.byDimension(level.dimension()) != null
                && (Math.abs(player.getX()) < 220 && Math.abs(player.getZ()) < 220
                || player.blockPosition().distSqr(com.lanterna.cidade.Palacio.CENTRO) < 140 * 140)) return;
        net.minecraft.world.phys.Vec3 look = player.getLookAngle();
        net.minecraft.world.phys.AABB box = player.getBoundingBox().inflate(0.15);
        int quebrados = 0;
        for (double k = 0.6; k <= 2.4 && quebrados < 8; k += 0.9) {
            net.minecraft.world.phys.AABB b = box.move(look.scale(k));
            for (net.minecraft.core.BlockPos pos : net.minecraft.core.BlockPos.betweenClosed(
                    net.minecraft.util.Mth.floor(b.minX), net.minecraft.util.Mth.floor(b.minY), net.minecraft.util.Mth.floor(b.minZ),
                    net.minecraft.util.Mth.floor(b.maxX), net.minecraft.util.Mth.floor(b.maxY), net.minecraft.util.Mth.floor(b.maxZ))) {
                if (quebrados >= 8) break;
                var state = level.getBlockState(pos);
                if (state.isAir() || !state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty()) continue;
                if (state.getCollisionShape(level, pos).isEmpty() && !state.is(net.minecraft.tags.BlockTags.LEAVES)) continue;
                float dureza = state.getDestroySpeed(level, pos);
                if (dureza < 0 || dureza >= 50 || level.getBlockEntity(pos) != null) continue;
                com.lanterna.construct.Constructs.breakBlock(player, pos.immutable());
                quebrados++;
            }
        }
    }

    // ===================== Sincronização =====================

    public static void sync(ServerPlayer player, RingData data) {
        ModNetwork.sendTo(player, SyncRingDataPacket.from(data));
        data.clearDirty();
    }

    private RingPowers() {}
}
