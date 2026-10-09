---
title: "Kits, keys & crates files"
description: "The format of kits/*.yml, keys.yml, crates.yml, and categories.yml."
order: 1
hidden: false
---

# Kits, keys, and crates files

These files are written by the in-game editors and by the plugin's defaults. You can edit them by hand, but the kit editor is the safer route for kits: it encodes items for you and applies changes without a restart.

## kits/&lt;kit&gt;.yml

Each kit is its own file. Saving one kit never rewrites another file. The file name is the kit key: lower-case letters, digits, <Text color="#38bdf8"><code>-</code></Text> and <Text color="#38bdf8"><code>_</code></Text>, at most 32 characters. A file with any other name, or with rewards that cannot be read, is skipped with a warning in the console and left untouched.

```yaml
Title: "Starter Tools"
Delay: 300
Price: 150.0
Hidden: false
Category: "tools"
Animation: NONE
Order: 0
Items:
  - Item: "<encoded item>"
  - Command: "eco give {player} 50"
    Chance: 25
  - Money: "100"
    Display Name: "Pocket money"
```

| Key | Meaning |
| --- | --- |
| <Text color="#38bdf8"><code>Title</code></Text> | Name shown in menus and holograms. Without one, the name is built from the key: <Text color="#38bdf8"><code>better_tools</code></Text> becomes "Better Tools". |
| <Text color="#38bdf8"><code>Delay</code></Text> | Cooldown in seconds. <Text color="#34d399"><code>0</code></Text> is none, <Text color="#34d399"><code>-1</code></Text> makes the kit single use. |
| <Text color="#38bdf8"><code>Price</code></Text> | Price in the server economy. Leave it out when the kit is not sold for money. |
| <Text color="#38bdf8"><code>Link</code></Text> | Store link sent to buyers. Ignored when <Text color="#38bdf8"><code>Price</code></Text> is set. |
| <Text color="#38bdf8"><code>Hidden</code></Text> | Leaves the kit out of the kit menu and tab completion. |
| <Text color="#38bdf8"><code>Display Item</code></Text> | Icon in the kit menu and the display item override on kit blocks. |
| <Text color="#38bdf8"><code>Category</code></Text> | Key of a category in <Text color="#38bdf8"><code>categories.yml</code></Text>. |
| <Text color="#38bdf8"><code>Animation</code></Text> | <Text color="#8b5cf6"><code>NONE</code></Text> or <Text color="#8b5cf6"><code>ROULETTE</code></Text>. |
| <Text color="#38bdf8"><code>Order</code></Text> | Position in the kit menu, lowest first. Ties are sorted by key. Reorder mode in the menu sets it for you. |
| <Text color="#38bdf8"><code>Items</code></Text> | The rewards, each with exactly one of <Text color="#38bdf8"><code>Item</code></Text>, <Text color="#38bdf8"><code>Command</code></Text>, or <Text color="#38bdf8"><code>Money</code></Text>. |

Each reward can also carry <Text color="#38bdf8"><code>Chance</code></Text> (1 to 99 percent; left out means always given), <Text color="#38bdf8"><code>Display Item</code></Text>, <Text color="#38bdf8"><code>Display Name</code></Text>, and <Text color="#38bdf8"><code>Display Lore</code></Text>. <Text color="#38bdf8"><code>Item</code></Text> is the item in Paper's binary format, Base64-encoded, so add item rewards with the editor rather than by hand. <Text color="#38bdf8"><code>Command</code></Text> is run from the console without a leading slash; <Text color="#38bdf8"><code>{player}</code></Text> is replaced with the player's name.

<Callout variant="warning">
**Avoid <Text color="#38bdf8"><code>": "</code></Text> (colon followed by a space) inside a list entry**, such as a command or a lore line. The current configuration library can read such an entry back as a key and value instead of text, which garbles it on the next save. Write the colon without the space, or rephrase. This also applies to commands and lore typed into the kit editor.
</Callout>

Restart the server after editing kit files; <Text color="#fbbf24"><code>/kitadmin reload</code></Text> does not re-read them.

<h2 id="keysyml-and-cratesyml">keys.yml and crates.yml</h2>

```yaml
Keys:
  Regular:
    Item Count: 3
    Kit Multiplier: 1
    Glow: false
  Ultra:
    Item Count: 0
    Kit Multiplier: 1
    Glow: true
  Insane:
    Item Count: 0
    Kit Multiplier: 2
    Glow: true
```

<Text color="#38bdf8"><code>crates.yml</code></Text> has the same shape under <Text color="#38bdf8"><code>Crates</code></Text>, without <Text color="#38bdf8"><code>Glow</code></Text>. The entry name is the type name used in <Text color="#fbbf24"><code>/kitadmin key</code></Text> and <Text color="#fbbf24"><code>/kitadmin crate</code></Text>. <Text color="#38bdf8"><code>Item Count</code></Text> is how many of the kit's rewards are given, <Text color="#34d399"><code>0</code></Text> for all of them; <Text color="#38bdf8"><code>Kit Multiplier</code></Text> is how often the kit is rolled, at least 1. See [Keys and crates](../features/keys-and-crates.md).

## categories.yml

```yaml
Categories:
  tools:
    Display Name: "Tools"
```

Categories are keyed by an identifier; kits refer to it in their <Text color="#38bdf8"><code>Category</code></Text>. Without a <Text color="#38bdf8"><code>Display Name</code></Text> the key is shown. An optional <Text color="#38bdf8"><code>Icon</code></Text> item is set from your hand in the category editor; without one, a chest is used. The category editor (<Text color="#fbbf24"><code>/kitadmin categories</code></Text>) writes this file for you. In the kit editor, **General Options → Set Category** assigns a kit by the category's display name.
