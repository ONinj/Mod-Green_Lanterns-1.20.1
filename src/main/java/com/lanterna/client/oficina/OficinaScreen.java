package com.lanterna.client.oficina;

import com.lanterna.client.mission.ClientLoreData;
import com.lanterna.client.ClientRingData;
import com.lanterna.client.hud.Hud;
import com.lanterna.construct.oficina.Comportamento;
import com.lanterna.construct.oficina.MeusConstrutos;
import com.lanterna.construct.oficina.Modelos;
import com.lanterna.construct.oficina.Projeto;
import com.lanterna.network.ModNetwork;
import com.lanterna.network.lore.ConstructSelectPacket;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.BooleanSupplier;

/**
 * Oficina de Construtos: desenhe o seu construto em 3D, cubinho por cubinho, escolha o que ele faz (arma, escudo,
 * disparo, queda do céu, veículo, estrutura) e guarde num dos 8 espaços; depois ponha num preset (Alt+1..4).
 *
 *   botão esquerdo   usa a ferramenta (arrastar continua pintando)
 *   botão direito    gira a vista (arrastar)        roda do mouse   aproxima / afasta
 *   1-4              tom          M   espelho          PgUp/PgDn  camada do ar
 *   Ctrl+Z / Ctrl+Y  desfazer / refazer               Espaço      testar a animação
 */
public class OficinaScreen extends Screen {
    private enum Ferramenta { BLOCO, FORMA, PINTAR, APAGAR }
    /** 0.61.5: formas prontas para montar rápido (o tamanho é o mesmo controle do pincel). */
    private enum Forma { CUBO, BOLA, CILINDRO, CONE }

    private Projeto proj = new Projeto();
    private int slot;
    private Ferramenta ferramenta = Ferramenta.BLOCO;
    private Forma forma = Forma.CUBO;
    /** clique direito sem arrastar apaga; arrastando gira a vista */
    private double apertouX, apertouY;
    private boolean direitoMoveu;
    private int tom;
    private boolean espelho = true;
    private int camada;
    private int pincel = 1;
    private static final int TAM_MAX = 8;
    private float yaw = -35, pitch = 24, zoom = 0;
    private final Deque<Projeto> desfazer = new ArrayDeque<>(), refazer = new ArrayDeque<>();
    private int[] caixaInicio;
    private boolean testando;
    private long testeInicio;
    private boolean girando, pintando;
    private double ultimoX, ultimoY;
    private String ultimoAlvo = "";
    private EditBox nome;
    private Component aviso;
    private long avisoAte;
    private boolean sujo;

    private int vx0, vy0, vx1, vy1;

    public OficinaScreen() {
        super(Component.translatable("oficina.lanterna.titulo"));
        for (int i = 0; i < Projeto.SLOTS; i++) if (OficinaCliente.MEUS[i] == null) { slot = i; break; }
        if (OficinaCliente.MEUS[slot] != null) proj = OficinaCliente.MEUS[slot].copia();
        else proj = Modelos.TODOS.get("espada").get();
    }

    private int cor() {
        return ClientRingData.hasRing ? ClientRingData.color : 0x40FF70;
    }

    // ===================== Montagem da tela =====================

    // posições dos rótulos (calculadas no init)
    private boolean compacto;
    private Component infoNoPe;
    private int yFormas, yTamanho, modeloSel;
    private int yFerr, yModelos, yTons, yNome, yComp, yDesc, yEscala, yEspacos, yPreset, yInfo;

    @Override
    protected void init() {
        clearWidgets();
        int esq = 6, larguraEsq = 120, dir = width - 158, larguraDir = 152;
        // em tela baixa (interface grande) tudo fica mais junto para caber sem sair por baixo
        compacto = height < 290;
        int h = compacto ? 12 : 14, p = compacto ? 14 : 16; // altura do botão e passo
        int rot = compacto ? 9 : 10; // altura de um rótulo
        vx0 = esq + larguraEsq + 8;
        vx1 = dir - 8;
        vy0 = 22;
        vy1 = height - 4;
        if (zoom <= 0) zoom = Math.max(4, Math.min((vx1 - vx0), (vy1 - vy0)) / 58f);
        int bw = (larguraEsq - 4) / 2;
        int y = compacto ? 23 : 24;
        yFerr = y; y += rot;
        Ferramenta[] fs = Ferramenta.values();
        for (int i = 0; i < fs.length; i++) {
            Ferramenta f = fs[i];
            addRenderableWidget(new Botao(esq + (i % 2) * (bw + 4), y + (i / 2) * p, bw, h,
                    Component.translatable("oficina.lanterna.ferr." + f.name().toLowerCase()), () -> ferramenta == f, () -> ferramenta = f));
        }
        y += 2 * p + 2;
        yFormas = y; y += rot;
        Forma[] fo = Forma.values();
        for (int i = 0; i < fo.length; i++) {
            Forma f = fo[i];
            addRenderableWidget(new Botao(esq + (i % 2) * (bw + 4), y + (i / 2) * p, bw, h,
                    Component.translatable("oficina.lanterna.forma." + f.name().toLowerCase()), () -> ferramenta == Ferramenta.FORMA && forma == f, () -> {
                forma = f;
                ferramenta = Ferramenta.FORMA;
                if (pincel < 3) pincel = 4;
            }));
        }
        y += 2 * p + 2;
        yTamanho = y;
        addRenderableWidget(new Botao(esq, y, 20, h, Component.literal("-"), () -> false, () -> pincel = Math.max(1, pincel - 1)));
        addRenderableWidget(new Botao(esq + larguraEsq - 24, y, 20, h, Component.literal("+"), () -> false, () -> pincel = Math.min(TAM_MAX, pincel + 1)));
        y += p + 2;
        addRenderableWidget(new Botao(esq, y, bw, h, Component.translatable("oficina.lanterna.espelho"), () -> espelho, () -> espelho = !espelho));
        addRenderableWidget(new Botao(esq + bw + 4, y, bw, h, Component.translatable("oficina.lanterna.liso"), () -> proj.liso, () -> {
            guardar();
            proj.liso = !proj.liso;
        }));
        y += p;
        addRenderableWidget(new Botao(esq, y, bw, h, Component.translatable("oficina.lanterna.desfazer"), () -> false, this::desfazer));
        addRenderableWidget(new Botao(esq + bw + 4, y, bw, h, Component.translatable("oficina.lanterna.refazer"), () -> false, this::refazer));
        y += p;
        addRenderableWidget(new Botao(esq, y, bw, h, Component.translatable("oficina.lanterna.testar"), () -> testando, this::alternarTeste));
        addRenderableWidget(new Botao(esq + bw + 4, y, bw, h, Component.translatable("oficina.lanterna.limpar"), () -> false, () -> {
            guardar();
            proj.limpar();
        }));
        // girar a vista, nos cantos de baixo da área de desenho
        addRenderableWidget(new Botao(vx0 + 4, vy1 - h - 4, 22, h, Component.literal("<"), () -> false, () -> yaw -= 45));
        addRenderableWidget(new Botao(vx1 - 26, vy1 - h - 4, 22, h, Component.literal(">"), () -> false, () -> yaw += 45));
        y += p + (compacto ? 2 : 4);
        yModelos = y; y += rot;
        // um modelo pronto para começar: < nome >  (clicar no nome carrega)
        java.util.List<String> nomes = new java.util.ArrayList<>(Modelos.TODOS.keySet());
        addRenderableWidget(new Botao(esq, y, 18, h, Component.literal("<"), () -> false, () -> modeloSel = (modeloSel + nomes.size() - 1) % nomes.size()));
        addRenderableWidget(new Botao(esq + larguraEsq - 22, y, 18, h, Component.literal(">"), () -> false, () -> modeloSel = (modeloSel + 1) % nomes.size()));
        addRenderableWidget(new Botao(esq + 21, y, larguraEsq - 46, h, Component.empty(), () -> false, () -> {
            guardar();
            String n = proj.nome;
            proj = Modelos.TODOS.get(nomes.get(modeloSel)).get();
            proj.nome = n;
            camada = 0;
        }) {
            @Override
            public Component getMessage() { return Component.translatable("oficina.lanterna.modelo." + nomes.get(modeloSel)); }
        });
        y += p + 4;
        yTons = y;
        // lado direito
        int ry = compacto ? 23 : 24;
        yNome = ry; ry += rot;
        nome = new EditBox(font, dir, ry, larguraDir, h, Component.translatable("oficina.lanterna.nome"));
        nome.setMaxLength(24);
        nome.setValue(proj.nome);
        nome.setHint(Component.translatable("oficina.lanterna.nome_dica"));
        nome.setResponder(s -> proj.nome = s);
        addRenderableWidget(nome);
        ry += p + (compacto ? 2 : 4);
        yComp = ry; ry += rot;
        Comportamento[] cs = Comportamento.values();
        int cw = (larguraDir - 4) / 2;
        for (int k = 0; k < cs.length; k++) {
            Comportamento c = cs[k];
            addRenderableWidget(new Botao(dir + (k % 2) * (cw + 4), ry + (k / 2) * p, cw, h, c.nome(), () -> proj.comp == c, () -> {
                guardar();
                proj.comp = c;
                refazerLayout = true;
            }));
        }
        ry += 3 * p + 2;
        yDesc = ry; ry += Math.max(18, Hud.lines(Hud.body(proj.comp.descricao()), 152) * 9 + 3);
        yEscala = ry;
        addRenderableWidget(new Botao(dir, ry, 20, h, Component.literal("-"), () -> false, () -> proj.escala = Math.max(0.5f, Math.round((proj.escala - 0.25f) * 4) / 4f)));
        addRenderableWidget(new Botao(dir + larguraDir - 20, ry, 20, h, Component.literal("+"), () -> false, () -> proj.escala = Math.min(2f, Math.round((proj.escala + 0.25f) * 4) / 4f)));
        ry += p + (compacto ? 2 : 4);
        yEspacos = ry; ry += rot;
        int sw = (larguraDir - 12) / 4;
        for (int k = 0; k < Projeto.SLOTS; k++) {
            int s = k;
            addRenderableWidget(new Botao(dir + (k % 4) * (sw + 4), ry + (k / 4) * p, sw, h, Component.literal(String.valueOf(k + 1)), () -> slot == s, () -> escolherEspaco(s)) {
                @Override
                protected int corExtra() {
                    return OficinaCliente.MEUS[s] != null ? 0x80FFFFFF : 0;
                }
            });
        }
        ry += 2 * p + 2;
        addRenderableWidget(new Botao(dir, ry, larguraDir, h + 2, Component.translatable("oficina.lanterna.salvar"), () -> false, this::salvar));
        ry += p + (compacto ? 2 : 6);
        yPreset = ry; ry += rot;
        int pw = (larguraDir - 12) / 4;
        for (int k = 0; k < 4; k++) {
            int q = k;
            addRenderableWidget(new Botao(dir + k * (pw + 4), ry, pw, h, Component.literal("Alt+" + (k + 1)),
                    () -> ("meu:" + slot).equals(ClientLoreData.DATA.preset(q)), () -> porNoPreset(q)));
        }
        ry += p + 2;
        yInfo = ry;
    }

    /** A descrição do comportamento muda de tamanho: refaz a posição dos botões abaixo dela. */
    private boolean refazerLayout;

    @Override
    public void tick() {
        super.tick();
        if (refazerLayout) { refazerLayout = false; rebuildWidgets(); }
    }

    /** Para o teste automático: abre já com este desenho. */
    public void carregar(Projeto p) {
        proj = p.copia();
        if (nome != null) nome.setValue(p.nome);
        refazerLayout = true;
    }

    /** Para o teste automático: escolhe uma forma e o tamanho. */
    public void formaTeste(String f, int tam) {
        forma = Forma.valueOf(f.toUpperCase());
        ferramenta = Ferramenta.FORMA;
        pincel = tam;
    }

    /** Para o teste automático: o centro da área de desenho. */
    public int[] centroVista() { return new int[]{(vx0 + vx1) / 2, (vy0 + vy1) / 2 + 30}; }

    public void testar(boolean t) {
        testando = t;
        testeInicio = System.currentTimeMillis();
    }

    public void atualizarEspacos() {
        // a lista chegou do servidor (depois de salvar): nada a refazer, os botões leem direto
    }

    private void escolherEspaco(int s) {
        if (s == slot) return;
        slot = s;
        if (OficinaCliente.MEUS[s] != null) {
            guardar();
            proj = OficinaCliente.MEUS[s].copia();
            if (nome != null) nome.setValue(proj.nome);
        }
    }

    private void salvar() {
        if (proj.vazio()) {
            avisar(Component.translatable("oficina.lanterna.vazio"));
            return;
        }
        Projeto p = proj.copia();
        if (p.nome.isBlank()) p.nome = Component.translatable("oficina.lanterna.comp." + p.comp.id).getString() + " " + (slot + 1);
        proj.nome = p.nome;
        nome.setValue(p.nome);
        ModNetwork.sendToServer(new MeusConstrutos.Salvar(slot, p));
        OficinaCliente.MEUS[slot] = p.copia();
        sujo = false;
        avisar(Component.translatable("oficina.lanterna.salvo", p.nome, slot + 1));
        if (minecraft != null && minecraft.player != null) minecraft.player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.8f, 1.4f);
    }

    private void porNoPreset(int p) {
        if (OficinaCliente.MEUS[slot] == null || sujo) salvar();
        if (OficinaCliente.MEUS[slot] == null) return;
        String id = "meu:" + slot;
        ModNetwork.sendToServer(new ConstructSelectPacket(p, id));
        ClientLoreData.DATA.setPreset(p, id);
        avisar(Component.translatable("oficina.lanterna.no_preset", OficinaCliente.MEUS[slot].nome, p + 1));
    }

    private void avisar(Component c) {
        aviso = c;
        avisoAte = System.currentTimeMillis() + 2500;
    }

    private void alternarTeste() {
        testando = !testando;
        testeInicio = System.currentTimeMillis();
    }

    private void guardar() {
        desfazer.push(proj.copia());
        while (desfazer.size() > 60) desfazer.removeLast();
        refazer.clear();
        sujo = true;
    }

    private void desfazer() {
        if (desfazer.isEmpty()) return;
        refazer.push(proj.copia());
        proj = desfazer.pop();
    }

    private void refazer() {
        if (refazer.isEmpty()) return;
        desfazer.push(proj.copia());
        proj = refazer.pop();
    }

    // ===================== A vista 3D =====================

    private Matrix4f modelo() {
        float cx = (vx0 + vx1) / 2f, cy = (vy0 + vy1) / 2f + 10;
        return new Matrix4f().translate(cx, cy, 400).scale(zoom, -zoom, zoom)
                .rotateX((float) Math.toRadians(pitch)).rotateY((float) Math.toRadians(yaw)).translate(-Projeto.MEIO, -12, -Projeto.MEIO);
    }

    private record Alvo(int x, int y, int z, int nx, int ny, int nz, boolean cheio) {
        int[] fora() { return new int[]{x + nx, y + ny, z + nz}; }
    }

    /** O cubinho debaixo do mouse (e a face por onde o raio entrou), ou a casa da camada. */
    private Alvo mirar(double mx, double my) {
        if (mx < vx0 || mx > vx1 || my < vy0 || my > vy1) return null;
        Matrix4f inv = modelo().invert();
        Vector3f o = inv.transformPosition(new Vector3f((float) mx, (float) my, 2000));
        Vector3f f = inv.transformPosition(new Vector3f((float) mx, (float) my, -2000));
        Vector3f d = new Vector3f(f).sub(o).normalize();
        // entra na grade
        float tMin = 0, tMax = Float.MAX_VALUE;
        float[] oo = {o.x, o.y, o.z}, dd = {d.x, d.y, d.z};
        for (int a = 0; a < 3; a++) {
            if (Math.abs(dd[a]) < 1e-7) {
                if (oo[a] < 0 || oo[a] > Projeto.N) { tMin = 1; tMax = 0; }
                continue;
            }
            float t1 = (0 - oo[a]) / dd[a], t2 = (Projeto.N - oo[a]) / dd[a];
            tMin = Math.max(tMin, Math.min(t1, t2));
            tMax = Math.min(tMax, Math.max(t1, t2));
        }
        if (tMin <= tMax) {
            float t = tMin + 1e-4f;
            int x = Mth.floor(oo[0] + dd[0] * t), y = Mth.floor(oo[1] + dd[1] * t), z = Mth.floor(oo[2] + dd[2] * t);
            int sx = dd[0] > 0 ? 1 : -1, sy = dd[1] > 0 ? 1 : -1, sz = dd[2] > 0 ? 1 : -1;
            float tdx = Math.abs(1 / dd[0]), tdy = Math.abs(1 / dd[1]), tdz = Math.abs(1 / dd[2]);
            float px = oo[0] + dd[0] * t, py = oo[1] + dd[1] * t, pz = oo[2] + dd[2] * t;
            float tx = (sx > 0 ? (x + 1 - px) : (px - x)) * tdx, ty = (sy > 0 ? (y + 1 - py) : (py - y)) * tdy, tz = (sz > 0 ? (z + 1 - pz) : (pz - z)) * tdz;
            int nx = 0, ny = 0, nz = 0;
            // normal de entrada: pela face da grade
            float e0 = Math.min(Math.min(Math.abs(px), Math.abs(px - Projeto.N)), 99);
            for (int passo = 0; passo < 128; passo++) {
                if (Projeto.dentro(x, y, z) && proj.tem(x, y, z)) return new Alvo(x, y, z, nx, ny, nz, true);
                // cruza a camada de trabalho antes de achar cubo: coloca nela
                if (tx < ty && tx < tz) { x += sx; tx += tdx; nx = -sx; ny = 0; nz = 0; }
                else if (ty < tz) { y += sy; ty += tdy; nx = 0; ny = -sy; nz = 0; }
                else { z += sz; tz += tdz; nx = 0; ny = 0; nz = -sz; }
                if (!Projeto.dentro(x, y, z)) break;
            }
        }
        // sem cubo: a casa da camada de trabalho (plano y = camada)
        if (Math.abs(d.y) > 1e-5) {
            float t = (camada + (d.y < 0 ? 1 : 0) - o.y) / d.y;
            float px = o.x + d.x * t, pz = o.z + d.z * t;
            int x = Mth.floor(px), z = Mth.floor(pz);
            if (Projeto.dentro(x, camada, z)) return new Alvo(x, camada, z, 0, 0, 0, false);
        }
        return null;
    }

    private void aplicar(Alvo a, boolean primeiroClique) {
        if (a == null) return;
        int[] onde = a.cheio() ? a.fora() : new int[]{a.x(), a.y(), a.z()};
        switch (ferramenta) {
            case BLOCO -> {
                if (!Projeto.dentro(onde[0], onde[1], onde[2])) return;
                if (proj.quantos() >= Projeto.MAX) { avisar(Component.translatable("oficina.lanterna.limite", Projeto.MAX)); return; }
                por(onde[0], onde[1], onde[2], tom + 1);
            }
            case APAGAR -> { if (a.cheio()) por(a.x(), a.y(), a.z(), 0); }
            case PINTAR -> { if (a.cheio()) por(a.x(), a.y(), a.z(), tom + 1); }
            case FORMA -> {
                if (!primeiroClique) return;
                for (int[] c : celulasForma(a)) {
                    if (proj.quantos() >= Projeto.MAX) { avisar(Component.translatable("oficina.lanterna.limite", Projeto.MAX)); return; }
                    proj.set(c[0], c[1], c[2], tom + 1);
                    if (espelho) proj.set(Projeto.N - 1 - c[0], c[1], c[2], tom + 1);
                }
            }
        }
    }

    /** As casinhas que a forma ocupa, encostada na face clicada (ou no chão), centrada no ponto. */
    private java.util.List<int[]> celulasForma(Alvo a) {
        java.util.List<int[]> r = new java.util.ArrayList<>();
        int[] onde = a.cheio() ? a.fora() : new int[]{a.x(), a.y(), a.z()};
        int nx = a.cheio() ? a.nx() : 0, ny = a.cheio() ? a.ny() : 1, nz = a.cheio() ? a.nz() : 0;
        int t = pincel, lo = -(t - 1) / 2, meio = (t - 1) / 2;
        // empurra a forma para fora da face, para ela ficar encostada e não enterrada
        int cx = onde[0] + nx * meio, cy = onde[1] + ny * meio, cz = onde[2] + nz * meio;
        for (int i = 0; i < t; i++) for (int j = 0; j < t; j++) for (int k = 0; k < t; k++) {
            double u = (i + 0.5) / t * 2 - 1, v = (j + 0.5) / t * 2 - 1, w = (k + 0.5) / t * 2 - 1;
            boolean dentro = switch (forma) {
                case CUBO -> true;
                case BOLA -> u * u + v * v + w * w <= 1.08;
                case CILINDRO -> u * u + w * w <= 1.08;
                case CONE -> { double rr = (1 - (v + 1) / 2) * 1.04 + 0.5 / t; yield u * u + w * w <= rr * rr; }
            };
            int x = cx + lo + i, y = cy + lo + j, z = cz + lo + k;
            if (dentro && Projeto.dentro(x, y, z)) r.add(new int[]{x, y, z});
        }
        return r;
    }

    /** Faixa do pincel em volta do ponto (1, 2 ou 3 cubinhos de lado). */
    private int pincelDe() {
        return -(Math.min(pincel, 3) - 1) / 2;
    }

    private void por(int x, int y, int z, int v) {
        int lo = pincelDe();
        int pc = Math.min(pincel, 3);
        for (int dx = lo; dx < lo + pc; dx++) for (int dy = lo; dy < lo + pc; dy++) for (int dz = lo; dz < lo + pc; dz++) {
            int px = x + dx, py = y + dy, pz = z + dz;
            if (!Projeto.dentro(px, py, pz)) continue;
            if (v != 0 && !proj.tem(px, py, pz) && proj.quantos() >= Projeto.MAX) return;
            proj.set(px, py, pz, v);
            if (espelho) proj.set(Projeto.N - 1 - px, py, pz, v);
        }
    }

    // ===================== Entrada =====================

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        if (super.mouseClicked(mx, my, b)) return true;
        if (mx < vx0 || mx > vx1 || my < vy0 || my > vy1) return false;
        if (b == 1 || b == 2) {
            girando = true;
            ultimoX = apertouX = mx;
            ultimoY = apertouY = my;
            direitoMoveu = b == 2;
            return true;
        }
        if (b == 0) {
            if (testando) testando = false;
            Alvo a = mirar(mx, my);
            // clicou no vazio: arrastar gira a vista
            if (a == null || (!a.cheio() && ferramenta != Ferramenta.BLOCO && ferramenta != Ferramenta.FORMA)) {
                girando = true; ultimoX = mx; ultimoY = my; direitoMoveu = true;
                return true;
            }
            guardar();
            pintando = ferramenta != Ferramenta.FORMA;
            ultimoAlvo = "";
            aplicar(a, true);
            ultimoAlvo = a.x() + "," + a.y() + "," + a.z();
            if (minecraft != null && minecraft.player != null) minecraft.player.playSound(SoundEvents.AMETHYST_BLOCK_HIT, 0.4f, 1.6f + tom * 0.1f);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        if (girando) {
            if (Math.abs(mx - apertouX) + Math.abs(my - apertouY) > 4) direitoMoveu = true;
            yaw += (float) (mx - ultimoX) * 0.8f;
            pitch = Mth.clamp(pitch + (float) (my - ultimoY) * 0.8f, -89, 89);
            ultimoX = mx;
            ultimoY = my;
            return true;
        }
        if (pintando && b == 0) {
            Alvo a = mirar(mx, my);
            if (a != null) {
                String k = a.x() + "," + a.y() + "," + a.z();
                if (!k.equals(ultimoAlvo)) {
                    // arrastando com o lápis: só na mesma camada da primeira, para não "subir" em cima do que acabou de pôr
                    if (ferramenta != Ferramenta.BLOCO || !a.cheio() || a.ny() == 0) aplicar(a, false);
                    ultimoAlvo = k;
                }
            }
            return true;
        }
        return super.mouseDragged(mx, my, b, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int b) {
        // clique direito sem arrastar: apaga o cubinho debaixo do mouse (como quebrar um bloco)
        if (b == 1 && girando && !direitoMoveu && !testando) {
            Alvo a = mirar(mx, my);
            if (a != null && a.cheio()) {
                guardar();
                Ferramenta f = ferramenta;
                ferramenta = Ferramenta.APAGAR;
                aplicar(a, true);
                ferramenta = f;
                if (minecraft != null && minecraft.player != null) minecraft.player.playSound(SoundEvents.AMETHYST_BLOCK_BREAK, 0.4f, 1.5f);
            }
        }
        girando = false;
        pintando = false;
        return super.mouseReleased(mx, my, b);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double d) {
        if (mx >= vx0 && mx <= vx1 && my >= vy0 && my <= vy1) {
            zoom = Mth.clamp(zoom * (d > 0 ? 1.12f : 1 / 1.12f), 1.2f, 24f);
            return true;
        }
        return super.mouseScrolled(mx, my, d);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (nome != null && nome.isFocused()) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_ESCAPE) { nome.setFocused(false); return true; }
            return super.keyPressed(key, scan, mods);
        }
        boolean ctrl = (mods & GLFW.GLFW_MOD_CONTROL) != 0;
        if (ctrl && key == GLFW.GLFW_KEY_Z) { desfazer(); return true; }
        if (ctrl && key == GLFW.GLFW_KEY_Y) { refazer(); return true; }
        if (ctrl && key == GLFW.GLFW_KEY_S) { salvar(); return true; }
        if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_4) { tom = key - GLFW.GLFW_KEY_1; return true; }
        if (key == GLFW.GLFW_KEY_M) { espelho = !espelho; return true; }
        if (key == GLFW.GLFW_KEY_B) { ferramenta = Ferramenta.BLOCO; return true; }
        if (key == GLFW.GLFW_KEY_F) { ferramenta = Ferramenta.FORMA; return true; }
        if (key == GLFW.GLFW_KEY_E) { ferramenta = Ferramenta.APAGAR; return true; }
        if (key == GLFW.GLFW_KEY_P) { ferramenta = Ferramenta.PINTAR; return true; }
        if (key == GLFW.GLFW_KEY_LEFT_BRACKET || key == GLFW.GLFW_KEY_MINUS) { pincel = Math.max(1, pincel - 1); return true; }
        if (key == GLFW.GLFW_KEY_RIGHT_BRACKET || key == GLFW.GLFW_KEY_EQUAL) { pincel = Math.min(TAM_MAX, pincel + 1); return true; }
        if (key == GLFW.GLFW_KEY_L) { guardar(); proj.liso = !proj.liso; return true; }
        if (key == GLFW.GLFW_KEY_SPACE) { alternarTeste(); return true; }
        if (key == GLFW.GLFW_KEY_PAGE_UP || key == GLFW.GLFW_KEY_UP) { camada = Math.min(Projeto.N - 1, camada + 1); return true; }
        if (key == GLFW.GLFW_KEY_PAGE_DOWN || key == GLFW.GLFW_KEY_DOWN) { camada = Math.max(0, camada - 1); return true; }
        if (key == GLFW.GLFW_KEY_LEFT) { yaw -= 15; return true; }
        if (key == GLFW.GLFW_KEY_RIGHT) { yaw += 15; return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ===================== Desenho =====================

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        com.lanterna.client.ui.EstiloOa.fundo(g, width, height);
        int cor = cor();
        Hud.panel(g, 2, 2, width - 4, 16, cor, 1f);
        g.drawString(font, Hud.title(title.copy()), 8, 6, Hud.argb(cor, 255), false);
        int livre = width - 24 - font.width(Hud.title(title.copy())) - 16;
        if (livre > 40) {
            Component at = Hud.fit(Hud.body(Component.translatable("oficina.lanterna.atalhos")), livre);
            Hud.textRight(g, at, width - 8, 6, 0xFF8A949C);
        }
        Hud.panel(g, 2, 20, 128, height - 22, cor, 1f);
        Hud.panel(g, width - 162, 20, 160, height - 22, cor, 1f);
        g.fill(vx0 - 2, vy0 - 2, vx1 + 2, vy1, 0xFF0C1014);
        int esq = 6, dir = width - 158;
        g.drawString(font, Hud.caps(Component.translatable("oficina.lanterna.ferramentas")), esq, yFerr, 0xFF9AA8B0, false);
        g.drawString(font, Hud.caps(Component.translatable("oficina.lanterna.modelos")), esq, yModelos, 0xFF9AA8B0, false);
        g.drawString(font, Hud.caps(Component.translatable("oficina.lanterna.tons")), esq, yTons, 0xFF9AA8B0, false);
        for (int t = 0; t < 4; t++) {
            int x = esq + t * 29, y = yTons + 10;
            if (t == tom) g.fill(x - 2, y - 2, x + 26, y + 16, 0xFFFFFFFF);
            g.fill(x, y, x + 24, y + 14, 0xFF000000 | Malha.corTom(cor, t));
            Hud.textCenter(g, Hud.body(Component.literal(String.valueOf(t + 1))), x + 12, y + 3, t == 3 ? 0xFF202020 : 0xFFFFFFFF);
        }
        g.drawString(font, Hud.caps(Component.translatable("oficina.lanterna.formas")), esq, yFormas, 0xFF9AA8B0, false);
        int tamMostra = ferramenta == Ferramenta.FORMA ? pincel : Math.min(pincel, 3);
        Hud.textCenter(g, Hud.bold(Component.translatable("oficina.lanterna.tamanho", tamMostra)), esq + 58, yTamanho + 3, 0xFFFFFFFF);
        if (camada > 0) g.drawString(font, Hud.body(Component.translatable("oficina.lanterna.camada_ar", camada)), esq, yTons + 28, 0xFFB8C4CC, false);
        g.drawString(font, Hud.caps(Component.translatable("oficina.lanterna.nome")), dir, yNome, 0xFF9AA8B0, false);
        g.drawString(font, Hud.caps(Component.translatable("oficina.lanterna.comportamento")), dir, yComp, 0xFF9AA8B0, false);
        Hud.wrapped(g, Hud.body(proj.comp.descricao()), dir, yDesc, 152, 0xFFB8C4CC, 9);
        Hud.textCenter(g, Hud.bold(Component.literal(String.format("%.2fx · %.1f m", proj.escala, alturaMundo()))), dir + 76, yEscala + 3, 0xFFFFFFFF);
        Projeto s = OficinaCliente.MEUS[slot];
        g.drawString(font, Hud.caps(Component.translatable("oficina.lanterna.espaco", slot + 1, s == null ? Component.translatable("oficina.lanterna.livre") : Component.literal(s.nome))), dir, yEspacos, 0xFF9AA8B0, false);
        g.drawString(font, Hud.caps(Component.translatable("oficina.lanterna.preset")), dir, yPreset, 0xFF9AA8B0, false);
        Component info = Hud.body(Component.translatable("oficina.lanterna.info", proj.quantos(), Projeto.MAX, proj.custo(), proj.comp.recarga / 20));
        // se não cabe embaixo da coluna da direita, vai para o pé da área de desenho
        if (yInfo + Hud.lines(info, 152) * 9 <= height - 4) Hud.wrapped(g, info, dir, yInfo, 152, 0xFF8A949C, 9);
        else infoNoPe = info;

        // vista 3D
        g.enableScissor(vx0, vy0, vx1, vy1);
        desenharVista(g, mx, my, cor);
        g.disableScissor();
        super.render(g, mx, my, pt);
        if (aviso != null && System.currentTimeMillis() < avisoAte) {
            int w = font.width(aviso) + 16;
            g.pose().pushPose();
            g.pose().translate(0, 0, 800);
            Hud.panel(g, (vx0 + vx1) / 2 - w / 2, vy0 + 30, w, 18, cor, 1f);
            Hud.textCenter(g, Hud.body(aviso), (vx0 + vx1) / 2, vy0 + 35, 0xFFFFFFFF);
            g.pose().popPose();
        }
    }

    private float alturaMundo() {
        int[] b = proj.limites();
        if (b == null) return 0;
        return Math.max(Math.max(b[3] - b[0] + 1, b[4] - b[1] + 1), b[5] - b[2] + 1) * proj.bloco();
    }

    private void desenharVista(GuiGraphics g, int mx, int my, int cor) {
        Matrix4f base = new Matrix4f(g.pose().last().pose()).mul(modelo());
        float t = testando ? (System.currentTimeMillis() - testeInicio) / 50f : 999;
        float laco = testando ? t % 50 : 999;
        Matrix4f m = new Matrix4f(base);
        float mostra = testando ? Mth.clamp(laco / 10f, 0, 1) * 1.05f : 2f;
        if (testando) animar(m, laco);
        RenderSystem.enableDepthTest();
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        // chão (grade) e a camada de trabalho
        chao(bb, base, 0, 0x55FFFFFF);
        if (camada > 0 && !testando) chao(bb, base, camada, Hud.argb(cor, 70));
        seta(bb, base, cor);
        // a peça (lisa ou em cubinhos)
        Malha.de(proj).desenharGui(bb, m, cor, mostra, true);
        // o cubinho fantasma debaixo do mouse
        if (!testando) {
            Alvo a = mirar(mx, my);
            if (a != null) {
                int[] c = ferramenta == Ferramenta.APAGAR || ferramenta == Ferramenta.PINTAR ? (a.cheio() ? new int[]{a.x(), a.y(), a.z()} : null)
                        : (a.cheio() ? a.fora() : new int[]{a.x(), a.y(), a.z()});
                if (ferramenta == Ferramenta.FORMA) {
                    for (int[] q : celulasForma(a)) {
                        cubo(bb, base, q[0], q[1], q[2], q[0] + 1, q[1] + 1, q[2] + 1, 0x50FFFFFF, 0.02f);
                        if (espelho) cubo(bb, base, Projeto.N - 1 - q[0], q[1], q[2], Projeto.N - q[0], q[1] + 1, q[2] + 1, 0x28FFFFFF, 0.02f);
                    }
                } else if (c != null && Projeto.dentro(c[0], c[1], c[2])) {
                    int gc = ferramenta == Ferramenta.APAGAR ? 0x90FF4040 : ferramenta == Ferramenta.PINTAR ? 0x90FFFF60 : 0x70FFFFFF;
                    int lo = pincelDe(), tam = Math.min(pincel, 3);
                    cubo(bb, base, c[0] + lo, c[1] + lo, c[2] + lo, c[0] + lo + tam, c[1] + lo + tam, c[2] + lo + tam, gc, 0.03f);
                    if (espelho) cubo(bb, base, Projeto.N - c[0] - lo - tam, c[1] + lo, c[2] + lo, Projeto.N - c[0] - lo, c[1] + lo + tam, c[2] + lo + tam, 0x40FFFFFF, 0.03f);
                }
            }
        }
        BufferUploaderDraw.desenhar(bb);
        RenderSystem.enableCull();
        RenderSystem.disableDepthTest();
        // rótulos (frente, mão, ...)
        rotulo(g, base, Projeto.MEIO, 0, -5f, Component.translatable("oficina.lanterna.frente"), cor);
        String dica = switch (proj.comp) {
            case ARMA -> "oficina.lanterna.dica.arma";
            case QUEDA -> "oficina.lanterna.dica.queda";
            case VEICULO -> "oficina.lanterna.dica.veiculo";
            case PROJETIL -> "oficina.lanterna.dica.projetil";
            default -> null;
        };
        if (proj.comp == Comportamento.ARMA) rotulo(g, base, Projeto.MEIO, -1.6f, Projeto.MEIO, Component.translatable("oficina.lanterna.mao"), 0xFFFFFF);
        if (dica != null) Hud.wrapped(g, Hud.body(Component.translatable(dica)), vx0 + 6, vy0 + 6, vx1 - vx0 - 12, 0xFF9AA8B0, 9);
        if (infoNoPe != null) {
            int largura = vx1 - vx0 - 12;
            int topo = vy0 + 6 + (dica != null ? Hud.lines(Hud.body(Component.translatable(dica)), largura) * 9 + 3 : 0);
            Hud.wrapped(g, infoNoPe, vx0 + 6, topo, largura, 0xFF8A949C, 9);
            infoNoPe = null;
        }
        if (testando) Hud.textCenter(g, Hud.bold(Component.translatable("oficina.lanterna.testando")), (vx0 + vx1) / 2, vy1 - 42, Hud.argb(cor, 255));

    }

    /** Animação do teste, no espaço do desenho (unidades de cubinho). */
    private void animar(Matrix4f m, float t) {
        final float C = Projeto.MEIO;
        int[] b = proj.limites();
        float h = b == null ? 16 : b[4] + 1;
        switch (proj.comp) {
            case ARMA -> {
                float g = (t - 14) % 18;
                float arco = 0, deita = -35;
                if (t > 14 && g < 1.5f) { arco = Mth.lerp(g / 1.5f, 0, -80); deita = -50; }
                else if (t > 14 && g < 4.5f) { float k = (g - 1.5f) / 3f; arco = Mth.lerp(k, -80, 72); deita = Mth.lerp(k, -50, -88); }
                else if (t > 14 && g < 11) { float k = (g - 4.5f) / 6.5f; arco = Mth.lerp(k, 72, 0); deita = Mth.lerp(k, -88, -35); }
                m.translate(C, 0, C).rotateY((float) Math.toRadians(arco)).rotateX((float) Math.toRadians(deita)).translate(-C, 0, -C);
            }
            case ESCUDO -> {
                float p = 1 + 0.03f * Mth.sin(t * 0.25f);
                m.translate(C, h / 2, C).scale(p).translate(-C, -h / 2, -C);
            }
            case PROJETIL -> m.translate(C, h / 2, C).rotateZ(t * 0.4f).translate(-C, -h / 2, -C).translate(0, 0, -((t * 0.8f) % 40) + 12);
            case QUEDA -> {
                float cai = Mth.clamp((t - 10) / 12f, 0, 1);
                float y = (1 - cai * cai) * 48;
                m.translate(0, y, 0).translate(C, h, C).rotateX((float) Math.PI).translate(-C, 0, -C);
                if (cai >= 1) {
                    float sq = 1 - 0.15f * Mth.clamp(1 - (t - 22) / 6f, 0, 1);
                    m.translate(C, 0, C).scale(1 / sq, sq, 1 / sq).translate(-C, 0, -C);
                }
            }
            case VEICULO -> m.translate(C, 0, C).rotateZ((float) Math.toRadians(Mth.sin(t * 0.15f) * 6)).translate(-C, Mth.sin(t * 0.3f) * 0.4f, -C);
            case ESTRUTURA -> {
                float s = Mth.clamp(t / 12f, 0, 1);
                m.translate(0, -(1 - s * s * (3 - 2 * s)) * h, 0);
            }
        }
    }

    private static float[] lerp(float[] a, float[] b, float t) {
        return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
    }

    private static float[] add(float[] a, float[] b) {
        return new float[]{a[0] + b[0], a[1] + b[1], a[2] + b[2]};
    }

    private static void quad(BufferBuilder bb, Matrix4f m, float[][] q, int argb) {
        int a = argb >>> 24, r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
        for (float[] p : q) bb.vertex(m, p[0], p[1], p[2]).color(r, g, b, a).endVertex();
    }

    private static void cubo(BufferBuilder bb, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, int argb, float e) {
        x0 -= e; y0 -= e; z0 -= e; x1 += e; y1 += e; z1 += e;
        quad(bb, m, new float[][]{{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}}, argb);
        quad(bb, m, new float[][]{{x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}}, argb);
        quad(bb, m, new float[][]{{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}}, argb);
        quad(bb, m, new float[][]{{x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}}, argb);
        quad(bb, m, new float[][]{{x0, y0, z0}, {x0, y0, z1}, {x0, y1, z1}, {x0, y1, z0}}, argb);
        quad(bb, m, new float[][]{{x1, y0, z0}, {x1, y0, z1}, {x1, y1, z1}, {x1, y1, z0}}, argb);
    }

    private static void chao(BufferBuilder bb, Matrix4f m, int y, int argb) {
        float w = 0.07f;
        for (int i = 0; i <= Projeto.N; i += 2) {
            if (i % 8 != 0 && y > 0) continue;
            int c = i == Projeto.MEIO ? (argb | 0x60000000) : i % 8 == 0 ? argb : ((argb >>> 25) << 24) | (argb & 0xFFFFFF);
            quad(bb, m, new float[][]{{i - w, y, 0}, {i + w, y, 0}, {i + w, y, Projeto.N}, {i - w, y, Projeto.N}}, c);
            quad(bb, m, new float[][]{{0, y, i - w}, {Projeto.N, y, i - w}, {Projeto.N, y, i + w}, {0, y, i + w}}, c);
        }
    }

    /** Seta no chão apontando para a frente do desenho (-Z). */
    private static void seta(BufferBuilder bb, Matrix4f m, int cor) {
        int c = Hud.argb(cor, 200);
        float k = Projeto.MEIO;
        quad(bb, m, new float[][]{{k - 1.2f, 0.01f, -0.6f}, {k + 1.2f, 0.01f, -0.6f}, {k + 1.2f, 0.01f, -3.2f}, {k - 1.2f, 0.01f, -3.2f}}, c);
        quad(bb, m, new float[][]{{k - 3f, 0.01f, -3.2f}, {k + 3f, 0.01f, -3.2f}, {k + 0.1f, 0.01f, -6f}, {k - 0.1f, 0.01f, -6f}}, c);
    }

    private void rotulo(GuiGraphics g, Matrix4f m, float x, float y, float z, Component c, int cor) {
        Vector3f p = m.transformPosition(new Vector3f(x, y, z));
        if (p.x < vx0 || p.x > vx1 || p.y < vy0 || p.y > vy1) return;
        g.pose().pushPose();
        g.pose().translate(0, 0, 900);
        Hud.textCenter(g, Hud.bold(c), (int) p.x, (int) p.y - 4, Hud.argb(cor, 255));
        g.pose().popPose();
    }

    // ===================== Botões =====================

    private static class Botao extends AbstractButton {
        private final BooleanSupplier ativo;
        private final Runnable acao;

        Botao(int x, int y, int w, int h, Component msg, BooleanSupplier ativo, Runnable acao) {
            super(x, y, w, h, msg);
            this.ativo = ativo;
            this.acao = acao;
        }

        protected int corExtra() {
            return 0;
        }

        @Override
        public void onPress() {
            acao.run();
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            int cor = ClientRingData.hasRing ? ClientRingData.color : 0x40FF70;
            boolean on = ativo.getAsBoolean();
            boolean hov = isHoveredOrFocused();
            int fundo = on ? Hud.argb(cor, 200) : hov ? 0xC0303840 : 0xB0181C22;
            g.fill(getX(), getY(), getX() + width, getY() + height, fundo);
            int borda = on ? 0xFFFFFFFF : hov ? Hud.argb(cor, 255) : Hud.argb(cor, 110);
            g.fill(getX(), getY(), getX() + width, getY() + 1, borda);
            g.fill(getX(), getY() + height - 1, getX() + width, getY() + height, borda);
            g.fill(getX(), getY(), getX() + 1, getY() + height, borda);
            g.fill(getX() + width - 1, getY(), getX() + width, getY() + height, borda);
            int extra = corExtra();
            if (extra != 0) g.fill(getX() + 2, getY() + height - 3, getX() + width - 2, getY() + height - 2, extra);
            Hud.textCenter(g, Hud.body(getMessage()), getX() + width / 2, getY() + (height - 8) / 2, on ? 0xFF101418 : 0xFFE0E6EA);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }
    }

    /** Envia o que foi montado no BufferBuilder. */
    private static final class BufferUploaderDraw {
        static void desenhar(BufferBuilder bb) {
            com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(bb.end());
        }
    }
}
