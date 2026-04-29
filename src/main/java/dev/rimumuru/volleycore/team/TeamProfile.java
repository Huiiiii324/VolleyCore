package dev.rimumuru.volleycore.team;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

public final class TeamProfile {

    private final TeamId id;
    private final String displayName;
    private final Set<UUID> members = new LinkedHashSet<>();
    private UUID captainId;

    public TeamProfile(TeamId id, String displayName, UUID captainId) {
        this.id = id;
        this.displayName = displayName;
        this.captainId = captainId;
        this.members.add(captainId);
    }

    public TeamId id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public UUID captainId() {
        return captainId;
    }

    public boolean isCaptain(Player player) {
        return player.getUniqueId().equals(captainId);
    }

    public boolean isMember(UUID playerId) {
        return members.contains(playerId);
    }

    public Set<UUID> members() {
        return Set.copyOf(members);
    }

    public void addMember(UUID playerId) {
        members.add(playerId);
    }

    public void removeMember(UUID playerId) {
        members.remove(playerId);
        if (captainId.equals(playerId)) {
            captainId = members.stream().findFirst().orElse(null);
        }
    }

    public void setCaptain(UUID playerId) {
        if (members.contains(playerId)) {
            captainId = playerId;
        }
    }

    public int onlineSize() {
        return (int) members.stream().map(Bukkit::getPlayer).filter(player -> player != null && player.isOnline()).count();
    }
}
