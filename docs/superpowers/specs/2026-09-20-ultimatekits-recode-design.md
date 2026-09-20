# UltimateKits 5 – Recode Design

Status: approved for implementation (2026-09-20).
Companion documents:

- `docs/reference/legacy-feature-spec.md` – what the legacy plugin does. The source of truth for
  feature parity. Section numbers below like "spec 3.6" refer to it.
- `docs/reference/songoda-core-5.md` – verified API surface of SongodaCore 5 (what the framework
  gives us, with real signatures).
- `docs/superpowers/plans/2026-09-20-ultimatekits-recode-implementation.md` – the staged
  implementation plan derived from this design.

## 1. Goals and non-goals

Goals:

1. Feature parity with UltimateKits 4.10 as described in the feature spec, minus the deliberate
   changes listed in section 7.
2. Predictable memory on large servers: nothing held in memory scales with the number of players
   who ever joined, and nothing is kept alive for blocks in unloaded chunks or worlds.
3. A code base a human can maintain and extend: small classes with one job, framework plumbing
   at the edges, domain logic free of Bukkit where practical, and unit tests on everything that
   can be tested without a running server.
4. A published `UltimateKits-API` module that third-party plugins can compile against.
5. Everything the framework already offers (SongodaCore 5 / VortexCore / VInject) is used instead
   of re-implemented.

Non-goals for 5.0:

- Migration of legacy configs, YAML data and the H2 database. This is the very last stage and is
  designed for (section 9) but not built until everything else is reviewed and tested.
- The in-game settings editor (`/kitadmin settings`). SongodaCore 5 has no config GUI. Settings
  are edited in YAML and applied with `/kitadmin reload`.
- Anvil-based text input. All text input uses the core's chat prompts.
- Economy providers other than Vault. The core only bridges Vault; the plugin keeps a tiny
  economy port so another provider can be added later without touching callers.
- Hologram plugins other than the core's own hologram system.
- Historical features that were removed before 4.10 (spec 10.11).

## 2. Framework capabilities and gaps

Verified against `SongodaCore-5.0.0-SNAPSHOT` (build 2026-09-09). `SongodaPlugin` is a thin
subclass of a relocated `VortexPlugin` (`com.songoda.core.vortexcore.*`) and bundles VInject
(`net.vortexdevelopment.vinject.*`). Full signatures in `docs/reference/songoda-core-5.md`.

| Area | Use from the core | We build ourselves |
|---|---|---|
| Lifecycle, DI | `SongodaPlugin`, `@Root`, `@Component`, `@Inject`, `@PostConstruct`, `@RegisterReloadHook`, `@RegisterListener`, `@Api` | nothing |
| Commands | `@Command`, `@SubCommand`, `@Param`, `@Sender`, `@Permission`, `@TabComplete`, `@Resolver` + `ParameterResolver` | a `Kit` parameter resolver and tab completers |
| Config | `@YamlConfiguration`, `@YamlDirectory`, `@YamlItem`, `@YamlId`, `@Comment`, `ItemStackSerializer`, `ConfigurationContainer.saveConfig` | a lossless kit item serializer (base64 of `ItemStack.serializeAsBytes()`) |
| Text | `lang.yml` via `Lang`, MiniMessage via `AdventureUtils`, `MiniMessagePlaceholder`, `TimeUtils.secondsToTime` | nothing |
| GUI | `Gui`, `PaginatedGui`, `GuiItem`, `ItemStackBuilder`, `setOnBottomClick`, `setOnClose`, `setPreviusGui` (sic) | a small `GuiStyle` helper for the configurable border pattern and buttons; the roulette animation on top of `Gui` |
| Text input | `ChatPrompts.promptPlayer(player, Consumer<String>)` | a wrapper that cancels prompts on quit and reopens the previous GUI |
| Economy | `EconomyHook.getEconomy()` → `Optional<EconomyWrapper>` (Vault) | `Economy` port interface with a Vault adapter and a "none" adapter |
| Holograms | `Hologram`, `HologramManager` (create/remove, chunk load/unload aware, placeholders) | hologram line composition from the configured layout |
| Database | `initDatabase(DataMigration...)` in `onPluginLoad`, `@Entity`, `@Column`, `@Repository extends CrudRepository`, H2/MySQL/MariaDB from the core's `database.yml` | entities and repositories for kit blocks and cooldowns |
| Scheduling | `SchedulerUtils` (Folia-aware) | nothing |
| Items | `ItemStackBuilder`, `HeadUtils.applyTexture` | key/crate item tagging via `PersistentDataContainer` (no NBT API in the core) |
| Integrations | `@PlaceholderApiExpansion`, bStats via `getBstatsPluginId()` | UltimateStacker/BetterDrops exemption tags on display item entities (metadata only) |

Rules for the implementer:

- Before writing a helper, check `docs/reference/songoda-core-5.md`. If the core has it, use it.
- Never read or write YAML by hand when a VInject config class can own the file.
- All user-visible text lives in `lang.yml` and is sent through `Lang`. No hard-coded English.
- Bukkit API calls happen on the main thread. Repositories may save asynchronously; anything
  that touches Bukkit objects afterwards is scheduled back with `SchedulerUtils.runTask`.

## 3. Architecture

### 3.1 Modules

```
UltimateKits (pom, Java 17, Paper API 1.21.11 provided, SongodaCore 5)
├── UltimateKits-API     published; interfaces, records, enums, events; depends on Paper API only
└── UltimateKits-Plugin  shaded plugin jar; everything else
```

The API module must not reference SongodaCore, VInject or any plugin class. It may reference
Bukkit types (`ItemStack`, `Player`, `Location`, `Event`) because it is a Bukkit plugin API.

The plugin compiles against Paper API 1.21.11, the same version SongodaCore 5 uses. This also
unlocks MockBukkit 4.x for tests. `api-version` in `plugin.yml` stays `1.18` unless a 1.21-only
API is needed.

### 3.2 Layers inside the plugin

```
command/  gui/  listener/           ← Bukkit-facing entry points, thin, no business rules
        │
service layer (kit/, reward/, cooldown/, block/, key/, crate/, category/)
        │                          ← business rules; Bukkit types allowed as data, no Bukkit calls
persistence (config/, *Repository) ← VInject YAML classes and DB entities/repositories
integration (economy/, hook/)      ← adapters around external plugins and the core's hooks
```

Guidelines:

- A service receives its collaborators via `@Inject`. Nothing reaches for a singleton except the
  framework statics the core forces (`Lang`, `SchedulerUtils`, `ConfigurationContainer`).
- Services expose small interfaces from the API module where third parties need them
  (`KitManager`, `KitBlockManager`, `CooldownManager`, `KitGiver`). How VInject exposes an
  implementation under its interface is unverified (see the reference doc); the facade
  `UltimateKitsApiImpl` may inject the concrete classes and expose them as the interfaces.
- Anything with a real algorithm (chance rolling, subset selection, cooldown math, hologram
  line composition, inventory space counting, roulette timing) is a plain class with no
  framework annotations so it can be unit-tested by construction.
- GUIs are classes that build a `Gui`/`PaginatedGui` and delegate every click to a service
  method. They contain layout, not rules.

### 3.3 Package layout (plugin)

```
com.songoda.ultimatekits
  UltimateKits                      root plugin class
  api/        UltimateKitsApiImpl   @Api facade, wires API interfaces, registers provider
  kit/        KitDefinition (YAML item), KitDirectory (@YamlDirectory "kits"), KitManagerImpl,
              KitOrder, KitPermissions
  reward/     RewardRoller (chances), RewardSelector (subsets), RewardDeliverer (item/command/money),
              InventorySpace, ArmorEquipper, KitGiverImpl (orchestrates a give), GiveRequest/GiveResult
  cooldown/   CooldownEntity, CooldownRepository, CooldownManagerImpl (per-online-player cache)
  block/      KitBlockEntity, KitBlockRepository, KitBlockManagerImpl, BlockPosition,
              KitBlockListener, decor/ (HologramDecor, DisplayItemDecor, ParticleDecor,
              DecorLifecycle, WorldListener)
  category/   CategoryDefinition, CategoriesConfig (@YamlConfiguration "categories.yml"), CategoryManager
  key/        KeyDefinition, KeysConfig, KeyItems (PDC tagging), KeyRedeemService
  crate/      CrateDefinition, CratesConfig, CrateItems, CrateOpenService, CrateListener
  economy/    Economy (port), VaultEconomy, NoEconomy, EconomyProvider
  config/     GeneralSettings, InterfaceSettings, HologramSettings, ParticleSettings (config.yml sections)
  gui/        GuiStyle, Prompts, player/ (KitSelectorGui, CategorySelectorGui, PreviewGui,
              ConfirmBuyGui, RouletteGui), admin/ (KitEditorGui, EditorSession, GeneralOptionsGui,
              SellingOptionsGui, GuiOptionsGui, BlockEditorGui, DecorOptionsGui, CategoryEditorGui)
  command/    KitCommand, PreviewKitCommand, KitAdminCommand, KitResolver, Completions
  listener/   PlayerSessionListener (join/quit: cooldown cache, prompts, sessions), StarterKitListener
  hook/       PlaceholderApiExpansion
  startup/    DefaultKits, KitImporter (interface), ImportRunner
```

Names are suggestions; the implementer may rename when a better name appears, but keeps the
package boundaries.

### 3.4 Threading model

- Main thread: all Bukkit interaction, all GUI code, all reward delivery, all cache mutation.
- Async: repository saves (`saveAsync`) and the initial per-player cooldown load on join.
  Results are handed back to the main thread before touching caches or Bukkit objects.
- On `onPluginDisable`: flush pending saves synchronously, close all plugin GUIs (returning
  editor items and delivering pending roulette rewards first), remove display item entities and
  holograms, cancel tasks.

## 4. Domain model and API

### 4.1 API module contents (`com.songoda.ultimatekits.api`)

```
UltimateKitsApi        interface: kits(), kitBlocks(), cooldowns(), giver(); static get()
UltimateKitsProvider   static holder set by the plugin (also registered in Bukkit ServicesManager)

kit/
  Kit                  read-only view: key, displayName, title, delay (Duration or seconds),
                       price, link, hidden, displayItem, category, animation, order, items
  KitItem              sealed interface: ItemReward(ItemStack, RewardOptions),
                       CommandReward(String command, RewardOptions),
                       MoneyReward(BigDecimal amount, RewardOptions)
  RewardOptions        record: chancePercent (0 = always), displayItem, displayName, displayLore
  KitAnimation         enum NONE, ROULETTE
  KitCategory          key, displayName, icon
  KitManager           getKit(key), getKits(), getVisibleKits(player), createKit(key), deleteKit(key),
                       existsKit(key), getCategories()
block/
  KitBlock             read-only: BlockPosition, kitKey, KitBlockType, DecorFlags
  BlockPosition        record: worldName, x, y, z; toLocation() returns Optional<Location>
  KitBlockType         enum PREVIEW, CRATE, CLAIM
  DecorFlags           record: hologram, particles, displayItems, displayItemOverride
  KitBlockManager      getBlock(position), getBlocks(kitKey), bind(position, kitKey), unbind(position)
cooldown/
  CooldownManager      getRemaining(playerId, kitKey) → Optional<Duration>, hasClaimed(playerId, kitKey),
                       reset(playerId, kitKey)
give/
  GiveSource           enum CLAIM, PURCHASE, KEY, CRATE, COMMAND, STARTER
  GiveRequest          record: player, kit, source, itemLimit (all or N), multiplier, ignoreCooldown,
                       ignoreInventorySpace
  GiveResult           sealed: Given(items), Refused(Reason) with Reason enum
                       (COOLDOWN, ALREADY_CLAIMED, NO_SPACE, NO_PERMISSION, CANCELLED, NO_ECONOMY,
                       INSUFFICIENT_FUNDS)
  KitGiver             give(GiveRequest) → GiveResult
key/
  KeyDefinition        name, itemCount (all or N), kitMultiplier, glow
  CrateDefinition      name, itemCount, kitMultiplier
event/
  KitPreGiveEvent      cancellable; player, kit, source; setCancelled
  KitGivenEvent        player, kit, source, list of delivered rewards
```

Third parties read kits, react to gives and can trigger a give. Editing kit contents through the
API is not needed for 5.0 (YAGNI); the plugin-internal `KitDefinition` is mutable.

### 4.2 Kit semantics (unchanged from the spec unless noted)

- `key`: lower-case identifier given at creation; also the YAML file name `kits/<key>.yml`.
- `displayName`: derived from the key (underscores → spaces, Title Case) unless `title` is set.
- `delay`: seconds; `0` = no cooldown; `-1` = single use.
- `price` and `link` are mutually exclusive; setting one clears the other.
- `order`: integer used for the global order in the selector; reordering swaps two kits' order
  values and saves only those two files.
- Items keep their insertion order.

### 4.3 Reward selection rules (decided; replaces spec quirks 3.8 and 10.4)

1. Roll every reward's chance first (`chancePercent` 0 or 100 = always).
2. If the request has an item limit N, pick N rewards at random from the ones that passed. Failed
   rolls never consume a slot.
3. Apply the multiplier by repeating steps 1–2 that many times.
4. ROULETTE: exactly one reward, chosen weighted by chance among all rewards (a 0 chance counts
   as 100); item limit and multiplier are ignored except that a multiplier N runs N spins in a
   row.

### 4.4 Give pipeline (`KitGiverImpl.give`)

```
checks:   permission (unless source bypasses) → cooldown / single use (unless ignoreCooldown)
          → economy availability + balance (PURCHASE only) → select rewards → inventory space
          (unless ignored; 1 slot for roulette)
event:    KitPreGiveEvent (cancellable)
commit:   withdraw money (PURCHASE) → record cooldown → deliver rewards (or start roulette with
          the winner already chosen) → KitGivenEvent → messages/sounds
```

The cooldown is recorded only in the commit phase, so opening a confirm GUI or failing a check
never touches it. If delivery throws after withdrawal, the money is refunded and the failure is
logged with the kit key.

## 5. Persistence and configuration

### 5.1 Files (all owned by VInject classes; friendly keys with spaces)

| File | Class | Contents |
|---|---|---|
| `config.yml` | `GeneralSettings`, `InterfaceSettings`, `HologramSettings`, `ParticleSettings` (one `@YamlConfiguration` per top-level section) | spec 7.1 minus the settings dropped in section 7 |
| `lang.yml` | core `Lang` | every string; grouped `General`, `Commands`, `Gui.<Menu>`, `Hologram`, `Items.Key`, `Items.Crate` |
| `kits/<key>.yml` | `KitDirectory` (`@YamlDirectory(dir = "kits", target = KitDefinition.class)`) | one file per kit |
| `categories.yml` | `CategoriesConfig` | `Map<String, CategoryDefinition>` |
| `keys.yml`, `crates.yml` | `KeysConfig`, `CratesConfig` | `Map<String, KeyDefinition>` / `Map<String, CrateDefinition>` with Regular/Ultra/Insane defaults |

Kit reward items are stored losslessly: a `@YamlSerializer` for `ItemReward` writes
`Item: <base64 of ItemStack.serializeAsBytes()>` plus the reward options as sibling keys. Icons
that admins may want to edit by hand (kit display item, category icon) use the core's friendly
`ItemStackSerializer` mapping. Commands and money rewards are plain YAML values
(`Command: "give {player} stone"`, `Money: 250.0`).

Saving is per kit file (`ConfigurationContainer.saveItemObject(kit)`); a change to one kit never
rewrites another file.

### 5.2 Database (core-provided connection, table prefix from the core)

| Table | Columns | Notes |
|---|---|---|
| `kit_blocks` | id, world (String), x, y, z, kit_key, type, hologram, particles, display_items, display_item_override | unique index on (world, x, y, z) |
| `cooldowns` | id, player_uuid, kit_key, claimed_at (epoch millis) | unique index on (player_uuid, kit_key) |

Cooldown rows are loaded per player on join (async) into a `Map<UUID, Map<String, Instant>>` and
evicted on quit. Claims write through the cache and `saveAsync`. Rows whose kit no longer exists
are ignored on read and deleted lazily. Kit blocks are loaded once at startup into a
`Map<BlockPosition, KitBlockEntity>`; this is small (one entry per placed block) and never
contains Bukkit objects.

### 5.3 Reload

`/kitadmin reload` runs `runReloadHooks()`. Config, lang, kits, categories, keys and crates are
`@RegisterReloadHook` classes. A `DecorLifecycle` reload hook rebuilds holograms and display
items for loaded chunks because their content depends on kit and config data.

## 6. Robustness and failure modes

These rules exist because the legacy plugin lost player items, consumed keys without rewards and
corrupted block data. Each rule has at least one unit test in the plan.

### 6.1 The kit editor never touches the admin's inventory

- The editor is a 6-row `Gui`. Function buttons live in the editor's bottom row, not in the
  player's hotbar. The admin's inventory is never saved, cleared or replaced.
- The admin drags items from their own inventory into the item area. Items in the item area are
  copied into the kit when the editor saves.
- On close (normal close, player quit, plugin disable, or an exception in a click handler), every
  item still in the item area is handed back to the admin (`Inventory.addItem`, remainder dropped
  at their feet). A test asserts that the returned stacks equal the placed stacks.
- The editor saves the kit on close and after every function-button action, so a crash between
  actions loses at most the current drag.

### 6.2 Keys, crates and roulette: decide, consume, deliver, in that order and in one tick

- The winning reward(s) are selected before any animation starts.
- Order within one tick: verify the key/crate tag on the hand slot → run the give pipeline
  (checks, selection, cooldown record, immediate delivery or pending registration) → on a
  `Given` result remove exactly one item from that same slot. A refused result leaves the item
  untouched, so a key is never consumed without an owed reward, and a reward is never owed
  without the key being consumed in the same tick.
- The roulette GUI is only a visualisation of a reward that is already owed.
- Owed rewards are tracked in a `PendingRewards` component keyed by player. The roulette GUI
  delivers on completion; `PlayerSessionListener` delivers on quit (into the offline inventory is
  not possible, so the reward is delivered on the next join from the persisted pending row);
  `onPluginDisable` delivers to online players before closing GUIs. Pending rewards are persisted
  (`pending_rewards` table) so a crash mid-animation still pays out on next join.
- The roulette GUI cannot be closed by the player until it finishes; if the server forces a close
  the pending path above still pays.

### 6.3 Kit blocks and worlds

- Block records hold `BlockPosition(worldName, x, y, z)`; a Bukkit `Location`/`World` is
  resolved only at the moment of use and never stored in a field.
- A record whose world is not loaded is dormant: no hologram, no display item, no particles, no
  click handling. It is never deleted, modified or rewritten because its world is missing.
- `WorldLoadEvent`/`WorldUnloadEvent` and `ChunkLoadEvent`/`ChunkUnloadEvent` drive decor
  creation and removal. Startup iterates already-loaded chunks once.
- Writes are per record (`repository.save(entity)` / `delete(entity)`); the plugin never
  serialises the whole block set from memory back to storage.
- A block-break unbind deletes exactly that record.

### 6.4 Display item entities and holograms

- Display item entities are tagged with a plugin PDC key and a session id (the core's hologram
  system does the same). On chunk load, tagged entities from a previous session are removed
  before new ones spawn, so a crash never leaves duplicates.
- Only one entity per kit block; spawn is idempotent (check before spawn).
- Removed on chunk unload, world unload, kit unbind, kit deletion and plugin disable.

### 6.5 Sessions, prompts and GUIs

- Edit sessions (`EditorSession`, category rename, prompts) are keyed by player UUID and removed
  on quit. A chat prompt callback that fires for an offline player is ignored.
- Every click handler runs inside a guard that logs the exception with the GUI name and closes
  the GUI cleanly (running the return-items/pending-reward logic) instead of leaving the player
  in a half-broken menu.
- GUIs re-read state from services when reopened; no GUI caches kit data across opens.

### 6.6 Delivery and money

- Inventory space is counted before anything is consumed or withdrawn.
- Purchase order: withdraw → deliver → on delivery exception refund and log. Balance is
  checked immediately before withdrawing (not when the confirm GUI opened).
- A console command reward that fails does not abort the remaining rewards; it is logged with
  the kit key and command.
- Item rewards that do not fit (should not happen after the space check, but stacks can merge
  unexpectedly) are dropped at the player's feet, never discarded.

### 6.7 Persistence errors

- A kit file that fails to deserialise is skipped with one log line naming the file and the
  cause; the other kits load. The file is never overwritten by the plugin until an admin fixes
  or deletes it.
- Database unavailability at startup disables the plugin with a clear message rather than
  running with an empty block set that would later be saved back.
- `saveAsync` failures are logged; the in-memory cache stays authoritative for the session.

### 6.8 Memory

- No per-player data lives longer than the player's session except pending rewards (small,
  bounded by the number of interrupted roulettes).
- Decor tasks exist only for blocks in loaded chunks. One repeating task per decor type iterates
  the active set; no task per block.
- Kit selector GUIs rebuild per open and are released on close. The rainbow border refresh is
  one task per open GUI, cancelled on close.

## 7. Legacy quirk decisions

| # | Spec quirk | Decision for 5.0 |
|---|---|---|
| 1 | Players need `ultimatekits.preview.<kit>` to see anything; `UltimateKits.use` dead | Non-hidden kits are visible and previewable by default. New setting `Kits.Require Preview Permission` (default `false`) restores per-kit gating. `UltimateKits.use` is dropped. `ultimatekits.claim.<kit>`, `ultimatekits.buy.<kit>`, `ultimatekits.admin` unchanged. |
| 2 | Uncategorised kits unreachable once a category exists; max 7 categories, no paging | Category selector is a `PaginatedGui` with no cap. If uncategorised kits exist, a final "Other kits" button (name in lang) opens them. |
| 3 | Crates ignore item count; key "amount override" unimplemented; crates identified by lore | Crates honour item count and multiplier exactly like keys. Amount override is dropped. Keys and crates are identified by PDC tags only. |
| 4 | Chance rolls consume subset slots; roulette gives one item | Section 4.3 rules. |
| 5 | Cooldown written when a CLAIM block only opened the buy GUI | Cooldown written only on successful delivery (section 4.4). |
| 6 | Selling/GUI options reuse the block-editor title; hard-coded English; roulette message shows item type | Every GUI has its own title key; zero hard-coded strings; roulette message shows the item's display name. |
| 7 | Editor stashes the admin inventory | Section 6.1. |
| 8 | `/kit <kit> all` spams the sender | One summary message with the recipient count. Console may target players. |
| 9 | Hologram tokens swapped | New MiniMessage-style placeholders in `Hologram.Lines`: `<title>`, `<action>` (claim/key/buy line by block type and price), `<preview>` (preview hint). Migration maps the old tokens. |
| 10 | Legacy leftovers | `/kit` chat cancel listener, armour-stand protection, stale setting descriptions, legacy config migrations: not carried over. |
| 11 | Removed historical features | Not brought back. |
| 12 | OP-only hard-coded lore in the preview buy button | Dropped. |
| 13 | Roulette-specific auto-equip setting unused | Only one auto-equip setting. |
| 14 | Default kits Tools, Better Tools, Brianna | Tools and Better Tools are created when no kit exists. The author head kit is dropped. |
| 15 | Essentials/CMI import on first start | Part of the migration stage (section 9). |
| 16 | Kit block main-hand-only, sneak-left-click ignored | Kept: sneaking bypasses kit block handling for left clicks so admins can break blocks. Sneak + right click with admin permission opens the block editor. |
| 17 | `System.Language` setting selecting a `*.lang` file | Dropped. The core's `Lang` owns a single `lang.yml`; translations are distributed as replacement files. |

## 8. Testing strategy

Stack (mirrors CherryCore): JUnit 5 (`junit-bom`), AssertJ, Mockito with the inline agent,
MockBukkit `mockbukkit-v1.21` matching the Paper API version, JaCoCo report. Tests run with
`mvn verify`; the VInject transformer already runs on test classes.

What to test and how:

- Pure classes (`RewardRoller`, `RewardSelector`, cooldown math, `KitOrder`, hologram line
  composition, `InventorySpace`, `BlockPosition`, key/crate lore composition, `TimeUtils`
  formatting we depend on) → plain JUnit with injected `Random`/`Clock`.
- Services with collaborators (`KitGiverImpl`, `KeyRedeemService`, `CrateOpenService`,
  `CooldownManagerImpl`, `KitBlockManagerImpl`) → Mockito for repositories/economy, MockBukkit
  for players and inventories where an `ItemStack`/`Inventory` must behave realistically.
- Robustness rules from section 6 → one test each, named after the rule (e.g.
  `editorReturnsItemsToAdminOnForcedClose`, `keyIsNotConsumedWhenSlotChanged`,
  `blockWithUnloadedWorldStaysDormantAndUnmodified`).
- GUIs → test the model behind them (which items appear for which player state), not pixel
  positions. Click handlers are tested through the service they call.
- Do not test: Bukkit behaviour itself, MiniMessage rendering, the core's GUI engine, exact
  YAML formatting produced by VInject.

Coverage target: the `reward`, `cooldown`, `block`, `key`, `crate` and `kit` packages above 85 %
line coverage; the overall plugin above 70 %. Numbers are a signal for the review pass, not a
gate.

## 9. Migration (last stage, design constraint only)

The startup sequence has one extension point: `startup.KitImporter` with `boolean applies()`
and `void run()`, executed by `ImportRunner` in `onPluginEnable` after repositories are ready and
before default kits are created. `DefaultKits` is the only importer in 5.0 (it applies when no
kit exists). The migration stage adds importers for the legacy `kit.yml`/`category.yml`/
`data.yml`/`keys.yml`/`crates.yml`/H2 and for Essentials/CMI without changing anything else.

The implementer must not read the legacy repository's config or storage code before the
migration stage.

## 10. Working method for the implementing session

- The main session is an orchestrator: it keeps the plan, dispatches stages to sub-agents, reads
  their reports, runs the build and tests, and commits. It does not write large amounts of code
  itself.
- Each stage: implement (sub-agent, TDD where the code is testable) → build and tests green →
  fresh-eyes review sub-agent (correctness, section 6 rules, SOLID/YAGNI, over-abstraction, race
  conditions) → simplification sub-agent if the review flags complexity → fix → commit.
- Reviewers get this design, the spec and the diff; they do not get the implementer's
  reasoning, so their view is fresh.
- Commits: one per infrastructure change (dependency, test setup), one per implemented stage
  (or two if a stage naturally splits). Messages carry the why (decisions, rejected
  alternatives). Follow the `git-commit` skill.
- Verification before claiming a stage done: `mvn -B verify` passes, the shaded jar exists, and
  for stages that change startup wiring the plugin enables on the Paper server in `run/`
  (start, wait for "Done", check the log for the plugin's enable line and stack traces, stop).
  Use this sparingly; it is slow.
- Comments in code: almost none. Reasoning goes into commit messages.

## 11. Open questions and risks

- SongodaCore 5 is a snapshot; signatures in `docs/reference/songoda-core-5.md` were verified on
  2026-09-20 and may drift. If a call does not compile, re-verify with `javap` against the
  resolved jar instead of guessing.
- `Gui.setOnBottomClick` exists, but the exact behaviour of `Gui` with items dragged from the
  player inventory into the top inventory must be verified early (stage 8 prototype). Fallback:
  handle `InventoryClickEvent`/`InventoryDragEvent` for the editor directly.
- `ChatPrompts` behaviour (does it consume the chat event, does it time out) must be checked in
  the prototype; the `Prompts` wrapper isolates the difference.
- The core's `Hologram` system uses fake armour stands or packets depending on server support;
  hologram Y-offset tuning is manual and part of e2e testing.
- Paper 26.x at runtime vs. 1.21.11 at compile time: material and item API drift is possible;
  keep item handling behind `ItemStackBuilder` and `ItemStack.serializeAsBytes()`.
