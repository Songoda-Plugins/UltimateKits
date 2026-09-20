package com.songoda.ultimatekits.block;

import com.songoda.ultimatekits.api.block.KitBlockType;
import com.songoda.ultimatekits.block.KitBlockInteraction.Outcome;
import org.bukkit.event.block.Action;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

class KitBlockInteractionTest {

    private static final boolean MAIN_HAND = true;
    private static final boolean OFF_HAND = false;
    private static final boolean SNEAKING = true;
    private static final boolean STANDING = false;
    private static final boolean WITH_KEY = true;
    private static final boolean NO_KEY = false;
    private static final boolean ADMIN = true;
    private static final boolean PLAYER = false;

    @Test
    void previewBlockPreviewsOnEitherClick() {
        assertThat(decide(KitBlockType.PREVIEW, Action.LEFT_CLICK_BLOCK, STANDING, NO_KEY, PLAYER, MAIN_HAND))
                .isEqualTo(Outcome.PREVIEW);
        assertThat(decide(KitBlockType.PREVIEW, Action.RIGHT_CLICK_BLOCK, STANDING, NO_KEY, PLAYER, MAIN_HAND))
                .isEqualTo(Outcome.PREVIEW);
    }

    @Test
    void crateBlockRedeemsAKeyOnLeftClickWhenOneIsHeld() {
        assertThat(decide(KitBlockType.CRATE, Action.LEFT_CLICK_BLOCK, STANDING, WITH_KEY, PLAYER, MAIN_HAND))
                .isEqualTo(Outcome.REDEEM_KEY);
    }

    @Test
    void crateBlockAsksForAKeyOnLeftClickWithoutOne() {
        assertThat(decide(KitBlockType.CRATE, Action.LEFT_CLICK_BLOCK, STANDING, NO_KEY, PLAYER, MAIN_HAND))
                .isEqualTo(Outcome.NEED_KEY);
    }

    @Test
    void crateBlockPreviewsOnRightClickEvenWithAKey() {
        assertThat(decide(KitBlockType.CRATE, Action.RIGHT_CLICK_BLOCK, STANDING, WITH_KEY, PLAYER, MAIN_HAND))
                .isEqualTo(Outcome.PREVIEW);
    }

    @Test
    void claimBlockClaimsOnLeftClickAndPreviewsOnRightClick() {
        assertThat(decide(KitBlockType.CLAIM, Action.LEFT_CLICK_BLOCK, STANDING, NO_KEY, PLAYER, MAIN_HAND))
                .isEqualTo(Outcome.CLAIM_OR_BUY);
        assertThat(decide(KitBlockType.CLAIM, Action.RIGHT_CLICK_BLOCK, STANDING, NO_KEY, PLAYER, MAIN_HAND))
                .isEqualTo(Outcome.PREVIEW);
    }

    @ParameterizedTest
    @EnumSource(KitBlockType.class)
    void sneakRightClickOpensTheBlockEditorForAnAdminWhateverTheType(KitBlockType type) {
        assertThat(decide(type, Action.RIGHT_CLICK_BLOCK, SNEAKING, NO_KEY, ADMIN, MAIN_HAND))
                .isEqualTo(Outcome.OPEN_BLOCK_EDITOR);
    }

    @ParameterizedTest
    @EnumSource(KitBlockType.class)
    void sneakLeftClickIsIgnoredSoAdminsCanBreakTheBlock(KitBlockType type) {
        assertThat(decide(type, Action.LEFT_CLICK_BLOCK, SNEAKING, WITH_KEY, ADMIN, MAIN_HAND))
                .isEqualTo(Outcome.IGNORE);
    }

    @Test
    void sneakRightClickWithoutAdminIsAnOrdinaryRightClick() {
        assertThat(decide(KitBlockType.CLAIM, Action.RIGHT_CLICK_BLOCK, SNEAKING, NO_KEY, PLAYER, MAIN_HAND))
                .isEqualTo(Outcome.PREVIEW);
    }

    @ParameterizedTest
    @EnumSource(Action.class)
    void theOffHandNeverActs(Action click) {
        assertThat(decide(KitBlockType.CLAIM, click, STANDING, WITH_KEY, ADMIN, OFF_HAND))
                .isEqualTo(Outcome.IGNORE);
        assertThat(decide(KitBlockType.CLAIM, click, SNEAKING, WITH_KEY, ADMIN, OFF_HAND))
                .isEqualTo(Outcome.IGNORE);
    }

    @Test
    void clicksThatAreNotOnABlockAreIgnored() {
        assertThat(decide(KitBlockType.CLAIM, Action.LEFT_CLICK_AIR, STANDING, NO_KEY, PLAYER, MAIN_HAND))
                .isEqualTo(Outcome.IGNORE);
        assertThat(decide(KitBlockType.CLAIM, Action.RIGHT_CLICK_AIR, STANDING, NO_KEY, PLAYER, MAIN_HAND))
                .isEqualTo(Outcome.IGNORE);
        assertThat(decide(KitBlockType.CRATE, Action.PHYSICAL, STANDING, WITH_KEY, PLAYER, MAIN_HAND))
                .isEqualTo(Outcome.IGNORE);
    }

    private static Outcome decide(KitBlockType type, Action click, boolean sneaking, boolean holdingKey,
                                  boolean admin, boolean mainHand) {
        return KitBlockInteraction.decide(type, click, sneaking, holdingKey, admin, mainHand);
    }
}
