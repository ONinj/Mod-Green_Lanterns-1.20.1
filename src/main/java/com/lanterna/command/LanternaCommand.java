package com.lanterna.command;

import com.lanterna.capability.ModCapabilities;
import com.lanterna.capability.RingData;
import com.lanterna.corps.CorpsDefinition;
import com.lanterna.corps.CorpsManager;
import com.lanterna.power.RingPowers;
import com.lanterna.selection.OrangeClaim;
import com.lanterna.selection.SelectionManager;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Comandos de teste (precisa de permissão de operador / cheats ligados):
 *
 *   /lanterna escolher <tropa> [jogador]   roda a cerimônia de entrega
 *   /lanterna carga <valor>                define a carga do anel
 *   /lanterna remover                      tira o anel e devolve o item
 *   /lanterna resetar                      zera tudo para testar a seleção de novo
 */
public final class LanternaCommand {

    private static final SuggestionProvider<CommandSourceStack> CORPS =
            (ctx, builder) -> SharedSuggestionProvider.suggestResource(CorpsManager.ids(), builder);

    private static int pularSaga(CommandSourceStack src, net.minecraft.server.level.ServerPlayer p, String destino) {
        var msg = com.lanterna.saga.PularSaga.pular(p, destino);
        src.sendSuccess(() -> msg, true);
        return 1;
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("lantern")

                // Qualquer jogador: lista dos rituais
                .then(Commands.literal("repair").requires(src -> src.hasPermission(2))
                        .executes(ctx -> acabar(ctx.getSource(), 64))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(8, 128))
                                .executes(ctx -> acabar(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "radius")))))
                .then(Commands.literal("rituals")
                        .executes(LanternaCommand::rituals))
                // 1.4.2: operador: pula para uma saga/capítulo, contando o que vem antes como concluído
                .then(Commands.literal("saga").requires(src -> src.hasPermission(2)).then(Commands.literal("skip")
                        .then(Commands.argument("destination", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(com.lanterna.saga.PularSaga.DESTINOS, b))
                                .executes(c -> pularSaga(c.getSource(), c.getSource().getPlayerOrException(), com.mojang.brigadier.arguments.StringArgumentType.getString(c, "destination")))
                                .then(Commands.argument("player", net.minecraft.commands.arguments.EntityArgument.player())
                                        .executes(c -> pularSaga(c.getSource(), net.minecraft.commands.arguments.EntityArgument.getPlayer(c, "player"),
                                                com.mojang.brigadier.arguments.StringArgumentType.getString(c, "destination")))))))
                // 1.3.1: qualquer jogador: sai do hiperespaço na hora (socorro para o túnel preso)
                .then(Commands.literal("hyper").then(Commands.literal("exit").executes(c -> {
                    net.minecraft.server.level.ServerPlayer p = c.getSource().getPlayerOrException();
                    com.lanterna.space.Hiperespaco.cancelar(p, "comando");
                    c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.translatable("hiper.lanterna.cmd_sair"), false);
                    return 1;
                })))
                // 1.6.0: quem é o Arauto de cada entidade (qualquer jogador); prender de volta (operador)
                .then(Commands.literal("herald")
                        // 2.8.0: operador — zerar as esperas dos poderes; ligar/desligar "sem espera"
                        .then(Commands.literal("reset").requires(src -> src.hasPermission(2))
                                .executes(c -> com.lanterna.arauto.SemEspera.resetar(c.getSource().getPlayerOrException()))
                                .then(Commands.argument("target", net.minecraft.commands.arguments.EntityArgument.player())
                                        .executes(c -> com.lanterna.arauto.SemEspera.resetar(net.minecraft.commands.arguments.EntityArgument.getPlayer(c, "target")))))
                        .then(Commands.literal("devour").requires(src -> src.hasPermission(2))
                                .executes(c -> com.lanterna.parallax.Devorar.alternar(c.getSource().getPlayerOrException()))
                                .then(Commands.argument("target", net.minecraft.commands.arguments.EntityArgument.player())
                                        .executes(c -> com.lanterna.parallax.Devorar.alternar(net.minecraft.commands.arguments.EntityArgument.getPlayer(c, "target")))))
                        .then(Commands.literal("nocooldown").requires(src -> src.hasPermission(2))
                                .executes(c -> com.lanterna.arauto.SemEspera.alternar(c.getSource().getPlayerOrException()))
                                .then(Commands.argument("target", net.minecraft.commands.arguments.EntityArgument.player())
                                        .executes(c -> com.lanterna.arauto.SemEspera.alternar(net.minecraft.commands.arguments.EntityArgument.getPlayer(c, "target")))))
                        .executes(c -> { arautos(c.getSource()); return 1; })
                        // 1.6.1: qualquer jogador, dentro da Fonte: escolher o caminho (o texto clicável da prisão usa isto)
                        .then(Commands.literal("path").then(Commands.argument("which", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(new String[]{"trust", "force", "free", "break"}, b))
                                .executes(c -> com.lanterna.arauto.ArautoMissoes.caminho(c.getSource().getPlayerOrException(),
                                        Ingles.pt(com.mojang.brigadier.arguments.StringArgumentType.getString(c, "which"))))))
                        .then(Commands.literal("imprison").requires(src -> src.hasPermission(2))
                                .then(Commands.argument("entity", com.mojang.brigadier.arguments.StringArgumentType.word())
                                        .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                                java.util.Arrays.stream(com.lanterna.baterias.Tropa.values()).map(t -> Ingles.en(t.nome)), b))
                                        .executes(c -> {
                                            String t = Ingles.pt(com.mojang.brigadier.arguments.StringArgumentType.getString(c, "entity"));
                                            if (com.lanterna.arauto.Arautos.tropa(t) == null) return 0;
                                            com.lanterna.arauto.Arautos.prender(c.getSource().getServer(), t);
                                            c.getSource().sendSuccess(() -> Component.translatable("arauto.lanterna.preso", com.lanterna.arauto.Arautos.entidade(t)), true);
                                            return 1;
                                        })))
                        // 1.8.1: operador: fazer um jogador Arauto de uma entidade (ou tirar)
                        .then(Commands.literal("set").requires(src -> src.hasPermission(2))
                                .then(Commands.argument("player", net.minecraft.commands.arguments.EntityArgument.player())
                                        .then(Commands.argument("entity", com.mojang.brigadier.arguments.StringArgumentType.word())
                                                .suggests((c, b) -> SharedSuggestionProvider.suggest(java.util.Arrays.stream(com.lanterna.baterias.Tropa.values()).map(t -> Ingles.en(t.nome)), b))
                                                .executes(c -> com.lanterna.arauto.EscolhaArauto.definir(net.minecraft.commands.arguments.EntityArgument.getPlayer(c, "player"),
                                                        Ingles.pt(com.mojang.brigadier.arguments.StringArgumentType.getString(c, "entity")), "confianca"))
                                                .then(Commands.argument("mode", com.mojang.brigadier.arguments.StringArgumentType.word())
                                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(new String[]{"trust", "force", "full"}, b))
                                                        .executes(c -> com.lanterna.arauto.EscolhaArauto.definir(net.minecraft.commands.arguments.EntityArgument.getPlayer(c, "player"),
                                                                Ingles.pt(com.mojang.brigadier.arguments.StringArgumentType.getString(c, "entity")),
                                                                Ingles.pt(com.mojang.brigadier.arguments.StringArgumentType.getString(c, "mode"))))))))
                        .then(Commands.literal("remove").requires(src -> src.hasPermission(2))
                                .then(Commands.argument("player", net.minecraft.commands.arguments.EntityArgument.player())
                                        .then(Commands.argument("entity", com.mojang.brigadier.arguments.StringArgumentType.word())
                                                .suggests((c, b) -> SharedSuggestionProvider.suggest(java.util.Arrays.stream(com.lanterna.baterias.Tropa.values()).map(t -> Ingles.en(t.nome)), b))
                                                .executes(c -> com.lanterna.arauto.EscolhaArauto.remover(net.minecraft.commands.arguments.EntityArgument.getPlayer(c, "player"),
                                                        Ingles.pt(com.mojang.brigadier.arguments.StringArgumentType.getString(c, "entity")))))))
                        // 1.8.1: qualquer jogador: escolher a entidade e o tamanho da forma (a tela do Alt+B usa isto também)
                        .then(Commands.literal("size").then(Commands.argument("scale", com.mojang.brigadier.arguments.FloatArgumentType.floatArg(0.25f, 8f))
                                .executes(c -> { com.lanterna.arauto.EscolhaArauto.escolher(c.getSource().getPlayerOrException(), "",
                                        com.mojang.brigadier.arguments.FloatArgumentType.getFloat(c, "scale")); return 1; }))))
                // 1.3.1: qualquer jogador: seguir outro no hiperespaço (sem nome = parar)
                .then(Commands.literal("follow")
                        .executes(c -> { com.lanterna.space.Hiperespaco.seguir(c.getSource().getPlayerOrException(), ""); return 1; })
                        .then(Commands.argument("player", net.minecraft.commands.arguments.EntityArgument.player()).executes(c -> {
                            com.lanterna.space.Hiperespaco.seguir(c.getSource().getPlayerOrException(),
                                    net.minecraft.commands.arguments.EntityArgument.getPlayer(c, "player").getGameProfile().getName());
                            return 1;
                        })))

                // Daqui para baixo: só operador (cheats)
                .then(Commands.literal("mogo")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("reset").executes(c -> {
                            net.minecraft.server.level.ServerPlayer p = c.getSource().getPlayerOrException();
                            com.lanterna.mogo.ChamadoMogo.resetar(p);
                            c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.translatable("mogo.lanterna.cmd.resetado"), false);
                            return 1;
                        }))
                        .then(Commands.literal("jade").executes(c -> {
                            net.minecraft.server.level.ServerPlayer p = c.getSource().getPlayerOrException();
                            p.getInventory().add(new net.minecraft.world.item.ItemStack(com.lanterna.mogo.JadeViva.ITEM.get(), 3));
                            return 1;
                        }))
                        .then(Commands.literal("seal").executes(c -> {
                            net.minecraft.server.level.ServerPlayer p = c.getSource().getPlayerOrException();
                            net.minecraft.world.item.ItemStack s = p.getMainHandItem();
                            if (!com.lanterna.mogo.JadeViva.aceita(s)) {
                                c.getSource().sendFailure(net.minecraft.network.chat.Component.translatable("mogo.lanterna.cmd.sem_bateria"));
                                return 0;
                            }
                            com.lanterna.mogo.JadeViva.definir(s, com.lanterna.mogo.JadeViva.MAX);
                            c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.translatable("mogo.lanterna.jade.subiu.3"), false);
                            return 1;
                        }))
                        .then(Commands.literal("second").executes(c -> {
                            com.lanterna.mogo.SegundaChance.resetar(c.getSource().getPlayerOrException());
                            c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.translatable("commands.lanterna.mogo.segunda"), false);
                            return 1;
                        }))
                        .then(Commands.literal("go").executes(c -> {
                            com.lanterna.mogo.SegundaChance.chegar(c.getSource().getPlayerOrException());
                            return 1;
                        }))
                        .then(Commands.literal("mission").then(Commands.argument("n", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 6)).executes(c -> {
                            com.lanterna.mogo.MogoMissoes.pular(c.getSource().getPlayerOrException(), com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "n"));
                            return 1;
                        }))))

                .then(Commands.literal("hanks").requires(source -> source.hasPermission(2))
                        .then(Commands.literal("go").executes(c -> {
                            var p = c.getSource().getPlayerOrException();
                            var l = p.server.getLevel(com.lanterna.hanks.HanksMundo.DIM);
                            if (l != null) p.teleportTo(l, 0.5, 120, 6.5, 180, 20);
                            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 20 * 20, 0, false, false));
                            return 1;
                        }))
                        .then(Commands.literal("mission").then(Commands.argument("n", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 3)).executes(c -> {
                            com.lanterna.hanks.HanksMissoes.pular(c.getSource().getPlayerOrException(), com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "n"));
                            return 1;
                        }))))
                // 1.0.3: Hall dos Heróis (revelar o Primeiro Lanterna, esconder de novo, remontar)
                .then(Commands.literal("hall").requires(source -> source.hasPermission(2))
                        .then(Commands.literal("reveal").executes(c -> {
                            com.lanterna.hall.HallHerois.revelar(c.getSource().getServer(), true);
                            c.getSource().sendSuccess(() -> Component.translatable("hall.lanterna.cmd_revelado"), true);
                            return 1;
                        }))
                        .then(Commands.literal("hide").executes(c -> {
                            com.lanterna.hall.HallHerois.revelar(c.getSource().getServer(), false);
                            c.getSource().sendSuccess(() -> Component.translatable("hall.lanterna.cmd_escondido"), true);
                            return 1;
                        }))
                        .then(Commands.literal("rebuild").executes(c -> {
                            var p = c.getSource().getPlayerOrException();
                            com.lanterna.hall.HallHerois.refazer(p.server, p.level().dimension().location().getPath());
                            c.getSource().sendSuccess(() -> Component.translatable("hall.lanterna.cmd_refazer"), true);
                            return 1;
                        })))
                .then(Commands.literal("legendary").requires(source -> source.hasPermission(2))
                        .then(Commands.argument("id", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                        java.util.Arrays.stream(com.lanterna.lendarios.Lendario.values()).map(x -> x.id), b))
                                .then(Commands.literal("go").executes(c -> {
                                    var p = c.getSource().getPlayerOrException();
                                    var l = com.lanterna.lendarios.Lendario.byId(com.mojang.brigadier.arguments.StringArgumentType.getString(c, "id"));
                                    if (l == null) return 0;
                                    if (l.tipo == null) {
                                        var lv = p.server.getLevel(com.lanterna.hanks.HanksMundo.DIM);
                                        if (lv != null) p.teleportTo(lv, 0.5, 120, com.lanterna.hanks.HanksMundo.CIDADELA_Z + 30.5, 180, 20);
                                    } else {
                                        var lv = p.server.getLevel(l.tipo.dimension);
                                        int x = com.lanterna.lendarios.PlanetasLendarios.regiaoX(l), z = com.lanterna.lendarios.PlanetasLendarios.REGIAO_BASE;
                                        if (lv != null) p.teleportTo(lv, x + 0.5, 300, z + 40.5, 180, 30);
                                    }
                                    p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 20 * 25, 0, false, false));
                                    return 1;
                                }))
                                .then(Commands.literal("revive").executes(c -> {
                                    var l = com.lanterna.lendarios.Lendario.byId(com.mojang.brigadier.arguments.StringArgumentType.getString(c, "id"));
                                    if (l == null) return 0;
                                    var st = com.lanterna.lendarios.ArenaLendaria.estado(c.getSource().getServer(), l);
                                    st.volta = 0;
                                    st.vivo = false;
                                    com.lanterna.lendarios.ArenaLendaria.marcar(c.getSource().getServer());
                                    c.getSource().getPlayerOrException().getPersistentData().remove("lanterna_duelo_" + l.id);
                                    return 1;
                                }))))

                .then(Commands.literal("frenzy").requires(source -> source.hasPermission(2))
                        .executes(c -> { com.lanterna.morte.Frenesi.comecar(c.getSource().getPlayerOrException()); return 1; })
                        .then(Commands.literal("stop").executes(c -> { com.lanterna.morte.Frenesi.acabar(c.getSource().getPlayerOrException(), true); return 1; })))
                .then(Commands.literal("orange").requires(source -> source.hasPermission(2))
                        .executes(c -> laranja(c, null))
                        .then(Commands.literal("single").executes(c -> laranja(c, true)))
                        .then(Commands.literal("many").executes(c -> laranja(c, false)))
                        .then(Commands.literal("unlock").executes(c -> {
                            OrangeClaim claim = OrangeClaim.get(c.getSource().getServer());
                            claim.release();
                            c.getSource().sendSuccess(() -> Component.translatable("command.lanterna.laranja.liberado"), true);
                            return 1;
                        })))

                .then(Commands.literal("choose")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.argument("corps", ResourceLocationArgument.id())
                                .suggests(CORPS)
                                .executes(ctx -> choose(ctx, ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> choose(ctx, EntityArgument.getPlayer(ctx, "player"))))))

                .then(Commands.literal("charge")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.argument("value", IntegerArgumentType.integer(0))
                                .executes(LanternaCommand::setCharge)))

                .then(Commands.literal("remove")
                        .requires(source -> source.hasPermission(2))
                        .executes(LanternaCommand::remove))

                .then(Commands.literal("reset")
                        .requires(source -> source.hasPermission(2))
                        .executes(LanternaCommand::reset))

                // ---- Espécies, naves, nível (para testar) ----
                .then(Commands.literal("spawn").requires(src -> src.hasPermission(2))
                        .then(Commands.argument("species", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(java.util.Arrays.stream(com.lanterna.especies.Especie.values()).map(e -> e.id), b))
                                .executes(c -> spawnNpc(c, ""))
                                .then(Commands.argument("options", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                                        .executes(c -> spawnNpc(c, com.mojang.brigadier.arguments.StringArgumentType.getString(c, "options"))))))
                .then(Commands.literal("xp").requires(src -> src.hasPermission(2))
                        .then(Commands.argument("points", IntegerArgumentType.integer(0))
                                .executes(c -> {
                                    com.lanterna.tropa.Nivel.addXp(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "points"),
                                            Component.literal("comando"));
                                    return 1;
                                })))
                .then(Commands.literal("level").requires(src -> src.hasPermission(2))
                        .then(Commands.literal("set")
                                .then(Commands.argument("target", EntityArgument.player())
                                        .then(Commands.argument("level", IntegerArgumentType.integer(1, com.lanterna.tropa.Nivel.MAX))
                                                .executes(c -> {
                                                    ServerPlayer alvo = EntityArgument.getPlayer(c, "target");
                                                    com.lanterna.tropa.Nivel.definir(alvo, IntegerArgumentType.getInteger(c, "level"));
                                                    c.getSource().sendSuccess(() -> Component.literal(alvo.getGameProfile().getName() + ": nível " + com.lanterna.tropa.Nivel.nivel(alvo)), true);
                                                    return 1;
                                                }))))
                        .then(Commands.literal("remove")
                                .then(Commands.argument("target", EntityArgument.player())
                                        .then(Commands.argument("amount", IntegerArgumentType.integer(1, com.lanterna.tropa.Nivel.MAX))
                                                .executes(c -> {
                                                    ServerPlayer alvo = EntityArgument.getPlayer(c, "target");
                                                    com.lanterna.tropa.Nivel.definir(alvo, com.lanterna.tropa.Nivel.nivel(alvo) - IntegerArgumentType.getInteger(c, "amount"));
                                                    c.getSource().sendSuccess(() -> Component.literal(alvo.getGameProfile().getName() + ": nível " + com.lanterna.tropa.Nivel.nivel(alvo)), true);
                                                    return 1;
                                                })))))
                .then(Commands.literal("encounter").requires(src -> src.hasPermission(2))
                        .then(Commands.argument("type", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(Ingles.en(new String[]{"pirata", "capitania", "patrulha", "inimiga", "cargueiro", "destrocos"}), b))
                                .executes(c -> {
                                    com.lanterna.tropa.Encontros.forcar(c.getSource().getPlayerOrException(),
                                            Ingles.pt(com.mojang.brigadier.arguments.StringArgumentType.getString(c, "type")));
                                    return 1;
                                })))
                .then(Commands.literal("interior").requires(src -> src.hasPermission(2))
                        .executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            var naves = p.level().getEntitiesOfClass(com.lanterna.naves.NaveEntity.class, p.getBoundingBox().inflate(48),
                                    n -> n.tipo().interior() != null);
                            if (naves.isEmpty()) return 0;
                            com.lanterna.naves.NaveInterior.entrar(p, naves.get(0));
                            return 1;
                        }))
                .then(Commands.literal("contracts").requires(src -> src.hasPermission(2))
                        .executes(c -> {
                            com.lanterna.tropa.Contratos.abrirQuadro(c.getSource().getPlayerOrException(), true);
                            return 1;
                        }))

                // ---- Lore (para testar) ----
                .then(Commands.literal("mission").requires(source -> source.hasPermission(2))
                        .then(Commands.argument("id", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                        com.lanterna.mission.Missions.all().stream().map(com.lanterna.mission.Mission::id), b))
                                .executes(c -> {
                                    com.lanterna.mission.MissionManager.start(c.getSource().getPlayerOrException(),
                                            com.mojang.brigadier.arguments.StringArgumentType.getString(c, "id"));
                                    return 1;
                                })))
                .then(Commands.literal("convert").requires(source -> source.hasPermission(2))
                        .then(Commands.argument("player", net.minecraft.commands.arguments.EntityArgument.player())
                                .executes(c -> {
                                    var alvo = net.minecraft.commands.arguments.EntityArgument.getPlayer(c, "player");
                                    var d = com.lanterna.mission.LoreCapability.get(alvo).orElse(null);
                                    var r = com.lanterna.capability.ModCapabilities.get(alvo).orElse(null);
                                    if (d == null || r == null || !r.hasRing()) {
                                        c.getSource().sendFailure(net.minecraft.network.chat.Component.translatable("command.lanterna.converter_sem_anel", alvo.getDisplayName()));
                                        return 0;
                                    }
                                    if (com.lanterna.combate.Supremos.supremo(r.corps())) {
                                        c.getSource().sendFailure(net.minecraft.network.chat.Component.translatable("command.lanterna.converter_supremo", alvo.getDisplayName()));
                                        return 0;
                                    }
                                    com.lanterna.morte.Corrupcao.converter(alvo, d);
                                    c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.translatable("command.lanterna.converter", alvo.getDisplayName()), true);
                                    return 1;
                                })))
                .then(Commands.literal("blackring").requires(source -> source.hasPermission(2))
                        .executes(c -> {
                            String dono = com.lanterna.morte.AnelPreto.nomeDono(c.getSource().getServer());
                            c.getSource().sendSuccess(() -> dono == null ? net.minecraft.network.chat.Component.translatable("command.lanterna.anelpreto_livre")
                                    : net.minecraft.network.chat.Component.translatable("command.lanterna.anelpreto_dono", dono), false);
                            return 1;
                        })
                        .then(Commands.literal("free").executes(c -> {
                            com.lanterna.morte.AnelPreto.liberar(c.getSource().getServer());
                            c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.translatable("command.lanterna.anelpreto_liberado"), true);
                            return 1;
                        })))
                .then(Commands.literal("corruption").requires(source -> source.hasPermission(2))
                        .then(Commands.argument("level", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 3))
                                .executes(c -> {
                                    var sp = c.getSource().getPlayerOrException();
                                    int n = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "level");
                                    // 0.51: 1 e 2 são os estágios da corrupção (com a linha da Purificação), 3 é o Portador Negro
                                    if (n == 1 || n == 2) com.lanterna.mission.LoreCapability.get(sp).ifPresent(d -> { if (d.morte() < 2) com.lanterna.morte.Corrupcao.corromper(sp, d); });
                                    com.lanterna.morte.Corrupcao.marcarAnel(sp, n);
                                    c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.translatable("command.lanterna.corrupcao", n), false);
                                    return 1;
                                })))
                .then(Commands.literal("affinity").requires(source -> source.hasPermission(2))
                        .then(Commands.argument("points", com.mojang.brigadier.arguments.IntegerArgumentType.integer())
                                .executes(c -> {
                                    com.lanterna.construct.Affinity.add(c.getSource().getPlayerOrException(),
                                            com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "points"));
                                    return 1;
                                })))
                // 0.59.1: emoções instáveis e imersão (status para todos; provocar/imersao para testes)
                .then(Commands.literal("emotion")
                        .executes(c -> { ServerPlayer p = c.getSource().getPlayerOrException(); p.sendSystemMessage(com.lanterna.emocao.Instabilidade.status(p)); return 1; })
                        .then(Commands.literal("provoke").requires(source -> source.hasPermission(2))
                                .executes(c -> { com.lanterna.emocao.Instabilidade.provocar(c.getSource().getPlayerOrException()); return 1; }))
                        .then(Commands.literal("mastery").requires(source -> source.hasPermission(2))
                                .then(Commands.argument("value", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 100))
                                        .executes(c -> { com.lanterna.emocao.Instabilidade.definirMaestria(c.getSource().getPlayerOrException(),
                                                com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "value")); return 1; })))
                        .then(Commands.literal("immersion").requires(source -> source.hasPermission(2))
                                .then(Commands.argument("seconds", com.mojang.brigadier.arguments.IntegerArgumentType.integer())
                                        .executes(c -> { com.lanterna.emocao.Instabilidade.somarImersao(c.getSource().getPlayerOrException(),
                                                com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "seconds")); return 1; }))))
                .then(Commands.literal("respect").requires(source -> source.hasPermission(2))
                        .then(Commands.argument("race", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .then(Commands.argument("value", com.mojang.brigadier.arguments.IntegerArgumentType.integer())
                                        .executes(c -> {
                                            ServerPlayer p = c.getSource().getPlayerOrException();
                                            com.lanterna.mission.LoreCapability.get(p).ifPresent(d -> d.addRep(
                                                    com.mojang.brigadier.arguments.StringArgumentType.getString(c, "race"),
                                                    com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "value")));
                                            return 1;
                                        }))))
                .then(Commands.literal("genesis").requires(source -> source.hasPermission(2))
                        .executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            com.lanterna.mission.LoreCapability.get(p).ifPresent(d -> d.setGeneseRevealed(true));
                            return 1;
                        }))
                .then(Commands.literal("rebuild").requires(source -> source.hasPermission(2))
                        .executes(c -> Reconstruir.executar(c.getSource().getPlayerOrException())))
                .then(com.lanterna.fonte.ExibirEntidade.comando()));
    }

    private static int choose(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        ResourceLocation corpsLido = ResourceLocationArgument.getId(ctx, "corps");
        ResourceLocation corpsId = CorpsManager.exists(corpsLido) || !CorpsManager.exists(com.lanterna.LanternaMod.id(corpsLido.getPath())) ? corpsLido : com.lanterna.LanternaMod.id(corpsLido.getPath());
        // 1.4.3: aceita também "green" e "ring:green" (vira lanterna:green)
        if (!CorpsManager.exists(corpsId)) {
            ctx.getSource().sendFailure(Component.translatable("command.lanterna.unknown_corps", corpsId.toString()));
            return 0;
        }
        if (!SelectionManager.startSelection(target, corpsId)) {
            ctx.getSource().sendFailure(Component.translatable("command.lanterna.cannot_choose"));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable("command.lanterna.chosen",
                target.getDisplayName(), Component.translatable(CorpsDefinition.nameKey(corpsId))), true);
        return 1;
    }

    private static int setCharge(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        RingData data = ModCapabilities.get(player).orElse(null);
        if (data == null || !data.hasRing()) {
            ctx.getSource().sendFailure(Component.translatable("message.lanterna.battery_no_ring"));
            return 0;
        }
        RingPowers.setCharge(player, data, IntegerArgumentType.getInteger(ctx, "value"));
        RingPowers.sync(player, data);
        ctx.getSource().sendSuccess(() -> Component.translatable("command.lanterna.charge_set", data.charge(), data.maxCharge()), false);
        return 1;
    }

    private static int remove(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ItemStack ring = RingPowers.removeRing(player);
        if (ring.isEmpty()) {
            ctx.getSource().sendFailure(Component.translatable("message.lanterna.battery_no_ring"));
            return 0;
        }
        if (!player.getInventory().add(ring)) player.drop(ring, false);
        ctx.getSource().sendSuccess(() -> Component.translatable("command.lanterna.removed"), false);
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        RingData data = ModCapabilities.get(player).orElse(null);
        if (data == null) return 0;
        RingPowers.removeRing(player); // o anel e a bateria somem (é só para testes)
        com.lanterna.power.EquipmentHelper.take(player, RingData.BATTERY_SLOT);
        data.unequip();
        data.clearPending();
        data.resetRage();
        data.setEverChosen(false);
        data.resetRituals();
        OrangeClaim claim = OrangeClaim.get(player.server);
        if (player.getUUID().equals(claim.owner())) claim.release();
        com.lanterna.selection.CallingEvents.reset(player);
        RingPowers.applyFlightAbility(player, data);
        RingPowers.sync(player, data);
        // Lore também volta ao começo (missões, respeito, presets)
        com.lanterna.mission.LoreCapability.get(player).ifPresent(lore -> {
            lore.deserializeNBT(new net.minecraft.nbt.CompoundTag());
            com.lanterna.mission.MissionManager.sync(player, lore);
        });
        ctx.getSource().sendSuccess(() -> Component.translatable("command.lanterna.reset"), false);
        return 1;
    }

    /** /lanterna laranja [unico|varios]: um só Lanterna Laranja por mundo, ou quantos quiserem. */
    private static int laranja(CommandContext<CommandSourceStack> ctx, @org.jetbrains.annotations.Nullable Boolean unico) {
        OrangeClaim claim = OrangeClaim.get(ctx.getSource().getServer());
        if (unico != null) claim.setUnico(unico);
        String dono = "-";
        if (claim.owner() != null) {
            var p = ctx.getSource().getServer().getPlayerList().getPlayer(claim.owner());
            dono = p != null ? p.getGameProfile().getName()
                    : ctx.getSource().getServer().getProfileCache().get(claim.owner()).map(com.mojang.authlib.GameProfile::getName).orElse(claim.owner().toString().substring(0, 8));
        }
        String d = dono;
        ctx.getSource().sendSuccess(() -> Component.translatable(claim.unico() ? "command.lanterna.laranja.unico" : "command.lanterna.laranja.varios", d), unico != null);
        return 1;
    }

    /** /lanterna spawn <espécie> [papel=lanterna|pirata|capitao|mercador] [tropa=green..] [roupa=...|nenhuma] [pele=1..3] [oficial] [corrompido] */
    private static int spawnNpc(CommandContext<CommandSourceStack> ctx, String opts) throws CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        var esp = com.lanterna.especies.Especie.byId(com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "species"));
        var papel = esp.papel != null ? esp.papel : com.lanterna.especies.Especie.Papel.LANTERNA;
        com.lanterna.corps.BuiltinCorps corps = esp.tropa;
        String roupa = null;
        int pele = 1;
        boolean oficial = false, corrompido = false, roupaSet = false;
        for (String o : opts.split(" ")) {
            if (o.isBlank()) continue;
            String[] kv = o.split("=", 2);
            kv[0] = Ingles.pt(kv[0]);
            if (kv.length > 1) kv[1] = Ingles.pt(kv[1]);
            switch (kv[0]) {
                case "papel" -> papel = com.lanterna.especies.Especie.Papel.byId(kv[1]);
                case "tropa" -> { for (var c : com.lanterna.corps.BuiltinCorps.values()) if (c.id().getPath().equals(kv[1])) corps = c; }
                case "roupa" -> { roupa = kv[1].equals("nenhuma") ? null : kv[1]; roupaSet = true; }
                case "pele" -> pele = Integer.parseInt(kv[1]);
                case "oficial" -> oficial = true;
                case "corrompido" -> corrompido = true;
                default -> {}
            }
        }
        if (papel != com.lanterna.especies.Especie.Papel.LANTERNA) corps = null;
        else if (corps == null) corps = com.lanterna.corps.BuiltinCorps.GREEN;
        if (!roupaSet) roupa = switch (papel) {
            case LANTERNA -> "roupa_tropa_" + corps.id().getPath();
            case PIRATA -> "roupa_pirata";
            case CAPITAO -> "roupa_capitao";
            case MERCADOR -> "roupa_mercador";
        };
        var e = new com.lanterna.especies.LanternaEntity(com.lanterna.especies.EspeciesEntities.LANTERNA_NPC.get(), p.level());
        e.setup(esp, pele, papel, corps, roupa, oficial, corrompido);
        e.moveTo(p.getX() + p.getLookAngle().x * 3, p.getY(), p.getZ() + p.getLookAngle().z * 3, p.getYRot() + 180, 0);
        p.level().addFreshEntity(e);
        return 1;
    }

    private static final String[] RITUAL_ORDER = {"green", "red", "yellow", "blue", "violet", "indigo", "orange", "black", "white"};

    private static int rituals(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        source.sendSuccess(() -> Component.translatable("ritual.lanterna.header").withStyle(s -> s.withBold(true)), false);
        for (String corps : RITUAL_ORDER) {
            ResourceLocation id = new ResourceLocation("lanterna", corps);
            int color = com.lanterna.corps.BuiltinCorps.colorOf(id);
            source.sendSuccess(() -> Component.literal("\u25C6 ").withStyle(s -> s.withColor(color))
                    .append(Component.translatable(CorpsDefinition.fullNameKey(id)).withStyle(s -> s.withColor(color).withBold(true)))
                    .append(Component.literal(": "))
                    .append(Component.translatable("ritual.lanterna." + corps + ".how")), false);
        }
        // Outros caminhos na Terra
        int signs = source.getEntity() instanceof net.minecraft.world.entity.player.Player p
                ? com.lanterna.selection.CallingEvents.count(p) : 0;
        int needed = com.lanterna.LanternaConfig.CALL_REQUIRED.get();
        source.sendSuccess(() -> Component.literal("\u2726 ").withStyle(net.minecraft.ChatFormatting.WHITE)
                .append(Component.translatable("ritual.lanterna.call.title").withStyle(s -> s.withBold(true)))
                .append(Component.literal(": "))
                .append(Component.translatable("ritual.lanterna.call.how", signs, needed)), false);
        source.sendSuccess(() -> Component.literal("\u2726 ").withStyle(net.minecraft.ChatFormatting.DARK_GRAY)
                .append(Component.translatable("ritual.lanterna.fallen.title").withStyle(s -> s.withBold(true)))
                .append(Component.literal(": "))
                .append(Component.translatable("ritual.lanterna.fallen.how")), false);
        return 1;
    }

    private LanternaCommand() {}

    /**
     * Conserta construções já geradas em volta de quem chamou: vidros finos, grades, cercas, muros e escadas refazem as
     * ligações com os vizinhos, e lampiões ou tochas soltos são presos (corrente, poste ou parede).
     */
    private static int acabar(net.minecraft.commands.CommandSourceStack src, int raio) {
        net.minecraft.server.level.ServerLevel l = src.getLevel();
        net.minecraft.core.BlockPos c = net.minecraft.core.BlockPos.containing(src.getPosition());
        int ligados = 0, presos = 0;
        var m = new net.minecraft.core.BlockPos.MutableBlockPos();
        java.util.List<net.minecraft.core.BlockPos> soltos = new java.util.ArrayList<>();
        for (int x = c.getX() - raio; x <= c.getX() + raio; x++) for (int z = c.getZ() - raio; z <= c.getZ() + raio; z++) {
            if (!l.hasChunkAt(m.set(x, c.getY(), z))) continue;
            for (int y = Math.max(l.getMinBuildHeight(), c.getY() - 24); y <= Math.min(l.getMaxBuildHeight() - 1, c.getY() + 48); y++) {
                net.minecraft.world.level.block.state.BlockState st = l.getBlockState(m.set(x, y, z));
                if (com.lanterna.cidade.Acabamento.pendurado(st)) soltos.add(m.immutable());
                else if (com.lanterna.cidade.Acabamento.conectavel(st)) {
                    net.minecraft.world.level.block.state.BlockState n = net.minecraft.world.level.block.Block.updateFromNeighbourShapes(st, l, m);
                    if (n != st && !n.isAir()) { l.setBlock(m, n, 2); ligados++; }
                }
            }
        }
        for (net.minecraft.core.BlockPos p : soltos) {
            net.minecraft.world.level.block.state.BlockState antes = l.getBlockState(p);
            com.lanterna.cidade.Acabamento.prender(p, l::getBlockState, (q, st) -> l.setBlock(q, st, 2));
            if (l.getBlockState(p) != antes || l.getBlockState(p.above()) != antes) presos++;
        }
        final int a = ligados, b = presos;
        src.sendSuccess(() -> Component.translatable("commands.lanterna.acabar", raio, a, b), true);
        return a + b;
    }

    /** 1.6.0: a lista das entidades: presa (com a força do selo) ou com Arauto (quem, como e quanto). */
    private static void arautos(CommandSourceStack src) {
        var d = com.lanterna.arauto.ArautoDados.get(src.getServer());
        src.sendSuccess(() -> Component.translatable("arauto.lanterna.lista").withStyle(net.minecraft.ChatFormatting.GOLD), false);
        for (var t : com.lanterna.baterias.Tropa.values()) {
            var ag = src.getServer().overworld().getGameTime();
            Component linha = d.errante(t.nome)
                    ? (ag < d.volta(t.nome) ? Component.translatable("arauto.lanterna.lista_volta", com.lanterna.arauto.Arautos.entidade(t.nome), (d.volta(t.nome) - ag) / 1200 + 1)
                        : Component.translatable("arauto.lanterna.lista_errante", com.lanterna.arauto.Arautos.entidade(t.nome),
                            (int) com.lanterna.arauto.PoderesArauto.ondeVaga(t, ag).x, (int) com.lanterna.arauto.PoderesArauto.ondeVaga(t, ag).z))
                    : d.livre(t.nome)
                    ? Component.translatable("arauto.lanterna.lista_livre", com.lanterna.arauto.Arautos.entidade(t.nome), d.nome(t.nome),
                        Component.translatable("arauto.lanterna.modo." + d.modo(t.nome)), Math.round(d.forca(t.nome)))
                    : Component.translatable("arauto.lanterna.lista_presa", com.lanterna.arauto.Arautos.entidade(t.nome),
                        Math.round(com.lanterna.fonte.Selo.forca(src.getServer(), t.nome)));
            src.sendSuccess(() -> linha.copy().withStyle(s -> s.withColor(t.cor)), false);
        }
    }
}
