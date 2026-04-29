package dev.rimumuru.volleycore.arena;

import dev.rimumuru.volleycore.match.TeamSide;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.util.Vector;

public final class ArenaBounds {

    private final String worldName;
    private final Vector redMin;
    private final Vector redMax;
    private final Vector blueMin;
    private final Vector blueMax;
    private final double floorY;
    private final double ceilingY;
    private final NetAxis netAxis;

    public ArenaBounds(String worldName, Vector redMin, Vector redMax, Vector blueMin, Vector blueMax, double ceilingY, NetAxis netAxis) {
        this.worldName = worldName;
        this.redMin = Vector.getMinimum(redMin, redMax);
        this.redMax = Vector.getMaximum(redMin, redMax);
        this.blueMin = Vector.getMinimum(blueMin, blueMax);
        this.blueMax = Vector.getMaximum(blueMin, blueMax);
        this.floorY = Math.min(this.redMin.getY(), this.blueMin.getY());
        this.ceilingY = ceilingY;
        this.netAxis = netAxis;
    }

    public String worldName() {
        return worldName;
    }

    public World world() {
        return Bukkit.getWorld(worldName);
    }

    public Vector redMin() {
        return redMin.clone();
    }

    public Vector redMax() {
        return redMax.clone();
    }

    public Vector blueMin() {
        return blueMin.clone();
    }

    public Vector blueMax() {
        return blueMax.clone();
    }

    public double floorY() {
        return floorY;
    }

    public double ceilingY() {
        return ceilingY;
    }

    public NetAxis netAxis() {
        return netAxis;
    }

    public boolean contains(Location location) {
        World world = world();
        if (world == null || location == null || location.getWorld() != world) {
            return false;
        }
        if (location.getY() < floorY || location.getY() > ceilingY) {
            return false;
        }
        Vector flat = location.toVector().setY(floorY);
        return flat.isInAABB(redMin, redMax) || flat.isInAABB(blueMin, blueMax);
    }

    public TeamSide sideOf(Location location) {
        World world = world();
        if (world == null || location == null || location.getWorld() != world) {
            return TeamSide.NONE;
        }
        Vector flat = location.toVector().setY(floorY);
        if (flat.isInAABB(redMin, redMax)) {
            return TeamSide.RED;
        }
        if (flat.isInAABB(blueMin, blueMax)) {
            return TeamSide.BLUE;
        }
        return TeamSide.NONE;
    }

    public Location center(TeamSide side) {
        World world = world();
        if (world == null || side == TeamSide.NONE) {
            return null;
        }
        Vector min = side == TeamSide.RED ? redMin : blueMin;
        Vector max = side == TeamSide.RED ? redMax : blueMax;
        return new Location(world,
                (min.getX() + max.getX()) / 2.0,
                floorY + 1.0,
                (min.getZ() + max.getZ()) / 2.0);
    }

    public Location arenaCenter() {
        Location red = center(TeamSide.RED);
        Location blue = center(TeamSide.BLUE);
        if (red == null || blue == null) {
            return null;
        }
        return red.clone().add(blue.toVector()).multiply(0.5);
    }

    public double centerDistance() {
        Location red = center(TeamSide.RED);
        Location blue = center(TeamSide.BLUE);
        if (red == null || blue == null) {
            return 10.0;
        }
        return red.toVector().setY(0.0).distance(blue.toVector().setY(0.0));
    }

    public double sideLength(TeamSide side) {
        if (side == TeamSide.NONE) {
            return 0.0;
        }
        Vector min = side == TeamSide.RED ? redMin : blueMin;
        Vector max = side == TeamSide.RED ? redMax : blueMax;
        return netAxis == NetAxis.X ? max.getX() - min.getX() + 1.0 : max.getZ() - min.getZ() + 1.0;
    }

    public double sideWidth(TeamSide side) {
        if (side == TeamSide.NONE) {
            return 0.0;
        }
        Vector min = side == TeamSide.RED ? redMin : blueMin;
        Vector max = side == TeamSide.RED ? redMax : blueMax;
        return netAxis == NetAxis.X ? max.getZ() - min.getZ() + 1.0 : max.getX() - min.getX() + 1.0;
    }

    public Location clampInsideSide(Location location, TeamSide side, double margin) {
        World world = world();
        if (world == null || location == null || side == TeamSide.NONE) {
            return location;
        }
        Vector min = side == TeamSide.RED ? redMin : blueMin;
        Vector max = side == TeamSide.RED ? redMax : blueMax;
        double safeMargin = Math.max(0.0, margin);
        double minX = Math.min(min.getX() + safeMargin, max.getX());
        double maxX = Math.max(max.getX() + 1.0 - safeMargin, minX);
        double minZ = Math.min(min.getZ() + safeMargin, max.getZ());
        double maxZ = Math.max(max.getZ() + 1.0 - safeMargin, minZ);
        return new Location(world,
                clamp(location.getX(), minX, maxX),
                location.getY(),
                clamp(location.getZ(), minZ, maxZ),
                location.getYaw(),
                location.getPitch());
    }

    public boolean isPastNet(Location location, TeamSide side) {
        if (side == TeamSide.NONE || location == null) {
            return false;
        }
        double divider = netAxis == NetAxis.X ? blueMin.getX() : blueMin.getZ();
        return switch (side) {
            case RED -> netAxis == NetAxis.X ? location.getX() >= divider : location.getZ() >= divider;
            case BLUE -> netAxis == NetAxis.X ? location.getX() < divider : location.getZ() < divider;
            default -> false;
        };
    }

    public double distanceFromOwnHalf(Location location, TeamSide side) {
        Location center = center(side);
        if (center == null || location == null) {
            return 0.0;
        }
        return center.distance(location);
    }

    public boolean isOutOfArena(Location location) {
        return !contains(location);
    }

    public boolean isBallOutOfPlay(Location location) {
        return isBallOutsideHorizontalBounds(location) || isBallUnrecoverable(location);
    }

    public boolean isBallOutsideHorizontalBounds(Location location) {
        World world = world();
        if (world == null || location == null || location.getWorld() != world) {
            return true;
        }
        double minX = Math.min(redMin.getX(), blueMin.getX()) - 0.5;
        double maxX = Math.max(redMax.getX(), blueMax.getX()) + 1.5;
        double minZ = Math.min(redMin.getZ(), blueMin.getZ()) - 0.5;
        double maxZ = Math.max(redMax.getZ(), blueMax.getZ()) + 1.5;
        return location.getX() < minX || location.getX() > maxX
                || location.getZ() < minZ || location.getZ() > maxZ;
    }

    public boolean isBallUnrecoverable(Location location) {
        World world = world();
        if (world == null || location == null || location.getWorld() != world) {
            return true;
        }
        if (location.getY() < floorY - 8.0 || location.getY() > ceilingY + 18.0) {
            return true;
        }
        double minX = Math.min(redMin.getX(), blueMin.getX()) - 14.0;
        double maxX = Math.max(redMax.getX(), blueMax.getX()) + 15.0;
        double minZ = Math.min(redMin.getZ(), blueMin.getZ()) - 14.0;
        double maxZ = Math.max(redMax.getZ(), blueMax.getZ()) + 15.0;
        return location.getX() < minX || location.getX() > maxX
                || location.getZ() < minZ || location.getZ() > maxZ;
    }

    public boolean isInsideSideZone(Location location, TeamSide side, double rearAllowance) {
        return isInsideSideZone(location, side, 0.0, rearAllowance);
    }

    public boolean isInsideSideZone(Location location, TeamSide side, double sideMargin, double rearAllowance) {
        World world = world();
        if (world == null || location == null || location.getWorld() != world || side == TeamSide.NONE) {
            return false;
        }
        if (location.getY() < floorY - 1.0 || location.getY() > ceilingY + 1.0) {
            return false;
        }
        double margin = Math.max(0.0, sideMargin);
        double minX;
        double maxX;
        double minZ;
        double maxZ;
        if (side == TeamSide.RED) {
            minX = redMin.getX() - margin;
            maxX = redMax.getX() + 1.0 + margin;
            minZ = redMin.getZ() - margin;
            maxZ = redMax.getZ() + 1.0 + margin;
            if (netAxis == NetAxis.X) {
                minX -= rearAllowance;
            } else {
                minZ -= rearAllowance;
            }
        } else {
            minX = blueMin.getX() - margin;
            maxX = blueMax.getX() + 1.0 + margin;
            minZ = blueMin.getZ() - margin;
            maxZ = blueMax.getZ() + 1.0 + margin;
            if (netAxis == NetAxis.X) {
                maxX += rearAllowance;
            } else {
                maxZ += rearAllowance;
            }
        }
        double x = location.getX();
        double z = location.getZ();
        return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
    }

    public boolean isWithinArenaEnvelope(Location location, double margin) {
        World world = world();
        if (world == null || location == null || location.getWorld() != world) {
            return false;
        }
        if (location.getY() < floorY - 2.0 || location.getY() > ceilingY + 2.0) {
            return false;
        }
        double minX = Math.min(redMin.getX(), blueMin.getX()) - margin;
        double maxX = Math.max(redMax.getX(), blueMax.getX()) + 1.0 + margin;
        double minZ = Math.min(redMin.getZ(), blueMin.getZ()) - margin;
        double maxZ = Math.max(redMax.getZ(), blueMax.getZ()) + 1.0 + margin;
        return location.getX() >= minX && location.getX() <= maxX
                && location.getZ() >= minZ && location.getZ() <= maxZ;
    }

    public Location ejectLocation(Location location, double margin) {
        World world = world();
        if (world == null) {
            return location;
        }
        double minX = Math.min(redMin.getX(), blueMin.getX());
        double minZ = Math.min(redMin.getZ(), blueMin.getZ());
        double maxX = Math.max(redMax.getX(), blueMax.getX());
        double maxZ = Math.max(redMax.getZ(), blueMax.getZ());

        double x = location.getX();
        double z = location.getZ();
        double y = Math.max(floorY + 1.0, location.getY());

        double distanceToMinX = Math.abs(x - minX);
        double distanceToMaxX = Math.abs(maxX - x);
        double distanceToMinZ = Math.abs(z - minZ);
        double distanceToMaxZ = Math.abs(maxZ - z);

        double nearest = Math.min(Math.min(distanceToMinX, distanceToMaxX), Math.min(distanceToMinZ, distanceToMaxZ));
        if (nearest == distanceToMinX) {
            x = minX - margin;
            z = clamp(z, minZ, maxZ);
        } else if (nearest == distanceToMaxX) {
            x = maxX + margin + 1.0;
            z = clamp(z, minZ, maxZ);
        } else if (nearest == distanceToMinZ) {
            z = minZ - margin;
            x = clamp(x, minX, maxX);
        } else {
            z = maxZ + margin + 1.0;
            x = clamp(x, minX, maxX);
        }

        return new Location(world, x + 0.5, y, z + 0.5, location.getYaw(), location.getPitch());
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
