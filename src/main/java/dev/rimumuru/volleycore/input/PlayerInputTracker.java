package dev.rimumuru.volleycore.input;

import org.bukkit.entity.Player;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class PlayerInputTracker {

    private static final long DUPLICATE_WINDOW_MILLIS = 35L;
    private static final long ACTIVE_WINDOW_MILLIS = 180L;
    private static final long HOLD_CHAIN_MILLIS = 420L;

    private final Map<UUID, EnumMap<InputAction, InputState>> states = new HashMap<>();

    public boolean record(Player player, InputAction action) {
        long now = System.currentTimeMillis();
        InputState state = states
                .computeIfAbsent(player.getUniqueId(), ignored -> new EnumMap<>(InputAction.class))
                .computeIfAbsent(action, ignored -> new InputState());
        boolean distinct = now - state.lastAt > DUPLICATE_WINDOW_MILLIS;
        if (now - state.lastAt <= HOLD_CHAIN_MILLIS) {
            state.repeats++;
        } else {
            state.repeats = 1;
        }
        state.lastAt = now;
        state.activeUntil = now + ACTIVE_WINDOW_MILLIS;
        return distinct;
    }

    public boolean isActive(Player player, InputAction action) {
        InputState state = state(player, action);
        return state != null && System.currentTimeMillis() <= state.activeUntil;
    }

    public boolean isHolding(Player player, InputAction action) {
        InputState state = state(player, action);
        return state != null && isActive(player, action) && state.repeats >= 2;
    }

    public void clear(UUID playerId) {
        states.remove(playerId);
    }

    private InputState state(Player player, InputAction action) {
        EnumMap<InputAction, InputState> playerStates = states.get(player.getUniqueId());
        return playerStates == null ? null : playerStates.get(action);
    }

    private static final class InputState {
        private long lastAt;
        private long activeUntil;
        private int repeats;
    }
}
