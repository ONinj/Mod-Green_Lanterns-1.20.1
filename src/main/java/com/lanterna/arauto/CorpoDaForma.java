package com.lanterna.arauto;

import com.lanterna.LanternaMod;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 1.9.8: o corpo de quem está transformado (forma de energia, forma verdadeira e qualquer forma de criatura que vier
 * depois) é o corpo da criatura, e não o do jogador escondido dentro dela:
 *  - a caixa de colisão e de acerto (hitbox) tem o tamanho do modelo, centrada nele (do chão até o alto, com o peito no
 *    meio), então quem atira mira na criatura, e ela bate nas paredes e no chão como um corpo de verdade;
 *  - os olhos ficam na cabeça da criatura (a primeira pessoa vê de lá);
 *  - o alcance dos braços cresce com o tamanho (senão uma criatura gigante não alcançaria nada lá embaixo).
 * Vale nos dois lados: no servidor (projéteis, colisão) e no cliente (a mira de quem ataca, o movimento de quem anda).
 * Quem está possuindo alguém (corpo escondido) volta ao tamanho normal.
 */
@Mod.EventBusSubscriber(modid = LanternaMod.MODID)
public final class CorpoDaForma {
    /** O modelo das criaturas: mais ou menos 2,8 de altura e 2 de largura por unidade de tamanho (centro a 1,4). */
    public static final float ALTURA = 2.8f, LARGURA = 2.0f, OLHOS = 2.0f;
    /**
     * 1.9.9: o maior corpo físico. Acima disso (a Forma Cósmica, do tamanho de planetas) a caixa para de crescer: uma
     * caixa de mil blocos faria o servidor conferir bilhões de blocos a cada passo. A criatura gigante fica com o peito
     * no meio desta caixa.
     */
    public static final float ALTURA_MAX = 64f, LARGURA_MAX = 48f;

    /** A altura do peito (o meio do corpo) acima dos pés, para o tamanho dado. */
    public static double centro(float tam) { return ALTURA * tam > ALTURA_MAX ? ALTURA_MAX / 2 : 1.4 * tam; }
    /** Cliente: o tamanho da forma de cada jogador (id da entidade), e quem está com o corpo escondido (possuindo). */
    public static final Map<Integer, Float> CLIENTE = new ConcurrentHashMap<>();
    public static final Set<Integer> ESCONDIDO_CLIENTE = ConcurrentHashMap.newKeySet();
    private static final UUID ALCANCE = UUID.fromString("5b0c2f3e-8a1d-4f6b-9c7e-1d2a3b4c5d6e");
    private static final UUID ALCANCE_BLOCO = UUID.fromString("6c1d3a4f-9b2e-4a7c-8d8f-2e3b4c5d6e7f");

    /** O tamanho da forma (0 = corpo normal). */
    public static float tamanho(Player p) {
        if (p.level().isClientSide) return ESCONDIDO_CLIENTE.contains(p.getId()) ? 0 : CLIENTE.getOrDefault(p.getId(), 0f);
        if (!(p instanceof ServerPlayer sp)) return 0;
        CompoundTag t = Arautos.tag(sp);
        if (t.getBoolean("possuindo")) return 0;
        if (!t.getString("verdadeira").isEmpty()) return EscolhaArauto.tamanhoForma(sp, t.getString("verdadeira"), true);
        if (!t.getString("forma").isEmpty()) return EscolhaArauto.tamanhoForma(sp, t.getString("forma"), false);
        return 0;
    }

    /**
     * 2.1.0: transformado, o corpo grande da criatura encosta em blocos e o jogo achava que o jogador estava
     * "sufocando numa parede" (e dando dano do nada). A criatura não sufoca nem é esmagada pelo aperto.
     */
    @SubscribeEvent
    public static void semSufocar(net.minecraftforge.event.entity.living.LivingAttackEvent e) {
        if (!(e.getEntity() instanceof Player p) || tamanho(p) <= 0) return;
        var s = e.getSource();
        if (s.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL) || s.is(net.minecraft.world.damagesource.DamageTypes.CRAMMING)
                || s.is(net.minecraft.world.damagesource.DamageTypes.FLY_INTO_WALL)) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void tamanho(EntityEvent.Size e) {
        if (!(e.getEntity() instanceof Player p)) return;
        float tam;
        try { tam = tamanho(p); } catch (Exception ex) { return; }
        if (tam <= 0) return;
        float h = Math.min(ALTURA_MAX, Math.max(0.7f, ALTURA * tam)), w = Math.min(LARGURA_MAX, Math.max(0.5f, LARGURA * tam));
        e.setNewSize(EntityDimensions.scalable(w, h));
        e.setNewEyeHeight(Math.min(h * 0.92f, Math.max(0.55f, OLHOS * tam)));
    }

    /** Recalcula o corpo (e o alcance) depois que a forma ou o tamanho mudou. */
    public static void atualizar(Player p) {
        p.refreshDimensions();
        float tam = tamanho(p);
        double mais = tam > 1 ? Math.min(ALTURA_MAX, OLHOS * tam) - 1.62 + Math.min(LARGURA_MAX, LARGURA * tam) * 0.5 : 0;
        alcance(p.getAttribute(ForgeMod.ENTITY_REACH.get()), ALCANCE, mais);
        alcance(p.getAttribute(ForgeMod.BLOCK_REACH.get()), ALCANCE_BLOCO, mais);
    }

    private static void alcance(AttributeInstance a, UUID id, double mais) {
        if (a == null) return;
        a.removeModifier(id);
        if (mais > 0.05) a.addTransientModifier(new AttributeModifier(id, "lanterna_forma", mais, AttributeModifier.Operation.ADDITION));
    }

    /** Quem acabou de entrar no mundo (ou trocou de mundo) já transformado ganha o corpo da forma. */
    @SubscribeEvent
    public static void entrou(net.minecraftforge.event.entity.EntityJoinLevelEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        try { if (tamanho(p) > 0) atualizar(p); } catch (Exception ignored) {}
    }

    /** Cliente: chegou a forma de um jogador (tam 0 = voltou ao normal). */
    public static void forma(net.minecraft.world.level.Level l, int id, float tam) {
        if (tam > 0) CLIENTE.put(id, tam); else CLIENTE.remove(id);
        if (l != null && l.getEntity(id) instanceof Player p) atualizar(p);
    }

    /** Cliente: o corpo do jogador sumiu (possuindo alguém) ou voltou. */
    public static void escondido(net.minecraft.world.level.Level l, int id, boolean sim) {
        if (sim) ESCONDIDO_CLIENTE.add(id); else ESCONDIDO_CLIENTE.remove(id);
        if (l != null && l.getEntity(id) instanceof Player p) atualizar(p);
    }

    private CorpoDaForma() {}
}
