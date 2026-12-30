package deathreplay;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** config/deathreplay.json */
public final class Settings {
    public boolean auto = true, slowMotion = true;
    public int seconds = 10;

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("deathreplay.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    static Settings load() {
        try { if (Files.exists(FILE)) { Settings s = GSON.fromJson(Files.readString(FILE), Settings.class); if (s != null) { s.seconds = Math.clamp(s.seconds, 3, 30); return s; } } }
        catch (IOException | RuntimeException e) { DeathReplay.LOG.warn("Could not read {}", FILE, e); }
        return new Settings();
    }
    void save() { try { Files.writeString(FILE, GSON.toJson(this)); } catch (IOException e) { DeathReplay.LOG.warn("Could not write {}", FILE, e); } }
}
