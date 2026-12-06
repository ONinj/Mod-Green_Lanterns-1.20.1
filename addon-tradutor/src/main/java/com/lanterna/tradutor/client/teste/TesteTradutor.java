package com.lanterna.tradutor.client.teste;

import com.lanterna.tradutor.Rede;
import com.lanterna.tradutor.TradutorMod;
import com.lanterna.tradutor.client.Baloes;
import com.lanterna.tradutor.client.Vosk;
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
                var l = Vosk.lib();
                TradutorMod.LOGGER.info("TESTE vosk lib={} erro={}", l != null, Vosk.erro);
                for (String i : new String[]{"pt", "en"}) {
                    var m = Vosk.modelo(i);
                    TradutorMod.LOGGER.info("TESTE modelo {} ok={} erro={} ({} ms)", i, m != null, Vosk.erro, System.currentTimeMillis() - t0);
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
        if (t == 90) Rede.CANAL.sendToServer(new Rede.Fala("vem cá a gente precisa recarregar o anel", "pt"));
        if (t == 120) Screenshot.grab(mc.gameDirectory, "tradutor_baloes.png", mc.getMainRenderTarget(), m -> {});
        if (t == 140) mc.stop();
    }

    private TesteTradutor() {}
}
