package com.lanterna.client.entidades;

import com.lanterna.arauto.EscolhaArauto;
import com.lanterna.baterias.Tropa;
import com.lanterna.client.KeyBindings;
import com.lanterna.client.hud.Hud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/**
 * 1.8.1: a barra das entidades, à direita da barra de itens (a do anel continua à esquerda):
 * <pre>
 *   [B: a entidade escolhida] | [X: primeiro poder] [C: segundo poder] [V: transformação]
 * </pre>
 * Todas com Alt. Alt+B abre a escolha da entidade (para quem tem mais de uma) e do tamanho da forma. Cada poder mostra
 * a espera enchendo; os que a entidade não dá (bênção, Arauto à força) ficam com um cadeado.
 */
public final class ArautoHud {
    /** O tamanho do slot e o espaço depois do primeiro (encolhem quando a tela é estreita, com a interface grande). */
    private static int SLOT = 20, GAP = 10;

    // ---- o estado (o servidor manda a cada meio segundo) ----
    static int[] ids = new int[0], modos = new int[0], pcts = new int[0];
    static int escolhida = -1, forma = -1;
    static float tamanho = 1f;
    /** 1.9.9: a Forma Cósmica ligada (o servidor manda o tamanho negativo quando ela está ligada). */
    static boolean cosmico = false;
    private static int espera1, espera2, esperaForma, formaFalta, esperaSentir, sentirFalta;
    /** 1.9.0: a forma verdadeira (tropa ou -1), quanto falta dela, a espera e se a escolhida está a 100%. */
    static int verdadeira = -1;
    private static int verdadeiraFalta, esperaVerdadeira;
    static boolean pleno;
    private static long recebido;

    public static void receber(EscolhaArauto.Estado m) {
        ids = m.ids(); modos = m.modos(); pcts = m.pcts(); escolhida = m.escolhida(); forma = m.forma(); tamanho = Math.abs(m.tamanho()); cosmico = m.tamanho() < 0;
        espera1 = m.espera1(); espera2 = m.espera2(); esperaForma = m.esperaForma(); formaFalta = m.formaFalta();
        esperaSentir = m.esperaSentir(); sentirFalta = m.sentirFalta();
        verdadeira = m.verdadeira(); verdadeiraFalta = m.verdadeiraFalta(); esperaVerdadeira = m.esperaVerdadeira(); pleno = m.pleno();
        var mc = Minecraft.getInstance();
        recebido = mc.level == null ? 0 : mc.level.getGameTime();
    }

    public static void limpar() { ids = new int[0]; modos = new int[0]; escolhida = -1; forma = -1; verdadeira = -1; }

    /** 1.9.0: o ícone dos três poderes da forma verdadeira (por enquanto, os do Parallax; as outras usam estes até ganharem os seus). */
    static ItemStack poderVerdadeiro(int tropa, int n) {
        if (tropa == Tropa.VERDE.ordinal()) return new ItemStack(switch (n) { case 1 -> Items.ANVIL; case 2 -> Items.EMERALD_BLOCK; default -> Items.NETHER_STAR; });
        if (tropa == Tropa.INDIGO.ordinal()) return new ItemStack(switch (n) { case 1 -> Items.ENDER_PEARL; case 2 -> Items.GHAST_TEAR; default -> Items.PRISMARINE_CRYSTALS; });
        if (tropa == Tropa.VIOLETA.ordinal()) return new ItemStack(switch (n) { case 1 -> Items.AMETHYST_SHARD; case 2 -> Items.LEAD; default -> Items.PINK_TULIP; });
        if (tropa == Tropa.AZUL.ordinal()) return new ItemStack(switch (n) { case 1 -> Items.GLOWSTONE_DUST; case 2 -> Items.SHIELD; default -> Items.BEACON; });
        if (tropa == Tropa.LARANJA.ordinal()) return new ItemStack(switch (n) { case 1 -> Items.GOLD_INGOT; case 2 -> Items.CHAIN; default -> Items.TOTEM_OF_UNDYING; });
        if (tropa == Tropa.VERMELHO.ordinal()) return new ItemStack(switch (n) { case 1 -> Items.FIRE_CHARGE; case 2 -> Items.NETHERITE_AXE; default -> Items.REDSTONE; });
        return new ItemStack(switch (n) { case 1 -> Items.GOAT_HORN; case 2 -> Items.POINTED_DRIPSTONE; default -> Items.SCULK_VEIN; });
    }

    public static boolean temEntidade() { return ids.length > 0; }

    static int modo(int tropa) {
        for (int i = 0; i < ids.length; i++) if (ids[i] == tropa) return modos[i];
        return -1;
    }

    private static int falta(int t) {
        var mc = Minecraft.getInstance();
        long passou = mc.level == null ? 0 : mc.level.getGameTime() - recebido;
        return (int) Math.max(0, t - passou);
    }

    /** O ícone de cada entidade (verde, amarelo, vermelho, laranja, azul, índigo, violeta). */
    static ItemStack icone(int tropa) {
        return new ItemStack(switch (tropa) {
            case 0 -> Items.EMERALD; case 1 -> Items.GLOWSTONE_DUST; case 2 -> Items.BLAZE_POWDER; case 3 -> Items.GOLD_INGOT;
            case 4 -> Items.HEART_OF_THE_SEA; case 5 -> Items.AMETHYST_SHARD; default -> Items.PINK_PETALS;
        });
    }

    /** O ícone de cada poder (1 ou 2) de cada entidade. */
    static ItemStack poder(int tropa, int n) {
        return new ItemStack(switch (tropa * 2 + n - 1) {
            case 0 -> Items.SHIELD; case 1 -> Items.TOTEM_OF_UNDYING;          // verde: Muralha, Égide
            case 2 -> Items.WITHER_ROSE; case 3 -> Items.PHANTOM_MEMBRANE;     // amarelo: Onda de Pavor, Pesadelo
            case 4 -> Items.REDSTONE; case 5 -> Items.FIRE_CHARGE;             // vermelho: Fúria, Sangue Ardente
            case 6 -> Items.GOLDEN_APPLE; case 7 -> Items.ROTTEN_FLESH;        // laranja: Fome, Devorar
            case 8 -> Items.GLOW_BERRIES; case 9 -> Items.ENCHANTED_GOLDEN_APPLE; // azul: Luz, Renascer
            case 10 -> Items.FEATHER; case 11 -> Items.WHITE_DYE;              // índigo: Salto, Paz
            case 12 -> Items.BOW; default -> Items.LEAD;                       // violeta: Caçada, Laço
        });
    }

    public static final IGuiOverlay HUD = (ForgeGui gui, GuiGraphics g, float pt, int width, int height) -> {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator() || ids.length == 0 || escolhida < 0) return;
        SLOT = 20; GAP = 10;
        int x = width / 2 + 91 + 12;
        if (x + SLOT * 6 + GAP + 8 > width - 2) { SLOT = 18; GAP = 4; x = width / 2 + 91 + 7; }
        int y = height - SLOT - 2;
        int largura = SLOT * 6 + GAP + 8;
        if (x + largura - 4 > width) return;
        Tropa t = Tropa.values()[escolhida];
        int cor = t.cor, modo = modo(escolhida);
        Hud.panel(g, x - 4, y - 4, largura, SLOT + 8, cor, 0.85f);
        var font = Hud.font();
        // o nome da entidade em cima
        Component nome = Component.translatable("prisao.lanterna." + t.nome + ".nome");
        g.drawString(font, nome, x, y - 14, Hud.argb(cor, 255), true);
        if (ids.length > 1) g.drawString(font, Component.literal("+" + (ids.length - 1)), x + font.width(nome) + 4, y - 14, 0xFFB0B0B0, true);
        slot(g, x, y, icone(escolhida), KeyBindings.ARAUTO_ESCOLHER, cor, 0, false, true, false);
        int x2 = x + SLOT + GAP;
        boolean vd = verdadeira >= 0;
        String vn = vd ? Tropa.values()[verdadeira].nome : "";
        int[] ev = {0, com.lanterna.arauto.FormaVerdadeira.espera(vn, 1), com.lanterna.arauto.FormaVerdadeira.espera(vn, 2), com.lanterna.arauto.FormaVerdadeira.espera(vn, 3)};
        if (vd) {
            // 1.9.0: na forma verdadeira, X, C e V são os três poderes dela
            slot(g, x2, y, poderVerdadeiro(verdadeira, 1), KeyBindings.ARAUTO_1, cor, frac(falta(espera1), ev[1]), false, false, false);
            slot(g, x2 + SLOT, y, poderVerdadeiro(verdadeira, 2), KeyBindings.ARAUTO_2, cor, frac(falta(espera2), ev[2]), false, false, false);
            slot(g, x2 + SLOT * 2, y, poderVerdadeiro(verdadeira, 3), KeyBindings.ARAUTO_FORMA, cor, frac(falta(esperaForma), ev[3]), false, false, false);
        } else {
            slot(g, x2, y, poder(escolhida, 1), KeyBindings.ARAUTO_1, cor, frac(falta(espera1), modo == EscolhaArauto.BENCAO ? 90 * 20 : 30 * 20), false, false, false);
            slot(g, x2 + SLOT, y, poder(escolhida, 2), KeyBindings.ARAUTO_2, cor, frac(falta(espera2), 60 * 20), modo != EscolhaArauto.CONFIANCA, false, false);
        }
        boolean transformado = forma >= 0 && !vd;
        if (!vd) {
            float f = transformado ? 1f - Math.min(1f, falta(formaFalta) / (120f * 20)) : frac(falta(esperaForma), 15 * 20);
            slot(g, x2 + SLOT * 2, y, new ItemStack(Items.NETHER_STAR), KeyBindings.ARAUTO_FORMA, cor, f, modo == EscolhaArauto.BENCAO, false, transformado);
        }
        // 1.9.0: a Forma Verdadeira (Alt+T): trancada até 100%; enquanto dura, mostra o tempo
        float ft = vd ? 1f - Math.min(1f, falta(verdadeiraFalta) / (float) com.lanterna.arauto.FormaVerdadeira.DURA)
                : frac(falta(esperaVerdadeira), com.lanterna.arauto.FormaVerdadeira.ESPERA);
        slot(g, x2 + SLOT * 3, y, new ItemStack(Items.DRAGON_HEAD), KeyBindings.ARAUTO_VERDADEIRA, cor, ft, !pleno && !vd, false, vd);
        if (vd) {
            String s3 = (falta(verdadeiraFalta) + 19) / 20 + "s";
            g.drawString(font, s3, x2 + SLOT * 4 - 2 - font.width(s3), y - 10, Hud.argb(cor, 255), true);
        }
        // 1.8.2: Sentir (só Arautos): enquanto dura, a barra mostra o tempo; depois, a espera
        boolean arauto = false;
        for (int md : modos) if (md != EscolhaArauto.BENCAO) arauto = true;
        boolean sentindo = falta(sentirFalta) > 0;
        float fs = sentindo ? 1f - falta(sentirFalta) / (60f * 20) : frac(falta(esperaSentir), 180 * 20);
        slot(g, x2 + SLOT * 4, y, new ItemStack(Items.ENDER_EYE), KeyBindings.ARAUTO_SENTIR, cor, fs, !arauto, false, sentindo);
        if (sentindo) {
            String s2 = (falta(sentirFalta) + 19) / 20 + "s";
            g.drawString(font, s2, x2 + SLOT * 5 - 2 - font.width(s2), y - 10, 0xFFE0B0FF, true);
        }
        if (transformado) {
            String s = (falta(formaFalta) + 19) / 20 + "s";
            g.drawString(font, s, x2 + SLOT * 3 - 2 - font.width(s), y - 10, Hud.argb(cor, 255), true);
        }
    };

    private static float frac(int falta, int total) { return falta <= 0 ? 0 : Math.min(1f, falta / (float) total); }

    private static void slot(GuiGraphics g, int x, int y, ItemStack icone, net.minecraft.client.KeyMapping tecla, int cor, float espera,
                             boolean travado, boolean principal, boolean ativo) {
        g.fill(x, y, x + SLOT - 2, y + SLOT - 2, principal || ativo ? Hud.argb(cor, ativo ? 140 : 80) : 0x80000000);
        g.renderItem(icone, x + (SLOT - 18) / 2, y + (SLOT - 18) / 2);
        if (espera > 0) {
            int h = (int) ((SLOT - 2) * espera);
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.fill(x, y + SLOT - 2 - h, x + SLOT - 2, y + SLOT - 2, ativo ? Hud.argb(cor, 90) : 0xA0000000);
            g.pose().popPose();
        }
        var font = Hud.font();
        g.pose().pushPose();
        g.pose().translate(0, 0, 220);
        if (travado) {
            g.fill(x, y, x + SLOT - 2, y + SLOT - 2, 0xA0101010);
            g.drawString(font, "×", x + 5, y + 4, 0xFF909090, true);
        }
        if (ativo) g.fill(x, y + SLOT - 3, x + SLOT - 2, y + SLOT - 2, Hud.argb(cor, 255));
        String k = tecla.getKey().getDisplayName().getString();
        if (k.length() > 2) k = k.substring(0, 1);
        g.drawString(font, Component.literal(k), x + SLOT - 2 - font.width(k), y + SLOT - 10, 0xFFFFFFFF, true);
        g.pose().popPose();
    }

    private ArautoHud() {}
}
