package com.lanterna.client.screen;

import com.lanterna.client.ClientRingData;
import com.lanterna.client.flight.Autopilot;
import com.lanterna.client.flight.Destinations;
import com.lanterna.client.flight.FlightHud;
import com.lanterna.space.SpaceBodies;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

/**
 * Mapa estelar (tecla J): mostra a Terra e os planetas vistos de cima, onde você está,
 * e a lista de destinos com distância e tempo estimado. Escolha um e clique em "Voo automático".
 *
 * Mapa: roda do mouse = zoom, arrastar = mover, clique num planeta = escolher.
 */
public class StarMapScreen extends Screen {
    private static final int LIST_W = 150;

    private int left, top, panelW, panelH, mapX, mapY, mapW, mapH, listX;
    private double viewX, viewZ, zoom; // zoom = blocos por pixel
    private String selected;
    private int listScroll;
    private boolean dragging;
    private Button goButton, stopButton;
    private List<Destinations.Destination> destinations;
    /** Busca: o que aparece na lista (todos, ou só os que batem com o texto). */
    private List<Destinations.Destination> shown;
    private net.minecraft.client.gui.components.EditBox search;
    private String query = "";
    private static final int SEARCH_SECTORS = 12;
    private static final int SEARCH_H = 20;
    private static final int INFO_W = 168, INFO_Y = 30, INFO_H = 104;
    private static boolean mostrarFiltros;
    private int infoX() { return width - INFO_W - 12; }

    public StarMapScreen() {
        super(Component.translatable("starmap.lanterna.title"));
    }

    @Override
    protected void init() {
        com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.naves.ChamadoNave.MapaPedido());
        // 2.11.0: o mapa ocupa a tela toda; busca em cima à esquerda, painel do planeta à direita
        panelW = width;
        panelH = height;
        left = 0;
        top = 0;
        mapX = 0;
        mapY = 32;
        mapW = width;
        mapH = height - 64;
        if (minecraft != null) minecraft.getToasts().clear();   // nada de notificações por cima do mapa
        listX = 12;

        destinations = Destinations.all();
        Vec3 here = here();
        sortByDistance(here);
        if (zoom == 0) {
            viewX = here.x;
            viewZ = here.z;
            // Começa mostrando os planetas das Tropas e os primeiros planetas gerados (dá zoom para ver mais)
            // (os planetas das Tropas estão muito longe uns dos outros: mostra os 3 mais perto; os outros ficam na borda)
            double far = 1000;
            int generated = 0;
            java.util.List<Double> tropas = new java.util.ArrayList<>();
            for (var d : destinations) {
                double dd = Math.hypot(d.center().x - here.x, d.center().z - here.z);
                boolean proc = com.lanterna.space.ProceduralPlanets.byId(d.id()) != null;
                if (!proc) tropas.add(dd);
                else if (generated++ < 4) far = Math.max(far, dd);
            }
            java.util.Collections.sort(tropas);
            if (!tropas.isEmpty()) far = Math.max(far, tropas.get(Math.min(2, tropas.size() - 1)));
            zoom = Math.min(far * 1.15 / (Math.min(mapW, mapH) / 2.0), 6000);
            if (Autopilot.active() && Autopilot.target() != null) selected = Autopilot.target().id();
        }

        search = new net.minecraft.client.gui.components.EditBox(font, 12, 12, LIST_W, 14,
                Component.translatable("starmap.lanterna.search"));
        search.setHint(com.lanterna.client.hud.Hud.fit(Component.translatable("starmap.lanterna.search"), LIST_W - 12).copy().withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        search.setMaxLength(40);
        search.setValue(query);
        search.setResponder(this::filtrar);
        addRenderableWidget(search);
        filtrar(query);

        int by = height - 28;
        goButton = addRenderableWidget(Button.builder(Component.translatable("starmap.lanterna.go"), b -> go())
                .bounds(infoX() + 8, INFO_Y + INFO_H - 28, INFO_W - 16, 20).build());
        stopButton = addRenderableWidget(Button.builder(Component.translatable("starmap.lanterna.stop"), b -> {
            Autopilot.stop(Component.translatable("autopilot.lanterna.cancelled"));
            onClose();
        }).bounds(width - 162, by - 24, 150, 20).build());
        addRenderableWidget(Button.builder(Component.literal("\u2715"), b -> onClose()).bounds(width - 24, 8, 16, 16).build());
        addRenderableWidget(Button.builder(Component.translatable("starmap.lanterna.filtros"), b -> mostrarFiltros = !mostrarFiltros)
                .bounds(12 + LIST_W + 4, 11, 50, 16).build());
        // 1.3.1: seguir um jogador: quando ele entrar no hiperespaço, você entra junto e sai atrás dele
        addRenderableWidget(Button.builder(rotuloSeguir(), b -> { proximoSeguir(); b.setMessage(rotuloSeguir()); })
                .bounds(width - 162, by, 150, 20).build());
        updateButtons();
    }

    /** 1.3.1: os outros jogadores online, para o botão "Seguir". */
    private static java.util.List<String> outrosJogadores() {
        var mc = Minecraft.getInstance();
        java.util.List<String> l = new java.util.ArrayList<>();
        if (mc.getConnection() == null || mc.player == null) return l;
        for (var i : mc.getConnection().getOnlinePlayers()) {
            String n = i.getProfile().getName();
            if (!n.equals(mc.player.getGameProfile().getName())) l.add(n);
        }
        java.util.Collections.sort(l, String.CASE_INSENSITIVE_ORDER);
        return l;
    }

    private static Component rotuloSeguir() {
        String s = com.lanterna.client.flight.HiperespacoCliente.seguindo;
        return s.isEmpty() ? Component.translatable("starmap.lanterna.seguir_ninguem") : Component.translatable("starmap.lanterna.seguir", s);
    }

    /** Cada clique passa para o próximo jogador; depois do último, para de seguir. */
    private static void proximoSeguir() {
        var l = outrosJogadores();
        String atual = com.lanterna.client.flight.HiperespacoCliente.seguindo;
        String prox = "";
        if (!l.isEmpty()) {
            int i = l.indexOf(atual);
            prox = i < 0 ? (atual.isEmpty() ? l.get(0) : "") : (i + 1 < l.size() ? l.get(i + 1) : "");
        }
        com.lanterna.client.flight.HiperespacoCliente.seguindo = prox;
        com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.space.Hiperespaco.Seguir(prox));
    }

    /** Normaliza para a busca: minúsculas e sem acento. */
    private static String norm(String s) {
        return java.text.Normalizer.normalize(s.toLowerCase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    /** Texto em que a busca procura: nome, tipo do planeta e a Tropa dona dele. */
    private static String chave(Destinations.Destination d) {
        StringBuilder sb = new StringBuilder(d.name().getString());
        var body = SpaceBodies.byId(d.id());
        if (body != null && body.procedural() != null) {
            String tipo = body.procedural().type().id;
            sb.append(' ').append(Component.translatable(body.procedural().type().nameKey()).getString())
              .append(' ').append(tipo).append(' ').append(TIPOS.getOrDefault(tipo, ""));
        }
        var lore = com.lanterna.lore.PlanetLore.byPlanet(d.id());
        if (lore != null) {
            String cor = lore.corps.id().getPath();
            sb.append(' ').append(Component.translatable("corps.lanterna." + cor).getString())
              .append(' ').append(cor).append(' ').append(CORES.getOrDefault(cor, "")).append(" tropa corps base");
        }
        return norm(sb.toString());
    }

    /** Palavras extras para a busca funcionar em português e inglês, qualquer que seja o idioma do jogo. */
    private static final java.util.Map<String, String> TIPOS = java.util.Map.of(
            "lush", "verdejante floresta verde", "desert", "desertico deserto areia", "ice", "gelado gelo neve icy frozen",
            "volcanic", "vulcanico vulcao lava", "ocean", "oceanico oceano agua mar water", "crystal", "cristalino cristal",
            "fungal", "fungico fungo cogumelo mushroom", "barren", "rochoso rocha pedra rocky");
    private static final java.util.Map<String, String> CORES = java.util.Map.of(
            "green", "verde vontade will", "yellow", "amarelo amarela medo fear", "red", "vermelho vermelha raiva rage",
            "blue", "azul esperanca hope", "orange", "laranja avareza avarice", "indigo", "indigo compaixao compassion",
            "violet", "violeta amor love", "black", "preto preta morte death", "white", "branco branca vida life");

    private void filtrar(String text) {
        query = text == null ? "" : text.trim();
        listScroll = 0;
        if (query.isEmpty()) {
            shown = new java.util.ArrayList<>(destinations);
            shown.removeIf(d -> !visivel(d));
            return;
        }
        String q = norm(query);
        List<Destinations.Destination> found = new java.util.ArrayList<>();
        for (var d : Destinations.all(SEARCH_SECTORS)) {
            boolean ok = true;
            String k = chave(d);
            for (String part : q.split("\\s+")) if (!k.contains(part)) { ok = false; break; }
            if (ok && visivel(d)) found.add(d);
        }
        Vec3 here = here();
        found.sort(Comparator.comparingDouble(d -> d.center().distanceTo(here) - d.radius()));
        shown = found;
    }

    private boolean bate(Destinations.Destination d) {
        if (query.isEmpty()) return true;
        for (var s2 : shown) if (s2.id().equals(d.id())) return true;
        return false;
    }

    /** Centraliza o mapa num destino (e aproxima se ele estiver fora da tela). */
    private void centralizar(Destinations.Destination d) {
        viewX = d.center().x;
        viewZ = d.center().z;
        double need = Math.max(d.radius() * 6, 600) / (Math.min(mapW, mapH) / 2.0);
        if (zoom > need * 4) zoom = need;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (search != null && search.isFocused()) {
            if ((key == 257 || key == 335) && !shown.isEmpty()) { // Enter: escolhe o primeiro resultado
                select(shown.get(0));
                centralizar(shown.get(0));
                return true;
            }
            if (key != 256 && search.keyPressed(key, scan, mods)) return true;
            if (key != 256) return true; // não deixa as teclas do jogo (J, E...) agirem enquanto digita
        }
        return super.keyPressed(key, scan, mods);
    }

    private static boolean naSala() {
        var p = Minecraft.getInstance().player;
        return p != null && p.level().dimension().equals(com.lanterna.naves.NaveInterior.DIM);
    }

    private Vec3 here() {
        return Minecraft.getInstance().player != null ? Destinations.spacePosition(Minecraft.getInstance().player) : Vec3.ZERO;
    }

    // ===================== Filtros =====================

    /** O que o mapa mostra (cada um liga e desliga; fica lembrado enquanto o jogo estiver aberto). */
    private enum Filtro {
        TROPAS(0x5CFF7A), LENDARIOS(0xFFD24A), EXPLORADOS(0x7FC8FF), OUTROS(0x8C96AA), SOIS(0xFFE070), BURACOS(0xFFB060);
        final int cor;
        Filtro(int cor) { this.cor = cor; }
        Component nome() { return Component.translatable("starmap.lanterna.filtro." + name().toLowerCase(java.util.Locale.ROOT)); }
    }
    private static final java.util.EnumSet<Filtro> ATIVOS = java.util.EnumSet.allOf(Filtro.class);
    private static final int CHIP_H = 11;

    private static Filtro categoria(Destinations.Destination d) {
        for (var b : com.lanterna.lendarios.PlanetasLendarios.CORPOS) if (b.id().equals(d.id())) return Filtro.LENDARIOS;
        if (com.lanterna.space.ProceduralPlanets.byId(d.id()) == null) return Filtro.TROPAS;
        return com.lanterna.client.mission.ClientLoreData.DATA.visitados().contains(d.id()) ? Filtro.EXPLORADOS : Filtro.OUTROS;
    }

    private static boolean visivel(Destinations.Destination d) { return ATIVOS.contains(categoria(d)); }

    /** Os botões de filtro: [x0, x1] de cada um, na fileira em cima do mapa. */
    private int[][] chips() {
        Filtro[] fs = Filtro.values();
        int[][] r = new int[fs.length][2];
        int x = 12;
        for (int i = 0; i < fs.length; i++) {
            int w = (int) Math.ceil(font.width(fs[i].nome()) * 0.75) + 14;
            r[i][0] = x; r[i][1] = x + w;
            x += w + 3;
        }
        return r;
    }

    private void renderChips(GuiGraphics g, int mouseX, int mouseY) {
        if (!mostrarFiltros) return;
        Filtro[] fs = Filtro.values();
        int[][] r = chips();
        int y = 31 + (query.isEmpty() ? 0 : resultadosH());
        for (int i = 0; i < fs.length; i++) {
            boolean on = ATIVOS.contains(fs[i]);
            boolean hover = mouseX >= r[i][0] && mouseX < r[i][1] && mouseY >= y && mouseY < y + CHIP_H;
            g.fill(r[i][0], y, r[i][1], y + CHIP_H, on ? (hover ? 0xFF2A3348 : 0xFF1C2333) : (hover ? 0xFF161B26 : 0xFF0C0F16));
            int c = 0xFF000000 | fs[i].cor;
            if (fs[i] == Filtro.BURACOS) { disc(g, r[i][0] + 6, y + 5, 3, on ? c : 0xFF3A3A3A); disc(g, r[i][0] + 6, y + 5, 2, 0xFF000000); }
            else disc(g, r[i][0] + 6, y + 5, 3, on ? c : 0xFF3A3A3A);
            g.pose().pushPose();
            g.pose().translate(r[i][0] + 11, y + 2.5f, 0);
            g.pose().scale(0.75f, 0.75f, 1);
            g.drawString(font, fs[i].nome(), 0, 0, on ? 0xFFE8F0F8 : 0xFF5A6070, false);
            g.pose().popPose();
        }
    }

    private boolean clicouChip(double mx, double my) {
        if (!mostrarFiltros) return false;
        int y = 31 + (query.isEmpty() ? 0 : resultadosH());
        if (my < y || my >= y + CHIP_H) return false;
        Filtro[] fs = Filtro.values();
        int[][] r = chips();
        for (int i = 0; i < fs.length; i++) {
            if (mx >= r[i][0] && mx < r[i][1]) {
                if (!ATIVOS.remove(fs[i])) ATIVOS.add(fs[i]);
                filtrar(query);
                minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1f));
                return true;
            }
        }
        return false;
    }

    /** Sóis e buracos negros perto, se o filtro deixar. */
    private void renderPerigos(GuiGraphics g, int mouseX, int mouseY, java.util.List<int[]> labels) {
        if (!ATIVOS.contains(Filtro.SOIS) && !ATIVOS.contains(Filtro.BURACOS)) return;
        for (var p : com.lanterna.space.Perigos.near(here(), Destinations.MAP_SECTORS + 2)) {
            boolean sol = p.tipo() == com.lanterna.space.Perigos.Tipo.SOL;
            if (!ATIVOS.contains(sol ? Filtro.SOIS : Filtro.BURACOS)) continue;
            int x = sx(p.centro().x), y = sy(p.centro().z);
            if (x < mapX - 30 || x > mapX + mapW + 30 || y < mapY - 30 || y > mapY + mapH + 30) continue;
            int r = Math.max(3, (int) (p.raio() / zoom));
            int c = 0xFF000000 | p.cor();
            if (sol) {
                disc(g, x, y, r + 2, 0x55000000 | (p.cor() & 0xFFFFFF));
                disc(g, x, y, r, c);
            } else {
                ring(g, x, y, r + 2, c);
                disc(g, x, y, r, 0xFF000000);
            }
            boolean hover = Math.hypot(mouseX - x, mouseY - y) <= r + 4;
            String nome = p.nome();
            int w = (int) Math.ceil(font.width(nome) * 0.75);
            int tx = Mth.clamp(x - w / 2, mapX + 2, mapX + mapW - w - 2), ty = y + r + 3;
            int[] rect = {tx, ty, tx + w, ty + 8};
            boolean livre = true;
            for (int[] o : labels) if (rect[0] < o[2] && rect[2] > o[0] && rect[1] < o[3] && rect[3] > o[1]) { livre = false; break; }
            if (!livre && !hover) continue;
            labels.add(rect);
            g.pose().pushPose();
            g.pose().translate(tx, ty, 0);
            g.pose().scale(0.75f, 0.75f, 1);
            g.drawString(font, nome, 0, 0, hover ? 0xFFFFFFFF : c, true);
            g.pose().popPose();
        }
    }

    private void sortByDistance(Vec3 here) {
        destinations.sort(Comparator.comparingDouble(d -> d.center().distanceTo(here) - d.radius()));
    }

    private void updateButtons() {
        var player = Minecraft.getInstance().player;
        Destinations.Destination d = selected == null ? null : Destinations.byId(selected);
        boolean naNave = player != null && player.level().dimension().equals(com.lanterna.naves.NaveInterior.DIM);
        boolean pilotando = pilotandoNoEspaco();
        boolean montado = player != null && player.getVehicle() instanceof com.lanterna.naves.NaveEntity;
        // 1.0.3: dentro da nave, o mapa é o da nave: só o piloto, no espaço, manda saltar (o anel não entra)
        goButton.active = d != null && player != null && (naNave || (pilotando && !Destinations.isHere(player, d)) || (!montado && !Destinations.isHere(player, d)
                && ClientRingData.hasRing && ClientRingData.active));
        goButton.setMessage(Component.translatable(naNave ? "starmap.lanterna.go_ship" : montado ? (pilotando ? "starmap.lanterna.go_hiper" : "starmap.lanterna.so_piloto") : "starmap.lanterna.go"));
        stopButton.visible = Autopilot.active();
        goButton.visible = d != null;
    }

    /** Pilotando uma nave no espaço? */
    private static boolean pilotandoNoEspaco() {
        var p = Minecraft.getInstance().player;
        return p != null && p.getVehicle() instanceof com.lanterna.naves.NaveEntity n && n.getControllingPassenger() == p
                && p.level().dimension().equals(com.lanterna.space.SpaceBodies.SPACE);
    }

    private void go() {
        Destinations.Destination d = Destinations.byId(selected);
        var pl = Minecraft.getInstance().player;
        if (d != null && pl != null && pl.level().dimension().equals(com.lanterna.naves.NaveInterior.DIM)) {
            // Na sala da nave: a nave voa sozinha até lá
            com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.naves.NaveAutoPacket(d.id()));
            onClose();
            return;
        }
        if (d != null && pilotandoNoEspaco()) {
            // 1.0.3: pilotando a nave no espaço: a nave salta para o hiperespaço até perto do destino
            com.lanterna.network.ModNetwork.sendToServer(new com.lanterna.space.Hiperespaco.PedidoNave(d.id()));
            onClose();
            return;
        }
        Component error = Autopilot.start(d);
        if (error != null) {
            if (minecraft != null && minecraft.player != null) minecraft.player.displayClientMessage(error, true);
        }
        onClose();
    }

    // ===================== Desenho =====================

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        renderMap(g, mouseX, mouseY);
        renderChips(g, mouseX, mouseY);
        renderList(g, mouseX, mouseY);
        renderInfo(g);
        Component hint = Component.translatable("starmap.lanterna.hint");
        g.drawString(font, com.lanterna.client.hud.Hud.fit(hint, width - 190), 12, height - 14, 0x907A8499, false);
        updateButtons();
        super.render(g, mouseX, mouseY, partialTick);
    }

    /** 1.0.1: as naves do jogador (x, z em pares), pedidas ao abrir o mapa. */
    public static double[] naves = new double[0];

    /** Marca na borda do mapa um planeta de Tropa que está fora da tela (com o nome e a distância). */
    private void bordaPlaneta(GuiGraphics g, Destinations.Destination d, int x, int y, java.util.List<int[]> usados) {
        int cx = mapX + mapW / 2, cy = mapY + mapH / 2;
        double dx = x - cx, dy = y - cy;
        double k = Math.min((mapW / 2.0 - 8) / Math.max(1e-6, Math.abs(dx)), (mapH / 2.0 - 8) / Math.max(1e-6, Math.abs(dy)));
        int ex = cx + (int) (dx * k), ey = cy + (int) (dy * k);
        int cor = 0xFF000000 | d.color();
        disc(g, ex, ey, 3, cor);
        if (d.id().equals(selected)) ring(g, ex, ey, 6, 0xFFFFFFFF);
        Vec3 aqui = here();
        String txt = d.name().getString() + " " + FlightHud.formatDistance(Math.hypot(d.center().x - aqui.x, d.center().z - aqui.z));
        int w = (int) Math.ceil(font.width(txt) * 0.75);
        int tx = Mth.clamp(ex - w / 2, mapX + 2, mapX + mapW - w - 2);
        int ty = ey > cy ? ey - 12 : ey + 6;
        // sem encavalar com os nomes de outros planetas na borda: desce (ou sobe) até achar lugar
        int passo = ey > cy ? -9 : 9;
        boolean achou = false;
        for (int i = 0; i < 3; i++) {
            boolean livre = true;
            for (int[] o : usados) if (tx < o[2] && tx + w > o[0] && ty < o[3] && ty + 8 > o[1]) { livre = false; break; }
            if (livre) { achou = true; break; }
            ty += passo;
        }
        if (!achou) return;   // 2.11.0: sem lugar, fica só o ponto na borda (nada de nome solto no meio do mapa)
        usados.add(new int[]{tx, ty, tx + w, ty + 8});
        g.pose().pushPose();
        g.pose().translate(tx, ty, 0);
        g.pose().scale(0.75f, 0.75f, 1);
        g.drawString(font, txt, 0, 0, cor, true);
        g.pose().popPose();
    }

    private int sx(double x) { return mapX + mapW / 2 + (int) Math.round((x - viewX) / zoom); }
    private int sy(double z) { return mapY + mapH / 2 + (int) Math.round((z - viewZ) / zoom); }

    private void renderMap(GuiGraphics g, int mouseX, int mouseY) {
        g.enableScissor(mapX, mapY, mapX + mapW, mapY + mapH);

        // Grade
        double step = gridStep();
        double x0 = Math.floor((viewX - mapW / 2.0 * zoom) / step) * step;
        for (double x = x0; sx(x) < mapX + mapW; x += step) g.fill(sx(x), mapY, sx(x) + 1, mapY + mapH, 0x08FFFFFF);
        double z0 = Math.floor((viewZ - mapH / 2.0 * zoom) / step) * step;
        for (double z = z0; sy(z) < mapY + mapH; z += step) g.fill(mapX, sy(z), mapX + mapW, sy(z) + 1, 0x08FFFFFF);

        Vec3 here = here();
        Destinations.Destination sel = selected == null ? null : Destinations.byId(selected);

        // Rota até o destino escolhido
        if (sel != null) {
            int ax = sx(here.x), ay = sy(here.z), bx = sx(sel.center().x), by = sy(sel.center().z);
            int steps = Math.max(1, (int) Math.hypot(bx - ax, by - ay) / 4);
            int c = 0xFF000000 | ClientRingData.color;
            for (int i = 0; i < steps; i += 2) {
                int x = ax + (bx - ax) * i / steps, y = ay + (by - ay) * i / steps;
                g.fill(x, y, x + 2, y + 1, c);
            }
        }

        // Planetas (primeiro as bolinhas, depois os nomes que couberem sem encavalar)
        java.util.List<int[]> labels = new java.util.ArrayList<>();
        // os nomes do mapa não passam por baixo do painel do planeta nem dos resultados da busca
        if (selected != null) labels.add(new int[]{infoX() - 4, INFO_Y - 4, infoX() + INFO_W + 4, INFO_Y + INFO_H + 4});
        if (!query.isEmpty()) labels.add(new int[]{listX - 4, 26, listX + LIST_W + 4, 34 + resultadosH()});
        String hoverId = null;
        java.util.List<Destinations.Destination> desenhar = new java.util.ArrayList<>(destinations);
        desenhar.removeIf(d -> !visivel(d));
        if (!query.isEmpty()) for (var d : shown) if (desenhar.stream().noneMatch(o -> o.id().equals(d.id()))) desenhar.add(d);
        java.util.List<Destinations.Destination> fora = new java.util.ArrayList<>();
        for (var d : desenhar) {
            boolean match = bate(d);
            int x = sx(d.center().x), y = sy(d.center().z);
            if (x < mapX - 40 || x > mapX + mapW + 40 || y < mapY - 40 || y > mapY + mapH + 40) {
                // os planetas das Tropas aparecem sempre: fora da tela, um ponto na borda do mapa aponta para eles
                if (com.lanterna.space.ProceduralPlanets.byId(d.id()) == null) fora.add(d);
                continue;
            }
            int r = Math.max(3, (int) (d.radius() / zoom));
            int hv = d.id().hashCode();
            // 2.11.0: planeta em 3D, girando devagar, com o brilho da atmosfera
            com.lanterna.client.ui.EstiloOa.esfera(g, x, y, r, match ? d.color() : darken(d.color(), 0.35f), hv,
                    com.lanterna.client.ui.EstiloOa.tempo() * 0.04f + (hv & 15) / 16f, r >= 4);
            if (match && !query.isEmpty()) ring(g, x, y, r + 5, 0xAA000000 | ClientRingData.color);
            if (d.id().equals(selected)) {
                ring(g, x, y, r + 3, 0xFFFFFFFF);
                float pulso = (float) Math.sin(com.lanterna.client.ui.EstiloOa.tempo() * 3) * 1.5f;
                ring(g, x, y, r + 8 + (int) pulso, 0x99000000 | (com.lanterna.client.ui.EstiloOa.cor() & 0xFFFFFF));
            }
            if (Math.hypot(mouseX - x, mouseY - y) <= r + 3) {
                hoverId = d.id();
                if (!d.id().equals(selected)) ring(g, x, y, r + 3, 0x88FFFFFF);
            }
        }
        // os planetas das Tropas fora da tela primeiro (eles sempre aparecem), depois os nomes que couberem
        for (var d : fora) bordaPlaneta(g, d, sx(d.center().x), sy(d.center().z), labels);
        // Nomes: escolhido e o do mouse primeiro, depois os planetas das Tropas, depois os gerados
        final String[] hov2 = {hoverId};
        java.util.List<Destinations.Destination> order = new java.util.ArrayList<>(desenhar);
        order.removeIf(d -> !bate(d) && !d.id().equals(selected));
        order.removeIf(d -> !d.id().equals(selected) && !d.id().equals(hov2[0]) && com.lanterna.space.ProceduralPlanets.byId(d.id()) != null
                && d.radius() / zoom < 7 && query.isEmpty());
        final String hov = hoverId;
        order.sort(Comparator.comparingInt(d -> d.id().equals(selected) || d.id().equals(hov) ? 0
                : com.lanterna.space.ProceduralPlanets.byId(d.id()) == null ? 1 : 2));
        for (var d : order) {
            int x = sx(d.center().x), y = sy(d.center().z);
            int r = Math.max(2, (int) (d.radius() / zoom));
            Component name = d.name();
            int w = (int) Math.ceil(font.width(name) * 0.75);
            int lx = Mth.clamp(x - w / 2, mapX + 2, mapX + mapW - w - 2);
            int[] rect = {lx - 1, y + r + 2, lx + w + 1, y + r + 10};
            boolean important = d.id().equals(selected) || d.id().equals(hov);
            boolean free = true;
            for (int[] o : labels) {
                if (rect[0] < o[2] && rect[2] > o[0] && rect[1] < o[3] && rect[3] > o[1]) { free = false; break; }
            }
            if (!free && !important) continue;
            labels.add(rect);
            g.pose().pushPose();
            g.pose().translate(lx, y + r + 3, 0);
            g.pose().scale(0.75f, 0.75f, 1);
            g.drawString(font, name, 0, 0, important ? 0xFFFFFFFF : 0xFFB8C0D0, true);
            g.pose().popPose();
        }

        renderPerigos(g, mouseX, mouseY, labels);
        // 1.8.2: o Sentir do Arauto (as entidades e os outros Arautos, por 1 minuto)
        com.lanterna.client.entidades.SentirCliente.desenhar(g, font, x -> mapX + mapW / 2.0 + (x - viewX) / zoom, z -> mapY + mapH / 2.0 + (z - viewZ) / zoom,
                mapX, mapY, mapX + mapW, mapY + mapH, mouseX, mouseY);

        // 1.0.1: as suas naves, com um ícone
        for (int i = 0; i + 1 < naves.length; i += 2) {
            int nx = sx(naves[i]), ny = sy(naves[i + 1]);
            if (nx < mapX - 10 || nx > mapX + mapW + 10 || ny < mapY - 10 || ny > mapY + mapH + 10) continue;
            int c = 0xFF000000 | ClientRingData.color;
            // uma navezinha: corpo, asas e o brilho do motor
            g.fill(nx - 1, ny - 4, nx + 2, ny + 4, 0xFFE8F0F8);
            g.fill(nx - 4, ny + 1, nx + 5, ny + 3, 0xFFC8D4E0);
            g.fill(nx - 1, ny + 4, nx + 2, ny + 6, c);
            ring(g, nx, ny, 7, 0xAA000000 | (ClientRingData.color & 0xFFFFFF));
            g.drawString(font, Component.translatable("starmap.lanterna.sua_nave"), nx + 9, ny - 4, 0xFFE8F0F8, true);
        }

        // Você (dentro da sala da nave a posição não é a do espaço: não mostra)
        if (naSala()) { g.disableScissor(); return; }
        int px = sx(here.x), py = sy(here.z);
        // 0.52.3: a rota do piloto automático (tracejada, contornando planetas, sóis e buracos negros)
        var rota = Autopilot.rota();
        double ax = here.x, az = here.z;
        int cor = 0xCC000000 | (com.lanterna.client.ClientRingData.color & 0xFFFFFF);
        for (var w : rota) {
            double len = Math.hypot(w.x - ax, w.z - az) / zoom;
            int n = (int) Math.min(1500, len);
            for (int i = 0; i < n; i++) {
                if ((i / 4) % 2 == 1) continue;
                double t = i / (double) n;
                int x = sx(ax + (w.x - ax) * t), y = sy(az + (w.z - az) * t);
                g.fill(x, y, x + 2, y + 2, cor);
            }
            if (w != rota.get(rota.size() - 1)) g.fill(sx(w.x) - 2, sy(w.z) - 2, sx(w.x) + 3, sy(w.z) + 3, 0xFFFFFFFF);
            ax = w.x; az = w.z;
        }
        float yaw = minecraft != null && minecraft.player != null ? minecraft.player.getYRot() : 0;
        double fx = -Math.sin(Math.toRadians(yaw)), fz = Math.cos(Math.toRadians(yaw));
        for (int i = 0; i < 7; i++) {
            int x = px + (int) Math.round(fx * i), y = py + (int) Math.round(fz * i);
            g.fill(x - 1, y - 1, x + 1, y + 1, 0xFFFFFFFF);
        }
        g.fill(px - 2, py - 2, px + 3, py + 3, 0xFFFFFFFF);
        Component you = Component.translatable("starmap.lanterna.you");
        g.drawString(font, you, px - font.width(you) / 2, py - 12, 0xFFFFFFFF, true);

        g.disableScissor();

        // Escala
        String scale = FlightHud.formatDistance(step);
        g.fill(mapX + 12, mapY + mapH - 22, mapX + 12 + (int) (step / zoom), mapY + mapH - 21, 0x88FFFFFF);
        g.drawString(font, scale, mapX + 12, mapY + mapH - 32, 0x88FFFFFF, false);
    }

    private double gridStep() {
        double target = zoom * 60;
        double[] steps = {100, 250, 500, 1000, 2500, 5000, 10000, 25000, 50000, 100000};
        for (double s : steps) if (s >= target) return s;
        return 250000;
    }

    private static final int RES_ROW = 13, RES_MAX = 8;

    private int resultadosH() {
        return query.isEmpty() ? 0 : Math.max(1, Math.min(RES_MAX, shown.size())) * RES_ROW + 4;
    }

    /** 2.11.0: os resultados da busca aparecem embaixo da caixa (só enquanto se busca). */
    private void renderList(GuiGraphics g, int mouseX, int mouseY) {
        if (query.isEmpty()) return;
        int y = 30, h = resultadosH();
        com.lanterna.client.ui.EstiloOa.painel(g, listX, y, LIST_W, h, com.lanterna.client.ui.EstiloOa.cor(), 1f);
        if (shown.isEmpty()) {
            g.drawString(font, Component.translatable("starmap.lanterna.search_none"), listX + 6, y + 4, 0xFF8C96AA, false);
            return;
        }
        for (int i = 0; i < shown.size() && i < RES_MAX; i++) {
            var d = shown.get(i);
            int ry = y + 2 + i * RES_ROW;
            boolean hover = mouseX >= listX && mouseX < listX + LIST_W && mouseY >= ry && mouseY < ry + RES_ROW;
            if (hover || d.id().equals(selected)) g.fill(listX + 2, ry, listX + LIST_W - 2, ry + RES_ROW - 1, 0x26FFFFFF);
            com.lanterna.client.ui.EstiloOa.esfera(g, listX + 9, ry + 6, 4, d.color(), d.id().hashCode(), 0, false);
            g.drawString(font, com.lanterna.client.hud.Hud.fit(d.name(), LIST_W - 24), listX + 18, ry + 2, 0xFFE8F0F8, false);
        }
    }

    /** 2.11.0: o painel do planeta escolhido (nome, tipo, distância, viagem e o botão de voar). */
    private void renderInfo(GuiGraphics g) {
        Destinations.Destination d = selected == null ? null : Destinations.byId(selected);
        if (d == null) return;
        int x = infoX(), y = INFO_Y;
        com.lanterna.client.ui.EstiloOa.painel(g, x, y, INFO_W, INFO_H, d.color(), 1f);
        com.lanterna.client.ui.EstiloOa.esfera(g, x + 20, y + 20, 11, d.color(), d.id().hashCode(), com.lanterna.client.ui.EstiloOa.tempo() * 0.06f, true);
        g.drawString(font, com.lanterna.client.hud.Hud.fit(d.name().copy().withStyle(net.minecraft.ChatFormatting.BOLD), INFO_W - 44), x + 38, y + 10, 0xFF000000 | d.color(), false);
        g.drawString(font, com.lanterna.client.hud.Hud.fit(tipo(d), INFO_W - 44), x + 38, y + 22, 0xFFA8B8B0, false);
        var player = Minecraft.getInstance().player;
        Component info;
        if (naSala()) info = Component.translatable("starmap.lanterna.ship_dest");
        else if (player != null && Destinations.isHere(player, d)) info = Component.translatable("starmap.lanterna.here");
        else {
            double dist = Math.max(0, d.center().distanceTo(here()) - d.radius());
            info = Component.literal(FlightHud.formatDistance(dist) + " · ").append(Component.translatable("starmap.lanterna.eta", eta(dist, player)));
        }
        g.fill(x + 8, y + 40, x + INFO_W - 8, y + 41, 0x20FFFFFF);
        g.drawString(font, com.lanterna.client.hud.Hud.fit(info, INFO_W - 16), x + 8, y + 48, 0xFFE8F0F8, false);
        Component cat = categoria(d).nome();
        g.drawString(font, com.lanterna.client.hud.Hud.fit(cat, INFO_W - 16), x + 8, y + 60, 0xFF000000 | categoria(d).cor, false);
    }

    private static Component tipo(Destinations.Destination d) {
        var lore = com.lanterna.lore.PlanetLore.byPlanet(d.id());
        if (lore != null) return Component.translatable("corps.lanterna." + lore.corps.id().getPath());
        var body = SpaceBodies.byId(d.id());
        if (body != null && body.procedural() != null) return Component.translatable(body.procedural().type().nameKey());
        return categoria(d).nome();
    }

    /** Tempo estimado de viagem, em segundos. */
    private static int eta(double dist, net.minecraft.world.entity.player.Player player) {
        double seconds;
        // Hiperpropulsão: ~3 s para acelerar, ~1.700 blocos/s, ~2 s freando
        if (dist > 900) seconds = 5 + dist / 1700.0;
        else seconds = dist / 110.0;
        if (player != null && !player.level().dimension().equals(SpaceBodies.SPACE)) seconds += 12;
        return (int) Math.ceil(seconds + 6);
    }

    // ===================== Mouse =====================

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (button != 0) return false;
        if (clicouChip(mx, my)) return true;
        // painel do planeta: não arrasta o mapa
        if (selected != null && mx >= infoX() && mx < infoX() + INFO_W && my >= INFO_Y && my < INFO_Y + INFO_H) return true;
        // Resultados da busca
        if (!query.isEmpty() && mx >= listX && mx < listX + LIST_W && my >= 30 && my < 30 + resultadosH()) {
            int idx = (int) ((my - 32) / RES_ROW);
            if (idx >= 0 && idx < shown.size()) {
                select(shown.get(idx));
                centralizar(shown.get(idx));
            }
            setFocused(null);
            search.setFocused(false);
            return true;
        }
        // Mapa
        if (inMap(mx, my)) {
            java.util.List<Destinations.Destination> clicaveis = new java.util.ArrayList<>(destinations);
            clicaveis.removeIf(d -> !visivel(d));
            if (!query.isEmpty()) clicaveis.addAll(shown);
            for (var d : clicaveis) {
                int x = sx(d.center().x), y = sy(d.center().z);
                int r = Math.max(3, (int) (d.radius() / zoom));
                if (Math.hypot(mx - x, my - y) <= r + 4) {
                    select(d);
                    return true;
                }
            }
            dragging = true;
            setFocused(null);
            search.setFocused(false);
            return true;
        }
        return false;
    }

    private void select(Destinations.Destination d) {
        selected = d.id();
        if (minecraft != null) minecraft.getSoundManager().play(
                net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.4f));
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging) {
            viewX -= dx * zoom;
            viewZ -= dy * zoom;
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (inMap(mx, my)) {
            double wx = viewX + (mx - mapX - mapW / 2.0) * zoom, wz = viewZ + (my - mapY - mapH / 2.0) * zoom;
            zoom = Mth.clamp(zoom * (delta > 0 ? 0.8 : 1.25), 0.5, 6000);
            viewX = wx - (mx - mapX - mapW / 2.0) * zoom;
            viewZ = wz - (my - mapY - mapH / 2.0) * zoom;
            return true;
        }
        return super.mouseScrolled(mx, my, delta);
    }

    private boolean inMap(double mx, double my) {
        return mx >= mapX && mx < mapX + mapW && my >= mapY && my < mapY + mapH;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ===================== Desenho de círculos =====================

    private static void disc(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int dx = (int) Math.sqrt(r * r - dy * dy);
            g.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
        }
    }

    private static void ring(GuiGraphics g, int cx, int cy, int r, int color) {
        int n = Math.max(24, r * 6);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            int x = cx + (int) Math.round(Math.cos(a) * r), y = cy + (int) Math.round(Math.sin(a) * r);
            g.fill(x, y, x + 1, y + 1, color);
        }
    }

    private static int darken(int rgb, float k) {
        int r = (int) (((rgb >> 16) & 0xFF) * k), g = (int) (((rgb >> 8) & 0xFF) * k), b = (int) ((rgb & 0xFF) * k);
        return (r << 16) | (g << 8) | b;
    }

    private static double hash(int n) {
        n = (n << 13) ^ n;
        n = n * (n * n * 15731 + 789221) + 1376312589;
        return ((n & 0x7fffffff) / (double) 0x7fffffff);
    }
}
