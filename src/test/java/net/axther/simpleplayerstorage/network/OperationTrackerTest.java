package net.axther.simpleplayerstorage.network;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class OperationTrackerTest {
    @Test
    void duplicateOperationIdIsRejectedWithoutGrowingTheCache() {
        OperationTracker tracker = new OperationTracker(4, 1_000);

        assertEquals(OperationDecision.ACCEPTED, tracker.accept(1, 100));
        assertEquals(OperationDecision.DUPLICATE, tracker.accept(1, 101));
        assertEquals(1, tracker.recentSize());
        assertEquals(1, tracker.duplicateRejections());
    }

    @Test
    void outOfOrderOperationIsRejectedEvenAfterItsCacheEntryExpires() {
        OperationTracker tracker = new OperationTracker(2, 10);

        assertEquals(OperationDecision.ACCEPTED, tracker.accept(10, 100));
        assertEquals(OperationDecision.ACCEPTED, tracker.accept(12, 101));
        assertEquals(OperationDecision.OUT_OF_ORDER, tracker.accept(11, 102));
        assertEquals(OperationDecision.OUT_OF_ORDER, tracker.accept(10, 200));
        assertEquals(OperationDecision.ACCEPTED, tracker.accept(13, 201));
    }

    @Test
    void recentOperationCacheNeverExceedsConfiguredBound() {
        OperationTracker tracker = new OperationTracker(2, 10_000);

        tracker.accept(1, 100);
        tracker.accept(2, 101);
        tracker.accept(3, 102);

        assertEquals(2, tracker.recentSize());
    }

    @Test
    void nonPositiveOperationIdsAreInvalid() {
        OperationTracker tracker = new OperationTracker(2, 10);

        assertEquals(OperationDecision.INVALID, tracker.accept(0, 100));
        assertEquals(OperationDecision.INVALID, tracker.accept(-1, 100));
    }
}
