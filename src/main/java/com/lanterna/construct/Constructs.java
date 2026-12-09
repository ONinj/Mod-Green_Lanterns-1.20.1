package com.lanterna.construct;

import com.lanterna.LanternaMod;
import com.lanterna.capability.ModCapabilities;
import com.lanterna.capability.RingData;
import com.lanterna.corps.BuiltinCorps;
import com.lanterna.mission.MissionManager;
import com.lanterna.power.EquipmentHelper;
import com.lanterna.power.RingPowers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.UUID;

/**
 * Os construtos no servidor: confere carga, afinidade e recarga, faz o construto acontecer,
 * gasta a carga e dá afinidade. Laser e picareta ficam ativos enquanto a tecla está apertada.
 *
 * Força = afinidade (1,0 a 2,0) × Tropa (Branco 1,5; Preto 1,35; as outras 1,0).
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Constructs {
    private static final Map<UUID, EnumMap<ConstructType, Long>> COOLDOWNS = new HashMap<>();
    private static final Map<UUID, Active> ACTIVE = new HashMap<>();
    private static final Map<UUID, ConstructEntity> SHIELDS = new HashMap<>();
    private static final Map<UUID, ConstructType> LAST_USED = new HashMap<>();

    private static final class Active {
        final ConstructType type;
        @Nullable ConstructEntity visual;
        /** 0.56.8: o feixe do segundo anel (sai da outra mão, na cor dele). */
        @Nullable ConstructEntity visual2;
        int ticks;
        @Nullable BlockPos mining;
        float progress;

        Active(ConstructType type) {
            this.type = type;
        }
    }

    // ===================== Força =====================

    public static float corpsPower(RingData ring) {
        return com.lanterna.combate.Supremos.dano(ring.corps(), null);
    }

    public static float power(ServerPlayer player, RingData ring) {
        return Affinity.power(Affinity.points(EquipmentHelper.ring(player))) * com.lanterna.combate.Supremos.dano(ring.corps(), player)
                * com.lanterna.tropa.Nivel.forca(player) * (1f + com.lanterna.construct.fonte.ArvoreDaLuz.bonusDano(player))
                * com.lanterna.vida.Emocoes.bonusForca(player, ring) // 0.53: aspectos fortalecidos no Anel da Vida
                * com.lanterna.morte.Necroforma.poder(player) // 0.58.2: na Forma do Necron
                * com.lanterna.emocao.Instabilidade.poder(player); // 0.59.1: frenesi e imersão na Bateria Central
    }

    public static int level(ServerPlayer player) {
        // 0.52: o anel da Vida já nasce com tudo liberado (os construtos mais fortes de todas as Tropas)
        if (com.lanterna.corps.BuiltinCorps.WHITE.id().equals(ModCapabilities.get(player).map(r -> r.hasRing() ? r.corps() : null).orElse(null))) return Affinity.MAX_LEVEL;
        return Affinity.level(Affinity.points(EquipmentHelper.ring(player)));
    }

    /** Último construto usado (o Vigia Partido copia). */
    @Nullable
    public static ConstructType lastUsed(UUID player) {
        return LAST_USED.get(player);
    }

    // ===================== Usar =====================

    public static void cast(ServerPlayer player, String id) {
        if (com.lanterna.lore.entity.boss.Controle.silenciado(player)) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("boss.lanterna.controle.sem_construto"), true);
            return;
        }
        if (com.lanterna.construct.oficina.MeusConstrutos.eMeu(id)) {
            com.lanterna.construct.oficina.MeusConstrutos.lancar(player, com.lanterna.construct.oficina.MeusConstrutos.slot(id));
            return;
        }
        ConstructType type = ConstructType.byId(id);
        RingData ring = ModCapabilities.get(player).orElse(null);
        if (type == null || ring == null || !ring.hasRing()) return;
        // 2.3.0: a Cidade de Luz (linha 2): em Aurora, um construto ergue a cidade inteira
        if (com.lanterna.parallax.LinhaMedo.construto(player)) return;
        if (type == ConstructType.ESCUDO) { // 0.50: o escudo é segurar o botão direito (com a mão vazia)
            player.displayClientMessage(Component.translatable("defesa.lanterna.dica"), true);
            return;
        }
        if (!ring.powerActive()) {
            player.displayClientMessage(Component.translatable("message.lanterna.power_needed"), true);
            return;
        }
        if (!type.disponivel(ring.corps(), ring.corrupcao() == 2, com.lanterna.vida.Emocoes.contexto(player))) return;
        if (!com.lanterna.construct.fonte.ArvoreDaLuz.liberado(player, type)) {
            player.displayClientMessage(Component.translatable("arvore.lanterna.bloqueado", type.displayName()), true);
            return;
        }
        // Pavor: o medo trava a vontade (o Amarelo é imune ao próprio medo)
        if (ModEfeitos.comPavor(player) && !ring.corps().getPath().equals("yellow")) {
            player.displayClientMessage(Component.translatable("message.lanterna.pavor_trava").withStyle(s -> s.withColor(0xFFD21E)), true);
            player.level().playSound(null, player.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1f, 1.2f);
            return;
        }
        int lvl = level(player);
        if (lvl < type.unlockLevel) {
            player.displayClientMessage(Component.translatable("message.lanterna.construct_locked", type.displayName(),
                    Affinity.levelName(type.unlockLevel)), true);
            return;
        }
        long now = player.level().getGameTime();
        EnumMap<ConstructType, Long> cds = COOLDOWNS.computeIfAbsent(player.getUUID(), k -> new EnumMap<>(ConstructType.class));
        if (cds.getOrDefault(type, 0L) > now) return;
        int cost = cost(type, lvl);
        if (ring.charge() < cost && !player.isCreative()) {
            player.displayClientMessage(Component.translatable("message.lanterna.no_charge"), true);
            return;
        }
        // Anel desconfiado às vezes hesita
        if (lvl == 0 && player.getRandom().nextInt(10) == 0) {
            player.displayClientMessage(Component.translatable("message.lanterna.construct_hesitates").withStyle(s -> s.withColor(ring.color())), true);
            cds.put(type, now + 20);
            return;
        }
        if (type.hold) {
            Active cur = ACTIVE.get(player.getUUID());
            if (cur != null && cur.type == type && cur.visual != null && cur.visual.isAlive()) return; // já está ligado
            release(player, null);
            Active a = new Active(type);
            ACTIVE.put(player.getUUID(), a);
            if (type == ConstructType.LASER) {
                // 0.56.8: com dois anéis, sai um feixe de cada mão (o do segundo anel só brilha; o dano fica no principal, um pouco maior)
                boolean duplo = !ring.segundo().isEmpty() && ring.segundoCor() != 0;
                a.visual = ConstructEntity.spawnBeam(player, ring.color(), 3.0f * power(player, ring) * (duplo ? 1.25f : 1f), 20 * 60 * 10);
                if (duplo) {
                    a.visual2 = ConstructEntity.spawnBeam(player, ring.segundoCor(), 0f, 20 * 60 * 10);
                    a.visual2.setPapel(1);
                }
                player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.8f);
            }
            if (type == ConstructType.NAPALM) {
                a.visual = ConstructEntity.spawnStream(player, ring.color(), 1.5f * power(player, ring), 20 * 60 * 10);
                player.level().playSound(null, player.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1f, 0.6f);
            }
        } else {
            boolean ok = perform(player, ring, type, lvl);
            if (!ok) return;
            if (!player.isCreative()) RingPowers.setCharge(player, ring, ring.charge() - com.lanterna.tropa.Nivel.custoComDesconto(player, cost));
            cds.put(type, now + Math.round(type.cooldown * com.lanterna.construct.fonte.ArvoreDaLuz.recarga(player)
                    * (type == ConstructType.NECROFORMA ? 1f : com.lanterna.morte.Necroforma.recarga(player))));
        }
        LAST_USED.put(player.getUUID(), type);
        com.lanterna.network.ModNetwork.CHANNEL.send(net.minecraftforge.network.PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new CastAnimPacket(player.getId(), type.id, ring.color()));
        Affinity.add(player, type.hold ? 1 : 3);
        MissionManager.onConstruct(player, type.id);
        com.lanterna.necron.Treino.construto(player, type);
        spark(player, ring.color());
    }

    public static void release(ServerPlayer player, @Nullable String id) {
        Active a = ACTIVE.get(player.getUUID());
        if (a == null || (id != null && !a.type.id.equals(id))) return;
        ACTIVE.remove(player.getUUID());
        if (a.visual != null) a.visual.discard();
        if (a.visual2 != null) a.visual2.discard();
        if (a.mining != null) player.level().destroyBlockProgress(player.getId(), a.mining, -1);
    }

    private static int cost(ConstructType type, int lvl) {
        return Math.max(1, Math.round(type.cost * (1f - 0.05f * lvl)));
    }

    private static boolean perform(ServerPlayer player, RingData ring, ConstructType type, int lvl) {
        ServerLevel level = player.serverLevel();
        float pow = power(player, ring);
        int color = ring.color();
        Vec3 look = player.getViewVector(1f);
        switch (type) {
            case PUNHO -> {
                ConstructEntity.spawnProjectile(player, ConstructEntity.Kind.FIST, look, 1.5, color, 10f * pow, 1f + 0.15f * lvl);
                level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1f, 0.6f);
            }
            case RAJADA -> {
                for (int i = 0; i < 3; i++) {
                    Vec3 dir = look.add((player.getRandom().nextDouble() - 0.5) * 0.08, (player.getRandom().nextDouble() - 0.5) * 0.08,
                            (player.getRandom().nextDouble() - 0.5) * 0.08);
                    ConstructEntity.spawnProjectile(player, ConstructEntity.Kind.BOLT, dir, 2.2 + i * 0.15, color, 4f * pow, 1f);
                }
                level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1.8f);
            }
            case MARTELO -> {
                Vec3 spot = groundAhead(player, 14);
                ConstructEntity.spawnHammer(player, spot, color, 18f * pow, 1f + 0.12f * lvl);
            }
            case LAMINA -> {
                ConstructEntity blades = ConstructEntity.create(player, ConstructEntity.Kind.BLADE, color, 70, 5f * pow, 1f + 0.08f * lvl);
                level.addFreshEntity(blades);
            }
            case ESCUDO -> {
                ConstructEntity old = SHIELDS.remove(player.getUUID());
                if (old != null) old.discard();
                ConstructEntity shield = ConstructEntity.create(player, ConstructEntity.Kind.SHIELD, color, 200 + 30 * lvl, 0, 1f + 0.1f * lvl);
                level.addFreshEntity(shield);
                SHIELDS.put(player.getUUID(), shield);
                level.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, 1.5f);
            }
            case PAREDE -> {
                return buildWall(player, color, lvl);
            }
            case PONTE -> {
                return buildBridge(player, color, lvl);
            }
            case JAULA -> {
                LivingEntity target = lookedEntity(player, 24);
                if (target == null) {
                    player.displayClientMessage(Component.translatable("message.lanterna.construct_no_target"), true);
                    return false;
                }
                cage(level, target, color, 120 + 30 * lvl, player);
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120 + 30 * lvl, 3));
            }
            case MAO -> {
                Entity target = lookedEntity(player, 24);
                if (target == null) {
                    // Sem alvo: puxa os itens que estão na mira
                    Vec3 end = player.getEyePosition().add(look.scale(20));
                    for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(player.getEyePosition(), end).inflate(2))) {
                        item.setPos(player.getX(), player.getY() + 0.5, player.getZ());
                    }
                    level.playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1f, 0.8f);
                    return true;
                }
                ConstructEntity hand = ConstructEntity.create(player, ConstructEntity.Kind.HAND, color, 80, 4f * pow, 1f + 0.1f * lvl);
                hand.setEnd(player.getEyePosition().add(look));
                hand.setTarget(target);
                level.addFreshEntity(hand);
            }
            case GANCHO -> {
                // 0.50: com alguém na mira (ou perto dela), a corrente agarra o alvo e o puxa até você
                LivingEntity preso = lookedEntity(player, 24 + 2 * lvl);
                if (preso != null && ConstructEntity.inimigo(player, preso)) {
                    ConstructEntity chain = ConstructEntity.create(player, ConstructEntity.Kind.GRAPPLE, color, 70, 0, 1f);
                    chain.setTarget(preso);
                    chain.setEnd(preso.position().add(0, preso.getBbHeight() * 0.5, 0));
                    level.addFreshEntity(chain);
                    level.playSound(null, player.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.2f, 0.9f);
                    if (preso instanceof ServerPlayer sp) com.lanterna.lore.entity.boss.Controle.derrubar(sp, 12, color, true);
                    return true;
                }
                Vec3 far = player.getEyePosition().add(look.scale(32 + 4 * lvl));
                BlockHitResult hit = level.clip(new ClipContext(player.getEyePosition(), far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
                if (hit.getType() == HitResult.Type.MISS) {
                    player.displayClientMessage(Component.translatable("message.lanterna.construct_no_target"), true);
                    return false;
                }
                ConstructEntity chain = ConstructEntity.create(player, ConstructEntity.Kind.GRAPPLE, color, 45, 0, 1f);
                chain.setEnd(hit.getLocation());
                level.addFreshEntity(chain);
                level.playSound(null, player.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1f, 1.2f);
            }
            // ---------------- Construtos das Tropas ----------------
            case ARIETE -> {
                ConstructEntity ram = ConstructEntity.spawnProjectile(player, ConstructEntity.Kind.RAM, look, 1.1, color, 14f * pow, 1.6f + 0.1f * lvl);
                ram.setLife(40);
                level.playSound(null, player.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.8f, 1.4f);
            }
            case PAVOR -> {
                double r = 9 + lvl;
                ConstructEntity wave = ConstructEntity.create(player, ConstructEntity.Kind.FEAR, color, 22, 0, (float) r);
                wave.setPos(player.getX(), player.getY() + 0.1, player.getZ());
                level.addFreshEntity(wave);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(r, 4, r),
                        x -> ConstructEntity.inimigo(player, x) && x.distanceTo(player) <= r)) {
                    com.lanterna.combate.Equilibrio.ferirComPoder(e, player.damageSources().playerAttack(player), 6f * pow);
                    int dur = 20 * (8 + lvl);
                    e.addEffect(new MobEffectInstance(ModEfeitos.PAVOR.get(), dur, 0, false, false, true));
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
                    if (e instanceof net.minecraft.world.entity.player.Player) e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0));
                }
                ConstructEntity.ferirNaves(player, level, player.getBoundingBox().inflate(r, 4, r), 6f * pow);
                level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_ROAR, SoundSource.PLAYERS, 1.2f, 1.3f);
            }
            case ESPERANCA -> {
                double r = 10;
                ConstructEntity nova = ConstructEntity.create(player, ConstructEntity.Kind.NOVA, color, 26, 0, (float) r);
                nova.setPos(player.getX(), player.getY() + 1, player.getZ());
                level.addFreshEntity(nova);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(r), x -> x.distanceTo(player) <= r)) {
                    if (!ConstructEntity.inimigo(player, e)) {
                        e.heal(8 + 2 * lvl);
                        e.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160, 1));
                        e.removeEffect(ModEfeitos.PAVOR.get());
                    } else if (e.isInvertedHealAndHarm() || e instanceof com.lanterna.especies.LanternaEntity l && l.tropa() == com.lanterna.corps.BuiltinCorps.BLACK) {
                        com.lanterna.combate.Equilibrio.ferirComPoder(e, player.damageSources().playerAttack(player), 8f * pow);
                    }
                }
                level.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.4f, 1.6f);
                level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.4f, 1.8f);
            }
            case CRISTAL -> {
                LivingEntity target = lookedEntity(player, 24);
                if (target == null) {
                    player.displayClientMessage(Component.translatable("message.lanterna.construct_no_target"), true);
                    return false;
                }
                ConstructEntity c = ConstructEntity.create(player, ConstructEntity.Kind.CRYSTAL, color, 100 + 10 * lvl, 2f * pow, 1f);
                c.setTarget(target);
                c.setPos(target.getX(), target.getY(), target.getZ());
                level.addFreshEntity(c);
                level.playSound(null, target.blockPosition(), SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.PLAYERS, 1.4f, 0.8f);
            }
            case TELEPORTE -> {
                Vec3 eye = player.getEyePosition();
                Vec3 far = eye.add(look.scale(24 + 2 * lvl));
                BlockHitResult hit = level.clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
                Vec3 dest = hit.getType() == HitResult.Type.MISS ? far : hit.getLocation().subtract(look.scale(0.8));
                ConstructEntity from = ConstructEntity.create(player, ConstructEntity.Kind.NOVA, color, 14, 0, 2f);
                from.setPos(player.getX(), player.getY() + 1, player.getZ());
                level.addFreshEntity(from);
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY() + 1, player.getZ(), 40, 0.4, 0.8, 0.4, 0.2);
                player.teleportTo(dest.x, dest.y, dest.z);
                player.fallDistance = 0;
                ConstructEntity to = ConstructEntity.create(player, ConstructEntity.Kind.NOVA, color, 18, 0, 4f);
                to.setPos(dest.x, dest.y + 1, dest.z);
                level.addFreshEntity(to);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(4), x -> ConstructEntity.inimigo(player, x))) {
                    // Compaixão: sentem a dor que causaram
                    e.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 120, 0));
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 1));
                    com.lanterna.combate.Equilibrio.ferirComPoder(e, player.damageSources().playerAttack(player), 4f * pow);
                }
                level.playSound(null, dest.x, dest.y, dest.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1f, 1.4f);
            }
            case AVAREZA -> {
                List<LivingEntity> alvos = level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(12), x -> ConstructEntity.inimigo(player, x));
                alvos.sort(java.util.Comparator.comparingDouble(x -> x.distanceToSqr(player)));
                if (alvos.isEmpty()) {
                    player.displayClientMessage(Component.translatable("message.lanterna.construct_no_target"), true);
                    return false;
                }
                for (int i = 0; i < Math.min(4, alvos.size()); i++) {
                    ConstructEntity t = ConstructEntity.create(player, ConstructEntity.Kind.TENDRIL, color, 50, 4f * pow, 1f);
                    t.setTarget(alvos.get(i));
                    t.setEnd(alvos.get(i).position());
                    level.addFreshEntity(t);
                }
                level.playSound(null, player.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 1f, 0.8f);
            }
            case CEIFA -> {
                Vec3 spot = groundAhead(player, 20);
                ConstructEntity hands = ConstructEntity.create(player, ConstructEntity.Kind.DEADHANDS, color, 100 + 10 * lvl, 3f * pow, 1f);
                hands.setPos(spot.x, spot.y, spot.z);
                hands.setEnd(spot);
                level.addFreshEntity(hands);
                level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.WITHER_AMBIENT, SoundSource.PLAYERS, 1.2f, 0.6f);
            }
            case FAREJAR -> farejar(player, level, color, lvl);
            case NECROFORMA -> {
                if (com.lanterna.morte.Necroforma.ativa(player)) {
                    com.lanterna.morte.Necroforma.encerrar(player);   // usar de novo: volta à forma de antes
                    return false;
                }
                if (com.lanterna.necron.Fases.barrarForma(player)) return false;
                if (!com.lanterna.morte.Necroforma.ativar(player, pow)) return false;
            }
            case DRENAR -> {
                LivingEntity target = lookedEntity(player, 20);
                if (target == null) {
                    player.displayClientMessage(Component.translatable("message.lanterna.construct_no_target"), true);
                    return false;
                }
                float d = (6f + lvl) * pow;
                com.lanterna.combate.Equilibrio.ferirComPoder(target, player.damageSources().playerAttack(player), d);
                player.heal(d * 0.5f);
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
                Vec3 de = target.position().add(0, target.getBbHeight() * 0.6, 0), ate = player.position().add(0, 1.2, 0);
                for (int i = 0; i <= 24; i++) {
                    Vec3 q = de.lerp(ate, i / 24.0);
                    level.sendParticles(new DustParticleOptions(new Vector3f(0.55f, 0.05f, 0.1f), 1.3f), q.x, q.y + Math.sin(i * 0.6) * 0.25, q.z, 1, 0.05, 0.05, 0.05, 0);
                }
                level.playSound(null, target.blockPosition(), SoundEvents.WITHER_HURT, SoundSource.PLAYERS, 0.8f, 0.7f);
            }
            case MORTALHA -> {
                Vec3 spot = groundAhead(player, 24);
                double r = 5 + 0.5 * lvl;
                for (int i = 0; i < 90; i++) {
                    double a = player.getRandom().nextDouble() * Math.PI * 2, d = Math.sqrt(player.getRandom().nextDouble()) * r;
                    level.sendParticles(ParticleTypes.SQUID_INK, spot.x + Math.cos(a) * d, spot.y + 0.3 + player.getRandom().nextDouble() * 2.5, spot.z + Math.sin(a) * d, 1, 0, 0.02, 0, 0.01);
                }
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(spot, spot).inflate(r, 3, r), x -> x != player && ConstructEntity.inimigo(player, x))) {
                    e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100 + 20 * lvl, 0));
                    e.addEffect(new MobEffectInstance(MobEffects.WITHER, 100 + 20 * lvl, 1));
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100 + 20 * lvl, 2));
                    if (e instanceof ServerPlayer sp) com.lanterna.lore.entity.boss.Controle.silenciar(sp, 40, color);
                }
                level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.SOUL_ESCAPE, SoundSource.PLAYERS, 1.5f, 0.6f);
            }
            case TUMULO -> {
                LivingEntity target = lookedEntity(player, 24);
                if (target == null) {
                    player.displayClientMessage(Component.translatable("message.lanterna.construct_no_target"), true);
                    return false;
                }
                cage(level, target, color, 100 + 20 * lvl, player);
                target.addEffect(new MobEffectInstance(MobEffects.WITHER, 100 + 20 * lvl, 1));
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100 + 20 * lvl, 4));
                level.playSound(null, target.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.5f, 1.4f);
            }
            case RASTRO_MOGO -> com.lanterna.mogo.MogoRastro.usar(player, color);
            case PURIFICAR -> {
                return com.lanterna.morte.PurificacaoBranca.comecar(player);
            }
            case VIDA -> {
                double r = 12;
                ConstructEntity nova = ConstructEntity.create(player, ConstructEntity.Kind.NOVA, color, 30, 0, (float) r);
                nova.setPos(player.getX(), player.getY() + 1, player.getZ());
                level.addFreshEntity(nova);
                ConstructEntity.ferirNaves(player, level, player.getBoundingBox().inflate(r), 10f * pow);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(r), x -> x.distanceTo(player) <= r)) {
                    if (!ConstructEntity.inimigo(player, e)) {
                        e.heal(12);
                        e.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 400, 1));
                        for (var ef : new java.util.ArrayList<>(e.getActiveEffects()))
                            if (ef.getEffect().getCategory() == net.minecraft.world.effect.MobEffectCategory.HARMFUL) e.removeEffect(ef.getEffect());
                    } else {
                        boolean morto = e.isInvertedHealAndHarm() || e instanceof com.lanterna.especies.LanternaEntity l && l.tropa() == com.lanterna.corps.BuiltinCorps.BLACK;
                        com.lanterna.combate.Equilibrio.ferirComPoder(e, player.damageSources().playerAttack(player), (morto ? 20f : 10f) * pow);
                        Vec3 push = e.position().subtract(player.position()).normalize();
                        e.push(push.x * 1.5, 0.5, push.z * 1.5);
                        e.hurtMarked = true;
                    }
                }
                level.playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1f, 1.2f);
            }
            default -> {
                // os 70 construtos da Árvore da Luz
                if (type.arvore) return com.lanterna.construct.fonte.ConstrutosFonte.perform(player, type, pow, color);
                return false;
            }
        }
        return true;
    }

    /**
     * Farejar (Tropa da Morte): sente quem carrega um anel. No mesmo mundo, até 400 blocos: cada portador (jogador ou
     * Lanterna) deixa um rastro de fumaça até ele e aparece na lista com direção e distância; os mais perto (64 blocos)
     * ficam brilhando por alguns segundos. Jogadores com anel em outros mundos aparecem só pelo nome do mundo.
     */
    private static void farejar(ServerPlayer player, ServerLevel level, int color, int lvl) {
        double alcance = 400;
        java.util.List<LivingEntity> achados = new java.util.ArrayList<>();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(alcance, 256, alcance), x -> x != player && x.isAlive())) {
            boolean anel = e instanceof Player p ? ModCapabilities.get(p).map(RingData::hasRing).orElse(false) && !p.isSpectator()
                    : e instanceof com.lanterna.especies.LanternaEntity le && le.tropa() != null;
            if (anel) achados.add(e);
        }
        achados.sort(java.util.Comparator.comparingDouble(player::distanceToSqr));
        player.sendSystemMessage(Component.translatable("construct.lanterna.farejar.titulo", achados.size()).withStyle(st -> st.withColor(color).withBold(true)));
        int n = 0;
        for (LivingEntity e : achados) {
            Vec3 d = e.position().subtract(player.position());
            if (n < 8) {
                player.sendSystemMessage(Component.literal(" • ").append(e.getDisplayName()).append(Component.literal(" — " + Math.round(d.length()) + " m, "))
                        .append(Component.translatable("construct.lanterna.farejar." + direcao(d))).withStyle(st -> st.withColor(0xB0B0B0)));
                // rastro de fumaça na direção
                Vec3 dir = d.normalize();
                for (int i = 2; i < 18; i++) {
                    Vec3 q = player.position().add(0, 1.2, 0).add(dir.scale(i));
                    level.sendParticles(player, ParticleTypes.SMOKE, true, q.x, q.y, q.z, 2, 0.05, 0.05, 0.05, 0);
                }
            }
            if (d.length() < 64 + 16 * lvl) e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200 + 40 * lvl, 0, false, false));
            n++;
        }
        // jogadores com anel em outros mundos
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            if (p.level() == level || p.isSpectator() || !ModCapabilities.get(p).map(RingData::hasRing).orElse(false)) continue;
            player.sendSystemMessage(Component.literal(" • ").append(p.getDisplayName())
                    .append(Component.translatable("construct.lanterna.farejar.longe", p.level().dimension().location().getPath())).withStyle(st -> st.withColor(0x808080)));
        }
        level.playSound(null, player.blockPosition(), SoundEvents.WOLF_SHAKE, SoundSource.PLAYERS, 1f, 0.5f);
        level.playSound(null, player.blockPosition(), SoundEvents.SOUL_ESCAPE, SoundSource.PLAYERS, 1.2f, 0.7f);
    }

    private static String direcao(Vec3 d) {
        if (Math.abs(d.y) > Math.max(Math.abs(d.x), Math.abs(d.z)) * 1.5) return d.y > 0 ? "acima" : "abaixo";
        double ang = Math.toDegrees(Math.atan2(d.x, -d.z));   // 0 = norte (-z)
        String[] r = {"n", "ne", "l", "se", "s", "so", "o", "no"};
        return r[(int) Math.floorMod(Math.round(ang / 45.0), 8)];
    }

    // ===================== Construtos de blocos =====================

    private static boolean buildWall(ServerPlayer player, int color, int lvl) {
        ServerLevel level = player.serverLevel();
        Direction facing = player.getDirection();
        BlockPos center = player.blockPosition().relative(facing, 3);
        int half = 2 + lvl / 2;
        int height = 4 + lvl / 2;
        Direction side = facing.getClockWise();
        int placed = 0;
        int life = 20 * (20 + 4 * lvl);
        // o fio do anel encaixa no meio da parede e ela se forma a partir dali
        Vec3 encaixe = Vec3.atCenterOf(center).add(0, Math.min(1.5, height / 2.0 - 0.5), 0);
        int maior = 0;
        for (int w = -half; w <= half; w++) {
            BlockPos column = center.relative(side, w);
            // Acompanha o chão
            int y = column.getY();
            while (y > column.getY() - 3 && level.getBlockState(new BlockPos(column.getX(), y - 1, column.getZ())).isAir()) y--;
            for (int h = 0; h < height; h++) {
                BlockPos p = new BlockPos(column.getX(), y + h, column.getZ());
                int at = atraso(encaixe, p);
                if (ConstructBlock.place(level, p, color, life, at)) { placed++; maior = Math.max(maior, at); }
            }
        }
        if (placed > 0) {
            fio(player, color, encaixe, maior + ConstructBlock.FORMA + 8);
            level.playSound(null, center, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2f, 1.2f);
        }
        return placed > 0;
    }

    private static boolean buildBridge(ServerPlayer player, int color, int lvl) {
        ServerLevel level = player.serverLevel();
        Vec3 dir = player.getViewVector(1f);
        Vec3 flat = new Vec3(dir.x, 0, dir.z);
        if (flat.lengthSqr() < 1e-3) return false;
        flat = flat.normalize();
        Vec3 side = new Vec3(-flat.z, 0, flat.x);
        // Sobe ou desce um pouco conforme você olha
        double slope = Math.max(-0.5, Math.min(0.5, dir.y));
        int len = 20 + 4 * lvl;
        int life = 20 * (30 + 6 * lvl);
        int placed = 0;
        Vec3 start = player.position().add(0, -1, 0);
        Vec3 encaixe = start.add(flat.scale(1.5)).add(0, 0.5, 0);
        int maior = 0;
        for (int i = 1; i <= len; i++) {
            Vec3 p = start.add(flat.scale(i)).add(0, slope * i, 0);
            for (int w = -1; w <= 1; w++) {
                BlockPos q = BlockPos.containing(p.add(side.scale(w)));
                int at = 3 + i;   // a ponte corre para a frente, um bloco por tick
                if (ConstructBlock.place(level, q, color, life, at)) { placed++; maior = Math.max(maior, at); }
            }
        }
        if (placed > 0) fio(player, color, encaixe, maior + ConstructBlock.FORMA + 6);
        if (placed > 0) level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2f, 1.0f);
        return placed > 0;
    }

    private static void cage(ServerLevel level, LivingEntity target, int color, int life) {
        cage(level, target, color, life, null);
    }

    private static void cage(ServerLevel level, LivingEntity target, int color, int life, @Nullable LivingEntity cagedBy) {
        AABB box = target.getBoundingBox();
        int x0 = (int) Math.floor(box.minX) - 1, x1 = (int) Math.floor(box.maxX) + 1;
        int y0 = (int) Math.floor(box.minY) - 1, y1 = (int) Math.floor(box.maxY) + 1;
        int z0 = (int) Math.floor(box.minZ) - 1, z1 = (int) Math.floor(box.maxZ) + 1;
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    // 0.50: jaula fechada de verdade: toda a casca, com blocos de grade (barras finas)
                    boolean shell = x == x0 || x == x1 || y == y0 || y == y1 || z == z0 || z == z1;
                    if (shell) ConstructBlock.place(level, new BlockPos(x, y, z), color, life, 3 + (y - y0) * 2 + level.random.nextInt(3), true);
                }
            }
        }
        // jaula: o fio vai até o topo dela
        if (cagedBy instanceof ServerPlayer sp) fio(sp, color, new Vec3((x0 + x1 + 1) / 2.0, y1 + 0.5, (z0 + z1 + 1) / 2.0), (y1 - y0) * 2 + 3 + ConstructBlock.FORMA + 8);
        level.playSound(null, target.blockPosition(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.PLAYERS, 1.2f, 0.7f);
    }

    // ===================== Tick (laser e picareta) =====================

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        Active a = ACTIVE.get(player.getUUID());
        if (a == null) return;
        RingData ring = ModCapabilities.get(player).orElse(null);
        if (ring == null || !ring.hasRing() || !ring.powerActive() || (ring.charge() <= 0 && !player.isCreative())) {
            release(player, null);
            return;
        }
        a.ticks++;
        if (!player.isCreative()) RingPowers.setCharge(player, ring, ring.charge() - com.lanterna.tropa.Nivel.custoComDesconto(player, cost(a.type, level(player))));
        if (a.ticks % 40 == 0) Affinity.add(player, 1);
        if (a.type == ConstructType.PICARETA) mine(player, ring, a);
        if (a.type == ConstructType.BROCA) drill(player, ring, a);
        if (a.ticks > 20 * 60 * 5) release(player, null);
    }

    /**
     * Broca: mais lenta para começar, mas abre um túnel inteiro de uma vez (3x3 com 2 de fundo; 5x5 no nível 4+)
     * e não pega blocos duros demais (obsidiana em diante).
     */
    private static void drill(ServerPlayer player, RingData ring, Active a) {
        ServerLevel level = player.serverLevel();
        Vec3 far = player.getEyePosition().add(player.getViewVector(1f).scale(4.5));
        BlockHitResult hit = level.clip(new ClipContext(player.getEyePosition(), far, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (a.visual == null || !a.visual.isAlive()) {
            a.visual = ConstructEntity.create(player, ConstructEntity.Kind.DRILL, ring.color(), 20 * 60 * 10, 0, 1f);
            level.addFreshEntity(a.visual);
            level.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.7f, 1.4f);
        }
        if (a.ticks % 6 == 0) level.playSound(null, player.blockPosition(), SoundEvents.BEE_LOOP_AGGRESSIVE, SoundSource.PLAYERS, 0.35f, 0.5f);
        if (hit.getType() != HitResult.Type.BLOCK) {
            a.visual.setEnd(far);
            if (a.mining != null) level.destroyBlockProgress(player.getId(), a.mining, -1);
            a.mining = null;
            return;
        }
        BlockPos pos = hit.getBlockPos();
        a.visual.setEnd(hit.getLocation());
        BlockState state = level.getBlockState(pos);
        float hardness = state.getDestroySpeed(level, pos);
        if (state.isAir() || hardness < 0 || hardness > 40) return;
        if (!pos.equals(a.mining)) {
            if (a.mining != null) level.destroyBlockProgress(player.getId(), a.mining, -1);
            a.mining = pos;
            a.progress = 0;
        }
        int lvl = level(player);
        a.progress += (0.16f + 0.06f * lvl) / Math.max(0.6f, hardness * 0.3f);
        level.destroyBlockProgress(player.getId(), pos, (int) Math.min(9, a.progress * 10));
        if (a.ticks % 3 == 0) {
            level.playSound(null, pos, state.getSoundType().getHitSound(), SoundSource.BLOCKS, 0.8f, 0.7f);
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, state),
                    hit.getLocation().x, hit.getLocation().y, hit.getLocation().z, 2, 0.2, 0.2, 0.2, 0.05);
        }
        if (a.progress < 1f) return;
        a.progress = 0;
        level.destroyBlockProgress(player.getId(), pos, -1);
        Direction face = hit.getDirection();
        int raio = lvl >= 4 ? 2 : 1;
        int fundo = 2;
        int quebrados = 0;
        for (int d = 0; d < fundo; d++) {
            BlockPos base = pos.relative(face.getOpposite(), d);
            for (int u = -raio; u <= raio; u++) {
                for (int v = -raio; v <= raio; v++) {
                    BlockPos p = switch (face.getAxis()) {
                        case X -> base.offset(0, u, v);
                        case Y -> base.offset(u, 0, v);
                        case Z -> base.offset(u, v, 0);
                    };
                    BlockState s2 = level.getBlockState(p);
                    float h = s2.getDestroySpeed(level, p);
                    if (s2.isAir() || h < 0 || h > 40 || s2.is(ConstructRegistry.CONSTRUCT_BLOCK.get())) continue;
                    breakBlock(player, p);
                    quebrados++;
                }
            }
        }
        if (!player.isCreative()) RingPowers.setCharge(player, ring, ring.charge() - Math.max(2, quebrados / 3));
        level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 0.35f, 1.6f);
        a.mining = null;
    }

    /**
     * O fio de luz que sai do anel e "encaixa" no construto que está se formando (parede, ponte, jaula). Dura o
     * tempo da formação e mais um pouco.
     */
    private static void fio(ServerPlayer player, int color, Vec3 alvo, int dura) {
        ConstructEntity f = ConstructEntity.create(player, ConstructEntity.Kind.FIO, color, dura, 0, 1f);
        f.setPos(alvo.x, alvo.y, alvo.z);
        f.setEnd(alvo);
        player.level().addFreshEntity(f);
    }

    /** Atraso (ticks) para um bloco do construto começar a se formar: os mais perto do ponto de encaixe primeiro. */
    private static int atraso(Vec3 encaixe, BlockPos p) {
        return (int) Math.round(Vec3.atCenterOf(p).distanceTo(encaixe) * 1.1) + 2;
    }

    private static void mine(ServerPlayer player, RingData ring, Active a) {
        ServerLevel level = player.serverLevel();
        Vec3 far = player.getEyePosition().add(player.getViewVector(1f).scale(6));
        BlockHitResult hit = level.clip(new ClipContext(player.getEyePosition(), far, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (a.visual == null || !a.visual.isAlive()) {
            a.visual = ConstructEntity.create(player, ConstructEntity.Kind.PICKAXE, ring.color(), 20 * 60 * 10, 0, 1f);
            level.addFreshEntity(a.visual);
        }
        if (hit.getType() != HitResult.Type.BLOCK) {
            a.visual.setEnd(far);
            return;
        }
        BlockPos pos = hit.getBlockPos();
        a.visual.setEnd(Vec3.atCenterOf(pos));
        BlockState state = level.getBlockState(pos);
        float hardness = state.getDestroySpeed(level, pos);
        if (state.isAir() || hardness < 0 || hardness > 60) return;
        if (!pos.equals(a.mining)) {
            if (a.mining != null) level.destroyBlockProgress(player.getId(), a.mining, -1);
            a.mining = pos;
            a.progress = 0;
        }
        int lvl = level(player);
        a.progress += (0.35f + 0.12f * lvl) / Math.max(0.6f, hardness * 0.35f);
        level.destroyBlockProgress(player.getId(), pos, (int) Math.min(9, a.progress * 10));
        if (a.ticks % 4 == 0) level.playSound(null, pos, state.getSoundType().getHitSound(), SoundSource.BLOCKS, 0.6f, 1.2f);
        if (a.progress >= 1f) {
            a.progress = 0;
            level.destroyBlockProgress(player.getId(), pos, -1);
            breakBlock(player, pos);
            // Nível 3+: abre um buraco 3x3
            if (lvl >= 3) {
                Direction face = hit.getDirection();
                for (int u = -1; u <= 1; u++) {
                    for (int v = -1; v <= 1; v++) {
                        if (u == 0 && v == 0) continue;
                        BlockPos p = switch (face.getAxis()) {
                            case X -> pos.offset(0, u, v);
                            case Y -> pos.offset(u, 0, v);
                            case Z -> pos.offset(u, v, 0);
                        };
                        BlockState s = level.getBlockState(p);
                        float h = s.getDestroySpeed(level, p);
                        if (!s.isAir() && h >= 0 && h <= 60) breakBlock(player, p);
                    }
                }
            }
            if (!player.isCreative()) RingPowers.setCharge(player, ring, ring.charge() - 2);
            a.mining = null;
        }
    }

    /** Quebra como se fosse uma picareta de netherite (os minérios caem certinho). */
    public static void breakBlock(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        BlockState state = level.getBlockState(pos);
        if (state.is(ConstructRegistry.CONSTRUCT_BLOCK.get())) return;
        int exp = ForgeHooks.onBlockBreakEvent(level, player.gameMode.getGameModeForPlayer(), player, pos);
        if (exp < 0) return;
        BlockEntity be = level.getBlockEntity(pos);
        ItemStack tool = new ItemStack(Items.NETHERITE_PICKAXE);
        if (!player.isCreative()) Block.dropResources(state, level, pos, be, player, tool);
        level.destroyBlock(pos, false, player);
        if (exp > 0) state.getBlock().popExperience(level, pos, exp);
    }

    // ===================== Escudo =====================

    /**
     * 0.50: a defesa do botão direito (como num jogo de luta). Segurando, o escudo do anel fica em volta do jogador:
     * todo golpe vira gasto de carga (3 de carga por ponto de dano) e manter o escudo gasta um pouco por segundo.
     * Soltou, o escudo some. Sem carga, ele quebra e só volta depois de um instante.
     */
    public static void defesa(ServerPlayer player, boolean ligar) {
        ConstructEntity atual = SHIELDS.get(player.getUUID());
        if (!ligar) {
            if (atual != null) {
                atual.discard();
                SHIELDS.remove(player.getUUID());
                player.getPersistentData().putLong(DEFESA_SOLTOU, player.level().getGameTime());
            }
            return;
        }
        if (atual != null && atual.isAlive()) return;
        RingData ring = ModCapabilities.get(player).orElse(null);
        if (ring == null || !ring.hasRing() || !ring.powerActive()) return;
        if (com.lanterna.lore.entity.boss.Controle.silenciado(player)) return;
        long agora = player.level().getGameTime();
        if (agora - player.getPersistentData().getLong(DEFESA_SOLTOU) < DEFESA_RECARGA - 2) return; // 0.50.1: 1,5 s entre uma defesa e outra
        if (agora < player.getPersistentData().getLong(DEFESA_QUEBROU)) {
            player.displayClientMessage(Component.translatable("defesa.lanterna.quebrado"), true);
            return;
        }
        int custo = 6;
        if (ring.charge() < custo && !player.isCreative()) {
            player.displayClientMessage(Component.translatable("message.lanterna.no_charge"), true);
            return;
        }
        if (!player.isCreative()) RingPowers.setCharge(player, ring, ring.charge() - custo);
        int lvl = level(player);
        ConstructEntity shield = ConstructEntity.create(player, ConstructEntity.Kind.SHIELD, ring.color(), 20 * 60 * 10, 0, 1f + 0.1f * lvl);
        player.serverLevel().addFreshEntity(shield);
        SHIELDS.put(player.getUUID(), shield);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.7f, 1.7f);
    }

    public static boolean defendendo(ServerPlayer player) {
        ConstructEntity s = SHIELDS.get(player.getUUID());
        return s != null && s.isAlive();
    }

    private static final String DEFESA_SOLTOU = "lanterna_defesa_soltou", DEFESA_QUEBROU = "lanterna_defesa_quebrou";
    /** 0.50.1: recarga da defesa depois de soltar (1,5 s), para ninguém ficar "piscando" o escudo. */
    public static final int DEFESA_RECARGA = 30;

    /** Manter a defesa: 1 de carga por segundo; anel desligado ou sem carga, ela cai. */
    @SubscribeEvent
    public static void manterDefesa(net.minecraftforge.event.TickEvent.PlayerTickEvent e) {
        if (e.phase != net.minecraftforge.event.TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        ConstructEntity s = SHIELDS.get(p.getUUID());
        if (s == null) return;
        RingData ring = ModCapabilities.get(p).orElse(null);
        if (!s.isAlive() || ring == null || !ring.hasRing() || !ring.powerActive() || !p.isAlive()) {
            s.discard();
            SHIELDS.remove(p.getUUID());
            return;
        }
        if (p.tickCount % 20 == 0 && !p.isCreative()) {
            RingPowers.setCharge(p, ring, ring.charge() - 1);
            if (ring.charge() <= 0) quebrar(p, s);
        }
    }

    private static void quebrar(ServerPlayer p, ConstructEntity s) {
        s.discard();
        SHIELDS.remove(p.getUUID());
        p.getPersistentData().putLong(DEFESA_QUEBROU, p.level().getGameTime() + 40);
        p.level().playSound(null, p.blockPosition(), SoundEvents.SHIELD_BREAK, SoundSource.PLAYERS, 1f, 0.8f);
        p.displayClientMessage(Component.translatable("defesa.lanterna.quebrou"), true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onAttacked(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ConstructEntity shield = SHIELDS.get(player.getUUID());
        if (shield == null) return;
        if (!shield.isAlive()) {
            SHIELDS.remove(player.getUUID());
            return;
        }
        if (event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)
                || event.getSource().is(net.minecraft.tags.DamageTypeTags.IS_FALL)) return;
        RingData ring = ModCapabilities.get(player).orElse(null);
        if (ring == null) return;
        event.setCanceled(true);
        int drain = Math.max(1, Math.round(event.getAmount() * 3));
        RingPowers.setCharge(player, ring, ring.charge() - drain);
        ServerLevel level = player.serverLevel();
        int c = ring.color();
        level.sendParticles(new DustParticleOptions(new Vector3f(((c >> 16) & 0xFF) / 255f, ((c >> 8) & 0xFF) / 255f, (c & 0xFF) / 255f), 1.5f),
                player.getX(), player.getY() + 1, player.getZ(), 20, 0.8, 0.9, 0.8, 0);
        level.playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.8f, 1.4f);
        if (ring.charge() <= 0) quebrar(player, shield);
    }

    // ===================== Ajudantes =====================

    private static Vec3 groundAhead(ServerPlayer player, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 far = eye.add(player.getViewVector(1f).scale(range));
        LivingEntity target = lookedEntity(player, range);
        if (target != null) return target.position();
        BlockHitResult hit = player.level().clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 spot = hit.getType() == HitResult.Type.MISS ? far : hit.getLocation();
        // Desce até o chão
        BlockPos p = BlockPos.containing(spot);
        for (int i = 0; i < 12 && player.level().getBlockState(p.below()).isAir(); i++) p = p.below();
        return new Vec3(spot.x, p.getY(), spot.z);
    }

    @Nullable
    public static LivingEntity lookedEntity(ServerPlayer player, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1f);
        Vec3 far = eye.add(look.scale(range));
        BlockHitResult block = player.level().clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (block.getType() != HitResult.Type.MISS) far = block.getLocation();
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (LivingEntity e : player.level().getEntitiesOfClass(LivingEntity.class, new AABB(eye, far).inflate(2.5),
                e -> e != player && e.isAlive() && !e.isSpectator())) {
            var clip = com.lanterna.combate.Mira.clip(e, eye, far, 0.5);
            if (clip.isPresent() && clip.get().distanceToSqr(eye) < bestD) {
                bestD = clip.get().distanceToSqr(eye);
                best = e;
            }
        }
        return best != null ? best : alvoPerto(player, range);
    }

    /**
     * 0.50: jaulas, correntes, cristais e afins não erram mais quando há alguém perto: sem ninguém exatamente na mira,
     * pega o inimigo mais perto da mira (num cone de ~30°) e, se não houver, o mais perto em 10 blocos.
     */
    @Nullable
    public static LivingEntity alvoPerto(ServerPlayer player, double range) {
        Vec3 eye = player.getEyePosition(), look = player.getViewVector(1f);
        LivingEntity best = null, perto = null;
        double nota = Double.MAX_VALUE, pd = 10 * 10;
        for (LivingEntity e : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range),
                x -> ConstructEntity.inimigo(player, x) && player.hasLineOfSight(x))) {
            boolean forte = e instanceof net.minecraft.world.entity.player.Player || e instanceof net.minecraft.world.entity.monster.Enemy
                    || e instanceof com.lanterna.especies.LanternaEntity || e instanceof com.lanterna.lore.entity.boss.LoreBoss
                    || (e instanceof net.minecraft.world.entity.Mob m && m.getTarget() == player);
            if (!forte) continue;
            Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye);
            double d = to.length();
            if (d > range || d < 0.3) continue;
            double cos = to.normalize().dot(look);
            if (cos > 0.86 && d * (2 - cos) < nota) { nota = d * (2 - cos); best = e; }
            if (e.distanceToSqr(player) < pd) { pd = e.distanceToSqr(player); perto = e; }
        }
        return best != null ? best : perto;
    }

    private static void spark(ServerPlayer player, int c) {
        player.serverLevel().sendParticles(new DustParticleOptions(new Vector3f(((c >> 16) & 0xFF) / 255f, ((c >> 8) & 0xFF) / 255f, (c & 0xFF) / 255f), 1.2f),
                player.getX(), player.getY() + 1.1, player.getZ(), 10, 0.3, 0.3, 0.3, 0.02);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        Active a = ACTIVE.remove(id);
        if (a != null && a.visual != null) a.visual.discard();
        if (a != null && a.visual2 != null) a.visual2.discard();
        ConstructEntity s = SHIELDS.remove(id);
        if (s != null) s.discard();
        COOLDOWNS.remove(id);
    }

    /** Zera todas as recargas de construtos do jogador (comando de teste). */
    public static void zerarRecargas(UUID id) {
        COOLDOWNS.remove(id);
    }

    private Constructs() {}
}
