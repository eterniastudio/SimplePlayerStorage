package net.axther.simpleplayerstorage.network;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bounded, expiring replay guard for monotonically increasing client operation identifiers.
 */
public final class OperationTracker {
    private final int maxEntries;
    private final long expirationMillis;
    private final LinkedHashMap<Long, Long> recentOperations = new LinkedHashMap<>();
    private long highestAccepted;
    private long duplicateRejections;

    public OperationTracker(int maxEntries, long expirationMillis) {
        if (maxEntries <= 0 || expirationMillis <= 0) {
            throw new IllegalArgumentException("Replay cache size and expiration must be positive");
        }
        this.maxEntries = maxEntries;
        this.expirationMillis = expirationMillis;
    }

    public synchronized OperationDecision accept(long operationId, long nowMillis) {
        if (operationId <= 0) {
            return OperationDecision.INVALID;
        }

        purgeExpired(nowMillis);
        if (recentOperations.containsKey(operationId)) {
            duplicateRejections++;
            return OperationDecision.DUPLICATE;
        }
        if (operationId <= highestAccepted) {
            return OperationDecision.OUT_OF_ORDER;
        }

        highestAccepted = operationId;
        recentOperations.put(operationId, saturatingAdd(nowMillis, expirationMillis));
        while (recentOperations.size() > maxEntries) {
            Iterator<Long> iterator = recentOperations.keySet().iterator();
            iterator.next();
            iterator.remove();
        }
        return OperationDecision.ACCEPTED;
    }

    public synchronized int recentSize() {
        return recentOperations.size();
    }

    public synchronized long duplicateRejections() {
        return duplicateRejections;
    }

    private void purgeExpired(long nowMillis) {
        Iterator<Map.Entry<Long, Long>> iterator = recentOperations.entrySet().iterator();
        while (iterator.hasNext()) {
            if (iterator.next().getValue() <= nowMillis) {
                iterator.remove();
            }
        }
    }

    private static long saturatingAdd(long left, long right) {
        return left > Long.MAX_VALUE - right ? Long.MAX_VALUE : left + right;
    }
}
