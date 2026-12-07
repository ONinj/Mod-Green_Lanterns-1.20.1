package com.lanterna.fonte;

import com.lanterna.LanternaMod;
import com.lanterna.network.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 0.60.6: agora é um caixão de pedra gigante amarrado por correntes de energia (client/entidades/PrisaoCliente); a
 * entidade fica lá dentro e aparece como projeção de luz quando fala. Clique direito numa corrente (o cliente manda o
 * Pedido) ou no caixão (barreiras invisíveis) abre a fala.
 * 0.60.4: a prisão da entidade, dentro da Fonte (ao norte, depois do Salão do Conselho), como a cela da Kurama: uma
 * sala escura com chão de água, grades gigantes e um selo de papel no portão. A entidade da Tropa fica presa atrás das
 * grades (desenhada no cliente: EntidadesBateria) e vem até elas quando alguém se aproxima. Clique direito nas grades:
 * ela fala, presa, e ameaça a Tropa de quem a prendeu.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Prisao {
    /** A linha das grades (z) e o meio da cela. */
    public static final int GRADES_Z = -62, LARGURA = 30;
    public static final BlockPos CELA = new BlockPos(0, 100, -92);

    /** 0.60.6: o caixão (as barreiras invisíveis em volta dele) também abre a fala. */
    public static boolean nasGrades(BlockPos p) {
        return Math.abs(p.getX()) <= 20 && p.getZ() >= -121 && p.getZ() <= -63 && p.getY() >= 100 && p.getY() <= 126;
    }

    @SubscribeEvent
    public static void clique(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !nasGrades(e.getPos())) return;
        String tropa = Fonte.fonteDe(p.level());
        if (tropa == null) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        falar(p, tropa);
    }

    public static void falar(ServerPlayer p, String tropa) {
        // 1.6.0: a prisão quebrada (a entidade já saiu) e o caminho à força
        if (com.lanterna.arauto.ArautoDados.get(p.server).livre(tropa)) { com.lanterna.arauto.Arautos.informar(p, tropa); return; }
        if (com.lanterna.arauto.ArautoMissoes.clique(p, tropa)) return;
        var anel = com.lanterna.lore.Factions.playerCorps(p);
        String alvo = anel != null ? anel.id().getPath() : com.lanterna.fonte.Desafios.tropa(tropa).corps().id().getPath();
        p.level().playSound(null, p.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.6f, 0.45f);
        p.level().playSound(null, p.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 1.4f, 0.6f);
        ModNetwork.sendTo(p, new Fala(tropa, alvo));
        com.lanterna.arauto.ArautoMissoes.opcoes(p, tropa);
    }

    /** Cliente → servidor: o jogador clicou numa corrente (o cliente sabe onde elas estão). */
    public record Pedido() {
        public static void encode(Pedido m, FriendlyByteBuf b) {}
        public static Pedido decode(FriendlyByteBuf b) { return new Pedido(); }
        public static void handle(Pedido m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null) {
                String tropa = Fonte.fonteDe(p.level());
                if (tropa != null && p.distanceToSqr(0.5, 110, CELA.getZ()) < 90 * 90) falar(p, tropa);
            }
            ctx.get().setPacketHandled(true);
        }
    }

    /** Servidor → cliente: abre o diálogo da entidade presa (tropa da Fonte, Tropa do anel do jogador). */
    public record Fala(String tropa, String alvo) {
        public static void encode(Fala m, FriendlyByteBuf b) { b.writeUtf(m.tropa); b.writeUtf(m.alvo); }
        public static Fala decode(FriendlyByteBuf b) { return new Fala(b.readUtf(), b.readUtf()); }
        public static void handle(Fala m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.client.fonte.PrisaoScreen.abrir(m.tropa, m.alvo));
            ctx.get().setPacketHandled(true);
        }
    }

    /** As correntes: cada uma é uma linha de pontos (ponta no chão ou no pilar → por cima do caixão → outra ponta). */
    public static java.util.List<Vec3[]> correntes() {
        java.util.List<Vec3[]> l = new java.util.ArrayList<>();
        double cz = -92, x = 0.5;
        // as que cruzam em X por cima, presas em argolas no chão dos dois lados
        for (int i = -1; i <= 1; i++) {
            double z1 = cz + i * 15 + 11, z2 = cz + i * 15 - 11;
            l.add(new Vec3[]{new Vec3(x - 36, 100.5, z1 + 6), new Vec3(x - 18.8, 124.2 - 2, z1), new Vec3(x - 18.8 + 1, 124.2, z1),
                    new Vec3(x + 18.8 - 1, 124.2, z2), new Vec3(x + 18.8, 124.2 - 2, z2), new Vec3(x + 36, 100.5, z2 - 6)});
        }
        for (int i = -1; i <= 1; i += 2) {
            double z1 = cz + i * 8 - 11, z2 = cz + i * 8 + 11;
            l.add(new Vec3[]{new Vec3(x - 36, 100.5, z1 - 6), new Vec3(x - 18.8, 124.2 - 2, z1), new Vec3(x - 18.8 + 1, 124.2 + 0.6, z1),
                    new Vec3(x + 18.8 - 1, 124.2 + 0.6, z2), new Vec3(x + 18.8, 124.2 - 2, z2), new Vec3(x + 36, 100.5, z2 + 6)});
        }
        // as que correm ao comprido, dos pilares da frente aos de trás
        for (int s = -1; s <= 1; s += 2) {
            double px = x + s * 9;
            l.add(new Vec3[]{new Vec3(x + s * 30, 131, cz + 36), new Vec3(px, 124.2 + 1.2, cz + 27.8), new Vec3(px, 124.2 + 1.2, cz - 27.8), new Vec3(x + s * 30, 131, cz - 36)});
        }
        return l;
    }


    private Prisao() {}
}
