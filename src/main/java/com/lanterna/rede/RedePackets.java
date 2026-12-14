package com.lanterna.rede;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public final class RedePackets {
    private RedePackets() {}

    /** Uma rede na lista do menu: nome, dono e se tem senha. */
    public record Item(String nome, String dono, boolean senha, boolean minha) {}

    public record Abrir(BlockPos pos, int tipo, String nome, boolean global, boolean central, boolean carregar, String infoJson, List<Item> redes) {
        public static void encode(Abrir m, FriendlyByteBuf b) {
            b.writeBlockPos(m.pos); b.writeVarInt(m.tipo); b.writeUtf(m.nome, 64); b.writeBoolean(m.global); b.writeBoolean(m.central);
            b.writeBoolean(m.carregar); b.writeUtf(m.infoJson, 4096);
            b.writeVarInt(m.redes.size());
            for (Item i : m.redes) { b.writeUtf(i.nome, 64); b.writeUtf(i.dono, 32); b.writeBoolean(i.senha); b.writeBoolean(i.minha); }
        }
        public static Abrir decode(FriendlyByteBuf b) {
            BlockPos pos = b.readBlockPos(); int tipo = b.readVarInt(); String nome = b.readUtf(64); boolean gl = b.readBoolean(), ce = b.readBoolean(),
                    ca = b.readBoolean(); String info = b.readUtf(4096);
            int n = Math.min(b.readVarInt(), 512);
            List<Item> l = new ArrayList<>();
            for (int i = 0; i < n; i++) l.add(new Item(b.readUtf(64), b.readUtf(32), b.readBoolean(), b.readBoolean()));
            return new Abrir(pos, tipo, nome, gl, ce, ca, info, l);
        }
        public static void handle(Abrir m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.client.rede.LigacaoScreen.abrir(m)));
            ctx.get().setPacketHandled(true);
        }
    }

    /** acao: "salvar" (papel e chunk), "criar" (nova rede com senha e já liga), "conectar", "desligar", "apagar". */
    public record Salvar(BlockPos pos, String acao, String nome, String senha, boolean central, boolean carregar) {
        public static void encode(Salvar m, FriendlyByteBuf b) {
            b.writeBlockPos(m.pos); b.writeUtf(m.acao, 16); b.writeUtf(m.nome, 64); b.writeUtf(m.senha, 64); b.writeBoolean(m.central); b.writeBoolean(m.carregar);
        }
        public static Salvar decode(FriendlyByteBuf b) {
            return new Salvar(b.readBlockPos(), b.readUtf(16), b.readUtf(64), b.readUtf(64), b.readBoolean(), b.readBoolean());
        }
        public static void handle(Salvar m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer sp = ctx.get().getSender();
                if (sp == null || sp.distanceToSqr(m.pos.getCenter()) > 64) return;
                if (!(sp.level().getBlockEntity(m.pos) instanceof LigacaoBE be) || !be.podeMexer(sp)) return;
                String n = m.nome.length() > 32 ? m.nome.substring(0, 32) : m.nome;
                String senha = m.senha.length() > 32 ? m.senha.substring(0, 32) : m.senha;
                Component res;
                switch (m.acao) {
                    case "criar" -> {
                        Component erro = Redes.get(sp.server).criar(sp, n, senha, be.tipoRede());
                        res = erro != null ? erro : be.conectar(sp, n, senha, m.central, m.carregar);
                        if (erro == null && res == null) res = Component.translatable("rede.lanterna.criada", n.trim());
                    }
                    case "conectar" -> {
                        res = be.conectar(sp, n, senha, m.central, m.carregar);
                        if (res == null) res = Component.translatable("rede.lanterna.conectado", be.nome);
                    }
                    case "desligar" -> { be.desligar(); res = Component.translatable("rede.lanterna.desligado"); }
                    case "apagar" -> res = Redes.get(sp.server).apagar(sp, n) ? Component.translatable("rede.lanterna.apagada", n)
                            : Component.translatable("rede.lanterna.erro.apagar");
                    default -> res = be.aplicar(sp, be.nome, m.central, m.carregar);
                }
                LigacaoBlock.abrirConfig(sp, be, res);
            });
            ctx.get().setPacketHandled(true);
        }
    }
}
