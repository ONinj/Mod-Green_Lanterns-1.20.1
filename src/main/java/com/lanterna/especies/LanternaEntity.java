package com.lanterna.especies;

import com.lanterna.construct.ConstructEntity;
import com.lanterna.corps.BuiltinCorps;
import com.lanterna.lore.Factions;
import com.lanterna.lore.entity.LoreCreatures;
import com.lanterna.space.SpaceBodies;
import com.lanterna.tropa.TiroPlasma;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TradeWithPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Humanoide de qualquer uma das 18 espécies. O papel decide o que ele faz:
 *  LANTERNA  membro de uma Tropa: voa, atira o laser do anel, cria martelos; ajuda os Lanternas da mesma Tropa
 *            e briga com as Tropas inimigas e com os piratas
 *  PIRATA    ataca qualquer um com a pistola de plasma
 *  CAPITAO   o chefe pirata: mais vida, canhão de mão e tiros explosivos
 *  MERCADOR  faz trocas e foge de briga
 * Tudo (espécie, pele, roupa, patente, corrupção, papel e Tropa) é sincronizado e salvo.
 */
public class LanternaEntity extends AbstractVillager implements GeoEntity, TemEspecie {

    private static final EntityDataAccessor<String> ESPECIE = SynchedEntityData.defineId(LanternaEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> PELE = SynchedEntityData.defineId(LanternaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> ROUPA = SynchedEntityData.defineId(LanternaEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> OFICIAL = SynchedEntityData.defineId(LanternaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CORROMPIDO = SynchedEntityData.defineId(LanternaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> PAPEL = SynchedEntityData.defineId(LanternaEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> TROPA = SynchedEntityData.defineId(LanternaEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> VOANDO = SynchedEntityData.defineId(LanternaEntity.class, EntityDataSerializers.BOOLEAN);
    /**
     * 1.6.1: Lanterna ferido/morto, deitado no espaço (saga do Parallax). 0 = normal; FERIDO_ABERTO = deitado com braços e
     * pernas abertos; FERIDO_RETO = deitado reto (dentro da cúpula, a caminho de Oa); + FERIDO_SEM_BRACO = sem o braço esquerdo.
     */
    private static final EntityDataAccessor<Integer> FERIDO = SynchedEntityData.defineId(LanternaEntity.class, EntityDataSerializers.INT);
    public static final int FERIDO_ABERTO = 1, FERIDO_RETO = 2, FERIDO_SEM_BRACO = 4;

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("misc.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("move.walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("move.run");
    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("move.fly");
    private static final RawAnimation HOVER = RawAnimation.begin().thenLoop("move.hover");
    private static final RawAnimation EXTRA = RawAnimation.begin().thenLoop("misc.extra");
    public static final String[] ACOES = {"attack.punch", "attack.beam", "cast.construct", "cast.shield", "misc.salute",
            "misc.oath", "misc.talk", "misc.hurt", "misc.death"};

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    /** Jogadores que atacaram este NPC (ele revida até esquecer). */
    private final Set<UUID> angry = new HashSet<>();
    private int shieldTicks;
    private boolean configured;

    public LanternaEntity(EntityType<? extends AbstractVillager> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return AbstractVillager.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 30)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ATTACK_DAMAGE, 4)
                .add(Attributes.FOLLOW_RANGE, 40)
                .add(Attributes.FLYING_SPEED, 0.6);
    }

    // ===================== Criação =====================

    /** Um Lanterna da Tropa (o Preto sai de qualquer espécie, corrompido). */
    public static LanternaEntity lanterna(ServerLevel level, BuiltinCorps corps, boolean oficial) {
        LanternaEntity e = new LanternaEntity(EspeciesEntities.LANTERNA_NPC.get(), level);
        boolean black = corps == BuiltinCorps.BLACK;
        Especie esp = black ? Especie.paraTropa(BuiltinCorps.values()[level.random.nextInt(7)], level.random)
                : Especie.paraTropa(corps, level.random);
        e.setup(esp, 1 + level.random.nextInt(3), Especie.Papel.LANTERNA, corps, "roupa_tropa_" + corps.id().getPath(), oficial, black);
        return e;
    }

    public static LanternaEntity pirata(ServerLevel level, boolean capitao) {
        LanternaEntity e = new LanternaEntity(EspeciesEntities.LANTERNA_NPC.get(), level);
        Especie esp = Especie.paraPapel(Especie.Papel.PIRATA, level.random);
        e.setup(esp, 1 + level.random.nextInt(3), capitao ? Especie.Papel.CAPITAO : Especie.Papel.PIRATA, null,
                capitao ? "roupa_capitao" : "roupa_pirata", false, false);
        return e;
    }

    public static LanternaEntity mercador(ServerLevel level) {
        LanternaEntity e = new LanternaEntity(EspeciesEntities.LANTERNA_NPC.get(), level);
        e.setup(Especie.paraPapel(Especie.Papel.MERCADOR, level.random), 1 + level.random.nextInt(3), Especie.Papel.MERCADOR,
                null, "roupa_mercador", false, false);
        return e;
    }

    /** Define tudo de uma vez e ajusta a vida e o dano ao papel. */
    public void setup(Especie esp, int pele, Especie.Papel papel, @Nullable BuiltinCorps corps, @Nullable String roupa,
                      boolean oficial, boolean corrompido) {
        entityData.set(ESPECIE, esp.id);
        entityData.set(PELE, Mth.clamp(pele, 1, 3));
        entityData.set(PAPEL, papel.id);
        entityData.set(TROPA, corps == null ? "" : corps.id().getPath());
        entityData.set(ROUPA, roupa == null ? "" : roupa);
        entityData.set(OFICIAL, oficial);
        entityData.set(CORROMPIDO, corrompido);
        configured = true;
        applyStats();
        refreshDimensions();
    }

    private void applyStats() {
        Especie esp = especie();
        double hp = esp.corpo.health;
        double dmg = 4;
        switch (papel()) {
            case PIRATA -> { hp *= 0.8; dmg = 3; }
            case CAPITAO -> { hp *= 2.6; dmg = 7; }
            case MERCADOR -> { hp *= 0.7; dmg = 1; }
            case LANTERNA -> { if (isOficial()) { hp *= 1.6; dmg = 6; } }
        }
        var maxHp = getAttribute(Attributes.MAX_HEALTH);
        if (maxHp != null) maxHp.setBaseValue(hp);
        var atk = getAttribute(Attributes.ATTACK_DAMAGE);
        if (atk != null) atk.setBaseValue(dmg);
        setHealth((float) hp);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data, tag);
        if (!configured) {
            // Ovo genérico: um Lanterna Verde de qualquer espécie
            RandomSource r = level.getRandom();
            BuiltinCorps c = BuiltinCorps.values()[r.nextInt(8)];
            Especie esp = Especie.paraTropa(c, r);
            setup(esp, 1 + r.nextInt(3), Especie.Papel.LANTERNA, c, "roupa_tropa_" + c.id().getPath(), r.nextInt(5) == 0,
                    c == BuiltinCorps.BLACK);
        }
        return result;
    }

    // ===================== Dados =====================

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ESPECIE, "ilith");
        entityData.define(PELE, 1);
        entityData.define(ROUPA, "");
        entityData.define(OFICIAL, false);
        entityData.define(CORROMPIDO, false);
        entityData.define(PAPEL, "lanterna");
        entityData.define(TROPA, "green");
        entityData.define(VOANDO, false);
        entityData.define(FERIDO, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ESPECIE.equals(key) || VOANDO.equals(key) || FERIDO.equals(key)) refreshDimensions();
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        Especie.Corpo c = especie().corpo;
        if (ferido() != 0) return EntityDimensions.scalable(Math.max(1f, c.height * 0.6f), 0.8f);
        // voando o corpo fica deitado na direção do voo: a caixa de acerto acompanha (mais larga)
        if (voando()) return EntityDimensions.scalable(Math.max(c.width * 1.9f, 1.15f), Math.max(c.height * 0.85f, 1.2f));
        return EntityDimensions.scalable(c.width, c.height);
    }

    public Especie especie() {
        return Especie.byId(entityData.get(ESPECIE));
    }

    public Especie.Papel papel() {
        return Especie.Papel.byId(entityData.get(PAPEL));
    }

    @Nullable
    public BuiltinCorps tropa() {
        String t = entityData.get(TROPA);
        if (t.isEmpty()) return null;
        for (BuiltinCorps c : BuiltinCorps.values()) if (c.id().getPath().equals(t)) return c;
        return null;
    }

    public int corEnergia() {
        BuiltinCorps c = tropa();
        if (c != null) return c.color();
        return papel() == Especie.Papel.CAPITAO ? 0xFF6A10 : 0xFF3020;
    }

    /** Pose de ferido (0 = normal; ver FERIDO_*). */
    public int ferido() { return entityData.get(FERIDO); }

    public void setFerido(int v) { if (ferido() != v) entityData.set(FERIDO, v); }

    public boolean voando() {
        return entityData.get(VOANDO);
    }

    public void setVoando(boolean v) {
        if (voando() != v) entityData.set(VOANDO, v);
        setNoGravity(v || emEspaco());
    }

    public boolean emEspaco() {
        return level().dimension().equals(SpaceBodies.SPACE);
    }

    public boolean isPirata() {
        return papel() == Especie.Papel.PIRATA || papel() == Especie.Papel.CAPITAO;
    }

    @Override public String getEspecie() { return entityData.get(ESPECIE); }
    @Override public String getTipoCorpo() { return especie().corpo.id; }
    @Override public int getVariantePele() { return entityData.get(PELE); }
    @Override public String getRoupa() { String r = entityData.get(ROUPA); return r.isEmpty() ? null : r; }
    @Override public boolean isOficial() { return entityData.get(OFICIAL); }
    @Override public boolean isCorrompido() { return entityData.get(CORROMPIDO); }

    public void setRoupa(@Nullable String r) { entityData.set(ROUPA, r == null ? "" : r); }
    public void setOficial(boolean v) { entityData.set(OFICIAL, v); }
    public void setCorrompido(boolean v) { entityData.set(CORROMPIDO, v); }
    public void setPele(int v) { entityData.set(PELE, Mth.clamp(v, 1, 3)); }

    @Override
    protected Component getTypeName() {
        BuiltinCorps c = tropa();
        Component esp = Component.translatable("especie.lanterna." + getEspecie());
        return switch (papel()) {
            case LANTERNA -> Component.translatable(isOficial() ? "npc.lanterna.lanterna_oficial" : "npc.lanterna.lanterna",
                    Component.translatable("corps.lanterna." + (c == null ? "green" : c.id().getPath())), esp);
            case PIRATA -> Component.translatable("npc.lanterna.pirata", esp);
            case CAPITAO -> Component.translatable("npc.lanterna.capitao", esp);
            case MERCADOR -> Component.translatable("npc.lanterna.mercador", esp);
        };
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Especie", getEspecie());
        tag.putInt("Pele", getVariantePele());
        tag.putString("Roupa", entityData.get(ROUPA));
        tag.putBoolean("Oficial", isOficial());
        tag.putBoolean("Corrompido", isCorrompido());
        tag.putString("Papel", entityData.get(PAPEL));
        tag.putString("Tropa", entityData.get(TROPA));
        tag.putBoolean("Voando", voando());
        tag.putInt("Ferido", ferido());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Especie")) {
            entityData.set(ESPECIE, tag.getString("Especie"));
            entityData.set(PELE, Math.max(1, tag.getInt("Pele")));
            entityData.set(ROUPA, tag.getString("Roupa"));
            entityData.set(OFICIAL, tag.getBoolean("Oficial"));
            entityData.set(CORROMPIDO, tag.getBoolean("Corrompido"));
            entityData.set(PAPEL, tag.getString("Papel"));
            entityData.set(TROPA, tag.getString("Tropa"));
            entityData.set(VOANDO, tag.getBoolean("Voando"));
            entityData.set(FERIDO, tag.getInt("Ferido"));
            configured = true;
            refreshDimensions();
        }
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        // Piratas e Lanternas dos encontros no espaço somem quando ninguém está perto (os das bases ficam)
        return getPersistentData().getBoolean("lanterna_encontro") && distance > 128 * 128;
    }

    // ===================== IA =====================

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new TradeWithPlayerGoal(this));
        goalSelector.addGoal(1, new LookAtTradingPlayerGoal(this));
        goalSelector.addGoal(2, new CombateGoal());
        goalSelector.addGoal(3, new PanicGoal(this, 1.5) {
            @Override public boolean canUse() { return papel() == Especie.Papel.MERCADOR && super.canUse(); }
        });
        goalSelector.addGoal(4, new PatrulhaVooGoal());
        goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 0.9));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7) {
            @Override public boolean canUse() { return !voando() && !emEspaco() && super.canUse(); }
        });
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10f));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override public boolean canUse() { return papel() != Especie.Papel.MERCADOR && super.canUse(); }
        }.setAlertOthers(LanternaEntity.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, this::hostilA));
    }

    /** Quer brigar com este alvo? */
    public boolean hostilA(LivingEntity e) {
        if (e == this || !e.isAlive() || papel() == Especie.Papel.MERCADOR) return false;
        if (com.lanterna.fonte.ProvaFonte.protegido(e)) return false; // o pirata ferido da prova de Nok
        // 0.60.3: o Eco de um Desafio da Fonte só luta com quem o chamou (e ninguém mais o ataca)
        if (com.lanterna.fonte.Desafios.eco(this)) return com.lanterna.fonte.Desafios.ecoDe(this, e);
        if (com.lanterna.fonte.Desafios.eco(e)) return false;
        // 0.56.8: a guerra contra o Necron. Os servos não brigam entre si; os Lanternas das Tropas atacam os servos e
        // fazem trégua entre si e com os jogadores (a não ser com quem os provocar)
        boolean servoEu = com.lanterna.necron.Cratera.servo(this);
        if (servoEu && com.lanterna.necron.Cratera.servo(e)) return false;
        // 0.57.0: quem aceitou a Morte serve o Necron: os servos o deixam em paz, as Tropas o atacam
        if (e instanceof Player pc && com.lanterna.necron.Tentacao.corrompido(pc) && !pc.isCreative() && !pc.isSpectator())
            return !servoEu && papel() == Especie.Papel.LANTERNA && !isPirata() && tropa() != BuiltinCorps.BLACK;
        if (!servoEu && com.lanterna.necron.Cratera.servo(e)) return papel() == Especie.Papel.LANTERNA && !isPirata() && tropa() != BuiltinCorps.BLACK;
        // 0.60.1: o servo do Necron (Lanterna Negro) ataca qualquer jogador e os Lanternas das Tropas. Antes ele só atacava
        // quem fosse de uma Tropa inimiga da Negra (pela tabela das Tropas), e ficava parado no resgate de Aurora.
        if (servoEu) {
            if (e instanceof Player sp) return !sp.isCreative() && !sp.isSpectator();
            if (e instanceof LanternaEntity o) return !o.isPirata() && o.papel() != Especie.Papel.MERCADOR;
            return false;
        }
        boolean tregua = !servoEu && !isPirata() && tropa() != BuiltinCorps.BLACK && emGuerraComONecron();
        String guilda = getPersistentData().getString(com.lanterna.guilda.Conquistas.TAG_GUILDA);
        if (!guilda.isEmpty()) return hostilGuilda(e, guilda);
        if (e instanceof Player p) {
            if (p.isCreative() || p.isSpectator()) return false;
            if (angry.contains(p.getUUID())) return true;
            if (isPirata()) return true;
            if (tregua) return false;
            if (com.lanterna.guilda.TropasNpc.hostil(p, tropa())) return true;
            return Factions.enemies(tropa(), Factions.playerCorps(p));
        }
        if (e instanceof LanternaEntity o) {
            if (o.papel() == Especie.Papel.MERCADOR) return isPirata() && random.nextInt(3) == 0;
            if (isPirata()) return !o.isPirata();
            if (o.isPirata()) return true;
            if (tregua && o.tropa() != BuiltinCorps.BLACK) return false;
            return Factions.enemies(tropa(), o.tropa());
        }
        return papel() == Especie.Papel.LANTERNA && e instanceof LoreCreatures.Eco;
    }

    /** Ryut partiu e o Necron ainda não caiu: as Tropas estão juntas contra a Morte. */
    private boolean emGuerraComONecron() {
        var s = level().getServer();
        return s != null && com.lanterna.necron.SagaNecron.ryutPartida(s) && !com.lanterna.necron.BatalhaFinal.derrotado(s);
    }

    /** Tropas de guilda: a defesa briga com quem não é da guilda; o ataque, com a guilda dona do planeta. */
    private boolean hostilGuilda(LivingEntity e, String guilda) {
        if (funcao().startsWith("guilda_")) return false; // minerador e general não brigam
        // 2.13.0: os guardas da base caçam monstros (e piratas), nunca jogadores
        if (com.lanterna.guilda.MelhoriaBase.FUNCAO_GUARDA.equals(funcao()))
            return e instanceof net.minecraft.world.entity.monster.Enemy && !(e instanceof LanternaEntity) || e instanceof LanternaEntity o && o.isPirata();
        if (e instanceof LanternaEntity o && o.funcao().startsWith("guilda_")) return false;
        String alvo = getPersistentData().getString(com.lanterna.guilda.Invasao.TAG_ALVO);
        java.util.UUID minha = java.util.UUID.fromString(guilda);
        if (e instanceof Player p) {
            if (p.isCreative() || p.isSpectator()) return false;
            if (!alvo.isEmpty()) return com.lanterna.guilda.Guildas.membro(java.util.UUID.fromString(alvo), p);
            return !com.lanterna.guilda.Guildas.membro(minha, p);
        }
        if (e instanceof LanternaEntity o) {
            String og = o.getPersistentData().getString(com.lanterna.guilda.Conquistas.TAG_GUILDA);
            if (!og.isEmpty()) return !og.equals(guilda);
            return o.isPirata();
        }
        return false;
    }

    /** Função na cidade/palácio ("armeiro", "engenheiro", "capitao_salto"...), ou vazio. */
    public String funcao() {
        return getPersistentData().getString("lanterna_funcao");
    }

    public void setFuncao(String f) {
        getPersistentData().putString("lanterna_funcao", f);
    }

    /** Fica bravo com o jogador (duelos de treino). */
    public void irritar(Player p) {
        angry.add(p.getUUID());
        setTarget(p);
    }

    /** Para de brigar com o jogador (fim de duelo). */
    public void acalmar(Player p) {
        angry.remove(p.getUUID());
        if (getTarget() == p) setTarget(null);
    }

    /** Aliado de um jogador (mesma Tropa)? */
    public boolean aliadoDe(Player p) {
        String guilda = getPersistentData().getString(com.lanterna.guilda.Conquistas.TAG_GUILDA);
        if (!guilda.isEmpty()) return com.lanterna.guilda.Guildas.membro(java.util.UUID.fromString(guilda), p);
        BuiltinCorps mine = Factions.playerCorps(p);
        return papel() == Especie.Papel.LANTERNA && mine != null && mine == tropa() && !angry.contains(p.getUUID())
                && !com.lanterna.guilda.TropasNpc.hostil(p, tropa());
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        String guilda = getPersistentData().getString(com.lanterna.guilda.Conquistas.TAG_GUILDA);
        if (!guilda.isEmpty() && !level().isClientSide) {
            // sem fogo amigo entre a mesma guilda
            if (source.getEntity() instanceof LanternaEntity o && guilda.equals(o.getPersistentData().getString(com.lanterna.guilda.Conquistas.TAG_GUILDA))) return false;
            if (source.getEntity() instanceof Player p && !p.isCreative() && com.lanterna.guilda.Guildas.membro(java.util.UUID.fromString(guilda), p)) return false;
        }
        if (shieldTicks > 0) amount *= 0.35f;
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide) {
            if (source.getEntity() instanceof Player p && !p.isCreative()) angry.add(p.getUUID());
            if (random.nextInt(3) == 0) triggerAnim("acao", "misc.hurt");
            // Lanternas se protegem com o escudo-bolha quando apanham muito
            if (papel() == Especie.Papel.LANTERNA && shieldTicks <= -200 && getHealth() < getMaxHealth() * 0.5f) {
                shieldTicks = 80;
                triggerAnim("acao", "cast.shield");
                level().playSound(null, blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 0.8f, 1.6f);
            }
        }
        return hit;
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide) triggerAnim("acao", "misc.death");
        super.die(source);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;
        shieldTicks--;
        if (shieldTicks > 0 && tickCount % 4 == 0) {
            int c = corEnergia();
            ((ServerLevel) level()).sendParticles(new net.minecraft.core.particles.DustParticleOptions(
                    new org.joml.Vector3f(((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f), 1.6f),
                    getX(), getY() + getBbHeight() / 2, getZ(), 6, getBbWidth(), getBbHeight() / 2, getBbWidth(), 0);
        }
        // Tropas de guilda não sobem demais (a briga fica perto da base)
        if (tickCount % 5 == 0 && !getPersistentData().getString(com.lanterna.guilda.Conquistas.TAG_GUILDA).isEmpty()) {
            int chao = level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, getBlockX(), getBlockZ());
            if (getY() > chao + 18) setDeltaMovement(getDeltaMovement().x, Math.min(getDeltaMovement().y, -0.35), getDeltaMovement().z);
        }
        // Pousou: para de voar
        if (voando() && onGround() && getTarget() == null) setVoando(false);
        if (emEspaco() && !isNoGravity()) setNoGravity(true);
        if (tickCount % 600 == 0 && !angry.isEmpty() && getTarget() == null) angry.clear();
    }

    @Override
    public boolean causeFallDamage(float distance, float mult, DamageSource source) {
        return papel() == Especie.Papel.LANTERNA ? false : super.causeFallDamage(distance, mult, source);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        triggerAnim("acao", "attack.punch");
        return super.doHurtTarget(target);
    }

    // ---- Combate: voo e laser para os Lanternas, pistola para os piratas ----

    private class CombateGoal extends Goal {
        private int cooldown;
        private int hammerCooldown = 120;
        private int strafe = 1;

        CombateGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = getTarget();
            return t != null && t.isAlive() && papel() != Especie.Papel.MERCADOR && !isPassenger();
        }

        @Override
        public void stop() {
            if (papel() == Especie.Papel.LANTERNA && !emEspaco()) setVoando(false);
            getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity t = getTarget();
            if (t == null) return;
            getLookControl().setLookAt(t, 30f, 30f);
            double dist = distanceTo(t);
            cooldown--;
            hammerCooldown--;
            if (papel() == Especie.Papel.LANTERNA) lanterna(t, dist);
            else pirata(t, dist);
        }

        // estado do combate aéreo
        private int fase;          // ticks restantes da manobra atual
        private int manobra;       // 0 pairar mirando, 1 deslizar de lado, 2 investida, 3 esquiva
        private Vec3 rumo = Vec3.ZERO;
        private int carga;         // >0: concentrando o laser (fica parado, o anel brilha)

        /**
         * Combate do Lanterna NPC, pensado para ser lido e respondido pelo jogador:
         *  - fica a uma distância de tiro (9 a 13 blocos), um pouco acima do alvo, de frente para ele;
         *  - troca de manobra a cada 1 a 3 s: pairar mirando, deslizar de lado, investir (e socar se chegar perto);
         *  - antes do laser para e concentra a luz por meio segundo (dá para ver e desviar, e dá para acertar ele);
         *  - quando apanha, às vezes dá uma esquiva curta;
         *  - sem linha de visão, sobe e contorna até enxergar.
         */
        private void lanterna(LivingEntity t, double dist) {
            boolean voar = dist > 4.5 || !t.onGround() || emEspaco();
            if (!voar) {
                setVoando(false);
                getNavigation().moveTo(t, 1.2);
                if (dist < 2.6 && cooldown <= 0) {
                    doHurtTarget(t);
                    cooldown = 20;
                }
                return;
            }
            setVoando(true);
            getNavigation().stop();
            boolean ve = hasLineOfSight(t);
            double ideal = isOficial() ? 12 : 10;
            Vec3 alvo = t.position().add(0, t.getBbHeight() * 0.5, 0);
            Vec3 plano = new Vec3(getX() - t.getX(), 0, getZ() - t.getZ());
            if (plano.lengthSqr() < 0.01) plano = new Vec3(1, 0, 0);
            Vec3 fora = plano.normalize();
            Vec3 lado = new Vec3(-fora.z, 0, fora.x);
            // esquiva quando apanha
            if (hurtTime == 9 && manobra != 3 && random.nextInt(3) == 0) {
                manobra = 3; fase = 7; carga = 0;
                rumo = lado.scale(random.nextBoolean() ? 1 : -1).add(0, 0.25, 0).normalize();
            }
            if (--fase <= 0 && carga <= 0) {
                int r = random.nextInt(10);
                if (dist > ideal + 6) { manobra = 2; fase = 25; }
                else if (r < 5) { manobra = 0; fase = 25 + random.nextInt(25); }
                else if (r < 8) { manobra = 1; fase = 20 + random.nextInt(25); strafe = random.nextBoolean() ? 1 : -1; }
                else { manobra = 2; fase = 18; }
            }
            Vec3 quer;
            double vmax;
            if (carga > 0) { quer = position(); vmax = 0; }
            else switch (manobra) {
                case 1 -> { quer = t.position().add(fora.scale(ideal)).add(lado.scale(strafe * 5)).add(0, 2.5, 0); vmax = 0.26; }
                case 2 -> { quer = t.position().add(fora.scale(2.5)).add(0, 1.2, 0); vmax = 0.42; }
                case 3 -> { quer = position().add(rumo.scale(4)); vmax = 0.55; }
                default -> { quer = t.position().add(fora.scale(ideal)).add(0, 2.5 + Math.sin(tickCount * 0.08) * 0.6, 0); vmax = 0.18; }
            }
            if (!ve && carga <= 0) { quer = quer.add(0, 4, 0); vmax = Math.max(vmax, 0.3); }
            // não afunda no chão nem sobe demais
            int chao = level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(quer.x), (int) Math.floor(quer.z));
            if (!emEspaco() && quer.y < chao + 1.5) quer = new Vec3(quer.x, chao + 1.5, quer.z);
            Vec3 v = quer.subtract(position());
            double len = v.length();
            Vec3 alvoVel = len < 0.4 ? Vec3.ZERO : v.scale(Math.min(vmax, len * 0.12) / len);
            // aceleração suave: muda de rumo em ~5 ticks em vez de rodar sem parar
            setDeltaMovement(getDeltaMovement().scale(0.75).add(alvoVel.scale(0.5)).scale(0.8));
            olharPara(alvo);
            if (manobra == 2 && dist < 3.2 && cooldown <= 0) {
                doHurtTarget(t);
                cooldown = 25;
                manobra = 1; fase = 20; strafe = random.nextBoolean() ? 1 : -1;
            }
            // laser: concentra 10 ticks parado, depois atira
            if (carga > 0) {
                if (--carga == 0 && ve) {
                    aimAt(t);
                    float dmg = isOficial() ? 2.4f : 1.5f;
                    ConstructEntity.spawnBeam(LanternaEntity.this, corEnergia(), dmg, 24);
                    triggerAnim("acao", "attack.beam");
                    cooldown = 55 + random.nextInt(35);
                    manobra = 0; fase = 24;
                } else if (tickCount % 2 == 0) {
                    int c = corEnergia();
                    ((ServerLevel) level()).sendParticles(new net.minecraft.core.particles.DustParticleOptions(
                            new org.joml.Vector3f(((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f), 1.2f),
                            getX(), getY() + getBbHeight() * 0.6, getZ(), 3, 0.3, 0.3, 0.3, 0);
                }
            } else if (cooldown <= 0 && ve && dist < 30 && manobra != 3) {
                carga = 10;
                level().playSound(null, getX(), getY(), getZ(), net.minecraft.sounds.SoundEvents.BEACON_POWER_SELECT, net.minecraft.sounds.SoundSource.HOSTILE, 0.6f, 1.8f);
            } else if (hammerCooldown <= 0 && ve && (isOficial() || random.nextInt(3) == 0)) {
                ConstructEntity.spawnHammer(LanternaEntity.this, t.position(), corEnergia(), isOficial() ? 10f : 7f, 1.0f);
                triggerAnim("acao", "cast.construct");
                hammerCooldown = 220 + random.nextInt(120);
            }
        }

        private void olharPara(Vec3 p) {
            float yaw = (float) Math.toDegrees(Math.atan2(-(p.x - getX()), p.z - getZ()));
            setYRot(yaw);
            yBodyRot = yaw;
            setYHeadRot(yaw);
        }

        private void pirata(LivingEntity t, double dist) {
            boolean capitao = papel() == Especie.Papel.CAPITAO;
            if (emEspaco()) {
                Vec3 v = t.position().add(0, 2, 0).subtract(position());
                if (v.length() > 9) setDeltaMovement(getDeltaMovement().scale(0.8).add(v.normalize().scale(0.12)));
                else setDeltaMovement(getDeltaMovement().scale(0.8));
            } else if (dist > 12 || !hasLineOfSight(t)) {
                getNavigation().moveTo(t, 1.1);
            } else if (dist < 5) {
                // Recua para atirar de longe
                Vec3 away = position().subtract(t.position()).normalize().scale(4);
                getNavigation().moveTo(getX() + away.x, getY(), getZ() + away.z, 1.2);
            } else {
                getNavigation().stop();
            }
            if (cooldown <= 0 && hasLineOfSight(t) && dist < 28) {
                Vec3 from = getEyePosition().add(getViewVector(1f).scale(0.6)).add(0, -0.2, 0);
                Vec3 to = t.position().add(0, t.getBbHeight() * 0.5, 0);
                TiroPlasma.shoot(level(), LanternaEntity.this, from, to.subtract(from), 1.6f, capitao ? 7f : 4f, corEnergia(), capitao && random.nextInt(3) == 0);
                triggerAnim("acao", "attack.beam");
                cooldown = capitao ? 18 + random.nextInt(10) : 30 + random.nextInt(20);
            }
        }

        private void aimAt(LivingEntity t) {
            Vec3 d = t.position().add(0, t.getBbHeight() * 0.6, 0).subtract(getEyePosition());
            float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
            float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
            setYRot(yaw); yRotO = yaw; setYHeadRot(yaw); yBodyRot = yaw;
            setXRot(pitch); xRotO = pitch;
        }
    }

    /** Lanternas das bases às vezes levantam voo e dão uma volta, só para patrulhar. */
    private class PatrulhaVooGoal extends Goal {
        private int time;
        private Vec3 center;

        PatrulhaVooGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return papel() == Especie.Papel.LANTERNA && getTarget() == null && !emEspaco() && !isPassenger() && random.nextInt(900) == 0;
        }

        @Override
        public void start() {
            time = 160 + random.nextInt(160);
            center = position();
            setVoando(true);
        }

        @Override
        public boolean canContinueToUse() {
            return time > 0 && getTarget() == null;
        }

        @Override
        public void tick() {
            time--;
            double a = time * 0.04;
            Vec3 want = center.add(Math.cos(a) * 10, 9 + Math.sin(a * 0.5) * 2, Math.sin(a) * 10);
            if (time < 50) want = center.add(0, 0.5, 0);
            Vec3 v = want.subtract(position());
            setDeltaMovement(getDeltaMovement().scale(0.8).add(v.normalize().scale(Math.min(0.25, v.length() * 0.05))));
            Vec3 m = getDeltaMovement();
            if (m.horizontalDistanceSqr() > 1e-3) {
                setYRot((float) Math.toDegrees(Math.atan2(-m.x, m.z)));
                yBodyRot = getYRot();
            }
        }

        @Override
        public void stop() {
            if (!emEspaco()) setNoGravity(false);
        }
    }

    // ===================== Conversa e trocas =====================

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (ferido() != 0) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        if (!getPersistentData().getString(com.lanterna.lendarios.Lendarios.TAG).isEmpty())
            return com.lanterna.lendarios.Lendarios.interagir(sp, this);
        if (getTarget() == player) return InteractionResult.PASS;
        // NPCs da cidade e do palácio (lojas, missões, capitães)
        String funcao = funcao();
        if (!funcao.isEmpty()) {
            getLookControl().setLookAt(player);
            return com.lanterna.cidade.CidadeNpcs.interagir(sp, this, funcao);
        }
        if (papel() == Especie.Papel.MERCADOR) {
            if (getOffers().isEmpty()) return InteractionResult.CONSUME;
            setTradingPlayer(sp);
            openTradingScreen(sp, getDisplayName(), 1);
            return InteractionResult.CONSUME;
        }
        if (papel() == Especie.Papel.LANTERNA) {
            getLookControl().setLookAt(player);
            boolean ally = aliadoDe(player);
            triggerAnim("acao", ally ? "misc.salute" : "misc.talk");
            String key = ally ? "npc.lanterna.fala.aliado" : Factions.enemies(tropa(), Factions.playerCorps(player))
                    ? "npc.lanterna.fala.inimigo" : "npc.lanterna.fala.neutro";
            sp.sendSystemMessage(Component.literal("<").append(getDisplayName()).append("> ")
                    .append(Component.translatable(key + "." + random.nextInt(3))).withStyle(s -> s.withColor(corEnergia())));
            com.lanterna.tropa.TropaEvents.onTalkNpc(sp, this);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    protected void updateTrades() {
        getOffers().addAll(MercadorTrades.ofertas(random));
    }

    @Override
    protected void rewardTradeXp(MerchantOffer offer) {
        if (offer.shouldRewardExp()) {
            level().addFreshEntity(new net.minecraft.world.entity.ExperienceOrb(level(), getX(), getY() + 0.5, getZ(), 3 + random.nextInt(4)));
        }
    }

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Nullable
    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
        return null;
    }

    // ===================== Animações =====================

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "movimento", 4, state -> {
            if (isDeadOrDying() || ferido() != 0) return PlayState.STOP;
            if (voando()) {
                state.getController().setAnimationSpeed(1.0);
                return state.setAndContinue(getDeltaMovement().horizontalDistanceSqr() > 0.004 ? FLY : HOVER);
            }
            if (state.isMoving()) {
                state.getController().setAnimationSpeed(com.lanterna.lore.entity.Passos.ritmo(state.getLimbSwingAmount()) * 0.85);
                return state.setAndContinue(getDeltaMovement().horizontalDistanceSqr() > 0.03 ? RUN : WALK);
            }
            state.getController().setAnimationSpeed(1.0);
            return state.setAndContinue(IDLE);
        }));
        AnimationController<LanternaEntity> acao = new AnimationController<>(this, "acao", 0, state -> PlayState.STOP);
        for (String a : ACOES) {
            acao.triggerableAnim(a, a.equals("misc.death")
                    ? RawAnimation.begin().then(a, software.bernie.geckolib.core.animation.Animation.LoopType.HOLD_ON_LAST_FRAME)
                    : RawAnimation.begin().then(a, software.bernie.geckolib.core.animation.Animation.LoopType.PLAY_ONCE));
        }
        controllers.add(acao);
        controllers.add(new AnimationController<>(this, "extra", 0, state -> state.setAndContinue(EXTRA)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
