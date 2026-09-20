package com.songoda.ultimatekits.block;

import com.songoda.ultimatekits.api.block.KitBlock;

/**
 * Notified when a kit block is bound, changed or unbound, so decorations can follow.
 */
public interface KitBlockChangeListener {

    void onBound(KitBlock block);

    void onChanged(KitBlock block);

    void onUnbound(KitBlock block);
}
