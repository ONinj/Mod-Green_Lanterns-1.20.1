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
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Os balões em cima da cabeça de quem falou: fundo na cor da Tropa (do anel), texto já traduzido para o idioma do
 * seu jogo. Funcionam como o chat: a fala nova entra embaixo, as anteriores sobem, e cada uma some no seu tempo
 * (de 6 a 15 segundos, conforme o tamanho; nos últimos 1,5 s ela vai sumindo aos poucos). No máximo 4 falas por
 * jogador. Quando a frase não foi traduzida (mesmo idioma que o seu, ou o DeepL falhou), aparece a sigla do idioma
 * original.
 */
@Mod.EventBusSubscriber(modid = TradutorMod.MODID, value = Dist.CLIENT)
public final class Baloes {
    private record Balao(String texto, int cor, long ate) {}

    private static final Map<Integer, List<Balao>> ATIVOS = new ConcurrentHashMap<>();
    private static final int MAX_FALAS = 4;
    private static final long SUMINDO_MS = 1500;
    private static final int LARGURA = 170;      // largura máxima de uma linha (em pixels da fonte)

    public static void receber(Rede.Balao b) {
        if (!com.lanterna.tradutor.Config.ATIVO.get()) return;      // tradutor desligado: não mostra balões
        String t = b.texto();
        Minecraft mc = Minecraft.getInstance();
        if (!b.traduzido() && !b.idiomaOriginal().equals(Teclas.idiomaJogo())) t = "[" + b.idiomaOriginal().toUpperCase() + "] " + t;
        long dura = Math.min(15_000, 6_000 + 60L * t.length());
        List<Balao> l = ATIVOS.computeIfAbsent(b.entidade(), k -> new CopyOnWriteArrayList<>());
        l.add(new Balao(t, b.cor(), System.currentTimeMillis() + dura));
        while (l.size() > MAX_FALAS) l.remove(0);
    }

    private static java.lang.reflect.Method legendaHolo;
    private static boolean tentouHolo;

    /** A fala de quem está na ligação do comunicador (F4): vai para cima do holograma dele (New Lanterns). */
    public static void legenda(Rede.Legenda l) {
        if (!com.lanterna.tradutor.Config.ATIVO.get()) return;
        if (!tentouHolo) {
            tentouHolo = true;
            try { legendaHolo = Class.forName("com.lanterna.client.voz.Holograma").getMethod("legenda", java.util.UUID.class, String.class, int.class); }
            catch (Throwable ignored) {}
        }
        if (legendaHolo != null) try { legendaHolo.invoke(null, l.quem(), l.texto(), l.cor()); } catch (Throwable ignored) {}
    }

    /** O que o anel entendeu da SUA fala e a tradução (aparece no chat, só para você). */
    public static void retorno(Rede.Retorno r) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !com.lanterna.tradutor.Config.MOSTRAR_RETORNO.get() || !com.lanterna.tradutor.Config.ATIVO.get()) return;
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
        ATIVOS.values().forEach(l -> l.removeIf(b -> b.ate < agora));
        ATIVOS.values().removeIf(List::isEmpty);
    }

    @SubscribeEvent
    public static void desenhar(RenderLivingEvent.Post<?, ?> e) {
        LivingEntity ent = e.getEntity();
        if (!com.lanterna.tradutor.Config.ATIVO.get()) return;
        List<Balao> falas = ATIVOS.get(ent.getId());
        if (falas == null || falas.isEmpty()) return;
        long agora = System.currentTimeMillis();
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        ps.translate(0, ent.getBbHeight() + 0.5, 0);          // a mesma altura do nome do jogador
        ps.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        ps.scale(-0.025f, -0.025f, 0.025f);
        Matrix4f m = ps.last().pose();
        // de baixo para cima: a fala mais nova fica logo acima do nome, as antigas vão subindo
        float y = -14;
        for (int k = falas.size() - 1; k >= 0; k--) {
            Balao b = falas.get(k);
            long resta = b.ate - agora;
            if (resta <= 0) continue;
            float alfa = Math.min(1f, resta / (float) SUMINDO_MS);   // some aos poucos no fim
            List<FormattedCharSequence> linhas = font.split(Component.literal(b.texto), LARGURA);
            int r = (b.cor >> 16) & 255, g = (b.cor >> 8) & 255, bl = b.cor & 255;
            int aFundo = Math.round(0xC8 * alfa), aLetra = Math.max(8, Math.round(0xFF * alfa));   // letra com alfa < 4 o jogo pinta opaca
            int fundo = (aFundo << 24) | (b.cor & 0xFFFFFF);
            int letra = (aLetra << 24) | ((r * 299 + g * 587 + bl * 114) / 1000 > 150 ? 0x101010 : 0xFFFFFF);  // letra escura em cor clara
            y -= linhas.size() * 10;
            for (int i = 0; i < linhas.size(); i++) {
                FormattedCharSequence l = linhas.get(i);
                float x = -font.width(l) / 2f;
                font.drawInBatch(l, x, y + i * 10, letra, false, m, e.getMultiBufferSource(), Font.DisplayMode.NORMAL, fundo, LightTexture.FULL_BRIGHT);
            }
            y -= 3;                                              // um respiro entre uma fala e outra
        }
        ps.popPose();
    }

    private Baloes() {}
}
