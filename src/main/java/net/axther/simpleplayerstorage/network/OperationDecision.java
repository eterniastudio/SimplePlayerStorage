package net.axther.simpleplayerstorage.network;

/** Server-side disposition for a client mutation operation identifier. */
public enum OperationDecision {
    ACCEPTED,
    DUPLICATE,
    OUT_OF_ORDER,
    INVALID
}
