package com.lanterna.client.hall;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;

import java.util.ArrayList;
import java.util.List;

/** 1.0.3: abre o livro com a lenda de um herói do Hall (as páginas vêm do idioma do jogo: hall.lanterna.livro.LIVRO.N). */
public final class LendaTela {
    public static void abrir(String livro) {
        List<FormattedText> paginas = new ArrayList<>();
        for (int i = 1; i <= 30; i++) {
            String k = "hall.lanterna.livro." + livro + "." + i;
            if (!I18n.exists(k)) break;
            paginas.add(Component.translatable(k));
        }
        if (paginas.isEmpty()) return;
        Minecraft.getInstance().setScreen(new BookViewScreen(new BookViewScreen.BookAccess() {
            @Override public int getPageCount() { return paginas.size(); }
            @Override public FormattedText getPageRaw(int i) { return paginas.get(i); }
        }));
    }

    private LendaTela() {}
}
