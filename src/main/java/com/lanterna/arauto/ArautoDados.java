package com.lanterna.arauto;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * 1.6.0: quem é o Arauto de cada entidade (uma entidade, um Arauto por servidor). Guardado no mundo, por Tropa da
 * Bateria ("verde", "amarelo"...): se a entidade saiu da prisão, quem é o Arauto, como (confiança ou força), a força
 * que ele tem (0..100%) e quando ela foi libertada.
 */
public final class ArautoDados extends SavedData {
    public static final String CONFIANCA = "confianca", FORCA = "forca";
    final CompoundTag t = new CompoundTag();

    public static ArautoDados get(MinecraftServer s) {
        return s.overworld().getDataStorage().computeIfAbsent(n -> { ArautoDados d = new ArautoDados(); d.t.merge(n); return d; }, ArautoDados::new, "lanterna_arautos");
    }

    @Override public CompoundTag save(CompoundTag n) { n.merge(t); return n; }

    private CompoundTag de(String tropa) {
        if (!t.contains(tropa)) t.put(tropa, new CompoundTag());
        return t.getCompound(tropa);
    }

    public boolean livre(String tropa) { return t.contains(tropa) && t.getCompound(tropa).getBoolean("livre"); }

    @Nullable
    public UUID arauto(String tropa) { return livre(tropa) && de(tropa).hasUUID("arauto") ? de(tropa).getUUID("arauto") : null; }

    public String nome(String tropa) { return de(tropa).getString("nome"); }

    public String modo(String tropa) { return de(tropa).getString("modo"); }

    public float forca(String tropa) { return de(tropa).getFloat("pct"); }

    /** Até onde a força pode crescer com a confiança (100 = sem limite; a tomada à força fica nos 50). */
    public float teto(String tropa) { return de(tropa).getFloat("teto"); }

    public void libertar(String tropa, UUID quem, String nome, String modo, float pct, float teto, long quando) {
        CompoundTag c = de(tropa);
        c.putBoolean("livre", true);
        c.putUUID("arauto", quem);
        c.putString("nome", nome);
        c.putString("modo", modo);
        c.putFloat("pct", pct);
        c.putFloat("teto", teto);
        c.putLong("quando", quando);
        setDirty();
    }

    public void forca(String tropa, float pct) { de(tropa).putFloat("pct", pct); setDirty(); }

    public void nome(String tropa, String nome) { de(tropa).putString("nome", nome); setDirty(); }

    /** Teste/administração: a entidade volta para a prisão (e o selo, cheio). */
    public void prender(String tropa) { t.remove(tropa); setDirty(); }
}
