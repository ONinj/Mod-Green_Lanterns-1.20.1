package com.lanterna.tradutor.client;

import com.lanterna.tradutor.Config;
import com.lanterna.tradutor.Idiomas;
import com.lanterna.tradutor.Rede;
import com.lanterna.tradutor.TradutorMod;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * A tecla que troca o idioma da sua fala (Ç no teclado brasileiro, ; no americano) e o aviso ao servidor de em
 * que idioma o seu jogo está (é nele que você lê os balões dos outros).
 */
public final class Teclas {
    public static final KeyMapping TROCAR = new KeyMapping("key.lanterna_tradutor.trocar", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_SEMICOLON, "key.categories.lanterna_tradutor");

    public static final KeyMapping LIGAR = new KeyMapping("key.lanterna_tradutor.ligar", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_APOSTROPHE, "key.categories.lanterna_tradutor");

    /** O idioma da fala: o escolhido, ou ("auto") o idioma do jogo. */
    public static String idiomaFala() {
        String c = Config.IDIOMA_FALA.get();
        return "auto".equalsIgnoreCase(c) ? idiomaJogo() : Idiomas.normalizar(c);
    }

    static String idiomaJogo() {
        return Idiomas.normalizar(Minecraft.getInstance().getLanguageManager().getSelected());
    }

    @Mod.EventBusSubscriber(modid = TradutorMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registro {
        @SubscribeEvent
        public static void teclas(RegisterKeyMappingsEvent e) { e.register(TROCAR); e.register(LIGAR); }
    }

    @Mod.EventBusSubscriber(modid = TradutorMod.MODID, value = Dist.CLIENT)
    public static final class Eventos {
        private static String leituraEnviada;
        private static int contador;

        @SubscribeEvent
        public static void entrou(ClientPlayerNetworkEvent.LoggingIn e) { leituraEnviada = null; aviso = 100; }

        /** 1.3.1: uns 5 s depois de entrar, uma linha no chat com o estado do tradutor (ligado, servidor, voice chat). */
        private static int aviso = -1;

        private static void avisar(Minecraft mc) {
            boolean servidor = Rede.CANAL.isRemotePresent(mc.getConnection().getConnection());
            boolean ligado = Config.ATIVO.get();
            Component c = Component.translatable("tradutor.lanterna_tradutor.estado").withStyle(ChatFormatting.AQUA)
                    .append(Component.translatable(ligado ? "tradutor.lanterna_tradutor.estado.ligado" : "tradutor.lanterna_tradutor.estado.desligado")
                            .withStyle(ligado ? ChatFormatting.GREEN : ChatFormatting.RED))
                    .append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.translatable(servidor ? "tradutor.lanterna_tradutor.estado.servidor_ok" : "tradutor.lanterna_tradutor.estado.servidor_nao")
                            .withStyle(servidor ? ChatFormatting.GREEN : ChatFormatting.RED))
                    .append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.translatable(Ouvido.vozAchada ? "tradutor.lanterna_tradutor.estado.voz_ok" : "tradutor.lanterna_tradutor.estado.voz_nao")
                            .withStyle(Ouvido.vozAchada ? ChatFormatting.GREEN : ChatFormatting.RED))
                    .append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.translatable("tradutor.lanterna_tradutor.estado.fala", idiomaFala().toUpperCase()).withStyle(ChatFormatting.GRAY));
            mc.player.displayClientMessage(c, false);
            if (!ligado) mc.player.displayClientMessage(Component.translatable("tradutor.lanterna_tradutor.estado.dica_ligar").withStyle(ChatFormatting.YELLOW), false);
        }

        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent e) {
            if (e.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.getConnection() == null) return;
            if (aviso > 0 && --aviso == 0) avisar(mc);
            while (LIGAR.consumeClick()) {
                boolean ligado = !Config.ATIVO.get();
                Config.ATIVO.set(ligado);
                mc.gui.setOverlayMessage(Component.translatable(ligado ? "tradutor.lanterna_tradutor.ligado" : "tradutor.lanterna_tradutor.desligado")
                        .withStyle(ligado ? ChatFormatting.GREEN : ChatFormatting.RED), false);
                avisar(mc);
            }
            while (TROCAR.consumeClick()) {
                String novo = Idiomas.PT.equals(idiomaFala()) ? Idiomas.EN : Idiomas.PT;
                Config.IDIOMA_FALA.set(novo);
                mc.gui.setOverlayMessage(Component.translatable("tradutor.lanterna_tradutor.falando_" + novo).withStyle(ChatFormatting.AQUA), false);
            }
            // a cada 2 segundos confere se o idioma do jogo mudou (e avisa o servidor)
            if (++contador % 40 != 0) return;
            String l = idiomaJogo();
            if (!l.equals(leituraEnviada) && Rede.CANAL.isRemotePresent(mc.getConnection().getConnection())) {
                Rede.CANAL.sendToServer(new Rede.Leitura(l));
                leituraEnviada = l;
            }
            Baloes.limpar();
        }
    }

    private Teclas() {}
}
