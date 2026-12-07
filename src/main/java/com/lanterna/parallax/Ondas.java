package com.lanterna.parallax;

import com.lanterna.util.LugarSeguro;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.List;

/**
 * 1.7.0: as ondas de criaturas dos Capítulos 5 a 9 (cada onda é só de quem a chamou: tag Despertar.CRIA + uuid + grupo).
 */
public final class Ondas {
    static final DustParticleOptions MEDO = new DustParticleOptions(new Vector3f(1f, 0.82f, 0.12f), 2f);
    static final DustParticleOptions VERDE = new DustParticleOptions(new Vector3f(0.17f, 0.85f, 0.29f), 1.6f);

    static String marca(ServerPlayer p, String grupo) { return Despertar.CRIA + ":" + p.getUUID() + ":" + grupo; }

    /** Solta uma onda em volta do centro (no chão; os voadores 6 blocos acima). nome = chave do nome das criaturas. */
    static void soltar(ServerPlayer p, String grupo, Vec3 centro, double raio, List<EntityType<? extends Mob>> tipos, String nome, int cor, double vidaX) {
        ServerLevel l = p.serverLevel();
        int n = tipos.size();
        for (int i = 0; i < n; i++) {
            Mob m = tipos.get(i).create(l);
            if (m == null) continue;
            double a = Math.PI * 2 * i / n + l.random.nextDouble() * 0.4;
            boolean voa = m.getType() == EntityType.VEX || m.getType() == EntityType.PHANTOM || m.getType() == EntityType.BLAZE;
            Vec3 ch = LugarSeguro.superficie(l, (int) Math.floor(centro.x + Math.cos(a) * raio), (int) Math.floor(centro.z + Math.sin(a) * raio));
            Vec3 at = new Vec3(Math.floor(centro.x + Math.cos(a) * raio) + 0.5, ch.y + (voa ? 6 : 0), Math.floor(centro.z + Math.sin(a) * raio) + 0.5);
            m.moveTo(at.x, at.y, at.z, l.random.nextFloat() * 360, 0);
            m.finalizeSpawn(l, l.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.EVENT, null, null);
            m.setPersistenceRequired();
            m.addTag(Despertar.CRIA);
            m.addTag(marca(p, grupo));
            m.setCustomName(Component.translatable(nome).withStyle(s -> s.withColor(cor)));
            m.addEffect(new MobEffectInstance(MobEffects.GLOWING, Integer.MAX_VALUE, 0, false, false));
            m.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, Integer.MAX_VALUE, 0, false, false));
            var vida = m.getAttribute(Attributes.MAX_HEALTH);
            if (vida != null) { vida.setBaseValue(vida.getBaseValue() * vidaX); m.setHealth(m.getMaxHealth()); }
            if (!voa) {
                ItemStack elmo = new ItemStack(Items.LEATHER_HELMET);
                ((DyeableLeatherItem) elmo.getItem()).setColor(elmo, cor);
                m.setItemSlot(EquipmentSlot.HEAD, elmo);
                m.setDropChance(EquipmentSlot.HEAD, 0f);
            }
            m.setTarget(p);
            l.addFreshEntity(m);
            l.sendParticles(MEDO, m.getX(), m.getY() + 0.5, m.getZ(), 16, 0.4, 0.6, 0.4, 0);
        }
        l.playSound(null, BlockPos.containing(centro), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 0.6f, 0.7f);
    }

    /** As criaturas vivas da onda (perto do jogador); e faz todas mirarem nele. */
    static List<Mob> vivas(ServerPlayer p, String grupo) {
        String mk = marca(p, grupo);
        var r = p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(140, 120, 140), m -> m.isAlive() && m.getTags().contains(mk));
        for (Mob m : r) if (m.getTarget() != p) m.setTarget(p);
        return r;
    }

    /** Tira as criaturas de um grupo (ou de todos os grupos do jogador, com grupo = ""). */
    static void limpar(ServerPlayer p, String grupo) {
        String mk = grupo.isEmpty() ? Despertar.CRIA + ":" + p.getUUID() + ":" : marca(p, grupo);
        for (ServerLevel l : p.server.getAllLevels())
            for (Entity e : l.getEntities().getAll())
                for (String t : e.getTags()) if (grupo.isEmpty() ? t.startsWith(mk) : t.equals(mk)) { e.discard(); break; }
    }

    static AABB perto(Vec3 v, double r) { return new AABB(v, v).inflate(r); }

    /** Fala de um personagem no chat (nome na cor dele). */
    static void fala(ServerPlayer p, String quem, int cor, String chave, Object... args) {
        p.sendSystemMessage(Component.literal(quem + ": ").withStyle(s -> s.withColor(cor).withBold(true))
                .append(Component.translatable(chave, args).withStyle(s -> s.withBold(false).withItalic(true).withColor(0xE8E8E8))));
        p.playNotifySound(SoundEvents.VILLAGER_AMBIENT, SoundSource.NEUTRAL, 0.5f, 1.0f);
    }

    static void titulo(ServerPlayer p, String titulo, String sub, ChatFormatting cor) {
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(10, 80, 25));
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(Component.translatable(titulo).withStyle(cor)));
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(Component.translatable(sub).withStyle(ChatFormatting.GRAY)));
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 0.8f);
    }

    private Ondas() {}
}
