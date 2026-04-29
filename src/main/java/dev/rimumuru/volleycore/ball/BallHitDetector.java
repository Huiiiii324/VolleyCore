package dev.rimumuru.volleycore.ball;

import dev.rimumuru.volleycore.VolleyCorePlugin;
import dev.rimumuru.volleycore.config.GameplayConfigRepository;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.Optional;

public final class BallHitDetector {

    private final VolleyCorePlugin plugin;

    public BallHitDetector(VolleyCorePlugin plugin) {
        this.plugin = plugin;
    }

    public boolean canHit(Player player, ArenaBall ball) {
        return contact(player, ball).isPresent();
    }

    public Optional<BallContact> contact(Player player, ArenaBall ball) {
        GameplayConfigRepository.Gameplay gameplay = plugin.gameplay();
        Location eye = player.getEyeLocation();
        Vector toBall = ball.location().toVector().subtract(eye.toVector());
        double distance = toBall.length();
        double maxDistance = gameplay.hitRange() + gameplay.contactForgiveness();
        if (distance > maxDistance) {
            return Optional.empty();
        }
        Vector direction = eye.getDirection().normalize();
        double forwardDistance = toBall.dot(direction);
        if (forwardDistance < -0.15) {
            return Optional.empty();
        }
        double perpendicularSquared = Math.max(0.0, distance * distance - forwardDistance * forwardDistance);
        double lateralDistance = Math.sqrt(perpendicularSquared);
        double virtualRadius = Math.max(0.35, gameplay.hitRadius() + gameplay.ballScale() * 0.20);
        double allowedRadius = virtualRadius + gameplay.contactForgiveness();
        double dot = distance < 0.0001 ? 1.0 : direction.dot(toBall.clone().normalize());
        if (lateralDistance > allowedRadius && dot < Math.max(0.88, gameplay.hitConeDot() - 0.055)) {
            return Optional.empty();
        }
        Vector closestPoint = eye.toVector().add(direction.clone().multiply(Math.max(0.0, forwardDistance)));
        Vector offset = ball.location().toVector().subtract(closestPoint);
        Vector right = new Vector(-direction.getZ(), 0.0, direction.getX());
        if (right.lengthSquared() < 0.0001) {
            right = new Vector(1.0, 0.0, 0.0);
        }
        right.normalize();
        double lateralOffset = offset.dot(right);
        double verticalOffset = offset.getY();
        ContactSector sector = sectorFor(lateralDistance, lateralOffset, verticalOffset, virtualRadius);
        double quality = 1.0
                - Math.min(0.55, lateralDistance / Math.max(0.1, allowedRadius) * 0.55)
                - Math.min(0.18, distance / Math.max(0.1, maxDistance) * 0.18);
        quality = Math.max(0.32, Math.min(1.0, quality));
        return Optional.of(new BallContact(ball.location(), distance, lateralOffset, verticalOffset, quality, sector));
    }

    private ContactSector sectorFor(double lateralDistance, double lateralOffset, double verticalOffset, double radius) {
        if (lateralDistance <= radius * 0.28) {
            return ContactSector.CENTER;
        }
        if (Math.abs(verticalOffset) > Math.abs(lateralOffset)) {
            return verticalOffset > 0.0 ? ContactSector.TOP : ContactSector.BOTTOM;
        }
        return lateralOffset > 0.0 ? ContactSector.RIGHT : ContactSector.LEFT;
    }
}
