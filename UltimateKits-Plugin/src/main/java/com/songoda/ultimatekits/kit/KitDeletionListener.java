package com.songoda.ultimatekits.kit;

/**
 * Notified when a kit is really deleted, so records keyed by its key can be dropped. It never
 * fires for a kit that merely failed to load.
 */
@FunctionalInterface
public interface KitDeletionListener {

    void onKitDeleted(String kitKey);
}
