package com.lanterna.guilda;

import com.lanterna.network.ModNetwork;
import com.lanterna.space.SpaceBodies;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Supplier;

/**
 * 2.10.1: Localizador de Bandeira. No chão de um planeta conquistado (por uma guilda ou por uma Tropa), o botão direito
 * mostra por 60 s uma seta no alto da tela até a bandeira, com a distância, e um feixe de luz subindo de onde ela está.
 */
public class Localizador extends Item {
    public static final int DURA = 60 * 20, ESPERA = 5 * 20;

    public Localizador(Properties p) { super(p); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player pl, InteractionHand hand) {
        ItemStack st = pl.getItemInHand(hand);
        if (level.isClientSide || !(pl instanceof ServerPlayer p)) return InteractionResultHolder.success(st);
        pl.getCooldowns().addCooldown(this, ESPERA);
        SpaceBodies.Body b = SpaceBodies.bodyAt(p.level().dimension(), p.getX(), p.getZ());
        Conquista c = b == null ? null : Guildas.get(p.server).conquistas.get(b.id());
        if (c == null || !c.mundo.equals(p.level().dimension())) {
            p.displayClientMessage(Component.translatable("guilda.lanterna.localizador.nada").withStyle(ChatFormatting.GRAY), true);
            return InteractionResultHolder.consume(st);
        }
        Guilda g = Guildas.get(p.server).guildas.get(c.guilda);
        int y = c.bandeira.getY();
        if (y <= p.level().getMinBuildHeight() + 2) {
            p.level().getChunk(c.bandeira.getX() >> 4, c.bandeira.getZ() >> 4);
            y = p.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.bandeira.getX(), c.bandeira.getZ());
        }
        String nome = g == null ? "?" : Component.Serializer.toJson(Guilda.exibir(g.nome));
        ModNetwork.sendTo(p, new Alvo(c.bandeira.getX() + 0.5, y, c.bandeira.getZ() + 0.5, g == null ? 0xFFFFFF : g.cor(), nome, DURA));
        p.level().playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BIT.get(), SoundSource.PLAYERS, 0.8f, 1.6f);
        p.displayClientMessage(Component.translatable("guilda.lanterna.localizador.achou", g == null ? Component.literal("?") : Guilda.exibir(g.nome))
                .withStyle(s -> s.withColor(g == null ? 0xFFFFFF : g.cor())), true);
        return InteractionResultHolder.consume(st);
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> tip, TooltipFlag f) {
        tip.add(Component.translatable("item.lanterna.localizador_bandeira.desc").withStyle(ChatFormatting.GRAY));
    }

    public record Alvo(double x, double y, double z, int cor, String nomeJson, int falta) {
        public static void encode(Alvo m, FriendlyByteBuf b) {
            b.writeDouble(m.x); b.writeDouble(m.y); b.writeDouble(m.z); b.writeInt(m.cor); b.writeUtf(m.nomeJson, 4096); b.writeVarInt(m.falta);
        }
        public static Alvo decode(FriendlyByteBuf b) {
            return new Alvo(b.readDouble(), b.readDouble(), b.readDouble(), b.readInt(), b.readUtf(4096), b.readVarInt());
        }
        public static void handle(Alvo m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.client.guilda.LocalizadorCliente.receber(m)));
            ctx.get().setPacketHandled(true);
        }
    }
}
