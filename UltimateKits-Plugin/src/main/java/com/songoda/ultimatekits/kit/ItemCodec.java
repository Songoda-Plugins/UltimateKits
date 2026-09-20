package com.songoda.ultimatekits.kit;

import org.bukkit.inventory.ItemStack;

public interface ItemCodec {

    byte[] encode(ItemStack item);

    ItemStack decode(byte[] bytes);
}
