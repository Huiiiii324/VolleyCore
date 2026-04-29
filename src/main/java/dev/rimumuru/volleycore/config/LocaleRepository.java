package dev.rimumuru.volleycore.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

public final class LocaleRepository {

    private final File file;

    public LocaleRepository(JavaPlugin plugin) {
        this.file = new File(plugin.getDataFolder(), "locale.yml");
    }

    public Map<String, String> load() {
        Map<String, String> defaults = defaults();
        if (!file.exists()) {
            save(defaults);
            return defaults;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        for (String key : defaults.keySet()) {
            defaults.put(key, yaml.getString("locale." + key, defaults.get(key)));
        }
        return defaults;
    }

    public void save(Map<String, String> locale) {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<String, String> entry : locale.entrySet()) {
            yaml.set("locale." + entry.getKey(), entry.getValue());
        }
        try {
            yaml.save(file);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not save locale.yml", exception);
        }
    }

    private Map<String, String> defaults() {
        Map<String, String> locale = new LinkedHashMap<>();
        locale.put("arena-created", "Arena {name} is ready.");
        locale.put("arena-saved", "Arena {name} saved.");
        locale.put("arena-missing", "Arena {name} does not exist.");
        locale.put("team-required", "Create or join a team before stepping onto an arena.");
        locale.put("captain-required", "Only the captain can register the team on a new arena side.");
        locale.put("ready-on", "You are marked ready.");
        locale.put("ready-off", "You are no longer ready.");
        locale.put("serve-prompt", "Right click the serve ball item to place the ball.");
        locale.put("cross-net", "Do not cross the net.");
        locale.put("run-far", "Do not run far away from the arena.");
        locale.put("wrong-side", "You cannot contact the ball on the other side.");
        locale.put("team-created", "Team {name} created.");
        locale.put("team-invite", "{player} invited you to join {team}. Use /vc team accept {team}.");
        locale.put("team-joined", "You joined {team}.");
        locale.put("match-live", "Match is live.");
        locale.put("point-red", "Red side scores.");
        locale.put("point-blue", "Blue side scores.");
        return locale;
    }
}
