package net.axther.simpleplayerstorage.automation;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Per-player, bounded recursion and cooldown state keyed only by valid inventory slots. */
public final class RefillState {
    private final long cooldownMillis;
    private final Map<Integer, Long> lastAttempts = new HashMap<>();
    private final Set<Integer> activeSlots = new HashSet<>();

    public RefillState(long cooldownMillis) {
        this.cooldownMillis = Math.clamp(cooldownMillis, 1, 60_000);
    }

    synchronized RefillStatus begin(int slot, long nowMillis) {
        if (activeSlots.contains(slot)) {
            return RefillStatus.RECURSIVE;
        }
        long last = lastAttempts.getOrDefault(slot, Long.MIN_VALUE);
        if (last != Long.MIN_VALUE && nowMillis - last < cooldownMillis) {
            return RefillStatus.COOLDOWN;
        }
        activeSlots.add(slot);
        lastAttempts.put(slot, nowMillis);
        return null;
    }

    synchronized void end(int slot) {
        activeSlots.remove(slot);
    }
}
