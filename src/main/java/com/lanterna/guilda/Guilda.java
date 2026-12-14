package com.lanterna.guilda;

import java.util.HashMap;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Uma guilda: nome, dono, membros, cor da Tropa, símbolo 16x16 e as tropas de ataque guardadas. */
public final class Guilda {
    /** 16 cores do editor de símbolo (0 = transparente). */
    public static final int[] PALETA = {
            0x00000000, 0xFFFFFFFF, 0xFFA8A8A8, 0xFF5A5A5A, 0xFF141414, 0xFFE53935, 0xFFFF9800, 0xFFFFEB3B,
            0xFF8BC34A, 0xFF2E9E3E, 0xFF26C6DA, 0xFF64B5F6, 0xFF1E3FD8, 0xFF8E44D0, 0xFFE056C8, 0xFF7A4E2A};

    public final UUID id;
    public String nome;
    public UUID dono;
    /** Membros (com o dono) e o nome de cada um. */
    public final Map<UUID, String> membros = new LinkedHashMap<>();
    /** Tropa (path do id: "green", "yellow"...): a cor do escudo e das tropas. */
    public String tropa;
    public byte[] simbolo = new byte[256];
    /** Tropas de ataque prontas (treinadas por qualquer general da guilda). */
    public int ataque;
    public long criada;
    /** Guilda de mentira que representa uma Tropa NPC (dona dos planetas das Tropas). */
    public boolean npc;
    /** 2.10.0: a última vez que cada membro esteve online (ms). */
    public final Map<UUID, Long> visto = new HashMap<>();
    /** 2.10.0: o baú compartilhado da guilda (6 fileiras). */
    public final net.minecraft.world.SimpleContainer bau = new net.minecraft.world.SimpleContainer(54);

    public Guilda(UUID id, String nome, UUID dono, String donoNome, String tropa) {
        this.id = id;
        this.nome = nome;
        this.dono = dono;
        this.tropa = tropa;
        membros.put(dono, donoNome);
        simboloPadrao();
    }

    /**
     * Nome da guilda para mostrar: as guildas das Tropas (criadas pelo mod, com nome em português salvo no mundo) e o
     * dono delas, "Conselho da Tropa", aparecem traduzidos; o nome que um jogador deu à guilda aparece como ele escreveu.
     */
    public static net.minecraft.network.chat.Component exibir(String nome) {
        if (nome == null) return net.minecraft.network.chat.Component.literal("?");
        if (nome.equals("Conselho da Tropa")) return net.minecraft.network.chat.Component.translatable("guilda.lanterna.conselho");
        String chave = TropasNpc.chaveDoNome(nome);
        return chave != null ? net.minecraft.network.chat.Component.translatable(chave) : net.minecraft.network.chat.Component.literal(nome);
    }

    public String donoNome() {
        return membros.getOrDefault(dono, "?");
    }

    public int cor() {
        for (var c : com.lanterna.corps.BuiltinCorps.values()) if (c.id().getPath().equals(tropa)) return c.color();
        return 0x46E66E;
    }

    /** Começa com um losango simples (o dono desenha o dele depois). */
    private void simboloPadrao() {
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            int d = Math.abs(x - 7) + Math.abs(y - 7);
            simbolo[y * 16 + x] = (byte) (d <= 6 && d >= 4 ? 1 : d < 2 ? 1 : 0);
        }
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putUUID("id", id);
        t.putString("nome", nome);
        t.putUUID("dono", dono);
        t.putString("tropa", tropa);
        t.putByteArray("simbolo", simbolo);
        t.putInt("ataque", ataque);
        t.putLong("criada", criada);
        t.putBoolean("npc", npc);
        ListTag l = new ListTag();
        for (var e : membros.entrySet()) {
            CompoundTag m = new CompoundTag();
            m.putUUID("u", e.getKey());
            m.putString("n", e.getValue());
            l.add(m);
        }
        t.put("membros", l);
        CompoundTag v = new CompoundTag();
        for (var e : visto.entrySet()) v.putLong(e.getKey().toString(), e.getValue());
        t.put("visto", v);
        ListTag b = new ListTag();
        for (int i = 0; i < bau.getContainerSize(); i++) {
            var st = bau.getItem(i);
            if (st.isEmpty()) continue;
            CompoundTag it = st.save(new CompoundTag());
            it.putByte("S", (byte) i);
            b.add(it);
        }
        t.put("bau", b);
        return t;
    }

    public static Guilda load(CompoundTag t) {
        Guilda g = new Guilda(t.getUUID("id"), t.getString("nome"), t.getUUID("dono"), "", t.getString("tropa"));
        g.membros.clear();
        for (Tag x : t.getList("membros", Tag.TAG_COMPOUND)) {
            CompoundTag m = (CompoundTag) x;
            g.membros.put(m.getUUID("u"), m.getString("n"));
        }
        byte[] s = t.getByteArray("simbolo");
        if (s.length == 256) g.simbolo = s;
        g.ataque = t.getInt("ataque");
        g.criada = t.getLong("criada");
        g.npc = t.getBoolean("npc");
        CompoundTag v = t.getCompound("visto");
        for (String k : v.getAllKeys()) { try { g.visto.put(UUID.fromString(k), v.getLong(k)); } catch (IllegalArgumentException ignored) {} }
        for (Tag x : t.getList("bau", Tag.TAG_COMPOUND)) {
            CompoundTag it = (CompoundTag) x;
            int s0 = it.getByte("S") & 255;
            if (s0 < g.bau.getContainerSize()) g.bau.setItem(s0, net.minecraft.world.item.ItemStack.of(it));
        }
        return g;
    }
}
