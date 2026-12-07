package com.lanterna.fonte;

import com.lanterna.baterias.Tropa;
import com.lanterna.network.ModNetwork;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.List;
import java.util.function.Supplier;

/**
 * 0.61.6: /lantern entity <nome|all|clear> [tamanho]: mostra a entidade emocional em luz na frente de quem usou o
 * comando (para prints, vídeos e para ver os modelos). É só a imagem: não anda, não luta, não salva no mundo e some
 * com /lantern entity clear (ou ao sair do jogo). Todos os jogadores na mesma dimensão veem.
 */
public final class ExibirEntidade {
    /** Nome do comando de cada Tropa (na ordem de Tropa.values()). */
    public static final List<String> NOMES = List.of("ion", "parallax", "butcher", "ophidian", "adara", "proselyte", "predator");

    public static LiteralArgumentBuilder<CommandSourceStack> comando() {
        return Commands.literal("entity").requires(s -> s.hasPermission(2))
                .then(Commands.argument("nome", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(java.util.stream.Stream.concat(NOMES.stream(), java.util.stream.Stream.of("all", "clear", "roar", "attack")), b))
                        .executes(c -> exec(c, 1f, true))
                        .then(Commands.argument("tamanho", FloatArgumentType.floatArg(0.2f, 200f)).executes(c -> exec(c, FloatArgumentType.getFloat(c, "tamanho"), true))
                                // 1.6.2: em carne (pele, o padrão) ou em energia
                                .then(Commands.literal("pele").executes(c -> exec(c, FloatArgumentType.getFloat(c, "tamanho"), true)))
                                .then(Commands.literal("energia").executes(c -> exec(c, FloatArgumentType.getFloat(c, "tamanho"), false)))));
    }

    private static int exec(CommandContext<CommandSourceStack> c, float tam, boolean pele) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        String nome = StringArgumentType.getString(c, "nome").toLowerCase();
        String dim = p.level().dimension().location().toString();
        var para = PacketDistributor.DIMENSION.with(() -> p.level().dimension());
        // 1.6.3: /lantern entity roar|attack: todas as entidades mostradas nesta dimensão rugem ou dão o bote
        if (nome.equals("roar") || nome.equals("attack")) {
            ModNetwork.CHANNEL.send(para, new Mostrar(dim, -1, 0, 0, 0, 0, 0, false, nome.equals("roar") ? 1 : 2));
            c.getSource().sendSuccess(() -> Component.translatable("cmd.lanterna.entity.acao"), false);
            return 1;
        }
        if (nome.equals("clear")) {
            ModNetwork.CHANNEL.send(para, new Mostrar(dim, -1, 0, 0, 0, 0, 0, false, 0));
            c.getSource().sendSuccess(() -> Component.translatable("cmd.lanterna.entity.limpo"), false);
            return 1;
        }
        Vec3 olhar = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 lado = new Vec3(-olhar.z, 0, olhar.x);
        float giro = 90 - p.getYRot();   // de perfil para quem olha
        if (nome.equals("all")) {
            for (int i = 0; i < 7; i++) {
                // num arco na frente do jogador, todas à mesma distância
                double a = Math.toRadians(p.getYRot() + (i - 3) * 17);
                Vec3 dir = new Vec3(-Math.sin(a), 0, Math.cos(a));
                Vec3 at = p.position().add(dir.scale(24 * tam)).add(0, 2 * tam, 0);
                ModNetwork.CHANNEL.send(para, new Mostrar(dim, i, at.x, at.y, at.z, 90 - (float) Math.toDegrees(a), tam, pele, 0));
            }
            c.getSource().sendSuccess(() -> Component.translatable("cmd.lanterna.entity.todas"), false);
            return 7;
        }
        int i = NOMES.indexOf(nome);
        if (i < 0) {
            for (Tropa t : Tropa.values()) if (t.nome.equals(nome)) i = t.ordinal();   // também aceita a cor: verde, amarelo...
        }
        if (i < 0) { c.getSource().sendFailure(Component.translatable("cmd.lanterna.entity.nao", String.join(", ", NOMES))); return 0; }
        // longe o bastante para caber inteira na tela (no tamanho 50 ela fica do tamanho de um planeta)
        Vec3 at = p.position().add(olhar.scale(9 * tam)).add(0, 2 * Math.min(tam, 3), 0);
        ModNetwork.CHANNEL.send(para, new Mostrar(dim, i, at.x, at.y, at.z, giro, tam, pele, 0));
        int ii = i;
        c.getSource().sendSuccess(() -> Component.translatable("cmd.lanterna.entity.ok", NOMES.get(ii)), false);
        return 1;
    }

    /** tropa = -1 limpa tudo nessa dimensão (ou, com acao 1/2, faz todas rugirem/atacarem). */
    public record Mostrar(String dim, int tropa, double x, double y, double z, float giro, float escala, boolean pele, int acao) {
        public static void encode(Mostrar m, FriendlyByteBuf b) {
            b.writeUtf(m.dim); b.writeVarInt(m.tropa + 1); b.writeDouble(m.x); b.writeDouble(m.y); b.writeDouble(m.z); b.writeFloat(m.giro); b.writeFloat(m.escala);
            b.writeBoolean(m.pele); b.writeVarInt(m.acao);
        }
        public static Mostrar decode(FriendlyByteBuf b) {
            return new Mostrar(b.readUtf(), b.readVarInt() - 1, b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat(), b.readFloat(), b.readBoolean(), b.readVarInt());
        }
        public static void handle(Mostrar m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.client.entidades.EntidadesBateria.exibir(m));
            ctx.get().setPacketHandled(true);
        }
    }

    private ExibirEntidade() {}
}
