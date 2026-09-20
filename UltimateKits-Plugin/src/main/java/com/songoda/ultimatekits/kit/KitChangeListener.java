package com.songoda.ultimatekits.kit;

/**
 * Notified when a kit's definition is written, so what a kit block says about it can follow.
 */
@FunctionalInterface
public interface KitChangeListener {

    void onKitChanged(String kitKey);
}
