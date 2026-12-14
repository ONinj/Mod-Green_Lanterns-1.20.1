package com.lanterna.rede;

import com.lanterna.guilda.Guilda;
import com.lanterna.guilda.Guildas;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Base dos blocos da Rede de Luz: nome da rede, dono, papel (central) e se mantém o chunk carregado. */
public abstract class LigacaoBE extends BlockEntity {
    public String nome = "";
    @Nullable public UUID dono;
    public boolean carregar;
    public boolean central;
    private String escopo;
    private int escopoIdade = 999;
    private boolean descarregando;

    protected LigacaoBE(BlockEntityType<?> t, BlockPos pos, BlockState s) {
        super(t, pos, s);
    }

    public abstract void tickServidor();

    /** Texto mostrado na tela de configuração. */
    public abstract Component info();

    /** 0 roteador, 1 receptor, 2 baú. */
    public abstract int tipo();

    /** dono/guilda + nome: só blocos com a mesma chave conversam. */
    @Nullable
    public String chave() {
        if (nome.isEmpty() || dono == null) return null;
        if (escopo == null || escopoIdade++ > 100) {
            escopoIdade = 0;
            Guildas gs = Guildas.get();
            Guilda g = gs == null ? null : gs.daJogador(dono);
            escopo = g != null ? "g:" + g.id : "p:" + dono;
        }
        return escopo + "|" + nome;
    }

    public boolean podeMexer(Player p) {
        if (dono == null || dono.equals(p.getUUID()) || p.hasPermissions(2)) return true;
        Guildas gs = Guildas.get();
        Guilda g = gs == null ? null : gs.daJogador(dono);
        return g != null && g.membros.containsKey(p.getUUID());
    }

    /** Aplica o que veio da tela. Devolve a mensagem de erro, ou null. */
    @Nullable
    public Component aplicar(ServerPlayer p, String novoNome, boolean novoCentral, boolean novoCarregar) {
        nome = novoNome.trim();
        escopo = null;
        if (tipo() == 2 && novoCentral && !nome.isEmpty()) {
            for (BauLigadoBE b : RedeLuz.daRede(chave(), BauLigadoBE.class))
                if (b != this && b.central) {
                    central = false;
                    mudou();
                    return Component.translatable("rede.lanterna.central_existe", nome);
                }
        }
        central = tipo() == 2 && novoCentral;
        if (carregar != novoCarregar && level instanceof ServerLevel sl) RedeLuz.carregar(sl, this, novoCarregar);
        carregar = novoCarregar;
        mudou();
        return null;
    }

    protected void mudou() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel sl) {
            RedeLuz.entrar(this);
            if (carregar) RedeLuz.carregar(sl, this, true);
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        descarregando = true;
        RedeLuz.sair(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        RedeLuz.sair(this);
        if (!descarregando && carregar && level instanceof ServerLevel sl) RedeLuz.carregar(sl, this, false);
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putString("nome", nome);
        if (dono != null) t.putUUID("dono", dono);
        t.putBoolean("carregar", carregar);
        t.putBoolean("central", central);
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        nome = t.getString("nome");
        dono = t.hasUUID("dono") ? t.getUUID("dono") : null;
        carregar = t.getBoolean("carregar");
        central = t.getBoolean("central");
        escopo = null;
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag t = super.getUpdateTag();
        t.putString("nome", nome);
        t.putBoolean("central", central);
        return t;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
