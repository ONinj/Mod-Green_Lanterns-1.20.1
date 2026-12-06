package com.lanterna.tradutor.client;

import com.lanterna.tradutor.Rede;
import com.lanterna.tradutor.TradutorMod;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Os balões em cima da cabeça de quem falou: fundo na cor da Tropa (do anel), texto já traduzido para o idioma do
 * seu jogo. Ficam de 4 a 12 segundos, conforme o tamanho da frase. Quando a frase não foi traduzida (mesmo idioma
 * que o seu, ou o DeepL falhou), aparece a sigla do idioma original.
 */
@Mod.EventBusSubscriber(modid = TradutorMod.MODID, value = Dist.CLIENT)
public final class Baloes {
    private record Balao(String texto, int cor, long ate) {}

    private static final Map<Integer, Balao> ATIVOS = new ConcurrentHashMap<>();
    private static final int LARGURA = 170;      // largura máxima de uma linha (em pixels da fonte)

    public static void receber(Rede.Balao b) {
        String t = b.texto();
        Minecraft mc = Minecraft.getInstance();
        if (!b.traduzido() && !b.idiomaOriginal().equals(Teclas.idiomaJogo())) t = "[" + b.idiomaOriginal().toUpperCase() + "] " + t;
        long dura = Math.min(12_000, 4_000 + 60L * t.length());
        ATIVOS.put(b.entidade(), new Balao(t, b.cor(), System.currentTimeMillis() + dura));
    }

    /** O que o anel entendeu da SUA fala e a tradução (aparece no chat, só para você). */
    public static void retorno(Rede.Retorno r) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !com.lanterna.tradutor.Config.MOSTRAR_RETORNO.get()) return;
        String outro = "pt".equals(r.idioma()) ? "EN" : "PT";
        Component c = Component.literal("[" + r.idioma().toUpperCase() + "] " + r.original()).withStyle(net.minecraft.ChatFormatting.GRAY);
        if (!r.traducao().isEmpty())
            c = c.copy().append(Component.literal("  →  [" + outro + "] " + r.traducao()).withStyle(net.minecraft.ChatFormatting.AQUA));
        else
            c = c.copy().append(Component.literal("  ").append(Component.translatable("tradutor.lanterna_tradutor.falha." + r.erro()))
                    .withStyle(net.minecraft.ChatFormatting.YELLOW));
        mc.player.displayClientMessage(c, false);
    }

    static void limpar() {
        long agora = System.currentTimeMillis();
        ATIVOS.values().removeIf(b -> b.ate < agora);
    }

    @SubscribeEvent
    public static void desenhar(RenderLivingEvent.Post<?, ?> e) {
        LivingEntity ent = e.getEntity();
        Balao b = ATIVOS.get(ent.getId());
        if (b == null || b.ate < System.currentTimeMillis()) return;
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        List<FormattedCharSequence> linhas = font.split(Component.literal(b.texto), LARGURA);
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        ps.translate(0, ent.getBbHeight() + 0.5, 0);          // a mesma altura do nome do jogador
        ps.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        ps.scale(-0.025f, -0.025f, 0.025f);
        Matrix4f m = ps.last().pose();
        int fundo = 0xC8000000 | (b.cor & 0xFFFFFF);
        int r = (b.cor >> 16) & 255, g = (b.cor >> 8) & 255, bl = b.cor & 255;
        int letra = (r * 299 + g * 587 + bl * 114) / 1000 > 150 ? 0xFF101010 : 0xFFFFFFFF;  // letra escura em cor clara
        int n = linhas.size();
        for (int i = 0; i < n; i++) {
            FormattedCharSequence l = linhas.get(i);
            float x = -font.width(l) / 2f;
            float y = -14 - (n - i) * 10;                        // de cima para baixo, terminando logo acima do nome
            font.drawInBatch(l, x, y, letra, false, m, e.getMultiBufferSource(), Font.DisplayMode.NORMAL, fundo, LightTexture.FULL_BRIGHT);
        }
        ps.popPose();
    }

    private Baloes() {}
}
