package com.lanterna.tradutor.server;

import com.lanterna.tradutor.Config;
import com.lanterna.tradutor.Idiomas;
import com.lanterna.tradutor.Rede;
import com.lanterna.tradutor.TradutorMod;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * No servidor: recebe o que cada jogador falou, traduz pelo DeepL para o idioma de quem está perto e manda os
 * balões. Se o DeepL não estiver configurado (ou falhar), o balão mostra o texto original.
 */
@Mod.EventBusSubscriber(modid = TradutorMod.MODID)
public final class Traducao {
    private static final Map<UUID, String> LEITURA = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> ULTIMA = new HashMap<>();
    private static final long INTERVALO_MS = 700;   // no máximo uma fala a cada 0,7 s por jogador

    public static void leitura(ServerPlayer p, String idioma) {
        LEITURA.put(p.getUUID(), idioma);
    }

    public static void falou(ServerPlayer quem, String texto, String idioma) {
        texto = limpar(texto);
        if (texto.isEmpty()) return;
        long agora = System.currentTimeMillis();
        Long antes = ULTIMA.get(quem.getUUID());
        if (antes != null && agora - antes < INTERVALO_MS) return;
        ULTIMA.put(quem.getUUID(), agora);

        int cor = CorDaTropa.de(quem);
        double alcance = Config.ALCANCE.get();
        Map<String, List<ServerPlayer>> porIdioma = new HashMap<>();
        for (ServerPlayer p : quem.serverLevel().players()) {
            if (p.distanceToSqr(quem) > alcance * alcance) continue;
            porIdioma.computeIfAbsent(LEITURA.getOrDefault(p.getUUID(), Idiomas.EN), k -> new ArrayList<>()).add(p);
        }
        // 2.0 (com o New Lanterns): quem está na mesma ligação do comunicador (F4) recebe a fala no holograma, de qualquer distância
        Map<String, List<ServerPlayer>> naLigacao = new HashMap<>();
        for (UUID u : Ligacao.parceiros(quem)) {
            ServerPlayer p = quem.server.getPlayerList().getPlayer(u);
            if (p != null) naLigacao.computeIfAbsent(LEITURA.getOrDefault(u, Idiomas.EN), k -> new ArrayList<>()).add(p);
        }
        for (String k : naLigacao.keySet()) porIdioma.computeIfAbsent(k, x -> new ArrayList<>());
        MinecraftServer server = quem.server;
        UUID uuid = quem.getUUID();
        int id = quem.getId();
        final String original = texto;
        // o retorno de quem falou: a tradução para o idioma em que ele lê (se for outro), senão inglês/português
        String leQuem = LEITURA.getOrDefault(uuid, Idiomas.EN);
        String outro = !Idiomas.mesmo(idioma, leQuem) ? leQuem : (Idiomas.mesmo(idioma, Idiomas.EN) ? Idiomas.PT : Idiomas.EN);
        porIdioma.computeIfAbsent(outro, k -> new ArrayList<>());     // o retorno de quem falou usa essa tradução
        for (Map.Entry<String, List<ServerPlayer>> e : porIdioma.entrySet()) {
            String alvo = e.getKey();
            List<ServerPlayer> leitores = e.getValue();
            List<ServerPlayer> ouvintes = naLigacao.getOrDefault(alvo, List.of());
            if (Idiomas.mesmo(idioma, alvo)) {
                enviar(leitores, new Rede.Balao(id, original, cor, idioma, false));
                enviar(ouvintes, new Rede.Legenda(uuid, original, cor));
                continue;
            }
            DeepL.traduzir(original, idioma, alvo).whenComplete((t, erro) -> server.execute(() -> {
                boolean ok = erro == null && t != null && !t.isBlank();
                enviar(leitores, new Rede.Balao(id, ok ? t : original, cor, idioma, ok));
                enviar(ouvintes, new Rede.Legenda(uuid, ok ? t : original, cor));
                if (alvo.equals(outro) && !quem.hasDisconnected())
                    Rede.paraJogador(quem, new Rede.Retorno(original, idioma, ok ? t : "", ok ? "" : DeepL.motivoFalha()));
            }));
        }
    }

    private static void enviar(List<ServerPlayer> ps, Object b) {
        for (ServerPlayer p : ps) if (!p.hasDisconnected()) Rede.paraJogador(p, b);
    }

    private static String limpar(String s) {
        if (s == null) return "";
        s = s.replaceAll("[\\p{Cntrl}§]", "").trim();
        return s.length() > Rede.Fala.MAX ? s.substring(0, Rede.Fala.MAX) : s;
    }

    @SubscribeEvent
    public static void saiu(PlayerEvent.PlayerLoggedOutEvent e) {
        LEITURA.remove(e.getEntity().getUUID());
        ULTIMA.remove(e.getEntity().getUUID());
    }

    private Traducao() {}
}
