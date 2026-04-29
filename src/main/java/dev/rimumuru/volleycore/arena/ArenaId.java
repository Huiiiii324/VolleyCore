package dev.rimumuru.volleycore.arena;

public record ArenaId(String value) {

    public ArenaId {
        value = value.trim().toLowerCase();
        if (value.isBlank()) {
            throw new IllegalArgumentException("Arena id cannot be blank.");
        }
    }
}
