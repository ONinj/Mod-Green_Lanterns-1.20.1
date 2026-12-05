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

    public EstatuaEntity(EntityType<? extends EstatuaEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(HEROI, HallHerois.SHADOW);
        entityData.define(REVELADO, false);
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
            double a = random.nextDouble() * Math.PI * 2, r = 0.35 + random.nextDouble() * 0.3;
            level().addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE, getX() + Math.cos(a) * r,
                    getY() + random.nextDouble() * 2.3, getZ() + Math.sin(a) * r, 0, 0.01, 0);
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
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 160 * 160; }
    @Override public net.minecraft.world.phys.AABB getBoundingBoxForCulling() { return getBoundingBox().expandTowards(0, 5, 0).inflate(1); }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("heroi")) setHeroi(tag.getString("heroi"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString("heroi", heroi());
    }
}
