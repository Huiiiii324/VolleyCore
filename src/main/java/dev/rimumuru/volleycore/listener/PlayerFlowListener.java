package dev.rimumuru.volleycore.listener;

import dev.rimumuru.volleycore.VolleyCorePlugin;
import dev.rimumuru.volleycore.arena.ArenaRuntime;
import dev.rimumuru.volleycore.match.TeamSide;
import dev.rimumuru.volleycore.team.TeamProfile;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class PlayerFlowListener implements Listener {

    private final VolleyCorePlugin plugin;

    public PlayerFlowListener(VolleyCorePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        Location to = event.getTo();
        if (to == null) {
            return;
        }
        for (ArenaRuntime runtime : plugin.arenaRuntimes().values()) {
            TeamSide playingSide = runtime.matchSession().sideOf(player);
            if (runtime.active() && playingSide != TeamSide.NONE) {
                enforceActiveBoundary(event, runtime, playingSide, to);
                return;
            }
            if (!runtime.contains(to)) {
                continue;
            }
            if (runtime.active() && runtime.matchSession().sideOf(player) == TeamSide.NONE) {
                eject(event, runtime, ChatColor.RED + plugin.message("team-required"));
                return;
            }
            TeamProfile team = plugin.teamRegistry().teamOf(player);
            if (team == null) {
                eject(event, runtime, ChatColor.RED + plugin.message("team-required"));
                return;
            }
            TeamSide assigned = runtime.assignedSide(team);
            if (assigned == TeamSide.NONE) {
                if (!team.isCaptain(player)) {
                    eject(event, runtime, ChatColor.RED + plugin.message("captain-required"));
                    return;
                }
                TeamSide openSide = runtime.firstOpenSide();
                if (openSide == TeamSide.NONE || team.onlineSize() != runtime.profile().playersPerTeam()) {
                    eject(event, runtime, ChatColor.RED + "This arena is not ready for your team yet.");
                    return;
                }
                runtime.assignTeam(team, openSide);
                team.members().forEach(memberId -> {
                    Player teammate = plugin.getServer().getPlayer(memberId);
                    if (teammate != null) {
                        runtime.registerPlayer(teammate, openSide);
                    }
                });
                return;
            }
            if (runtime.matchSession().sideOf(player) == TeamSide.NONE) {
                runtime.registerPlayer(player, assigned);
            }
            Location assignedLocation = runtime.matchSession().assignedLocation(player);
            if (runtime.profile().bounds().isPastNet(to, assigned)) {
                player.teleport(assignedLocation);
                player.sendMessage(ChatColor.RED + plugin.message("cross-net"));
                return;
            }
            if (runtime.active()) {
                double rearAllowance = runtime.matchSession().canUseServeCorridor(player) ? 5.0 : 0.0;
                if (!runtime.profile().bounds().isInsideSideZone(to, assigned, plugin.rules().sideLeashBlocks(), rearAllowance)) {
                    player.teleport(assignedLocation);
                    player.sendMessage(ChatColor.RED + plugin.message("run-far"));
                }
            }
            return;
        }
    }

    private void enforceActiveBoundary(PlayerMoveEvent event, ArenaRuntime runtime, TeamSide side, Location to) {
        Player player = event.getPlayer();
        Location assignedLocation = runtime.matchSession().assignedLocation(player);
        if (runtime.profile().bounds().isPastNet(to, side)) {
            event.setTo(assignedLocation);
            player.sendMessage(ChatColor.RED + plugin.message("cross-net"));
            return;
        }
        double rearAllowance = runtime.matchSession().canUseServeCorridor(player) ? 5.0 : 0.0;
        if (!runtime.profile().bounds().isInsideSideZone(to, side, plugin.rules().sideLeashBlocks(), rearAllowance)) {
            event.setTo(assignedLocation);
            player.sendMessage(ChatColor.RED + plugin.message("run-far"));
        }
    }

    private void eject(PlayerMoveEvent event, ArenaRuntime runtime, String message) {
        Location target = runtime.profile().bounds().ejectLocation(event.getTo(), 8.0);
        event.setTo(target);
        event.getPlayer().sendMessage(message);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.inputTracker().clear(event.getPlayer().getUniqueId());
        for (ArenaRuntime runtime : plugin.arenaRuntimes().values()) {
            runtime.unregister(event.getPlayer());
        }
    }
}
