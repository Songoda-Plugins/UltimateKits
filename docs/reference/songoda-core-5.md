# SongodaCore 5 – verified API reference

Verified with `javap` against `com.songoda:SongodaCore:5.0.0-SNAPSHOT` (build
`5.0.0-20260909.143342-2`) on 2026-09-20. If something here does not compile, re-verify against
the resolved jar with `javap -cp <jar> -public <class>` instead of guessing.

## Shape

- `com.songoda.core.SongodaPlugin extends com.songoda.core.vortexcore.VortexPlugin`. The only
  SongodaCore-specific class. Everything else is VortexCore relocated to
  `com.songoda.core.vortexcore.*` plus VInject at `net.vortexdevelopment.vinject.*`.
- The core compiles against Paper API `1.21.11-R0.1-SNAPSHOT`.
- Runtime libraries are downloaded by the server through `plugin.yml` `libraries:` (HikariCP,
  MySQL/MariaDB/H2 drivers, Gson, Jackson, Adventure 4.26.1 incl. MiniMessage). Do not shade
  them again.
- Resources shipped: `database.yml` (connection settings, owned by the core), `global.yml`,
  `sky.yml`, `vinject.properties`.
- Softdepends declared by the core: ProtocolLib, PlaceholderAPI, Essentials, ShopGUIPlus.

## Lifecycle (`VortexPlugin`)

```java
protected abstract void verifyLicense() throws PluginVerificationException;
protected abstract KnownServerVersions getMinimumServerVersion(); // SongodaPlugin provides a default
public    abstract void onPreComponentLoad();   // before the DI container is built
public    abstract void onPluginLoad();         // call initDatabase(...) here, and only here
protected abstract void onPluginEnable();
protected abstract void onPluginDisable();
protected abstract Integer getBstatsPluginId();  // null disables metrics
protected void initDatabase(DataMigration... migrations);
public void registerReloadHook(ReloadHook hook);
public void runReloadHooks();
public CommandManager getCommandManager();
public static VortexPlugin getInstance();
```

`@Root(packageName, createInstance = false, templateDependencies = {@TemplateDependency(...)})`
on the plugin class anchors the VInject classpath scan.

## Annotations that matter

| Annotation | Package | Notes |
|---|---|---|
| `@Component(name, priority)`, `@Service` | `net.vortexdevelopment.vinject.annotation.component` | managed singleton; lower priority loads earlier. `registerSubclasses` is NOT an attribute in this build (only `name`, `priority`). How an implementation is exposed under its interface is unverified: try injecting the interface first (the container may register supertypes), otherwise use a `@Bean(name)` factory method. |
| `@Inject`, `@Bean`, `@Value`, `@Qualifier`, `@Conditional`, `@DependsOn`, `@OptionalDependency`, `@Order` | `net.vortexdevelopment.vinject.annotation` | field/constructor injection |
| `@PostConstruct`, `@OnLoad`, `@OnDestroy`, `@OnEvent` | `...vinject.annotation.lifecycle` | |
| `@Repository` | `...vinject.annotation.component` | on interfaces extending `CrudRepository<T, ID>` |
| `@Entity(table)`, `@Id`, `@Column(name, nullable, unique, primaryKey, autoIncrement, length, precision, scale)`, `@Index`, `@Indexes`, `@ForeignKey`, `@Temporal`, `@Migration(version)` | `...vinject.annotation.database` | |
| `@YamlConfiguration(file, path, autoSave, asyncSave, encoding)`, `@YamlDirectory(dir, target, rootKey, recursive, copyDefaults, alwaysCopy)`, `@YamlItem`, `@YamlId`, `@YamlCollection`, `@YamlSerializer`, `@Comment`, `@NewLineBefore`, `@NewLineAfter`, `@Key`, `@YamlConditional` | `...vinject.annotation.yaml` | |
| `@RegisterListener`, `@RegisterReloadHook`, `@RegisterCommand(commandName, permission)`, `@Api`, `@PlaceholderApiExpansion` | `com.songoda.core.vortexcore.vinject.annotation` | `@Api` = the container constructs the class and emits `vortexcore.api.load`; nothing more. Do not combine with `@Component`. |
| `@Command(value, aliases)`, `@SubCommand(value, aliases)`, `@BaseCommand`, `@Param(value)`, `@Sender`, `@Current`, `@Permission(value, message)`, `@TabComplete(command, param, argIndex)`, `@TabArgs`, `@TabIndex`, `@Resolver` | `com.songoda.core.vortexcore.command.annotation` | annotation-driven commands; `@Resolver` classes implement `ParameterResolver<T>` (`resolve(String)`, `supports(Class)`, `getSupportedTypes()`) |

Note on `@Component`: the javap output shows only `name()` and `priority()`. The docs in the
handover zip mention `registerSubclasses`; treat that as unverified. Verify with
`javap -p net.vortexdevelopment.vinject.annotation.component.Component` before use, and fall
back to injecting the concrete class or a `@Bean` factory method if it is missing.

## Class signatures (public members, shortened)

Prefix key: `V.` = `com.songoda.core.vortexcore.`, `I.` = `net.vortexdevelopment.vinject.`,
`adv.` = `net.kyori.adventure.text.`, `bk.` = `org.bukkit.`.

```

### V.VortexPlugin
public abstract class V.VortexPlugin extends bk.plugin.java.JavaPlugin {
  public static final V.compatibility.KnownServerVersions MINIMUM_SUPPORTED_SERVER_VERSION;
  public V.VortexPlugin();
  public static V.VortexPlugin getInstance();
  public static void ensureGlobalYaml(java.io.File) throws java.io.IOException;
  public static void ensureSkyYaml(java.io.File) throws java.io.IOException;
  public final void onLoad();
  public final void onEnable();
  public final void stopForVerificationFailure(String, Throwable);
  public final void onDisable();
  public String getPrimaryColor();
  public String getSecondaryColor();
  public adv.Component getPrefix();
  public String getPrefixString();
  public adv.Component getPrefixWithDash();
  public abstract void onPreComponentLoad();
  public abstract void onPluginLoad();
  public void registerPlaceholderExpansion(Object);
  public boolean sendAudienceMessage(bk.command.CommandSender, adv.Component);
  public void registerReloadHook(V.hooks.internal.ReloadHook);
  public void runReloadHooks();
  public V.command.CommandManager getCommandManager();
}

### V.gui.Gui
public class V.gui.Gui implements V.gui.GuiHolder {
  public static String BACK_BUTTON_NAME;
  public V.gui.Gui(String, int);
  public V.gui.Gui(adv.Component, int);
  public V.gui.Gui setPreviusGui(V.gui.Gui);
  public V.gui.Gui addItem(V.gui.GuiItem);
  public V.gui.Gui addItem(bk.inventory.ItemStack, V.gui.ClickConsumer<bk.event.inventory.InventoryClickEvent, V.gui.GuiHolder, V.gui.GuiItem>, int, int);
  public V.gui.Gui addItem(bk.inventory.ItemStack, int, int);
  public V.gui.Gui addItem(function.Consumer<V.gui.ItemStackBuilder>, V.gui.ClickConsumer<bk.event.inventory.InventoryClickEvent, V.gui.GuiHolder, V.gui.GuiItem>, int, int);
  public void removeItem(V.gui.GuiItem);
  public void refresh();
  public void refresh(boolean);
  public void reopen(bk.entity.Player);
  public void reopenAll();
  public V.gui.Gui show(bk.entity.Player);
  public void open(bk.entity.Player);
  public V.gui.Gui close(bk.entity.Player);
  public V.gui.Gui closeAll();
  public void autoUpdate();
  public List<bk.entity.Player> getOpeners();
  public V.gui.Gui setCancelClick(boolean);
  public boolean cancelClick();
  public V.gui.GuiItem getItem(int);
  public List<V.gui.GuiItem> getItems();
  public V.gui.Gui setOnGlobalClick(function.Consumer<bk.event.inventory.InventoryClickEvent>);
  public V.gui.Gui setOnTopClick(function.Consumer<bk.event.inventory.InventoryClickEvent>);
  public V.gui.Gui setOnBottomClick(function.Consumer<bk.event.inventory.InventoryClickEvent>);
  public V.gui.Gui setOnGlobalDrag(function.Consumer<bk.event.inventory.InventoryDragEvent>);
  public V.gui.Gui setOnTopDrag(function.Consumer<bk.event.inventory.InventoryDragEvent>);
  public V.gui.Gui setOnBottomDrag(function.Consumer<bk.event.inventory.InventoryDragEvent>);
  public V.gui.Gui setOnClose(function.Consumer<bk.event.inventory.InventoryCloseEvent>);
  public V.gui.Gui fetchFills(I.config.ConfigurationSection);
  public V.gui.Gui fillEmpty(bk.inventory.ItemStack);
  public V.gui.Gui fillEmpty(bk.Material);
  public V.gui.Gui fillBorder(bk.inventory.ItemStack);
  public V.gui.Gui fillBorder(bk.Material);
  public V.gui.Gui fillBottom(bk.inventory.ItemStack);
  public V.gui.Gui fillBottom(bk.Material);
  public void onClose(bk.entity.Player);
  public void updateItem(V.gui.GuiItem);
  public void updateItemAt(int);
  public bk.inventory.Inventory getInventory();
  public boolean equals(Object);
  public int hashCode();
  public UUID getUuid();
  public int getRows();
  public function.Consumer<bk.event.inventory.InventoryClickEvent> getOnGlobalClick();
  public function.Consumer<bk.event.inventory.InventoryClickEvent> getOnTopClick();
  public function.Consumer<bk.event.inventory.InventoryClickEvent> getOnBottomClick();
  public function.Consumer<bk.event.inventory.InventoryDragEvent> getOnGlobalDrag();
  public function.Consumer<bk.event.inventory.InventoryDragEvent> getOnTopDrag();
  public function.Consumer<bk.event.inventory.InventoryDragEvent> getOnBottomDrag();
  public function.Consumer<bk.event.inventory.InventoryCloseEvent> getOnClose();
  public V.gui.GuiHolder closeAll();
  public V.gui.GuiHolder setOnClose(function.Consumer);
  public V.gui.GuiHolder setOnBottomClick(function.Consumer);
  public V.gui.GuiHolder setOnTopClick(function.Consumer);
  public V.gui.GuiHolder setOnGlobalClick(function.Consumer);
  public V.gui.GuiHolder setOnBottomDrag(function.Consumer);
  public V.gui.GuiHolder setOnTopDrag(function.Consumer);
  public V.gui.GuiHolder setOnGlobalDrag(function.Consumer);
}

### V.gui.PaginatedGui
public class V.gui.PaginatedGui implements V.gui.GuiHolder {
  public V.gui.PaginatedGui(String, int);
  public V.gui.PaginatedGui(adv.Component, int);
  public V.gui.PaginatedGui setPageIndicatorSlot(int);
  public V.gui.PaginatedGui setPageIndicatorSupplier(function.Supplier<bk.inventory.ItemStack>);
  public V.gui.PaginatedGui addStaticItem(V.gui.GuiItem);
  public V.gui.PaginatedGui addStaticItem(bk.inventory.ItemStack, V.gui.ClickConsumer<bk.event.inventory.InventoryClickEvent, V.gui.GuiHolder, V.gui.GuiItem>, int, int);
  public V.gui.PaginatedGui addStaticItem(bk.inventory.ItemStack, int, int);
  public V.gui.PaginatedGui addStaticItem(function.Consumer<V.gui.ItemStackBuilder>, V.gui.ClickConsumer<bk.event.inventory.InventoryClickEvent, V.gui.GuiHolder, V.gui.GuiItem>, int, int);
  public V.gui.PaginatedGui fetchFills(I.config.ConfigurationSection);
  public V.gui.PaginatedGui fillEmpty(bk.inventory.ItemStack);
  public V.gui.PaginatedGui fillEmpty(bk.Material);
  public V.gui.PaginatedGui fillBorder(bk.inventory.ItemStack);
  public V.gui.PaginatedGui fillBorder(bk.Material);
  public V.gui.PaginatedGui fillBottom(bk.inventory.ItemStack);
  public V.gui.PaginatedGui fillBottom(bk.Material);
  public void refresh();
  public void refresh(boolean);
  public void reDrawIfNeeded();
  public void reopen(bk.entity.Player);
  public void reopenAll();
  public V.gui.PaginatedGui setSlotPattern(int...);
  public V.gui.PaginatedGui setPreviousButtonSupplier(function.Supplier<bk.inventory.ItemStack>);
  public V.gui.PaginatedGui setNextButtonSupplier(function.Supplier<bk.inventory.ItemStack>);
  public void addItem(V.gui.GuiItem);
  public void addItem(bk.inventory.ItemStack, V.gui.ClickConsumer<bk.event.inventory.InventoryClickEvent, V.gui.GuiHolder, V.gui.GuiItem>);
  public void addItem(bk.inventory.ItemStack);
  public void addItem(function.Consumer<V.gui.ItemStackBuilder>, V.gui.ClickConsumer<bk.event.inventory.InventoryClickEvent, V.gui.GuiHolder, V.gui.GuiItem>);
  public void setPage(int);
  public void nextPage();
  public void previousPage();
  public V.gui.PaginatedGui setPreviousGui(V.gui.Gui);
  public V.gui.PaginatedGui show(bk.entity.Player);
  public void handleClick(bk.event.inventory.InventoryClickEvent);
  public V.gui.PaginatedGui close(bk.entity.Player);
  public V.gui.PaginatedGui setOnGlobalClick(function.Consumer<bk.event.inventory.InventoryClickEvent>);
  public V.gui.PaginatedGui setOnTopClick(function.Consumer<bk.event.inventory.InventoryClickEvent>);
  public V.gui.PaginatedGui setOnBottomClick(function.Consumer<bk.event.inventory.InventoryClickEvent>);
  public V.gui.PaginatedGui setOnGlobalDrag(function.Consumer<bk.event.inventory.InventoryDragEvent>);
  public V.gui.PaginatedGui setOnTopDrag(function.Consumer<bk.event.inventory.InventoryDragEvent>);
  public V.gui.PaginatedGui setOnBottomDrag(function.Consumer<bk.event.inventory.InventoryDragEvent>);
  public V.gui.PaginatedGui setOnClose(function.Consumer<bk.event.inventory.InventoryCloseEvent>);
  public boolean cancelClick();
  public V.gui.GuiItem getItem(int);
  public List<V.gui.GuiItem> getItems();
  public void onClose(bk.entity.Player);
  public void updateItem(V.gui.GuiItem);
  public void updateItemAt(int);
  public V.gui.GuiHolder closeAll();
  public void autoUpdate();
  public bk.inventory.Inventory getInventory();
  public UUID getUID();
  public function.Consumer<bk.event.inventory.InventoryClickEvent> getOnGlobalClick();
  public function.Consumer<bk.event.inventory.InventoryClickEvent> getOnTopClick();
  public function.Consumer<bk.event.inventory.InventoryClickEvent> getOnBottomClick();
  public function.Consumer<bk.event.inventory.InventoryDragEvent> getOnGlobalDrag();
  public function.Consumer<bk.event.inventory.InventoryDragEvent> getOnTopDrag();
  public function.Consumer<bk.event.inventory.InventoryDragEvent> getOnBottomDrag();
  public function.Consumer<bk.event.inventory.InventoryCloseEvent> getOnClose();
  public V.gui.GuiHolder setOnClose(function.Consumer);
  public V.gui.GuiHolder setOnBottomClick(function.Consumer);
  public V.gui.GuiHolder setOnTopClick(function.Consumer);
  public V.gui.GuiHolder setOnGlobalClick(function.Consumer);
  public V.gui.GuiHolder setOnBottomDrag(function.Consumer);
  public V.gui.GuiHolder setOnTopDrag(function.Consumer);
  public V.gui.GuiHolder setOnGlobalDrag(function.Consumer);
}

### V.gui.GuiItem
public class V.gui.GuiItem {
  public V.gui.GuiItem(bk.inventory.ItemStack, int, int);
  public V.gui.GuiItem(bk.inventory.ItemStack, V.gui.ClickConsumer<bk.event.inventory.InventoryClickEvent, V.gui.GuiHolder, V.gui.GuiItem>, int, int);
  public V.gui.GuiItem(function.Consumer<V.gui.ItemStackBuilder>, V.gui.ClickConsumer<bk.event.inventory.InventoryClickEvent, V.gui.GuiHolder, V.gui.GuiItem>, int, int);
  public void remove();
  public void update();
  public void setX(int);
  public void setY(int);
  public void setAutoUpdate(boolean);
  public V.gui.State getState();
  public bk.inventory.ItemStack getItem();
  public int getX();
  public int getY();
}

### V.gui.GuiClick
public class V.gui.GuiClick {
  public V.gui.GuiClick(bk.event.inventory.InventoryClickEvent, V.gui.Gui, V.gui.GuiItem);
  public bk.event.inventory.InventoryClickEvent getEvent();
  public V.gui.Gui getGui();
  public V.gui.GuiItem getGuiItem();
}

### V.gui.ClickConsumer
public interface V.gui.ClickConsumer<E extends bk.event.inventory.InventoryEvent, G extends V.gui.GuiHolder, I extends V.gui.GuiItem> {
  public abstract void accept(E, G, I);
}

### V.gui.GuiManager
public class V.gui.GuiManager {
  public V.gui.GuiManager();
  public static void markAsOpen(V.gui.GuiHolder);
  public static void markAsClosed(V.gui.GuiHolder);
  public static void disable();
  public static void register(bk.plugin.Plugin);
  public static void unregister(bk.plugin.Plugin);
}

### V.gui.ItemStackBuilder
public class V.gui.ItemStackBuilder {
  public V.gui.ItemStackBuilder();
  public V.gui.ItemStackBuilder setItemStack(bk.inventory.ItemStack);
  public V.gui.ItemStackBuilder setType(bk.Material);
  public V.gui.ItemStackBuilder setAmount(int);
  public V.gui.ItemStackBuilder setDisplayName(String);
  public V.gui.ItemStackBuilder setDisplayName(String, V.text.MiniMessagePlaceholder...);
  public V.gui.ItemStackBuilder setLore(V.gui.ItemStackBuilder$LoreBuilder);
  public V.gui.ItemStackBuilder setLore(String...);
  public V.gui.ItemStackBuilder setLore(List<String>, V.text.MiniMessagePlaceholder...);
  public V.gui.ItemStackBuilder setModelData(int);
  public V.gui.ItemStackBuilder addGlow();
  public V.gui.ItemStackBuilder modify(function.Consumer<bk.inventory.ItemStack>);
  public bk.inventory.ItemStack build();
}

### V.text.lang.Lang
public class V.text.lang.Lang implements V.hooks.internal.ReloadHook {
  public static List<V.text.MiniMessagePlaceholder> staticPlaceholders;
  public static long getStaticPlaceholdersRevision();
  public static boolean isInitialized();
  public static void initializeEarly();
  public static List<V.text.MiniMessagePlaceholder> createPlaceholders(V.text.MiniMessagePlaceholder...);
  public static String replaceStaticPlaceholders(String);
  public static List<String> replaceStaticPlaceholders(List<String>);
  public static String getString(String);
  public static String getString(String, String);
  public static adv.Component getComponent(String);
  public static adv.Component getComponent(String, V.text.MiniMessagePlaceholder...);
  public static List<String> getList(String);
  public static void send(bk.command.CommandSender, String);
  public static void sendPrefixed(bk.command.CommandSender, String);
  public static void send(bk.command.CommandSender, String, V.text.MiniMessagePlaceholder...);
  public static adv.Component getPrefix();
  public static void runConsoleCommands(bk.entity.Player, List<String>);
  public static V.text.MiniMessagePlaceholder[] createOptionalPlaceholder(boolean, String, String);
  public static Locale getPlayerLocale(bk.entity.Player);
  public static adv.Component translateForPlayer(adv.Component, bk.entity.Player);
  public static String toPlainText(String, bk.entity.Player);
  public static adv.Component translateClientKey(String);
  public static String translateClientKeyTo(String);
  public static String translateItemName(bk.Material);
  public static adv.Component translateItemNameComponent(bk.Material);
  public static String translateMobName(bk.entity.EntityType);
  public static adv.Component translateMobNameComponent(bk.entity.EntityType);
  public static String translateBlockName(bk.Material);
  public static adv.Component translateBlockNameComponent(bk.Material);
  public static net.md_5.bungee.api.chat.TextComponent translateBlockNameTextComponent(bk.Material);
  public void onReload();
}

### V.text.AdventureUtils
public class V.text.AdventureUtils {
  public V.text.AdventureUtils();
  public static Class<?> getComponentClass();
  public static void reloadMiniMessage();
  public static adv.minimessage.MiniMessage getMiniMessage();
  public static adv.Component convertToShadedComponent(Object);
  public static String convertToJson(adv.Component);
  public static Object convertToOriginalComponent(String);
  public static Object convertToOriginalComponent(adv.Component);
  public static Object convertToOriginalComponent(List<adv.Component>);
  public static Object convertToOriginalComponent(adv.Component...);
  public static void sendMessage(adv.Component, bk.command.CommandSender...);
  public static void sendMessage(String, bk.command.CommandSender...);
  public static void formatPlaceholders(bk.inventory.ItemStack, List<V.text.MiniMessagePlaceholder>);
  public static void formatPlaceholders(bk.inventory.ItemStack, V.text.MiniMessagePlaceholder...);
  public static void formatPlaceholders(bk.inventory.meta.ItemMeta, List<V.text.MiniMessagePlaceholder>);
  public static void formatPlaceholders(bk.inventory.meta.ItemMeta, V.text.MiniMessagePlaceholder...);
  public static List<adv.Component> formatPlaceholders(List<adv.Component>, V.text.MiniMessagePlaceholder...);
  public static adv.Component formatPlaceholders(adv.Component, V.text.MiniMessagePlaceholder...);
  public static void formatItemName(bk.inventory.meta.ItemMeta, String);
  public static void formatItemName(bk.inventory.meta.ItemMeta, String, V.text.MiniMessagePlaceholder...);
  public static void formatItemName(bk.inventory.meta.ItemMeta, String, List<V.text.MiniMessagePlaceholder>);
  public static void formatItemName(bk.inventory.ItemStack, String);
  public static void formatItemName(bk.inventory.ItemStack, String, V.text.MiniMessagePlaceholder...);
  public static void formatItemName(bk.inventory.ItemStack, String, List<V.text.MiniMessagePlaceholder>);
  public static void formatItemLore(bk.inventory.meta.ItemMeta, List<String>);
  public static void formatItemLore(bk.inventory.meta.ItemMeta, List<String>, V.text.MiniMessagePlaceholder...);
  public static void formatItemLore(bk.inventory.meta.ItemMeta, List<String>, List<V.text.MiniMessagePlaceholder>);
  public static void formatItemLore(bk.inventory.meta.ItemMeta, List<adv.Component>, String...);
  public static void formatItemLore(bk.inventory.ItemStack, List<String>);
  public static void formatItemLore(bk.inventory.ItemStack, List<String>, V.text.MiniMessagePlaceholder...);
  public static void formatItemLore(bk.inventory.ItemStack, List<String>, List<V.text.MiniMessagePlaceholder>);
  public static void formatItemLore(bk.inventory.ItemStack, String...);
  public static void formatItemLore(bk.inventory.ItemStack, List<adv.Component>, String...);
  public static void formatItemLore(bk.inventory.ItemStack, String[], V.text.MiniMessagePlaceholder...);
  public static void formatItemName(bk.inventory.ItemStack, adv.Component);
  public static void formatItemLore(bk.inventory.ItemStack, adv.Component...);
  public static void appendItemLore(bk.inventory.ItemStack, String...);
  public static void appendItemLore(bk.inventory.meta.ItemMeta, String...);
  public static void appendItemLore(bk.inventory.ItemStack, adv.Component...);
  public static void appendItemLore(bk.inventory.meta.ItemMeta, adv.Component...);
  public static void appendItemLore(bk.inventory.ItemStack, List<adv.Component>);
  public static void appendItemLore(bk.inventory.meta.ItemMeta, List<adv.Component>);
  public static adv.Component formatComponentWithPrefix(String);
  public static adv.Component formatComponentWithPrefixWithDash(String);
  public static adv.Component formatComponent(String);
  public static adv.Component formatComponent(String, V.text.MiniMessagePlaceholder...);
  public static adv.Component formatComponent(String, List<V.text.MiniMessagePlaceholder>);
  public static List<adv.Component> formatComponent(List<String>);
  public static List<adv.Component> formatComponent(String...);
  public static List<adv.Component> formatComponent(List<String>, V.text.MiniMessagePlaceholder...);
  public static List<adv.Component> formatComponent(List<String>, List<V.text.MiniMessagePlaceholder>);
  public static String formatLegacy(String);
  public static List<String> formatLegacy(List<String>);
  public static List<String> formatLegacy(String...);
  public static String toMiniMessage(adv.Component);
  public static List<String> toMiniMessage(List<adv.Component>);
  public static String toLegacy(adv.Component);
  public static List<String> toLegacy(List<adv.Component>);
  public static List<String> toLegacy(adv.Component...);
  public static String replaceLegacy(String);
  public static String getColor(char);
  public static String clear(String);
  public static String clear(adv.Component);
  public static List<adv.Component> splitComponent(adv.Component, char);
  public static net.kyori.adventure.title.Title createTitle(adv.Component, adv.Component);
  public static net.kyori.adventure.title.Title createTitle(adv.Component, adv.Component, int, int, int);
  public static net.kyori.adventure.title.Title createTitle(adv.Component, adv.Component, net.kyori.adventure.title.Title$Times);
  public static net.kyori.adventure.bossbar.BossBar createBossBar(String, bk.boss.BarColor, bk.boss.BarStyle, float, V.text.MiniMessagePlaceholder...);
  public static bk.inventory.Inventory createInventory(bk.inventory.InventoryHolder, int, String);
  public static bk.inventory.Inventory createInventory(bk.inventory.InventoryHolder, int, adv.Component);
}

### V.text.MiniMessagePlaceholder
public class V.text.MiniMessagePlaceholder {
  public V.text.MiniMessagePlaceholder(String, String);
  public V.text.MiniMessagePlaceholder(String, Number);
  public V.text.MiniMessagePlaceholder(String, adv.Component);
  public String replace(String);
  public List<String> replace(List<String>);
  public boolean isComponent();
  public String toString();
  public String getPlaceholder();
  public Object getValue();
}

### V.text.hologram.HologramManager
public class V.text.hologram.HologramManager {
  public static final boolean USE_FAKE_ARMOR_STANDS;
  public V.text.hologram.HologramManager();
  public static void onPlayerJoin(bk.entity.Player);
  public static void onPlayerQuit(UUID);
  public static void onPlayerChangedWorld(bk.entity.Player);
  public static void registerArmorStandInWorldIfNeeded(bk.entity.ArmorStand);
  public static void init();
  public static V.text.hologram.Hologram getHologram(String);
  public static void createHologram(V.text.hologram.Hologram);
  public static bk.entity.ArmorStand createArmorStand(V.text.hologram.Hologram);
  public static bk.entity.ArmorStand createArmorStand(V.text.hologram.Hologram, bk.Location);
  public static void removeHologram(V.text.hologram.Hologram);
  public static void clear();
  public static void loadHologramsInChunk(bk.Chunk);
  public static void unloadHologramsInChunk(bk.Chunk);
  public static bk.NamespacedKey getHologramKey();
  public static bk.NamespacedKey getSessionIdKey();
  public static String getSessionId();
  public void updateViewers(V.text.hologram.Hologram);
}

### V.text.hologram.Hologram
public class V.text.hologram.Hologram {
  public V.text.hologram.Hologram(String, bk.Location);
  public V.text.hologram.Hologram(String, bk.Location, String...);
  public V.text.hologram.Hologram(String, bk.Location, List<String>);
  public bk.Location getLocation();
  public List<UUID> getViewers();
  public void setUseViewers(boolean);
  public boolean useViewers();
  public void setVisible(boolean);
  public void registerPlaceholder(V.text.hologram.HologramPlaceholderProvider, long);
  public void registerAsyncPlaceholder(V.text.hologram.HologramPlaceholderProvider, long);
  public List<V.text.MiniMessagePlaceholder> getPlaceholders();
  public synchronized void update();
  public synchronized void update(boolean);
  public synchronized void updatePlaceholders();
  public synchronized void updatePlaceholders(boolean);
  public void updatePlaceholdersAsync(boolean);
  public void updateAsync(function.Supplier<List<String>>);
  public List<String> getLines();
  public void setLines(List<String>);
  public void addLine(String);
  public void removeLine(int);
  public void setLine(int, String);
  public boolean setLinesIfChanged(List<String>);
  public boolean canSee(UUID);
  public synchronized void remove();
  public String getId();
  public boolean isVisible();
  public List<bk.entity.ArmorStand> getArmorStands();
  public void setArmorStands(List<bk.entity.ArmorStand>);
}

### V.text.hologram.HologramBackend
abstract class V.text.hologram.HologramBackend {
}

### V.text.hologram.HologramDisplay
public interface V.text.hologram.HologramDisplay {
  public abstract V.text.hologram.Hologram getHologram();
}

### V.text.hologram.HologramPlaceholderProvider
public interface V.text.hologram.HologramPlaceholderProvider {
  public abstract V.text.MiniMessagePlaceholder getPlaceholder();
}

### V.hooks.plugin.HookManager
public class V.hooks.plugin.HookManager implements bk.event.Listener {
  public V.hooks.plugin.HookManager();
  public static int getHookPriority(Class<? extends V.hooks.plugin.PluginHook>);
  public static V.hooks.types.ShopHook getEnabledShopHook();
  public static void setEnabledShopHook(String);
  public static V.hooks.types.StackerHook getEnabledStackerHook();
  public static bk.inventory.ItemStack resolveItem(String);
  public static boolean hasShopHook(String);
  public static V.hooks.types.ShopHook getShopHook(String);
  public void onPluginEnable(bk.event.server.PluginEnableEvent);
  public void onPluginDisable(bk.event.server.PluginDisableEvent);
}

### V.hooks.plugin.PluginHook
public abstract class V.hooks.plugin.PluginHook {
  public V.hooks.plugin.PluginHook();
  public abstract String getRequiredPlugin();
  public boolean canEnable();
  public abstract void onEnable();
  public abstract void onDisable();
  public void setEnabled(boolean);
  public boolean isEnabled();
}

### V.hooks.plugin.vault.EconomyHook
public class V.hooks.plugin.vault.EconomyHook {
  public V.hooks.plugin.vault.EconomyHook();
  public static void init();
  public static Optional<V.hooks.plugin.vault.EconomyWrapper> getEconomy();
  public static void access(function.Consumer<V.hooks.plugin.vault.EconomyWrapper>);
}
public class V.hooks.plugin.vault.EconomyWrapper {
  public V.hooks.plugin.vault.EconomyWrapper(net.milkbowl.vault.economy.Economy);
  public boolean isEnabled();
  public String currencyNameSingular();
  public net.milkbowl.vault.economy.EconomyResponse isBankOwner(String, String);
  public double getBalance(bk.OfflinePlayer, String);
  public net.milkbowl.vault.economy.EconomyResponse createBank(String, String);
  public String currencyNamePlural();
  public net.milkbowl.vault.economy.EconomyResponse withdrawPlayer(bk.OfflinePlayer, double);
  public boolean createPlayerAccount(bk.OfflinePlayer, String);
  public net.milkbowl.vault.economy.EconomyResponse isBankOwner(String, bk.OfflinePlayer);
  public String format(double);
  public double getBalance(String, String);
  public net.milkbowl.vault.economy.EconomyResponse createBank(String, bk.OfflinePlayer);
  public net.milkbowl.vault.economy.EconomyResponse withdrawPlayer(String, double);
  public net.milkbowl.vault.economy.EconomyResponse withdrawPlayer(bk.OfflinePlayer, String, double);
  public boolean createPlayerAccount(bk.OfflinePlayer);
  public net.milkbowl.vault.economy.EconomyResponse bankDeposit(String, double);
  public boolean hasAccount(bk.OfflinePlayer);
  public boolean has(String, double);
  public boolean createPlayerAccount(String, String);
  public net.milkbowl.vault.economy.EconomyResponse depositPlayer(bk.OfflinePlayer, String, double);
  public net.milkbowl.vault.economy.EconomyResponse withdrawPlayer(String, String, double);
  public boolean hasAccount(String);
  public net.milkbowl.vault.economy.EconomyResponse depositPlayer(String, double);
  public net.milkbowl.vault.economy.EconomyResponse bankHas(String, double);
  public boolean hasAccount(bk.OfflinePlayer, String);
  public boolean has(String, String, double);
  public List<String> getBanks();
  public boolean createPlayerAccount(String);
  public boolean hasAccount(String, String);
  public net.milkbowl.vault.economy.EconomyResponse depositPlayer(String, String, double);
  public boolean has(bk.OfflinePlayer, double);
  public net.milkbowl.vault.economy.EconomyResponse bankWithdraw(String, double);
  public int fractionalDigits();
  public double getBalance(bk.OfflinePlayer);
  public net.milkbowl.vault.economy.EconomyResponse isBankMember(String, String);
  public net.milkbowl.vault.economy.EconomyResponse deleteBank(String);
  public boolean hasBankSupport();
  public double getBalance(String);
  public boolean has(bk.OfflinePlayer, String, double);
  public net.milkbowl.vault.economy.EconomyResponse depositPlayer(bk.OfflinePlayer, double);
  public net.milkbowl.vault.economy.EconomyResponse isBankMember(String, bk.OfflinePlayer);
  public net.milkbowl.vault.economy.EconomyResponse bankBalance(String);
  public String getName();
}

### V.spi.ChatPromptService
public interface V.spi.ChatPromptService {
  public abstract void promptPlayer(bk.entity.Player, function.Consumer<String>);
}

### V.spi.ChatPrompts
public final class V.spi.ChatPrompts {
  public static void setService(V.spi.ChatPromptService);
  public static void promptPlayer(bk.entity.Player, function.Consumer<String>);
}

### V.spi.SkullProfileService
public interface V.spi.SkullProfileService {
  public abstract void applyTexture(bk.inventory.ItemStack, String);
  public abstract void applyTexture(bk.inventory.ItemStack, String, UUID);
  public abstract void applyTexture(bk.inventory.meta.ItemMeta, String);
  public abstract void applyTexture(bk.inventory.meta.ItemMeta, String, UUID);
  public abstract void serializeSkull(bk.inventory.meta.SkullMeta, Map<String, Object>);
  public abstract void deserializeSkull(bk.inventory.meta.SkullMeta, Map<String, Object>);
}

### V.command.annotation.Command
public interface V.command.annotation.Command extends annotation.Annotation {
  public abstract String value();
  public abstract String[] aliases();
}

### V.command.annotation.SubCommand
public interface V.command.annotation.SubCommand extends annotation.Annotation {
  public abstract String value();
  public abstract String[] aliases();
}

### V.command.annotation.Param
public interface V.command.annotation.Param extends annotation.Annotation {
  public abstract String value();
}

### V.command.annotation.TabComplete
public interface V.command.annotation.TabComplete extends annotation.Annotation {
  public abstract String command();
  public abstract String param();
  public abstract int argIndex();
}

### V.command.annotation.TabArgs
public interface V.command.annotation.TabArgs extends annotation.Annotation {
}

### V.command.annotation.Permission
public interface V.command.annotation.Permission extends annotation.Annotation {
  public abstract String value();
  public abstract String message();
}

### V.command.annotation.Resolver
public interface V.command.annotation.Resolver extends annotation.Annotation {
}

### V.command.ParameterResolver
public interface V.command.ParameterResolver<T> {
  public abstract T resolve(String);
  public abstract boolean supports(Class<?>);
  public abstract Set<Class<?>> getSupportedTypes();
}

### V.command.CommandSuggester
public interface V.command.CommandSuggester {
  public default List<String> filterCompletions(String, String...);
  public default List<String> filterOnlinePlayers(String);
}

### V.database.DataMigration
public abstract class V.database.DataMigration {
  public V.database.DataMigration(int);
  public abstract void migrate(java.sql.Connection, String) throws java.sql.SQLException;
  public int getRevision();
}

### V.vinject.database.PreloadedCrudRepository
public interface V.vinject.database.PreloadedCrudRepository<T, ID> extends I.database.repository.CachedCrudRepository<T, ID> {
}

### V.vinject.database.CachedRepository
public interface V.vinject.database.CachedRepository<T, ID> extends I.database.repository.CachedCrudRepository<T, ID> {
}

### V.config.Global
public class V.config.Global implements V.hooks.internal.ReloadHook {
  public V.config.Global();
  public static <T> T isFeatureEnabled(String, boolean, Class<T>);
  public static int getMaxBlocksPerTick();
  public void onReload();
}

### V.utils.TimeUtils
public class V.utils.TimeUtils {
  public V.utils.TimeUtils();
  public static long convertToSeconds(String);
  public static String secondsToTime(long);
}

### V.utils.HeadUtils
public class V.utils.HeadUtils {
  public V.utils.HeadUtils();
  public static void applyTexture(bk.inventory.ItemStack, String);
  public static void applyTexture(bk.inventory.ItemStack, String, UUID);
  public static void applyTexture(bk.inventory.meta.ItemMeta, String);
  public static void applyTexture(bk.inventory.meta.ItemMeta, String, UUID);
}

### V.utils.VortexCommandExecutor
public interface V.utils.VortexCommandExecutor extends bk.command.TabExecutor {
  public default List<String> filterCompletions(String, String...);
  public default List<String> filterOnlinePlayers(String);
}

### V.compatibility.KnownServerVersions
public final class V.compatibility.KnownServerVersions extends Enum<V.compatibility.KnownServerVersions> {
  public static final V.compatibility.KnownServerVersions V1_18;
  public static final V.compatibility.KnownServerVersions V1_18_1;
  public static final V.compatibility.KnownServerVersions V1_18_2;
  public static final V.compatibility.KnownServerVersions V1_19;
  public static final V.compatibility.KnownServerVersions V1_19_1;
  public static final V.compatibility.KnownServerVersions V1_19_2;
  public static final V.compatibility.KnownServerVersions V1_19_3;
  public static final V.compatibility.KnownServerVersions V1_19_4;
  public static final V.compatibility.KnownServerVersions V1_20;
  public static final V.compatibility.KnownServerVersions V1_20_1;
  public static final V.compatibility.KnownServerVersions V1_20_2;
  public static final V.compatibility.KnownServerVersions V1_20_3;
  public static final V.compatibility.KnownServerVersions V1_20_4;
  public static final V.compatibility.KnownServerVersions V1_20_5;
  public static final V.compatibility.KnownServerVersions V1_20_6;
  public static final V.compatibility.KnownServerVersions V1_21;
  public static final V.compatibility.KnownServerVersions V1_21_1;
  public static final V.compatibility.KnownServerVersions V1_21_2;
  public static final V.compatibility.KnownServerVersions V1_21_3;
  public static final V.compatibility.KnownServerVersions V1_21_4;
  public static final V.compatibility.KnownServerVersions V1_21_5;
  public static final V.compatibility.KnownServerVersions V1_21_6;
  public static final V.compatibility.KnownServerVersions V1_21_7;
  public static final V.compatibility.KnownServerVersions V1_21_8;
  public static final V.compatibility.KnownServerVersions V1_21_9;
  public static final V.compatibility.KnownServerVersions V1_21_10;
  public static final V.compatibility.KnownServerVersions V1_21_11;
  public static final V.compatibility.KnownServerVersions V26_1;
  public static final V.compatibility.KnownServerVersions V26_1_2;
  public static final V.compatibility.KnownServerVersions V26_2;
  public static final V.compatibility.KnownServerVersions V26_3;
  public static V.compatibility.KnownServerVersions[] values();
  public static V.compatibility.KnownServerVersions valueOf(String);
  public String getVersionString();
}

### V.compatibility.folia.SchedulerUtils
public class V.compatibility.folia.SchedulerUtils {
  public V.compatibility.folia.SchedulerUtils();
  public static boolean isFolia();
  public static boolean isOwnedByCurrentRegion(bk.Location);
  public static boolean isOwnedByCurrentRegion(bk.block.Block);
  public static boolean isOwnedByCurrentRegion(bk.entity.Entity);
  public static V.compatibility.folia.SchedulerTask runEntityTask(bk.plugin.Plugin, bk.entity.Entity, V.compatibility.folia.SchedulerRunnable);
  public static V.compatibility.folia.SchedulerTask runEntityTask(bk.plugin.Plugin, bk.entity.Entity, Runnable);
  public static V.compatibility.folia.SchedulerTask runEntityTaskLater(bk.plugin.Plugin, bk.entity.Entity, V.compatibility.folia.SchedulerRunnable, long);
  public static V.compatibility.folia.SchedulerTask runEntityTaskLater(bk.plugin.Plugin, bk.entity.Entity, Runnable, long);
  public static V.compatibility.folia.SchedulerTask runEntityTaskTimer(bk.plugin.Plugin, bk.entity.Entity, V.compatibility.folia.SchedulerRunnable, long, long);
  public static V.compatibility.folia.SchedulerTask runEntityTaskTimer(bk.plugin.Plugin, bk.entity.Entity, Runnable, long, long);
  public static V.compatibility.folia.SchedulerTask runLocationTask(bk.plugin.Plugin, bk.Location, V.compatibility.folia.SchedulerRunnable);
  public static V.compatibility.folia.SchedulerTask runLocationTask(bk.plugin.Plugin, bk.Location, Runnable);
  public static V.compatibility.folia.SchedulerTask runLocationTaskLater(bk.plugin.Plugin, bk.Location, V.compatibility.folia.SchedulerRunnable, long);
  public static V.compatibility.folia.SchedulerTask runLocationTaskLater(bk.plugin.Plugin, bk.Location, Runnable, long);
  public static V.compatibility.folia.SchedulerTask runLocationTaskTimer(bk.plugin.Plugin, bk.Location, V.compatibility.folia.SchedulerRunnable, long, long);
  public static V.compatibility.folia.SchedulerTask runLocationTaskTimer(bk.plugin.Plugin, bk.Location, Runnable, long, long);
  public static V.compatibility.folia.SchedulerTask runTask(bk.plugin.Plugin, V.compatibility.folia.SchedulerRunnable);
  public static V.compatibility.folia.SchedulerTask runTask(bk.plugin.Plugin, Runnable);
  public static V.compatibility.folia.SchedulerTask runTaskAsynchronously(bk.plugin.Plugin, V.compatibility.folia.SchedulerRunnable);
  public static V.compatibility.folia.SchedulerTask runTaskAsynchronously(bk.plugin.Plugin, Runnable);
  public static V.compatibility.folia.SchedulerTask runTaskLater(bk.plugin.Plugin, V.compatibility.folia.SchedulerRunnable, long);
  public static V.compatibility.folia.SchedulerTask runTaskLater(bk.plugin.Plugin, Runnable, long);
  public static V.compatibility.folia.SchedulerTask runTaskLaterAsynchronously(bk.plugin.Plugin, V.compatibility.folia.SchedulerRunnable, long);
  public static V.compatibility.folia.SchedulerTask runTaskLaterAsynchronously(bk.plugin.Plugin, Runnable, long);
  public static V.compatibility.folia.SchedulerTask scheduleSyncDelayedTask(bk.plugin.Plugin, V.compatibility.folia.SchedulerRunnable, long);
  public static V.compatibility.folia.SchedulerTask scheduleSyncDelayedTask(bk.plugin.Plugin, Runnable, long);
  public static V.compatibility.folia.SchedulerTask scheduleSyncRepeatingTask(bk.plugin.Plugin, V.compatibility.folia.SchedulerRunnable, long, long);
  public static V.compatibility.folia.SchedulerTask scheduleSyncRepeatingTask(bk.plugin.Plugin, Runnable, long, long);
  public static V.compatibility.folia.SchedulerTask runTaskTimer(bk.plugin.Plugin, V.compatibility.folia.SchedulerRunnable, long, long);
  public static V.compatibility.folia.SchedulerTask runTaskTimer(bk.plugin.Plugin, Runnable, long, long);
  public static V.compatibility.folia.SchedulerTask runTaskTimerAsynchronously(bk.plugin.Plugin, V.compatibility.folia.SchedulerRunnable, long, long);
  public static V.compatibility.folia.SchedulerTask runTaskTimerAsynchronously(bk.plugin.Plugin, Runnable, long, long);
  public static void cancelTask(V.compatibility.folia.SchedulerTask);
  public static void cancelAllTasks(bk.plugin.Plugin);
  public static boolean isCurrentlyRunning(V.compatibility.folia.SchedulerTask);
  public static boolean isQueued(V.compatibility.folia.SchedulerTask);
}

### V.vinject.annotation.Api
public interface V.vinject.annotation.Api extends annotation.Annotation {
}

### V.vinject.annotation.RegisterListener
public interface V.vinject.annotation.RegisterListener extends annotation.Annotation {
}

### V.vinject.annotation.RegisterCommand
public interface V.vinject.annotation.RegisterCommand extends annotation.Annotation {
  public abstract String commandName();
  public abstract String permission();
}

### V.vinject.annotation.PlaceholderApiExpansion
public interface V.vinject.annotation.PlaceholderApiExpansion extends annotation.Annotation {
}

### V.hooks.internal.ReloadHook
public interface V.hooks.internal.ReloadHook {
  public abstract void onReload();
}

### V.vinject.serializer.LocationSerializer
public class V.vinject.serializer.LocationSerializer extends I.database.serializer.DatabaseSerializer<bk.Location> {
  public V.vinject.serializer.LocationSerializer();
  public bk.Location deserialize(Map<String, Object>);
  public Object deserialize(Map);
}

### I.database.repository.CrudRepository
public interface I.database.repository.CrudRepository<T, ID> {
  public abstract <R> R query(String, Class<R>, Object...);
  public abstract <S extends T> S save(S);
  public abstract <S extends T> Iterable<S> saveAll(Iterable<S>);
  public abstract T findById(ID);
  public abstract boolean existsById(ID);
  public abstract Iterable<T> findAll();
  public abstract Iterable<T> findAllById(Iterable<ID>);
  public abstract long count();
  public abstract int deleteById(ID);
  public abstract int delete(T);
  public abstract int deleteAllById(Iterable<? extends ID>);
  public abstract int deleteAll(Iterable<? extends T>);
  public abstract int deleteAll();
  public default <S extends T> concurrent.CompletableFuture<S> saveAsync(S);
  public default int flushCache();
}

### I.database.repository.CachedCrudRepository
public interface I.database.repository.CachedCrudRepository<T, ID> extends I.database.repository.CrudRepository<T, ID> {
  public abstract I.database.repository.RepositoryCache<T, ID> cache();
  public default void pin(T, String);
  public default void pin(T);
  public default void unpin(T, String);
  public default void unpin(T);
}

### I.annotation.component.Component
public interface I.annotation.component.Component extends annotation.Annotation {
  public abstract String name();
  public abstract int priority();
}

### I.annotation.component.Repository
public interface I.annotation.component.Repository extends annotation.Annotation {
}

### I.annotation.component.Root
public interface I.annotation.component.Root extends annotation.Annotation {
  public abstract String packageName();
  public abstract boolean createInstance();
  public abstract boolean loadProperties();
  public abstract String[] ignoredPackages();
  public abstract String[] includedPackages();
  public abstract Class<? extends annotation.Annotation>[] componentAnnotations();
  public abstract I.annotation.template.TemplateDependency[] templateDependencies();
}

### I.annotation.database.Entity
public interface I.annotation.database.Entity extends annotation.Annotation {
  public abstract String table();
}

### I.annotation.database.Column
public interface I.annotation.database.Column extends annotation.Annotation {
  public abstract String name();
  public abstract boolean nullable();
  public abstract boolean unique();
  public abstract boolean primaryKey();
  public abstract boolean autoIncrement();
  public abstract int length();
  public abstract int precision();
  public abstract int scale();
}

### I.annotation.database.Migration
public interface I.annotation.database.Migration extends annotation.Annotation {
  public abstract int version();
}

### I.database.migration.DatabaseMigration
public interface I.database.migration.DatabaseMigration {
  public abstract void onMigration();
}

### I.annotation.yaml.YamlConfiguration
public interface I.annotation.yaml.YamlConfiguration extends annotation.Annotation {
  public abstract String file();
  public abstract String path();
  public abstract boolean autoSave();
  public abstract boolean asyncSave();
  public abstract String encoding();
}

### I.annotation.yaml.YamlDirectory
public interface I.annotation.yaml.YamlDirectory extends annotation.Annotation {
  public abstract String dir();
  public abstract Class<?> target();
  public abstract String rootKey();
  public abstract boolean recursive();
  public abstract boolean copyDefaults();
  public abstract boolean alwaysCopy();
}

### I.di.ConfigurationContainer
public class I.di.ConfigurationContainer {
  public I.di.ConfigurationContainer(I.di.DependencyContainer, I.di.scan.ClasspathScanner, org.reflections.Reflections, Set<Class<?>>);
  public static void setRootDirectory(java.nio.file.Path);
  public static void setRootDirectory(String);
  public static void setForceSyncSave(boolean);
  public static boolean isForceSyncSave();
  public static I.di.ConfigurationContainer getInstance();
  public void saveAllSync();
  public void registerSerializer(I.config.serializer.YamlSerializerBase<?>);
  public <T> T mapSection(Class<T>, I.config.ConfigurationSection);
  public Object getConfigValue(Class<?>, String);
  public void saveConfig(Object);
  public void saveConfig(Class<?>, boolean);
  public void saveConfig(Class<?>);
  public void markDirty(Class<?>);
  public void saveItemObject(Object);
  public void saveItemObject(Object, boolean);
  public void saveBatch(String);
  public void saveBatch(String, boolean);
  public void saveItem(String, String);
  public void saveItem(String, String, boolean);
  public void registerItemObject(Class<?>, String, Object);
  public void registerAndSaveItemObject(Class<?>, String, Object);
  public void loadBatches(org.reflections.Reflections, I.di.DependencyContainer);
  public String loadBatchDirectory(I.annotation.yaml.YamlDirectory, Class<?>);
  public Map<String, Object> getBatch(String);
  public I.config.ConfigurationSection getSectionForInstance(Object);
  public void reloadConfig(Class<?>);
}

### I.di.DependencyContainer
public class I.di.DependencyContainer implements I.di.DependencyRepository {
  public I.di.DependencyContainer(I.annotation.component.Root, Class<?>, Object, I.database.Database, I.database.repository.RepositoryContainer, function.Consumer<Void>);
  public Set<Class<?>> getAllEntities();
  public void release();
  public Object resolveArgument(I.di.resolver.ArgumentResolverContext);
  public <T> T newInstance(Class<T>);
  public <T> T newInstance(Class<T>, boolean);
  public <T> T newInstance(Class<T>, boolean, Object...);
  public <T> T constructInstance(Class<T>, Object...);
  public Object resolveLifecycleArgument(Object, reflect.Method, reflect.Parameter, int);
  public <T> T getDependency(Class<T>);
  public <T> T getDependencyOrNull(Class<T>);
  public <T> T getQualifiedDependencyOrNull(String, Class<T>);
  public boolean isSkippedDueToDependsOn(Class<?>);
  public List<String> getMissingDependencies(Class<?>);
  public void addBean(Class<?>, Object);
  public void registerComponent(Class<?>, boolean);
  public void registerComponent(Class<?>);
  public void registerBeans(Class<?>);
  public boolean canLoadClass(Class<?>);
  public Object[] resolveMethodArgumentValues(Class<?>, reflect.Method, Object);
  public <T> Collection<T> collectElements(Class<T>, Object...);
  public <T> Collection<T> collectElements(Class<T>, function.Consumer<T>, Object...);
  public Map<Class<?>, Object> getDependencies();
  public Class<?> getRootClass();
  public I.event.EventManager getEventManager();
  public I.di.lifecycle.LifecycleManager getLifecycleManager();
  public I.di.engine.InjectionEngine getInjectionEngine();
  public I.database.cache.CacheCoordinator getCacheCoordinator();
  public I.database.cache.CacheManager getCacheManager();
  public static I.di.DependencyContainer getInstance();
}

### I.database.Database
public class I.database.Database implements I.database.DatabaseConnector {
  public I.database.Database();
  public I.database.Database(String, String, String, String, String, String, int, java.io.File);
  public I.database.Database(String, String, String, String, String, String, int, java.io.File, boolean);
  public void init(String, String, String, String, String, String, int, java.io.File);
  public void init(String, String, String, String, String, String, int, java.io.File, boolean);
  public void connect();
  public static boolean isH2();
  public static I.database.SQLTypeMapper getSQLTypeMapper();
  public static String getTablePrefix();
  public static void setTablePrefix(String);
  public <T> void registerSerializer(Class<T>, I.database.serializer.DatabaseSerializer<T>);
  public void initializeEntityMetadata(I.di.DependencyContainer);
  public void verifyTables();
  public boolean isConnected();
  public java.sql.Connection getConnection() throws Exception;
  public void connect(I.database.DatabaseConnector$VoidConnection);
  public <T> T connect(I.database.DatabaseConnector$ConnectionResult<T>);
  public void transaction(I.database.DatabaseConnector$VoidConnection);
  public <T> T transaction(I.database.DatabaseConnector$ConnectionResult<T>);
  public void shutdown();
  public I.database.formatter.SchemaFormatter getSchemaFormatter();
  public I.database.serializer.SerializerRegistry getSerializerRegistry();
  public boolean isInitialized();
}

```

## Things the core does NOT have

- No anvil GUI. Text input: `ChatPrompts.promptPlayer(Player, Consumer<String>)`.
- No in-game config editor.
- No NBT API. Use `PersistentDataContainer` and `ItemStack.serializeAsBytes()` /
  `ItemStack.deserializeBytes(byte[])` (Paper).
- No economy providers besides Vault (`EconomyHook`).
- No bridges to third-party hologram plugins; `Hologram`/`HologramManager` is the core's own
  implementation (fake armour stands, chunk aware via `loadHologramsInChunk`/`unloadHologramsInChunk`).
- No settings GUI, no update checker API visible.

## Handover docs

The Vortex handover documents (`/tmp/VortexPlugins.zip` at planning time) describe the same
framework from the VortexCore side (un-relocated package names). They were mostly accurate;
package names must be translated to `com.songoda.core.vortexcore.*`, and the `registerSubclasses`
claim is unverified (see above).
