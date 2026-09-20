# UltimateKits 5 Recode – Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development to
> implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking. Read the
> "Working method" section before Task 0.

**Goal:** Rebuild UltimateKits from scratch on SongodaCore 5 with feature parity to the legacy
plugin, bounded memory, an API module, and unit tests, in ten reviewed stages plus a final
migration stage.

**Architecture:** Two Maven modules. `UltimateKits-API` holds framework-free interfaces,
records, enums and Bukkit events. `UltimateKits-Plugin` holds services (business rules, no
Bukkit calls), VInject-backed YAML config and database repositories, and thin Bukkit-facing
GUIs, commands and listeners. Rewards are decided, consumed and recorded in one tick; GUIs only
visualise. Block records never hold Bukkit objects.

**Tech Stack:** Java 17, Maven, Paper API 1.21.11 (provided), SongodaCore 5.0.0-SNAPSHOT
(VortexCore + VInject), Lombok, JUnit 5, AssertJ, Mockito, MockBukkit v1.21, JaCoCo.

**Spec:** `docs/superpowers/specs/2026-09-20-ultimatekits-recode-design.md` (design, decisions,
robustness rules), `docs/reference/legacy-feature-spec.md` (feature parity source),
`docs/reference/songoda-core-5.md` (verified framework API). Read all three before Task 0.

## Global Constraints

- Java 17 target (`<java.version>17</java.version>`); build and tests run on JDK 21+ (JDK 25 is
  installed). Paper API `1.21.11-R0.1-SNAPSHOT` provided scope.
- SongodaCore `5.0.0-SNAPSHOT` is the only framework. Use what
  `docs/reference/songoda-core-5.md` lists before writing a helper. Verify any signature not
  listed there with `javap` against the resolved jar; never guess.
- The API module depends on Paper API only. No SongodaCore, VInject or plugin types in it.
- Every user-visible string is a key in `lang.yml` and is sent through `Lang`. Zero hard-coded
  English in Java.
- All Bukkit calls on the main thread. Repository saves may be async; results return to the main
  thread via `SchedulerUtils.runTask` before touching Bukkit objects or caches.
- No `Location`/`World`/`Player` stored in a field of any service, entity or cache. Use
  `BlockPosition` and `UUID`.
- Section 6 of the design (robustness) is binding. Each rule listed there gets a named test.
- Almost no code comments. Reasoning goes into commit messages (`git-commit` skill, Conventional
  Commits, `--no-gpg-sign`, `Co-Authored-By` when the change is primarily the agent's).
- Do not open the legacy repository or its configs before Task 11. The feature spec is the only
  legacy source.
- Do not add dependencies beyond those named in this plan without stating why in the commit.

---

## Working method (orchestrator instructions)

The session executing this plan is an orchestrator. It keeps this file, dispatches tasks to
sub-agents, runs builds and tests, reviews reports and commits. It writes little code itself.

Per task:

1. **Implement** – dispatch one implementer sub-agent with: this task's section, the three spec
   documents' paths, the Global Constraints, and the instruction to work test-first for every
   pure class and service. The implementer reports what it built, what it tested, what it
   could not verify.
2. **Verify** – the orchestrator runs `mvn -B -q verify` and reads the surefire and JaCoCo output
   itself. Red means back to step 1.
3. **Review** – dispatch a fresh reviewer sub-agent that gets only: the diff (`git diff` against
   the last commit), the design doc, the feature spec section(s) named in the task, and the
   checklist below. It must not see the implementer's report. It returns findings ranked by
   severity with file:line.
4. **Simplify** – if the reviewer flags over-abstraction, duplicated logic, needless generality
   or a class that grew past one responsibility, dispatch a simplification sub-agent with the
   findings. Re-run verify.
5. **Commit** – one commit per task (two if the task section says so). Load the `git-commit`
   skill first. The message explains decisions and rejected alternatives, not the diff.
6. Tick the task's checkboxes in this file (commit the plan update together with the task).

Reviewer checklist (paste into the reviewer prompt):

- Does the code violate any rule in design section 6 (inventory never stashed; decide → consume
  → record → deliver in one tick; no Bukkit objects stored; per-record writes; sessions cleared
  on quit; click handlers guarded)?
- Race conditions: async callbacks touching Bukkit or caches; player offline when a callback
  fires; chunk unloaded between decision and action.
- Error handling: a single bad kit file, a failing console command, an economy failure, a null
  world. Does one failure take the rest down or corrupt data?
- SOLID/YAGNI: interfaces with one implementation and no test need; generic helpers for one
  caller; parameters nobody passes; abstraction layers that only forward.
- Framework use: hand-written YAML/inventory/command code where the core has it.
- Strings hard-coded, comments that restate code, methods longer than a screen.
- Tests: do they assert behaviour or implementation details? Are the section-6 tests present and
  named after the rule?

Server smoke test (used where a task says so): copy `UltimateKits-Plugin/target/UltimateKits-*.jar`
to `run/plugins/`, run `cd run && ./start.sh` in the background, wait for `Done (` in the console,
check for `[UltimateKits] Enabling` and the absence of stack traces, send `stop`. Budget: once
per task that changes startup wiring, not after every edit.

---

### Task 0: Build and test infrastructure

**Files:**
- Modify: `pom.xml` (properties, dependencyManagement, test dependencies, surefire, JaCoCo)
- Modify: `UltimateKits-Plugin/pom.xml` (MockBukkit test dependency)
- Create: `UltimateKits-API/src/test/java/com/songoda/ultimatekits/api/ApiModuleSmokeTest.java`
- Create: `UltimateKits-Plugin/src/test/java/com/songoda/ultimatekits/MockBukkitSmokeTest.java`

**Interfaces:**
- Produces: a green `mvn -B verify` with JUnit 5, AssertJ, Mockito (inline agent), MockBukkit
  and a JaCoCo report per module under `target/site/jacoco/`.

Requirements:

- `bukkit.api.version` → `1.21.11-R0.1-SNAPSHOT`. `plugin.yml` `api-version` stays `'1.18'`.
- Root `dependencyManagement`: `org.junit:junit-bom:6.1.3` (import), `org.mockito:mockito-bom:5.23.0`
  (import), `org.assertj:assertj-core:3.27.7`, `org.mockbukkit.mockbukkit:mockbukkit-v1.21:4.116.3`.
- Root test dependencies for both modules: `junit-jupiter`, `assertj-core`, `mockito-core`,
  `mockito-junit-jupiter`. Plugin module additionally `mockbukkit-v1.21` (test scope; it brings its
  own Paper API transitively, so exclude nothing but confirm `mvn dependency:tree` shows one
  paper-api version on the test classpath).
- `maven-surefire-plugin` 3.5.x with `<argLine>-javaagent:${mockitoAgentPath} -Dfile.encoding=UTF-8</argLine>`
  where `mockitoAgentPath` is resolved by `maven-dependency-plugin:properties`
  (`${org.mockito:mockito-core:jar}`). This removes the Mockito self-attach warning on JDK 21+.
- `jacoco-maven-plugin` 0.8.14: `prepare-agent` (append to the surefire argLine, so use
  `@{argLine}` in surefire) and `report` bound to `verify`.
- The VInject transformer already runs on `process-test-classes`; keep it.

Tests:

- `ApiModuleSmokeTest`: one test asserting `true` via AssertJ, proving the API module test setup.
- `MockBukkitSmokeTest`: `@BeforeEach MockBukkit.mock()`, `@AfterEach MockBukkit.unmock()`, one test
  that `server.addPlayer()` returns a player whose inventory is empty. Proves MockBukkit boots on
  this classpath.

- [ ] **Step 1: Apply the pom changes**
- [ ] **Step 2: Add both smoke tests**
- [ ] **Step 3: Run `mvn -B verify`; expect both tests to pass and JaCoCo reports to exist**
- [ ] **Step 4: Run `mvn -B -q package -DskipTests` and confirm the shaded jar still builds**
- [ ] **Step 5: Commit** – `build: set up JUnit 5, Mockito, MockBukkit and JaCoCo; compile against Paper 1.21.11`
  (explain in the body: 1.21.11 matches SongodaCore and MockBukkit 4.x; 1.18 runtime support is
  kept via api-version).

---

### Task 1: API module

**Files:**
- Delete: `UltimateKits-API/src/main/java/com/songoda/ultimatekits/api/UltimateKitsApi.java` (replaced)
- Create under `UltimateKits-API/src/main/java/com/songoda/ultimatekits/api/`:
  `UltimateKitsApi.java`, `UltimateKitsProvider.java`,
  `kit/Kit.java`, `kit/KitItem.java`, `kit/RewardOptions.java`, `kit/KitAnimation.java`,
  `kit/KitCategory.java`, `kit/KitManager.java`,
  `block/KitBlock.java`, `block/BlockPosition.java`, `block/KitBlockType.java`, `block/DecorFlags.java`,
  `block/KitBlockManager.java`,
  `cooldown/CooldownManager.java`,
  `give/GiveSource.java`, `give/GiveRequest.java`, `give/GiveResult.java`, `give/KitGiver.java`,
  `key/KeyDefinition.java`, `key/CrateDefinition.java`,
  `event/KitPreGiveEvent.java`, `event/KitGivenEvent.java`
- Test: `UltimateKits-API/src/test/java/com/songoda/ultimatekits/api/block/BlockPositionTest.java`,
  `.../give/GiveRequestTest.java`, `.../UltimateKitsProviderTest.java`

**Interfaces (exact; later tasks compile against these):**

```java
public interface UltimateKitsApi {
    KitManager kits();
    KitBlockManager kitBlocks();
    CooldownManager cooldowns();
    KitGiver giver();
    static UltimateKitsApi get() { return UltimateKitsProvider.get(); }
}

public final class UltimateKitsProvider {
    public static UltimateKitsApi get();            // throws IllegalStateException when unset
    public static boolean isAvailable();
    public static void register(UltimateKitsApi api);   // for the plugin only
    public static void unregister();
}

public interface Kit {
    String key();
    String displayName();                 // title if set, else derived from key
    Optional<String> title();
    long delaySeconds();                  // 0 none, -1 single use
    Optional<BigDecimal> price();
    Optional<String> link();
    boolean hidden();
    Optional<ItemStack> displayItem();
    Optional<String> categoryKey();
    KitAnimation animation();
    int order();
    List<KitItem> items();
    default boolean isSingleUse() { return delaySeconds() < 0; }
    default boolean isBuyable() { return price().isPresent() || link().isPresent(); }
}

public sealed interface KitItem permits KitItem.ItemReward, KitItem.CommandReward, KitItem.MoneyReward {
    RewardOptions options();
    record ItemReward(ItemStack item, RewardOptions options) implements KitItem {}
    record CommandReward(String command, RewardOptions options) implements KitItem {}   // without leading slash, {player} placeholder
    record MoneyReward(BigDecimal amount, RewardOptions options) implements KitItem {}
}

public record RewardOptions(int chancePercent, Optional<ItemStack> displayItem,
                            Optional<String> displayName, Optional<String> displayLore) {
    public static RewardOptions defaults();           // chance 0 (= always), empties
    public boolean alwaysGiven() { return chancePercent <= 0 || chancePercent >= 100; }
}

public enum KitAnimation { NONE, ROULETTE }

public interface KitCategory { String key(); String displayName(); ItemStack icon(); }

public interface KitManager {
    Optional<Kit> getKit(String key);
    List<Kit> getKits();                              // sorted by order
    List<Kit> getVisibleKits(Player viewer);          // not hidden, permission rule from design §7.1
    Kit createKit(String key);                        // throws IllegalArgumentException if exists or invalid key
    boolean deleteKit(String key);                    // also unbinds blocks
    List<KitCategory> getCategories();
}

public record BlockPosition(String worldName, int x, int y, int z) {
    public static BlockPosition of(Location location);
    public static BlockPosition of(Block block);
    public Optional<Location> toLocation();           // empty when Bukkit.getWorld(worldName) == null
    public Optional<Block> toBlock();
}

public enum KitBlockType { PREVIEW, CRATE, CLAIM; public KitBlockType next(); }

public record DecorFlags(boolean hologram, boolean particles, boolean displayItems, boolean displayItemOverride) {
    public static DecorFlags defaults();              // hologram true, particles true, displayItems true, override false
}

public interface KitBlock { BlockPosition position(); String kitKey(); KitBlockType type(); DecorFlags decor(); }

public interface KitBlockManager {
    Optional<KitBlock> getBlock(BlockPosition position);
    Collection<KitBlock> getBlocks();
    Collection<KitBlock> getBlocks(String kitKey);
    KitBlock bind(BlockPosition position, String kitKey);     // type PREVIEW, DecorFlags.defaults(); replaces an existing binding
    boolean unbind(BlockPosition position);
}

public interface CooldownManager {
    Optional<Duration> getRemaining(UUID playerId, Kit kit);  // empty when ready; for single-use kits empty unless claimed
    boolean hasClaimed(UUID playerId, Kit kit);
    void reset(UUID playerId, Kit kit);
}

public enum GiveSource { CLAIM, PURCHASE, KEY, CRATE, COMMAND, STARTER }

public record GiveRequest(Player player, Kit kit, GiveSource source, OptionalInt itemLimit,
                          int multiplier, boolean ignoreCooldown, boolean ignoreInventorySpace,
                          boolean ignorePermission) {
    public static GiveRequest claim(Player player, Kit kit);        // CLAIM, all items, x1, nothing ignored
    public static GiveRequest purchase(Player player, Kit kit);
    public static GiveRequest forced(Player player, Kit kit, GiveSource source); // ignores permission + cooldown (admin give, starter)
    public GiveRequest withItemLimit(int limit);
    public GiveRequest withMultiplier(int multiplier);
    public GiveRequest withIgnoreInventorySpace();
}

public sealed interface GiveResult permits GiveResult.Given, GiveResult.Refused {
    record Given(List<KitItem> rewards) implements GiveResult {}
    record Refused(Reason reason) implements GiveResult {}
    enum Reason { NO_PERMISSION, COOLDOWN, ALREADY_CLAIMED, NO_SPACE, NO_ECONOMY, INSUFFICIENT_FUNDS, CANCELLED, NOT_FOR_SALE }
}

public interface KitGiver { GiveResult give(GiveRequest request); }

public interface KeyDefinition   { String name(); OptionalInt itemCount(); int kitMultiplier(); boolean glow(); }
public interface CrateDefinition { String name(); OptionalInt itemCount(); int kitMultiplier(); }

public class KitPreGiveEvent extends PlayerEvent implements Cancellable { Kit getKit(); GiveSource getSource(); }
public class KitGivenEvent   extends PlayerEvent { Kit getKit(); GiveSource getSource(); List<KitItem> getRewards(); }
```

Requirements:

- Records and interfaces only; no logic beyond the helpers shown. Javadoc on every public type
  (this module is published), one or two sentences each; this is the exception to the
  no-comments rule.
- `BlockPosition.of` uses the world's name, never a `UUID`, so records survive world renames the
  same way the admin expects (the world folder name).
- `GiveRequest` validates `multiplier >= 1` and `itemLimit >= 1` in the compact constructor.
- Events use the standard static `HandlerList` boilerplate and are constructed on the main thread.

Tests (plain JUnit, no MockBukkit in this module):

- `BlockPositionTest`: value equality; `of(Location)` uses floor coordinates and world name (use
  a Mockito mock `World` with `getName()`).
- `GiveRequestTest`: factory defaults; rejects multiplier 0 and itemLimit 0; `withItemLimit`
  keeps the other fields.
- `UltimateKitsProviderTest`: `get()` throws before `register`; `isAvailable()` flips;
  `unregister` clears.

- [ ] **Step 1: Write the three tests**
- [ ] **Step 2: Write the API types**
- [ ] **Step 3: `mvn -B verify` green; `mvn -B javadoc:javadoc -pl UltimateKits-API` has no errors**
- [ ] **Step 4: Review gate**
- [ ] **Step 5: Commit** – `feat(api): define the public UltimateKits API contracts`

---

### Task 2: Domain core – kits, reward selection, give pipeline

**Files (all under `UltimateKits-Plugin/src/main/java/com/songoda/ultimatekits/`):**
- Create: `kit/KitDefinition.java`, `kit/KitNames.java`
- Create: `reward/RewardRoller.java`, `reward/RewardSelector.java`, `reward/InventorySpace.java`,
  `reward/ArmorEquipper.java`, `reward/RewardDeliverer.java`, `reward/RewardPresenter.java`,
  `reward/ImmediateRewardPresenter.java`, `reward/PendingReward.java`, `reward/PendingRewards.java`,
  `reward/KitGiverImpl.java`, `reward/GiveMessages.java`
- Create: `economy/Economy.java`, `economy/VaultEconomy.java`, `economy/NoEconomy.java`,
  `economy/EconomyProvider.java`
- Test: `UltimateKits-Plugin/src/test/java/com/songoda/ultimatekits/kit/KitNamesTest.java`,
  `.../kit/KitDefinitionTest.java`, `.../reward/RewardRollerTest.java`, `.../reward/RewardSelectorTest.java`,
  `.../reward/InventorySpaceTest.java`, `.../reward/ArmorEquipperTest.java`,
  `.../reward/RewardDelivererTest.java`, `.../reward/KitGiverImplTest.java`, `.../reward/PendingRewardsTest.java`

**Interfaces:**
- Consumes: everything from Task 1.
- Produces:

```java
// kit/KitDefinition – mutable, implements Kit; annotated for YAML in Task 3
public final class KitDefinition implements Kit {
    public KitDefinition(String key);
    public void setTitle(String title);  public void clearTitle();
    public void setDelaySeconds(long seconds);
    public void setPrice(BigDecimal price);   // clears link
    public void setLink(String link);         // clears price
    public void clearSale();
    public void setHidden(boolean hidden);
    public void setDisplayItem(ItemStack item); public void clearDisplayItem();
    public void setCategoryKey(String key);   public void clearCategory();
    public void setAnimation(KitAnimation animation);
    public void setOrder(int order);
    public void setItems(List<KitItem> items);
}

public final class KitNames {
    public static boolean isValidKey(String key);       // ^[a-z0-9_-]{1,32}$
    public static String normalizeKey(String input);    // lower-case, spaces → underscores
    public static String displayNameFor(String key);    // underscores → spaces, Title Case
}

// reward/RewardRoller
public final class RewardRoller { public RewardRoller(Random random); public List<KitItem> roll(List<KitItem> items); }

// reward/RewardSelector – implements design §4.3
public final class RewardSelector {
    public RewardSelector(RewardRoller roller, Random random);
    public List<KitItem> select(Kit kit, OptionalInt itemLimit, int multiplier);   // NONE animation
    public KitItem spin(Kit kit);                                                  // ROULETTE, chance-weighted
}

// reward/InventorySpace
public final class InventorySpace {
    public static int freeSlots(PlayerInventory inventory);          // storage slots only (0–35)
    public static int slotsNeeded(List<KitItem> rewards);            // item rewards only, stacks > max stack size count extra
    public static boolean fits(PlayerInventory inventory, List<KitItem> rewards);
}

// reward/ArmorEquipper
public final class ArmorEquipper { public boolean tryEquip(Player player, ItemStack item); }   // helmet/chest/legs/boots/elytra/shield/skull into an empty slot

// reward/RewardDeliverer
public final class RewardDeliverer {
    public RewardDeliverer(Economy economy, ArmorEquipper equipper, GeneralSettingsView settings, Logger logger);
    public void deliver(Player player, Kit kit, List<KitItem> rewards);   // items (placeholders replaced, equip, overflow dropped), console commands, money
}

// reward/RewardPresenter – how rewards are shown; NONE animation uses ImmediateRewardPresenter
public interface RewardPresenter { void present(Player player, Kit kit, List<KitItem> rewards, Runnable deliver); }

// reward/PendingRewards – rewards that are owed but not yet delivered (design §6.2)
public record PendingReward(UUID id, UUID playerId, String kitKey, GiveSource source, List<KitItem> rewards) {}
public interface PendingRewards {
    PendingReward add(UUID playerId, Kit kit, GiveSource source, List<KitItem> rewards);
    boolean deliver(Player player, UUID pendingId);      // false if already delivered
    void deliverAll(Player player);                      // on join / on disable
}

// economy/Economy – port
public interface Economy {
    boolean isAvailable();
    BigDecimal balance(OfflinePlayer player);
    boolean withdraw(OfflinePlayer player, BigDecimal amount);
    boolean deposit(OfflinePlayer player, BigDecimal amount);
    String format(BigDecimal amount);                    // uses the configured currency symbol
}

// reward/KitGiverImpl – implements KitGiver, design §4.4
public final class KitGiverImpl implements KitGiver {
    public KitGiverImpl(CooldownManager cooldowns, CooldownRecorder recorder, Economy economy, RewardSelector selector,
                        RewardDeliverer deliverer, RewardPresenter presenter, PendingRewards pending,
                        GeneralSettingsView settings, PluginManager pluginManager);
}
public interface CooldownRecorder { void record(UUID playerId, Kit kit, Instant when); }   // implemented by CooldownManagerImpl in Task 3
public interface GeneralSettingsView { boolean requireInventorySpace(); boolean autoEquipArmor(); boolean playClaimSound(); boolean requirePreviewPermission(); String currencySymbol(); }
```

Requirements:

- `KitGiverImpl.give` order, exactly: permission (`ultimatekits.claim.<key>` unless
  `ignorePermission`; for PURCHASE `ultimatekits.buy.<key>`) → single-use/cooldown (unless
  `ignoreCooldown`) → for PURCHASE: `kit.price()` present else `NOT_FOR_SALE`; economy available else
  `NO_ECONOMY`; balance ≥ price else `INSUFFICIENT_FUNDS` → select rewards → inventory space
  (1 slot for ROULETTE; unless `ignoreInventorySpace`) → `KitPreGiveEvent` (cancelled →
  `CANCELLED`) → withdraw (PURCHASE) → `recorder.record(now)` → NONE: `deliverer.deliver`;
  ROULETTE: `pending.add` then `presenter.present(player, kit, rewards, () -> pending.deliver(...))`
  → `KitGivenEvent` → `Given(rewards)`.
- If `deliver` throws for a PURCHASE, refund via `economy.deposit`, log, rethrow.
- Messages (received/purchased/refused reasons, sounds) are not sent by `KitGiverImpl`. Callers
  (commands, GUIs) translate `GiveResult` with `GiveMessages.send(player, kit, result)` so the
  giver stays free of `Lang`. `GiveMessages` uses `Lang` and is not unit-tested beyond key
  mapping.
- `RewardDeliverer`: replace `{player}`/`{PLAYER}`/`<PLAYER>` in item display name and lore and in
  commands; commands run via `Bukkit.dispatchCommand(console, cmd)` and a failing command is
  logged and skipped; money via `economy.deposit`, message key `General.Money Received`.
- `VaultEconomy` wraps `EconomyHook.getEconomy()` at call time (never caches the wrapper).
  `EconomyProvider` is a `@Component` exposing the active `Economy` (Vault when present, else
  `NoEconomy`), re-evaluated on reload.
- No VInject annotations on `RewardRoller`, `RewardSelector`, `InventorySpace`, `ArmorEquipper`,
  `KitNames`. `KitGiverImpl`, `RewardDeliverer`, `EconomyProvider`, `PendingRewardsImpl` (Task 3)
  are components; wiring them is Task 4.

Tests (Mockito for collaborators, MockBukkit where an `Inventory`/`ItemStack` must behave):

- `KitNamesTest`: valid/invalid keys, normalisation, display name (`better_tools` → `Better Tools`).
- `KitDefinitionTest`: `setPrice` clears link and vice versa; `displayName` falls back to derived;
  `isSingleUse`, `isBuyable`.
- `RewardRollerTest`: chance 0 and 100 always pass; chance 30 with a seeded `Random` gives the
  expected subset; empty list.
- `RewardSelectorTest`: failed rolls do not consume slots (`select` with limit 2 over items
  [100 %, 0 % never, 100 %] returns the two 100 % items); limit larger than passing items returns
  all passing; multiplier 3 concatenates three independent selections; `spin` never returns an
  item with weight 0 among others when a seeded random is used, and returns the only item when
  the kit has one.
- `InventorySpaceTest`: 36 free on an empty inventory; armour slots and offhand not counted;
  a 128-stone item reward needs 2 slots; commands and money need 0.
- `ArmorEquipperTest`: helmet goes to the helmet slot when empty, not when occupied; a sword is
  never equipped.
- `RewardDelivererTest`: item placeholders replaced; overflow dropped (`world.dropItem` observed
  via MockBukkit entity list); failing command does not stop the money reward; money deposited.
- `KitGiverImplTest` (one test per rule, named after it): `refusesWithoutClaimPermission`,
  `refusesWhenOnCooldown`, `refusesSingleUseAlreadyClaimed`, `refusesWithoutInventorySpace`,
  `refusesPurchaseWithoutEconomy`, `refusesPurchaseWithInsufficientFunds`,
  `cancelledPreGiveEventGivesNothingAndRecordsNoCooldown`, `recordsCooldownOnlyAfterChecksPass`,
  `withdrawsBeforeDeliveringAndRefundsWhenDeliveryFails`,
  `rouletteRegistersPendingRewardBeforePresenting`, `forcedRequestBypassesPermissionAndCooldown`,
  `ignoreInventorySpaceSkipsSpaceCheck`.
- `PendingRewardsTest` (against an in-memory implementation used only in tests, or the Task 3
  implementation with a mocked repository – the orchestrator decides; the interface contract is
  what matters): `deliverTwiceDeliversOnce`, `deliverAllDeliversEverythingOwedToThatPlayerOnly`.

- [ ] **Step 1: Write tests for `KitNames`, `KitDefinition`, `RewardRoller`, `RewardSelector`, `InventorySpace`, `ArmorEquipper`; implement until green**
- [ ] **Step 2: Write `RewardDelivererTest`, `KitGiverImplTest`, `PendingRewardsTest`; implement `Economy` port, `RewardDeliverer`, `KitGiverImpl`, `ImmediateRewardPresenter`, `GiveMessages`**
- [ ] **Step 3: `mvn -B verify` green; `reward` package ≥ 85 % line coverage in the JaCoCo report**
- [ ] **Step 4: Review gate (focus: §4.3, §4.4, §6.2, §6.6)**
- [ ] **Step 5: Commit** – `feat: implement the kit domain and the give pipeline`

---

### Task 3: Persistence and configuration

**Files:**
- Create `config/GeneralSettings.java`, `config/InterfaceSettings.java`, `config/HologramSettings.java`,
  `config/ParticleSettings.java`, `config/Settings.java` (implements `GeneralSettingsView` and the
  views below by delegating to the config objects)
- Create `UltimateKits-Plugin/src/main/resources/lang.yml`
- Create `kit/KitDirectory.java`, `kit/KitItemSerializer.java`, `kit/ItemCodec.java`, `kit/PaperItemCodec.java`,
  `kit/KitManagerImpl.java`, `kit/KitOrder.java`
- Create `category/CategoryDefinition.java`, `category/CategoriesConfig.java`, `category/CategoryManager.java`
- Create `key/KeyDefinitionEntry.java`, `key/KeysConfig.java`, `crate/CrateDefinitionEntry.java`, `crate/CratesConfig.java`
- Create `cooldown/CooldownEntity.java`, `cooldown/CooldownRepository.java`, `cooldown/CooldownManagerImpl.java`
- Create `block/KitBlockEntity.java`, `block/KitBlockRepository.java`, `block/KitBlockManagerImpl.java`
- Create `reward/PendingRewardEntity.java`, `reward/PendingRewardRepository.java`, `reward/PendingRewardsImpl.java`
- Test: `KitItemSerializerTest`, `KitOrderTest`, `KitManagerImplTest`, `CategoryManagerTest`,
  `CooldownManagerImplTest`, `KitBlockManagerImplTest`, `PendingRewardsImplTest`, `SettingsDefaultsTest`

**Interfaces:**
- Consumes: Task 1 API, Task 2 `KitDefinition`, `CooldownRecorder`, `GeneralSettingsView`, `PendingRewards`.
- Produces:

```java
@RegisterReloadHook @YamlConfiguration(file = "config.yml", path = "General")
public final class GeneralSettings { /* fields with @Comment, friendly keys:
   Show Commands In Preview=true, Play Sound On Claim=true, Require Inventory Space=true,
   Auto Equip Armor=true, Show Chance In Preview=true, Currency Symbol="$", Starter Kit="",
   Key Material=TRIPWIRE_HOOK, Roulette Duration Multiplier=1.0, Require Preview Permission=false */ }
@RegisterReloadHook @YamlConfiguration(file = "config.yml", path = "Interface")
public final class InterfaceSettings { /* Exit Button Material=OAK_DOOR, Buy Button Material=EMERALD,
   Glass Background=GRAY_STAINED_GLASS_PANE, Glass Edge=BLUE_STAINED_GLASS_PANE, Glass Corner=LIGHT_BLUE_STAINED_GLASS_PANE,
   Rainbow Glass=false, No Glass Borders=false */ }
@RegisterReloadHook @YamlConfiguration(file = "config.yml", path = "Hologram")
public final class HologramSettings { /* Lines: ["<title>", "<action>", "<preview>"] */ }
@RegisterReloadHook @YamlConfiguration(file = "config.yml", path = "Particles")
public final class ParticleSettings { /* Type=SPELL_WITCH (verify the enum name on 1.21: WITCH), Amount=25 */ }

public interface InterfaceSettingsView { Material exitButton(); Material buyButton(); Material glassBackground(); Material glassEdge(); Material glassCorner(); boolean rainbowGlass(); boolean noBorders(); }
public interface HologramSettingsView  { List<String> lines(); }
public interface ParticleSettingsView  { Particle type(); int amount(); }
public final class Settings implements GeneralSettingsView, InterfaceSettingsView, HologramSettingsView, ParticleSettingsView {}

public interface ItemCodec { byte[] encode(ItemStack item); ItemStack decode(byte[] bytes); }   // PaperItemCodec = serializeAsBytes/deserializeBytes

@YamlSerializer public final class KitItemSerializer implements YamlSerializerBase<KitItem> {}
// YAML shape per item:  Item: <base64> | Command: "..." | Money: 12.5 ; plus Chance, Display Item (friendly), Display Name, Display Lore when set

@RegisterReloadHook @YamlDirectory(dir = "kits", target = KitDefinition.class)
public final class KitDirectory { @YamlCollection Map<String, KitDefinition> kits; }

public final class KitOrder { public static void swap(List<KitDefinition> ordered, int indexA, int indexB); public static void normalize(List<KitDefinition> kits); }

public final class KitManagerImpl implements KitManager {
    public void save(KitDefinition kit);                 // saveItemObject(kit) – one file
    public Optional<KitDefinition> getDefinition(String key);
    public void moveLeft(String key); public void moveRight(String key);   // swap order with neighbour, save both
}

public final class CategoryManager { Optional<KitCategory> get(String key); List<KitCategory> all(); KitCategory create(String displayName); void rename(String key, String displayName); void setIcon(String key, ItemStack icon); void delete(String key); Optional<KitCategory> findByDisplayName(String plain); }

@Entity(table = "cooldowns") public final class CooldownEntity { Long id; UUID playerUuid; String kitKey; long claimedAt; }
@Repository public interface CooldownRepository extends CrudRepository<CooldownEntity, Long> { List<CooldownEntity> findByPlayerUuid(UUID playerUuid); }   // verify VInject derives query methods; else use query(...)
public final class CooldownManagerImpl implements CooldownManager, CooldownRecorder {
    public CooldownManagerImpl(CooldownRepository repository, Clock clock, Executor mainThread);
    public void load(UUID playerId);      // async find, then cache on main thread
    public void unload(UUID playerId);
}

@Entity(table = "kit_blocks") public final class KitBlockEntity implements KitBlock { Long id; String world; int x, y, z; String kitKey; KitBlockType type; boolean hologram, particles, displayItems, displayItemOverride; }
@Repository public interface KitBlockRepository extends CrudRepository<KitBlockEntity, Long> {}
public final class KitBlockManagerImpl implements KitBlockManager {
    public void loadAll();                                        // once at startup, sync
    public void setType(BlockPosition position, KitBlockType type);
    public void setDecor(BlockPosition position, DecorFlags flags);
    public void unbindAll(String kitKey);
    public void addListener(KitBlockChangeListener listener);     // decor lifecycle (Task 6) subscribes
}
public interface KitBlockChangeListener { void onBound(KitBlock block); void onChanged(KitBlock block); void onUnbound(KitBlock block); }

@Entity(table = "pending_rewards") public final class PendingRewardEntity { Long id; UUID pendingId; UUID playerUuid; String kitKey; GiveSource source; byte[] rewards; }  // rewards = KitItemSerializer output as YAML/JSON bytes, or one row per reward – implementer's choice, documented in the commit
@Repository public interface PendingRewardRepository extends CrudRepository<PendingRewardEntity, Long> { List<PendingRewardEntity> findByPlayerUuid(UUID playerUuid); }
public final class PendingRewardsImpl implements PendingRewards {}
```

Requirements:

- `lang.yml` contains every string from the feature spec (sections 3–6) under groups `General`,
  `Commands`, `Gui.Selector`, `Gui.Categories`, `Gui.Preview`, `Gui.Confirm`, `Gui.Roulette`,
  `Gui.Editor`, `Gui.GeneralOptions`, `Gui.SellingOptions`, `Gui.GuiOptions`, `Gui.BlockEditor`,
  `Gui.Decor`, `Gui.CategoryEditor`, `Hologram`, `Items.Key`, `Items.Crate`, `Prompts`. Distinct
  titles for every GUI (design §7.6). Placeholders as `<kit>`, `<player>`, `<price>`, `<time>`,
  `<amount>`, `<value>`. MiniMessage colours. Prefix under `General.Plugin Prefix`.
- Keys and crates: `keys.yml`/`crates.yml` hold `Map<String, KeyDefinitionEntry>` with defaults
  Regular (some items, x1), Ultra (all, x1), Insane (all, x2). `KeysConfig`/`CratesConfig` expose
  `Optional<KeyDefinition> get(String name)` and `Collection<KeyDefinition> all()`.
- `KitDirectory` skips a kit whose deserialisation throws: catch per entry is not possible inside
  VInject, so validate after load (`KitDefinition` with null key/items → log + remove from the
  map) and confirm in the prototype what VInject does on a broken file. Whatever it does, the
  plugin must never delete or overwrite that file. Record the finding in the commit message.
- `CooldownManagerImpl`: cache `Map<UUID, Map<String, Instant>>`; `record` updates the cache and
  `saveAsync`; single-use kits store the instant and `getRemaining` returns empty while
  `hasClaimed` returns true; stale rows for deleted kits are ignored.
- `KitBlockManagerImpl`: `Map<BlockPosition, KitBlockEntity>`; every mutation is one repository
  call on that entity; `bind` on an existing position updates the existing row; notifies
  listeners after the save call is issued.
- `DataMigration`s: none needed for 5.0 (VInject creates tables from entities). `initDatabase()`
  is called in `UltimateKits.onPluginLoad()` (Task 4).

Tests:

- `KitItemSerializerTest` with a fake `ItemCodec` (base64 of a marker string): round trip of all
  three reward types; options omitted when default; chance written when set.
- `KitOrderTest`: swap; normalize assigns 0..n-1 preserving order.
- `KitManagerImplTest`: `createKit` rejects duplicates and invalid keys, assigns next order;
  `getVisibleKits` hides hidden kits and respects `Require Preview Permission`; `deleteKit`
  unbinds blocks (mock `KitBlockManagerImpl`); `moveLeft` at index 0 is a no-op.
- `CategoryManagerTest`: create derives an UPPER_CASE key; `findByDisplayName` ignores colours.
- `CooldownManagerImplTest`: remaining time math with a fixed `Clock`; single-use semantics;
  `unload` evicts; `record` calls `saveAsync` once; rows for unknown kits ignored.
- `KitBlockManagerImplTest`: `bind` twice on one position keeps one entity and one row;
  `unbind` deletes exactly that entity; `unbindAll(kitKey)` leaves other kits' blocks; listener
  callbacks fire; `blockWithUnloadedWorldStaysDormantAndUnmodified` (a position whose world is
  missing is still returned by `getBlock` and no repository write happens).
- `PendingRewardsImplTest`: `deliverTwiceDeliversOnce`; `deliverAll` deletes the rows.
- `SettingsDefaultsTest`: a fresh `GeneralSettings` has the documented defaults (guards typos).

- [ ] **Step 1: Write `lang.yml` and the config classes; `SettingsDefaultsTest`**
- [ ] **Step 2: Kits: serializer + codec seam + directory + manager + order; tests**
- [ ] **Step 3: Categories, keys, crates configs; tests**
- [ ] **Step 4: Entities, repositories, cooldown/block/pending managers; tests**
- [ ] **Step 5: `mvn -B verify` green**
- [ ] **Step 6: Review gate (focus: §5, §6.3, §6.7, §6.8; YAML friendliness of `kits/<key>.yml`)**
- [ ] **Step 7: Commit** (two commits allowed: `feat: add configuration, language file and kit storage` and `feat: persist kit blocks, cooldowns and pending rewards in the database`)

---

### Task 4: Plugin bootstrap, commands, permissions

**Files:**
- Modify: `UltimateKits.java` (root), `UltimateKits-Plugin/src/main/resources/plugin.yml`
- Create: `api/UltimateKitsApiImpl.java`, `startup/KitImporter.java`, `startup/ImportRunner.java`,
  `startup/DefaultKits.java`, `listener/PlayerSessionListener.java`,
  `command/KitCommand.java`, `command/KitAdminCommand.java`, `command/KitResolver.java`,
  `command/Completions.java`, `command/TargetPlayers.java`
- Test: `DefaultKitsTest`, `ImportRunnerTest`, `TargetPlayersTest`, `KitCommandTest` (service-level: the
  methods the command delegates to), `PlayerSessionListenerTest`

**Interfaces:**
- Consumes: Tasks 1–3.
- Produces:

```java
public interface KitImporter { boolean applies(); void run(); }          // design §9
public final class ImportRunner { public ImportRunner(List<KitImporter> importers, Logger log); public void runAll(); }  // first importer whose applies() is true runs; others skipped; exceptions logged, never propagate
public final class DefaultKits implements KitImporter {}                 // applies when no kit exists; creates "tools" and "better_tools" per spec §4

public final class TargetPlayers { public static Optional<Collection<Player>> resolve(String arg); }  // "all" → online players, name → that player, unknown → empty
```

Requirements:

- `UltimateKits`: `onPluginLoad()` → `initDatabase()`; `onPluginEnable()` → `kitBlocks.loadAll()`,
  `importRunner.runAll()`, `UltimateKitsProvider.register(api)`, Bukkit `ServicesManager`
  registration; `onPluginDisable()` → `pendingRewards.deliverAll` for online players, close
  plugin GUIs, `UltimateKitsProvider.unregister()`. `getBstatsPluginId()` → `4198`.
- `UltimateKitsApiImpl` carries `@Api`, injects the four managers.
- `plugin.yml`: `softdepend: [Vault, PlaceholderAPI]`, permissions `ultimatekits.admin`
  (default op) with description; per-kit nodes are documented in the description of
  `ultimatekits.admin` (they cannot be enumerated). No `UltimateKits.use`.
- Commands (core annotations):
  - `/kit` aliases `kits`: `@BaseCommand` opens the selector – **added in Task 5**; in this task
    `@BaseCommand` sends `Commands.Kit Usage`. `@SubCommand("{kit}")` claims via
    `giver.give(GiveRequest.claim(...))` + `GiveMessages`. `@SubCommand("{kit} {target}")` requires
    `ultimatekits.admin`, `GiveRequest.forced(..., COMMAND)`, one summary message
    `Commands.Kit Given` with `<amount>` recipients (design §7.8). Tab completion: kit keys, then
    players + `all`.
  - `/kitadmin` aliases `kp`, `uk`, `ultimatekits`, permission `ultimatekits.admin`: `reload`
    (runReloadHooks + `Commands.Reloaded`), `createkit {name}` (normalize, validate, create,
    `Commands.Kit Created`; editor opening added in Task 8), `set {kit}` (targeted block within
    200 blocks via `player.getTargetBlockExact(200)`, bind, `Commands.Kit Set` with block type
    name), `remove` (unbind targeted block, `Commands.Kit Removed` / `Commands.No Kit Block`).
    `edit`, `categories`, `key`, `crate` are added in Tasks 6–8.
  - `KitResolver` (`@Resolver`, `ParameterResolver<Kit>`): resolves by key; unknown → null and the
    command sends `Commands.Unknown Kit`. Verify how the core reports unresolvable params in the
    prototype and adapt.
- `PlayerSessionListener`: join → `cooldowns.load`, `pendingRewards.deliverAll` (one tick later);
  quit → `cooldowns.unload`, session cleanup hook list (`SessionCleanup` interface, implemented by
  editor/prompts in Task 8).

Tests:

- `DefaultKitsTest`: applies only when no kit exists; creates two kits with the spec's delays.
- `ImportRunnerTest`: runs the first applicable importer only; an exception in an importer is
  logged and does not propagate.
- `TargetPlayersTest`: `all`, exact name, unknown.
- `KitCommandTest`: claim path sends the right message per `GiveResult`; admin give to `all`
  sends exactly one summary message to the sender (MockBukkit players).
- `PlayerSessionListenerTest`: join loads cooldowns and delivers pending; quit unloads and runs
  cleanups.

- [ ] **Step 1: Wire the root class and API impl; plugin.yml**
- [ ] **Step 2: Importers + default kits with tests**
- [ ] **Step 3: Commands, resolver, completions, session listener with tests**
- [ ] **Step 4: `mvn -B verify` green; server smoke test (plugin enables, `/kitadmin reload` works from console, `kits/tools.yml` and `kits/better_tools.yml` created, `lang.yml` written, tables created in H2)**
- [ ] **Step 5: Review gate (focus: startup order, §6.7 database failure, §3.4 disable sequence)**
- [ ] **Step 6: Commit** – `feat: bootstrap the plugin with commands, default kits and the API facade`

---

### Task 5: Player GUIs

**Files:**
- Create: `gui/GuiStyle.java`, `gui/MenuTitles.java`, `gui/player/KitSelectorGui.java`,
  `gui/player/KitSelectorModel.java`, `gui/player/CategorySelectorGui.java`,
  `gui/player/PreviewGui.java`, `gui/player/PreviewModel.java`, `gui/player/ConfirmBuyGui.java`,
  `gui/player/RouletteGui.java`, `gui/player/RouletteTimeline.java`, `gui/player/RoulettePresenter.java`,
  `gui/Menus.java`, `command/PreviewKitCommand.java`
- Modify: `command/KitCommand.java` (`@BaseCommand` opens selector/categories), `reward` wiring so
  `RewardPresenter` = `RoulettePresenter` for ROULETTE kits, `ImmediateRewardPresenter` otherwise
- Test: `KitSelectorModelTest`, `PreviewModelTest`, `RouletteTimelineTest`, `GuiStyleTest`

**Interfaces:**

```java
public final class GuiStyle {
    public GuiStyle(InterfaceSettingsView settings, Random random);
    public void applyBorder(Gui gui, int rows);                 // background/edge/corner pattern or nothing when noBorders
    public void randomizeBorder(Gui gui, int rows);             // rainbow refresh, called by a per-GUI task
    public ItemStack exitButton(); public ItemStack backButton(); public ItemStack buyButton(String priceText);
    public int[] contentSlots(int rows);                        // inner grid (7 wide) or full width when noBorders
    public int rowsFor(int itemCount);                          // 3..6 per spec §5.3
}

public final class Menus {   // the only entry point other packages use to open menus
    public void openKits(Player player);                        // categories exist → CategorySelectorGui, else KitSelectorGui
    public void openCategory(Player player, KitCategory category);
    public void openUncategorised(Player player);
    public void openPreview(Player player, Kit kit, @Nullable GuiHolder previous);
    public void openConfirmBuy(Player player, Kit kit, @Nullable GuiHolder previous);
}

public final class KitSelectorModel {
    public record Entry(Kit kit, ItemStack icon, List<String> loreKeysResolved) {}
    public List<Entry> entries(Player viewer, @Nullable String categoryKey);   // visible kits, ordered; lore per spec §3.1 incl. cooldown text via TimeUtils.secondsToTime
}
public final class PreviewModel { public List<ItemStack> previewItems(Kit kit, Player viewer); }   // display overrides, chance line, placeholders, PlaceholderAPI hook point (Task 9)
public final class RouletteTimeline {
    public RouletteTimeline(int itemCount, int winnerIndex, double durationMultiplier);
    public int totalTicks(); public int offsetAt(int tick); public boolean isTickSound(int tick); public boolean finished(int tick);
}   // deterministic: ends with the winner in the centre slot
public final class RoulettePresenter implements RewardPresenter {}   // opens RouletteGui; on GUI completion runs deliver; GUI is non-closable until done
```

Requirements (spec §5.1–5.5):

- Selector: `PaginatedGui` when entries exceed one page; info book at (0,4); exit bottom
  centre; left click → preview, right click → claim or confirm buy (link kits send the link and
  close). Admin middle-click reorder mode is **Task 8**.
- Category selector: `PaginatedGui`; buttons only for categories with at least one visible kit;
  "Other kits" button when uncategorised visible kits exist (design §7.2).
- Preview: rows by `GuiStyle.rowsFor`; back button when `previous != null`; Buy Now when
  `kit.isBuyable()` (price shown as 0 for players with the claim permission); the Edit button is
  **Task 8**.
- Confirm buy: Yes → `giver.give(GiveRequest.purchase(...))` + `GiveMessages`; No → `Gui.Confirm.Cancelled`.
- Roulette: 3 rows, pointers at slots 4 and 22, row 1 strip, glass rows re-randomised each tick,
  click sound on `isTickSound`, level-up sound on finish, message `Gui.Roulette.Won` with the
  item's display name, GUI closes 50 ticks after finishing. `setOnClose` re-opens while not
  finished (the pending reward path guarantees payout regardless). Roulette state is per GUI
  instance, never static.
- Every click handler is wrapped by `GuiStyle.guard(gui, handler)` (or an equivalent in `Menus`)
  that catches, logs with the GUI title and closes the GUI (design §6.5).
- Rainbow refresh: one `SchedulerUtils.runTaskTimer` per open GUI, cancelled in `setOnClose`.

Tests:

- `KitSelectorModelTest`: hidden kits excluded; order respected; category filter; cooldown lore
  variants (ready / remaining / already claimed / no access) with a mocked `CooldownManager`.
- `PreviewModelTest`: display item override, display name/lore override, chance line only when
  enabled and chance set, commands hidden when the setting is off, `{PLAYER}` replaced.
- `RouletteTimelineTest`: `finished(totalTicks())` true; `offsetAt(totalTicks())` centres the
  winner; multiplier 2 doubles `totalTicks` (±1); monotonic slow-down.
- `GuiStyleTest`: `rowsFor` boundaries (7 → 3, 8 → 4, 15 → 4, 16 → 5, 23 → 5, 24 → 6);
  `contentSlots(3)` with borders = 7 slots in the middle row; without borders = 27.

- [ ] **Step 1: `GuiStyle` + tests; `Menus` skeleton**
- [ ] **Step 2: Selector + category selector (models tested)**
- [ ] **Step 3: Preview + confirm buy; `/previewkit` (`pk`, `preview`) and `/kit` base command**
- [ ] **Step 4: Roulette timeline + GUI + presenter wiring**
- [ ] **Step 5: `mvn -B verify` green; server smoke test: `/kit` opens, preview opens, a roulette kit pays out (create one via YAML)**
- [ ] **Step 6: Review gate (focus: §6.2 roulette, §6.5 guards, §6.8 tasks cancelled on close)**
- [ ] **Step 7: Commit** – `feat: add the player-facing kit, category, preview, purchase and roulette menus`

---

### Task 6: Kit blocks and decorations

**Files:**
- Create: `block/KitBlockListener.java`, `block/KitBlockInteraction.java`,
  `block/decor/HologramLines.java`, `block/decor/HologramDecor.java`, `block/decor/DisplayItemDecor.java`,
  `block/decor/ParticleDecor.java`, `block/decor/DecorLifecycle.java`, `block/decor/WorldListener.java`,
  `gui/admin/BlockEditorGui.java`, `gui/admin/DecorOptionsGui.java`
- Modify: `gui/Menus.java` (`openBlockEditor`, `openDecorOptions`), `command/KitAdminCommand.java` (`edit` without args)
- Test: `HologramLinesTest`, `KitBlockInteractionTest`, `DecorLifecycleTest`, `DisplayItemDecorTest`

**Interfaces:**

```java
public final class KitBlockInteraction {    // pure decision logic for a click on a kit block (spec §3.5 table)
    public enum Action { PREVIEW, CLAIM_OR_BUY, REDEEM_KEY, NEED_KEY, OPEN_BLOCK_EDITOR, IGNORE }
    public static Action decide(KitBlockType type, org.bukkit.event.block.Action click, boolean sneaking, boolean holdingKey, boolean admin, boolean mainHand);
}
public final class HologramLines {
    public static List<String> compose(List<String> layout, Kit kit, KitBlockType type, Economy economy);   // <title>, <action>, <preview> per design §7.9; unknown text kept verbatim
}
public interface Decor { void show(KitBlock block, Location location); void hide(KitBlock block); void refresh(KitBlock block); void hideAll(); }
public final class DecorLifecycle implements KitBlockChangeListener, ReloadHook {   // @RegisterReloadHook
    public void onChunkLoad(Chunk chunk); public void onChunkUnload(Chunk chunk); public void onWorldLoad(World w); public void onWorldUnload(World w);
    public void activateLoaded();          // startup: iterate loaded worlds/chunks once
    public Set<BlockPosition> active();    // blocks currently decorated (loaded chunk + flags)
}
```

Requirements:

- `KitBlockListener`: `PlayerInteractEvent` (main hand only, `useInteractedBlock` cancelled for
  kit blocks), `BlockBreakEvent` (unbind + `General.Kit Unassigned`), `BlockPlaceEvent` against a
  kit block cancelled, `EntityPickupItemEvent`/`InventoryPickupItemEvent` for display items
  cancelled. Key handling (`REDEEM_KEY`) calls `KeyRedeemService` from **Task 7**; in this task
  `REDEEM_KEY`/`NEED_KEY` send `General.Need Key` (Task 7 replaces the branch).
- Sneak + right click + admin → `Menus.openBlockEditor`. Sneak + left click → `IGNORE`.
- CLAIM blocks: `giver.give(GiveRequest.claim(...))`; if `kit.isBuyable()` and the player lacks
  the claim permission → confirm buy / link, without touching cooldowns (design §7.5).
- `HologramDecor`: id `ultimatekits:<world>:<x>:<y>:<z>`, `Hologram` created through
  `HologramManager.createHologram`, lines from `HologramLines`, Y offset by line count and by
  `displayItems` flag; lowered for chest/sign/ender chest types.
- `DisplayItemDecor`: one `Item` entity per block, `setGravity(false)`, `setPickupDelay(Integer.MAX_VALUE)`,
  `setVelocity(0)`, PDC tag `ultimatekits:display_item` = session id, metadata `US_EXEMPT`,
  `displayItem`, `betterdrops_ignore`; cycles kit items every 30 ticks (or the single display item
  with override); one repeating task iterating `DecorLifecycle.active()`; on `show` first removes
  any entity in the chunk carrying the tag with a different session id (design §6.4).
- `ParticleDecor`: one repeating task every 5 ticks over active blocks with the flag, using
  `ParticleSettingsView`.
- `DecorLifecycle`: subscribes to `KitBlockManagerImpl`; `active()` = blocks whose `toLocation()`
  is present and chunk loaded; `refresh` on kit save (price/title changes) via a
  `KitChangeListener` hook on `KitManagerImpl` (add `addListener` there in this task).
- `BlockEditorGui` (spec §5.10) and `DecorOptionsGui` (§5.11) with distinct titles. The "Edit kit"
  button is added in **Task 8** together with the kit editor; leave the slot empty until then.
- `/kitadmin edit` (no args): targeted block within 200 blocks bound → `openBlockEditor`, else
  `Commands.No Kit Block`.

Tests:

- `KitBlockInteractionTest`: every row of the spec §3.5 table plus sneak variants and off-hand.
- `HologramLinesTest`: crate block action line; link kit; priced kit; free kit preview line;
  literal lines kept; empty action line omitted.
- `DecorLifecycleTest`: `blockInUnloadedChunkIsNotActive`, `chunkLoadActivatesAndChunkUnloadDeactivates`,
  `worldUnloadDeactivatesWithoutRepositoryWrites` (mock repository verifies zero interactions),
  `bindInLoadedChunkShowsDecorImmediately`, `flagOffHidesThatDecorOnly`.
- `DisplayItemDecorTest` (MockBukkit): `showIsIdempotent` (one entity after two `show` calls),
  `staleEntitiesFromPreviousSessionAreRemovedOnShow`, `hideRemovesEntity`.

- [ ] **Step 1: Interaction decision table + hologram lines (pure) with tests**
- [ ] **Step 2: Decor implementations + lifecycle + world listener with tests**
- [ ] **Step 3: Block listener, block editor and decor GUIs, `/kitadmin edit`**
- [ ] **Step 4: `mvn -B verify` green; server smoke test: `/kitadmin set tools` on a block, hologram and floating item appear, restart shows exactly one floating item, block break unbinds**
- [ ] **Step 5: Review gate (focus: §6.3, §6.4, §6.8, thread safety of chunk events)**
- [ ] **Step 6: Commit** – `feat: bind kits to blocks with holograms, display items and particles`

---

### Task 7: Keys and crates

**Files:**
- Create: `key/KeyItems.java`, `key/KeyRedeemService.java`, `crate/CrateItems.java`,
  `crate/CrateOpenService.java`, `crate/CrateListener.java`, `key/KeyPlaceListener.java`
- Modify: `block/KitBlockListener.java` (REDEEM_KEY branch), `command/KitAdminCommand.java` (`key`, `crate`)
- Test: `KeyItemsTest`, `KeyRedeemServiceTest`, `CrateItemsTest`, `CrateOpenServiceTest`

**Interfaces:**

```java
public final class KeyItems {
    public static final NamespacedKey KIT = ...("key_kit"), DEFINITION = ...("key_definition");   // "*" kit = any
    public ItemStack create(Optional<Kit> kit, KeyDefinition definition, int amount);   // material from settings, name/lore from lang, glow per definition
    public Optional<KeyTag> read(ItemStack item);                                       // record KeyTag(Optional<String> kitKey, String definitionName)
}
public final class KeyRedeemService {
    public enum Outcome { REDEEMED, WRONG_KIT, NOT_A_KEY, SLOT_CHANGED, REFUSED }
    public record Result(Outcome outcome, Optional<GiveResult> give) {}
    public Result redeem(Player player, Kit kit, EquipmentSlot hand);   // re-reads the hand slot, verifies tag, consumes ONE, then gives (KEY source, itemLimit/multiplier from the definition, ignoreCooldown = true)
}
public final class CrateItems { public ItemStack create(Kit kit, CrateDefinition definition, int amount); public Optional<CrateTag> read(ItemStack item); }
public final class CrateOpenService { public Result open(Player player, EquipmentSlot hand); }   // same Outcome/Result shape as keys, CRATE source
```

Requirements:

- Order per design §6.2: `redeem` reads and verifies the tag on the hand slot, builds the
  `GiveRequest`, calls `giver.give`, and consumes one key **only if** the result is `Given`.
  `give` for NONE delivers synchronously and for ROULETTE registers the pending reward before
  returning, so the key is always consumed in the same tick the reward became owed, and a
  refused give leaves the key untouched. The slot is re-read before consuming; a mismatch (which
  cannot happen within one tick) is logged as `SLOT_CHANGED`.
- Keys are consumed one at a time from the exact hand slot (`amount - 1` or remove).
- Key items cannot be placed (`BlockPlaceEvent` cancelled when the item carries the tag).
- Crates: right click anywhere (air or block) → `CrateOpenService.open`; left click → preview
  (spec §3.7). Crates honour their item count (design §7.3).
- `/kitadmin key {kit|all} {keyname} {target} [amount]` and `/kitadmin crate {target} {kit} {crate} [amount]`
  (argument order as in the spec, kept for muscle memory): recipients get `Items.Key.Received` /
  `Items.Crate.Received`; the sender gets one confirmation (design §6.1 quirk fixed). Tab
  completion for key/crate names.

Tests:

- `KeyItemsTest`: tag round trip; "any" key; lore lines for some/all items and multiplier.
- `KeyRedeemServiceTest`: `keyIsNotConsumedWhenGiveIsRefused`, `exactlyOneKeyIsConsumedOnSuccess`,
  `keyForAnotherKitIsRejectedAndKept`, `anyKeyOpensAnyKit`, `nonKeyItemIsRejected`, request has the
  definition's item limit and multiplier and `ignoreCooldown`.
- `CrateItemsTest`, `CrateOpenServiceTest`: mirror the key tests; `crateHonoursItemCount`.

- [ ] **Step 1: Items + tag reading with tests**
- [ ] **Step 2: Redeem/open services with tests; listeners; block listener branch**
- [ ] **Step 3: Admin commands + completions**
- [ ] **Step 4: `mvn -B verify` green**
- [ ] **Step 5: Review gate (focus: §6.2 ordering, tab completion, PDC keys namespaced correctly)**
- [ ] **Step 6: Commit** – `feat: add kit keys and crates`

---

### Task 8: Admin editors

**Files:**
- Create: `gui/Prompts.java`, `gui/admin/EditorSession.java`, `gui/admin/EditorSessions.java`,
  `gui/admin/KitEditorGui.java`, `gui/admin/EditorLayout.java`, `gui/admin/EditorItemLore.java`,
  `gui/admin/GeneralOptionsGui.java`, `gui/admin/SellingOptionsGui.java`, `gui/admin/GuiOptionsGui.java`,
  `gui/admin/CategoryEditorGui.java`
- Modify: `gui/Menus.java` (`openKitEditor`, `openGeneralOptions`, …, `openCategoryEditor`),
  `gui/player/PreviewGui.java` (Edit button for admins), `gui/player/KitSelectorGui.java` (middle-click
  reorder mode), `gui/admin/BlockEditorGui.java` ("Edit kit" button), `command/KitAdminCommand.java`
  (`edit {kit}`, `categories`, `createkit` opens the editor), `listener/PlayerSessionListener.java`
  (session cleanup), `UltimateKits.java` (disable closes editors returning items)
- Test: `EditorLayoutTest`, `EditorSessionTest`, `EditorItemLoreTest`, `PromptsTest`, `CategoryEditorFlowTest`

**Interfaces:**

```java
public final class Prompts {   // wrapper over ChatPrompts (design §2)
    public void ask(Player player, String langKey, Consumer<String> onAnswer, Runnable onCancel);   // cancels on quit; "cancel" input → onCancel
    public void askNumber(Player player, String langKey, Consumer<BigDecimal> onAnswer, Runnable onCancel);   // non-number → Prompts.Not A Number + onCancel
    public void cancel(UUID playerId);
}
public final class EditorLayout {
    public static final int ROWS = 6;
    public static int[] itemSlots();                     // 10..43 minus 17 and 36 (32 slots), as in spec §5.6
    public static boolean isItemSlot(int rawSlot);
    public static final int SLOT_INFO = 4, SLOT_EXIT = 8, SLOT_BACK = 0, SLOT_FUNCTION_MODE = 48, SLOT_GENERAL = 45, SLOT_SELLING = 46, SLOT_GUI = 47, SLOT_ADD_COMMAND = 49, SLOT_ADD_MONEY = 50, SLOT_CLONE = 51, SLOT_ANIMATION = 52;   // bottom row = function bar (design §6.1)
}
public final class EditorSession {
    public EditorSession(UUID adminId, String kitKey);
    public boolean functionMode(); public void toggleFunctionMode();
    public List<ItemStack> takeItemsFromGrid(Inventory top);         // reads item slots in order, clears them, returns stacks
    public List<KitItem> toKitItems(Inventory top, Map<Integer, RewardOptions> optionsBySlot);   // ItemStack → ItemReward; marker papers → CommandReward/MoneyReward
    public Map<Integer, RewardOptions> optionsBySlot();
}
public final class EditorSessions implements SessionCleanup { Optional<EditorSession> get(UUID admin); EditorSession start(UUID admin, String kitKey); void end(UUID admin); Collection<EditorSession> all(); }
public final class EditorItemLore { public static ItemStack decorate(KitItem item, boolean functionMode); public static ItemStack commandMarker(String command); public static ItemStack moneyMarker(BigDecimal amount); public static Optional<KitItem> fromMarker(ItemStack stack); }   // markers carry a PDC tag, never rely on display names
```

Requirements:

- **Prototype first** (design §11): a throwaway class in the run server that opens a 6-row `Gui`
  with `setCancelClick(false)`, `setOnBottomClick`, `setOnTopClick`, `setOnGlobalDrag`, and logs
  what the core lets through for: drag from player inventory into the top grid, shift-click,
  number-key swaps, double-click collect, closing with an item on the cursor. Record findings in
  the commit message and choose: use the core's hooks, or register a dedicated `Listener` for the
  editor inventory. Then delete the prototype.
- Kit editor behaviour per spec §5.6 with these changes: function bar in the editor's bottom row
  (slots 45–52), admin inventory untouched (design §6.1); item area accepts drags; in function
  mode the grid is locked and clicks edit `RewardOptions` (shift-left +5 % wrapping 100→5,
  shift-right −5 % wrapping to 100, left → prompt material, middle → prompt display name, right →
  prompt lore); markers for commands (`Add Command` prompt) and money (`Add Economy` number prompt);
  `Clone Kit` prompt → `KitManagerImpl` copy + open the clone's editor; `Kit Animation` toggles.
- **Save**: on every function action and on close: `toKitItems` → `kit.setItems` → `save`.
- **Close** (normal, quit, disable, guarded exception): `takeItemsFromGrid` → `player.getInventory().addItem`
  → remainder `world.dropItemNaturally` at the player; markers are not returned (they are not real
  items). `EditorSessions.end`.
- Prompts: closing the GUI, prompting, then reopening the same menu with fresh data. `onCancel`
  reopens too.
- General options (§5.7): delay prompt (`-1` allowed), category prompt matched by
  `CategoryManager.findByDisplayName` with right-click unassign, destroy with typed confirmation
  (`Prompts.Confirm Destroy` requires the exact key) → `deleteKit` (unbinds blocks, removes decor).
- Selling options (§5.8) with its own title; price requires `economy.isAvailable()`; link/price
  mutual exclusion via `KitDefinition` setters; hologram refresh via the kit change listener.
- GUI options (§5.9): title set/reset; display item from hand / remove; hide toggle.
- Category editor (§5.12): `PaginatedGui`, create via prompt (no cap), left-click rename prompt,
  middle-click icon from hand, right-click delete (kits keep running uncategorised).
- Preview `Edit` button (0,4) for `ultimatekits.admin`; selector middle-click reorder mode:
  `KitManagerImpl.moveLeft/moveRight` and redraw.
- `/kitadmin edit {kit}`, `/kitadmin categories`, `createkit` opens the editor.

Tests:

- `EditorLayoutTest`: 32 item slots, 17 and 36 excluded, function slots not item slots.
- `EditorSessionTest` (MockBukkit inventories): `takeItemsFromGridReturnsExactlyThePlacedStacksAndClearsThem`
  (this is the §6.1 test), `markersBecomeCommandAndMoneyRewards`, `optionsBySlotFollowTheItem`.
- `EditorItemLoreTest`: chance line, function-mode help lines, marker round trip via PDC.
- `PromptsTest` (ChatPromptService stubbed via `ChatPrompts.setService`): quit cancels;
  non-number → cancel path; answer path.
- `CategoryEditorFlowTest`: create/rename/delete through `CategoryManager` with the model used by
  the GUI (test the model, not slots).

- [ ] **Step 1: Prototype the core `Gui` behaviour on the run server; record findings; delete the prototype**
- [ ] **Step 2: `Prompts`, `EditorLayout`, `EditorSession`, `EditorItemLore` with tests**
- [ ] **Step 3: Kit editor GUI + close/return + save; disable hook; quit cleanup**
- [ ] **Step 4: Option GUIs, category editor, preview Edit button, selector reorder, commands**
- [ ] **Step 5: `mvn -B verify` green; server smoke test: create a kit, drag items in, close, reopen shows items and the admin's inventory is unchanged; `/kitadmin reload` while an editor is open does not lose items**
- [ ] **Step 6: Review gate (focus: §6.1, §6.5, prompt/quit races, save frequency)**
- [ ] **Step 7: Commit** (two commits allowed: `feat: add the kit editor` and `feat: add kit option and category editor menus`)

---

### Task 9: Remaining features

**Files:**
- Create: `listener/StarterKitListener.java`, `hook/PlaceholderApiLore.java`
- Modify: `gui/player/PreviewModel.java` (PlaceholderAPI hook point), `UltimateKits.java` (bStats already set in Task 4; verify)
- Test: `StarterKitListenerTest`, `PlaceholderApiLoreTest`

Requirements:

- Starter kit (spec §3.9): on `PlayerJoinEvent` with `!player.hasPlayedBefore()`, if
  `General.Starter Kit` names an existing kit → `giver.give(GiveRequest.forced(player, kit, STARTER).withIgnoreInventorySpace())`
  one tick later. Unknown name → one warning at reload time, not per join.
- PlaceholderAPI: `PlaceholderApiLore.apply(List<String> lore, Player viewer)` uses
  `PlaceholderAPI.setPlaceholders` when the plugin is enabled (class-presence guarded), identity
  otherwise. No `_` space hack (spec §8 quirk).
- Confirm `getBstatsPluginId()` returns `4198` and metrics start without errors on the run server.

Tests:

- `StarterKitListenerTest`: first join gives; returning player does not; missing kit does nothing.
- `PlaceholderApiLoreTest`: identity when PlaceholderAPI is absent.

- [ ] **Step 1: Implement with tests**
- [ ] **Step 2: `mvn -B verify` green**
- [ ] **Step 3: Review gate**
- [ ] **Step 4: Commit** – `feat: add starter kits and PlaceholderAPI support in kit previews`

---

### Task 10: Final review, simplification and documentation

**Files:**
- Modify: `README.md` (short "Building" and "Configuration files" sections), create `CLAUDE.md`
  (repo conventions: module rules, where strings live, test stack, how to run the smoke test),
  `docs/superpowers/plans/...` (tick boxes)

Steps:

- [ ] **Step 1: Whole-codebase review** – dispatch two fresh reviewers in parallel: one for
  correctness and design §6 across the whole plugin, one for simplification (dead code,
  one-implementation interfaces without a test reason, duplicated lore/item code, classes over
  ~200 lines, packages that leak Bukkit calls into services). Collect findings.
- [ ] **Step 2: Fix and simplify** – implementer sub-agent applies the accepted findings; tests stay green.
- [ ] **Step 3: Coverage check** – JaCoCo: `reward`, `cooldown`, `block`, `key`, `crate`, `kit` ≥ 85 %;
  add tests where a branch with a rule from design §6 is uncovered.
- [ ] **Step 4: Full server smoke test** – fresh `run/plugins` (delete old data), enable, create
  kit, bind block, hand out a key, redeem it, reload, restart, verify no duplicate display items,
  stop. Read the log for warnings from VInject/VortexCore about our classes.
- [ ] **Step 5: Docs** – README and CLAUDE.md.
- [ ] **Step 6: Commit** – `refactor: simplify after the full review` and `docs: describe the build, configuration files and repo conventions`

---

### Task 11: Migration from legacy installations (last; blocked until the user says go)

Do not start this task autonomously. Stop after Task 10, report, and wait for the user's review
and e2e testing. When the user starts this task:

- Analyse the legacy repository's `kit.yml`, `category.yml`, `data.yml`, `keys.yml`, `crates.yml`,
  `config.yml`, `*.lang` and the `blockdata` H2 table formats **then**, not before.
- Implement `startup.KitImporter`s: `LegacyYamlImporter` (kits incl. NBT item strings → `ItemStack`,
  per-item options, categories, keys/crates definitions, cooldown timestamps → `cooldowns` rows,
  config keys → new settings including hologram token mapping `{TITLE}`→`<title>`,
  `{RIGHT-CLICK}`→`<action>`, `{LEFT-CLICK}`→`<preview>`), `LegacyBlockDataImporter` (H2/MySQL
  `blockdata` → `kit_blocks`), `EssentialsKitImporter`, `CmiKitImporter` (spec §8). Each `applies()`
  only when its source exists and no kit exists yet; legacy files are renamed to `*.migrated`
  after success, never deleted.
- Tests with fixture files captured from a legacy installation.

---

## Self-review against the design (done at planning time)

- Design §4 API → Task 1. §4.3/§4.4 → Task 2. §5 → Task 3. §6.1 → Task 8. §6.2 → Tasks 2, 5, 7.
  §6.3/§6.4 → Task 6. §6.5 → Tasks 5, 8. §6.6 → Task 2. §6.7 → Tasks 3, 4. §6.8 → Tasks 3, 5, 6.
  §7 decisions → Tasks 3 (7.1 setting, 7.13, 7.14), 5 (7.2, 7.6, 7.12), 7 (7.3), 2 (7.4, 7.5),
  4 (7.8, 7.10), 6 (7.9, 7.16). §9 → Tasks 4, 11. Spec §3.9 → Task 9. Spec §8 integrations →
  Tasks 2 (Vault), 6 (stacker tags), 9 (PlaceholderAPI, bStats).
- Every named type used in a later task is defined in an earlier one (`GeneralSettingsView` and
  `CooldownRecorder` in Task 2, implemented in Task 3; `Menus` in Task 5, extended in 6 and 8;
  `SessionCleanup` in Task 4, implemented in Task 8; `KitBlockChangeListener` in Task 3, consumed
  in Task 6).
- Deliberately not pre-written: method bodies, GUI slot-by-slot code, lang strings. The
  implementer derives them from the feature spec; the reviewer checks them against it.
