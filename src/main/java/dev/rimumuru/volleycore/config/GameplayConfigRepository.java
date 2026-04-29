package dev.rimumuru.volleycore.config;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;

public final class GameplayConfigRepository {

    public record Gameplay(
            double gravity,
            double drag,
            double hitRange,
            double hitConeDot,
            double receiveSpeed,
            double setSpeed,
            double spikeSpeed,
            double serveSpeed,
            double receiveLift,
            double setLift,
            double spikeLift,
            double serveLift,
            Material ballMaterial,
            int ballCustomModelData,
            double ballScale,
            double maxBallSpeed,
            double verticalAimInfluence,
            double spikeDownforce,
            int physicsSubsteps,
            double maxFallSpeed,
            double horizontalDrag,
            double verticalDrag,
            double maxRiseSpeed,
            double aimAssist,
            double hitRadius,
            double contactForgiveness,
            double movementInfluence,
            double spinStrength,
            double courtScaleMin,
            double courtScaleMax,
            double courtScaleExponent,
            double botReturnPower
    ) {}

    private final File file;

    public GameplayConfigRepository(JavaPlugin plugin) {
        this.file = new File(plugin.getDataFolder(), "gameplay.yml");
    }

    public Gameplay load() {
        Gameplay defaults = defaults();
        if (!file.exists()) {
            save(defaults);
            return defaults;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        Material material = Material.matchMaterial(yaml.getString("gameplay.ballMaterial", defaults.ballMaterial().name()));
        return new Gameplay(
                yaml.getDouble("gameplay.gravity", defaults.gravity()),
                yaml.getDouble("gameplay.drag", defaults.drag()),
                yaml.getDouble("gameplay.hitRange", defaults.hitRange()),
                yaml.getDouble("gameplay.hitConeDot", defaults.hitConeDot()),
                yaml.getDouble("gameplay.receiveSpeed", defaults.receiveSpeed()),
                yaml.getDouble("gameplay.setSpeed", defaults.setSpeed()),
                yaml.getDouble("gameplay.spikeSpeed", defaults.spikeSpeed()),
                yaml.getDouble("gameplay.serveSpeed", defaults.serveSpeed()),
                yaml.getDouble("gameplay.receiveLift", defaults.receiveLift()),
                yaml.getDouble("gameplay.setLift", defaults.setLift()),
                yaml.getDouble("gameplay.spikeLift", defaults.spikeLift()),
                yaml.getDouble("gameplay.serveLift", defaults.serveLift()),
                material == null ? defaults.ballMaterial() : material,
                yaml.getInt("gameplay.ballCustomModelData", defaults.ballCustomModelData()),
                clamp(yaml.getDouble("gameplay.ballScale", defaults.ballScale()), 0.15, 1.5),
                clamp(yaml.getDouble("gameplay.maxBallSpeed", defaults.maxBallSpeed()), 0.3, 4.0),
                clamp(yaml.getDouble("gameplay.verticalAimInfluence", defaults.verticalAimInfluence()), 0.0, 0.6),
                clamp(yaml.getDouble("gameplay.spikeDownforce", defaults.spikeDownforce()), 0.0, 1.0),
                (int) clamp(yaml.getInt("gameplay.physicsSubsteps", defaults.physicsSubsteps()), 1, 8),
                clamp(yaml.getDouble("gameplay.maxFallSpeed", defaults.maxFallSpeed()), 0.2, 3.0),
                clamp(yaml.getDouble("gameplay.horizontalDrag", yaml.getDouble("gameplay.drag", defaults.horizontalDrag())), 0.90, 1.0),
                clamp(yaml.getDouble("gameplay.verticalDrag", yaml.getDouble("gameplay.drag", defaults.verticalDrag())), 0.90, 1.0),
                clamp(yaml.getDouble("gameplay.maxRiseSpeed", defaults.maxRiseSpeed()), 0.2, 2.0),
                clamp(yaml.getDouble("gameplay.aimAssist", defaults.aimAssist()), 0.0, 0.75),
                clamp(yaml.getDouble("gameplay.hitRadius", defaults.hitRadius()), 0.30, 1.80),
                clamp(yaml.getDouble("gameplay.contactForgiveness", defaults.contactForgiveness()), 0.0, 0.90),
                clamp(yaml.getDouble("gameplay.movementInfluence", defaults.movementInfluence()), 0.0, 0.45),
                clamp(yaml.getDouble("gameplay.spinStrength", defaults.spinStrength()), 0.0, 0.06),
                clamp(yaml.getDouble("gameplay.courtScaleMin", defaults.courtScaleMin()), 0.50, 1.0),
                clamp(yaml.getDouble("gameplay.courtScaleMax", defaults.courtScaleMax()), 1.0, 1.70),
                clamp(yaml.getDouble("gameplay.courtScaleExponent", defaults.courtScaleExponent()), 0.10, 1.0),
                clamp(yaml.getDouble("gameplay.botReturnPower", defaults.botReturnPower()), 0.20, 1.20)
        );
    }

    public void save(Gameplay gameplay) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("gameplay.gravity", gameplay.gravity());
        yaml.set("gameplay.drag", gameplay.drag());
        yaml.set("gameplay.hitRange", gameplay.hitRange());
        yaml.set("gameplay.hitConeDot", gameplay.hitConeDot());
        yaml.set("gameplay.receiveSpeed", gameplay.receiveSpeed());
        yaml.set("gameplay.setSpeed", gameplay.setSpeed());
        yaml.set("gameplay.spikeSpeed", gameplay.spikeSpeed());
        yaml.set("gameplay.serveSpeed", gameplay.serveSpeed());
        yaml.set("gameplay.receiveLift", gameplay.receiveLift());
        yaml.set("gameplay.setLift", gameplay.setLift());
        yaml.set("gameplay.spikeLift", gameplay.spikeLift());
        yaml.set("gameplay.serveLift", gameplay.serveLift());
        yaml.set("gameplay.ballMaterial", gameplay.ballMaterial().name());
        yaml.set("gameplay.ballCustomModelData", gameplay.ballCustomModelData());
        yaml.set("gameplay.ballScale", gameplay.ballScale());
        yaml.set("gameplay.maxBallSpeed", gameplay.maxBallSpeed());
        yaml.set("gameplay.verticalAimInfluence", gameplay.verticalAimInfluence());
        yaml.set("gameplay.spikeDownforce", gameplay.spikeDownforce());
        yaml.set("gameplay.physicsSubsteps", gameplay.physicsSubsteps());
        yaml.set("gameplay.maxFallSpeed", gameplay.maxFallSpeed());
        yaml.set("gameplay.horizontalDrag", gameplay.horizontalDrag());
        yaml.set("gameplay.verticalDrag", gameplay.verticalDrag());
        yaml.set("gameplay.maxRiseSpeed", gameplay.maxRiseSpeed());
        yaml.set("gameplay.aimAssist", gameplay.aimAssist());
        yaml.set("gameplay.hitRadius", gameplay.hitRadius());
        yaml.set("gameplay.contactForgiveness", gameplay.contactForgiveness());
        yaml.set("gameplay.movementInfluence", gameplay.movementInfluence());
        yaml.set("gameplay.spinStrength", gameplay.spinStrength());
        yaml.set("gameplay.courtScaleMin", gameplay.courtScaleMin());
        yaml.set("gameplay.courtScaleMax", gameplay.courtScaleMax());
        yaml.set("gameplay.courtScaleExponent", gameplay.courtScaleExponent());
        yaml.set("gameplay.botReturnPower", gameplay.botReturnPower());
        try {
            yaml.save(file);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not save gameplay.yml", exception);
        }
    }

    public Gameplay withBallScale(Gameplay gameplay, double ballScale) {
        return new Gameplay(
                gameplay.gravity(), gameplay.drag(), gameplay.hitRange(), gameplay.hitConeDot(),
                gameplay.receiveSpeed(), gameplay.setSpeed(), gameplay.spikeSpeed(), gameplay.serveSpeed(),
                gameplay.receiveLift(), gameplay.setLift(), gameplay.spikeLift(), gameplay.serveLift(),
                gameplay.ballMaterial(), gameplay.ballCustomModelData(), clamp(ballScale, 0.15, 1.5),
                gameplay.maxBallSpeed(), gameplay.verticalAimInfluence(), gameplay.spikeDownforce(),
                gameplay.physicsSubsteps(), gameplay.maxFallSpeed(), gameplay.horizontalDrag(), gameplay.verticalDrag(),
                gameplay.maxRiseSpeed(), gameplay.aimAssist(), gameplay.hitRadius(), gameplay.contactForgiveness(),
                gameplay.movementInfluence(), gameplay.spinStrength(), gameplay.courtScaleMin(), gameplay.courtScaleMax(),
                gameplay.courtScaleExponent(), gameplay.botReturnPower()
        );
    }

    public Gameplay withTuning(Gameplay gameplay, String key, double value) {
        double gravity = gameplay.gravity();
        double drag = gameplay.drag();
        double hitRange = gameplay.hitRange();
        double hitConeDot = gameplay.hitConeDot();
        double receiveSpeed = gameplay.receiveSpeed();
        double setSpeed = gameplay.setSpeed();
        double spikeSpeed = gameplay.spikeSpeed();
        double serveSpeed = gameplay.serveSpeed();
        double receiveLift = gameplay.receiveLift();
        double setLift = gameplay.setLift();
        double spikeLift = gameplay.spikeLift();
        double serveLift = gameplay.serveLift();
        double maxBallSpeed = gameplay.maxBallSpeed();
        double verticalAimInfluence = gameplay.verticalAimInfluence();
        double spikeDownforce = gameplay.spikeDownforce();
        int physicsSubsteps = gameplay.physicsSubsteps();
        double maxFallSpeed = gameplay.maxFallSpeed();
        double horizontalDrag = gameplay.horizontalDrag();
        double verticalDrag = gameplay.verticalDrag();
        double maxRiseSpeed = gameplay.maxRiseSpeed();
        double aimAssist = gameplay.aimAssist();
        double hitRadius = gameplay.hitRadius();
        double contactForgiveness = gameplay.contactForgiveness();
        double movementInfluence = gameplay.movementInfluence();
        double spinStrength = gameplay.spinStrength();
        double courtScaleMin = gameplay.courtScaleMin();
        double courtScaleMax = gameplay.courtScaleMax();
        double courtScaleExponent = gameplay.courtScaleExponent();
        double botReturnPower = gameplay.botReturnPower();

        switch (key.toLowerCase()) {
            case "gravity" -> gravity = clamp(value, 0.0, 0.18);
            case "drag" -> drag = clamp(value, 0.90, 1.0);
            case "range" -> hitRange = clamp(value, 1.0, 6.0);
            case "cone" -> hitConeDot = clamp(value, 0.80, 0.999);
            case "receive-speed" -> receiveSpeed = clamp(value, 0.2, 2.5);
            case "set-speed" -> setSpeed = clamp(value, 0.2, 2.5);
            case "spike-speed" -> spikeSpeed = clamp(value, 0.2, 3.5);
            case "serve-speed" -> serveSpeed = clamp(value, 0.2, 3.0);
            case "receive-lift" -> receiveLift = clamp(value, -0.2, 1.5);
            case "set-lift" -> setLift = clamp(value, -0.2, 1.8);
            case "spike-lift" -> spikeLift = clamp(value, -0.5, 1.2);
            case "serve-lift" -> serveLift = clamp(value, -0.2, 1.5);
            case "max-speed" -> maxBallSpeed = clamp(value, 0.3, 4.0);
            case "vertical" -> verticalAimInfluence = clamp(value, 0.0, 0.6);
            case "downforce" -> spikeDownforce = clamp(value, 0.0, 1.0);
            case "substeps" -> physicsSubsteps = (int) clamp(Math.round(value), 1, 8);
            case "fall-speed" -> maxFallSpeed = clamp(value, 0.2, 3.0);
            case "horizontal-drag" -> horizontalDrag = clamp(value, 0.90, 1.0);
            case "vertical-drag" -> verticalDrag = clamp(value, 0.90, 1.0);
            case "rise-speed" -> maxRiseSpeed = clamp(value, 0.2, 2.0);
            case "aim-assist" -> aimAssist = clamp(value, 0.0, 0.75);
            case "hit-radius" -> hitRadius = clamp(value, 0.30, 1.80);
            case "contact-forgiveness" -> contactForgiveness = clamp(value, 0.0, 0.90);
            case "movement" -> movementInfluence = clamp(value, 0.0, 0.45);
            case "spin" -> spinStrength = clamp(value, 0.0, 0.06);
            case "court-min" -> courtScaleMin = clamp(value, 0.50, 1.0);
            case "court-max" -> courtScaleMax = clamp(value, 1.0, 1.70);
            case "court-exp" -> courtScaleExponent = clamp(value, 0.10, 1.0);
            case "bot-power" -> botReturnPower = clamp(value, 0.20, 1.20);
            default -> throw new IllegalArgumentException("Unknown ball tuning key: " + key);
        }

        return new Gameplay(
                gravity, drag, hitRange, hitConeDot, receiveSpeed, setSpeed, spikeSpeed, serveSpeed,
                receiveLift, setLift, spikeLift, serveLift, gameplay.ballMaterial(), gameplay.ballCustomModelData(),
                gameplay.ballScale(), maxBallSpeed, verticalAimInfluence, spikeDownforce, physicsSubsteps, maxFallSpeed,
                horizontalDrag, verticalDrag, maxRiseSpeed, aimAssist, hitRadius, contactForgiveness, movementInfluence,
                spinStrength, courtScaleMin, courtScaleMax, courtScaleExponent, botReturnPower
        );
    }

    private Gameplay defaults() {
        return new Gameplay(
                0.038, 0.992, 3.2, 0.976, 0.88, 0.68, 1.18, 0.95,
                0.48, 0.82, 0.24, 0.62, Material.SLIME_BALL, 0, 0.42,
                1.35, 0.16, 0.36, 4, 1.15, 0.994, 0.988, 0.95, 0.24,
                0.82, 0.30, 0.18, 0.012, 0.82, 1.22, 0.35, 0.72
        );
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
