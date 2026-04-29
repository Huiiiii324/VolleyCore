package dev.rimumuru.volleycore.ball;

import org.bukkit.Location;

public record BallContact(
        Location ballLocation,
        double distance,
        double lateralOffset,
        double verticalOffset,
        double quality,
        ContactSector sector
) {

    public static BallContact bot(Location ballLocation, double quality) {
        return new BallContact(ballLocation.clone(), 0.0, 0.0, 0.0, quality, ContactSector.CENTER);
    }

    public String curveLabel() {
        return switch (sector) {
            case LEFT -> "curve left";
            case RIGHT -> "curve right";
            case TOP -> "top spin";
            case BOTTOM -> "back spin";
            case CENTER -> "clean";
        };
    }
}
