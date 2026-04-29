package dev.rimumuru.volleycore.ball;

import dev.rimumuru.volleycore.VolleyCorePlugin;
import dev.rimumuru.volleycore.config.GameplayConfigRepository;
import org.bukkit.Location;
import org.bukkit.util.Vector;

public final class BallPhysics {

    private final VolleyCorePlugin plugin;

    public BallPhysics(VolleyCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void tick(ArenaBall ball) {
        if (ball.frozen()) {
            return;
        }
        GameplayConfigRepository.Gameplay gameplay = plugin.gameplay();
        Vector velocity = ball.velocity();
        Vector spinVector = limitSpeed(ball.spinVector(), gameplay.spinStrength() * 2.4);
        Location location = ball.location();
        int substeps = Math.max(1, gameplay.physicsSubsteps());
        double step = 1.0 / substeps;
        double horizontalDrag = Math.pow(gameplay.horizontalDrag(), step);
        double verticalDrag = Math.pow(gameplay.verticalDrag(), step);
        for (int index = 0; index < substeps; index++) {
            velocity = limitSpeed(velocity, gameplay.maxBallSpeed());
            velocity.add(spinVector.clone().multiply(step));
            velocity.setX(velocity.getX() * horizontalDrag);
            velocity.setZ(velocity.getZ() * horizontalDrag);
            double nextY = velocity.getY() - gameplay.gravity() * step;
            nextY = Math.max(-gameplay.maxFallSpeed(), Math.min(gameplay.maxRiseSpeed(), nextY));
            velocity.setY(nextY * verticalDrag);
            velocity = limitSpeed(velocity, gameplay.maxBallSpeed());
            location.add(velocity.clone().multiply(step));
        }
        ball.location(location);
        ball.velocity(velocity);
        Vector dampedSpin = spinVector.multiply(0.982);
        if (dampedSpin.lengthSquared() < 0.000002) {
            dampedSpin.zero();
        }
        ball.spinVector(dampedSpin);
        ball.spin(ball.spin() + (velocity.length() * 14.0) + (spinVector.length() * 90.0));
    }

    private Vector limitSpeed(Vector velocity, double maxSpeed) {
        if (velocity.length() <= maxSpeed) {
            return velocity;
        }
        return velocity.normalize().multiply(maxSpeed);
    }
}
