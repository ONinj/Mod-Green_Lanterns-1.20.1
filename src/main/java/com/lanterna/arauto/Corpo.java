package com.lanterna.arauto;

import com.lanterna.network.ModNetwork;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

/**
 * 1.9.0: servidor → clientes: este mob (id) aparece com o corpo de uma entidade (com pele, animado) em vez do seu
 * desenho normal; é como o chefe das provas (a Sombra do Parallax) aparece. acao: 0 = só o corpo, 1 = rugir, 2 = atacar;
 * tropa -1 = voltar ao normal.
 */
public record Corpo(int id, int tropa, float escala, int acao) {
    public static void encode(Corpo m, FriendlyByteBuf b) { b.writeVarInt(m.id); b.writeVarInt(m.tropa + 1); b.writeFloat(m.escala); b.writeVarInt(m.acao); }
    public static Corpo decode(FriendlyByteBuf b) { return new Corpo(b.readVarInt(), b.readVarInt() - 1, b.readFloat(), b.readVarInt()); }
    public static void handle(Corpo m, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.client.entidades.CorposEntidade.receber(m));
        ctx.get().setPacketHandled(true);
    }

    /** Para quem vê o mob. */
    public static void mandar(Entity e, int tropa, float escala, int acao) {
        if (ModNetwork.CHANNEL != null) ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> e), new Corpo(e.getId(), tropa, escala, acao));
    }
}
