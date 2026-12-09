package com.lanterna.arauto;

import com.lanterna.network.ModNetwork;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

/**
 * 1.9.0: os poderes das entidades como energia sólida (com textura e animação), não partículas do Minecraft. O servidor
 * manda o efeito para quem está perto e o cliente desenha (client/entidades/EfeitosEnergia):
 * <ul>
 *  <li>ONDA: um anel de energia que se abre pelo chão, com uma parede que sobe e desce;</li>
 *  <li>GRITO: anéis que saem da boca e se abrem num cone, na direção do olhar;</li>
 *  <li>ESPINHOS: garras de cristal que rompem o chão em volta e afundam de novo;</li>
 *  <li>CORRENTES: tentáculos de energia que prendem um alvo e seguem os dois;</li>
 *  <li>IMPACTO: o golpe acertando (uma onda pequena e uma coluna curta).</li>
 * </ul>
 */
public record Efeito(int tipo, double x, double y, double z, float dx, float dy, float dz, int cor, float tam, int dur, int de, int ate) {
    public static final int ONDA = 0, GRITO = 1, ESPINHOS = 2, CORRENTES = 3, IMPACTO = 4, CHAMAS = 5, RASTRO = 6, FURIA = 7, ESPIRAL = 8, LUZ = 9, DOMO = 10, PORTAL = 11, CRISTAL = 12, MARTELO = 13, MURALHA = 14;

    public static void encode(Efeito m, FriendlyByteBuf b) {
        b.writeVarInt(m.tipo); b.writeDouble(m.x); b.writeDouble(m.y); b.writeDouble(m.z);
        b.writeFloat(m.dx); b.writeFloat(m.dy); b.writeFloat(m.dz); b.writeInt(m.cor); b.writeFloat(m.tam); b.writeVarInt(m.dur);
        b.writeVarInt(m.de + 1); b.writeVarInt(m.ate + 1);
    }

    public static Efeito decode(FriendlyByteBuf b) {
        return new Efeito(b.readVarInt(), b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat(), b.readFloat(), b.readFloat(),
                b.readInt(), b.readFloat(), b.readVarInt(), b.readVarInt() - 1, b.readVarInt() - 1);
    }

    public static void handle(Efeito m, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.client.entidades.EfeitosEnergia.receber(m));
        ctx.get().setPacketHandled(true);
    }

    /** Manda para todos a até 128 blocos. */
    public static void mandar(ServerLevel l, int tipo, Vec3 onde, Vec3 dir, int cor, float tam, int dur, int de, int ate) {
        if (ModNetwork.CHANNEL == null) return;
        ModNetwork.CHANNEL.send(PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(onde.x, onde.y, onde.z, 128, l.dimension())),
                new Efeito(tipo, onde.x, onde.y, onde.z, (float) dir.x, (float) dir.y, (float) dir.z, cor, tam, dur, de, ate));
    }

    public static void mandar(ServerLevel l, int tipo, Vec3 onde, int cor, float tam, int dur) {
        mandar(l, tipo, onde, Vec3.ZERO, cor, tam, dur, -1, -1);
    }
}
