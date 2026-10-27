# Working on UltimateKits

Conventions and traps for whoever picks this repo up next. Short on purpose — read all of it.

## Modules

- `UltimateKits-API` is **published**. It depends on Paper API only: no SongodaCore, no VInject,
  no plugin types. Bukkit types are fine, it is a Bukkit plugin API. Lombok reaches it as an
  inherited `provided` dependency, which is not transitive, so it never reaches consumers — keep
  it out of the published surface.
- `UltimateKits-Plugin` holds everything else and is the only shaded artifact.
- **API changes are permanent once released.** Adding is cheap, changing a signature is not. When
  an internal caller needs a wider method, put the overload on the implementation
  (`KitManagerImpl.update`, `createKit(String, Consumer<KitDefinition>)`) and leave the interface
  alone.

## Where strings live

- Every player- and admin-facing string is a key in
  `UltimateKits-Plugin/src/main/resources/lang.yml`, sent through the core's `Lang`. Chat, GUI
  titles, buttons, item names and lore, holograms, prompts. No literal English on that path — not
  even in a command refusal. The core's `@Permission(message = "lang:<key>")` resolves a lang key
  (an empty `message` sends the core's `General.No Permission`); the checks in our command bodies
  predate knowing that, and the per-kit nodes (`ultimatekits.claim.<kit>`) need a body check anyway.
- **Logger output is deliberately plain English and is not a lang key.** The console has to work
  before `Lang` initialises, and it is what operators paste into bug reports.
- `@Comment` documentation on the config classes is English because VInject can only source a
  comment from the Java source.

## Layering

```
command/ gui/ listener/   thin entry points: parse, permission-check, delegate. No rules.
services                  the rules. Bukkit types as data, never a Bukkit call.
plain classes             anything with a real algorithm, no framework annotations at all.
```

- A class with a real algorithm (chance rolling, subset selection, cooldown maths, hologram line
  composition, inventory space, roulette timing) is a plain class you can build with `new` in a
  test. If you find yourself annotating one, the test is about to get harder.
- **No `Location`, `World` or `Player` in a field, anywhere.** Store `BlockPosition` and `UUID`
  and resolve at the moment of use. The final review verified this holds repo-wide; keep it true.
  The same applies to lambdas that outlive the tick that created them.
- `UltimateKitsWiring` is the composition root. Classes whose constructors take non-component
  collaborators are built there and handed out from `@Bean` methods rather than annotated
  `@Component` — see the VInject landmines below.

## Tests

Stack: JUnit 5 (`junit-bom`), AssertJ, Mockito with the inline agent, MockBukkit
`mockbukkit-v1.21` matched to the Paper API version, JaCoCo.

```sh
mvn -B verify
```

586 plugin tests and 13 API tests today. **The suite must report `Skipped: 0`** — see the
MockBukkit landmine; a skip there is a silently passing test, not a slow one. Coverage report
lands in `UltimateKits-Plugin/target/site/jacoco/index.html`; the design's targets are 85 % for
`reward`, `cooldown`, `block`, `key`, `crate`, `kit` and 70 % overall, as a signal, not a gate.

## Smoke test

`run/` is a Paper **1.18.2** server — the minimum version we support — with the dev config in
place. Build, copy, start:

```sh
mvn -B package -DskipTests
cp UltimateKits-Plugin/target/UltimateKits-5.0.0-SNAPSHOT.jar run/plugins/
cd run && ./start.sh              # paper-1.18.2-388.jar on Java 17, --nogui
```

Drive it from the console (`/kitadmin reload`, `createkit`, `key`, `crate`, …), then `stop`, and
read the log for `SEVERE`, `Exception`, `Could not pass event` and any VInject or SongodaCore
warning naming our classes. Delete `run/plugins/UltimateKits/` first when you want a clean
first-install run.

**The minimum version is 1.18.2, and compiling proves nothing about it.** The build compiles
against Paper API 1.21.11, so a call that only exists in a newer API compiles fine and fails at
runtime on an older server — `NoSuchFieldError`, `NoSuchMethodError`, or
`IncompatibleClassChangeError` where a class became an interface (`InventoryView` in 1.21,
`Sound` in 1.21.3). Gate such calls on `ServerVersion.isAtLeastVersion(KnownServerVersions.…)` and
look names up rather than referencing renamed constants (`EnchantmentResolver.resolve("unbreaking")`).
Running `run/` and the e2e suite is what proves it. `run-folia/` runs 1.21.11, so nothing here runs
a 26.x server: an API removed after 1.21.11 only shows up when someone starts one by hand.

## Folia

`plugin.yml` declares `folia-supported: true`. On Folia every region ticks on its own thread and
only that thread may touch the region's blocks and entities; events of different regions run at
the same time.

- World and player work that may come from another thread goes through `Regions.run` /
  `Regions.supply`. They run inline when the caller already owns the target — off Folia that is
  always the main thread, so Paper behaves as if they were not there — and otherwise schedule on
  the owner through the core's `SchedulerUtils`, which falls back to the Bukkit scheduler on
  1.18.2. Timers that belong to a player use `SchedulerUtils.runEntityTask…` on that player.
- State shared between players is concurrent or synchronised (`KitManagerImpl`,
  `KitBlockManagerImpl`, the decor maps, `CategoryManager`, `KitDirectory`). A plain `HashMap`
  field in a service is a bug on Folia.
- `Entity.teleport` throws on Folia (`Must use teleportAsync while in region threading`), and
  MockBukkit does not implement `teleportAsync` — a test reaching it is *skipped*. That is why
  `DisplayItemDecor.moveBack` branches on `SchedulerUtils.isFolia()`.
- At shutdown nothing new can be scheduled, so on Folia an owed reward of a player in another
  region stays owed until the next join, and a display item outside the shutdown thread's region
  is left for the next start's sweep.

`run-folia/` is git-ignored like `run/`: Folia 1.21.11 build 14 (`folia-1.21.11-14.jar` from
`https://fill.papermc.io/v3/projects/folia/versions/1.21.11/builds`) started by a `start.sh` on
Java 21, normal world, `--world-dir ./worlds/`. Run the e2e suite against it with
`E2E_RUN=$PWD/run-folia E2E_PORT=25598 e2e/run.sh` (the restart scenario too; its setup half
fails the log scan because of a core bug, see the landmines). The economy scenario has not been
run on Folia.

## End-to-end tests (real packets)

`e2e/` drives `run/` with a [Mineflayer](https://github.com/PrismarineJS/mineflayer) bot — a
headless Node client that joins over the network, so every chat command, window click and claim
goes through Paper's own packet handling and Paper builds the events. Needs a Node that runs `.ts`
natively (≥ 22.18; developed on 26), `curl`, `python3`, `ss`.

```sh
e2e/run.sh --build                # build + copy the plugin, then run every e2e/*.test.ts
e2e/run.sh kits.test.ts           # one file, current jar in run/plugins
```

`run.sh` leaves nothing half-done: it refuses to start if its port is busy or `tsc` reports a
type error, then temporarily switches `run/` to `online-mode=false` on port 25599 (`E2E_PORT`
overrides it), so a dev server on 25565 can keep running. It starts the server with a FIFO on stdin, runs the
tests, stops the server, fails on `SEVERE` / `Exception` / `Could not pass event` in
`run/console-e2e.log`, and restores `run/` on any exit. If it ever dies hard,
`run/server.properties.e2e-backup` is left behind and the next run refuses to start until you move
it back.

**TypeScript without a build step.** Node strips the types and runs the `.ts` files directly; `tsc`
only type-checks (`noEmit`). `tsconfig.json` sets `erasableSyntaxOnly`, so `tsc` rejects what Node
cannot strip — no `enum`, `namespace` or constructor parameter properties. Relative imports carry
the `.ts` extension, types come in through `import type` / inline `type`. Run the check alone with
`npm run typecheck` in `e2e/`.

Scenarios: `kits.test.ts` (selector, refused clicks), `blocks.test.ts` (kit blocks, holograms,
keys, crates, breaking), `admin.test.ts` (kit editor, option menus, prompts, categories),
`player.test.ts` (preview, full inventory, single use, roulette, reorder, starter kit). Two more
are not `*.test.ts` and only run on request: `restart.ts` spans a server restart
(`E2E_PHASE=setup e2e/run.sh restart.ts && E2E_PHASE=verify e2e/run.sh restart.ts`; the setup half
leaves its bot opped until the verify half runs), and `economy.ts` covers buying, which needs
`E2E_ECONOMY=1 e2e/run.sh economy.ts` — that drops Vault, EssentialsX (economy, `/eco`,
`/balance`) and LuckPerms (a buy permission without the claim one) into `run/` for the run, cached
in `e2e/.cache/`. EssentialsX stays at 2.20.1: 2.22.0's messages throw on 1.18.2's Adventure, and
Essentials replaces `/clear`, `/tp` and `/gamemode`, which is why `economy.ts` calls the vanilla
ones as `minecraft:clear` and so on.

Writing a test: copy `kits.test.ts`, reuse `e2e/lib/bot.ts`. The bot is a fresh random offline
name per run (cooldowns don't leak between runs) and starts **without op** — op it with
`serverCommand('op …')` when a scenario needs permissions. Server-side setup (`give`, `clear`,
`setblock`) goes through `serverCommand`, which writes to the console FIFO. On Folia the console
runs on the global region and its commands land in no guaranteed order with region work: wait
after `forceload` before filling the area, there is no `/item` command, and a console entity
selector (`kill @e[…]`) throws — have the opped bot run it instead. The scenarios assume
the default `tools` kit from `DefaultKits`; delete `run/plugins/UltimateKits/` if your local config
has drifted.

**A click that is refused must be paired with a control.** "Nothing moved" also passes when the
bot's click did nothing at all — a malformed packet, a drag onto an occupied slot, an empty
cursor. Each refused-click check in `kits.test.ts` first runs the same click against a vanilla
chest and requires the items to move there. That control caught a broken packet in the first run.

Protocol traps: the bot speaks the server's version natively — `run.sh` reads it from the
`paper-*.jar` / `folia-*.jar` name into `E2E_MC_VERSION` (1.18.2 is protocol 758, 1.21.11 is
774). Item names and lore are JSON text in the NBT `display` tag on 1.18 and components from
1.20.5; `itemName` and `itemLore` in `lib/bot.ts` read both through `prismarine-item`, and window
titles go through `plainText`. Server-side setup has to match the version: a chest filled with
1.18's `Count:5b` on 1.20.5+, or with `count:5` on 1.18, is silently empty, which is what
`usesItemComponents` is for. Entity metadata
mixes numbers and booleans in with names (air supply `300`, flags `false`), so filter by type
before reading text from it; index 5 is no-gravity, which is how `blocks.test.ts` tells a display
item from a dropped one. `prismarine-item`'s typings claim an ES default export
that does not exist at runtime; `lib/bot.ts` casts once instead of fighting it elsewhere. Bukkit's
`isLeftClick()` is true for `SHIFT_LEFT`, so a shift-click on a kit icon previews; that is
expected.

**What this still does not prove.** Mineflayer composes its own packets — close to, not identical
to, what a vanilla client sends. Nothing is rendered: titles and lore are checked as text. `online-mode=true`
stays the default for `run/`, so a real client still cannot join. Say so when you report an e2e
run. Not reached yet: MySQL. Mineflayer clicks with the main hand only; `useOnBlock` in
`lib/bot.ts` sends the off-hand packet a vanilla client adds when the main hand did nothing, so
the off-hand scenario models vanilla rather than being it. Vanilla spawn protection switches on as
soon as `ops.json` names anyone, so every scenario moves away from spawn before it touches blocks.

## Framework landmines

Each of these cost real time to find. Symptom first, then the rule.

**Primary keys are `@Column(primaryKey = true)` on a `String`.** VInject 2.0.1 no longer gives a
`VARCHAR` `@Id` `AUTO_INCREMENT`, but `@Id` on a `UUID` maps to SQL type `UUID` (see the UUID
landmine), so we stay with explicit columns.

**Entity fields are wrapper types, initialised to the old primitive defaults.** The team guideline
forbids primitives in entities. VInject takes a column's `DEFAULT` from the field's value on a
fresh instance, so `Integer x = 0` keeps the DDL identical to the former `int x` and table sync has
nothing to alter; a bare `Integer x` would change it. Keep a setter for every field (Lombok
`@Setter` counts): the entity transformer generates missing setters with `ALOAD 1` whatever the
field type, which fails verification for a primitive.

**Primary keys are application-assigned.** An entity must be identifiable the instant it exists;
a generated key is only written back after the INSERT returns, and `delete` throws on a null key.
That gap silently ate rewards once.

**Repository writes go through `persistence/WriteQueue`, in submission order.** An inline
main-thread delete will otherwise overtake its own queued insert — the row survives, the next join
pays the reward again. Reads that must see queued work chain onto the queue tail too.

**VInject rejects `@Component` on a class whose constructor needs a non-component collaborator**
(`VINJECT-DEP-001`, at build time). Build it in `UltimateKitsWiring` instead.

**VInject registers every `@Bean` before any `@Component`, and will not create a missing component
to satisfy a `@Bean` parameter** — the argument resolver throws. So anything a `@Bean` consumes
must itself be a `@Bean`. This is why the composition root exists rather than annotations spread
across the graph.

**`@RegisterReloadHook` on a `@YamlDirectory` class is a no-op.** There is no re-scan of a
directory of files; `kits/*.yml` genuinely cannot be reloaded. `/kitadmin reload` says so.

**Reload hooks run configs first, then by `priority`, highest first.** Every `@YamlConfiguration`
gets a generated hook and all of those run before any other hook; ties break by class name. Our
hooks that consume config carry `priority = 0`, from before the core made the order deterministic
— harmless, they simply run last.

**`onPluginDisable` also runs after a failed enable,** including one that failed before the
container existed (a database that will not connect). Injected fields are `null` then;
`UltimateKits.onPluginDisable` returns early on that.

**MockBukkit's `UnimplementedOperationException` extends `TestAbortedException`.** A test that
touches an unimplemented mock method is **skipped, not failed** — green suite, no signal. This is
the whole reason the suite must report `Skipped: 0`.

**Adventure refuses to initialise under MockBukkit.** With the September core the Adventure bridge
genuinely threw there; the core has since dropped that bridge for Paper's own API, and whether
MockBukkit serves it now is unverified. Component-producing code sits behind seams —
`Texts`/`LangTexts` with `FakeTexts` in the test tree, `ItemText`/`AdventureItemText` with
`LegacyItemText`. That is why those interfaces exist;
they are not speculative abstraction.

**`GuiManager.disable()` runs before `onPluginDisable`.** It calls `closeAll()`, which fires a real
`InventoryCloseEvent`, so a menu's own close handler *does* run at shutdown — and `cancelTasks`
runs between it and `onPluginDisable`. Any close handler that must return items or save state has
to be **synchronous**. Do not rely on disable ordering for anything else.

**The core routes raw slot -999 to `onTopClick`,** and `Gui.getItem` returns `null` for a slot
with no `GuiItem`. `setCancelClick(true)` cancels bottom-inventory clicks too and is unusable for
an editor; `setCancelClick(false)` cancels nothing.

**Derived repository queries parse `findBy…` / `deleteBy…` with `And` as the only separator.**
`Or`, `OrderBy`, `Between` and `Like` do not work — use `query(...)`.

**The core's `EconomyHook` is empty until someone calls `EconomyHook.init()`,** and the core never
does. Until `VaultHookListener` existed, the plugin reported "no economy" on every server with
Vault installed, and no unit test could notice because they mock `Economy`. `init()` names Vault's
classes, so it may only run when Vault is enabled.

**On Folia the core throws at shutdown while a hologram is up.** `SongodaPlugin.onDisable` calls
`HologramManager.clear()`, and `Hologram.remove` schedules the armor stand's removal on its entity
scheduler after the plugin is disabled: `IllegalPluginAccessException: Plugin attempted to register
task while disabled`. The next start still shows exactly one hologram per kit block, so nothing
piles up; the setup half of `restart.ts` fails `run.sh`'s log scan on Folia until the core is
fixed.

**UUID columns are `VARCHAR(36)`,** not the core's UUID SQL type, which only MariaDB 10.7+
accepts; table creation fails on MySQL otherwise.

## Tests that cannot fail

Eleven assertions shipped in this project that could not have failed. Every one was caught by a
human or a reviewer reading the test; not one was caught by running the suite. The shapes:

1. **The expected value is re-derived from the thing under test.** `everyKeyIsANonEmptyGeneralKey`
   asserted a prefix that the `switch` it had just called guarantees. Arithmetic counts too: if
   the assertion recomputes what the production code computed, it proves only that addition works.
2. **The setup removes the condition being tested.** `optionsBySlotFollowTheItem` claimed reward
   options follow their item when the grid is rearranged — and then put the items back in layout
   order before asserting, so slot-bound and item-bound behaviour are indistinguishable.
3. **The behaviour under test is not load-bearing for the assertion.**
   `aRewardDeliveredOnQuitIsNotPaidAgainOnRejoin` stayed green when both call sites were reverted
   to bare `supplyAsync` — the ordering guarantee it existed to prove was never exercised. A mock
   whose default return already satisfies the assertion is the same failure.

The habit that catches all three: **break the behaviour on purpose and confirm the test goes red.**
Revert the guard, delete the filter, drop the `ignoreCancelled`, flip the ordering — run the suite,
check that the *named* test fails and that it fails for the reason you expect (a timing probe
tripping first does not count), then restore. Quote the failure count when you report the work.
Anything else is an opinion about the test.
