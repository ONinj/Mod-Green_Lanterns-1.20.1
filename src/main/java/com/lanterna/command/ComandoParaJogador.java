package com.lanterna.command;

import com.lanterna.LanternaMod;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/**
 * 1.4.3: todo comando do mod (/lantern e /guild) aceita, no fim, o nome de outro jogador, e roda como se esse jogador
 * tivesse digitado (as respostas voltam para quem digitou). Ex.: /lantern choose ring:green FulanoPlays.
 * Usar em outro jogador é só para operador.
 *
 * Feito depois de todos os comandos registrados (prioridade mais baixa): cada comando que termina ali ganha um último
 * argumento "jogador". Não entra onde já existe um argumento nesse ponto (para não confundir com números ou nomes).
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ComandoParaJogador {
    static final String ARG = "outro_jogador";

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void registrar(RegisterCommandsEvent e) {
        int n = 0;
        for (String raiz : new String[]{"lantern", "guild"}) {
            CommandNode<CommandSourceStack> r = e.getDispatcher().getRoot().getChild(raiz);
            if (r == null) continue;
            List<CommandNode<CommandSourceStack>> todos = new ArrayList<>();
            juntar(r, todos);
            for (CommandNode<CommandSourceStack> no : todos) if (no != r && adicionar(no)) n++;
        }
        LanternaMod.LOGGER.info("Lanterna: {} comandos aceitam o nome de outro jogador no fim", n);
    }

    private static void juntar(CommandNode<CommandSourceStack> no, List<CommandNode<CommandSourceStack>> l) {
        if (l.contains(no)) return;
        l.add(no);
        for (CommandNode<CommandSourceStack> c : no.getChildren()) juntar(c, l);
    }

    private static boolean adicionar(CommandNode<CommandSourceStack> no) {
        Command<CommandSourceStack> cmd = no.getCommand();
        if (cmd == null || no.getRedirect() != null || no.getChild(ARG) != null) return false;
        // já termina num jogador, ou já tem um argumento aqui: não mexe
        if (no instanceof ArgumentCommandNode<?, ?> a && a.getType() instanceof EntityArgument) return false;
        for (CommandNode<CommandSourceStack> c : no.getChildren()) if (c instanceof ArgumentCommandNode<?, ?>) return false;
        no.addChild(Commands.argument(ARG, EntityArgument.player())
                .requires(s -> s.hasPermission(2))
                .executes(c -> {
                    ServerPlayer alvo = EntityArgument.getPlayer(c, ARG);
                    CommandSourceStack s = c.getSource().withEntity(alvo).withPosition(alvo.position()).withRotation(alvo.getRotationVector())
                            .withLevel(alvo.serverLevel()).withPermission(Math.max(2, permissao(c.getSource())));
                    return cmd.run(c.copyFor(s));
                }).build());
        return true;
    }

    private static int permissao(CommandSourceStack s) {
        for (int i = 4; i > 0; i--) if (s.hasPermission(i)) return i;
        return 0;
    }

    private ComandoParaJogador() {}
}
