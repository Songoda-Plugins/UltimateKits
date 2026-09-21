package com.songoda.ultimatekits.gui.admin;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class EditorLayoutTest {

    /**
     * Spelled out rather than derived, so the test disagrees with the code when the code changes.
     */
    @Test
    void theItemAreaIsTheThirtyTwoSlotsOfSpecFiveSix() {
        assertThat(EditorLayout.itemSlots()).containsExactly(
                10, 11, 12, 13, 14, 15, 16,
                18, 19, 20, 21, 22, 23, 24, 25, 26,
                27, 28, 29, 30, 31, 32, 33, 34, 35,
                37, 38, 39, 40, 41, 42, 43);
    }

    @Test
    void itemSlotsAndIsItemSlotAgreeOnEverySlotOfTheMenu() {
        Set<Integer> listed = IntStream.of(EditorLayout.itemSlots()).boxed().collect(Collectors.toSet());

        for (int slot = 0; slot < EditorLayout.SIZE; slot++) {
            assertThat(EditorLayout.isItemSlot(slot)).as("slot " + slot).isEqualTo(listed.contains(slot));
            assertThat(EditorLayout.indexOfItemSlot(slot) >= 0).as("index of slot " + slot)
                    .isEqualTo(listed.contains(slot));
        }
    }

    @Test
    void theItemSlotsAreHandedOutAsACopy() {
        int[] slots = EditorLayout.itemSlots();
        slots[0] = -1;

        assertThat(EditorLayout.itemSlots()[0]).isEqualTo(10);
    }

    @Test
    void theCornersOfTheItemAreaAreNotItemSlots() {
        assertThat(EditorLayout.isItemSlot(17)).isFalse();
        assertThat(EditorLayout.isItemSlot(36)).isFalse();
        assertThat(EditorLayout.isItemSlot(9)).isFalse();
        assertThat(EditorLayout.isItemSlot(44)).isFalse();
    }

    @Test
    void noFunctionSlotIsAnItemSlot() {
        int[] functions = {EditorLayout.SLOT_BACK, EditorLayout.SLOT_INFO, EditorLayout.SLOT_EXIT,
                EditorLayout.SLOT_GENERAL, EditorLayout.SLOT_SELLING, EditorLayout.SLOT_GUI,
                EditorLayout.SLOT_FUNCTION_MODE, EditorLayout.SLOT_ADD_COMMAND, EditorLayout.SLOT_ADD_MONEY,
                EditorLayout.SLOT_CLONE, EditorLayout.SLOT_ANIMATION};

        assertThat(functions).doesNotHaveDuplicates();
        assertThat(Arrays.stream(functions).anyMatch(EditorLayout::isItemSlot)).isFalse();
        assertThat(Arrays.stream(functions).allMatch(slot -> slot >= 0 && slot < EditorLayout.SIZE)).isTrue();
    }

    @Test
    void theFilledSlotsAreEveryRemainingSlotBelowTheTopRow() {
        assertThat(EditorLayout.filledSlots()).containsExactly(9, 17, 36, 44, 53);
    }
}
