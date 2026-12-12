package com.lanterna.tradutor;

import com.lanterna.tradutor.server.Traducao;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * As mensagens entre o jogo do jogador e o servidor. Quem não tem o complemento consegue entrar no servidor
 * normalmente (só não vê os balões).
 */
public final class Rede {
    private static final String VERSAO = "2";
    public static final SimpleChannel CANAL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(TradutorMod.MODID, "main"), () -> VERSAO,
            NetworkRegistry.acceptMissingOr(VERSAO), NetworkRegistry.acceptMissingOr(VERSAO));

    public static void registrar() {
        int i = 0;
        CANAL.registerMessage(i++, Fala.class, Fala::escrever, Fala::ler, Fala::tratar, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CANAL.registerMessage(i++, Leitura.class, Leitura::escrever, Leitura::ler, Leitura::tratar, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CANAL.registerMessage(i++, Balao.class, Balao::escrever, Balao::ler, Balao::tratar, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CANAL.registerMessage(i++, Retorno.class, Retorno::escrever, Retorno::ler, Retorno::tratar, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CANAL.registerMessage(i++, Legenda.class, Legenda::escrever, Legenda::ler, Legenda::tratar, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void paraJogador(ServerPlayer p, Object msg) {
        CANAL.send(PacketDistributor.PLAYER.with(() -> p), msg);
    }

    /** Jogador -> servidor: o que o jogador falou (já em texto) e em que idioma. */
    public record Fala(String texto, String idioma) {
        public static final int MAX = 300;
        void escrever(FriendlyByteBuf b) { b.writeUtf(texto, MAX); b.writeUtf(idioma, 8); }
        static Fala ler(FriendlyByteBuf b) { return new Fala(b.readUtf(MAX), b.readUtf(8)); }
        void tratar(Supplier<NetworkEvent.Context> c) {
            ServerPlayer p = c.get().getSender();
            c.get().enqueueWork(() -> { if (p != null) Traducao.falou(p, texto, Idiomas.normalizar(idioma)); });
            c.get().setPacketHandled(true);
        }
    }

    /** Jogador -> servidor: em que idioma o jogo dele está (é nesse idioma que ele lê os balões). */
    public record Leitura(String idioma) {
        void escrever(FriendlyByteBuf b) { b.writeUtf(idioma, 8); }
        static Leitura ler(FriendlyByteBuf b) { return new Leitura(b.readUtf(8)); }
        void tratar(Supplier<NetworkEvent.Context> c) {
            ServerPlayer p = c.get().getSender();
            c.get().enqueueWork(() -> { if (p != null) Traducao.leitura(p, Idiomas.normalizar(idioma)); });
            c.get().setPacketHandled(true);
        }
    }

    /** Servidor -> jogador: um balão em cima de alguém. */
    public record Balao(int entidade, String texto, int cor, String idiomaOriginal, boolean traduzido) {
        void escrever(FriendlyByteBuf b) {
            b.writeVarInt(entidade); b.writeUtf(texto, 1000); b.writeInt(cor); b.writeUtf(idiomaOriginal, 8); b.writeBoolean(traduzido);
        }
        static Balao ler(FriendlyByteBuf b) {
            return new Balao(b.readVarInt(), b.readUtf(1000), b.readInt(), b.readUtf(8), b.readBoolean());
        }
        void tratar(Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.tradutor.client.Baloes.receber(this)));
            c.get().setPacketHandled(true);
        }
    }

    /**
     * Servidor -> quem falou: o que o anel entendeu e como ficou no outro idioma (ou por que não traduziu). Assim dá
     * para conferir a tradução mesmo jogando sozinho.
     */
    public record Retorno(String original, String idioma, String traducao, String erro) {
        void escrever(FriendlyByteBuf b) { b.writeUtf(original, 1000); b.writeUtf(idioma, 8); b.writeUtf(traducao, 1000); b.writeUtf(erro, 300); }
        static Retorno ler(FriendlyByteBuf b) { return new Retorno(b.readUtf(1000), b.readUtf(8), b.readUtf(1000), b.readUtf(300)); }
        void tratar(Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.tradutor.client.Baloes.retorno(this)));
            c.get().setPacketHandled(true);
        }
    }

    /** Servidor -> jogador: a fala de alguém que está na mesma ligação do comunicador (F4), para o holograma. */
    public record Legenda(java.util.UUID quem, String texto, int cor) {
        void escrever(FriendlyByteBuf b) { b.writeUUID(quem); b.writeUtf(texto, 1000); b.writeInt(cor); }
        static Legenda ler(FriendlyByteBuf b) { return new Legenda(b.readUUID(), b.readUtf(1000), b.readInt()); }
        void tratar(Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.tradutor.client.Baloes.legenda(this)));
            c.get().setPacketHandled(true);
        }
    }

    private Rede() {}
}
