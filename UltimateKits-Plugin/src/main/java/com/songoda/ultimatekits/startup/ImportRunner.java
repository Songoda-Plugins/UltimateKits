package com.songoda.ultimatekits.startup;

import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Runs the first importer that applies and stops there, so two importers can never fill the same
 * empty server twice. A failing importer is logged and never stops the plugin from enabling.
 */
public final class ImportRunner {

    private final List<KitImporter> importers;
    private final Logger log;

    public ImportRunner(List<KitImporter> importers, Logger log) {
        this.importers = List.copyOf(importers);
        this.log = log;
    }

    public void runAll() {
        for (KitImporter importer : importers) {
            if (!applies(importer)) {
                continue;
            }
            run(importer);
            return;
        }
    }

    private boolean applies(KitImporter importer) {
        try {
            return importer.applies();
        } catch (RuntimeException e) {
            log.log(Level.WARNING, e, () -> name(importer) + " could not decide whether it applies; skipping it");
            return false;
        }
    }

    /**
     * A failure after the importer claimed the startup is not handed on to the next one: it may
     * have imported half its kits, and a second importer would import on top of them.
     */
    private void run(KitImporter importer) {
        try {
            importer.run();
        } catch (RuntimeException e) {
            log.log(Level.WARNING, e, () -> name(importer) + " failed; the server starts with the kits it managed to import");
        }
    }

    private static String name(KitImporter importer) {
        return importer.getClass().getSimpleName();
    }
}
