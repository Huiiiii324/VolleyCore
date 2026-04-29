package dev.rimumuru.volleycore.arena;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ArenaRepository {

    private final File file;

    public ArenaRepository(JavaPlugin plugin) {
        this.file = new File(plugin.getDataFolder(), "arenas.yml");
    }

    public Map<ArenaId, ArenaProfile> load() {
        Map<ArenaId, ArenaProfile> arenas = new LinkedHashMap<>();
        if (!file.exists()) {
            return arenas;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = yaml.getConfigurationSection("arenas");
        if (section == null) {
            return arenas;
        }
        for (String key : section.getKeys(false)) {
            ConfigurationSection arenaSection = section.getConfigurationSection(key);
            if (arenaSection == null) {
                continue;
            }
            ArenaId id = new ArenaId(key);
            ArenaBounds bounds = new ArenaBounds(
                    arenaSection.getString("world", ""),
                    deserializeVector(arenaSection.getString("red.min")),
                    deserializeVector(arenaSection.getString("red.max")),
                    deserializeVector(arenaSection.getString("blue.min")),
                    deserializeVector(arenaSection.getString("blue.max")),
                    arenaSection.getDouble("ceilingY", 320.0),
                    NetAxis.valueOf(arenaSection.getString("netAxis", "X"))
            );
            ArenaProfile profile = new ArenaProfile(
                    id,
                    arenaSection.getString("displayName", key),
                    bounds,
                    arenaSection.getInt("playersPerTeam", 6),
                    arenaSection.getInt("pointsToWinSet", 21),
                    arenaSection.getInt("setsToWinMatch", 2),
                    arenaSection.getInt("maxSets", 3)
            );
            arenas.put(id, profile);
        }
        return arenas;
    }

    public void save(Map<ArenaId, ArenaProfile> arenas) {
        YamlConfiguration yaml = new YamlConfiguration();
        ConfigurationSection section = yaml.createSection("arenas");
        for (ArenaProfile profile : arenas.values()) {
            ConfigurationSection arena = section.createSection(profile.id().value());
            arena.set("displayName", profile.displayName());
            arena.set("world", profile.bounds().worldName());
            arena.set("red.min", serializeVector(profile.bounds().redMin()));
            arena.set("red.max", serializeVector(profile.bounds().redMax()));
            arena.set("blue.min", serializeVector(profile.bounds().blueMin()));
            arena.set("blue.max", serializeVector(profile.bounds().blueMax()));
            arena.set("ceilingY", profile.bounds().ceilingY());
            arena.set("netAxis", profile.bounds().netAxis().name());
            arena.set("playersPerTeam", profile.playersPerTeam());
            arena.set("pointsToWinSet", profile.pointsToWinSet());
            arena.set("setsToWinMatch", profile.setsToWinMatch());
            arena.set("maxSets", profile.maxSets());
        }
        try {
            yaml.save(file);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not save arenas.yml", exception);
        }
    }

    private static String serializeVector(Vector vector) {
        return vector.getX() + "," + vector.getY() + "," + vector.getZ();
    }

    private static Vector deserializeVector(String raw) {
        String[] split = raw.split(",");
        return new Vector(Double.parseDouble(split[0]), Double.parseDouble(split[1]), Double.parseDouble(split[2]));
    }
}
