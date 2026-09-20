package com.songoda.ultimatekits.kit;

import org.bukkit.inventory.ItemStack;

public final class PaperItemCodec implements ItemCodec {

    @Override
    public byte[] encode(ItemStack item) {
        return item.serializeAsBytes();
    }

    @Override
    public ItemStack decode(byte[] bytes) {
        return ItemStack.deserializeBytes(bytes);
    }
}
