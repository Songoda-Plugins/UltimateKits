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
  even in a command refusal, which is why permission checks sit in the command bodies instead of
  the core's `@Permission` annotation (annotation members cannot come from `Lang`).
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

570 plugin tests and 13 API tests today. **The suite must report `Skipped: 0`** — see the
MockBukkit landmine; a skip there is a silently passing test, not a slow one. Coverage report
lands in `UltimateKits-Plugin/target/site/jacoco/index.html`; the design's targets are 85 % for
`reward`, `cooldown`, `block`, `key`, `crate`, `kit` and 70 % overall, as a signal, not a gate.

## Smoke test

`run/` is a Paper server with the dev config already in place. Build, copy, start:

```sh
mvn -B package -DskipTests
cp UltimateKits-Plugin/target/UltimateKits-5.0.0-SNAPSHOT.jar run/plugins/
cd run && ./start.sh              # paper-26.2-126.jar on Java 25, --nogui
```

Drive it from the console (`/kitadmin reload`, `createkit`, `key`, `crate`, …), then `stop`, and
read the log for `SEVERE`, `Exception`, `Could not pass event` and any VInject or VortexCore
warning naming our classes. Delete `run/plugins/UltimateKits/` first when you want a clean
first-install run.

**Honest caveat: no client can join this server.** `online-mode=true` and there is no account to
log in with, so no player path is ever reached by a real packet. Every player-driven path in this
project was exercised by a **throwaway probe plugin** built in the scratchpad, copied into
`run/plugins/`, and deleted afterwards — never part of the repo. It builds a `java.lang.reflect
.Proxy` `Player` and `PlayerInventory`, swaps `Bukkit.server` for a delegating proxy so
`getPlayerExact` finds it, calls `getPluginCommand(...).execute(sender, …)` directly
(`Bukkit.dispatchCommand` throws for a proxy sender on Paper), and fires real
`PlayerInteractEvent` / `InventoryClickEvent` objects at the real registered listeners. Everything
below the entry point is production code; the click itself is not. What a vanilla client actually
sends for a drag, a shift-click or a number-key swap has never been tested here — say so when you
report a smoke run.

## Framework landmines

Each of these cost real time to find. Symptom first, then the rule.

**`$` in a placeholder value throws.** The core's `MiniMessagePlaceholder.replace(String)` is
`text.replaceAll("<name>", value)` underneath, so any value containing `$` — which is every
formatted price — blows up with `IndexOutOfBoundsException`. Never call `placeholder.replace`
directly. Use `Lang.send` / `Lang.getComponent`, which resolve through `Placeholder.parsed` and
are safe.

**Use `@Column(primaryKey = true)`, never `@Id`.** The DDL builder makes `@Id` imply
`AUTO_INCREMENT` even on a `VARCHAR`, and the repository's entity metadata ignores
`@Column(name = …)` on an `@Id` field, so the DDL and the runtime disagree about the column name.
Verified in bytecode twice.

**Every `@Entity` declares its own setter for each primitive field.** VInject's entity transformer
emits `ALOAD 1` regardless of field type, so a *generated* setter for an `int`/`long`/`boolean`
fails bytecode verification at load time. Write the setter by hand.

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

**Give every `@RegisterReloadHook` an explicit priority.** With none, yours and the config's own
generated hook both resolve to 10, the hook set is a `HashSet`, and the tie breaks in unspecified
iteration order — so a hook that reads config values may run *before* the config is reloaded.
Reload hooks that consume config use `priority = 0`.

**MockBukkit's `UnimplementedOperationException` extends `TestAbortedException`.** A test that
touches an unimplemented mock method is **skipped, not failed** — green suite, no signal. This is
the whole reason the suite must report `Skipped: 0`.

**Adventure refuses to initialise under MockBukkit.** `BukkitAdventureBridge` genuinely throws, so
component-producing code sits behind seams — `Texts`/`LangTexts` with `FakeTexts` in the test
tree, `ItemText`/`AdventureItemText` with `LegacyItemText`. That is why those interfaces exist;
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
