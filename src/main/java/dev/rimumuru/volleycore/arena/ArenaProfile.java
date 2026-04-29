package dev.rimumuru.volleycore.arena;

public final class ArenaProfile {

    private final ArenaId id;
    private final String displayName;
    private final ArenaBounds bounds;
    private final int playersPerTeam;
    private final int pointsToWinSet;
    private final int setsToWinMatch;
    private final int maxSets;

    public ArenaProfile(ArenaId id, String displayName, ArenaBounds bounds, int playersPerTeam, int pointsToWinSet, int setsToWinMatch, int maxSets) {
        this.id = id;
        this.displayName = displayName;
        this.bounds = bounds;
        this.playersPerTeam = Math.max(1, Math.min(playersPerTeam, 6));
        this.pointsToWinSet = Math.max(5, Math.min(pointsToWinSet, 50));
        this.maxSets = Math.max(1, maxSets % 2 == 0 ? maxSets + 1 : maxSets);
        this.setsToWinMatch = Math.max(1, Math.min(setsToWinMatch, this.maxSets));
    }

    public ArenaId id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public ArenaBounds bounds() {
        return bounds;
    }

    public int playersPerTeam() {
        return playersPerTeam;
    }

    public int pointsToWinSet() {
        return pointsToWinSet;
    }

    public int setsToWinMatch() {
        return setsToWinMatch;
    }

    public int maxSets() {
        return maxSets;
    }
}
