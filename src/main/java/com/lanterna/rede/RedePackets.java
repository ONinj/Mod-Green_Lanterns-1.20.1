package com.lanterna.rede;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public final class RedePackets {
    private RedePackets() {}

    public record Abrir(BlockPos pos, int tipo, String nome, boolean central, boolean carregar, String infoJson) {
        public static void encode(Abrir m, FriendlyByteBuf b) {
            b.writeBlockPos(m.pos); b.writeVarInt(m.tipo); b.writeUtf(m.nome, 64); b.writeBoolean(m.central); b.writeBoolean(m.carregar); b.writeUtf(m.infoJson, 4096);
        }
        public static Abrir decode(FriendlyByteBuf b) {
            return new Abrir(b.readBlockPos(), b.readVarInt(), b.readUtf(64), b.readBoolean(), b.readBoolean(), b.readUtf(4096));
        }
        public static void handle(Abrir m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.client.rede.LigacaoScreen.abrir(m)));
            ctx.get().setPacketHandled(true);
        }
    }

    public record Salvar(BlockPos pos, String nome, boolean central, boolean carregar) {
        public static void encode(Salvar m, FriendlyByteBuf b) {
            b.writeBlockPos(m.pos); b.writeUtf(m.nome, 64); b.writeBoolean(m.central); b.writeBoolean(m.carregar);
        }
        public static Salvar decode(FriendlyByteBuf b) {
            return new Salvar(b.readBlockPos(), b.readUtf(64), b.readBoolean(), b.readBoolean());
        }
        public static void handle(Salvar m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer sp = ctx.get().getSender();
                if (sp == null || sp.distanceToSqr(m.pos.getCenter()) > 64) return;
                if (!(sp.level().getBlockEntity(m.pos) instanceof LigacaoBE be) || !be.podeMexer(sp)) return;
                String n = m.nome.length() > 32 ? m.nome.substring(0, 32) : m.nome;
                LigacaoBlock.abrirConfig(sp, be, be.aplicar(sp, n, m.central, m.carregar));
            });
            ctx.get().setPacketHandled(true);
        }
    }
}
