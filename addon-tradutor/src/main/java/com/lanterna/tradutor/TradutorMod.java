package com.lanterna.tradutor;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * Tradutor do Anel (complemento do New Lanterns).
 *
 * Como funciona:
 *  1. o jogador fala no Simple Voice Chat; no PC dele o Whisper transforma a voz em texto (no idioma que ele escolheu
 *     com a tecla Ç);
 *  2. o texto vai para o servidor, que traduz pelo DeepL (a chave fica só no servidor) para o idioma de cada
 *     jogador perto;
 *  3. cada jogador vê um balão em cima da cabeça de quem falou, já no idioma do jogo dele, na cor da Tropa.
 */
@Mod(TradutorMod.MODID)
public class TradutorMod {
    public static final String MODID = "lanterna_tradutor";
    public static final Logger LOGGER = LogUtils.getLogger();

    public TradutorMod() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.COMMON_SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, Config.CLIENT_SPEC);
        FMLJavaModLoadingContext.get().getModEventBus().addListener((FMLCommonSetupEvent e) -> e.enqueueWork(Rede::registrar));
    }
}
