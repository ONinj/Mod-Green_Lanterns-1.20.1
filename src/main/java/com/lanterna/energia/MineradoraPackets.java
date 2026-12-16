package com.lanterna.energia;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** 2.14.0: o menu da Mineradora da guilda. */
public final class MineradoraPackets {
    private MineradoraPackets() {}

    public record Abrir(BlockPos pos, String ondeJson, String dono, int estado, int energia, int capacidade, int fe, int nivel,
                        int porLeva, int ciclo, int progresso, int integridade, String alvo, boolean pode, List<ItemStack> saida) {
        public static void encode(Abrir m, FriendlyByteBuf b) {
            b.writeBlockPos(m.pos); b.writeUtf(m.ondeJson, 2048); b.writeUtf(m.dono, 64);
            b.writeVarInt(m.estado); b.writeVarInt(m.energia); b.writeVarInt(m.capacidade); b.writeVarInt(m.fe); b.writeVarInt(m.nivel);
            b.writeVarInt(m.porLeva); b.writeVarInt(m.ciclo); b.writeVarInt(m.progresso); b.writeVarInt(m.integridade);
            b.writeUtf(m.alvo, 256); b.writeBoolean(m.pode);
            b.writeVarInt(m.saida.size());
            for (ItemStack s : m.saida) b.writeItem(s);
        }
        public static Abrir decode(FriendlyByteBuf b) {
            BlockPos pos = b.readBlockPos(); String onde = b.readUtf(2048); String dono = b.readUtf(64);
            int estado = b.readVarInt(), en = b.readVarInt(), cap = b.readVarInt(), fe = b.readVarInt(), nivel = b.readVarInt();
            int porLeva = b.readVarInt(), ciclo = b.readVarInt(), prog = b.readVarInt(), integ = b.readVarInt();
            String alvo = b.readUtf(256); boolean pode = b.readBoolean();
            int n = Math.min(b.readVarInt(), 27);
            List<ItemStack> l = new ArrayList<>();
            for (int i = 0; i < n; i++) l.add(b.readItem());
            return new Abrir(pos, onde, dono, estado, en, cap, fe, nivel, porLeva, ciclo, prog, integ, alvo, pode, l);
        }
        public static void handle(Abrir m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.client.energia.MineradoraScreen.abrir(m)));
            ctx.get().setPacketHandled(true);
        }
    }

    /** acao: "escolher" (alvo = id do item, vazio = Essência) ou "coletar". */
    public record Acao(BlockPos pos, String acao, String alvo) {
        public static void encode(Acao m, FriendlyByteBuf b) { b.writeBlockPos(m.pos); b.writeUtf(m.acao, 16); b.writeUtf(m.alvo, 256); }
        public static Acao decode(FriendlyByteBuf b) { return new Acao(b.readBlockPos(), b.readUtf(16), b.readUtf(256)); }
        public static void handle(Acao m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer sp = ctx.get().getSender();
                if (sp == null || sp.distanceToSqr(m.pos.getCenter()) > 100) return;
                if (!(sp.level().getBlockEntity(m.pos) instanceof MineradoraBE be)) return;
                if (m.acao.equals("escolher")) {
                    if (!be.escolher(sp, m.alvo))
                        sp.displayClientMessage(Component.translatable("energia.lanterna.mineradora.sem_permissao"), true);
                } else if (m.acao.equals("coletar")) be.coletar(sp);
                be.abrirMenu(sp);
            });
            ctx.get().setPacketHandled(true);
        }
    }
}
