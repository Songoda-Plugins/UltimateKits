---
title: "Keys and crates"
description: "Hand out key and crate items that give a kit, or part of it, without permission or cooldown."
order: 3
hidden: false
---

# Keys and crates

Keys and crates are items that give a kit. Holding one is the permission: they skip the kit's claim permission and its cooldown, and they do not start a cooldown. The inventory-space check still applies. The item is only used up once the kit has been given, so a refused give keeps it.

Both come in types defined in <Text color="#38bdf8"><code>keys.yml</code></Text> and <Text color="#38bdf8"><code>crates.yml</code></Text>. A type sets how much of the kit the item gives:

| Field | Meaning |
| --- | --- |
| <Text color="#38bdf8"><code>Item Count</code></Text> | How many of the kit's rewards are given. After each reward's chance is rolled, a random selection of this many is kept. <Text color="#34d399"><code>0</code></Text> gives all of them. |
| <Text color="#38bdf8"><code>Kit Multiplier</code></Text> | How many times the kit is rolled. |
| <Text color="#38bdf8"><code>Glow</code></Text> | Keys only. Adds an enchantment glint to the item. |

The shipped types are the same for keys and crates:

| Type | Item Count | Kit Multiplier | Glow (keys) |
| --- | --- | --- | --- |
| <Text color="#38bdf8"><code>Regular</code></Text> | <Text color="#34d399"><code>3</code></Text> | <Text color="#34d399"><code>1</code></Text> | <Text color="#34d399"><code>false</code></Text> |
| <Text color="#38bdf8"><code>Ultra</code></Text> | <Text color="#34d399"><code>0</code></Text> (all) | <Text color="#34d399"><code>1</code></Text> | <Text color="#34d399"><code>true</code></Text> |
| <Text color="#38bdf8"><code>Insane</code></Text> | <Text color="#34d399"><code>0</code></Text> (all) | <Text color="#34d399"><code>2</code></Text> | <Text color="#34d399"><code>true</code></Text> |

For a [roulette](kits.md#roulette) kit, the multiplier is the number of spins and the item count does not apply.

<h2 id="keys">Keys</h2>

```text
/kitadmin key <kit|all> <key> <player|all> [amount]
```

A key opens one kit, or any kit when given with <Text color="#38bdf8"><code>all</code></Text> as the kit. To use it, hold it in the main hand and left-click a [kit block](kit-blocks.md) of type **Crate** for that kit. A key for a different kit is refused.

The key item is a <Text color="#8b5cf6"><code>TRIPWIRE_HOOK</code></Text> by default; change <Text color="#38bdf8"><code>General.Key Material</code></Text> in <Text color="#38bdf8"><code>config.yml</code></Text>. Keys cannot be placed as blocks.

<h2 id="crates">Crates</h2>

```text
/kitadmin crate <player|all> <kit> <crate> [amount]
```

A crate is a chest item for one kit. Right-click with it anywhere, in the air or at a block, to open it. Left-click with it to preview the kit. The chest is never placed.

## Removing a type

If you remove a type from <Text color="#38bdf8"><code>keys.yml</code></Text> or <Text color="#38bdf8"><code>crates.yml</code></Text>, items of that type already in players' hands stop working and tell the player to ask an administrator. Add the type back to make them usable again. A crate whose kit was deleted reports that the kit does not exist.

See [Kits, keys, and crates files](../configuration/kits-keys-crates.md#keysyml-and-cratesyml) for the file format.
