package dev.rimumuru.volleycore.match;

public enum TeamSide {
    RED,
    BLUE,
    NONE;

    public TeamSide opposite() {
        return switch (this) {
            case RED -> BLUE;
            case BLUE -> RED;
            default -> NONE;
        };
    }
}
