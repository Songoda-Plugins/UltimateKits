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

    /**
     * The language key that tells the admin what went wrong. It lives here so the command and the
     * editor cannot drift apart on which message belongs to which reason.
     */
    public String messageKey() {
        return switch (reason) {
            case INVALID_KEY -> "Commands.Invalid Kit Name";
            case KIT_EXISTS -> "Commands.Kit Exists";
            case FILE_EXISTS -> "Commands.Kit File Exists";
        };
    }
}
