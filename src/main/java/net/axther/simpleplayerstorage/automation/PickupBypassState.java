package net.axther.simpleplayerstorage.automation;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Ephemeral per-connection held-key state; never persisted as player data. */
public final class PickupBypassState {
    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    private PickupBypassState() {}

    public static boolean update(UUID playerId, long sequence, boolean held) {
        if (playerId == null || sequence <= 0) {
            return false;
        }
        boolean[] accepted = {false};
        STATES.compute(playerId, (ignored, current) -> {
            if (current != null && sequence <= current.sequence) {
                return current;
            }
            accepted[0] = true;
            return new State(sequence, held);
        });
        return accepted[0];
    }

    public static PickupMode effectiveMode(UUID playerId, PickupMode configured) {
        PickupMode safe = configured == null ? PickupMode.DISABLED : configured;
        State state = STATES.get(playerId);
        if (state == null || !state.held) {
            return safe;
        }
        return safe == PickupMode.DISABLED ? PickupMode.ALL_ELIGIBLE_ITEMS : PickupMode.DISABLED;
    }

    public static void clear(UUID playerId) {
        STATES.remove(playerId);
    }

    private record State(long sequence, boolean held) {}
}
