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
    public static final String CONFIANCA = "confianca", FORCA = "forca", LIBERTA = "liberta";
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

    /** 1.8.5: quanto do poder da entidade o Arauto consegue tirar: pela confiança até 75%, à força até 45%; 100% só
     *  depois das provas na Dimensão das Entidades (pleno). */
    public static final float TETO_CONFIANCA = 75, TETO_FORCA = 45;

    /** 1.9.0: marcas do mundo (ex.: os lugares das provas já construídos). */
    public boolean marca(String k) { return t.getCompound("_marcas").getBoolean(k); }

    public int numero(String k) { return t.getCompound("_marcas").getInt(k + "#n"); }

    public void numerar(String k, int v) {
        CompoundTag m = t.getCompound("_marcas");
        m.putInt(k + "#n", v);
        t.put("_marcas", m);
        setDirty();
    }

    public void marcar(String k) {
        CompoundTag m = t.getCompound("_marcas");
        m.putBoolean(k, true);
        t.put("_marcas", m);
        setDirty();
    }

    /** Passou pelas provas na Dimensão: o poder vai a 100% (e abre a Forma Verdadeira). */
    public boolean pleno(String tropa) { return de(tropa).getBoolean("pleno"); }

    public void plenar(String tropa) {
        CompoundTag c = de(tropa);
        c.putBoolean("pleno", true); c.putFloat("pct", 100); c.putFloat("teto", 100);
        setDirty();
    }

    /** 1.8.5: os Arautos de antes (teto 100 ou 50) passam aos tetos novos, a não ser que já sejam plenos. */
    public void ajustar(String tropa) {
        if (!livre(tropa) || pleno(tropa)) return;
        float max = FORCA.equals(modo(tropa)) ? TETO_FORCA : TETO_CONFIANCA;
        if (teto(tropa) > max || forca(tropa) > max) {
            de(tropa).putFloat("teto", max);
            de(tropa).putFloat("pct", Math.min(forca(tropa), max));
            setDirty();
        }
    }

    public void libertar(String tropa, UUID quem, String nome, String modo, float pct, float teto, long quando) {
        CompoundTag c = de(tropa);
        c.remove("pleno");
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

    /**
     * 1.6.1: a entidade sem Arauto, vagando pelo espaço (libertada sem vínculo, ou que abandonou o Arauto que a forçou
     * a se transformar). Ela aparece no espaço a partir de "volta" (tempo do jogo).
     */
    public boolean errante(String tropa) { return livre(tropa) && de(tropa).getBoolean("errante"); }

    public long volta(String tropa) { return de(tropa).getLong("volta"); }

    public boolean anunciada(String tropa) { return de(tropa).getBoolean("anunciada"); }

    public void anunciar(String tropa) { de(tropa).putBoolean("anunciada", true); setDirty(); }

    /** Libertada sem Arauto ("só libertar"): vai embora já. */
    public void soltar(String tropa, String nome, long quando) {
        CompoundTag c = de(tropa);
        c.putBoolean("livre", true);
        c.remove("arauto");
        c.putString("nome", nome);
        c.putString("modo", LIBERTA);
        c.putFloat("pct", 0);
        c.putLong("quando", quando);
        c.putBoolean("errante", true);
        c.putLong("volta", quando);
        c.remove("anunciada");
        setDirty();
    }

    /** O Arauto à força a obrigou a se transformar: ela o deixa e volta ao espaço em "volta". */
    public void abandonar(String tropa, long volta) {
        CompoundTag c = de(tropa);
        c.remove("arauto");
        c.putBoolean("errante", true);
        c.putLong("volta", volta);
        c.remove("anunciada");
        setDirty();
    }

    // ===================== 2.1.0: a fusão secreta e a entidade bebê =====================

    /** O Arauto e a entidade se tornaram um só. */
    public boolean fundido(String tropa) { return livre(tropa) && de(tropa).getBoolean("fundido"); }

    public void fundir(String tropa) { de(tropa).putBoolean("fundido", true); setDirty(); }
    public void desfundir(String tropa) { de(tropa).remove("fundido"); setDirty(); }

    /** A entidade virou um bebê vagando no espaço (o fundido foi morto por outro jogador). */
    public boolean bebe(String tropa) { return errante(tropa) && de(tropa).getBoolean("bebe"); }

    public void virarBebe(String tropa, long quando) {
        CompoundTag c = de(tropa);
        c.remove("arauto");
        c.remove("fundido");
        c.remove("pleno");
        c.putBoolean("errante", true);
        c.putBoolean("bebe", true);
        c.putLong("volta", quando);
        c.remove("anunciada");
        c.putFloat("pct", 5);
        setDirty();
    }

    /** Alguém pegou o bebê: vira Arauto dele, mas a entidade está quase sem energia (5%) e precisa recarregar. */
    public void adotar(String tropa, UUID quem, String nome, long quando) {
        libertar(tropa, quem, nome, CONFIANCA, 5, TETO_CONFIANCA, quando);
        CompoundTag c = de(tropa);
        c.remove("errante"); c.remove("bebe"); c.remove("volta"); c.remove("anunciada"); c.remove("fundido");
        c.putBoolean("recarga", true);
        setDirty();
    }

    public boolean recarga(String tropa) { return livre(tropa) && de(tropa).getBoolean("recarga"); }

    public void recarregada(String tropa) { de(tropa).remove("recarga"); setDirty(); }

    /** Teste/administração: a entidade volta para a prisão (e o selo, cheio). */
    public void prender(String tropa) { t.remove(tropa); setDirty(); }
}
