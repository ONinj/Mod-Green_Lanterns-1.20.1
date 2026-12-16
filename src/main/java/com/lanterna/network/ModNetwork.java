package com.lanterna.network;

import com.lanterna.LanternaMod;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetwork {
    /**
     * 2.13.10: a versão da conexão é a própria versão do mod. Antes ela ficou parada em "31" desde a 1.0.3, e um jogo e
     * um servidor com versões diferentes se conectavam mas não se entendiam (o jogador ficava no limbo e caía). Agora
     * versões diferentes são recusadas logo na entrada, com a mensagem de canal incompatível mostrando as duas versões.
     */
    private static final String VERSION = net.minecraftforge.fml.ModList.get().getModContainerById(LanternaMod.MODID)
            .map(c -> c.getModInfo().getVersion().toString()).orElse("31");
    public static SimpleChannel CHANNEL;

    public static void register() {
        CHANNEL = NetworkRegistry.newSimpleChannel(
                LanternaMod.id("main"),
                () -> VERSION,
                VERSION::equals,
                VERSION::equals);

        int id = 0;

        CHANNEL.messageBuilder(SyncRingDataPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncRingDataPacket::encode)
                .decoder(SyncRingDataPacket::decode)
                .consumerMainThread(SyncRingDataPacket::handle)
                .add();

        CHANNEL.messageBuilder(SelectionCutscenePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SelectionCutscenePacket::encode)
                .decoder(SelectionCutscenePacket::decode)
                .consumerMainThread(SelectionCutscenePacket::handle)
                .add();
        CHANNEL.messageBuilder(com.lanterna.mogo.ChamadoPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.mogo.ChamadoPacket::encode)
                .decoder(com.lanterna.mogo.ChamadoPacket::decode)
                .consumerMainThread(com.lanterna.mogo.ChamadoPacket::handle)
                .add();

        CHANNEL.messageBuilder(com.lanterna.space.VisaoLonge.Pacote.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.space.VisaoLonge.Pacote::encode)
                .decoder(com.lanterna.space.VisaoLonge.Pacote::decode)
                .consumerMainThread(com.lanterna.space.VisaoLonge.Pacote::handle)
                .add();

        CHANNEL.messageBuilder(com.lanterna.hanks.HanksOrbita.Pacote.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.hanks.HanksOrbita.Pacote::encode)
                .decoder(com.lanterna.hanks.HanksOrbita.Pacote::decode)
                .consumerMainThread(com.lanterna.hanks.HanksOrbita.Pacote::handle)
                .add();

        CHANNEL.messageBuilder(com.lanterna.mogo.MogoOrbita.Pacote.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.mogo.MogoOrbita.Pacote::encode)
                .decoder(com.lanterna.mogo.MogoOrbita.Pacote::decode)
                .consumerMainThread(com.lanterna.mogo.MogoOrbita.Pacote::handle)
                .add();

        CHANNEL.messageBuilder(com.lanterna.mogo.MogoDefesa.Raio.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.mogo.MogoDefesa.Raio::encode)
                .decoder(com.lanterna.mogo.MogoDefesa.Raio::decode)
                .consumerMainThread(com.lanterna.mogo.MogoDefesa.Raio::handle)
                .add();

        CHANNEL.messageBuilder(com.lanterna.mogo.MogoRastro.Pacote.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.mogo.MogoRastro.Pacote::encode)
                .decoder(com.lanterna.mogo.MogoRastro.Pacote::decode)
                .consumerMainThread(com.lanterna.mogo.MogoRastro.Pacote::handle)
                .add();

        CHANNEL.messageBuilder(com.lanterna.morte.Frenesi.Pacote.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.morte.Frenesi.Pacote::encode)
                .decoder(com.lanterna.morte.Frenesi.Pacote::decode)
                .consumerMainThread(com.lanterna.morte.Frenesi.Pacote::handle)
                .add();

        CHANNEL.messageBuilder(ToggleFlightPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ToggleFlightPacket::encode)
                .decoder(ToggleFlightPacket::decode)
                .consumerMainThread(ToggleFlightPacket::handle)
                .add();

        CHANNEL.messageBuilder(PocketRechargePacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(PocketRechargePacket::encode)
                .decoder(PocketRechargePacket::decode)
                .consumerMainThread(PocketRechargePacket::handle)
                .add();

        CHANNEL.messageBuilder(com.lanterna.cidade.Layout.Pacote.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.cidade.Layout.Pacote::encode).decoder(com.lanterna.cidade.Layout.Pacote::decode)
                .consumerMainThread(com.lanterna.cidade.Layout.Pacote::handle).add();
        CHANNEL.messageBuilder(TogglePowerPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(TogglePowerPacket::encode)
                .decoder(TogglePowerPacket::decode)
                .consumerMainThread(TogglePowerPacket::handle)
                .add();

        CHANNEL.messageBuilder(OpenLanternMenuPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(OpenLanternMenuPacket::encode)
                .decoder(OpenLanternMenuPacket::decode)
                .consumerMainThread(OpenLanternMenuPacket::handle)
                .add();

        CHANNEL.messageBuilder(RechargeAnimPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(RechargeAnimPacket::encode)
                .decoder(RechargeAnimPacket::decode)
                .consumerMainThread(RechargeAnimPacket::handle)
                .add();

        CHANNEL.messageBuilder(SyncVisibleRingPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncVisibleRingPacket::encode)
                .decoder(SyncVisibleRingPacket::decode)
                .consumerMainThread(SyncVisibleRingPacket::handle)
                .add();

        CHANNEL.messageBuilder(FlightModePacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(FlightModePacket::encode)
                .decoder(FlightModePacket::decode)
                .consumerMainThread(FlightModePacket::handle)
                .add();

        CHANNEL.messageBuilder(SpaceSeedPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SpaceSeedPacket::encode)
                .decoder(SpaceSeedPacket::decode)
                .consumerMainThread(SpaceSeedPacket::handle)
                .add();

        // ---- Lore: missões, conversas, construtos ----
        CHANNEL.messageBuilder(com.lanterna.network.lore.SyncLorePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.network.lore.SyncLorePacket::encode)
                .decoder(com.lanterna.network.lore.SyncLorePacket::decode)
                .consumerNetworkThread(com.lanterna.network.lore.SyncLorePacket::handle)
                .add();
        CHANNEL.messageBuilder(com.lanterna.network.lore.MissionToastPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.network.lore.MissionToastPacket::encode)
                .decoder(com.lanterna.network.lore.MissionToastPacket::decode)
                .consumerNetworkThread(com.lanterna.network.lore.MissionToastPacket::handle)
                .add();
        CHANNEL.messageBuilder(com.lanterna.network.lore.OpenDialogPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.network.lore.OpenDialogPacket::encode)
                .decoder(com.lanterna.network.lore.OpenDialogPacket::decode)
                .consumerNetworkThread(com.lanterna.network.lore.OpenDialogPacket::handle)
                .add();
        CHANNEL.messageBuilder(com.lanterna.network.lore.StartAutopilotPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.network.lore.StartAutopilotPacket::encode)
                .decoder(com.lanterna.network.lore.StartAutopilotPacket::decode)
                .consumerNetworkThread(com.lanterna.network.lore.StartAutopilotPacket::handle)
                .add();
        CHANNEL.messageBuilder(com.lanterna.network.lore.DialogActionPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.network.lore.DialogActionPacket::encode)
                .decoder(com.lanterna.network.lore.DialogActionPacket::decode)
                .consumerNetworkThread(com.lanterna.network.lore.DialogActionPacket::handle)
                .add();
        CHANNEL.messageBuilder(com.lanterna.network.lore.MissionActionPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.network.lore.MissionActionPacket::encode)
                .decoder(com.lanterna.network.lore.MissionActionPacket::decode)
                .consumerNetworkThread(com.lanterna.network.lore.MissionActionPacket::handle)
                .add();
        CHANNEL.messageBuilder(com.lanterna.network.lore.ConstructCastPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.network.lore.ConstructCastPacket::encode)
                .decoder(com.lanterna.network.lore.ConstructCastPacket::decode)
                .consumerNetworkThread(com.lanterna.network.lore.ConstructCastPacket::handle)
                .add();
        CHANNEL.messageBuilder(com.lanterna.network.lore.ConstructSelectPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.network.lore.ConstructSelectPacket::encode)
                .decoder(com.lanterna.network.lore.ConstructSelectPacket::decode)
                .consumerNetworkThread(com.lanterna.network.lore.ConstructSelectPacket::handle)
                .add();
        CHANNEL.messageBuilder(com.lanterna.naves.NaveControlPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.naves.NaveControlPacket::encode)
                .decoder(com.lanterna.naves.NaveControlPacket::decode)
                .consumerNetworkThread(com.lanterna.naves.NaveControlPacket::handle)
                .add();
        CHANNEL.messageBuilder(com.lanterna.tropa.TropaSyncPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.tropa.TropaSyncPacket::encode)
                .decoder(com.lanterna.tropa.TropaSyncPacket::decode)
                .consumerMainThread(com.lanterna.tropa.TropaSyncPacket::handle)
                .add();
        CHANNEL.messageBuilder(com.lanterna.tropa.ContratoPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.tropa.ContratoPacket::encode)
                .decoder(com.lanterna.tropa.ContratoPacket::decode)
                .consumerNetworkThread(com.lanterna.tropa.ContratoPacket::handle)
                .add();
        CHANNEL.messageBuilder(com.lanterna.naves.NaveAutoPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.naves.NaveAutoPacket::encode)
                .decoder(com.lanterna.naves.NaveAutoPacket::decode)
                .consumerNetworkThread(com.lanterna.naves.NaveAutoPacket::handle)
                .add();
        CHANNEL.messageBuilder(com.lanterna.cidade.TecnicaPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.cidade.TecnicaPacket::encode)
                .decoder(com.lanterna.cidade.TecnicaPacket::decode)
                .consumerNetworkThread(com.lanterna.cidade.TecnicaPacket::handle)
                .add();
        CHANNEL.messageBuilder(com.lanterna.tropa.QuadroPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.tropa.QuadroPacket::encode)
                .decoder(com.lanterna.tropa.QuadroPacket::decode)
                .consumerMainThread(com.lanterna.tropa.QuadroPacket::handle)
                .add();
        CHANNEL.messageBuilder(com.lanterna.portal.PortalPackets.Pedido.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.portal.PortalPackets.Pedido::encode)
                .decoder(com.lanterna.portal.PortalPackets.Pedido::decode)
                .consumerMainThread(com.lanterna.portal.PortalPackets.Pedido::handle)
                .add();
        CHANNEL.messageBuilder(com.lanterna.portal.PortalPackets.Lista.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.portal.PortalPackets.Lista::encode)
                .decoder(com.lanterna.portal.PortalPackets.Lista::decode)
                .consumerMainThread(com.lanterna.portal.PortalPackets.Lista::handle)
                .add();
        CHANNEL.messageBuilder(com.lanterna.portal.PortalPackets.Anim.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.portal.PortalPackets.Anim::encode)
                .decoder(com.lanterna.portal.PortalPackets.Anim::decode)
                .consumerMainThread(com.lanterna.portal.PortalPackets.Anim::handle)
                .add();
        CHANNEL.messageBuilder(com.lanterna.construct.CastAnimPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.construct.CastAnimPacket::encode)
                .decoder(com.lanterna.construct.CastAnimPacket::decode)
                .consumerMainThread(com.lanterna.construct.CastAnimPacket::handle)
                .add();
        CHANNEL.messageBuilder(com.lanterna.guilda.GuildasSyncPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.guilda.GuildasSyncPacket::encode)
                .decoder(com.lanterna.guilda.GuildasSyncPacket::decode)
                .consumerMainThread(com.lanterna.guilda.GuildasSyncPacket::handle)
                .add();
        CHANNEL.messageBuilder(com.lanterna.guilda.GuildaPainelPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.guilda.GuildaPainelPacket::encode)
                .decoder(com.lanterna.guilda.GuildaPainelPacket::decode)
                .consumerMainThread(com.lanterna.guilda.GuildaPainelPacket::handle)
                .add();
        CHANNEL.messageBuilder(com.lanterna.guilda.AbrirSimboloPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.guilda.AbrirSimboloPacket::encode)
                .decoder(com.lanterna.guilda.AbrirSimboloPacket::decode)
                .consumerMainThread(com.lanterna.guilda.AbrirSimboloPacket::handle)
                .add();
        CHANNEL.messageBuilder(com.lanterna.guilda.GuildaAcaoPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.guilda.GuildaAcaoPacket::encode)
                .decoder(com.lanterna.guilda.GuildaAcaoPacket::decode)
                .consumerMainThread(com.lanterna.guilda.GuildaAcaoPacket::handle)
                .add();
        CHANNEL.messageBuilder(com.lanterna.visual.VisualPackets.Pedido.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.visual.VisualPackets.Pedido::encode).decoder(com.lanterna.visual.VisualPackets.Pedido::decode)
                .consumerMainThread(com.lanterna.visual.VisualPackets.Pedido::handle).add();
        CHANNEL.messageBuilder(com.lanterna.visual.VisualPackets.Sync.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.visual.VisualPackets.Sync::encode).decoder(com.lanterna.visual.VisualPackets.Sync::decode)
                .consumerMainThread(com.lanterna.visual.VisualPackets.Sync::handle).add();
        CHANNEL.messageBuilder(com.lanterna.visual.VisualPackets.FichaPedido.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.visual.VisualPackets.FichaPedido::encode).decoder(com.lanterna.visual.VisualPackets.FichaPedido::decode)
                .consumerMainThread(com.lanterna.visual.VisualPackets.FichaPedido::handle).add();
        CHANNEL.messageBuilder(com.lanterna.visual.VisualPackets.Ficha.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.visual.VisualPackets.Ficha::encode).decoder(com.lanterna.visual.VisualPackets.Ficha::decode)
                .consumerMainThread(com.lanterna.visual.VisualPackets.Ficha::handle).add();
        CHANNEL.messageBuilder(com.lanterna.fonte.FontePackets.Estado.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.fonte.FontePackets.Estado::encode).decoder(com.lanterna.fonte.FontePackets.Estado::decode)
                .consumerMainThread(com.lanterna.fonte.FontePackets.Estado::handle).add();
        CHANNEL.messageBuilder(com.lanterna.vida.Emocoes.Estado.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.vida.Emocoes.Estado::encode).decoder(com.lanterna.vida.Emocoes.Estado::decode)
                .consumerMainThread(com.lanterna.vida.Emocoes.Estado::handle).add();
        CHANNEL.messageBuilder(com.lanterna.vida.Emocoes.Acao.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.vida.Emocoes.Acao::encode).decoder(com.lanterna.vida.Emocoes.Acao::decode)
                .consumerMainThread(com.lanterna.vida.Emocoes.Acao::handle).add();
        CHANNEL.messageBuilder(com.lanterna.construct.fonte.ArvoreDaLuz.Comprar.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.construct.fonte.ArvoreDaLuz.Comprar::encode).decoder(com.lanterna.construct.fonte.ArvoreDaLuz.Comprar::decode)
                .consumerMainThread(com.lanterna.construct.fonte.ArvoreDaLuz.Comprar::handle).add();
        CHANNEL.messageBuilder(com.lanterna.fonte.FontePackets.Aura.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.fonte.FontePackets.Aura::encode).decoder(com.lanterna.fonte.FontePackets.Aura::decode)
                .consumerMainThread(com.lanterna.fonte.FontePackets.Aura::handle).add();
        CHANNEL.messageBuilder(com.lanterna.construct.oficina.MeusConstrutos.Salvar.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.construct.oficina.MeusConstrutos.Salvar::encode).decoder(com.lanterna.construct.oficina.MeusConstrutos.Salvar::decode)
                .consumerMainThread(com.lanterna.construct.oficina.MeusConstrutos.Salvar::handle).add();
        CHANNEL.messageBuilder(com.lanterna.construct.oficina.MeusConstrutos.Golpe.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.construct.oficina.MeusConstrutos.Golpe::encode).decoder(com.lanterna.construct.oficina.MeusConstrutos.Golpe::decode)
                .consumerMainThread(com.lanterna.construct.oficina.MeusConstrutos.Golpe::handle).add();
        CHANNEL.messageBuilder(com.lanterna.construct.oficina.MeusConstrutos.Lista.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.construct.oficina.MeusConstrutos.Lista::encode).decoder(com.lanterna.construct.oficina.MeusConstrutos.Lista::decode)
                .consumerMainThread(com.lanterna.construct.oficina.MeusConstrutos.Lista::handle).add();
        CHANNEL.messageBuilder(com.lanterna.terra.TerraSite.Sync.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.terra.TerraSite.Sync::encode).decoder(com.lanterna.terra.TerraSite.Sync::decode)
                .consumerMainThread(com.lanterna.terra.TerraSite.Sync::handle).add();
        CHANNEL.messageBuilder(com.lanterna.juramento.Juramento.Abrir.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.juramento.Juramento.Abrir::encode).decoder(com.lanterna.juramento.Juramento.Abrir::decode)
                .consumerMainThread(com.lanterna.juramento.Juramento.Abrir::handle).add();
        CHANNEL.messageBuilder(com.lanterna.juramento.Juramento.Feito.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.juramento.Juramento.Feito::encode).decoder(com.lanterna.juramento.Juramento.Feito::decode)
                .consumerMainThread(com.lanterna.juramento.Juramento.Feito::handle).add();
        CHANNEL.messageBuilder(com.lanterna.voz.Ligacoes.Acao.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.voz.Ligacoes.Acao::encode).decoder(com.lanterna.voz.Ligacoes.Acao::decode)
                .consumerMainThread(com.lanterna.voz.Ligacoes.Acao::handle).add();
        CHANNEL.messageBuilder(com.lanterna.hanks.HanksMissoes.NucleosSync.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.hanks.HanksMissoes.NucleosSync::encode).decoder(com.lanterna.hanks.HanksMissoes.NucleosSync::decode)
                .consumerMainThread(com.lanterna.hanks.HanksMissoes.NucleosSync::handle).add();
        CHANNEL.messageBuilder(com.lanterna.necron.SagaNecron.Cinema.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.necron.SagaNecron.Cinema::encode).decoder(com.lanterna.necron.SagaNecron.Cinema::decode)
                .consumerMainThread(com.lanterna.necron.SagaNecron.Cinema::handle).add();
        CHANNEL.messageBuilder(com.lanterna.necron.Fuga.Cena.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.necron.Fuga.Cena::encode).decoder(com.lanterna.necron.Fuga.Cena::decode)
                .consumerMainThread(com.lanterna.necron.Fuga.Cena::handle).add();
        CHANNEL.messageBuilder(com.lanterna.necron.Pedidos.Pacote.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.necron.Pedidos.Pacote::encode).decoder(com.lanterna.necron.Pedidos.Pacote::decode)
                .consumerMainThread(com.lanterna.necron.Pedidos.Pacote::handle).add();
        CHANNEL.messageBuilder(com.lanterna.morte.Necroforma.Pacote.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.morte.Necroforma.Pacote::encode).decoder(com.lanterna.morte.Necroforma.Pacote::decode)
                .consumerMainThread(com.lanterna.morte.Necroforma.Pacote::handle).add();
        CHANNEL.messageBuilder(com.lanterna.morte.Necroforma.Golpe.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.morte.Necroforma.Golpe::encode).decoder(com.lanterna.morte.Necroforma.Golpe::decode)
                .consumerMainThread(com.lanterna.morte.Necroforma.Golpe::handle).add();
        CHANNEL.messageBuilder(com.lanterna.necron.Cenas.Pacote.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.necron.Cenas.Pacote::encode).decoder(com.lanterna.necron.Cenas.Pacote::decode)
                .consumerMainThread(com.lanterna.necron.Cenas.Pacote::handle).add();
        CHANNEL.messageBuilder(com.lanterna.necron.Tentacao.Pergunta.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.necron.Tentacao.Pergunta::encode).decoder(com.lanterna.necron.Tentacao.Pergunta::decode)
                .consumerMainThread(com.lanterna.necron.Tentacao.Pergunta::handle).add();
        CHANNEL.messageBuilder(com.lanterna.fonte.AtividadesFonte.CorridaSync.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.fonte.AtividadesFonte.CorridaSync::encode).decoder(com.lanterna.fonte.AtividadesFonte.CorridaSync::decode)
                .consumerMainThread(com.lanterna.fonte.AtividadesFonte.CorridaSync::handle).add();
        CHANNEL.messageBuilder(com.lanterna.fonte.AtividadesFonte.FragmentosSync.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.fonte.AtividadesFonte.FragmentosSync::encode).decoder(com.lanterna.fonte.AtividadesFonte.FragmentosSync::decode)
                .consumerMainThread(com.lanterna.fonte.AtividadesFonte.FragmentosSync::handle).add();
        CHANNEL.messageBuilder(com.lanterna.fonte.AtividadesFonte.Pedido.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.fonte.AtividadesFonte.Pedido::encode).decoder(com.lanterna.fonte.AtividadesFonte.Pedido::decode)
                .consumerMainThread(com.lanterna.fonte.AtividadesFonte.Pedido::handle).add();
        CHANNEL.messageBuilder(com.lanterna.fonte.Selo.Sync.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.fonte.Selo.Sync::encode).decoder(com.lanterna.fonte.Selo.Sync::decode)
                .consumerMainThread(com.lanterna.fonte.Selo.Sync::handle).add();
        CHANNEL.messageBuilder(com.lanterna.fonte.Prisao.Pedido.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.fonte.Prisao.Pedido::encode).decoder(com.lanterna.fonte.Prisao.Pedido::decode)
                .consumerMainThread(com.lanterna.fonte.Prisao.Pedido::handle).add();
        CHANNEL.messageBuilder(com.lanterna.fonte.Prisao.Fala.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.fonte.Prisao.Fala::encode).decoder(com.lanterna.fonte.Prisao.Fala::decode)
                .consumerMainThread(com.lanterna.fonte.Prisao.Fala::handle).add();
        CHANNEL.messageBuilder(com.lanterna.fonte.Desafios.Abrir.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.fonte.Desafios.Abrir::encode).decoder(com.lanterna.fonte.Desafios.Abrir::decode)
                .consumerMainThread(com.lanterna.fonte.Desafios.Abrir::handle).add();
        CHANNEL.messageBuilder(com.lanterna.fonte.Desafios.Desafiar.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.fonte.Desafios.Desafiar::encode).decoder(com.lanterna.fonte.Desafios.Desafiar::decode)
                .consumerMainThread(com.lanterna.fonte.Desafios.Desafiar::handle).add();
        CHANNEL.messageBuilder(com.lanterna.emocao.Instabilidade.Pedido.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.emocao.Instabilidade.Pedido::encode).decoder(com.lanterna.emocao.Instabilidade.Pedido::decode)
                .consumerMainThread(com.lanterna.emocao.Instabilidade.Pedido::handle).add();
        CHANNEL.messageBuilder(com.lanterna.necron.Tentacao.Resposta.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.necron.Tentacao.Resposta::encode).decoder(com.lanterna.necron.Tentacao.Resposta::decode)
                .consumerMainThread(com.lanterna.necron.Tentacao.Resposta::handle).add();
        CHANNEL.messageBuilder(com.lanterna.necron.SagaNecron.Mundo.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.necron.SagaNecron.Mundo::encode).decoder(com.lanterna.necron.SagaNecron.Mundo::decode)
                .consumerMainThread(com.lanterna.necron.SagaNecron.Mundo::handle).add();
        CHANNEL.messageBuilder(com.lanterna.necron.SagaNecron.Chamado.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.necron.SagaNecron.Chamado::encode).decoder(com.lanterna.necron.SagaNecron.Chamado::decode)
                .consumerMainThread(com.lanterna.necron.SagaNecron.Chamado::handle).add();
        CHANNEL.messageBuilder(com.lanterna.voz.Ligacoes.Estado.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.voz.Ligacoes.Estado::encode).decoder(com.lanterna.voz.Ligacoes.Estado::decode)
                .consumerMainThread(com.lanterna.voz.Ligacoes.Estado::handle).add();
        CHANNEL.messageBuilder(com.lanterna.space.Hiperespaco.Pedido.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.space.Hiperespaco.Pedido::encode).decoder(com.lanterna.space.Hiperespaco.Pedido::decode)
                .consumerMainThread(com.lanterna.space.Hiperespaco.Pedido::handle).add();
        CHANNEL.messageBuilder(com.lanterna.space.Hiperespaco.Estado.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.space.Hiperespaco.Estado::encode).decoder(com.lanterna.space.Hiperespaco.Estado::decode)
                .consumerMainThread(com.lanterna.space.Hiperespaco.Estado::handle).add();
        CHANNEL.messageBuilder(com.lanterna.space.Hiperespaco.Rastro.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.space.Hiperespaco.Rastro::encode).decoder(com.lanterna.space.Hiperespaco.Rastro::decode)
                .consumerMainThread(com.lanterna.space.Hiperespaco.Rastro::handle).add();
        CHANNEL.messageBuilder(com.lanterna.space.Hiperespaco.PedidoNave.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.space.Hiperespaco.PedidoNave::encode).decoder(com.lanterna.space.Hiperespaco.PedidoNave::decode)
                .consumerMainThread(com.lanterna.space.Hiperespaco.PedidoNave::handle).add();
        CHANNEL.messageBuilder(com.lanterna.space.Hiperespaco.Inicio.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.space.Hiperespaco.Inicio::encode).decoder(com.lanterna.space.Hiperespaco.Inicio::decode)
                .consumerMainThread(com.lanterna.space.Hiperespaco.Inicio::handle).add();
        CHANNEL.messageBuilder(com.lanterna.naves.ChamadoNave.MapaPedido.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.naves.ChamadoNave.MapaPedido::encode).decoder(com.lanterna.naves.ChamadoNave.MapaPedido::decode)
                .consumerMainThread(com.lanterna.naves.ChamadoNave.MapaPedido::handle).add();
        CHANNEL.messageBuilder(com.lanterna.naves.ChamadoNave.MapaNaves.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.naves.ChamadoNave.MapaNaves::encode).decoder(com.lanterna.naves.ChamadoNave.MapaNaves::decode)
                .consumerMainThread(com.lanterna.naves.ChamadoNave.MapaNaves::handle).add();
        CHANNEL.messageBuilder(com.lanterna.naves.ChamadoNave.PedidoChamar.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.naves.ChamadoNave.PedidoChamar::encode).decoder(com.lanterna.naves.ChamadoNave.PedidoChamar::decode)
                .consumerMainThread(com.lanterna.naves.ChamadoNave.PedidoChamar::handle).add();
        CHANNEL.messageBuilder(com.lanterna.fonte.ExibirEntidade.Mostrar.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.fonte.ExibirEntidade.Mostrar::encode).decoder(com.lanterna.fonte.ExibirEntidade.Mostrar::decode)
                .consumerMainThread(com.lanterna.fonte.ExibirEntidade.Mostrar::handle).add();
        CHANNEL.messageBuilder(com.lanterna.parallax.PortoCeleste.Sync.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.parallax.PortoCeleste.Sync::encode).decoder(com.lanterna.parallax.PortoCeleste.Sync::decode)
                .consumerMainThread(com.lanterna.parallax.PortoCeleste.Sync::handle).add();
        CHANNEL.messageBuilder(com.lanterna.arauto.PoderesArauto.Pedido.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.arauto.PoderesArauto.Pedido::encode).decoder(com.lanterna.arauto.PoderesArauto.Pedido::decode)
                .consumerMainThread(com.lanterna.arauto.PoderesArauto.Pedido::handle).add();
        CHANNEL.messageBuilder(com.lanterna.arauto.PoderesArauto.Forma.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.arauto.PoderesArauto.Forma::encode).decoder(com.lanterna.arauto.PoderesArauto.Forma::decode)
                .consumerMainThread(com.lanterna.arauto.PoderesArauto.Forma::handle).add();
        CHANNEL.messageBuilder(com.lanterna.arauto.PoderesArauto.Acao.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.arauto.PoderesArauto.Acao::encode).decoder(com.lanterna.arauto.PoderesArauto.Acao::decode)
                .consumerMainThread(com.lanterna.arauto.PoderesArauto.Acao::handle).add();
        CHANNEL.messageBuilder(com.lanterna.arauto.Efeito.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.arauto.Efeito::encode).decoder(com.lanterna.arauto.Efeito::decode)
                .consumerMainThread(com.lanterna.arauto.Efeito::handle).add();
        CHANNEL.messageBuilder(com.lanterna.arauto.Corpo.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.arauto.Corpo::encode).decoder(com.lanterna.arauto.Corpo::decode)
                .consumerMainThread(com.lanterna.arauto.Corpo::handle).add();
        CHANNEL.messageBuilder(com.lanterna.arauto.Possessao.Estado.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.arauto.Possessao.Estado::encode).decoder(com.lanterna.arauto.Possessao.Estado::decode)
                .consumerMainThread(com.lanterna.arauto.Possessao.Estado::handle).add();
        CHANNEL.messageBuilder(com.lanterna.arauto.Possessao.Escondido.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.arauto.Possessao.Escondido::encode).decoder(com.lanterna.arauto.Possessao.Escondido::decode)
                .consumerMainThread(com.lanterna.arauto.Possessao.Escondido::handle).add();
        CHANNEL.messageBuilder(com.lanterna.arauto.Possessao.Comando.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.arauto.Possessao.Comando::encode).decoder(com.lanterna.arauto.Possessao.Comando::decode)
                .consumerMainThread(com.lanterna.arauto.Possessao.Comando::handle).add();
        CHANNEL.messageBuilder(com.lanterna.arauto.Possessao.Controle.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.arauto.Possessao.Controle::encode).decoder(com.lanterna.arauto.Possessao.Controle::decode)
                .consumerMainThread(com.lanterna.arauto.Possessao.Controle::handle).add();
        CHANNEL.messageBuilder(com.lanterna.space.Hiperespaco.Juntos.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.space.Hiperespaco.Juntos::encode).decoder(com.lanterna.space.Hiperespaco.Juntos::decode)
                .consumerMainThread(com.lanterna.space.Hiperespaco.Juntos::handle).add();
        CHANNEL.messageBuilder(com.lanterna.space.Hiperespaco.Seguir.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.space.Hiperespaco.Seguir::encode).decoder(com.lanterna.space.Hiperespaco.Seguir::decode)
                .consumerMainThread(com.lanterna.space.Hiperespaco.Seguir::handle).add();
        CHANNEL.messageBuilder(com.lanterna.proibido.SetorProibido.Estado.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.proibido.SetorProibido.Estado::encode).decoder(com.lanterna.proibido.SetorProibido.Estado::decode)
                .consumerMainThread(com.lanterna.proibido.SetorProibido.Estado::handle).add();
        CHANNEL.messageBuilder(com.lanterna.arauto.EscolhaArauto.Pedido.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.arauto.EscolhaArauto.Pedido::encode).decoder(com.lanterna.arauto.EscolhaArauto.Pedido::decode)
                .consumerMainThread(com.lanterna.arauto.EscolhaArauto.Pedido::handle).add();
        CHANNEL.messageBuilder(com.lanterna.arauto.EscolhaArauto.Estado.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.arauto.EscolhaArauto.Estado::encode).decoder(com.lanterna.arauto.EscolhaArauto.Estado::decode)
                .consumerMainThread(com.lanterna.arauto.EscolhaArauto.Estado::handle).add();
        CHANNEL.messageBuilder(com.lanterna.arauto.Sentir.Marcas.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.arauto.Sentir.Marcas::encode).decoder(com.lanterna.arauto.Sentir.Marcas::decode)
                .consumerMainThread(com.lanterna.arauto.Sentir.Marcas::handle).add();
        CHANNEL.messageBuilder(com.lanterna.parallax.Dominio.Pacote.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.parallax.Dominio.Pacote::encode).decoder(com.lanterna.parallax.Dominio.Pacote::decode)
                .consumerMainThread(com.lanterna.parallax.Dominio.Pacote::handle).add();
        CHANNEL.messageBuilder(com.lanterna.arauto.PoderesArauto.Longe.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.arauto.PoderesArauto.Longe::encode).decoder(com.lanterna.arauto.PoderesArauto.Longe::decode)
                .consumerMainThread(com.lanterna.arauto.PoderesArauto.Longe::handle).add();
        CHANNEL.messageBuilder(com.lanterna.parallax.Devorar.Lista.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.parallax.Devorar.Lista::encode).decoder(com.lanterna.parallax.Devorar.Lista::decode)
                .consumerMainThread(com.lanterna.parallax.Devorar.Lista::handle).add();
        CHANNEL.messageBuilder(com.lanterna.parallax.Devorar.Cena.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.parallax.Devorar.Cena::encode).decoder(com.lanterna.parallax.Devorar.Cena::decode)
                .consumerMainThread(com.lanterna.parallax.Devorar.Cena::handle).add();
        CHANNEL.messageBuilder(com.lanterna.guilda.GuildaMenu.Pedido.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.guilda.GuildaMenu.Pedido::encode).decoder(com.lanterna.guilda.GuildaMenu.Pedido::decode)
                .consumerMainThread(com.lanterna.guilda.GuildaMenu.Pedido::handle).add();
        CHANNEL.messageBuilder(com.lanterna.guilda.GuildaMenu.Pacote.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.guilda.GuildaMenu.Pacote::encode).decoder(com.lanterna.guilda.GuildaMenu.Pacote::decode)
                .consumerMainThread(com.lanterna.guilda.GuildaMenu.Pacote::handle).add();
        CHANNEL.messageBuilder(com.lanterna.guilda.Localizador.Alvo.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.guilda.Localizador.Alvo::encode).decoder(com.lanterna.guilda.Localizador.Alvo::decode)
                .consumerMainThread(com.lanterna.guilda.Localizador.Alvo::handle).add();
        CHANNEL.messageBuilder(com.lanterna.rede.RedePackets.Abrir.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.rede.RedePackets.Abrir::encode).decoder(com.lanterna.rede.RedePackets.Abrir::decode)
                .consumerMainThread(com.lanterna.rede.RedePackets.Abrir::handle).add();
        CHANNEL.messageBuilder(com.lanterna.rede.RedePackets.Salvar.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.rede.RedePackets.Salvar::encode).decoder(com.lanterna.rede.RedePackets.Salvar::decode)
                .consumerMainThread(com.lanterna.rede.RedePackets.Salvar::handle).add();
        CHANNEL.messageBuilder(com.lanterna.bau.BauAnel.Abrir.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.bau.BauAnel.Abrir::encode).decoder(com.lanterna.bau.BauAnel.Abrir::decode)
                .consumerMainThread(com.lanterna.bau.BauAnel.Abrir::handle).add();
        CHANNEL.messageBuilder(com.lanterna.arauto.Sentir.Rastro.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.arauto.Sentir.Rastro::encode).decoder(com.lanterna.arauto.Sentir.Rastro::decode)
                .consumerMainThread(com.lanterna.arauto.Sentir.Rastro::handle).add();
        // 2.14.0: o menu da Mineradora
        CHANNEL.messageBuilder(com.lanterna.energia.MineradoraPackets.Abrir.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.lanterna.energia.MineradoraPackets.Abrir::encode).decoder(com.lanterna.energia.MineradoraPackets.Abrir::decode)
                .consumerMainThread(com.lanterna.energia.MineradoraPackets.Abrir::handle).add();
        CHANNEL.messageBuilder(com.lanterna.energia.MineradoraPackets.Acao.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.lanterna.energia.MineradoraPackets.Acao::encode).decoder(com.lanterna.energia.MineradoraPackets.Acao::decode)
                .consumerMainThread(com.lanterna.energia.MineradoraPackets.Acao::handle).add();
    }

    public static void sendTo(ServerPlayer player, Object message) {
        if (CHANNEL != null) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
        }
    }

    public static void sendToServer(Object message) {
        if (CHANNEL != null) {
            CHANNEL.sendToServer(message);
        }
    }

    private ModNetwork() {}
}
