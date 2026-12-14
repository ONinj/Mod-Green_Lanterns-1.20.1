package com.lanterna.morte.bolha;

import com.lanterna.item.PowerRingItem;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 2.12.0 Bolha de construto da morte: guarda os itens de quem morreu, flutuando, na cor da Tropa dele. Não some.
 * Só o dono abre, ou quem estiver com o anel dele. O anel que não voltou (pouca carga) fica do lado de fora: qualquer
 * um pode pegá-lo, e com ele na mão abre a bolha.
 */
public class BolhaItens extends Entity {
    private static final EntityDataAccessor<Integer> COR = SynchedEntityData.defineId(BolhaItens.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<ItemStack> ANEL = SynchedEntityData.defineId(BolhaItens.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<CompoundTag> AMOSTRA = SynchedEntityData.defineId(BolhaItens.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<String> NOME = SynchedEntityData.defineId(BolhaItens.class, EntityDataSerializers.STRING);

    private final List<ItemStack> itens = new ArrayList<>();
    private UUID dono;

    public BolhaItens(EntityType<?> t, Level l) {
        super(t, l);
        noPhysics = true;
        setNoGravity(true);
        setInvulnerable(true);
    }

    public static BolhaItens criar(ServerLevel l, double x, double y, double z, UUID dono, String nomeDono, int cor, List<ItemStack> itens, ItemStack anelFora) {
        BolhaItens b = new BolhaItens(BolhaRegistro.BOLHA.get(), l);
        b.setPos(x, y, z);
        b.dono = dono;
        b.entityData.set(COR, cor);
        b.entityData.set(NOME, nomeDono);
        b.itens.addAll(itens);
        b.entityData.set(ANEL, anelFora.copy());
        b.atualizarAmostra();
        l.addFreshEntity(b);
        return b;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(COR, 0x2BFF88);
        entityData.define(ANEL, ItemStack.EMPTY);
        entityData.define(AMOSTRA, new CompoundTag());
        entityData.define(NOME, "");
    }

    public int cor() {
        return entityData.get(COR);
    }

    public ItemStack anelFora() {
        return entityData.get(ANEL);
    }

    public String nomeDono() {
        return entityData.get(NOME);
    }

    /** Até 10 itens para desenhar flutuando dentro da bolha. */
    public List<ItemStack> amostra() {
        List<ItemStack> l = new ArrayList<>();
        ListTag lt = entityData.get(AMOSTRA).getList("i", Tag.TAG_COMPOUND);
        for (int i = 0; i < lt.size(); i++) l.add(ItemStack.of(lt.getCompound(i)));
        return l;
    }

    private void atualizarAmostra() {
        ListTag lt = new ListTag();
        for (ItemStack s : itens) {
            if (lt.size() >= 10) break;
            ItemStack um = s.copy();
            um.setCount(1);
            lt.add(um.save(new CompoundTag()));
        }
        CompoundTag t = new CompoundTag();
        t.put("i", lt);
        entityData.set(AMOSTRA, t);
    }

    /** O dono, ou quem está com o anel do dono (na mão, no inventário ou no dedo). */
    public boolean podeAbrir(Player p) {
        if (dono == null || p.getUUID().equals(dono)) return true;
        for (ItemStack s : p.getInventory().items) if (anelDoDono(s)) return true;
        for (ItemStack s : p.getInventory().offhand) if (anelDoDono(s)) return true;
        return anelDoDono(com.lanterna.power.EquipmentHelper.ring(p));
    }

    private boolean anelDoDono(ItemStack s) {
        return s.getItem() instanceof PowerRingItem && dono.equals(PowerRingItem.getOwner(s));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (getY() < level().getMinBuildHeight() + 2) setPos(getX(), level().getMinBuildHeight() + 2, getZ());
        // o dono entrando na bolha já pega tudo
        if (tickCount % 10 == 0) {
            for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(0.4))) {
                if (p.isAlive() && !p.isSpectator() && podeAbrir(p)) { abrir(p); return; }
            }
        }
    }

    @Override
    public InteractionResult interact(Player p, InteractionHand hand) {
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (podeAbrir(p)) {
            abrir(p);
            return InteractionResult.CONSUME;
        }
        ItemStack anel = anelFora();
        if (!anel.isEmpty()) {
            // o anel de fora é de quem pegar; com ele, a bolha abre
            if (!p.getInventory().add(anel.copy())) p.drop(anel.copy(), false);
            entityData.set(ANEL, ItemStack.EMPTY);
            level().playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1.4f);
            p.displayClientMessage(Component.translatable("bolha.lanterna.pegou_anel", nomeDono()).withStyle(s -> s.withColor(cor())), true);
            return InteractionResult.CONSUME;
        }
        p.displayClientMessage(Component.translatable("bolha.lanterna.trancada", nomeDono()).withStyle(ChatFormatting.GRAY), true);
        return InteractionResult.CONSUME;
    }

    private void abrir(Player p) {
        List<ItemStack> tudo = new ArrayList<>(itens);
        if (!anelFora().isEmpty()) tudo.add(anelFora().copy());
        for (ItemStack s : tudo) if (!p.getInventory().add(s.copy())) p.drop(s.copy(), false);
        itens.clear();
        level().playSound(null, blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.8f, 1.6f);
        p.displayClientMessage(Component.translatable("bolha.lanterna.aberta").withStyle(s -> s.withColor(cor())), true);
        discard();
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return true;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag t) {
        dono = t.hasUUID("dono") ? t.getUUID("dono") : null;
        entityData.set(COR, t.getInt("cor"));
        entityData.set(NOME, t.getString("nome"));
        entityData.set(ANEL, ItemStack.of(t.getCompound("anel")));
        itens.clear();
        ListTag lt = t.getList("itens", Tag.TAG_COMPOUND);
        for (int i = 0; i < lt.size(); i++) itens.add(ItemStack.of(lt.getCompound(i)));
        atualizarAmostra();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {
        if (dono != null) t.putUUID("dono", dono);
        t.putInt("cor", cor());
        t.putString("nome", nomeDono());
        t.put("anel", anelFora().save(new CompoundTag()));
        ListTag lt = new ListTag();
        for (ItemStack s : itens) lt.add(s.save(new CompoundTag()));
        t.put("itens", lt);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 128 * 128;
    }
}
