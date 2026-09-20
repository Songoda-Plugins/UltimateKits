package com.songoda.ultimatekits.gui;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.function.Consumer;

public record MenuButton(ItemStack icon, Consumer<Player> action) {}
