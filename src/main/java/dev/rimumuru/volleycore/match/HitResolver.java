package dev.rimumuru.volleycore.match;

import dev.rimumuru.volleycore.VolleyCorePlugin;
import dev.rimumuru.volleycore.arena.ArenaBounds;
import dev.rimumuru.volleycore.arena.NetAxis;
import dev.rimumuru.volleycore.ball.BallContact;
import dev.rimumuru.volleycore.ball.ContactSector;
import dev.rimumuru.volleycore.config.GameplayConfigRepository;
import org.bukkit.util.Vector;

public final class HitResolver {

    private final VolleyCorePlugin plugin;

    public HitResolver(VolleyCorePlugin plugin) {
        this.plugin = plugin;
    }

    public HitOutcome resolve(HitContext context) {
        GameplayConfigRepository.Gameplay gameplay = plugin.gameplay();
        HitProfile profile = hitProfile(context.hitType(), gameplay);
        double courtScale = courtPowerScale(context.arena(), gameplay);
        double scaleWeight = context.bot() ? 0.45 : courtScaleWeight(context.hitType());
        double appliedCourtScale = 1.0 + (courtScale - 1.0) * scaleWeight;
        double quality = clamp(context.contact().quality(), 0.25, 1.0);
        double contactPower = contactPower(context.hitType(), quality, context.contact().sector());
        double powerScale = appliedCourtScale * contactPower * (context.bot() ? gameplay.botReturnPower() : 1.0);
        Vector velocity = context.hitType() == HitType.CONTROLLED_RECEIVE
                ? controlledReceiveVelocity(context, gameplay, powerScale)
                : standardVelocity(context, gameplay, profile, powerScale);
        Vector spin = spinVector(context, velocity, gameplay, quality);
        String debugText = context.hitType().name() + " " + Math.round(quality * 100.0) + "% | "
                + context.contact().curveLabel() + " | x" + String.format(java.util.Locale.ROOT, "%.2f", powerScale);
        return new HitOutcome(context.hitType(), velocity, spin, quality, powerScale, debugText);
    }

    private Vector standardVelocity(HitContext context, GameplayConfigRepository.Gameplay gameplay, HitProfile profile, double powerScale) {
        Vector look = flatOrFallback(context.lookDirection(), context.targetDirection());
        Vector target = flatOrFallback(context.targetDirection(), look);
        double assist = context.hitType() == HitType.SPIKE
                ? clamp(0.72 + context.charge() * 0.12, 0.0, 0.9)
                : clamp(profile.assist(), 0.0, 0.85);
        Vector horizontal = look.multiply(1.0 - assist).add(target.multiply(assist));
        if (horizontal.lengthSquared() < 0.0001) {
            horizontal = target;
        }
        horizontal = applyMovement(context, horizontal, gameplay, context.hitType() == HitType.SPIKE || context.hitType() == HitType.SERVE);
        double chargeScale = context.hitType() == HitType.SPIKE ? 0.82 + context.charge() * 0.38 : 1.0;
        double speed = profile.speed() * chargeScale * powerScale;
        horizontal.normalize().multiply(speed);
        double vertical = profile.lift() + clamp(context.lookDirection().getY() * profile.verticalInfluence(), -profile.verticalClamp(), profile.verticalClamp());
        vertical += contactVerticalAdjustment(context.hitType(), context.contact().sector());
        if (context.hitType() == HitType.SPIKE) {
            vertical = -0.20 - context.charge() * 0.22 + Math.min(0.08, Math.max(0.0, context.lookDirection().getY() * 0.05));
            vertical += contactVerticalAdjustment(context.hitType(), context.contact().sector());
        }
        if (context.hitType() == HitType.BLOCK) {
            vertical = Math.min(vertical, 0.18);
        }
        Vector velocity = horizontal.setY(vertical);
        return limitSpeed(velocity, gameplay.maxBallSpeed());
    }

    private Vector controlledReceiveVelocity(HitContext context, GameplayConfigRepository.Gameplay gameplay, double powerScale) {
        Vector incoming = context.incomingVelocity().clone();
        double incomingSpeed = incoming.length();
        Vector look = flatOrFallback(context.lookDirection(), context.targetDirection());
        Vector incomingFlat = incoming.clone().setY(0.0);
        Vector platform = look.multiply((0.30 + Math.min(0.18, incomingSpeed * 0.05)) * powerScale);
        if (incomingFlat.lengthSquared() > 0.0001) {
            platform.add(incomingFlat.normalize().multiply(0.06));
        }
        platform = applyMovement(context, platform, gameplay, false);
        double lift = clamp((gameplay.receiveLift() + incomingSpeed * 0.11) * (0.90 + powerScale * 0.12), 0.38, 0.92);
        lift += contactVerticalAdjustment(context.hitType(), context.contact().sector()) * 0.7;
        Vector velocity = platform.setY(lift);
        return limitSpeed(velocity, gameplay.maxBallSpeed());
    }

    private Vector applyMovement(HitContext context, Vector horizontal, GameplayConfigRepository.Gameplay gameplay, boolean allowBoost) {
        Vector movement = context.playerVelocity().clone().setY(0.0);
        if (movement.lengthSquared() < 0.0001) {
            return horizontal;
        }
        double influence = gameplay.movementInfluence();
        Vector target = flatOrFallback(context.targetDirection(), horizontal);
        Vector scaledMovement = scaledCourtMovement(context, gameplay, movement);
        double forward = scaledMovement.clone().normalize().dot(target);
        double multiplier = allowBoost ? 1.0 + clamp(forward * scaledMovement.length() * 0.18, -0.05, 0.10) : 1.0;
        Vector blended = horizontal.multiply(multiplier).add(scaledMovement.multiply(influence));
        return blended.lengthSquared() < 0.0001 ? target : blended;
    }

    private Vector scaledCourtMovement(HitContext context, GameplayConfigRepository.Gameplay gameplay, Vector movement) {
        ArenaBounds bounds = context.arena().bounds();
        Vector lengthAxis = bounds.netAxis() == NetAxis.X
                ? new Vector(1.0, 0.0, 0.0)
                : new Vector(0.0, 0.0, 1.0);
        Vector widthAxis = bounds.netAxis() == NetAxis.X
                ? new Vector(0.0, 0.0, 1.0)
                : new Vector(1.0, 0.0, 0.0);
        double lengthScale = dimensionMovementScale(courtSideLength(bounds, context.side()), gameplay);
        double widthScale = dimensionMovementScale(courtSideWidth(bounds, context.side()), gameplay);
        double lengthComponent = movement.dot(lengthAxis) * lengthScale;
        double widthComponent = movement.dot(widthAxis) * widthScale;
        return lengthAxis.multiply(lengthComponent).add(widthAxis.multiply(widthComponent));
    }

    private double courtSideLength(ArenaBounds bounds, TeamSide side) {
        double length = bounds.sideLength(side);
        if (length > 0.0) {
            return length;
        }
        return Math.max(1.0, (bounds.sideLength(TeamSide.RED) + bounds.sideLength(TeamSide.BLUE)) / 2.0);
    }

    private double courtSideWidth(ArenaBounds bounds, TeamSide side) {
        double width = bounds.sideWidth(side);
        if (width > 0.0) {
            return width;
        }
        return Math.max(1.0, (bounds.sideWidth(TeamSide.RED) + bounds.sideWidth(TeamSide.BLUE)) / 2.0);
    }

    private double dimensionMovementScale(double dimension, GameplayConfigRepository.Gameplay gameplay) {
        double base = Math.pow(Math.max(1.0, dimension) / 10.0, gameplay.courtScaleExponent());
        return clamp(base, gameplay.courtScaleMin(), gameplay.courtScaleMax());
    }

    private Vector spinVector(HitContext context, Vector velocity, GameplayConfigRepository.Gameplay gameplay, double quality) {
        if (context.bot() || gameplay.spinStrength() <= 0.0 || context.contact().sector() == ContactSector.CENTER) {
            return new Vector();
        }
        Vector flatVelocity = velocity.clone().setY(0.0);
        if (flatVelocity.lengthSquared() < 0.0001) {
            flatVelocity = flatOrFallback(context.targetDirection(), new Vector(1.0, 0.0, 0.0));
        }
        Vector side = new Vector(-flatVelocity.getZ(), 0.0, flatVelocity.getX()).normalize();
        double strength = gameplay.spinStrength() * (0.55 + quality * 0.45);
        return switch (context.contact().sector()) {
            case LEFT -> side.multiply(-strength);
            case RIGHT -> side.multiply(strength);
            case TOP -> new Vector(0.0, -strength * 0.70, 0.0);
            case BOTTOM -> new Vector(0.0, strength * 0.55, 0.0);
            case CENTER -> new Vector();
        };
    }

    private double courtPowerScale(dev.rimumuru.volleycore.arena.ArenaProfile arena, GameplayConfigRepository.Gameplay gameplay) {
        double base = Math.pow(Math.max(1.0, arena.bounds().centerDistance()) / 10.0, gameplay.courtScaleExponent());
        return clamp(base, gameplay.courtScaleMin(), gameplay.courtScaleMax());
    }

    private double courtScaleWeight(HitType hitType) {
        return switch (hitType) {
            case SERVE, UNDERHAND_SERVE, SET, SPIKE -> 1.0;
            case RECEIVE, SOFT_HIT -> 0.50;
            case CONTROLLED_RECEIVE, BLOCK -> 0.35;
        };
    }

    private double contactPower(HitType hitType, double quality, ContactSector sector) {
        double base = switch (hitType) {
            case RECEIVE, CONTROLLED_RECEIVE, SET -> 0.80 + quality * 0.24;
            case SPIKE -> 0.72 + quality * 0.38;
            default -> 0.76 + quality * 0.32;
        };
        double sectorBonus = sector == ContactSector.CENTER ? 0.05 : sector == ContactSector.TOP || sector == ContactSector.BOTTOM ? -0.03 : -0.06;
        return clamp(base + sectorBonus, 0.55, 1.12);
    }

    private double contactVerticalAdjustment(HitType hitType, ContactSector sector) {
        return switch (sector) {
            case TOP -> hitType == HitType.SPIKE ? -0.07 : -0.04;
            case BOTTOM -> hitType == HitType.SPIKE ? 0.08 : 0.07;
            case LEFT, RIGHT -> -0.02;
            case CENTER -> 0.0;
        };
    }

    private HitProfile hitProfile(HitType hitType, GameplayConfigRepository.Gameplay gameplay) {
        return switch (hitType) {
            case SERVE -> new HitProfile(gameplay.serveSpeed(), gameplay.serveLift(), gameplay.aimAssist() + 0.18, gameplay.verticalAimInfluence() * 0.55, 0.12);
            case UNDERHAND_SERVE -> new HitProfile(gameplay.serveSpeed() * 0.78, gameplay.serveLift() + 0.42, gameplay.aimAssist() + 0.26, gameplay.verticalAimInfluence() * 0.35, 0.08);
            case RECEIVE -> new HitProfile(gameplay.receiveSpeed(), gameplay.receiveLift(), gameplay.aimAssist(), gameplay.verticalAimInfluence() * 0.75, 0.18);
            case CONTROLLED_RECEIVE -> new HitProfile(gameplay.receiveSpeed() * 0.55, gameplay.receiveLift(), gameplay.aimAssist() * 0.18, gameplay.verticalAimInfluence() * 0.25, 0.10);
            case SET -> new HitProfile(gameplay.setSpeed(), gameplay.setLift(), gameplay.aimAssist() * 0.20, gameplay.verticalAimInfluence() * 1.10, 0.24);
            case SOFT_HIT -> new HitProfile(gameplay.receiveSpeed() * 0.56, gameplay.receiveLift() * 0.72, gameplay.aimAssist() * 0.28, gameplay.verticalAimInfluence() * 0.55, 0.12);
            case SPIKE -> new HitProfile(gameplay.spikeSpeed(), -0.24, gameplay.aimAssist() * 0.45, gameplay.verticalAimInfluence() * 0.12, 0.06);
            case BLOCK -> new HitProfile(gameplay.receiveSpeed() * 0.62, 0.16, gameplay.aimAssist() * 0.12, 0.05, 0.08);
        };
    }

    private Vector flatOrFallback(Vector vector, Vector fallback) {
        Vector flat = vector == null ? new Vector() : vector.clone().setY(0.0);
        if (flat.lengthSquared() < 0.0001) {
            flat = fallback == null ? new Vector(1.0, 0.0, 0.0) : fallback.clone().setY(0.0);
        }
        return flat.lengthSquared() < 0.0001 ? new Vector(1.0, 0.0, 0.0) : flat.normalize();
    }

    private Vector limitSpeed(Vector velocity, double maxSpeed) {
        return velocity.length() > maxSpeed ? velocity.normalize().multiply(maxSpeed) : velocity;
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private record HitProfile(double speed, double lift, double assist, double verticalInfluence, double verticalClamp) {}
}
