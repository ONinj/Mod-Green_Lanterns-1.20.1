package com.lanterna.guilda;

import com.lanterna.energia.ConversorBE;
import com.lanterna.energia.GeradorEmocionalBE;
import com.lanterna.energia.MaquinaBE;
import com.lanterna.energia.MineradoraBE;
import com.lanterna.space.SpaceBodies;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

/**
 * 2.10.0: onde estão as máquinas que contam para o poder das guildas (Conversores de Luz, Geradores Emocionais e
 * Mineradoras). Fica salvo no mundo, então o ranking conta as máquinas de planetas que ninguém está visitando.
 */
public final class Maquinas extends SavedData {
    public static final String CONVERSOR = "c", GERADOR = "g", MINERADORA = "m";
    /** "dimensão|x|y|z" -> tipo */
    final Map<String, String> todas = new HashMap<>();
    final Map<String, String> planeta = new HashMap<>();

    static Maquinas get(MinecraftServer s) {
        return s.overworld().getDataStorage().computeIfAbsent(Maquinas::load, Maquinas::new, "lanterna_maquinas");
    }

    private static String chave(ServerLevel l, BlockPos p) {
        return l.dimension().location() + "|" + p.getX() + "|" + p.getY() + "|" + p.getZ();
    }

    private static String tipo(MaquinaBE be) {
        if (be instanceof ConversorBE) return CONVERSOR;
        if (be instanceof GeradorEmocionalBE) return GERADOR;
        if (be instanceof MineradoraBE) return MINERADORA;
        return null;
    }

    public static void registrar(ServerLevel l, BlockPos p, MaquinaBE be) {
        String t = tipo(be);
        if (t == null) return;
        Maquinas m = get(l.getServer());
        String k = chave(l, p);
        if (t.equals(m.todas.get(k))) return;
        SpaceBodies.Body b = SpaceBodies.bodyAt(l.dimension(), p.getX(), p.getZ());
        m.todas.put(k, t);
        m.planeta.put(k, b == null ? "" : b.id());
        m.setDirty();
    }

    public static void remover(ServerLevel l, BlockPos p) {
        Maquinas m = get(l.getServer());
        String k = chave(l, p);
        if (m.todas.remove(k) != null) { m.planeta.remove(k); m.setDirty(); }
    }

    /** Quantas máquinas de cada tipo há num planeta: [conversores, geradores, mineradoras]. */
    public static int[] doPlaneta(MinecraftServer s, String id) {
        Maquinas m = get(s);
        int[] n = new int[3];
        for (var e : m.planeta.entrySet()) {
            if (!e.getValue().equals(id)) continue;
            switch (m.todas.getOrDefault(e.getKey(), "")) {
                case CONVERSOR -> n[0]++;
                case GERADOR -> n[1]++;
                case MINERADORA -> n[2]++;
                default -> {}
            }
        }
        return n;
    }

    static Maquinas load(CompoundTag t) {
        Maquinas m = new Maquinas();
        for (Tag x : t.getList("l", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            m.todas.put(c.getString("k"), c.getString("t"));
            m.planeta.put(c.getString("k"), c.getString("p"));
        }
        return m;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        ListTag l = new ListTag();
        for (var e : todas.entrySet()) {
            CompoundTag c = new CompoundTag();
            c.putString("k", e.getKey());
            c.putString("t", e.getValue());
            c.putString("p", planeta.getOrDefault(e.getKey(), ""));
            l.add(c);
        }
        t.put("l", l);
        return t;
    }
}
