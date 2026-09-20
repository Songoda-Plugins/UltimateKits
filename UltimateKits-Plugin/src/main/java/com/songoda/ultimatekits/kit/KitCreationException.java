package com.songoda.ultimatekits.kit;

/**
 * Why a kit could not be created. Callers pick the message; this carries the distinction.
 */
public final class KitCreationException extends IllegalArgumentException {

    public enum Reason {
        INVALID_KEY,
        KIT_EXISTS,
        FILE_EXISTS
    }

    private final transient Reason reason;
    private final String key;

    KitCreationException(Reason reason, String key) {
        super(reason + ": " + key);
        this.reason = reason;
        this.key = key;
    }

    public Reason reason() {
        return reason;
    }

    public String key() {
        return key;
    }
}
