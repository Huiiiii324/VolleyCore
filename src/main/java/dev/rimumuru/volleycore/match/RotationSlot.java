package dev.rimumuru.volleycore.match;

import java.util.List;

public enum RotationSlot {
    BACK_RIGHT,
    FRONT_RIGHT,
    FRONT_CENTER,
    FRONT_LEFT,
    BACK_LEFT,
    BACK_CENTER;

    public static List<RotationSlot> layoutFor(int playersPerTeam) {
        return switch (playersPerTeam) {
            case 1 -> List.of(FRONT_CENTER);
            case 2 -> List.of(BACK_RIGHT, FRONT_LEFT);
            case 3 -> List.of(BACK_RIGHT, FRONT_CENTER, BACK_LEFT);
            case 4 -> List.of(BACK_RIGHT, FRONT_RIGHT, FRONT_LEFT, BACK_LEFT);
            case 5 -> List.of(BACK_RIGHT, FRONT_RIGHT, FRONT_CENTER, FRONT_LEFT, BACK_LEFT);
            default -> List.of(BACK_RIGHT, FRONT_RIGHT, FRONT_CENTER, FRONT_LEFT, BACK_LEFT, BACK_CENTER);
        };
    }
}
