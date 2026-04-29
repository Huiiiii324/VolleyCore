package dev.rimumuru.volleycore.listener;

import dev.rimumuru.volleycore.VolleyCorePlugin;
import dev.rimumuru.volleycore.command.CoreRootCommand;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

public final class CommandFallbackListener implements Listener {

    private final VolleyCorePlugin plugin;
    private final CoreRootCommand rootCommand;

    public CommandFallbackListener(VolleyCorePlugin plugin, CoreRootCommand rootCommand) {
        this.plugin = plugin;
        this.rootCommand = rootCommand;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        String message = event.getMessage();
        if (message == null) {
            return;
        }
        String lowered = message.toLowerCase();
        if (!lowered.startsWith("/vc") && !lowered.startsWith("/volleycore")) {
            return;
        }
        String raw = message.startsWith("/") ? message.substring(1) : message;
        String[] split = raw.split("\\s+");
        if (split.length == 0) {
            return;
        }
        String label = split[0];
        String[] args = new String[Math.max(0, split.length - 1)];
        if (split.length > 1) {
            System.arraycopy(split, 1, args, 0, split.length - 1);
        }
        plugin.getLogger().info("Fallback command router handling " + message);
        event.setCancelled(true);
        rootCommand.onCommand(event.getPlayer(), plugin.getCommand("volleycore"), label, args);
    }
}
