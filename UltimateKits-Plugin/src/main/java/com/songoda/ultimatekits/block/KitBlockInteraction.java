package com.songoda.ultimatekits.block;

import com.songoda.ultimatekits.api.block.KitBlockType;
import org.bukkit.event.block.Action;

/**
 * What a click on a kit block means (feature spec 3.5). Pure so every row of that table is a
 * test rather than a server session.
 */
public final class KitBlockInteraction {

    public enum Outcome {
        PREVIEW,
        CLAIM_OR_BUY,
        REDEEM_KEY,
        NEED_KEY,
        OPEN_BLOCK_EDITOR,
        IGNORE
    }

    private KitBlockInteraction() {
    }

    public static Outcome decide(KitBlockType type, Action click, boolean sneaking, boolean holdingKey,
                                 boolean admin, boolean mainHand) {
        if (!mainHand) {
            return Outcome.IGNORE;
        }
        if (click == Action.RIGHT_CLICK_BLOCK) {
            return rightClick(sneaking, admin);
        }
        if (click != Action.LEFT_CLICK_BLOCK || sneaking) {
            return Outcome.IGNORE;
        }
        return leftClick(type, holdingKey);
    }

    private static Outcome rightClick(boolean sneaking, boolean admin) {
        return sneaking && admin ? Outcome.OPEN_BLOCK_EDITOR : Outcome.PREVIEW;
    }

    private static Outcome leftClick(KitBlockType type, boolean holdingKey) {
        return switch (type) {
            case PREVIEW -> Outcome.PREVIEW;
            case CRATE -> holdingKey ? Outcome.REDEEM_KEY : Outcome.NEED_KEY;
            case CLAIM -> Outcome.CLAIM_OR_BUY;
        };
    }
}
