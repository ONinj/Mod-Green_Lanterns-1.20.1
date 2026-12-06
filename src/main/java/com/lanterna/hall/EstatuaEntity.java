package com.lanterna.hall;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

/**
 * 1.0.3: estátua de um herói no Hall dos Heróis (prêmio da Corrida da Última Luz): um modelo 3D (GeckoLib) com o
 * pedestal esculpido. Não se mexe, não leva dano e, clicando nela, abre o livro com a lenda do herói. A caixa de
 * colisão é a do pedestal (dá para subir nele); o desenho vai bem mais alto.
 *
 * "heroi": shadow ou pizzaman. "revelado": o Primeiro Lanterna já foi revelado (só muda a estátua do Shadow).
 */
public class EstatuaEntity extends Entity implements software.bernie.geckolib.animatable.GeoEntity {
    private final software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache cache =
            software.bernie.geckolib.util.GeckoLibUtil.createInstanceCache(this);

    @Override
    public void registerControllers(software.bernie.geckolib.core.animation.AnimatableManager.ControllerRegistrar c) {}

    @Override
    public software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    private static final EntityDataAccessor<String> HEROI = SynchedEntityData.defineId(EstatuaEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> REVELADO = SynchedEntityData.defineId(EstatuaEntity.class, EntityDataSerializers.BOOLEAN);
    /** Tamanho da estátua: 1 = normal (uns 3 blocos); a estátua grande do Shadow na Fonte laranja usa uns 4.5. */
    private static final EntityDataAccessor<Float> TAMANHO = SynchedEntityData.defineId(EstatuaEntity.class, EntityDataSerializers.FLOAT);

    public EstatuaEntity(EntityType<? extends EstatuaEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(HEROI, HallHerois.SHADOW);
        entityData.define(REVELADO, false);
        entityData.define(TAMANHO, 1f);
    }

    public float tamanho() { return entityData.get(TAMANHO); }

    public void setTamanho(float t) {
        entityData.set(TAMANHO, Math.max(0.25f, Math.min(10f, t)));
        refreshDimensions();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (TAMANHO.equals(key)) refreshDimensions();
    }

    @Override
    public net.minecraft.world.entity.EntityDimensions getDimensions(net.minecraft.world.entity.Pose pose) {
        return super.getDimensions(pose).scale(tamanho());
    }

    public String heroi() { return entityData.get(HEROI); }

    public void setHeroi(String h) { entityData.set(HEROI, h); }

    public boolean revelado() { return entityData.get(REVELADO); }

    /** O livro da lenda que esta estátua mostra agora. */
    public String livro() {
        if (HallHerois.SHADOW.equals(heroi())) return revelado() ? "shadow" : "sombra";
        return heroi();
    }

    @Override
    public void tick() {
        super.tick();
        setDeltaMovement(0, 0, 0);
        if (!level().isClientSide && tickCount % 20 == 0 && level().getServer() != null)
            entityData.set(REVELADO, HallHerois.revelado(level().getServer()));
        if (level().isClientSide && HallHerois.SHADOW.equals(heroi()) && !revelado() && random.nextInt(4) == 0) {
            // a sombra solta uma fumaça escura em volta do corpo
            float t = tamanho();
            double a = random.nextDouble() * Math.PI * 2, r = (0.35 + random.nextDouble() * 0.3) * t;
            level().addParticle(t > 2 ? net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE : net.minecraft.core.particles.ParticleTypes.SMOKE,
                    getX() + Math.cos(a) * r, getY() + random.nextDouble() * 2.3 * t, getZ() + Math.sin(a) * r, 0, 0.01, 0);
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level().isClientSide) {
            String l = livro();
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.client.hall.LendaTela.abrir(l));
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // só o modo criativo (ou /kill) tira a estátua
        if (source.getEntity() instanceof Player p && p.getAbilities().instabuild && p.isShiftKeyDown()) {
            if (!level().isClientSide) discard();
            return true;
        }
        return false;
    }

    @Override public boolean isPickable() { return true; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean canBeCollidedWith() { return true; }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 256 * 256; }
    @Override public net.minecraft.world.phys.AABB getBoundingBoxForCulling() { return getBoundingBox().expandTowards(0, 5 * tamanho(), 0).inflate(tamanho()); }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("heroi")) setHeroi(tag.getString("heroi"));
        if (tag.contains("tamanho")) setTamanho(tag.getFloat("tamanho"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString("heroi", heroi());
        tag.putFloat("tamanho", tamanho());
    }
}
