package com.songoda.ultimatekits.startup;

/**
 * A one-off source of kits, consulted once per startup. The migration stage adds importers for
 * the legacy files and for other kit plugins without changing anything around them.
 */
public interface KitImporter {

    /**
     * Returns whether this importer has something to contribute to this server.
     *
     * @return true if the importer should run
     */
    boolean applies();

    /**
     * Imports the kits this importer knows about.
     */
    void run();
}
