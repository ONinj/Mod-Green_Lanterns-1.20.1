package com.lanterna.tradutor.client;

import com.lanterna.tradutor.TradutorMod;
import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.ClientSoundEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;

/**
 * Ligação com o Simple Voice Chat (ele acha esta classe sozinho pela anotação). Só usamos o áudio do SEU
 * microfone, no seu PC, enquanto o Voice Chat está transmitindo (você está falando ou segurando a tecla).
 */
@ForgeVoicechatPlugin
public class TradutorPlugin implements VoicechatPlugin {

    @Override
    public String getPluginId() { return TradutorMod.MODID; }

    @Override
    public void initialize(VoicechatApi api) {
        Ouvido.vozAchada = true;
        TradutorMod.LOGGER.info("Tradutor do Anel: Simple Voice Chat encontrado");
    }

    @Override
    public void registerEvents(EventRegistration r) {
        r.registerEvent(ClientSoundEvent.class, e -> Ouvido.audio(e.getRawAudio()));
    }
}
