package dev.rimumuru.volleycore.match;

import dev.rimumuru.volleycore.arena.ArenaProfile;
import dev.rimumuru.volleycore.ball.BallContact;
import org.bukkit.util.Vector;

public record HitContext(
        ArenaProfile arena,
        TeamSide side,
        HitType hitType,
        BallContact contact,
        Vector incomingVelocity,
        Vector playerVelocity,
        Vector lookDirection,
        Vector targetDirection,
        double charge,
        boolean bot
) {}
