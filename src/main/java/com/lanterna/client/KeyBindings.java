package com.lanterna.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

public final class KeyBindings {
    public static final String CATEGORY = "key.categories.lanterna";

    public static final KeyMapping TOGGLE_FLIGHT = new KeyMapping(
            "key.lanterna.toggle_flight",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V,
            CATEGORY);

    public static final KeyMapping POCKET_RECHARGE = new KeyMapping(
            "key.lanterna.pocket_recharge",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_R,
            CATEGORY);

    public static final KeyMapping OPEN_LANTERN = new KeyMapping(
            "key.lanterna.open_lantern",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_K,
            CATEGORY);

    public static final KeyMapping TOGGLE_POWER = new KeyMapping(
            "key.lanterna.toggle_power",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_G,
            CATEGORY);

    public static final KeyMapping STAR_MAP = new KeyMapping(
            "key.lanterna.star_map",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_J,
            CATEGORY);

    // ---- Construtos e missões ----
    public static final KeyMapping CONSTRUCT_WHEEL = new KeyMapping(
            "key.lanterna.construct_wheel", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, CATEGORY);

    public static final KeyMapping CONSTRUCT_USE = new KeyMapping(
            "key.lanterna.construct_use", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, CATEGORY);

    public static final KeyMapping[] PRESETS = {
            preset(1, GLFW.GLFW_KEY_1), preset(2, GLFW.GLFW_KEY_2), preset(3, GLFW.GLFW_KEY_3), preset(4, GLFW.GLFW_KEY_4)};

    /** 1.0.2: esconde/mostra o painel e o marcador da missão (Alt+M; dá para trocar nos controles). */
    public static final KeyMapping ESCONDER_MISSOES = new KeyMapping(
            "key.lanterna.esconder_missoes", KeyConflictContext.IN_GAME, net.minecraftforge.client.settings.KeyModifier.ALT,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_M, CATEGORY);

    public static final KeyMapping JOURNAL = new KeyMapping(
            "key.lanterna.journal", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_M, CATEGORY);

    // ---- Naves ----
    public static final KeyMapping TECNICAS = new KeyMapping(
            "key.lanterna.tecnicas", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, CATEGORY);
    public static final KeyMapping[] TECNICA = {
            new KeyMapping("key.lanterna.tecnica_1", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Y, CATEGORY),
            new KeyMapping("key.lanterna.tecnica_2", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_U, CATEGORY),
            new KeyMapping("key.lanterna.tecnica_3", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_I, CATEGORY)};

    public static final KeyMapping PERFIL = new KeyMapping(
            "key.lanterna.perfil", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, CATEGORY);
    public static final KeyMapping COMUNICADOR = new KeyMapping(
            "key.lanterna.comunicador", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F4, CATEGORY);
    public static final KeyMapping CAMERA = new KeyMapping(
            "key.lanterna.camera", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F6, CATEGORY);
    public static final KeyMapping OMBRO = new KeyMapping(
            "key.lanterna.ombro", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F7, CATEGORY);

    public static final KeyMapping ARVORE = new KeyMapping(
            "key.lanterna.arvore", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_P, CATEGORY);
    public static final KeyMapping PORTAL = new KeyMapping(
            "key.lanterna.portal", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, CATEGORY);
    public static final KeyMapping TRAVAR_MIRA = new KeyMapping(
            "key.lanterna.travar_mira", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_TAB, CATEGORY);

    public static final KeyMapping NAVE_DESCER = new KeyMapping(
            "key.lanterna.nave_descer", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, CATEGORY);
    public static final KeyMapping NAVE_PORTA = new KeyMapping(
            "key.lanterna.nave_porta", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, CATEGORY);
    public static final KeyMapping NAVE_HANGAR = new KeyMapping(
            "key.lanterna.nave_hangar", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, CATEGORY);

    /** 0.49: Guia do Portador (tutorial do mod). */
    public static final KeyMapping GUIA = new KeyMapping(
            "key.lanterna.guia", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F9, CATEGORY);

    /** Oficina de Construtos (desenhar os próprios construtos): Alt+Z. */
    public static final KeyMapping OFICINA = new KeyMapping("key.lanterna.oficina", KeyConflictContext.IN_GAME,
            net.minecraftforge.client.settings.KeyModifier.ALT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, CATEGORY);

    /** 0.59.2: frenesi de propósito (quem domina a emoção do anel): Alt+G. */
    public static final KeyMapping FRENESI = new KeyMapping("key.lanterna.frenesi", KeyConflictContext.IN_GAME,
            net.minecraftforge.client.settings.KeyModifier.ALT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, CATEGORY);

    /** 1.6.1: os poderes do Arauto (Alt+X, Alt+C) e a transformação na entidade (Alt+V). */
    public static final KeyMapping ARAUTO_1 = new KeyMapping("key.lanterna.arauto_1", KeyConflictContext.IN_GAME,
            net.minecraftforge.client.settings.KeyModifier.ALT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, CATEGORY);
    public static final KeyMapping ARAUTO_2 = new KeyMapping("key.lanterna.arauto_2", KeyConflictContext.IN_GAME,
            net.minecraftforge.client.settings.KeyModifier.ALT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, CATEGORY);
    public static final KeyMapping ARAUTO_FORMA = new KeyMapping("key.lanterna.arauto_forma", KeyConflictContext.IN_GAME,
            net.minecraftforge.client.settings.KeyModifier.ALT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY);

    /** 1.8.1: escolher a entidade (para quem tem mais de uma) e o tamanho da forma: Alt+B. */
    public static final KeyMapping ARAUTO_ESCOLHER = new KeyMapping("key.lanterna.arauto_escolher", KeyConflictContext.IN_GAME,
            net.minecraftforge.client.settings.KeyModifier.ALT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, CATEGORY);

    /** 1.9.0: a Forma Verdadeira da entidade (com 100% do poder): Alt+T. */
    public static final KeyMapping ARAUTO_VERDADEIRA = new KeyMapping("key.lanterna.arauto_verdadeira", KeyConflictContext.IN_GAME,
            net.minecraftforge.client.settings.KeyModifier.ALT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_T, CATEGORY);

    /** 2.10.0: o Parallax devora o planeta mais perto (Forma Verdadeira, fundido ou dominante): Alt+Z. */
    public static final KeyMapping ARAUTO_DEVORAR = new KeyMapping("key.lanterna.arauto_devorar", KeyConflictContext.IN_GAME,
            net.minecraftforge.client.settings.KeyModifier.ALT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, CATEGORY);

    /** 1.8.2: Sentir as entidades e os Arautos (mostra no mapa por 1 minuto): Alt+F. */
    public static final KeyMapping ARAUTO_SENTIR = new KeyMapping("key.lanterna.arauto_sentir", KeyConflictContext.IN_GAME,
            net.minecraftforge.client.settings.KeyModifier.ALT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F, CATEGORY);

    /** 2.1.0: liga/desliga os poderes do Arauto (aura, olhos brilhando, energia vazando): Alt+G. */
    /** 2.9.4: o Baú do Anel. */
    public static final KeyMapping BAU_ANEL = new KeyMapping("key.lanterna.bau_anel", KeyConflictContext.IN_GAME,
            net.minecraftforge.client.settings.KeyModifier.ALT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_E, CATEGORY);

    /** 2.10.0: o menu da guilda. */
    public static final KeyMapping GUILDA_MENU = new KeyMapping("key.lanterna.guilda_menu", KeyConflictContext.IN_GAME,
            net.minecraftforge.client.settings.KeyModifier.ALT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_U, CATEGORY);

    public static final KeyMapping ARAUTO_ATIVAR = new KeyMapping("key.lanterna.arauto_ativar", KeyConflictContext.IN_GAME,
            net.minecraftforge.client.settings.KeyModifier.ALT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, CATEGORY);

    private static KeyMapping preset(int n, int key) {
        return new KeyMapping("key.lanterna.preset_" + n, KeyConflictContext.IN_GAME,
                net.minecraftforge.client.settings.KeyModifier.ALT, InputConstants.Type.KEYSYM, key, CATEGORY);
    }

    private KeyBindings() {}
}
