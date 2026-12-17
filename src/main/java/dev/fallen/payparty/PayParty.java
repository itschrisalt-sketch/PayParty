package dev.fallen.payparty;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public class PayParty implements ClientModInitializer {
    static Config config;
    private static boolean openTop;

    @Override
    public void onInitializeClient() {
        config = Config.load();
        Config.loadDonors();

        // GAME only: signed player chat is ignored so people can't fake payments.
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay && config.enabled) read(message.getString());
        });

        HudElementRegistry.addLast(Identifier.of("payparty", "shows"), (context, tick) -> Shows.render(context));

        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("payparty", "main"));
        KeyBinding top = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.payparty.top", GLFW.GLFW_KEY_J, category));
        KeyBinding skip = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.payparty.skip", GLFW.GLFW_KEY_K, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (top.wasPressed()) openTop = true;
            while (skip.wasPressed()) Shows.skip();
            if (openTop) {
                openTop = false;
                client.setScreen(new TopScreen());
            }
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
                literal("payparty")
                        .then(literal("test").then(argument("amount", StringArgumentType.word()).executes(c -> {
                            double amount = parse(StringArgumentType.getString(c, "amount"));
                            if (amount <= 0) c.getSource().sendError(Text.literal("Try 5000, 2M or 1B"));
                            else Shows.add(MinecraftClient.getInstance().getSession().getUsername(), amount, null);
                            return 1;
                        })))
                        .then(literal("show").then(argument("name", StringArgumentType.word()).executes(c -> {
                            String name = StringArgumentType.getString(c, "name").toUpperCase(Locale.ROOT);
                            try {
                                Shows.add("Steve", 1_000_000_000, Shows.Type.valueOf(name));
                            } catch (IllegalArgumentException e) {
                                c.getSource().sendError(Text.literal("drop, rocket, crash, arcade, wheel or vault"));
                            }
                            return 1;
                        })))
                        .then(literal("top").executes(c -> { openTop = true; return 1; }))
                        .then(literal("clear").executes(c -> { Shows.clear(); return 1; }))
                        .then(literal("reset").executes(c -> {
                            Config.donors.remove(server());
                            Config.counts.remove(server());
                            Config.saveDonors();
                            c.getSource().sendFeedback(Text.literal("Leaderboard reset for this server."));
                            return 1;
                        }))
                        .then(literal("reload").executes(c -> {
                            config = Config.load();
                            c.getSource().sendFeedback(Text.literal("PayParty config reloaded."));
                            return 1;
                        }))
        ));
    }

    private static void read(String raw) {
        String line = raw.replaceAll("§.", "").trim();
        for (String regex : config.patterns) {
            try {
                Matcher m = Pattern.compile(regex).matcher(line);
                if (!m.find()) continue;
                double amount = parse(m.group("amount"));
                String[] words = m.group("name").trim().split("\\s+"); // drops rank prefixes
                String name = words[words.length - 1].replaceAll("^~", "");
                if (amount <= 0 || name.isEmpty()) return;
                Config.donors.computeIfAbsent(server(), k -> new LinkedHashMap<>()).merge(name, amount, Double::sum);
                Config.counts.merge(server(), 1, Integer::sum);
                Config.saveDonors();
                Shows.add(name, amount, null);
                return;
            } catch (RuntimeException e) {
                System.err.println("[PayParty] Bad pattern " + regex + ": " + e.getMessage());
            }
        }
    }

    static String server() {
        var entry = MinecraftClient.getInstance().getCurrentServerEntry();
        return entry == null ? "singleplayer" : entry.address.toLowerCase(Locale.ROOT);
    }

    static double parse(String text) {
        String s = text.toLowerCase(Locale.ROOT)
                .replace("thousand", "k").replace("million", "m").replace("billion", "b").replace("trillion", "t")
                .replace("coins", "").replace("dollars", "").replaceAll("[$€£₱\\s]", "");
        double multiplier = 1;
        if (s.endsWith("k")) multiplier = 1e3;
        else if (s.endsWith("m")) multiplier = 1e6;
        else if (s.endsWith("b")) multiplier = 1e9;
        else if (s.endsWith("t")) multiplier = 1e12;
        if (multiplier > 1) s = s.substring(0, s.length() - 1);
        // handles both 1,000.50 and 1.000,50
        if (s.matches("\\d{1,3}(\\.\\d{3})+(,\\d+)?") && multiplier == 1) s = s.replace(".", "").replace(',', '.');
        else if (s.matches("\\d+,\\d{1,2}")) s = s.replace(',', '.');
        else s = s.replace(",", "");
        try {
            return Double.parseDouble(s) * multiplier;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    static String money(double v) {
        String[] suffix = {"", "K", "M", "B", "T"};
        int i = 0;
        while (v >= 1000 && i < suffix.length - 1) {
            v /= 1000;
            i++;
        }
        String n = String.format(Locale.US, "%.2f", v).replaceAll("\\.?0+$", "");
        return "$" + n + suffix[i];
    }

    static void sound(String id, float pitch) {
        if (!config.sounds) return;
        MinecraftClient.getInstance().getSoundManager()
                .play(PositionedSoundInstance.ui(SoundEvent.of(Identifier.ofVanilla(id)), pitch, config.volume));
    }
}
