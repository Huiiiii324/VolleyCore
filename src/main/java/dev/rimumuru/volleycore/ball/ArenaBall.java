package dev.rimumuru.volleycore.ball;

import org.bukkit.Location;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.util.Vector;

public final class ArenaBall {

    private final ItemDisplay display;
    private Location location;
    private Vector velocity;
    private Vector spinVector;
    private boolean frozen;
    private double spin;

    public ArenaBall(ItemDisplay display, Location location, boolean frozen) {
        this.display = display;
        this.location = location.clone();
        this.velocity = new Vector();
        this.spinVector = new Vector();
        this.frozen = frozen;
    }

    public ItemDisplay display() {
        return display;
    }

    public Location location() {
        return location.clone();
    }

    public void location(Location location) {
        this.location = location.clone();
    }

    public Vector velocity() {
        return velocity.clone();
    }

    public void velocity(Vector velocity) {
        this.velocity = velocity.clone();
        if (velocity.lengthSquared() > 0.0) {
            frozen = false;
        }
    }

    public Vector spinVector() {
        return spinVector.clone();
    }

    public void spinVector(Vector spinVector) {
        this.spinVector = spinVector.clone();
    }

    public boolean frozen() {
        return frozen;
    }

    public void frozen(boolean frozen) {
        this.frozen = frozen;
    }

    public double spin() {
        return spin;
    }

    public void spin(double spin) {
        this.spin = spin;
    }
}
