---
title: "Configuration"
description: "UltimateKits configuration files, what /kitadmin reload re-reads, and every config.yml setting with its default."
order: 0
hidden: false
categoryOrder: 3
---

# Configuration

Everything UltimateKits owns lives in <Text color="#38bdf8"><code>plugins/UltimateKits/</code></Text>. Most kit settings are easier to change with the in-game [kit editor](../features/kits.md#the-kit-editor); the files are for server-wide behaviour and for bulk edits.

## Files

| File | What it holds |
| --- | --- |
| <Text color="#38bdf8"><code>config.yml</code></Text> | General behaviour, menu look, hologram layout, and particles. Every option carries a comment. See [config.yml settings](#configyml-settings) below. |
| <Text color="#38bdf8"><code>lang.yml</code></Text> | Every message, menu title, button, item name, lore line, and hologram line, in [MiniMessage](https://docs.advntr.dev/minimessage/format.html) format. |
| <Text color="#38bdf8"><code>kits/&lt;kit&gt;.yml</code></Text> | One file per kit. The file name without <Text color="#38bdf8"><code>.yml</code></Text> is the kit key used by commands and permissions. |
| <Text color="#38bdf8"><code>categories.yml</code></Text> | The categories shown in the kit menu. |
| <Text color="#38bdf8"><code>keys.yml</code></Text> | The key types <Text color="#fbbf24"><code>/kitadmin key</code></Text> hands out. |
| <Text color="#38bdf8"><code>crates.yml</code></Text> | The crate types <Text color="#fbbf24"><code>/kitadmin crate</code></Text> hands out. |
| <Text color="#38bdf8"><code>database.yml</code></Text> | Belongs to SongodaCore. Picks the database: H2 by default, MySQL and MariaDB supported. |

The kit, category, key, and crate formats are described in [Kits, keys, and crates files](kits-keys-crates.md).

<h2 id="what-reload-does">What reload does</h2>

<Text color="#fbbf24"><code>/kitadmin reload</code></Text> re-reads <Text color="#38bdf8"><code>config.yml</code></Text>, <Text color="#38bdf8"><code>lang.yml</code></Text>, <Text color="#38bdf8"><code>categories.yml</code></Text>, <Text color="#38bdf8"><code>keys.yml</code></Text>, and <Text color="#38bdf8"><code>crates.yml</code></Text>, and refreshes kit block decorations.

<Callout variant="warning">
**Kit files are only read while the server starts.** <Text color="#fbbf24"><code>/kitadmin reload</code></Text> does not re-read <Text color="#38bdf8"><code>kits/</code></Text>, and its reply says so. Restart the server after editing kit files by hand. Changes made in the in-game editor take effect immediately.
</Callout>

## Language file

Missing keys in <Text color="#38bdf8"><code>lang.yml</code></Text> are added back from the defaults on the next start, but values you already have are never overwritten. That keeps your edits and translations through an update, and also means a corrected default text does not reach an existing file. To get a new default, delete that key, or the whole file, and restart.

<Hint>
  If your key items still say "Right-Click" a crate block, your <Text color="#38bdf8"><code>lang.yml</code></Text> predates a fix: keys are used with a left click. Update <Text color="#38bdf8"><code>Items.Key.Lore</code></Text> and <Text color="#38bdf8"><code>Items.Key.Any Lore</code></Text>, or delete them to get the current text.
</Hint>

<h2 id="configyml-settings">config.yml settings</h2>

### General

| Setting | Default | What it controls |
| --- | --- | --- |
| <Text color="#38bdf8"><code>Show Commands In Preview</code></Text> | <Text color="#34d399"><code>true</code></Text> | Shows command rewards as paper in the preview menu. |
| <Text color="#38bdf8"><code>Show Chance In Preview</code></Text> | <Text color="#34d399"><code>true</code></Text> | Adds a "Chance: N%" lore line to rewards that do not always drop. |
| <Text color="#38bdf8"><code>Play Sound On Claim</code></Text> | <Text color="#34d399"><code>true</code></Text> | Plays a level-up sound when a kit is handed out. Roulette kits play their own sounds instead. |
| <Text color="#38bdf8"><code>Require Inventory Space</code></Text> | <Text color="#34d399"><code>true</code></Text> | Refuses a kit when the rewards do not fit in the player's inventory. |
| <Text color="#38bdf8"><code>Auto Equip Armor</code></Text> | <Text color="#34d399"><code>true</code></Text> | Moves armor, heads, elytra, and shields from a kit into the matching empty equipment slot. |
| <Text color="#38bdf8"><code>Require Preview Permission</code></Text> | <Text color="#34d399"><code>false</code></Text> | Hides kits from players who lack <Text color="#a78bfa"><code>ultimatekits.preview.&lt;kit&gt;</code></Text> and refuses their previews. Admins can always preview. |
| <Text color="#38bdf8"><code>Currency Symbol</code></Text> | <Text color="#38bdf8"><code>$</code></Text> | Prefixed to every price and money reward. |
| <Text color="#38bdf8"><code>Starter Kit</code></Text> | empty | Key of the kit given on a player's first join. Empty gives nothing. See [Starter kit](../features/kits.md#starter-kit). |
| <Text color="#38bdf8"><code>Key Material</code></Text> | <Text color="#8b5cf6"><code>TRIPWIRE_HOOK</code></Text> | Material of key items. |
| <Text color="#38bdf8"><code>Roulette Duration Multiplier</code></Text> | <Text color="#34d399"><code>1.0</code></Text> | Stretches or shortens the roulette animation. |

### Interface

| Setting | Default | What it controls |
| --- | --- | --- |
| <Text color="#38bdf8"><code>Exit Button Material</code></Text> | <Text color="#8b5cf6"><code>OAK_DOOR</code></Text> | The button that closes a menu. |
| <Text color="#38bdf8"><code>Buy Button Material</code></Text> | <Text color="#8b5cf6"><code>EMERALD</code></Text> | The button that buys a kit. |
| <Text color="#38bdf8"><code>Glass Background</code></Text> | <Text color="#8b5cf6"><code>GRAY_STAINED_GLASS_PANE</code></Text> | The border background. |
| <Text color="#38bdf8"><code>Glass Edge</code></Text> | <Text color="#8b5cf6"><code>BLUE_STAINED_GLASS_PANE</code></Text> | The border edges. |
| <Text color="#38bdf8"><code>Glass Corner</code></Text> | <Text color="#8b5cf6"><code>LIGHT_BLUE_STAINED_GLASS_PANE</code></Text> | The border corners. |
| <Text color="#38bdf8"><code>Rainbow Glass</code></Text> | <Text color="#34d399"><code>false</code></Text> | Randomises the border colours, re-rolled every second while a kit menu is open. |
| <Text color="#38bdf8"><code>No Glass Borders</code></Text> | <Text color="#34d399"><code>false</code></Text> | Drops the border in the player menus and uses the full nine-wide grid. |

<h3 id="hologram">Hologram</h3>

```yaml
Hologram:
  Lines:
    - "<title>"
    - "<action>"
    - "<preview>"
```

<Text color="#38bdf8"><code>Lines</code></Text> are shown above a kit block, top to bottom. <Text color="#38bdf8"><code>&lt;title&gt;</code></Text> is the kit title, <Text color="#38bdf8"><code>&lt;action&gt;</code></Text> the claim, key, or buy line for the block type, and <Text color="#38bdf8"><code>&lt;preview&gt;</code></Text> the preview hint. Any other text is shown as written, and a line that ends up empty is left out. The texts behind the three tags are in the <Text color="#38bdf8"><code>Hologram</code></Text> section of <Text color="#38bdf8"><code>lang.yml</code></Text>.

### Particles

| Setting | Default | What it controls |
| --- | --- | --- |
| <Text color="#38bdf8"><code>Type</code></Text> | <Text color="#8b5cf6"><code>WITCH</code></Text> (<Text color="#8b5cf6"><code>SPELL_WITCH</code></Text> before 1.20.5) | Particle spawned above kit blocks that have particles enabled. |
| <Text color="#38bdf8"><code>Amount</code></Text> | <Text color="#34d399"><code>25</code></Text> | Particles per burst. |
