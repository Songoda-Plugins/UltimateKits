---
title: "Kits and menus"
description: "The kit menu, previews, claiming, cooldowns, buying, the roulette animation, the starter kit, and the in-game kit editor."
order: 1
hidden: false
---

# Kits and menus

## The kit menu

<Text color="#fbbf24"><code>/kit</code></Text> opens the kit menu. Each kit shows its display item (an enchanted book if none is set), its title, whether it is free, priced, or available through a link, and its cooldown state for the player.

| Click on a kit | Result |
| --- | --- |
| Left-click (also Shift + left-click) | Opens the [preview](#previews). |
| Right-click | Claims the kit, or starts the [buy flow](#buying-kits). |
| Middle-click (admins only) | Toggles reorder mode. In reorder mode, left-click moves a kit left and right-click moves it right. |

The menu lists every kit that is not hidden. With <Text color="#38bdf8"><code>General.Require Preview Permission</code></Text> on, it lists only kits the player has <Text color="#a78bfa"><code>ultimatekits.preview.&lt;kit&gt;</code></Text> for. Kits the player can neither claim nor buy still appear, with a "rank up" hint.

### Categories

Once you create categories with <Text color="#fbbf24"><code>/kitadmin categories</code></Text> and assign kits to them, <Text color="#fbbf24"><code>/kit</code></Text> opens a category menu first. Categories without a visible kit are left out, and kits without a category are collected under **Other kits**. In the category editor, left-click a category to rename it, middle-click to use the item in your hand as its icon, and right-click to remove it; removing a category keeps its kits.

### Hidden kits

A hidden kit is left out of the menu and out of tab completion. It can still be claimed with <Text color="#fbbf24"><code>/kit &lt;kit&gt;</code></Text> by a player with the claim permission, given by command, bound to a kit block, or opened from a key or crate. Hiding is how you keep a [starter kit](#starter-kit) out of the menu.

## Previews

The preview menu shows what a kit can give, without giving it. Open it from the kit menu, with <Text color="#fbbf24"><code>/previewkit &lt;kit&gt;</code></Text>, by right-clicking a kit block, or by left-clicking with a crate.

- Command rewards appear as paper unless <Text color="#38bdf8"><code>General.Show Commands In Preview</code></Text> is off. Money rewards appear as an item named after the amount.
- A reward that does not always drop gets a "Chance: N%" lore line unless <Text color="#38bdf8"><code>General.Show Chance In Preview</code></Text> is off.
- Display overrides set in the editor replace the reward's own icon, name, and lore. <Text color="#38bdf8"><code>{player}</code></Text> is replaced with the viewer's name, and with PlaceholderAPI installed its placeholders are filled in the lore.
- A kit with a price or link gets a **Buy Now** button; admins also get an **Edit** button that opens the kit editor.

## Claiming a kit

Every claim, purchase, key, crate, command give, and starter kit is checked in this order. Keys, crates, admin gives, and the starter kit skip the permission and cooldown checks.

1. The player has <Text color="#a78bfa"><code>ultimatekits.claim.&lt;kit&gt;</code></Text> (or <Text color="#a78bfa"><code>ultimatekits.buy.&lt;kit&gt;</code></Text> when buying).
2. The kit has at least one reward.
3. The cooldown has run out, or the single-use kit has not been claimed yet.
4. When buying: the kit is for sale, an economy is available, and the player can afford it.
5. The rewards fit in the inventory, if <Text color="#38bdf8"><code>General.Require Inventory Space</code></Text> is on. The starter kit skips this check.
6. No other plugin cancels the give.

Each reward with a chance between 1 and 99 is rolled on its own; rewards with no chance set, or 100, are always given. Items go into the inventory, and armor, heads, elytra, and shields go straight into an empty equipment slot when <Text color="#38bdf8"><code>General.Auto Equip Armor</code></Text> is on. Command rewards run from the console, with <Text color="#38bdf8"><code>{player}</code></Text> replaced by the player's name. Money rewards are paid through the economy.

## Cooldowns and single-use kits

A kit's delay is set in seconds under **General Options** in the kit editor.

| Delay | Result |
| --- | --- |
| <Text color="#34d399"><code>0</code></Text> | No cooldown. |
| A positive number | The player waits that many seconds between claims. |
| <Text color="#34d399"><code>-1</code></Text> | Single use: each player can claim the kit once, ever. |

Cooldowns are stored in the database and survive restarts. Only a player's own claim or purchase starts a cooldown; keys, crates, admin gives, and the starter kit do not.

## Buying kits

A kit is for sale when it has a price or a store link, set under **Selling Options** in the editor. A kit has one or the other, never both; setting one clears the other.

- A player who has the kit's claim permission gets it for free, even when it has a price.
- Anyone else needs <Text color="#a78bfa"><code>ultimatekits.buy.&lt;kit&gt;</code></Text>.
- A **link** kit sends the player the link in chat. Nothing is charged or given in-game.
- A **priced** kit opens a confirmation menu, then charges the price and gives the kit. Buying respects the cooldown.

Prices need Vault and an economy plugin. Without one, the editor refuses to set a price, and a priced kit tells players it cannot be bought. <Text color="#38bdf8"><code>General.Currency Symbol</code></Text> sets the symbol shown in front of prices and money rewards. A price of zero or less is treated as not for sale.

## Roulette

Toggle **Kit Animation** in the kit editor to switch a kit between no animation and the roulette. A roulette kit gives exactly one reward per spin: a strip of the kit's rewards scrolls past and slows down on the winner. Rewards with a higher chance are more likely to win; rewards with no chance set count as 100.

- The player cannot close the menu while it spins.
- <Text color="#38bdf8"><code>General.Roulette Duration Multiplier</code></Text> stretches or shortens the spin. <Text color="#34d399"><code>1.0</code></Text> is the default length.
- A key or crate with a kit multiplier spins once per multiple, back to back. Its item count does not apply to a roulette kit.
- With <Text color="#38bdf8"><code>General.Require Inventory Space</code></Text> on, the player needs one free slot per spin.

## Starter kit

Set <Text color="#38bdf8"><code>General.Starter Kit</code></Text> in <Text color="#38bdf8"><code>config.yml</code></Text> to a kit key, and every player gets that kit on their first join. The starter kit ignores permission, cooldown, and inventory space. If the key names no kit, a warning is logged at startup and on reload, and nothing is given. Mark the kit hidden so it does not also appear in <Text color="#fbbf24"><code>/kit</code></Text>.

## The kit editor

Open it with <Text color="#fbbf24"><code>/kitadmin createkit &lt;name&gt;</code></Text>, <Text color="#fbbf24"><code>/kitadmin edit &lt;kit&gt;</code></Text>, the **Edit** button in a preview, or the block editor. The middle four rows are the kit's item area, with room for 32 rewards; the bottom row holds the buttons.

**Item moving mode** is the default. The item area is the kit: drag items in to add them, take them out to remove them, and close the editor to save. Your own inventory is never touched by the editor.

### Items from other plugins

Kit rewards are saved as Paper item stacks, including their item data. UltimateKits has no dedicated Nexo, Oraxen, ItemsAdder, or other custom-item-provider integration. Try provider-created items in a test kit on the same server versions you plan to use; check that the provider still recognizes the item after saving, restarting, previewing, and giving the kit.

**Item editing mode** locks the item area and lets you change each reward:

| Click on a reward | Result |
| --- | --- |
| Shift + left-click / Shift + right-click | Raises or lowers the chance in steps of 5 percent. 100 means always given. |
| Left-click | Sets a display item, by material name. |
| Middle-click | Sets a display name. |
| Right-click | Sets a display lore. |

| Button | What it does |
| --- | --- |
| **General Options** | Delay, category, and **Destroy Kit**, which deletes the kit and unbinds its kit blocks after you type the kit key to confirm. |
| **Selling Options** | Price, store link, or not for sale. |
| **GUI Options** | Title, display item (from your hand), and hidden. |
| **Add Command** | Adds a console command reward. A leading slash is removed. |
| **Add Economy** | Adds a money reward. |
| **Clone Kit** | Copies the kit under a new name. |
| **Kit Animation** | Switches between no animation and the roulette. |

Options that ask for text are answered in chat. Type <Text color="#38bdf8"><code>cancel</code></Text> to back out. Changes made in the editor take effect immediately; no reload or restart is needed.

<Callout variant="warning">
**Two admins editing the same kit do not merge their changes.** Each editor saves its own item area when it closes, so the last one closed wins.
</Callout>
