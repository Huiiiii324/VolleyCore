package dev.rimumuru.volleycore.match;

import org.bukkit.util.Vector;

public record HitOutcome(
        HitType hitType,
        Vector velocity,
        Vector spinVector,
        double quality,
        double powerScale,
        String debugText
) {}
