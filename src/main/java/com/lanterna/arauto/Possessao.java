package com.lanterna.arauto;

import com.lanterna.LanternaMod;
import com.lanterna.baterias.Tropa;
import com.lanterna.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * 1.9.1: a Possessão do Parallax (Forma Verdadeira, Alt+V): os tentáculos agarram o alvo, o corpo de quem possui some
 * e ele passa a ver pelos olhos do alvo e a controlar o corpo dele (andar, pular, olhar, bater, trocar o item da mão).
 * <ul>
 *  <li>Dura 60 s; a espera (3 min) conta depois que acaba.</li>
 *  <li>Quem foi possuído fica imune a possessões por 30 min.</li>
 *  <li>A vítima pode se soltar mais cedo apertando espaço (cada aperto tira meio segundo).</li>
 *  <li>Acaba se um dos dois morrer, sair do servidor ou mudar de mundo.</li>
 *  <li>A vítima não pode abrir o inventário, jogar itens fora, bater nem usar itens enquanto estiver possuída.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Possessao {
    public static final int DURA = 60 * 20;
    public static final int ESPERA = 180 * 20;
    public static final int IMUNE = 30 * 60 * 20;
    private static final String IMUNE_TAG = "lanterna_imune_possessao";

    private static final class Sessao {
        final UUID dono; final int alvoId; final int cor; final String tropa;
        long ate;
        // o último controle de quem possui
        float frente, lado, yaw, pitch; boolean pular, agachar, correr;
        Sessao(UUID dono, int alvoId, int cor, String tropa, long ate) { this.dono = dono; this.alvoId = alvoId; this.cor = cor; this.tropa = tropa; this.ate = ate; }
    }

    private static final Map<UUID, Sessao> SESSOES = new HashMap<>();

    public static boolean possuindo(ServerPlayer p) { return SESSOES.containsKey(p.getUUID()); }

    private static Sessao daVitima(Entity v) {
        for (Sessao s : SESSOES.values()) if (s.alvoId == v.getId()) return s;
        return null;
    }

    /** Até quando (tempo do jogo) a vítima está imune; jogadores guardam nos dados persistentes, mobs também. */
    private static long imuneAte(LivingEntity v) { return v.getPersistentData().getLong(IMUNE_TAG); }

    /** Chamado pela Possessão: devolve false se não deu (o alvo é imune ou já está possuído). */
    public static boolean comecar(ServerPlayer p, LivingEntity alvo, String tropa, int cor) {
        ServerLevel l = p.serverLevel();
        long agora = l.getGameTime();
        if (!(alvo instanceof ServerPlayer) && !(alvo instanceof Mob)) return false;
        if (alvo instanceof ServerPlayer q && (q.isSpectator() || q.isCreative())) return false;
        if (alvo instanceof ServerPlayer q) for (String e : Arautos.de(q))
            if (PoderesArauto.arautoDe(q, e) && PoderesArauto.pelaConfianca(q, e)) {
                p.displayClientMessage(Component.translatable("possessao.lanterna.protegido", q.getDisplayName(), Arautos.entidade(e)).withStyle(ChatFormatting.GRAY), true);
                q.displayClientMessage(Component.translatable("possessao.lanterna.defendido", Arautos.entidade(e)).withStyle(ChatFormatting.GOLD), true);
                return false;
            }
        long imune = imuneAte(alvo) - agora;
        if (imune > 0) {
            p.displayClientMessage(Component.translatable("possessao.lanterna.imune", alvo.getDisplayName(), (imune / 20 + 59) / 60).withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        if (daVitima(alvo) != null || SESSOES.containsKey(alvo.getUUID()) || possuindo(p)) return false;
        Sessao s = new Sessao(p.getUUID(), alvo.getId(), cor, tropa, agora + DURA);
        s.yaw = alvo.getYRot(); s.pitch = alvo.getXRot();
        SESSOES.put(p.getUUID(), s);
        if (alvo instanceof Mob m) {
            m.getNavigation().stop();
            m.setTarget(null);
            for (Goal.Flag f : Goal.Flag.values()) { m.goalSelector.disableControlFlag(f); m.targetSelector.disableControlFlag(f); }
        }
        p.setInvulnerable(true);
        Arautos.tag(p).putBoolean("possuindo", true);
        CorpoDaForma.atualizar(p);
        p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, DURA + 40, 0, false, false));
        p.teleportTo(l, alvo.getX(), alvo.getY(), alvo.getZ(), p.getYRot(), p.getXRot());
        Efeito.mandar(l, Efeito.ONDA, alvo.position(), cor, 5, 20);
        l.playSound(null, alvo.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.8f, 1.4f);
        estado(p, s, alvo, 1);
        if (alvo instanceof ServerPlayer q) {
            estado(q, s, p, 2);
            q.sendSystemMessage(Component.translatable("possessao.lanterna.vitima", p.getDisplayName(), Arautos.entidade(tropa)).withStyle(st -> st.withColor(cor).withBold(true)));
        }
        esconder(p, true);
        return true;
    }

    /** Fim: quem possuía reaparece ao lado, a vítima fica imune por 30 min e a espera de 3 min começa. */
    private static void terminar(MinecraftServerRef ref, Sessao s) {
        SESSOES.remove(s.dono);
        ServerPlayer p = ref.server.getPlayerList().getPlayer(s.dono);
        Entity v = null;
        if (p != null) v = p.serverLevel().getEntity(s.alvoId);
        if (v == null) for (ServerLevel l : ref.server.getAllLevels()) { v = l.getEntity(s.alvoId); if (v != null) break; }
        long agora = ref.server.overworld().getGameTime();
        if (v instanceof LivingEntity alvo) {
            alvo.getPersistentData().putLong(IMUNE_TAG, alvo.level().getGameTime() + IMUNE);
            if (alvo instanceof Mob m) for (Goal.Flag f : Goal.Flag.values()) { m.goalSelector.enableControlFlag(f); m.targetSelector.enableControlFlag(f); }
            if (alvo instanceof ServerPlayer q) {
                estado(q, s, p, 0);
                q.sendSystemMessage(Component.translatable("possessao.lanterna.livre").withStyle(ChatFormatting.GRAY));
            }
        }
        if (p != null) {
            p.setInvulnerable(p.isCreative() || p.isSpectator());
            p.removeEffect(MobEffects.INVISIBILITY);
            if (v != null && v.level() == p.level()) {
                Vec3 lado = v.getLookAngle().multiply(1, 0, 1).normalize().yRot((float) Math.PI / 2).scale(1.5);
                p.teleportTo(p.serverLevel(), v.getX() + lado.x, v.getY(), v.getZ() + lado.z, p.getYRot(), p.getXRot());
            }
            CompoundTag t = Arautos.tag(p);
            t.remove("possuindo");
            CorpoDaForma.atualizar(p);
            t.putLong("v_espera3", p.serverLevel().getGameTime() + ESPERA);
            estado(p, s, v, 0);
            esconder(p, false);
            Efeito.mandar(p.serverLevel(), Efeito.ONDA, p.position(), s.cor, 4, 16);
            EscolhaArauto.enviar(p);
        }
    }

    private record MinecraftServerRef(net.minecraft.server.MinecraftServer server) {}

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || SESSOES.isEmpty()) return;
        var ref = new MinecraftServerRef(e.getServer());
        for (Sessao s : SESSOES.values().toArray(new Sessao[0])) {
            ServerPlayer p = e.getServer().getPlayerList().getPlayer(s.dono);
            Entity v = p == null ? null : p.serverLevel().getEntity(s.alvoId);
            if (p == null || !p.isAlive() || !(v instanceof LivingEntity alvo) || !alvo.isAlive() || p.serverLevel().getGameTime() >= s.ate) {
                terminar(ref, s);
                continue;
            }
            // o corpo de quem possui vai junto, escondido dentro do outro
            if (p.distanceToSqr(alvo) > 36) p.teleportTo(p.serverLevel(), alvo.getX(), alvo.getY(), alvo.getZ(), p.getYRot(), p.getXRot());
            p.fallDistance = 0;
            if (alvo instanceof Mob m) mover(m, s);
            else if (alvo instanceof ServerPlayer q) mandar(q, new Comando(s.frente, s.lado, s.pular, s.agachar, s.correr, s.yaw, s.pitch));
            if (p.tickCount % 20 == 0) {
                estado(p, s, alvo, 1);
                if (alvo instanceof ServerPlayer q) estado(q, s, p, 2);
                esconder(p, true);
            }
        }
    }

    /** Um mob possuído anda para onde quem possui manda. */
    private static void mover(Mob m, Sessao s) {
        m.setTarget(null);
        m.setYRot(s.yaw); m.setYHeadRot(s.yaw); m.yBodyRot = s.yaw; m.setXRot(s.pitch);
        if (s.frente != 0 || s.lado != 0) {
            Vec3 dir = new Vec3(s.lado, 0, s.frente).normalize().yRot((float) Math.toRadians(-s.yaw));
            m.getMoveControl().setWantedPosition(m.getX() + dir.x * 3, m.getY(), m.getZ() + dir.z * 3, s.correr ? 1.6 : 1.1);
        } else m.getNavigation().stop();
        if (s.pular) m.getJumpControl().jump();
    }

    /** O golpe de quem possui sai do corpo da vítima. */
    private static void bater(ServerPlayer p, Sessao s) {
        Entity v = p.serverLevel().getEntity(s.alvoId);
        if (!(v instanceof LivingEntity alvo)) return;
        Vec3 olho = alvo.getEyePosition(), fim = olho.add(alvo.getLookAngle().scale(4));
        var hit = ProjectileUtil.getEntityHitResult(alvo.level(), alvo, olho, fim, alvo.getBoundingBox().expandTowards(alvo.getLookAngle().scale(4)).inflate(1),
                x -> x != p && x != alvo && x.isPickable() && !x.isSpectator());
        alvo.swing(InteractionHand.MAIN_HAND, true);
        if (hit == null) return;
        if (alvo instanceof ServerPlayer q) { q.resetAttackStrengthTicker(); q.attack(hit.getEntity()); }
        else if (alvo instanceof Mob m) m.doHurtTarget(hit.getEntity());
    }

    @SubscribeEvent
    public static void morte(LivingDeathEvent e) {
        if (SESSOES.isEmpty() || e.getEntity().level().isClientSide) return;
        var ref = new MinecraftServerRef(e.getEntity().getServer());
        Sessao s = SESSOES.get(e.getEntity().getUUID());
        if (s == null) s = daVitima(e.getEntity());
        if (s != null) terminar(ref, s);
    }

    @SubscribeEvent
    public static void saiu(PlayerEvent.PlayerLoggedOutEvent e) {
        if (SESSOES.isEmpty() || !(e.getEntity() instanceof ServerPlayer p)) return;
        var ref = new MinecraftServerRef(p.server);
        Sessao s = SESSOES.get(p.getUUID());
        if (s == null) s = daVitima(p);
        if (s != null) terminar(ref, s);
    }

    @SubscribeEvent
    public static void mudou(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (SESSOES.isEmpty() || !(e.getEntity() instanceof ServerPlayer p)) return;
        Sessao s = SESSOES.get(p.getUUID());
        if (s == null) s = daVitima(p);
        if (s != null) terminar(new MinecraftServerRef(p.server), s);
    }

    /** Entrou no servidor ainda invisível de uma possessão que caiu (o servidor fechou no meio): volta ao normal. */
    @SubscribeEvent
    public static void entrou(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && !SESSOES.containsKey(p.getUUID()) && Arautos.tag(p).getBoolean("possuindo")) {
            Arautos.tag(p).remove("possuindo");
            p.setInvulnerable(p.isCreative() || p.isSpectator());
            p.removeEffect(MobEffects.INVISIBILITY);
        }
    }

    // ===================== a rede =====================

    private static void mandar(ServerPlayer p, Object m) { if (ModNetwork.CHANNEL != null) ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), m); }

    private static void estado(ServerPlayer p, Sessao s, Entity outro, int papel) {
        int falta = (int) Math.max(0, s.ate - p.serverLevel().getGameTime());
        mandar(p, new Estado(papel, outro == null ? -1 : outro.getId(), falta, s.cor, outro == null ? "" : outro.getDisplayName().getString(), Arautos.entidade(s.tropa).getString()));
    }

    private static void esconder(ServerPlayer p, boolean sim) {
        if (ModNetwork.CHANNEL != null) ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), new Escondido(p.getId(), sim));
    }

    /** servidor → os dois: 0 = acabou, 1 = você está possuindo "outro", 2 = você está possuído por "outro". */
    public record Estado(int papel, int outro, int falta, int cor, String nome, String entidade) {
        public static void encode(Estado m, FriendlyByteBuf b) { b.writeVarInt(m.papel); b.writeVarInt(m.outro + 1); b.writeVarInt(m.falta); b.writeInt(m.cor); b.writeUtf(m.nome, 64); b.writeUtf(m.entidade, 64); }
        public static Estado decode(FriendlyByteBuf b) { return new Estado(b.readVarInt(), b.readVarInt() - 1, b.readVarInt(), b.readInt(), b.readUtf(64), b.readUtf(64)); }
        public static void handle(Estado m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.client.entidades.PossessaoCliente.estado(m));
            ctx.get().setPacketHandled(true);
        }
    }

    /** servidor → quem vê: esconder (ou mostrar de novo) o corpo de quem está possuindo. */
    public record Escondido(int id, boolean sim) {
        public static void encode(Escondido m, FriendlyByteBuf b) { b.writeVarInt(m.id); b.writeBoolean(m.sim); }
        public static Escondido decode(FriendlyByteBuf b) { return new Escondido(b.readVarInt(), b.readBoolean()); }
        public static void handle(Escondido m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.client.entidades.PossessaoCliente.escondido(m.id, m.sim));
            ctx.get().setPacketHandled(true);
        }
    }

    /** servidor → vítima: o controle de quem possui, aplicado no jogo dela. */
    public record Comando(float frente, float lado, boolean pular, boolean agachar, boolean correr, float yaw, float pitch) {
        public static void encode(Comando m, FriendlyByteBuf b) { b.writeFloat(m.frente); b.writeFloat(m.lado); b.writeByte((m.pular ? 1 : 0) | (m.agachar ? 2 : 0) | (m.correr ? 4 : 0)); b.writeFloat(m.yaw); b.writeFloat(m.pitch); }
        public static Comando decode(FriendlyByteBuf b) { float f = b.readFloat(), l = b.readFloat(); int x = b.readByte(); return new Comando(f, l, (x & 1) != 0, (x & 2) != 0, (x & 4) != 0, b.readFloat(), b.readFloat()); }
        public static void handle(Comando m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.lanterna.client.entidades.PossessaoCliente.comando(m));
            ctx.get().setPacketHandled(true);
        }
    }

    /** quem possui → servidor: o teclado e o mouse dele (tipo 0), um golpe (1), o item da mão (2, slot); vítima → servidor: resistir (3). */
    public record Controle(int tipo, float frente, float lado, boolean pular, boolean agachar, boolean correr, float yaw, float pitch, int slot) {
        public static void encode(Controle m, FriendlyByteBuf b) { b.writeVarInt(m.tipo); b.writeFloat(m.frente); b.writeFloat(m.lado); b.writeByte((m.pular ? 1 : 0) | (m.agachar ? 2 : 0) | (m.correr ? 4 : 0)); b.writeFloat(m.yaw); b.writeFloat(m.pitch); b.writeVarInt(m.slot); }
        public static Controle decode(FriendlyByteBuf b) { int t = b.readVarInt(); float f = b.readFloat(), l = b.readFloat(); int x = b.readByte(); return new Controle(t, f, l, (x & 1) != 0, (x & 2) != 0, (x & 4) != 0, b.readFloat(), b.readFloat(), b.readVarInt()); }
        public static void handle(Controle m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            ctx.get().setPacketHandled(true);
            if (p == null) return;
            if (m.tipo == 3) {
                Sessao s = daVitima(p);
                if (s != null) s.ate -= 10;
                return;
            }
            Sessao s = SESSOES.get(p.getUUID());
            if (s == null) return;
            switch (m.tipo) {
                case 0 -> {
                    s.frente = Math.max(-1, Math.min(1, m.frente)); s.lado = Math.max(-1, Math.min(1, m.lado));
                    s.pular = m.pular; s.agachar = m.agachar; s.correr = m.correr;
                    s.yaw = m.yaw; s.pitch = Math.max(-90, Math.min(90, m.pitch));
                }
                case 1 -> bater(p, s);
                case 2 -> {
                    Entity v = p.serverLevel().getEntity(s.alvoId);
                    if (v instanceof ServerPlayer q && m.slot >= 0 && m.slot < 9) {
                        q.getInventory().selected = m.slot;
                        q.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(m.slot));
                    }
                }
                default -> {}
            }
        }
    }

    private Possessao() {}
}
