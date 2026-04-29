package dev.rimumuru.volleycore.team;

public record TeamId(String value) {

    public TeamId {
        value = value.trim().toLowerCase();
        if (value.isBlank()) {
            throw new IllegalArgumentException("Team id cannot be blank.");
        }
    }
}
