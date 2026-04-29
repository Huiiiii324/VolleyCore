package dev.rimumuru.volleycore.support;

import com.sk89q.worldedit.bukkit.WorldEditPlugin;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

public final class WorldEditGateway {

    private WorldEditGateway() {
    }

    public static WorldEditPlugin plugin() {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("FastAsyncWorldEdit");
        if (!(plugin instanceof WorldEditPlugin)) {
            plugin = Bukkit.getPluginManager().getPlugin("WorldEdit");
        }
        return plugin instanceof WorldEditPlugin worldEditPlugin ? worldEditPlugin : null;
    }
}
