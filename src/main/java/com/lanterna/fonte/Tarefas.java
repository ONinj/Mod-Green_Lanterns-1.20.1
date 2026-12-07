package com.lanterna.fonte;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * 0.61.0: as tarefas do dia da Fonte. Cada portador recebe 3 por dia (sorteadas pelo dia e pelo nome dele); cada uma
 * cumprida dá 6 de Essência, e as três juntas dão mais 10. Contam: fragmentos, corridas, Ecos vencidos, reforço do
 * selo e (quando houver) as atividades das Tropas.
 */
public final class Tarefas {
    /** tipo, quantas, chave do texto. */
    record Tarefa(String tipo, int meta) {}

    static final Tarefa[] TODAS = {
            new Tarefa("fragmento", 3), new Tarefa("fragmento", 5), new Tarefa("corrida", 1), new Tarefa("corrida_prata", 1),
            new Tarefa("eco", 1), new Tarefa("eco", 2), new Tarefa("selo", 10), new Tarefa("selo", 20), new Tarefa("atividade", 1)};

    static long dia() { return System.currentTimeMillis() / 86_400_000L; }

    static CompoundTag dados(ServerPlayer p) {
        CompoundTag t = p.getPersistentData();
        if (!t.contains("lanterna_tarefas")) t.put("lanterna_tarefas", new CompoundTag());
        CompoundTag d = t.getCompound("lanterna_tarefas");
        if (d.getLong("dia") != dia()) {
            // um dia novo: sorteia três diferentes
            d = new CompoundTag();
            d.putLong("dia", dia());
            var r = new java.util.Random(dia() * 31 + p.getUUID().getLeastSignificantBits());
            java.util.List<Integer> idx = new java.util.ArrayList<>();
            while (idx.size() < 3) {
                int i = r.nextInt(TODAS.length);
                boolean repetido = TODAS[i].tipo.equals("atividade") && !AtividadeTropa.ligada();
                for (int j : idx) if (TODAS[j].tipo.equals(TODAS[i].tipo)) repetido = true;
                if (!repetido) idx.add(i);
            }
            for (int k = 0; k < 3; k++) d.putInt("t" + k, idx.get(k));
            t.put("lanterna_tarefas", d);
        }
        return d;
    }

    /** As tarefas de hoje: {índice em TODAS, feito até agora, meta} x 3. */
    public static int[][] hoje(ServerPlayer p) {
        CompoundTag d = dados(p);
        int[][] r = new int[3][3];
        for (int k = 0; k < 3; k++) {
            Tarefa t = TODAS[d.getInt("t" + k)];
            r[k] = new int[]{d.getInt("t" + k), Math.min(t.meta, d.getInt("c" + k)), t.meta};
        }
        return r;
    }

    public static String tipo(int i) { return TODAS[i].tipo; }

    public static void contar(ServerPlayer p, String tipo, int n) {
        CompoundTag d = dados(p);
        int feitas = 0;
        for (int k = 0; k < 3; k++) {
            Tarefa t = TODAS[d.getInt("t" + k)];
            int c = d.getInt("c" + k);
            if (t.tipo.equals(tipo) && c < t.meta) {
                c = Math.min(t.meta, c + n);
                d.putInt("c" + k, c);
                if (c >= t.meta) {
                    FonteDados.essencia(p, FonteDados.essencia(p) + 6);
                    com.lanterna.arauto.Arautos.tarefaFeita(p);
                    p.sendSystemMessage(Component.translatable("tarefa.lanterna.feita", Component.translatable("tarefa.lanterna." + t.tipo, t.meta), 6).withStyle(ChatFormatting.GREEN));
                    p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7f, 1.3f);
                }
            }
            if (d.getInt("c" + k) >= t.meta) feitas++;
        }
        if (feitas == 3 && !d.getBoolean("bonus")) {
            d.putBoolean("bonus", true);
            FonteDados.essencia(p, FonteDados.essencia(p) + 10);
            p.sendSystemMessage(Component.translatable("tarefa.lanterna.todas", 10).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        }
    }

    private Tarefas() {}
}
