package com.songoda.ultimatekits.api.give;

/**
 * What triggered a kit to be given to a player.
 */
public enum GiveSource {

    /**
     * The player claimed the kit themselves, subject to cooldown.
     */
    CLAIM,

    /**
     * The player bought the kit through the server's economy or an external link.
     */
    PURCHASE,

    /**
     * The kit was given by opening a key.
     */
    KEY,

    /**
     * The kit was given by opening a crate.
     */
    CRATE,

    /**
     * The kit was given by a console or player command.
     */
    COMMAND,

    /**
     * The kit was given automatically as a new player's starter kit.
     */
    STARTER
}
