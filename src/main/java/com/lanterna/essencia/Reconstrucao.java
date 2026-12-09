package com.lanterna.essencia;

import com.lanterna.LanternaMod;
import com.lanterna.baterias.Tropa;
import com.lanterna.emocao.Instabilidade;
import com.lanterna.necron.Cenas;
import com.lanterna.parallax.Dominio;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 2.8.0: reconstruir uma Bateria Central quebrada. Com o bloco maciço da emoção daquela Tropa na mão, perto da
 * Bateria partida (a até 24 blocos), clique com o botão direito: o bloco encaixa no lugar do vidro estourado, todos em
 * volta veem a Bateria se refazer (10 s) e ela volta ao normal. Os Lanternas daquela Tropa voltam a nascer.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Reconstrucao {
    public static final int DURACAO = 200;
    /** Altura do vidro do meio acima do bloco do núcleo (a Bateria é gigante). */
    static final double ALTURA_VIDRO = 16;

    private record Obra(ServerLevel l, Tropa t, Vec3 centro, UUID bloco, long fim) {}

    private static final List<Obra> OBRAS = new ArrayList<>();

    /** Devolve true se usou o item. */
    public static boolean usar(ServerPlayer p, ItemStack s) {
        Tropa t = Essencias.tropa(s);
        if (t == null) return false;
        var bat = Instabilidade.bateriaPerto(p, t);
        if (bat == null) {
            p.displayClientMessage(Component.translatable("reconstrucao.lanterna.longe", Essencias.emocao(t)).withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        if (!Dominio.quebrada(p.server, t.corps())) {
            p.displayClientMessage(Component.translatable("reconstrucao.lanterna.inteira").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        for (Obra o : OBRAS) if (o.t == t) return false;
        ServerLevel l = p.serverLevel();
        BlockPos b = bat.getBlockPos();
        Vec3 c = new Vec3(b.getX() + 0.5, b.getY() + ALTURA_VIDRO, b.getZ() + 0.5);
        // o bloco aparece encaixado no vidro partido, girando devagar
        Display.ItemDisplay d = EntityType.ITEM_DISPLAY.create(l);
        UUID id = null;
        if (d != null) {
            d.moveTo(c.x, c.y, c.z, 0, 0);
            var tag = new net.minecraft.nbt.CompoundTag();
            tag.put("item", s.copyWithCount(1).save(new net.minecraft.nbt.CompoundTag()));
            tag.putString("billboard", "fixed");
            var tr = new net.minecraft.nbt.CompoundTag();
            tr.put("scale", floats(3.5f, 3.5f, 3.5f));
            tr.put("translation", floats(0, 0, 0));
            tr.put("left_rotation", floats(0, 0, 0, 1));
            tr.put("right_rotation", floats(0, 0, 0, 1));
            tag.put("transformation", tr);
            tag.putInt("brightness", 0);
            var br = new net.minecraft.nbt.CompoundTag();
            br.putInt("sky", 15); br.putInt("block", 15);
            tag.put("brightness", br);
            d.load(d.saveWithoutId(new net.minecraft.nbt.CompoundTag()).merge(tag));
            d.moveTo(c.x, c.y, c.z, 0, 0);
            d.addTag("lanterna_reconstrucao");
            l.addFreshEntity(d);
            id = d.getUUID();
        }
        s.shrink(1);
        OBRAS.add(new Obra(l, t, c, id, l.getGameTime() + DURACAO));
        for (ServerPlayer q : l.players())
            if (q.position().distanceTo(c) < 96) Cenas.mostrar(q, "bateria_reconstrucao", c);
        l.playSound(null, BlockPos.containing(c), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 6f, 0.6f);
        p.sendSystemMessage(Component.translatable("reconstrucao.lanterna.comeca", Essencias.emocao(t)).withStyle(st -> st.withColor(t.cor).withBold(true)));
        LanternaMod.LOGGER.info("Lanterna: {} começou a reconstruir a Bateria {}", p.getGameProfile().getName(), t.nome);
        return true;
    }

    private static net.minecraft.nbt.ListTag floats(float... v) {
        var l = new net.minecraft.nbt.ListTag();
        for (float f : v) l.add(net.minecraft.nbt.FloatTag.valueOf(f));
        return l;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || OBRAS.isEmpty()) return;
        var it = OBRAS.iterator();
        while (it.hasNext()) {
            Obra o = it.next();
            long falta = o.fim - o.l.getGameTime();
            if (o.bloco != null && o.l.getEntity(o.bloco) instanceof Display.ItemDisplay d) {
                d.setYRot(d.getYRot() + 6f);
                if (falta % 4 == 0) {
                    int c = o.t.cor;
                    o.l.sendParticles(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(((c >> 16) & 255) / 255f,
                            ((c >> 8) & 255) / 255f, (c & 255) / 255f), 3f), o.centro.x, o.centro.y - 8, o.centro.z, 40, 4, 8, 4, 0.1);
                }
            }
            if (falta > 0) continue;
            it.remove();
            if (o.bloco != null && o.l.getEntity(o.bloco) != null) o.l.getEntity(o.bloco).discard();
            Dominio.consertar(o.l.getServer(), o.t.corps().id().getPath());
            o.l.sendParticles(net.minecraft.core.particles.ParticleTypes.FLASH, o.centro.x, o.centro.y, o.centro.z, 4, 2, 2, 2, 0);
            o.l.playSound(null, BlockPos.containing(o.centro), SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 8f, 0.8f);
            for (ServerPlayer q : o.l.getServer().getPlayerList().getPlayers())
                q.sendSystemMessage(Component.translatable("reconstrucao.lanterna.pronta", Component.translatable("corps.lanterna." + o.t.corps().id().getPath()))
                        .withStyle(st -> st.withColor(o.t.cor).withBold(true)));
        }
    }

    private Reconstrucao() {}
}
