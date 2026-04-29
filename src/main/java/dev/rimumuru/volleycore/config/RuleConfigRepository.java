package dev.rimumuru.volleycore.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;

public final class RuleConfigRepository {

    public record Rules(int maxTouches, int pointsWinBy, long hitDebounceMillis, double sideLeashBlocks) {}

    private final File file;

    public RuleConfigRepository(JavaPlugin plugin) {
        this.file = new File(plugin.getDataFolder(), "rules.yml");
    }

    public Rules load() {
        Rules defaults = new Rules(3, 2, 250L, 7.0);
        if (!file.exists()) {
            save(defaults);
            return defaults;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        return new Rules(
                yaml.getInt("rules.maxTouches", defaults.maxTouches()),
                yaml.getInt("rules.pointsWinBy", defaults.pointsWinBy()),
                yaml.getLong("rules.hitDebounceMillis", defaults.hitDebounceMillis()),
                yaml.getDouble("rules.sideLeashBlocks", defaults.sideLeashBlocks())
        );
    }

    public void save(Rules rules) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("rules.maxTouches", rules.maxTouches());
        yaml.set("rules.pointsWinBy", rules.pointsWinBy());
        yaml.set("rules.hitDebounceMillis", rules.hitDebounceMillis());
        yaml.set("rules.sideLeashBlocks", rules.sideLeashBlocks());
        try {
            yaml.save(file);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not save rules.yml", exception);
        }
    }
}
