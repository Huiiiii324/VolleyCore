package dev.rimumuru.volleycore.arena;

import dev.rimumuru.volleycore.VolleyCorePlugin;
import dev.rimumuru.volleycore.ui.ArenaSetupView;
import org.bukkit.Color;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.Map;
import java.util.UUID;

public final class ArenaPreviewService {

    private static final double PREVIEW_MARGIN = 10.0;
    private static final double DRAFT_STEP = 0.8;
    private static final double SAVED_STEP = 1.0;

    private final VolleyCorePlugin plugin;

    public ArenaPreviewService(VolleyCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void tick() {
        for (Map.Entry<UUID, ArenaSetupView.Draft> entry : plugin.arenaSetupView().drafts().entrySet()) {
            ArenaSetupView.Draft draft = entry.getValue();
            if (!draft.previewEnabled() || draft.bounds() == null) {
                continue;
            }
            World world = draft.bounds().world();
            if (world == null || !hasViewerNearby(world, draft.bounds(), PREVIEW_MARGIN)) {
                continue;
            }
            drawHalf(world, draft.bounds().redMin(), draft.bounds().redMax(), Color.fromRGB(255, 80, 80), DRAFT_STEP, 1.5F);
            drawHalf(world, draft.bounds().blueMin(), draft.bounds().blueMax(), Color.fromRGB(80, 220, 255), DRAFT_STEP, 1.5F);
            drawNet(world, draft.bounds(), DRAFT_STEP, 1.35F);
        }

        for (ArenaProfile profile : plugin.arenaProfiles().values()) {
            World world = profile.bounds().world();
            if (world == null || !hasViewerNearby(world, profile.bounds(), PREVIEW_MARGIN)) {
                continue;
            }
            drawHalf(world, profile.bounds().redMin(), profile.bounds().redMax(), Color.fromRGB(255, 90, 90), SAVED_STEP, 1.3F);
            drawHalf(world, profile.bounds().blueMin(), profile.bounds().blueMax(), Color.fromRGB(80, 220, 255), SAVED_STEP, 1.3F);
            drawNet(world, profile.bounds(), SAVED_STEP, 1.2F);
        }
    }

    public void shutdown() {
    }

    public void purgeStrayPreviewEntities() {
    }

    private boolean hasViewerNearby(World world, ArenaBounds bounds, double margin) {
        double minX = Math.min(bounds.redMin().getX(), bounds.blueMin().getX());
        double minZ = Math.min(bounds.redMin().getZ(), bounds.blueMin().getZ());
        double maxX = Math.max(bounds.redMax().getX(), bounds.blueMax().getX()) + 1.0;
        double maxZ = Math.max(bounds.redMax().getZ(), bounds.blueMax().getZ()) + 1.0;
        for (Player player : world.getPlayers()) {
            if (bounds.contains(player.getLocation())) {
                return true;
            }
            double dx = clampDistance(player.getLocation().getX(), minX, maxX);
            double dz = clampDistance(player.getLocation().getZ(), minZ, maxZ);
            if ((dx * dx) + (dz * dz) <= margin * margin) {
                return true;
            }
        }
        return false;
    }

    private void drawHalf(World world, Vector min, Vector max, Color color, double step, float size) {
        Particle.DustOptions dust = new Particle.DustOptions(color, size);
        double topY = max.getY() + 1.02;
        for (double y : new double[]{topY, topY + 0.28}) {
            for (double x = min.getX(); x <= max.getX(); x += step) {
                world.spawnParticle(Particle.DUST, x + 0.5, y, min.getZ() + 0.5, 1, 0, 0, 0, 0, dust);
                world.spawnParticle(Particle.DUST, x + 0.5, y, max.getZ() + 0.5, 1, 0, 0, 0, 0, dust);
            }
            for (double z = min.getZ(); z <= max.getZ(); z += step) {
                world.spawnParticle(Particle.DUST, min.getX() + 0.5, y, z + 0.5, 1, 0, 0, 0, 0, dust);
                world.spawnParticle(Particle.DUST, max.getX() + 0.5, y, z + 0.5, 1, 0, 0, 0, 0, dust);
            }
        }
    }

    private void drawNet(World world, ArenaBounds bounds, double step, float size) {
        Particle.DustOptions dust = new Particle.DustOptions(Color.WHITE, size);
        double topY = Math.max(bounds.redMax().getY(), bounds.blueMax().getY()) + 1.02;
        for (double y : new double[]{topY, topY + 0.28}) {
            if (bounds.netAxis() == NetAxis.X) {
                double x = bounds.blueMin().getX() - 0.5;
                for (double z = Math.min(bounds.redMin().getZ(), bounds.blueMin().getZ()); z <= Math.max(bounds.redMax().getZ(), bounds.blueMax().getZ()); z += step) {
                    world.spawnParticle(Particle.DUST, x, y, z + 0.5, 1, 0, 0, 0, 0, dust);
                }
            } else {
                double z = bounds.blueMin().getZ() - 0.5;
                for (double x = Math.min(bounds.redMin().getX(), bounds.blueMin().getX()); x <= Math.max(bounds.redMax().getX(), bounds.blueMax().getX()); x += step) {
                    world.spawnParticle(Particle.DUST, x + 0.5, y, z, 1, 0, 0, 0, 0, dust);
                }
            }
        }
    }

    private double clampDistance(double value, double min, double max) {
        if (value < min) {
            return min - value;
        }
        if (value > max) {
            return value - max;
        }
        return 0.0;
    }
}
