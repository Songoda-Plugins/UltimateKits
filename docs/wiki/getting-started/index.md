---
title: "Getting started"
description: "Install UltimateKits, create a first kit, and find the command reference."
order: 0
hidden: false
categoryOrder: 1
---

# Getting started

UltimateKits runs on Paper and Paper forks. Download the current jar from the [Songoda Reborn plugin page](https://songoda-reborn.com/plugins/ultimatekits).

## Server and Minecraft compatibility

| Requirement | Value |
| --- | --- |
| Server software | Paper or a Paper fork. Spigot and CraftBukkit are not supported. |
| Minimum Minecraft version | **1.18.2** |
| Java | 17 or newer |
| Tested on | Paper 1.18.2 and Paper 26.2 |

Check the [version history](https://songoda-reborn.com/plugins/ultimatekits/versions) for the compatibility listed on each release.

## Optional plugins

| Plugin | What it adds |
| --- | --- |
| <Text color="#fbbf24"><b>Vault</b></Text> + an economy plugin | Selling kits for in-game money and money rewards inside kits. See [Buying kits](../features/kits.md#buying-kits). |
| <Text color="#38bdf8"><b>PlaceholderAPI</b></Text> | Fills PlaceholderAPI placeholders in the lore of items shown in the kit preview. |

Neither is required. Without an economy, kits can still be free or sold through a store link.

## Install the plugin

1. Stop the server.
2. Put the UltimateKits jar in the server's <Text color="#38bdf8"><code>plugins</code></Text> folder.
3. Start the server. The plugin creates <Text color="#38bdf8"><code>plugins/UltimateKits/</code></Text> with its configuration files and two example kits, <Text color="#38bdf8"><code>tools</code></Text> and <Text color="#38bdf8"><code>better_tools</code></Text>.
4. Edit <Text color="#38bdf8"><code>plugins/UltimateKits/config.yml</code></Text>, then run <Text color="#fbbf24"><code>/kitadmin reload</code></Text> or restart.

The two example kits are only created on a first install, when the <Text color="#38bdf8"><code>kits</code></Text> folder does not exist yet. If you delete every kit, the folder stays empty.

<Callout variant="warning">
**Coming from UltimateKits 4.x or older?** Legacy configuration, kits, and data are not converted yet. Version 5.0 starts with fresh files; there is no automatic migration.
</Callout>

## Storage

Cooldowns, kit blocks, and rewards still owed to a player are stored in a database. The connection is set in <Text color="#38bdf8"><code>plugins/UltimateKits/database.yml</code></Text>, a file that belongs to SongodaCore. H2 is the default and needs no setup; MySQL and MariaDB are supported. The tables <Text color="#38bdf8"><code>ultimatekits_cooldowns</code></Text>, <Text color="#38bdf8"><code>ultimatekits_kit_blocks</code></Text>, and <Text color="#38bdf8"><code>ultimatekits_pending_rewards</code></Text> are created on first start.

## Create your first kit

1. Run <Text color="#fbbf24"><code>/kitadmin createkit starter</code></Text>. The kit editor opens.
2. Drag the items the kit should give into the editor's item area, then close it. The kit is saved.
3. Give players <Text color="#a78bfa"><code>ultimatekits.claim.starter</code></Text> so they can claim it.
4. Players open the kit menu with <Text color="#fbbf24"><code>/kit</code></Text> or claim directly with <Text color="#fbbf24"><code>/kit starter</code></Text>.

## Next steps

1. Set up player access with [commands and permissions](commands-permissions.md).
2. Learn the menu, cooldowns, and editor in [Kits and menus](../features/kits.md).
3. Place a kit in the world with [kit blocks](../features/kit-blocks.md), or hand out [keys and crates](../features/keys-and-crates.md).
