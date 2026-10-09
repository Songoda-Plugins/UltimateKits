---
title: "Developer API"
description: "Add the UltimateKits API to a plugin, look up kits, give kits, and listen for kit events. Also how to build UltimateKits from source."
order: 0
hidden: false
categoryOrder: 4
---

# Developer API

Use the UltimateKits API to read kits and kit blocks, check cooldowns, give kits through the same rules players go through, and react to kit gives. The API is published as its own Maven artifact and depends only on the Paper API. UltimateKits must also be installed on the server.

## Maven repository and dependency

Add the Songoda Maven repository and the API dependency to your plugin's <Text color="#38bdf8"><code>pom.xml</code></Text>:

```xml
<repositories>
    <repository>
        <id>songoda-repo</id>
        <url>https://repo.songoda-reborn.com/repository/maven-public/</url>
    </repository>
</repositories>

<dependencies>
    <dependency>
        <groupId>com.songoda</groupId>
        <artifactId>UltimateKits-API</artifactId>
        <version>5.0.0-SNAPSHOT</version>
        <scope>provided</scope>
    </dependency>
</dependencies>
```

<Text color="#38bdf8"><code>provided</code></Text> makes the API available at compile time without bundling another copy in your plugin jar. UltimateKits provides the API classes at runtime.

Add UltimateKits as a plugin dependency so it loads before your plugin:

```yaml
depend:
  - UltimateKits
```

Use <Text color="#38bdf8"><code>softdepend</code></Text> instead if the integration is optional, and check that the API is available before calling it.

## Get API access

The API instance is registered when UltimateKits enables and unregistered when it disables. Get it through the static accessor or through Bukkit's services manager:

```java
import com.songoda.ultimatekits.api.UltimateKitsApi;
import com.songoda.ultimatekits.api.UltimateKitsProvider;

if (UltimateKitsProvider.isAvailable()) {
    UltimateKitsApi api = UltimateKitsApi.get();
}

UltimateKitsApi api = getServer().getServicesManager().load(UltimateKitsApi.class);
```

<Text color="#38bdf8"><code>UltimateKitsApi.get()</code></Text> throws <Text color="#38bdf8"><code>IllegalStateException</code></Text> when UltimateKits is not enabled.

| Method | Returns | Purpose |
| --- | --- | --- |
| <Text color="#38bdf8"><code>kits()</code></Text> | <Text color="#38bdf8"><code>KitManager</code></Text> | Look up kits and categories, list the kits a player can see, create and delete kits. |
| <Text color="#38bdf8"><code>kitBlocks()</code></Text> | <Text color="#38bdf8"><code>KitBlockManager</code></Text> | List kit blocks, bind a block to a kit, unbind it. |
| <Text color="#38bdf8"><code>cooldowns()</code></Text> | <Text color="#38bdf8"><code>CooldownManager</code></Text> | Remaining cooldown, single-use claims, and resetting a player's cooldown for a kit. |
| <Text color="#38bdf8"><code>giver()</code></Text> | <Text color="#38bdf8"><code>KitGiver</code></Text> | Give a kit, enforcing permission, cooldown, inventory space, and price. |

## Give a kit

<Text color="#38bdf8"><code>KitGiver.give</code></Text> takes a <Text color="#38bdf8"><code>GiveRequest</code></Text> and returns a <Text color="#38bdf8"><code>GiveResult</code></Text>: either <Text color="#38bdf8"><code>Given</code></Text> with the rewards granted, or <Text color="#38bdf8"><code>Refused</code></Text> with a reason such as <Text color="#38bdf8"><code>NO_PERMISSION</code></Text>, <Text color="#38bdf8"><code>COOLDOWN</code></Text>, <Text color="#38bdf8"><code>NO_SPACE</code></Text>, or <Text color="#38bdf8"><code>CANCELLED</code></Text>. Call it on the main thread.

```java
import com.songoda.ultimatekits.api.UltimateKitsApi;
import com.songoda.ultimatekits.api.give.GiveRequest;
import com.songoda.ultimatekits.api.give.GiveResult;
import com.songoda.ultimatekits.api.give.GiveSource;

UltimateKitsApi api = UltimateKitsApi.get();
api.kits().getKit("tools").ifPresent(kit -> {
    GiveResult result = api.giver().give(GiveRequest.forced(player, kit, GiveSource.COMMAND));
    if (result instanceof GiveResult.Refused refused) {
        player.sendMessage("Not given: " + refused.reason());
    }
});
```

| Factory | Checks |
| --- | --- |
| <Text color="#38bdf8"><code>GiveRequest.claim(player, kit)</code></Text> | Everything a player's own claim goes through. |
| <Text color="#38bdf8"><code>GiveRequest.purchase(player, kit)</code></Text> | Like a claim, but checks the buy permission and charges the kit's price. |
| <Text color="#38bdf8"><code>GiveRequest.forced(player, kit, source)</code></Text> | Skips permission and cooldown; inventory space still applies. |

<Text color="#38bdf8"><code>withItemLimit</code></Text>, <Text color="#38bdf8"><code>withMultiplier</code></Text>, and <Text color="#38bdf8"><code>withIgnoreInventorySpace</code></Text> return adjusted copies. A give you start sends no "kit received" or refusal message; tell the player yourself.

## Bukkit events

Events are in <Text color="#38bdf8"><code>com.songoda.ultimatekits.api.event</code></Text> and fire on the main thread for every give, whatever started it.

```java
import com.songoda.ultimatekits.api.event.KitPreGiveEvent;
import com.songoda.ultimatekits.api.give.GiveSource;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

public final class KitListener implements Listener {

    @EventHandler
    public void onPreGive(KitPreGiveEvent event) {
        if (event.getSource() == GiveSource.CLAIM && event.getPlayer().getWorld().getName().equals("arena")) {
            event.setCancelled(true);
        }
    }
}
```

- <Text color="#38bdf8"><code>KitPreGiveEvent</code></Text> fires after the permission, cooldown, price, and inventory checks have passed, before anything is charged or handed out. It is cancellable; a cancelled give is refused with <Text color="#38bdf8"><code>CANCELLED</code></Text>.
- <Text color="#38bdf8"><code>KitGivenEvent</code></Text> fires once the kit has been given, with the rewards that were selected. For a roulette kit it fires when the spin starts; the reward is owed from that moment and handed over when the spin ends.

Both carry the <Text color="#38bdf8"><code>Kit</code></Text> and a <Text color="#38bdf8"><code>GiveSource</code></Text>: <Text color="#8b5cf6"><code>CLAIM</code></Text>, <Text color="#8b5cf6"><code>PURCHASE</code></Text>, <Text color="#8b5cf6"><code>KEY</code></Text>, <Text color="#8b5cf6"><code>CRATE</code></Text>, <Text color="#8b5cf6"><code>COMMAND</code></Text>, or <Text color="#8b5cf6"><code>STARTER</code></Text>.

## Building from source

Building needs **JDK 21 or newer** and Maven. Paper API 1.21.11 ships Java 21 class files, so an older JDK cannot read them. The compiler targets Java 17, so the plugin itself still runs on a Java 17 server.

```sh
mvn -B verify                  # compile, test, coverage report, shaded jar
mvn -B package -DskipTests     # jar only
```

| Path | Contents |
| --- | --- |
| <Text color="#38bdf8"><code>UltimateKits-Plugin/target/UltimateKits-5.0.0-SNAPSHOT.jar</code></Text> | The shaded plugin jar to put in <Text color="#38bdf8"><code>plugins/</code></Text>. SongodaCore is relocated into <Text color="#38bdf8"><code>com.songoda.ultimatekits.core</code></Text>. |
| <Text color="#38bdf8"><code>UltimateKits-Plugin/target/original-UltimateKits-5.0.0-SNAPSHOT.jar</code></Text> | The module before shading. Not usable as a plugin. |
| <Text color="#38bdf8"><code>UltimateKits-API/target/UltimateKits-API-5.0.0-SNAPSHOT.jar</code></Text> | The API module other plugins compile against. |

The JaCoCo coverage report is written to <Text color="#38bdf8"><code>UltimateKits-Plugin/target/site/jacoco/index.html</code></Text>.
