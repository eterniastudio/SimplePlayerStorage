package net.axther.simpleplayerstorage.rules;

public enum DepositPolicy {
    MANUAL_ALLOW(true),
    MANUAL_DENY(false),
    AUTOMATIC_ALLOW(true),
    AUTOMATIC_DENY(false);

    private final boolean defaultAllowed;

    DepositPolicy(boolean defaultAllowed) {
        this.defaultAllowed = defaultAllowed;
    }

    public boolean defaultAllowed() {
        return defaultAllowed;
    }
}
