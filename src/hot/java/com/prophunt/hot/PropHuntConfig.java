package com.prophunt.hot;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

public final class PropHuntConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public boolean consumeOriginalBlocks = true;
    public boolean restoreOriginalBlocksOnUnmorph = true;
    public boolean hideAllPrompts = false;
    public boolean hideWandWhileDisguised = true;
    public int maxSelectionBlocks = 4096;
    public boolean strictVanillaInteraction = true;
    public double ghostMaxDistance = 64.0;
    public float misclickPenalty = 0.0f;
    public boolean followYawWhenUnlocked = true;
    public boolean snapGridOnGhost = false;
    public boolean autoThirdPersonZoom = true;
    public boolean thirdPersonIgnoreWalls = false;
    public double thirdPersonZoomOffset = 0.0;
    public boolean itemToolsEnabled = false;

    public static Path configDir() {
        return FabricLoader.getInstance().getConfigDir().resolve("mc-prop-hunt");
    }

    public static Path configFile() {
        return configDir().resolve("config.json");
    }

    public static PropHuntConfig load() {
        try {
            Path file = configFile();
            if (Files.isRegularFile(file)) {
                String raw = Files.readString(file);
                PropHuntConfig loaded = GSON.fromJson(raw, PropHuntConfig.class);
                if (loaded != null) {
                    return loaded;
                }
            }
        } catch (Throwable t) {
            System.err.println("[PropHunt] Failed to load config: " + t.getMessage());
        }
        PropHuntConfig cfg = new PropHuntConfig();
        cfg.save();
        return cfg;
    }

    public void save() {
        try {
            Files.createDirectories(configDir());
            Files.writeString(configFile(), GSON.toJson(this));
        } catch (Throwable t) {
            System.err.println("[PropHunt] Failed to save config: " + t.getMessage());
        }
    }
}
