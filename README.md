<!--suppress HtmlDeprecatedAttribute -->
<div align="center">
<img src="https://songoda-reborn.com/branding/songoda-reborn-orange.svg" width="512px" style="padding-top: 30px">
</div>

# UltimateKits

> **[Official UltimateKits website][Plugin page]**
>
> For the latest downloads, supported Minecraft versions, documentation,
> installation instructions, compatibility information, updates, and support,
> visit the Songoda Reborn page above.

UltimateKits is a Minecraft GUI kits server plugin developed and maintained by
**Songoda Reborn**.

Build kits by dragging items into an in-game editor, let players browse them,
and hand out access with crate keys.

<div align="center">

[![Discord][Discord shield]][Discord invite]
<br>
[![Latest version][Latest version shield]][Plugin page]
[![bStats Servers][bStats shield]][bStats page]
</div>


## Downloads
Downloads and supported Minecraft versions are available from the
[Songoda Reborn plugin page][Plugin page].

## Documentation
The [UltimateKits wiki][Plugin wiki] is maintained by Songoda Reborn and covers
installation, configuration, commands, permissions, dependencies, and compatibility.

## Building

```sh
mvn -B verify                  # full build: compile, test, coverage report, shaded jar
mvn -B package -DskipTests     # jar only
```

Requirements: **JDK 21 or newer** and Maven 3.9 or newer. Paper API 1.21.11 ships Java 21 class
files, so an older JDK cannot read them; the build is developed against Temurin 25 and Maven
3.9.16. The compiler itself targets release 17 (`java.version` in the parent pom), so the
plugin's own bytecode stays at Java 17.

`mvn -B verify` compiles both modules, runs the VInject class transformer over the main and
test classes, runs the test suite (570 plugin tests and 13 API tests, JUnit 5 with Mockito and
MockBukkit), writes a JaCoCo report to `UltimateKits-Plugin/target/site/jacoco/index.html`,
and shades the plugin jar.

Artifacts:

| Path | Contents |
|---|---|
| `UltimateKits-Plugin/target/UltimateKits-5.0.0-SNAPSHOT.jar` | the shaded plugin jar to drop into `plugins/` (SongodaCore relocated into `com.songoda.ultimatekits.core`) |
| `UltimateKits-Plugin/target/original-UltimateKits-5.0.0-SNAPSHOT.jar` | the same module before shading; not usable as a plugin |
| `UltimateKits-API/target/UltimateKits-API-5.0.0-SNAPSHOT.jar` | the published API module other plugins compile against |

## Configuration files

Everything the plugin owns lives in `plugins/UltimateKits/`.

| File | Purpose |
|---|---|
| `config.yml` | General behaviour (sound, inventory-space check, auto-equip, currency symbol, starter kit, key material, roulette speed), particle and hologram settings, and the interface section that picks the menu border and button materials. Every option carries a comment. |
| `lang.yml` | Every player- and admin-facing string, in MiniMessage format, grouped into `General`, `Commands`, `Gui`, `Hologram`, `Items`, `Prompts` and `Time Units`. |
| `kits/<key>.yml` | One file per kit: its rewards, title, display item, price, delay, animation, category and flags. The filename without `.yml` is the kit key used by commands and by the `ultimatekits.claim.<kit>` / `.buy.<kit>` / `.preview.<kit>` permissions. Written by the in-game editor and safe to edit by hand; saving one kit never rewrites another file. |
| `categories.yml` | The categories shown in the kit selector, keyed by identifier. A kit joins a category through its General Options in the kit editor. |
| `keys.yml` | The key types `/kitadmin key` hands out: how many of the kit's rewards a key gives, how often the kit is rolled, and whether the item glows. |
| `crates.yml` | The same for the crate items `/kitadmin crate` hands out. |
| `database.yml` | Belongs to SongodaCore, not to UltimateKits. Picks the connection (H2 by default, MySQL and MariaDB supported) and the pool size. The plugin's three tables — `ultimatekits_cooldowns`, `ultimatekits_kit_blocks`, `ultimatekits_pending_rewards` — are created on first enable. |

## Behaviour worth knowing

**Kit files are read only while the server starts.** `/kitadmin reload` re-reads `config.yml`,
`lang.yml`, `categories.yml`, `keys.yml` and `crates.yml` and rebuilds holograms and display
items, and it says so in its reply. It does *not* re-read `kits/`: the configuration framework
offers no hook that re-scans a directory of files, so changes you make under `kits/` by hand
need a server restart. Changes made through the in-game editor take effect immediately, because
the editor updates the loaded kit as well as the file.

**An upgrading server keeps its old `lang.yml` values.** The core merges only *missing* keys
into an existing `lang.yml`, which is what you want — your translations and edits survive an
update. The cost is that a string we *correct* in a release does not reach a server that already
has the file. The known case: key lore used to read "Right-Click on a `<kit>` kit" while
redeeming a key is a **left** click. If your keys still say Right-Click, edit `Items.Key.Lore`
and `Items.Key.Any Lore` by hand, or delete `lang.yml` and let it regenerate.

**The kit editor hands the grid back to the admin when it closes.** Open a kit and close it
again and you keep a copy of its items. This is deliberate: the alternative is deciding which
stacks in that inventory were the kit's and which were the admin's own, and getting that wrong
destroys items somebody actually owned. `/kitadmin` is op-only and can `/give` the same items
anyway.

**Two admins editing one kit is last-close-wins.** Each editor holds its own copy of the grid
and writes it on close; there is no merge and no lock.

## Support
For help with UltimateKits, join our [Discord server][Discord invite].

## Suggestions
Share feature suggestions and feedback through our [Discord server][Discord invite].


[Plugin page]: https://songoda-reborn.com/plugins/ultimatekits
[Plugin wiki]: https://songoda-reborn.com/plugins/ultimatekits/wiki
[Discord invite]: https://discord.gg/vtuJUfebrd

[Discord shield]: https://img.shields.io/discord/1526667086376603772?color=5865F2&label=Discord&logo=discord&logoColor=5865F2
[Latest version shield]: https://img.shields.io/badge/dynamic/xml?style=flat&color=blue&logo=github&logoColor=white&label=Latest&url=https%3A%2F%2Fraw.githubusercontent.com%2FSongoda-Plugins%2FUltimateKits%2Fmain%2Fpom.xml&query=%2F*%5Blocal-name()%3D'project'%5D%2F*%5Blocal-name()%3D'version'%5D

[bStats page]: https://bstats.org/plugin/bukkit/UltimateKits/4198
[bStats shield]: https://img.shields.io/bstats/servers/4198?label=Servers
