package com.lanterna.client.entidades;

import com.lanterna.LanternaMod;
import com.lanterna.arauto.Possessao;
import com.lanterna.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.Set;

/**
 * 1.9.1: a Possessão no jogo de cada um.
 * <ul>
 *  <li>Quem possui: a câmera vai para os olhos do outro; o teclado e o mouse dele vão para o servidor, e o próprio
 *      corpo fica parado (e invisível para todos).</li>
 *  <li>Quem é possuído: o corpo anda, pula e olha como quem possui manda; o teclado e o mouse dele não funcionam
 *      (só o chat), e o espaço serve para resistir.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PossessaoCliente {
    private static final Set<Integer> ESCONDIDOS = new HashSet<>();
    private static int papel, outro = -1, cor;
    private static int falta;
    private static String nome = "", entidade = "";
    private static Possessao.Comando ultimo;
    private static int slot = -1;
    private static long tiques;

    public static void estado(Possessao.Estado m) {
        Minecraft mc = Minecraft.getInstance();
        boolean era = papel == 1;
        papel = m.papel(); outro = m.outro(); falta = m.falta(); cor = m.cor(); nome = m.nome(); entidade = m.entidade();
        if (papel != 2) ultimo = null;
        if (era && papel != 1 && mc.player != null) {
            mc.setCameraEntity(mc.player);
            mc.player.noPhysics = false;
        }
        if (papel == 1) slot = -1;
    }

    public static boolean escondido(int id) { return ESCONDIDOS.contains(id); }

    public static void escondido(int id, boolean sim) {
        if (sim) ESCONDIDOS.add(id); else ESCONDIDOS.remove(id);
        com.lanterna.arauto.CorpoDaForma.escondido(Minecraft.getInstance().level, id, sim);
    }

    public static void comando(Possessao.Comando m) {
        Minecraft mc = Minecraft.getInstance();
        if (papel != 2 || mc.player == null) return;
        ultimo = m;
        mc.player.yRotO = mc.player.getYRot();
        mc.player.xRotO = mc.player.getXRot();
        mc.player.setYRot(m.yaw()); mc.player.setXRot(m.pitch());
        mc.player.setYHeadRot(m.yaw());
    }

    private static void enviar(Possessao.Controle c) { if (ModNetwork.CHANNEL != null) ModNetwork.CHANNEL.sendToServer(c); }

    // ===================== a cada tique =====================

    @SubscribeEvent
    public static void tique(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) { papel = 0; ESCONDIDOS.clear(); return; }
        if (papel == 0) return;
        tiques++;
        if (falta > 0) falta--;
        var o = mc.options;
        if (papel == 1) {
            Entity alvo = mc.level.getEntity(outro);
            if (alvo == null) return;
            if (mc.getCameraEntity() != alvo) mc.setCameraEntity(alvo);
            mc.player.setPos(alvo.getX(), alvo.getY(), alvo.getZ());
            mc.player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            mc.player.noPhysics = true;
            float frente = (o.keyUp.isDown() ? 1 : 0) - (o.keyDown.isDown() ? 1 : 0);
            float lado = (o.keyLeft.isDown() ? 1 : 0) - (o.keyRight.isDown() ? 1 : 0);
            enviar(new Possessao.Controle(0, frente, lado, o.keyJump.isDown(), o.keyShift.isDown(), o.keySprint.isDown(), mc.player.getYRot(), mc.player.getXRot(), 0));
            int s = mc.player.getInventory().selected;
            if (s != slot) { slot = s; enviar(new Possessao.Controle(2, 0, 0, false, false, false, 0, 0, s)); }
        } else if (papel == 2) {
            // o que é dele não funciona; o espaço é para resistir
            while (o.keyDrop.consumeClick()) {}
            while (o.keyInventory.consumeClick()) {}
            while (o.keySwapOffhand.consumeClick()) {}
            for (var k : o.keyHotbarSlots) while (k.consumeClick()) {}
            while (o.keyJump.consumeClick()) enviar(new Possessao.Controle(3, 0, 0, false, false, false, 0, 0, 0));
            if (ultimo != null) mc.player.setSprinting(ultimo.correr() && ultimo.frente() > 0);
        }
    }

    /** O mouse de quem é possuído não mexe a cabeça; quem possui vê o corpo do outro virar junto com o seu mouse. */
    @SubscribeEvent
    public static void quadro(TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.START || papel == 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (papel == 2 && ultimo != null) {
            mc.player.setYRot(ultimo.yaw()); mc.player.setXRot(ultimo.pitch());
        } else if (papel == 1 && mc.level.getEntity(outro) instanceof LivingEntity alvo) {
            alvo.setYRot(mc.player.getYRot()); alvo.yRotO = mc.player.yRotO;
            alvo.setXRot(mc.player.getXRot()); alvo.xRotO = mc.player.xRotO;
            alvo.setYHeadRot(mc.player.getYRot()); alvo.yHeadRotO = mc.player.yRotO;
        }
    }

    @SubscribeEvent
    public static void andar(MovementInputUpdateEvent e) {
        if (papel == 0) return;
        var in = e.getInput();
        if (papel == 1 || ultimo == null) {
            in.forwardImpulse = 0; in.leftImpulse = 0; in.up = in.down = in.left = in.right = false; in.jumping = false; in.shiftKeyDown = false;
            return;
        }
        Possessao.Comando c = ultimo;
        float lento = c.agachar() ? 0.3f : 1f;
        in.forwardImpulse = c.frente() * lento; in.leftImpulse = c.lado() * lento;
        in.up = c.frente() > 0; in.down = c.frente() < 0; in.left = c.lado() > 0; in.right = c.lado() < 0;
        in.jumping = c.pular(); in.shiftKeyDown = c.agachar();
    }

    /** Bater e usar: quem possui bate com o corpo do outro; quem é possuído não bate nem usa nada. */
    @SubscribeEvent
    public static void clique(InputEvent.InteractionKeyMappingTriggered e) {
        if (papel == 0) return;
        e.setCanceled(true);
        e.setSwingHand(false);
        if (papel == 1 && e.isAttack()) enviar(new Possessao.Controle(1, 0, 0, false, false, false, 0, 0, 0));
    }

    @SubscribeEvent
    public static void tela(ScreenEvent.Opening e) {
        if (papel != 0 && e.getNewScreen() instanceof AbstractContainerScreen<?>) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void esconder(RenderPlayerEvent.Pre e) {
        if (ESCONDIDOS.contains(e.getEntity().getId())) e.setCanceled(true);
    }

    // ===================== a tela =====================

    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post e) {
        if (papel == 0) return;
        Minecraft mc = Minecraft.getInstance();
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        float t = tiques + e.getPartialTick();
        int a = (int) (90 + 60 * Math.sin(t * 0.3));
        int c = (a << 24) | (cor & 0xFFFFFF);
        int tremor = papel == 2 ? (int) (Math.sin(t * 2.1) * 2) : 0;
        int b = 6 + (int) (3 * Math.sin(t * 0.5));
        g.fill(0, 0, w, b + tremor, c);
        g.fill(0, h - b + tremor, w, h, c);
        g.fill(0, 0, b + tremor, h, c);
        g.fill(w - b + tremor, 0, w, h, c);
        int seg = (falta + 19) / 20;
        Component linha = papel == 2
                ? Component.translatable("possessao.lanterna.hud_vitima", nome, entidade, seg)
                : Component.translatable("possessao.lanterna.hud_dono", nome, seg);
        g.drawCenteredString(mc.font, linha, w / 2 + tremor, 22, 0xFF000000 | cor);
        if (papel == 2) g.drawCenteredString(mc.font, Component.translatable("possessao.lanterna.hud_resistir"), w / 2, 34, 0xFFE0E0E0);
    }

    private PossessaoCliente() {}
}
