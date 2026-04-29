package dev.rimumuru.volleycore.ball;

import dev.rimumuru.volleycore.VolleyCorePlugin;
import dev.rimumuru.volleycore.arena.ArenaBounds;
import dev.rimumuru.volleycore.config.GameplayConfigRepository;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Display;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.ItemDisplay.ItemDisplayTransform;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class BallRenderer {

    private static final String BALL_TAG = "volleycore_ball";

    private final VolleyCorePlugin plugin;
    private final NamespacedKey ballModelKey;

    public BallRenderer(VolleyCorePlugin plugin) {
        this.plugin = plugin;
        this.ballModelKey = new NamespacedKey(plugin, "ball");
    }

    public ArenaBall spawn(Location location, boolean frozen) {
        ItemDisplay display = (ItemDisplay) location.getWorld().spawnEntity(location, EntityType.ITEM_DISPLAY);
        display.addScoreboardTag(BALL_TAG);
        display.setBillboard(Display.Billboard.FIXED);
        display.setItemDisplayTransform(ItemDisplayTransform.FIXED);
        configureDisplay(display);
        float scale = ballScale();
        display.setTransformation(new Transformation(
                new Vector3f(-0.14F, -0.14F, -0.14F),
                baseRotation(0.0F),
                new Vector3f(scale, scale, scale),
                new Quaternionf()
        ));
        display.setItemStack(displayItem());
        return new ArenaBall(display, location, frozen);
    }

    public void sync(ArenaBall ball) {
        ItemDisplay display = ball.display();
        configureDisplay(display);
        display.teleport(ball.location());
        Quaternionf rotation = baseRotation((float) Math.toRadians(ball.spin()));
        float scale = ballScale();
        display.setTransformation(new Transformation(
                new Vector3f(-0.14F, -0.14F, -0.14F),
                rotation,
                new Vector3f(scale, scale, scale),
                new Quaternionf()
        ));
    }

    public void remove(ArenaBall ball) {
        if (ball == null || ball.display() == null) {
            return;
        }
        ball.display().remove();
    }

    public void purgeStrayBalls(ArenaBounds bounds) {
        if (bounds.world() == null) {
            return;
        }
        bounds.world().getEntitiesByClass(ItemDisplay.class).stream()
                .filter(display -> bounds.isWithinArenaEnvelope(display.getLocation(), 24.0))
                .filter(this::looksLikeVolleyBall)
                .forEach(ItemDisplay::remove);
    }

    private ItemStack displayItem() {
        GameplayConfigRepository.Gameplay gameplay = plugin.gameplay();
        ItemStack stack = new ItemStack(gameplay.ballMaterial());
        ItemMeta meta = stack.getItemMeta();
        meta.setCustomModelData(gameplay.ballCustomModelData());
        meta.setDisplayName("VolleyCore Ball");
        meta.setItemModel(ballModelKey);
        stack.setItemMeta(meta);
        return stack;
    }

    private boolean looksLikeVolleyBall(ItemDisplay display) {
        if (display.getScoreboardTags().contains(BALL_TAG)) {
            return true;
        }
        ItemStack stack = display.getItemStack();
        if (stack == null || !stack.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta.hasItemModel() && ballModelKey.equals(meta.getItemModel())) {
            return true;
        }
        return meta.hasDisplayName() && "VolleyCore Ball".equals(meta.getDisplayName());
    }

    private void configureDisplay(ItemDisplay display) {
        display.setTeleportDuration(2);
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(2);
        display.setViewRange(96.0F);
        display.setShadowRadius(0.18F);
        display.setShadowStrength(0.45F);
    }

    private Quaternionf baseRotation(float spinRadians) {
        return new Quaternionf()
                .rotateY((float) Math.toRadians(35.0F) + spinRadians)
                .rotateX((float) Math.toRadians(22.5F))
                .rotateZ((float) Math.toRadians(-12.0F));
    }

    private float ballScale() {
        return (float) plugin.gameplay().ballScale();
    }
}
