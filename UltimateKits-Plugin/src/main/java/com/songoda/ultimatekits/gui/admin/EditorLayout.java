package com.songoda.ultimatekits.gui.admin;

import java.util.stream.IntStream;

/**
 * Where everything sits in the kit editor (feature spec 5.6). The function bar is the editor's own
 * bottom row rather than the player's hotbar, because the editor never touches the admin's
 * inventory (design 6.1).
 */
public final class EditorLayout {

    public static final int ROWS = 6;
    public static final int SIZE = ROWS * 9;

    public static final int SLOT_BACK = 0;
    public static final int SLOT_INFO = 4;
    public static final int SLOT_EXIT = 8;

    public static final int SLOT_GENERAL = 45;
    public static final int SLOT_SELLING = 46;
    public static final int SLOT_GUI = 47;
    public static final int SLOT_FUNCTION_MODE = 48;
    public static final int SLOT_ADD_COMMAND = 49;
    public static final int SLOT_ADD_MONEY = 50;
    public static final int SLOT_CLONE = 51;
    public static final int SLOT_ANIMATION = 52;

    private static final int FIRST_ITEM_SLOT = 10;
    private static final int LAST_ITEM_SLOT = 43;
    private static final int[] BLOCKED = {17, 36};

    private static final int[] ITEM_SLOTS = IntStream.rangeClosed(FIRST_ITEM_SLOT, LAST_ITEM_SLOT)
            .filter(slot -> IntStream.of(BLOCKED).noneMatch(blocked -> blocked == slot))
            .toArray();

    private EditorLayout() {
    }

    public static int[] itemSlots() {
        return ITEM_SLOTS.clone();
    }

    /**
     * Which reward a grid slot holds while the grid is locked, where the rewards fill the item
     * area in order; -1 when the slot is not part of the item area.
     */
    public static int indexOfItemSlot(int rawSlot) {
        for (int i = 0; i < ITEM_SLOTS.length; i++) {
            if (ITEM_SLOTS[i] == rawSlot) {
                return i;
            }
        }
        return -1;
    }

    public static boolean isItemSlot(int rawSlot) {
        return IntStream.of(ITEM_SLOTS).anyMatch(slot -> slot == rawSlot);
    }

    /**
     * The slots of the four item rows that are not item slots, plus the one spare slot of the
     * function bar; the menu fills them so the item area has a visible edge.
     */
    public static int[] filledSlots() {
        return IntStream.range(9, SIZE)
                .filter(slot -> !isItemSlot(slot))
                .filter(slot -> slot < SLOT_GENERAL || slot > SLOT_ANIMATION)
                .toArray();
    }
}
