package com.lanterna.rede;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/**
 * 2.13.0: as redes criadas pelo menu (Roteador, Receptor e Baú Interligado). Cada uma tem nome, dono e, se quiser, senha.
 * Para ligar um bloco a uma rede com senha é preciso digitá-la (o dono da rede não precisa). A senha é guardada só como
 * resumo (SHA-256), nunca o texto.
 */
public final class Redes extends SavedData {
    public static final int TIPO_ENERGIA = 0, TIPO_ITENS = 1;

    public record Rede(String nome, UUID dono, String donoNome, String senha, int tipo) {
        public boolean temSenha() { return !senha.isEmpty(); }
    }

    final Map<String, Rede> redes = new LinkedHashMap<>();

    public Map<String, Rede> redes() { return redes; }

    public static Redes get(MinecraftServer s) {
        return s.overworld().getDataStorage().computeIfAbsent(Redes::load, Redes::new, "lanterna_redes");
    }

    public static String id(String nome) { return nome.trim().toLowerCase(Locale.ROOT); }

    static String resumo(String nome, String senha) {
        if (senha == null || senha.isEmpty()) return "";
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest((id(nome) + "\u0000" + senha).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(h);
        } catch (Exception e) {
            return Integer.toHexString((id(nome) + senha).hashCode());
        }
    }

    @Nullable
    public Rede rede(String nome) { return redes.get(id(nome)); }

    /** Redes do tipo (energia ou itens), em ordem de nome. */
    public List<Rede> lista(int tipo) {
        List<Rede> l = new ArrayList<>();
        for (Rede r : redes.values()) if (r.tipo == tipo) l.add(r);
        l.sort(Comparator.comparing(r -> r.nome.toLowerCase(Locale.ROOT)));
        return l;
    }

    /** Cria; devolve o erro, ou null se deu certo. */
    @Nullable
    public Component criar(ServerPlayer p, String nome, String senha, int tipo) {
        nome = nome.trim();
        if (nome.isEmpty()) return Component.translatable("rede.lanterna.erro.sem_nome");
        if (redes.containsKey(id(nome))) return Component.translatable("rede.lanterna.erro.existe", nome);
        long minhas = redes.values().stream().filter(r -> r.dono.equals(p.getUUID())).count();
        if (minhas >= 40) return Component.translatable("rede.lanterna.erro.muitas");
        redes.put(id(nome), new Rede(nome, p.getUUID(), p.getGameProfile().getName(), resumo(nome, senha), tipo));
        setDirty();
        return null;
    }

    /** Pode ligar um bloco nesta rede? (dono sempre; os outros com a senha certa, se houver) */
    public boolean entra(ServerPlayer p, Rede r, String senha) {
        if (r.dono.equals(p.getUUID()) || !r.temSenha()) return true;
        return r.senha.equals(resumo(r.nome, senha));
    }

    public boolean apagar(ServerPlayer p, String nome) {
        Rede r = rede(nome);
        if (r == null || !(r.dono.equals(p.getUUID()) || p.hasPermissions(2))) return false;
        redes.remove(id(nome));
        setDirty();
        return true;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        ListTag l = new ListTag();
        for (Rede r : redes.values()) {
            CompoundTag c = new CompoundTag();
            c.putString("nome", r.nome);
            c.putUUID("dono", r.dono);
            c.putString("donoNome", r.donoNome);
            c.putString("senha", r.senha);
            c.putInt("tipo", r.tipo);
            l.add(c);
        }
        t.put("redes", l);
        return t;
    }

    static Redes load(CompoundTag t) {
        Redes rs = new Redes();
        ListTag l = t.getList("redes", Tag.TAG_COMPOUND);
        for (int i = 0; i < l.size(); i++) {
            CompoundTag c = l.getCompound(i);
            Rede r = new Rede(c.getString("nome"), c.getUUID("dono"), c.getString("donoNome"), c.getString("senha"), c.getInt("tipo"));
            rs.redes.put(id(r.nome), r);
        }
        return rs;
    }
}
