package dev.fallen.payparty;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.*;

public class TopScreen extends Screen {
    public TopScreen() {
        super(Text.literal("Top Donators"));
    }

    @Override
    public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        String server = PayParty.server();
        List<Map.Entry<String, Double>> list = new ArrayList<>(Config.donors.getOrDefault(server, Map.of()).entrySet());
        list.sort(Map.Entry.<String, Double>comparingByValue().reversed());

        int cx = width / 2;
        int top = Math.max(4, height / 2 - 112);
        g.fill(cx - 112, top, cx + 112, top + 224, 0xFFD9A520);
        g.fill(cx - 110, top + 2, cx + 110, top + 222, 0xF0150F1F);
        Shows.text(g, "★ TOP DONATORS ★", cx, top + 8, 1.2f, 0xFFFFDD33);

        int[] order = {1, 0, 2};
        int[] heights = {40, 28, 20};
        int[] colors = {0xFFFFD633, 0xFFC8C8D0, 0xFFCD7F32};
        String[] labels = {"1ST", "2ND", "3RD"};
        for (int slot = 0; slot < 3; slot++) {
            int rank = order[slot];
            if (rank >= list.size()) continue;
            var e = list.get(rank);
            int x = cx - 66 + slot * 66;
            int base = top + 100;
            int h = heights[rank];
            g.fill(x - 24, base - h, x + 24, base, colors[rank]);
            Shows.head(g, e.getKey(), x - 10, base - h - 22, 20);
            Shows.text(g, labels[rank], x, base - h + 4, 1f, 0xFFFFFFFF);
            Shows.text(g, e.getKey(), x, base + 4, 0.7f, 0xFFFFFFFF);
            Shows.text(g, PayParty.money(e.getValue()), x, base + 13, 0.8f, 0xFF66FF77);
        }

        for (int i = 3; i < Math.min(10, list.size()); i++) {
            var e = list.get(i);
            int y = top + 124 + (i - 3) * 11;
            g.drawTextWithShadow(textRenderer, "#" + (i + 1), cx - 100, y, 0xFFAAAAAA);
            Shows.head(g, e.getKey(), cx - 80, y, 8);
            g.drawTextWithShadow(textRenderer, e.getKey(), cx - 68, y, 0xFFFFFFFF);
            String money = PayParty.money(e.getValue());
            g.drawTextWithShadow(textRenderer, money, cx + 100 - textRenderer.getWidth(money), y, 0xFF66FF77);
        }

        if (list.isEmpty()) Shows.text(g, "No payments yet", cx, top + 100, 1f, 0xFFAAAAAA);
        double total = list.stream().mapToDouble(Map.Entry::getValue).sum();
        Shows.text(g, "TOTAL RAISED: " + PayParty.money(total) + "  (" + Config.counts.getOrDefault(server, 0) + " payments)",
                cx, top + 207, 0.9f, 0xFFFFDD33);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
