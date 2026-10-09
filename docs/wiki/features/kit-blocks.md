---
title: "Kit blocks"
description: "Bind a kit to a block in the world, choose what a click does, and decorate it with a hologram, a floating display item, and particles."
order: 2
hidden: false
---

# Kit blocks

A kit block is any block bound to a kit. Players click it to preview, claim, or open the kit with a key. Kit blocks are stored in the database and survive restarts.

## Create and remove a kit block

1. Look at the block, up to 200 blocks away.
2. Run <Text color="#fbbf24"><code>/kitadmin set &lt;kit&gt;</code></Text>. The block becomes a **Preview** block with every decoration on.
3. Sneak and right-click it, or run <Text color="#fbbf24"><code>/kitadmin edit</code></Text> while looking at it, to open the block editor.

To remove it, look at it and run <Text color="#fbbf24"><code>/kitadmin remove</code></Text>, or break it while sneaking. Only admins can break a kit block, and only while sneaking; anyone else's break is cancelled. A break that a protection plugin cancels leaves the binding in place. Players also cannot place blocks against a kit block.

## Block types

Switch the type with **Switch kit type** in the block editor. It cycles Preview, Crate, Claim.

| Type | Left-click | Right-click |
| --- | --- | --- |
| **Preview** | Opens the preview. | Opens the preview. |
| **Claim** | Claims the kit, or starts the [buy flow](kits.md#buying-kits). | Opens the preview. |
| **Crate** | With a matching [key](keys-and-crates.md#keys) in the main hand: gives the kit and uses up one key. Without one: tells the player they need the right key. | Opens the preview. |

Sneaking + left-click does nothing, and sneaking + right-click opens the block editor for admins. A player holding a [crate item](keys-and-crates.md#crates) opens the crate instead of using the block.

Kit blocks work inside regions that deny interaction, because using one changes nothing in the world.

## Decorations

Open **Decor Options** in the block editor to toggle each decoration for that block.

| Decoration | What it shows | Settings |
| --- | --- | --- |
| **Hologram** | Floating text above the block: by default the kit title, the action line for the block type, and the preview hint. | <Text color="#38bdf8"><code>Hologram.Lines</code></Text> in <Text color="#38bdf8"><code>config.yml</code></Text>; text in the <Text color="#38bdf8"><code>Hologram</code></Text> section of <Text color="#38bdf8"><code>lang.yml</code></Text>. |
| **Display items** | A floating item above the block that cycles through the kit's item rewards every 1.5 seconds. It cannot be picked up by players or hoppers. | — |
| **Display item override** | Shows only the kit's own display item instead of cycling. | Set the display item under **GUI Options** in the kit editor. |
| **Particles** | A burst of particles above the block four times a second. | <Text color="#38bdf8"><code>Particles.Type</code></Text> and <Text color="#38bdf8"><code>Particles.Amount</code></Text>. |

The hologram's action line depends on the block: **Claim** blocks show the claim line, the price, or the link line; **Crate** blocks tell players to left-click with a key; **Preview** blocks have no action line. See [Hologram settings](../configuration/index.md#hologram) to change the layout.

<Hint>
  After changing hologram or particle settings, <Text color="#fbbf24"><code>/kitadmin reload</code></Text> refreshes the decorations of every kit block in a loaded chunk.
</Hint>
