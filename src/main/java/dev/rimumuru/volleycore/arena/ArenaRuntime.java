package dev.rimumuru.volleycore.arena;

import dev.rimumuru.volleycore.VolleyCorePlugin;
import dev.rimumuru.volleycore.match.MatchSession;
import dev.rimumuru.volleycore.match.TeamSide;
import dev.rimumuru.volleycore.team.TeamProfile;
import org.bukkit.Location;
import org.bukkit.entity.Player;

public final class ArenaRuntime {

    private static final int EMPTY_RESET_TICKS = 100;

    private final VolleyCorePlugin plugin;
    private final ArenaProfile profile;
    private final MatchSession matchSession;
    private TeamProfile redTeam;
    private TeamProfile blueTeam;
    private int emptyArenaTicks;

    public ArenaRuntime(VolleyCorePlugin plugin, ArenaProfile profile) {
        this.plugin = plugin;
        this.profile = profile;
        this.matchSession = new MatchSession(plugin, profile);
    }

    public ArenaProfile profile() {
        return profile;
    }

    public MatchSession matchSession() {
        return matchSession;
    }

    public boolean contains(Location location) {
        return profile.bounds().contains(location);
    }

    public boolean active() {
        return matchSession.active();
    }

    public TeamSide assignedSide(TeamProfile team) {
        if (team == null) {
            return TeamSide.NONE;
        }
        if (redTeam != null && redTeam.id().equals(team.id())) {
            return TeamSide.RED;
        }
        if (blueTeam != null && blueTeam.id().equals(team.id())) {
            return TeamSide.BLUE;
        }
        return TeamSide.NONE;
    }

    public TeamSide firstOpenSide() {
        if (redTeam == null) {
            return TeamSide.RED;
        }
        if (blueTeam == null) {
            return TeamSide.BLUE;
        }
        return TeamSide.NONE;
    }

    public boolean assignTeam(TeamProfile team, TeamSide side) {
        if (side == TeamSide.RED && redTeam == null) {
            redTeam = team;
            refreshCaptainReadyItem(side);
            return true;
        }
        if (side == TeamSide.BLUE && blueTeam == null) {
            blueTeam = team;
            refreshCaptainReadyItem(side);
            return true;
        }
        return false;
    }

    public void registerPlayer(Player player, TeamSide side) {
        if (matchSession.register(player, side)) {
            plugin.lineupView().open(player, this);
            refreshCaptainReadyItem(side);
        }
    }

    public void unregister(Player player) {
        TeamSide side = matchSession.sideOf(player);
        matchSession.unregister(player);
        matchSession.clearMatchItems(player);
        refreshCaptainReadyItem(side);
        if (!matchSession.hasRegisteredPlayers()) {
            resetArena();
        }
    }

    public void tick() {
        matchSession.tick();
        if (redTeam == null && blueTeam == null) {
            emptyArenaTicks = 0;
            return;
        }
        if (hasAssignedPlayersNearArena()) {
            emptyArenaTicks = 0;
            return;
        }
        emptyArenaTicks++;
        if (emptyArenaTicks >= EMPTY_RESET_TICKS) {
            resetArena();
        }
    }

    public void shutdown() {
        matchSession.shutdown();
        clearCaptainReadyItem(TeamSide.RED);
        clearCaptainReadyItem(TeamSide.BLUE);
    }

    public void spawnTrainingBall(Location location) {
        matchSession.spawnTrainingBall(location);
    }

    public boolean startSoloPractice(Player player, TeamSide botSide) {
        TeamSide playerSide = botSide.opposite();
        if (playerSide == TeamSide.NONE) {
            return false;
        }
        resetArena();
        redTeam = null;
        blueTeam = null;
        return matchSession.startSoloPractice(player, playerSide, botSide);
    }

    public void stopSoloPractice() {
        if (matchSession.practiceMode()) {
            resetArena();
            return;
        }
        matchSession.disablePracticeBot();
    }

    public TeamProfile team(TeamSide side) {
        return side == TeamSide.RED ? redTeam : side == TeamSide.BLUE ? blueTeam : null;
    }

    public boolean captainToggleReady(Player player) {
        TeamSide side = matchSession.sideOf(player);
        TeamProfile team = team(side);
        if (side == TeamSide.NONE || team == null || !team.isCaptain(player)) {
            return false;
        }
        if (!matchSession.sideLineupComplete(side)) {
            player.sendMessage("Assign every player to a slot first.");
            refreshCaptainReadyItem(side);
            return true;
        }
        boolean nextReady = !matchSession.sideReady(side);
        matchSession.setSideReady(side, nextReady);
        refreshCaptainReadyItem(side);
        player.sendMessage(nextReady ? plugin.message("ready-on") : plugin.message("ready-off"));
        matchSession.tryAutoStart();
        if (matchSession.active()) {
            clearCaptainReadyItem(TeamSide.RED);
            clearCaptainReadyItem(TeamSide.BLUE);
        }
        return true;
    }

    public void refreshCaptainReadyItem(TeamSide side) {
        TeamProfile team = team(side);
        if (team == null) {
            return;
        }
        Player captain = plugin.getServer().getPlayer(team.captainId());
        if (captain == null || !captain.isOnline()) {
            return;
        }
        if (matchSession.active()) {
            clearCaptainReadyTool(captain);
            return;
        }
        captain.getInventory().setItem(8, matchSession.captainReadyItem(side));
    }

    private void clearCaptainReadyItem(TeamSide side) {
        TeamProfile team = team(side);
        if (team == null) {
            return;
        }
        Player captain = plugin.getServer().getPlayer(team.captainId());
        if (captain != null) {
            clearCaptainReadyTool(captain);
        }
    }

    private void clearCaptainReadyTool(Player player) {
        if (player == null) {
            return;
        }
        for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
            if (matchSession.isCaptainReadyItem(player.getInventory().getItem(slot))) {
                player.getInventory().setItem(slot, null);
            }
        }
        if (matchSession.isCaptainReadyItem(player.getInventory().getItemInOffHand())) {
            player.getInventory().setItemInOffHand(null);
        }
    }

    private void resetArena() {
        emptyArenaTicks = 0;
        clearCaptainReadyItem(TeamSide.RED);
        clearCaptainReadyItem(TeamSide.BLUE);
        matchSession.resetForEmptyArena();
        redTeam = null;
        blueTeam = null;
    }

    private boolean hasAssignedPlayersNearArena() {
        return teamHasPlayersNearArena(redTeam) || teamHasPlayersNearArena(blueTeam);
    }

    private boolean teamHasPlayersNearArena(TeamProfile team) {
        if (team == null) {
            return false;
        }
        for (java.util.UUID memberId : team.members()) {
            Player player = plugin.getServer().getPlayer(memberId);
            if (player != null && player.isOnline() && profile.bounds().isWithinArenaEnvelope(player.getLocation(), 8.0)) {
                return true;
            }
        }
        return false;
    }
}
