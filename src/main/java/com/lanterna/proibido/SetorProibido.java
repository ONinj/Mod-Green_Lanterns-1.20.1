package com.lanterna.proibido;

import com.lanterna.LanternaMod;
import com.lanterna.arauto.Arautos;
import com.lanterna.network.ModNetwork;
import com.lanterna.space.Setores;
import com.lanterna.space.SpaceBodies;
import com.lanterna.space.SpaceTravel;
import com.lanterna.util.LugarSeguro;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * 1.8.0: o Setor Proibido, o centro do universo.
 * <ul>
 *  <li>Fica depois de todos os planetas da saga ({@link Setores#CENTRO}): uma galáxia de poeira cósmica redonda, de uns
 *      20 mil blocos, com estrelas, mini sóis e o Portão das Entidades no meio.</li>
 *  <li>Só um Arauto (de qualquer entidade) vê o setor no mapa e passa pelo portão. Quem não é Arauto é empurrado para
 *      longe do portão por uma força antiga.</li>
 *  <li>Com o piloto automático indo para lá, o Arauto salta no hiperespaço rápido o bastante para chegar em ~35 s
 *      (ver {@link com.lanterna.space.Hiperespaco}).</li>
 *  <li>Entrando na luz do portão: a Dimensão das Entidades (lanterna:entidades). Voando bem alto lá: volta para o
 *      espaço, ao lado do portão.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SetorProibido {
    public static final ResourceKey<Level> ENTIDADES = ResourceKey.create(Registries.DIMENSION, LanternaMod.id("entidades"));
    /** O id do destino do piloto automático. */
    public static final String ID = "proibido";
    /** Raio da luz do portão (entrar) e da força que empurra quem não é Arauto. */
    public static final double PORTAO = 60, BARREIRA = 420;
    /** Quanto tempo o salto de um Arauto até o portão leva (ticks). */
    public static final int SALTO_TICKS = 35 * 20;
    private static final Map<UUID, Boolean> ENVIADO = new ConcurrentHashMap<>();
    private static final String AVISO = "lanterna_proibido_aviso";

    public static boolean pertoDoPortao(Vec3 v, double raio) { return v.distanceToSqr(Setores.CENTRO) < raio * raio; }

    /** O ponto final de um salto fica no Setor Proibido. */
    public static boolean saltoProibido(Vec3 inicio, Vec3 dir, double limite) {
        return limite > 0 && pertoDoPortao(inicio.add(dir.normalize().scale(limite)), Setores.RAIO_PROIBIDO + 2000);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.isSpectator()) return;
        if (p.tickCount % 100 == 7) enviar(p, false);
        var dim = p.level().dimension();
        if (dim.equals(SpaceBodies.SPACE)) {
            if (!pertoDoPortao(p.position(), BARREIRA)) return;
            boolean arauto = Arautos.eArauto(p);
            if (!arauto && !p.isCreative()) { empurrar(p); return; }
            if (pertoDoPortao(p.position(), PORTAO)) entrar(p);
        } else if (dim.equals(ENTIDADES) && p.getY() > SpaceTravel.EXIT_HEIGHT) {
            Vec3 fora = Setores.CENTRO.add(0, 0, 300);
            SpaceTravel.travel(p, SpaceBodies.SPACE, fora, 0f, 0f, "proibido.lanterna.saiu");
        }
    }

    private static void empurrar(ServerPlayer p) {
        Vec3 de = p.position().subtract(Setores.CENTRO);
        if (de.lengthSqr() < 1) de = new Vec3(0, 0, 1);
        Vec3 fora = Setores.CENTRO.add(de.normalize().scale(BARREIRA + 40));
        p.connection.teleport(fora.x, fora.y, fora.z, p.getYRot(), p.getXRot());
        p.setDeltaMovement(de.normalize().scale(2));
        p.hurtMarked = true;
        long agora = p.serverLevel().getGameTime();
        if (agora - p.getPersistentData().getLong(AVISO) > 60) {
            p.getPersistentData().putLong(AVISO, agora);
            p.displayClientMessage(Component.translatable("proibido.lanterna.barreira").withStyle(ChatFormatting.DARK_PURPLE), true);
            p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.AMBIENT, 1f, 0.5f);
        }
    }

    private static void entrar(ServerPlayer p) {
        ServerLevel l = p.server.getLevel(ENTIDADES);
        if (l == null) return;
        Vec3 chao = LugarSeguro.superficie(l, 0, 0);
        SpaceTravel.travel(p, ENTIDADES, new Vec3(0.5, chao.y + 1, 0.5), p.getYRot(), 10f, "proibido.lanterna.entrou");
        p.connection.send(new ClientboundSetTitlesAnimationPacket(15, 90, 30));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("proibido.lanterna.titulo").withStyle(ChatFormatting.LIGHT_PURPLE)));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("proibido.lanterna.subtitulo").withStyle(ChatFormatting.GRAY)));
        l.playSound(null, p.blockPosition(), SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 0.8f, 0.7f);
        LanternaMod.LOGGER.info("Lanterna: {} passou pelo Portão das Entidades", p.getGameProfile().getName());
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) enviar(p, true);
    }

    @SubscribeEvent
    public static void saiu(PlayerEvent.PlayerLoggedOutEvent e) { ENVIADO.remove(e.getEntity().getUUID()); }

    /** Conta para o cliente se ele é Arauto (só então o setor aparece no mapa e no piloto). */
    public static void enviar(ServerPlayer p, boolean sempre) {
        boolean a = Arautos.eArauto(p);
        Boolean antes = ENVIADO.put(p.getUUID(), a);
        if (sempre || antes == null || antes != a) ModNetwork.sendTo(p, new Estado(a));
    }

    /** Servidor → cliente: o jogador é Arauto (vê o Setor Proibido). */
    public record Estado(boolean arauto) {
        public static void encode(Estado m, FriendlyByteBuf b) { b.writeBoolean(m.arauto); }
        public static Estado decode(FriendlyByteBuf b) { return new Estado(b.readBoolean()); }
        public static void handle(Estado m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.client.space.ProibidoRender.arauto = m.arauto);
            ctx.get().setPacketHandled(true);
        }
    }

    private SetorProibido() {}
}
