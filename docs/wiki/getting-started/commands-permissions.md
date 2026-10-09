---
title: "Commands & Permissions"
description: "Every UltimateKits command, its arguments, and the permission nodes for claiming, buying, and previewing kits."
order: 1
hidden: false
---

# Commands and permissions

UltimateKits has three commands. <Text color="#fbbf24"><code>/kit</code></Text> and <Text color="#fbbf24"><code>/previewkit</code></Text> are for players; <Text color="#fbbf24"><code>/kitadmin</code></Text> is for administrators. In the tables below, <Text color="#38bdf8"><code>&lt;kit&gt;</code></Text> is a kit key: the name of its file in <Text color="#38bdf8"><code>kits/</code></Text> without <Text color="#38bdf8"><code>.yml</code></Text>.

| Command | Aliases |
| --- | --- |
| <Text color="#fbbf24"><code>/kit</code></Text> | <Text color="#fbbf24"><code>/kits</code></Text> |
| <Text color="#fbbf24"><code>/previewkit</code></Text> | <Text color="#fbbf24"><code>/pk</code></Text>, <Text color="#fbbf24"><code>/preview</code></Text> |
| <Text color="#fbbf24"><code>/kitadmin</code></Text> | <Text color="#fbbf24"><code>/kp</code></Text>, <Text color="#fbbf24"><code>/uk</code></Text>, <Text color="#fbbf24"><code>/ultimatekits</code></Text> |

## Player commands

| Command | What it does | Permission |
| --- | --- | --- |
| <Text color="#fbbf24"><code>/kit</code></Text> | Opens the kit menu. From the console it prints the usage. | None. The menu lists only the kits the player may see. |
| <Text color="#fbbf24"><code>/kit &lt;kit&gt;</code></Text> | Claims the kit, or starts the buy flow if the player cannot claim it but may buy it. | <Text color="#a78bfa"><code>ultimatekits.claim.&lt;kit&gt;</code></Text> or <Text color="#a78bfa"><code>ultimatekits.buy.&lt;kit&gt;</code></Text> |
| <Text color="#fbbf24"><code>/previewkit &lt;kit&gt;</code></Text> | Opens the preview menu for the kit without claiming it. | <Text color="#a78bfa"><code>ultimatekits.preview.&lt;kit&gt;</code></Text>, only when <Text color="#38bdf8"><code>Require Preview Permission</code></Text> is on |

## Admin commands

Every <Text color="#fbbf24"><code>/kitadmin</code></Text> command and the admin form of <Text color="#fbbf24"><code>/kit</code></Text> need <Text color="#a78bfa"><code>ultimatekits.admin</code></Text>. Commands that act on a block use the block you are looking at, up to 200 blocks away.

| Command | What it does |
| --- | --- |
| <Text color="#fbbf24"><code>/kit &lt;kit&gt; &lt;player&#124;all&gt;</code></Text> | Gives the kit to one player or to everyone online, ignoring their permission and cooldown. A player with a full inventory does not receive it, and the reply counts who did. |
| <Text color="#fbbf24"><code>/kitadmin</code></Text> | Lists the sub-commands. |
| <Text color="#fbbf24"><code>/kitadmin reload</code></Text> | Reloads <Text color="#38bdf8"><code>config.yml</code></Text>, <Text color="#38bdf8"><code>lang.yml</code></Text>, <Text color="#38bdf8"><code>categories.yml</code></Text>, <Text color="#38bdf8"><code>keys.yml</code></Text>, and <Text color="#38bdf8"><code>crates.yml</code></Text>. Kit files are not reloaded; see [Configuration](../configuration/index.md#what-reload-does). |
| <Text color="#fbbf24"><code>/kitadmin createkit &lt;name&gt;</code></Text> | Creates an empty kit and opens its editor. The name is lower-cased and spaces become underscores. |
| <Text color="#fbbf24"><code>/kitadmin edit &lt;kit&gt;</code></Text> | Opens the kit editor for the kit. |
| <Text color="#fbbf24"><code>/kitadmin edit</code></Text> | Opens the block editor for the kit block you are looking at. |
| <Text color="#fbbf24"><code>/kitadmin set &lt;kit&gt;</code></Text> | Turns the block you are looking at into a kit block for the kit. |
| <Text color="#fbbf24"><code>/kitadmin remove</code></Text> | Unbinds the kit block you are looking at. The block itself stays. |
| <Text color="#fbbf24"><code>/kitadmin categories</code></Text> | Opens the category editor. |
| <Text color="#fbbf24"><code>/kitadmin key &lt;kit&#124;all&gt; &lt;key&gt; &lt;player&#124;all&gt; [amount]</code></Text> | Gives key items. <Text color="#38bdf8"><code>all</code></Text> as the kit makes a key that opens any kit. The amount defaults to 1. |
| <Text color="#fbbf24"><code>/kitadmin crate &lt;player&#124;all&gt; &lt;kit&gt; &lt;crate&gt; [amount]</code></Text> | Gives crate items. Note the different argument order from <Text color="#fbbf24"><code>key</code></Text>. The amount defaults to 1. |

Key and crate type names come from <Text color="#38bdf8"><code>keys.yml</code></Text> and <Text color="#38bdf8"><code>crates.yml</code></Text> and are matched without regard to case. See [Keys and crates](../features/keys-and-crates.md).

## Permissions

<Table>
  <Row>
    <Cell>
      Permission
    </Cell>
    <Cell>
      Effect
    </Cell>
    <Cell>
      Default
    </Cell>
  </Row>
  <Row>
    <Cell>
      <Text color="#a78bfa"><code>ultimatekits.admin</code></Text>
    </Cell>
    <Cell>
      All administration: the <Text color="#fbbf24"><code>/kitadmin</code></Text> commands, giving kits to other players, the block editor, the edit button in the preview menu, reorder mode in the kit menu, previewing any kit, and breaking kit blocks while sneaking.
    </Cell>
    <Cell>
      op
    </Cell>
  </Row>
  <Row>
    <Cell>
      <Text color="#a78bfa"><code>ultimatekits.claim.&lt;kit&gt;</code></Text>
    </Cell>
    <Cell>
      Claims the kit for free, subject to its cooldown.
    </Cell>
    <Cell>
      nobody
    </Cell>
  </Row>
  <Row>
    <Cell>
      <Text color="#a78bfa"><code>ultimatekits.buy.&lt;kit&gt;</code></Text>
    </Cell>
    <Cell>
      Buys the kit when it has a price or a store link and the player cannot claim it for free.
    </Cell>
    <Cell>
      nobody
    </Cell>
  </Row>
  <Row>
    <Cell>
      <Text color="#a78bfa"><code>ultimatekits.preview.&lt;kit&gt;</code></Text>
    </Cell>
    <Cell>
      Shows and previews the kit. Only checked when <Text color="#38bdf8"><code>General.Require Preview Permission</code></Text> is <Text color="#34d399"><code>true</code></Text>; otherwise every kit that is not hidden is visible to everyone.
    </Cell>
    <Cell>
      nobody
    </Cell>
  </Row>
</Table>

The per-kit nodes are named after kits you create at runtime, so they are not listed in <Text color="#38bdf8"><code>plugin.yml</code></Text>. Grant them with your permissions plugin. A player who opened a kit with a key or a crate needs none of them: holding the item is the permission.

All command replies are in <Text color="#38bdf8"><code>plugins/UltimateKits/lang.yml</code></Text>.
