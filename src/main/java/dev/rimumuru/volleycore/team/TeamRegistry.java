package dev.rimumuru.volleycore.team;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class TeamRegistry {

    private final File storageFile;
    private final Map<TeamId, TeamProfile> teams = new HashMap<>();
    private final Map<UUID, TeamId> membership = new HashMap<>();
    private final Map<UUID, Set<TeamId>> invites = new HashMap<>();

    public TeamRegistry(File storageFile) {
        this.storageFile = storageFile;
        load();
    }

    public TeamProfile createTeam(Player captain, String name) {
        TeamId id = new TeamId(name);
        TeamProfile team = new TeamProfile(id, name, captain.getUniqueId());
        teams.put(id, team);
        membership.put(captain.getUniqueId(), id);
        save();
        return team;
    }

    public boolean teamExists(String name) {
        return teams.containsKey(new TeamId(name));
    }

    public TeamProfile teamOf(Player player) {
        TeamId id = membership.get(player.getUniqueId());
        TeamProfile mapped = id == null ? null : teams.get(id);
        if (mapped != null && mapped.isMember(player.getUniqueId())) {
            return mapped;
        }
        membership.remove(player.getUniqueId());
        for (TeamProfile team : teams.values()) {
            if (team.isMember(player.getUniqueId())) {
                membership.put(player.getUniqueId(), team.id());
                return team;
            }
        }
        return null;
    }

    public TeamProfile get(String name) {
        return teams.get(new TeamId(name));
    }

    public void invite(TeamProfile team, Player target) {
        invites.computeIfAbsent(target.getUniqueId(), ignored -> new HashSet<>()).add(team.id());
    }

    public boolean accept(Player player, String teamName) {
        TeamId id = new TeamId(teamName);
        if (membership.containsKey(player.getUniqueId())) {
            return false;
        }
        if (!invites.getOrDefault(player.getUniqueId(), Set.of()).contains(id)) {
            return false;
        }
        TeamProfile team = teams.get(id);
        if (team == null) {
            return false;
        }
        team.addMember(player.getUniqueId());
        membership.put(player.getUniqueId(), id);
        invites.get(player.getUniqueId()).remove(id);
        save();
        return true;
    }

    public boolean leave(Player player) {
        TeamProfile team = teamOf(player);
        if (team == null) {
            return false;
        }
        team.removeMember(player.getUniqueId());
        membership.remove(player.getUniqueId());
        if (team.members().isEmpty()) {
            teams.remove(team.id());
        }
        save();
        return true;
    }

    public boolean disband(Player player) {
        TeamProfile team = teamOf(player);
        return disband(player, team);
    }

    public boolean disband(Player player, String teamName) {
        return disband(player, teams.get(new TeamId(teamName)));
    }

    private boolean disband(Player player, TeamProfile team) {
        if (team == null || !team.isCaptain(player)) {
            return false;
        }
        for (UUID member : team.members()) {
            membership.remove(member);
        }
        teams.remove(team.id());
        save();
        return true;
    }

    public boolean transferCaptain(Player captain, Player target) {
        TeamProfile team = teamOf(captain);
        if (team == null || !team.isCaptain(captain) || !team.isMember(target.getUniqueId())) {
            return false;
        }
        team.setCaptain(target.getUniqueId());
        save();
        return true;
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (TeamProfile team : teams.values()) {
            String base = "teams." + team.id().value();
            yaml.set(base + ".displayName", team.displayName());
            yaml.set(base + ".captain", team.captainId() == null ? null : team.captainId().toString());
            List<String> members = new ArrayList<>();
            for (UUID member : team.members()) {
                members.add(member.toString());
            }
            yaml.set(base + ".members", members);
        }
        try {
            yaml.save(storageFile);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not save teams.yml", exception);
        }
    }

    private void load() {
        if (!storageFile.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(storageFile);
        if (!yaml.isConfigurationSection("teams")) {
            return;
        }
        for (String rawId : yaml.getConfigurationSection("teams").getKeys(false)) {
            String base = "teams." + rawId;
            String captainRaw = yaml.getString(base + ".captain");
            if (captainRaw == null || captainRaw.isBlank()) {
                continue;
            }
            UUID captainId;
            try {
                captainId = UUID.fromString(captainRaw);
            } catch (IllegalArgumentException ignored) {
                continue;
            }
            TeamId id = new TeamId(rawId);
            TeamProfile team = new TeamProfile(id, yaml.getString(base + ".displayName", rawId), captainId);
            for (String memberRaw : yaml.getStringList(base + ".members")) {
                try {
                    team.addMember(UUID.fromString(memberRaw));
                } catch (IllegalArgumentException ignored) {
                    // Skip broken entries instead of losing the whole team file.
                }
            }
            teams.put(id, team);
            for (UUID member : team.members()) {
                membership.put(member, id);
            }
        }
    }
}
