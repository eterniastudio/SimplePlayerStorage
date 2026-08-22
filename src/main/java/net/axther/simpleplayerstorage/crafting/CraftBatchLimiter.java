package net.axther.simpleplayerstorage.crafting;

/** Resolves a client intent to a hard server-bounded iteration count. */
public final class CraftBatchLimiter {
    private CraftBatchLimiter() {}

    public static int resolve(CraftBatchMode mode, int outputStackSize, int craftable, int serverLimit) {
        if (mode == null || outputStackSize <= 0 || craftable <= 0 || serverLimit <= 0) {
            throw new IllegalArgumentException("craft batch limits must be positive");
        }
        int requested = switch (mode) {
            case ONE -> 1;
            case STACK -> outputStackSize;
            case MAXIMUM -> craftable;
        };
        return Math.min(Math.min(requested, craftable), serverLimit);
    }
}
