package dev.fallen.payparty;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Path DIR = FabricLoader.getInstance().getConfigDir();
    private static final Path FILE = DIR.resolve("payparty.json");
    private static final Path DONORS = DIR.resolve("payparty-donors.json");

    private static final String AMT = "(?<amount>(?:[$€£₱]\\s?)?\\d[\\d,.]*(?:\\s?(?:thousand|million|billion|trillion|[KkMmBbTt])\\b)?(?:\\s?(?:[$€£₱]|coins|dollars))?)";
    private static final String TAG = "(?:\\[[^\\]]{1,20}\\]\\s*)?";

    public boolean enabled = true;
    public boolean sounds = true;
    public float volume = 0.7f;
    /** Below bigAmount only the small corner popup shows. */
    public double bigAmount = 1_000_000;
    public double rocketAmount = 100_000_000;
    /** At or above this, a random mega show plays. */
    public double megaAmount = 500_000_000;
    /** Java regex. Each needs the groups (?<amount>...) and (?<name>...). */
    public List<String> patterns = new ArrayList<>(List.of(
            // CMI
            "^" + TAG + "You got " + AMT + " from (?<name>.+?)(?:\\.?\\s*Balance:.*?)?[.!]?$",
            // EssentialsX
            "^" + TAG + AMT + " has been received from (?<name>.+?)\\.?$",
            // Others
            "^" + TAG + "You(?: have|'ve)? (?:just )?received " + AMT + " from (?<name>.+?)[.!]?$",
            "^" + TAG + "(?<name>[~.*]?\\w{1,16}) (?:has )?(?:paid|sent) you " + AMT + "[.!]?$"
    ));

    /** server -> player -> total */
    static Map<String, Map<String, Double>> donors = new LinkedHashMap<>();
    static Map<String, Integer> counts = new LinkedHashMap<>();

    static class DonorFile {
        Map<String, Map<String, Double>> donors;
        Map<String, Integer> counts;
    }

    static Config load() {
        Config c = new Config();
        try {
            if (Files.exists(FILE)) {
                Config read = GSON.fromJson(Files.readString(FILE), Config.class);
                if (read != null) c = read;
            }
            Files.writeString(FILE, GSON.toJson(c));
        } catch (Exception e) {
            System.err.println("[PayParty] Bad config, using defaults: " + e.getMessage());
        }
        return c;
    }

    static void loadDonors() {
        try {
            if (!Files.exists(DONORS)) return;
            DonorFile f = GSON.fromJson(Files.readString(DONORS), DonorFile.class);
            if (f != null && f.donors != null) donors = f.donors;
            if (f != null && f.counts != null) counts = f.counts;
        } catch (Exception e) {
            System.err.println("[PayParty] Could not read donors: " + e.getMessage());
        }
    }

    static void saveDonors() {
        DonorFile f = new DonorFile();
        f.donors = donors;
        f.counts = counts;
        try {
            Files.writeString(DONORS, GSON.toJson(f));
        } catch (IOException e) {
            System.err.println("[PayParty] Could not save donors: " + e.getMessage());
        }
    }
}
