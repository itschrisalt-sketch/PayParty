package dev.fallen.payparty;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.player.SkinTextures;
import org.joml.Matrix3x2fStack;

import java.util.*;

/** All on-screen effects. Everything is drawn from rectangles and text. */
public class Shows {
    enum Type { DROP, ROCKET, CRASH, ARCADE, WHEEL, VAULT }

    record Show(String name, double amount, Type type) {}

    private static class Toast {
        final String name;
        final double amount;
        final long start = System.currentTimeMillis();
        Toast(String name, double amount) { this.name = name; this.amount = amount; }
    }

    private static final Deque<Show> queue = new ArrayDeque<>();
    private static final List<Toast> toasts = new ArrayList<>();
    private static final Random random = new Random();
    private static final String[] HYPE = {"W DONO", "NO WAY", "LETS GOOO", "SHEEESH", "HUGE!", "INSANE!!", "GIGA W", "CRACKED", "MONEY!", "STONKS"};
    private static final int[] COLORS = {0xFFFF5555, 0xFFFFAA00, 0xFFFFFF55, 0xFF55FF55, 0xFF55FFFF, 0xFF5599FF, 0xFFFF55FF};

    private static Show current;
    private static long started;
    private static int cue;
    private static Type lastMega;

    static void add(String name, double amount, Type forced) {
        toasts.add(0, new Toast(name, amount));
        while (toasts.size() > 6) toasts.remove(toasts.size() - 1);
        PayParty.sound("entity.experience_orb.pickup", 1f);

        Type type = forced;
        if (type == null) {
            Config c = PayParty.config;
            if (amount >= c.megaAmount) {
                Type[] mega = {Type.ROCKET, Type.CRASH, Type.ARCADE, Type.WHEEL, Type.VAULT};
                do type = mega[random.nextInt(mega.length)]; while (type == lastMega);
                lastMega = type;
            } else if (amount >= c.rocketAmount) type = Type.ROCKET;
            else if (amount >= c.bigAmount) type = Type.DROP;
            else return;
        }
        if (queue.size() < 25) queue.add(new Show(name, amount, type));
    }

    static void skip() { current = null; }

    static void clear() {
        queue.clear();
        toasts.clear();
        current = null;
    }

    static SkinTextures skin(String name) {
        var handler = MinecraftClient.getInstance().getNetworkHandler();
        PlayerListEntry entry = handler == null ? null : handler.getPlayerListEntry(name);
        return entry != null ? entry.getSkinTextures()
                : DefaultSkinHelper.getSkinTextures(UUID.nameUUIDFromBytes(name.getBytes()));
    }

    static void head(DrawContext g, String name, int x, int y, int size) {
        PlayerSkinDrawer.draw(g, skin(name), x, y, size);
    }

    static void text(DrawContext g, String s, float x, float y, float scale, int color) {
        TextRenderer font = MinecraftClient.getInstance().textRenderer;
        Matrix3x2fStack m = g.getMatrices();
        m.pushMatrix();
        m.translate(x, y);
        m.scale(scale, scale);
        g.drawCenteredTextWithShadow(font, s, 0, 0, color);
        m.popMatrix();
    }

    private static void box(DrawContext g, float x, float y, int w, int h, int color) {
        g.fill((int) x, (int) y, (int) x + w, (int) y + h, color);
    }

    private static void disc(DrawContext g, int cx, int cy, int r, int color) {
        for (int y = -r; y <= r; y += 2) {
            int x = (int) Math.sqrt(r * r - y * y);
            g.fill(cx - x, cy + y, cx + x, cy + y + 2, color);
        }
    }

    private static float ease(float t) {
        t = Math.min(1f, Math.max(0f, t));
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }

    static void render(DrawContext g) {
        long now = System.currentTimeMillis();
        int w = g.getScaledWindowWidth();
        int h = g.getScaledWindowHeight();

        if (current == null && !queue.isEmpty()) {
            current = queue.poll();
            started = now;
            cue = 0;
        }
        if (current != null) {
            float t = (now - started) / 1000f;
            float length = switch (current.type) {
                case DROP -> 4f;
                case ROCKET -> 5f;
                case CRASH, ARCADE, WHEEL, VAULT -> 7f;
            };
            if (t > length) current = null;
            else {
                switch (current.type) {
                    case DROP -> drop(g, w, h, t);
                    case ROCKET -> rocket(g, w, h, t);
                    case CRASH -> crash(g, w, h, t);
                    case ARCADE -> arcade(g, w, h, t);
                    case WHEEL -> wheel(g, w, h, t);
                    case VAULT -> vault(g, w, h, t);
                }
                if (current.type != Type.DROP) hype(g, w, h, t);
            }
        }
        toasts(g, w, now);
    }

    /** Plays a sound once per step of the current show. */
    private static void cue(int step, String id, float pitch) {
        if (cue < step) {
            cue = step;
            PayParty.sound(id, pitch);
        }
    }

    private static void banner(DrawContext g, int w, float y, String title, int color) {
        text(g, "★ " + title + " ★", w / 2f, y, 1.4f, color);
        text(g, PayParty.money(current.amount), w / 2f, y + 17, 3f, 0xFFFFDD33);
        text(g, "from " + current.name, w / 2f, y + 46, 1.4f, 0xFFFFFFFF);
    }

    private static void rain(DrawContext g, int w, int h, float t, int count, int color) {
        for (int i = 0; i < count; i++) {
            float x = (i * 97 + 13) % w;
            float y = (i * 53 + t * (90 + i % 7 * 20)) % (h + 20) - 10;
            box(g, x, y, 1 + i % 2, 3 + i % 4, color);
        }
    }

    private static void drop(DrawContext g, int w, int h, float t) {
        cue(1, "entity.player.levelup", 1f);
        float y = -40 + ease(t / 0.8f) * (h * 0.22f + 40) + (float) Math.sin(t * 4) * 3;
        float x = w / 2f - 20;
        box(g, x, y, 40, 24, 0xFF2E8B3A);
        box(g, x + 3, y + 3, 34, 18, 0xFF55DD66);
        head(g, current.name, (int) x + 12, (int) y + 4, 16);
        banner(g, w, y + 30, "BIG DROP", 0xFF66FF77);
        rain(g, w, h, t, 40, 0xAA55DD66);
    }

    private static void rocket(DrawContext g, int w, int h, float t) {
        cue(1, "entity.firework_rocket.launch", 0.8f);
        g.fill(0, 0, w, h, 0x77050520);
        rain(g, w, h, t * 2, 90, 0xCCFFFFFF);
        float y = t < 3.8f ? h - ease(t / 1.2f) * (h * 0.8f) : h * 0.2f - (t - 3.8f) * h;
        int x = w / 2;
        box(g, x - 4, y - 14, 8, 6, 0xFFDD3333);
        box(g, x - 8, y - 8, 16, 6, 0xFFDD3333);
        box(g, x - 12, y - 2, 24, 30, 0xFFE8E8E8);
        box(g, x - 18, y + 18, 6, 14, 0xFFDD3333);
        box(g, x + 12, y + 18, 6, 14, 0xFFDD3333);
        head(g, current.name, x - 8, (int) y + 4, 16);
        box(g, x - 7, y + 28, 14, 6 + random.nextInt(8), 0xFFFF8800);
        box(g, x - 3, y + 28, 6, 4 + random.nextInt(6), 0xFFFFEE55);
        if (t > 1f) {
            cue(2, "entity.firework_rocket.large_blast", 1f);
            banner(g, w, h * 0.42f, "OUT OF THIS WORLD", 0xFF66DDFF);
        }
    }

    private static void crash(DrawContext g, int w, int h, float t) {
        if (t < 3.5f) {
            cue(1, "block.anvil.land", 0.6f);
            g.fill(0, 0, w, h, 0xF00A46B8);
            text(g, ":O", w / 2f, h * 0.18f, 5f, 0xFFFFFFFF);
            text(g, "Your wallet got too much money and needs a moment.", w / 2f, h * 0.45f, 1f, 0xFFFFFFFF);
            text(g, "Stop code: BALANCE_OVERFLOW", w / 2f, h * 0.55f, 1f, 0xFFCCDDFF);
            text(g, (int) Math.min(100, t * 34) + "% complete", w / 2f, h * 0.63f, 1f, 0xFFCCDDFF);
            text(g, "What broke: " + current.name + " broke the economy", w / 2f, h * 0.73f, 1f, 0xFFCCDDFF);
        } else {
            cue(2, "ui.toast.challenge_complete", 1f);
            g.fill(0, 0, w, h, 0xDD8A6A00);
            rain(g, w, h, t, 120, 0xFFFFDD55);
            text(g, "JUST KIDDING. YOU'RE RICH.", w / 2f, h * 0.28f, 2f, 0xFFFFEE55);
            head(g, current.name, w / 2 - 20, (int) (h * 0.45f), 40);
            text(g, current.name + " +" + PayParty.money(current.amount), w / 2f, h * 0.68f, 1.5f, 0xFFFFFFFF);
        }
    }

    private static void arcade(DrawContext g, int w, int h, float t) {
        cue(1, "block.note_block.pling", 0.8f);
        g.fill(0, 0, w, h, 0xE6050A1E);
        for (int y = 0; y < h; y += 3) g.fill(0, y, w, y + 1, 0x33000000);
        text(g, "NEW HIGH SCORE!", w / 2f, h * 0.08f, 2.5f, 0xFF66FF66);
        text(g, String.format("%,.0f", current.amount * ease(t / 4f)), w / 2f, h * 0.2f, 2f, 0xFFFFFFFF);
        int sway = (int) (Math.sin(t * 2) * 20);
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 7; col++) {
                if (t > 1 + ((row * 3 + col * 5) % 21) * 0.22f) continue;
                int x = w / 2 - 114 + col * 36 + sway;
                int y = (int) (h * 0.36f) + row * 18;
                int color = COLORS[row * 2];
                box(g, x, y + 2, 14, 6, color);
                box(g, x + 3, y, 8, 2, color);
                box(g, x, y + 8, 3, 3, color);
                box(g, x + 11, y + 8, 3, 3, color);
            }
        }
        int ship = w / 2 + (int) (Math.sin(t * 1.7) * 90);
        head(g, current.name, ship - 8, (int) (h * 0.8f), 16);
        for (int i = 0; i < 3; i++) box(g, ship - 1, h * 0.8f - ((t * 220 + i * 60) % (h * 0.45f)), 2, 6, 0xFFFFFF55);
        text(g, "PLAYER 1: " + current.name.toUpperCase(Locale.ROOT) + "   INSERT " + PayParty.money(current.amount),
                w / 2f, h * 0.92f, 1f, 0xFF66FF66);
        if (t > 4f) cue(2, "entity.player.levelup", 1.4f);
    }

    private static void wheel(DrawContext g, int w, int h, float t) {
        g.fill(0, 0, w, h, 0xC0180A33);
        int cx = w / 3;
        int cy = h / 2;
        int radius = (int) (Math.min(w, h) * 0.36f);
        float spin = ease(t / 4.5f) * 28f;
        for (int ring = 10; ring <= radius; ring += 7) {
            int dots = Math.max(8, ring * 6 / 7);
            for (int i = 0; i < dots; i++) {
                double angle = i * Math.PI * 2 / dots;
                int slice = (int) ((((angle - spin) / (Math.PI * 2) % 1) + 1) % 1 * 14);
                box(g, cx + (float) Math.cos(angle) * ring - 2, cy + (float) Math.sin(angle) * ring - 2, 5, 5,
                        COLORS[slice % COLORS.length]);
            }
        }
        disc(g, cx, cy, 8, 0xFFFFDD33);
        text(g, "▼", cx, cy - radius - 14, 2f, 0xFFFFFFFF);
        if (t < 4.5f) {
            int step = 1 + (int) (spin * 3);
            cue(step, "block.note_block.hat", 1.5f);
            text(g, "SPINNING...", w * 0.72f, cy - 8, 2f, 0xFFFFFFFF);
        } else {
            cue(1000, "ui.toast.challenge_complete", 1.1f);
            text(g, "$$$ JACKPOT", w * 0.72f, cy - 40, 2f, 0xFFFFDD33);
            head(g, current.name, (int) (w * 0.72f) - 16, cy - 16, 32);
            text(g, current.name + " WINS " + PayParty.money(current.amount), w * 0.72f, cy + 24, 1.2f, 0xFFFFFFFF);
        }
    }

    private static void vault(DrawContext g, int w, int h, float t) {
        boolean open = t > 3f;
        g.fill(0, 0, w, h, open ? 0xC0601018 : 0xC0101418);
        int cx = w / 2;
        int cy = h / 2 - 10;
        int radius = (int) (Math.min(w, h) * 0.24f);
        disc(g, cx, cy, radius + 6, 0xFF55606A);
        disc(g, cx, cy, radius, 0xFFAAB4BE);
        Matrix3x2fStack m = g.getMatrices();
        m.pushMatrix();
        m.translate(cx, cy);
        m.rotate(open ? 12f : (float) (Math.sin(t * 2.5) * 4));
        for (int i = 0; i < 3; i++) {
            g.fill(-radius * 2 / 3, -3, radius * 2 / 3, 3, 0xFF39424B);
            m.rotate((float) (Math.PI / 3));
        }
        m.popMatrix();
        head(g, current.name, cx + radius + 20, cy - 8, 16);
        if (!open) {
            cue(1 + (int) (t * 3), "block.note_block.hat", 0.7f);
            text(g, "BANK HEIST IN PROGRESS...", cx, h * 0.82f, 1.5f, 0xFFFFFFFF);
            return;
        }
        cue(100, "block.iron_door.open", 0.8f);
        for (int i = 0; i < 60; i++) {
            double angle = i * 2.4;
            float dist = ((t - 3) * (60 + i % 9 * 18)) % Math.max(w / 2, 1);
            box(g, cx + (float) Math.cos(angle) * dist, cy + (float) Math.sin(angle) * dist, 7, 4, 0xFF55DD66);
        }
        String stolen = PayParty.money(current.amount * ease((t - 3) / 2.5f));
        text(g, current.name + " STOLE " + stolen, cx, h * 0.8f, 2f, 0xFF66FF77);
        text(g, "FROM THE SERVER VAULT", cx, h * 0.89f, 1f, 0xFFFFFFFF);
    }

    private static void hype(DrawContext g, int w, int h, float t) {
        long seed = started / 7;
        for (int i = 0; i < 6; i++) {
            float local = t - i * 0.55f;
            if (local < 0) continue;
            int lap = (int) (local / 1.8f);
            Random r = new Random(seed + i * 31L + lap * 1009L);
            float x = r.nextBoolean() ? w * (0.06f + r.nextFloat() * 0.2f) : w * (0.72f + r.nextFloat() * 0.2f);
            float y = h * (0.15f + r.nextFloat() * 0.65f) - (local % 1.8f) * 14;
            Matrix3x2fStack m = g.getMatrices();
            m.pushMatrix();
            m.translate(x, y);
            m.rotate(r.nextFloat() * 0.5f - 0.25f);
            text(g, HYPE[r.nextInt(HYPE.length)], 0, 0, 1.2f, COLORS[r.nextInt(COLORS.length)]);
            m.popMatrix();
        }
    }

    private static void toasts(DrawContext g, int w, long now) {
        toasts.removeIf(toast -> now - toast.start > 6000);
        TextRenderer font = MinecraftClient.getInstance().textRenderer;
        for (int i = 0; i < toasts.size(); i++) {
            Toast toast = toasts.get(i);
            String money = "+" + PayParty.money(toast.amount);
            int width = 32 + Math.max(font.getWidth(toast.name), font.getWidth(money));
            float age = (now - toast.start) / 1000f;
            float slide = Math.min(ease(age / 0.3f), ease((6 - age) / 0.3f));
            int x = w - (int) (width * slide) - 2;
            int y = 4 + i * 26;
            g.fill(x, y, x + width, y + 24, 0xCC15101F);
            g.fill(x, y, x + 2, y + 24, toast.amount >= PayParty.config.bigAmount ? 0xFFFFAA00 : 0xFF55DD66);
            head(g, toast.name, x + 6, y + 4, 16);
            g.drawTextWithShadow(font, toast.name, x + 26, y + 3, 0xFFFFFFFF);
            g.drawTextWithShadow(font, money, x + 26, y + 13, 0xFF66FF77);
        }
    }
}
