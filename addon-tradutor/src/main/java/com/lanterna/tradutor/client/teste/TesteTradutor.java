package com.lanterna.tradutor.client.teste;

import com.lanterna.tradutor.Rede;
import com.lanterna.tradutor.TradutorMod;
import com.lanterna.tradutor.client.Baloes;
import com.lanterna.tradutor.client.Whisper;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Teste automático (só no desenvolvimento, não vai no jar): gradle runTestClient -Psemsvc */
@Mod.EventBusSubscriber(modid = TradutorMod.MODID, value = Dist.CLIENT)
public final class TesteTradutor {
    private static final boolean ATIVO = Boolean.getBoolean("tradutor.teste");
    private static boolean criou;
    private static int t;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (!ATIVO || e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof net.minecraft.client.gui.screens.ConfirmScreen c) {
            for (var ch : c.children())
                if (ch instanceof net.minecraft.client.gui.components.Button b
                        && (b.getMessage().getString().equals("Proceed") || b.getMessage().getString().equals("Continuar"))) { b.onPress(); return; }
        }
        if (!criou && mc.level == null && mc.getOverlay() == null && mc.screen instanceof net.minecraft.client.gui.screens.TitleScreen) {
            criou = true;
            var s = new net.minecraft.world.level.LevelSettings("teste" + System.currentTimeMillis() % 100000, net.minecraft.world.level.GameType.CREATIVE, false,
                    net.minecraft.world.Difficulty.PEACEFUL, true, new net.minecraft.world.level.GameRules(), net.minecraft.world.level.WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel(s.levelName(), s, new net.minecraft.world.level.levelgen.WorldOptions(1L, false, false),
                    reg -> reg.registryOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET)
                            .getHolderOrThrow(net.minecraft.world.level.levelgen.presets.WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        if (mc.player == null || mc.level == null) return;
        t++;
        if (t == 40) {
            new Thread(() -> {
                long t0 = System.currentTimeMillis();
                boolean ok = Whisper.abrir();
                TradutorMod.LOGGER.info("TESTE whisper ok={} erro={} ({} ms)", ok, Whisper.erro, System.currentTimeMillis() - t0);
                float[] a = new float[16000 * 3];
                java.util.Random r = new java.util.Random(1);
                for (int k = 0; k < a.length; k++) a[k] = (float) (r.nextGaussian() * 0.02);
                for (String i : new String[]{"pt", "en"}) {
                    long t1 = System.currentTimeMillis();
                    String txt = Whisper.ouvir(a, i);
                    TradutorMod.LOGGER.info("TESTE whisper {} 3s de chiado -> '{}' em {} ms", i, txt, System.currentTimeMillis() - t1);
                }
            }).start();
            mc.player.connection.sendCommand("time set noon");
            mc.player.connection.sendCommand("summon villager ~3 ~ ~4 {NoAI:1b,Rotation:[200f,0f]}");
            mc.player.connection.sendCommand("tp @s ~ ~ ~ 20 10");
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }
        if (t == 80) {
            Baloes.receber(new Rede.Balao(mc.player.getId(), "Vem cá! A gente precisa recarregar o anel na bateria antes de ir para Oa.", 0x2BFF4A, "pt", false));
            for (Entity en : mc.level.entitiesForRendering())
                if (en.getType() == net.minecraft.world.entity.EntityType.VILLAGER)
                    Baloes.receber(new Rede.Balao(en.getId(), "I need help, the yellow ring is too strong!", 0xFF8A1A, "en", false));
        }
        if (t == 84) Baloes.receber(new Rede.Balao(mc.player.getId(), "Segunda fala, logo depois da primeira.", 0x2BFF4A, "pt", false));
        if (t == 88) Baloes.receber(new Rede.Balao(mc.player.getId(), "E a terceira, que é a mais nova e fica embaixo.", 0x2BFF4A, "pt", false));
        if (t == 90) Rede.CANAL.sendToServer(new Rede.Fala("vem cá a gente precisa recarregar o anel", "pt"));
        if (t == 120) Screenshot.grab(mc.gameDirectory, "tradutor_baloes.png", mc.getMainRenderTarget(), m -> {});
        if (t == 125) {
            for (String c : new String[]{"pt_br", "es_mx", "ja_jp", "nb_no", "fil_ph", "hi_in", "en_pt", "zh_tw", "pt"})
                TradutorMod.LOGGER.info("TESTE idioma {} -> norm={} whisper={} deeplAlvo={} traduz={}", c, com.lanterna.tradutor.Idiomas.normalizar(c),
                        com.lanterna.tradutor.Idiomas.whisper(c), com.lanterna.tradutor.Idiomas.deeplAlvo(c), com.lanterna.tradutor.Idiomas.temTraducao(c));
            TradutorMod.LOGGER.info("TESTE mesmo pt_br/pt_pt={} es_es/es_mx={} zh_cn/zh_tw={} pt_br/en_us={}",
                    com.lanterna.tradutor.Idiomas.mesmo("pt_br", "pt_pt"), com.lanterna.tradutor.Idiomas.mesmo("es_es", "es_mx"),
                    com.lanterna.tradutor.Idiomas.mesmo("zh_cn", "zh_tw"), com.lanterna.tradutor.Idiomas.mesmo("pt_br", "en_us"));
            mc.setScreen(new com.lanterna.tradutor.client.TelaTradutor());
        }
        if (t == 135) Screenshot.grab(mc.gameDirectory, "tradutor_tela_fala.png", mc.getMainRenderTarget(), m -> {});
        if (t == 140 && mc.screen != null) {
            for (var ch : mc.screen.children())
                if (ch instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().contains("Afrikaans")) { b.onPress(); break; }
        }
        if (t == 145 && mc.screen != null) {
            for (var ch : mc.screen.children())
                if (ch instanceof net.minecraft.client.gui.components.Button b && (b.getMessage().getString().startsWith("I read") || b.getMessage().getString().startsWith("Eu leio"))) { b.onPress(); break; }
            TradutorMod.LOGGER.info("TESTE fala agora={} anterior={}", com.lanterna.tradutor.Config.IDIOMA_FALA.get(), com.lanterna.tradutor.Config.IDIOMA_FALA_ANTERIOR.get());
        }
        if (t == 150 && mc.screen != null) mc.screen.mouseScrolled(100, 100, -3);
        if (t == 158) Screenshot.grab(mc.gameDirectory, "tradutor_tela_leitura.png", mc.getMainRenderTarget(), m -> {});
        if (t == 200) mc.stop();
    }

    private TesteTradutor() {}
}
