package dev.rimumuru.volleycore.plugin;

import dev.rimumuru.volleycore.VolleyCorePlugin;
import dev.rimumuru.volleycore.arena.ArenaProfile;
import dev.rimumuru.volleycore.ball.BallRenderer;
import org.bukkit.entity.TextDisplay;

public final class WorldSanitizer {

    private final VolleyCorePlugin plugin;
    private final BallRenderer ballRenderer;

    public WorldSanitizer(VolleyCorePlugin plugin) {
        this.plugin = plugin;
        this.ballRenderer = new BallRenderer(plugin);
    }

    public void purgeArenaRuntimeEntities(Iterable<ArenaProfile> profiles) {
        for (ArenaProfile profile : profiles) {
            ballRenderer.purgeStrayBalls(profile.bounds());
            purgeScoreDisplays(profile);
        }
    }

    private void purgeScoreDisplays(ArenaProfile profile) {
        if (profile.bounds().world() == null) {
            return;
        }
        String scorePrefix = "volleycore_score_" + profile.id().value() + "_";
        profile.bounds().world().getEntitiesByClass(TextDisplay.class).stream()
                .filter(display -> profile.bounds().isWithinArenaEnvelope(display.getLocation(), 24.0))
                .filter(display -> display.getScoreboardTags().stream().anyMatch(tag -> tag.startsWith(scorePrefix))
                        || looksLikeScoreDisplay(display))
                .forEach(TextDisplay::remove);
    }

    private boolean looksLikeScoreDisplay(TextDisplay display) {
        String text = display.getText();
        return text != null && text.contains("Sets:") && text.contains("Points:");
    }
}
