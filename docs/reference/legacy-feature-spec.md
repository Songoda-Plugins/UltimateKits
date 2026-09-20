# UltimateKits (Legacy) – Feature & Behaviour Specification for a Complete Recode

Source analysed: `git@github.com:Songoda-Plugins/UltimateKitsLegacy.git`, branch `development`,
HEAD `88f9087` (2026-08-19), plugin version 4.10.0, 63 Java files / ~6.5k lines, built on
SongodaCore 4.0.2-SNAPSHOT, Spigot API 1.20.1, Java 8 target.
Analysis date: 2026-09-20.

## 0. How to read this document

- **Purpose.** Input for an agent/team doing a from-scratch recode. It documents *what the plugin
  does* (features, player interactions, admin workflows, GUIs, commands, permissions, config,
  integrations), not *how the Java is written*. Class names are mentioned only where they help you
  find the original behaviour in the legacy repo.
- **Scope deliberately excluded – data layout and config layout.** The requester asked to
  mostly ignore data structure, file layouts, exact config keys and migration concerns.
  Section 7 lists *what* admins can configure without naming keys or defaults; section 9 lists
  *what* is stored and *where* (YAML vs SQL) and nothing more. **A future agent must analyse
  the legacy config keys, storage formats, serialisation and migration paths in depth when
  that need arises.**
- **Terminology.** "Kit block" = a world block an admin bound a kit to. "Claim" = receive a kit
  for free. "Buy" = pay economy money or receive a link. "Key" = an inventory item redeemed on a
  crate-type kit block. "Crate" = an inventory item opened by right-clicking anywhere.
- Section 11 (wiki/marketing research) is intentionally last and separate, as requested. Treat
  it as *hints about intent and selling points*, not as truth; the wikis were always outdated.
- Where the legacy code is buggy or inconsistent, the behaviour is described as implemented and
  flagged with **[quirk]** so the recode can decide deliberately.

---

## 1. Product identity and positioning

- **Name history.** Started 2016 on SpigotMC as *KitPreview* (a plugin only for previewing
  Essentials kits in a GUI). Taken over by Brianna (Songoda) in Nov 2016, renamed *UltimateKits*
  in April 2018 ("UltimateKits 1"), rewritten with a new GUI engine in Nov 2018 ("UltimateKits 2,
  The Interface Update"). Marketed later by Songoda → Craftaro → Songoda Reborn.
- **Taglines used over time.**
  - "UltimateKits – When Kits & Crates Merge" (SpigotMC / songoda.com era title).
  - "Minecraft kits without limits (formerly KitPreview)" (SpigotMC URL slug).
  - "Display and Buy kits in a GUI" (SpigotMC short description).
  - "Creating and displaying your server's kits has never been easier. Use a GUI to drag kit
    items in then players can browse through them and even use crate keys on them." (pom.xml
    description + marketplace).
  - Songoda Reborn (2026): "Create and display Minecraft kits with UltimateKits. Arrange kit
    items through a drag-and-drop GUI and let players browse your server's kits." Feature
    pillars listed: *Graphical kit editor*, *Player kit browsing*, *Crate-key support*.
- **Selling points the authors emphasised** (README history, marketplace, changelogs):
  1. Everything is done in-game via inventory GUIs; the admin never edits YAML. The
     "one-of-a-kind kit editor" is the headline feature.
  2. Kits can be bound to **any block** in the world; the block becomes a preview/claim/crate
     station with holograms, floating rotating display items and particles.
  3. Kits sell for **economy money or keys**, or send players a **buy link** (webstore), to
     "boost profit and keep players motivated". A Minecraft-EULA disclaimer accompanied the
     product everywhere.
  4. Crate/lootbox style: item **chances**, **roulette animation**, keys that give *some* or
     *all* items, crates that give the kit N times.
  5. Migration: imports existing Essentials/EssentialsX and CMI kits automatically on first
     start.
  6. Part of the Songoda "Ultimate" series: consistent glass-border GUI style, shared
     SongodaCore (economy/hologram hooks, in-game settings editor, language files).

---

## 2. Domain concepts

| Concept | Description |
|---|---|
| **Kit** | Identified by a lower-case `key` (the name typed at creation). Derived display `name` = key with underscores→spaces and Title Case. Attributes: `title` (optional coloured display title used in holograms and GUIs), `delay` (cooldown in seconds; `0` none, `-1` single-use), `price` (economy), `link` (text/URL sent to the player instead of a purchase; mutually exclusive with price), `hidden` (not shown in `/kit` GUI), `displayItem` (icon in GUIs / hologram override), `category` (optional), `animation` (`NONE` or `ROULETTE`), ordered list of **kit items**. Kits have a global order (admins can reorder in the selector GUI). |
| **Kit item** | One of three types: **ITEM** (an ItemStack incl. NBT), **COMMAND** (console command, `{player}` placeholder, stored as `/cmd`), **ECONOMY** (money amount, stored as `$123.0` using the configured currency symbol). Every kit item can carry per-item options: `chance` (0 = 100 %), `display-item` (material shown in preview instead of real item), `display-name`, `display-lore` (single line). Commands and money are represented in GUIs as **paper** items named "Command"/"Money" with the value in the lore. |
| **Category** | `key` (UPPER_CASE from the name), display `name` (colours allowed), `material` (icon, default DIAMOND). Max **7** categories. Optional; if at least one kit has a category, `/kit` opens the category selector first. |
| **Kit block** (`KitBlockData`) | A world location bound to a kit with a **type**: `PREVIEW` (default), `CRATE`, `CLAIM`; and decor flags: `holograms`, `particles`, `displayItems`, `itemOverride`. |
| **Key** | Named key definition (defaults Regular/Ultra/Insane) with: how many kit items the key gives (or all), how many times the kit is given, and whether the item glows. Handed out as an item bound to a specific kit or to "Any" kit. |
| **Crate** | Named crate definition (same defaults, no glow flag) with the same item-count and multiplier attributes. Handed out as a CHEST item bound to a kit; opened by right-click anywhere. |
| **Cooldown record** | Per player per kit timestamp of last claim. |
| **Starter kit** | A kit given automatically on a player's very first join. |

---

## 3. What players can do

### 3.1 Browse kits – `/kit` (alias `/kits`)
- Opens the **Kit Selector GUI** (or the **Category Selector GUI** if any kit is categorised).
- Only kits that are not hidden **and** for which the player has
  `ultimatekits.preview.<kit>` are listed. **[quirk]** There is no default-true permission for
  this; without a permission plugin granting `ultimatekits.preview.*`, players see nothing.
  (`plugin.yml` declares `UltimateKits.use` default true, but the code never checks it.)
- Each kit shows: icon (kit display item or enchanted book), title, price ("This kit costs
  $x.") or "Link", a configurable "Can't open a kit? Rank up to gain access!" blurb, live
  cooldown status (`Cooldown: Ready for use!` / `Cooldown: 12m 3s` / `Cooldown: You already
  claimed this kit!` / `Cooldown: No Access..`), and click hints.
- **Left click** → preview. **Right click** → claim if the player has
  `ultimatekits.claim.<kit>`, otherwise buy (if price or link set).
- Paging with skull arrows when more kits than fit; optional rainbow animated glass border.

### 3.2 Preview a kit – `/previewkit <kit>` (aliases `/pk`, `/preview`), GUI click, or block click
- Requires `ultimatekits.preview.<kit>`; sends "You are now previewing kit X".
- Shows every kit item as it will be received, with per-item display overrides applied, the
  `{PLAYER}`/`<PLAYER>` lore placeholders replaced, PlaceholderAPI placeholders in lore parsed,
  and "Chance: N%" prepended to the lore when chances are in use (configurable). Command and
  money items appear as papers unless the admin has turned off command previews.
- If the kit is buyable (price or link), a **Buy Now** button appears (free for players with the
  claim permission).

### 3.3 Claim a kit
- `/kit <kit>` with `ultimatekits.claim.<kit>`; or right-click in the selector; or left-click a
  **CLAIM**-type kit block; or the Buy button when the player already has the claim permission.
- Checks: single-use (`delay -1`) → "You can only receive this kit once."; cooldown →
  "You need to wait 1h 2m before you can use this."; inventory-space check (see 3.7).
- On success the cooldown timestamp is recorded, a level-up sound plays (unless roulette), and
  "You have received kit X." is sent.

### 3.4 Buy a kit
- Needs `ultimatekits.buy.<kit>`. Players with the claim permission never pay.
- **Link kits**: the configured link text is sent in chat (padded with blank lines) and the GUI
  closes. Intended for webstore/donation links.
- **Priced kits**: a **Confirm Buy GUI** ("Buy for $x?", Yes/No). Yes → balance check ("You
  cannot afford to buy kit X."), cooldown checks, give kit, withdraw money, "You have
  purchased kit X.". No → "Purchase Canceled."
- Economy provider is whichever SongodaCore economy hook is configured (see section 8).

### 3.5 Kit blocks in the world
A block bound to a kit reacts to clicks (main hand only; left-click while sneaking is ignored so
admins can still break blocks):

| Block type | Left click | Right click |
|---|---|---|
| PREVIEW | open preview GUI | open preview GUI |
| CRATE | if holding a key item → redeem key (3.6); else "You need the right key to get this kit" | open preview GUI |
| CLAIM | claim (perm + cooldown checks); if kit has price/link → buy flow instead | open preview GUI |
| any | – | **sneak + right click with `ultimatekits.admin`** → Block Editor GUI |

- Breaking a kit block unassigns the kit (message "Kit X unassigned from: CHEST.").
- Placing a block against a kit block is cancelled (protects display items/holograms).
- Optional decorations per block: **hologram** (lines from the configurable hologram layout,
  see 7.3), **particles** (configurable type and amount, spawned every 5 ticks), **display items** (a floating
  item entity above the block cycling through the kit's items every 1.5 s; with *item override*
  it shows only the kit's display item). Display items are protected from pickup and tagged for
  UltimateStacker (`US_EXEMPT`) and BetterDrops (`betterdrops_ignore`) to ignore.

### 3.6 Keys
- Key item: configurable material (tripwire hook by default), name
  "`<Kit> Kit Key`" (or "`Any Kit Key`"), lore "`<KeyName> Key`", "Right-Click on a <Kit>
  kit" + "and receive its contents!" / "and receive some of its contents!" + "Gives kit N
  times." when applicable; optional enchant glow. Bound kit and key name are stored in NBT.
- Used by **left-clicking a CRATE-type kit block** while holding the key. Key for another kit →
  "This key doesn't belong to this kit..". "Any" keys open any kit.
- Gives the key's item count (random subset if fewer than all) × the key's kit multiplier;
  consumes one key; message "You have successfully redeemed a key for the kit X.".
- Key items cannot be placed as blocks.
- **[quirk]** a per-kit "amount override" option is written into the default key definitions
  and documented on the wiki but never read by the code.

### 3.7 Crates
- Crate item: CHEST with glow, name "`<Kit> <Crate> Crate`", lore line 1 "`<Kit> <Crate>
  Crate`" (this lore line is how the plugin identifies it – **[quirk]** fragile, no NBT),
  "Right-Click to open", "and receive its contents!"/"…some of its contents!", plus a "gives N
  times" line.
- **Right-click anywhere** (air or block) opens it: gives the kit per crate rules, consumes the
  item, "Successfully opened a crate.". **Left-click** with it → preview GUI.
- **[quirk]** the item count passed for crates is the kit multiplier (or all if 0), not the
  crate's item count; i.e. the item-count attribute of crates is effectively ignored.

### 3.8 Receiving items – common rules
- If the inventory-space check is enabled (default), the player needs at least as many empty
  slots as items to be given (1 for roulette); otherwise "Your inventory is too full to claim
  this kit!".
- Each kit item rolls its chance (default 100 %). **[quirk]** when only a subset is given
  (keys/crates), items that fail their chance still consume one of the "slots".
- ITEM: `{PLAYER}`/`<PLAYER>` in lore replaced; armour/heads/elytra/shield auto-equipped into
  empty slots if auto-equip is enabled (default); overflow dropped at the player's feet.
- COMMAND: run as console with `{player}` replaced.
- ECONOMY: deposited via economy hook, message "You received $x.".
- **Roulette animation** (`animation = ROULETTE`): exactly **one** item is won (chance-weighted
  pick). A 3-row GUI titled with the kit name shows a horizontal scrolling strip of the kit's
  items with tripwire-hook pointers above/below the centre slot and flickering rainbow glass;
  clicking sounds; it slows down and stops on the winning item (a configurable multiplier
  controls duration); the GUI cannot be closed until finished; then the item is given, a level-up
  sound plays, "You got a Item." is sent (**[quirk]** shows the item *type*, not its name), and
  the GUI closes ~2.5 s later.

### 3.9 Starter kit
- If the configured starter kit names an existing kit, it is given on first join (bypasses
  permissions and cooldown). Usually combined with the kit's hidden flag.

---

## 4. What admins can do (GUI-first workflow)

Design principle stated by the authors: since UltimateKits 1 "most of the commands have been
removed or replaced; most functions were moved into the kit editor". An admin creates a kit with
one command and then does everything else in GUIs (text input via **anvil GUIs** or **chat
prompts**).

Typical flow:
1. `/kitadmin createkit <name>` → Kit Editor opens; drag items in, add commands/money,
   set chances/display overrides, then open General / Selling / GUI options sub-menus.
2. Look at a block, `/kitadmin set <name>` → block becomes a PREVIEW kit block.
3. Sneak + right-click the block → Block Editor: switch type (Preview/Crate/Claim), toggle
   hologram/particles/display items, jump back into the editor.
4. `/kitadmin categories` → create/rename/icon/remove categories; assign kits to categories
   in each kit's General Options.
5. `/kitadmin settings` → edit every plugin setting in-game (SongodaCore config GUI).
6. Hand out `/kitadmin key …` and `/kitadmin crate …`, or give kits directly with
   `/kit <kit> <player|all>` (bypasses cooldowns).
7. In `/kit` the admin can **middle-click** a kit to enter reorder mode and move kits left/right.
8. Preview GUI shows an extra **Edit** button for admins.

Other admin capabilities: clone a kit under a new name, destroy a kit (typed confirmation),
hide kits, set a per-kit display title/icon, reload configs and language.

Automatic on first start: import of Essentials/EssentialsX kits (items, delay) and CMI kits
(items, commands, delay) when no kits exist yet; and creation of three default kits when the
kit file is empty/legacy-formatted: **Tools** (stone tools, 10 s delay), **Better Tools**
(enchanted diamond tools, 300 s), **Brianna** (custom player head of the original author).

---

## 5. GUI catalogue

Conventions shared by all menus (SongodaCore `Gui`):
- Chest inventories, 9 columns; coordinates below are `(row, col)` zero-based, or absolute slot.
- **Glass border pattern** built from three configurable glass materials: one fills the
  background, one marks edges, one marks corners/edge-adjacent cells (default grey / blue /
  light-blue panes). A "rainbow" option randomises colours (selector GUIs re-randomise every
  second while open). A "no glass borders" option removes borders in the player-facing menus
  and uses the full 9-wide grid.
- **Exit button**: configurable material (default oak door) labelled "Exit", usually top-right
  (0,8); in selector GUIs bottom-centre.
- **Back button**: a player-head with an arrow texture labelled "Back", top-left (0,0).
- **Buy button**: configurable material (default emerald).
- Text input uses either an **Anvil GUI** (type into the rename field, confirm by taking the
  output) or a **chat prompt** (next chat message is consumed; cancellable).
- All titles/labels/lore come from the language file (`en_US.lang`); defaults quoted below with
  `&` colour codes stripped.

### 5.1 Kit Selector (player) – `KitSelectorGui`
- Title: **"Server kits"**. Rows: enough for the kits (7 per row with borders, 9 without) + 2
  border rows; pages when >4 (or 5–6) rows of kits.
- (0,4) book "info": "Hello <player>! Listed below are our server's kits. Click on the icon
  representing the kit in order to preview, claim or buy it."
- Bottom row: (r,3) prev-page skull "Last Page", (r,4) exit door, (r,5) next-page skull
  "Next Page" (paging buttons only when >1 page). (0,0) back skull when opened from a category.
- Kit buttons in the inner grid, in global kit order. Lore composition described in 3.1.
- Clicks: left = preview; right = claim/buy; **middle (admin)** = toggle *edit mode*: lore
  becomes "Edit Mode – Left Click to move kit left – Right Click to move kit right – Middle
  Click to go back"; left/right swap the kit's position in the global order (persisted).

### 5.2 Category Selector (player) – `CategorySelectorGui`
- Title: **"Server Kit Categories"**. Same border/paging/exit conventions; info book at (0,4):
  "…Click on a category to view the contained kits."
- One button per category that contains at least one kit the player may preview: category
  material, coloured name, lore "CLICK to view category." → opens the Kit Selector filtered to
  that category (with back button).
- Buttons are placed from slot 10 onwards consecutively. **[quirk]** Uncategorised kits are
  unreachable through `/kit` once any category exists. **[quirk]** no paging; max 7 categories.

### 5.3 Kit Preview (player) – `PreviewKitGui`
- Title: **"Previewing kit: <title or name>"**. Rows: 3 (≤7 items), 4 (≤15), 5 (≤23), else 6
  (stacks >64 occupy up to 3 slots).
- With borders: (0,8) exit; (0,0) back (if opened from another GUI); **(0,4) redstone "Edit"**
  for `ultimatekits.admin` → Kit Editor.
- Bottom-centre **"Buy Now"** (buy-button material) when price or link set; lore "Click to buy for
  $<price>." (price 0 for players with claim perm; OPs additionally get hard-coded English
  explanation lines about being free / bypassing delay **[quirk]**).
- Items fill the inner grid row by row.

### 5.4 Confirm Buy (player) – `ConfirmBuyGui`
- Title: **"Buy for $<price>?"**, 3 rows, glass border.
- (0,4) kit icon (display item or diamond helmet) named with the kit name, lore "$<price>".
- (1,2) buy-button material **"Yes"** → purchase; (1,6) exit-button material **"No"** → cancel message, close.

### 5.5 Roulette animation (player) – `AnimatedKitGui`
- Title: kit name; 3 rows; grey glass; slots 4 and 22 tripwire hooks as pointers; row 0 and 2
  random-colour glass each tick; row 1 = scrolling item strip; non-closable until done.
  Behaviour in 3.8.

### 5.6 Kit Editor (admin) – `KitEditorGui` (double GUI: 6-row chest + the player's inventory)
- Title: **"You are editing kit: <Name>."**
- Opened by `/kitadmin createkit`, `/kitadmin edit <kit>`, the Block Editor's "Edit kit", the
  Preview GUI's "Edit" button. The admin's own inventory is **stashed** (saved and cleared) on
  open and restored on close; closing saves the kit ("Changes to <kit> saved successfully.",
  villager "yes" sound).
- Top row: glass decoration; (0,0) back skull (when opened from another GUI); (0,4) chest
  "info": "<kit> – Permissions: – ultimatekits.claim.<kit>"; (0,8) exit.
- **Item area**: slots 10–43 except 17 and 36 (32 free slots; rows 1–4 with the outer columns of
  rows 1 and 4 blocked). Kit items appear here as movable items (commands/money as papers). The
  admin drags items freely; contents and order are what is in these slots on save/toggle.
- Row 5 controls:
  - slot 48 paper **"Switch To Item Editing"** / **"Switch To Item Moving"** – toggles *function
    mode*. In function mode items are locked and clicking them edits per-item options:
    **Shift+Left** chance +5 % (wraps 100→5), **Shift+Right** chance −5 % (wraps to 100),
    **Left** set display item (anvil "Enter a Material"), **Middle** set display name (anvil
    "Enter a name"), **Right** set display lore (anvil "Enter lore"). Item lore shows a
    "----" separator, "Chance: N%", and in function mode the help text ("Display Item: …,
    Display Name: …, Display Lore: …, Left-Click: To set a display item … Leave function mode
    to move items.").
  - slot 50 item frame **"Switch To Your Inventory"** / **"Switch To Kit Functions"** – swaps the
    bottom (player) inventory between the admin's real items (to drag them into the kit) and the
    function button bar below.
- **Function bar in the player's hotbar** (slots 0–8 of the player inventory):
  - 0 redstone torch **"General Options"** → 5.7
  - 1 emerald **"Selling Options"** → 5.8
  - 3 item frame **"GUI Options"** → 5.9
  - 4 paper **"Add Command"** – chat prompt "Enter a command for this kit:" (without `/`); adds a
    Command paper; message "Command <cmd> has been added to your kit."
  - 5 sunflower **"Add Economy"** – anvil "Enter Price (No $)"; adds a Money paper; "Money $x has
    been added to your kit."
  - 7 sheep spawn egg **"Clone Kit"** – anvil "Enter a new kit name"; creates an identical kit and
    opens its editor ("That kit already exists." if taken).
  - 8 chest **"Kit Animation"** – lore "Currently: NONE/ROULETTE"; click toggles.

### 5.7 General Options (admin) – `KitGeneralOptionsGui`
- Title: **"General Options for <Kit>."**, 3 rows, glass border, (0,0) back → editor, (0,8) exit.
- (1,2) clock **"Change Delay"** – "Currently set to: <s>. Use this to alter this kit delay. Use
  -1 to make this kit single use only." → anvil "Delay in Seconds:"; non-number → "<input> is
  not a number.".
- (1,4) book **"Set Category"** – "Currently set to: <cat>. Adding this kit to a category will
  cause it to be displayed in that category. Right click to remove." Left → anvil "Category
  name:" (matched by category display name, colours ignored; "That is not a category..." on
  miss). Right → unassign.
- (1,6) TNT **"Destroy Kit"** → anvil titled `Enter "<kit>"`; typing the exact key deletes the
  kit and all its block bindings ("Kit destroyed successfully." / "Kit was not Destroyed.").

### 5.8 Selling Options (admin) – `KitSellingOptionsGui`
- Title **[quirk]**: uses the block-editor string **"This contains <Kit>"** (a dedicated
  "Selling Options for <kit>." message exists but is unused). 3 rows, back/exit.
- (1,2) barrier **"Set not for sale"** – lore "Currently For Sale." / "Currently Not For Sale." +
  explanation; click clears price and link.
- (1,4) paper **"Set kit link"** – "Currently: <link>/Not set" → anvil "Kit to link:"; setting a
  link removes any price ("ECO has been removed from this kit. Note you cannot have ECO & LINK
  set at the same time..").
- (1,6) sunflower **"Set kit price"** – "Currently: $x/Not set"; requires an economy plugin ("You
  must have an economy plugin installed to utilize economy.."); anvil "Set Price:"; must be a
  positive number; removes any link (mirror message). Holograms update immediately.

### 5.9 GUI Options (admin) – `KitGuiOptionsGui`
- Title **[quirk]**: also "This contains <Kit>" (dedicated "GUI Options for <kit>." unused).
- (1,2) name tag **"Set Title"** – "Left-Click to set the kit title for holograms and the kit /
  kit selector GUIs. Right-Click to reset." → anvil "Set Title:"; "Title <t> added to Kit <k>."
- (1,4) current display item (or beacon) **"Set DisplayItem"** – left: set to the item in the
  admin's hand ("You must be holding an item to use this function." otherwise); right: remove.
- (1,6) coal **"Hide kit"** – "Currently: Hidden/Visible. A hidden kit will not show up in the
  /kit gui. This is usually optimal for preventing players from seeing non obtainable kit or
  starter kit." Click toggles.

### 5.10 Block Editor (admin) – `BlockEditorGui`
- Opened by sneak+right-click on a kit block or `/kitadmin edit` (no args) while looking at one.
- Title: **"This contains <Kit>"**, 3 rows, glass border, (0,8) exit.
- (1,2) comparator **"Switch kit type"** – lore "Click to swap this kit blocks function." then
  `Preview / Crate / Claim` with the active one highlighted gold; click cycles
  Preview→Crate→Claim→Preview and refreshes the hologram.
- (1,4) poppy **"Decor Options"** → 5.11.
- (1,6) diamond pickaxe **"Edit kit"** → Kit Editor for the bound kit.

### 5.11 Decor Options (admin, per block) – `KitDecorOptionsGui`
- Title: **"Editing decor for <Kit>."**, 3 rows, back (0,0), exit (0,8).
- (1,1) name tag **"Toggle Holograms"**, (1,3) potion **"Toggle Particles"**, (1,5) diamond
  **"Toggle DisplayItems"**, (1,7) kit display item/beacon **"Toggle DisplayItem Override"**
  ("Enabling this option will override the DisplayItems above your kit to the single DisplayItem
  set in this kit GUI options."). Each shows "Currently: Enabled." / "Currently Disabled." and
  toggles instantly.

### 5.12 Category Editor (admin) – `CategoryEditorGui`
- Title: **"Category Editor"** (hard-coded English **[quirk]**), 3 rows, glass border.
- Slot 4 green dye **"Create Category"** → chat prompt "Enter a category name:"; max 7 ("You
  already have the maximum amount of categories..."); duplicate → error.
- (0,8) exit. Categories listed from slot 10: icon = category material, name; lore "Left click to
  change name" (chat prompt), "Middle click to set material to item in hand.", "Right click to
  remove. (Kits will not be removed)".

### 5.13 Settings editor (admin) – SongodaCore `PluginConfigGui`
- `/kitadmin settings` opens SongodaCore's generic config editor: one page per top-level config
  section (general, interfaces, system), each setting as an item whose click edits the value
  (toggles booleans, anvil input for numbers/strings, material pickers). Exact layout lives in
  SongodaCore, not in this repo; the recode needs an equivalent so admins never touch YAML.

---

## 6. Commands and permissions

### 6.1 Commands (`plugin.yml` + SongodaCore command manager)

| Command | Who | Permission | Behaviour |
|---|---|---|---|
| `/kit`, `/kits` | player | none | Open category selector (if categories are used) or kit selector. |
| `/kit <kit>` | player | `ultimatekits.claim.<kit>` | Claim the kit (cooldown/single-use enforced). |
| `/kit <kit> <player\|all>` | player/console | `ultimatekits.admin` | Force-give the kit (ignores cooldown); "You gave <who> kit <kit>." **[quirk]** the success message is also sent once per recipient to the sender. |
| `/previewkit <kit>`, `/pk`, `/preview` | player | `ultimatekits.preview.<kit>` | Open the preview GUI. |
| `/kitadmin` (aliases `/kp`, `/uk`, `/ultimatekits`) | any | – | Help listing of sub-commands (SongodaCore). |
| `/kitadmin reload` | any | `ultimatekits.admin` | Reload config, language, kit/category/key/crate files. |
| `/kitadmin settings` | player | `ultimatekits.admin` | Open in-game settings editor. |
| `/kitadmin createkit <name>` | player | `ultimatekits.admin` | Create kit (lower-cased) and open Kit Editor; "That kit already exists." |
| `/kitadmin edit [kit]` | player | `ultimatekits.admin` | With kit: Kit Editor. Without: Block Editor for the kit block the player looks at (≤200 blocks). |
| `/kitadmin categories` | player | `ultimatekits.admin` | Category Editor. |
| `/kitadmin set <kit>` | player | `ultimatekits.admin` | Bind kit to the targeted block as PREVIEW type. "Kit <k> set to: <BLOCK>." |
| `/kitadmin remove` | player | `ultimatekits.admin` | Unbind kit from targeted block, remove hologram. |
| `/kitadmin key <kit\|all> <keyname> <player\|all> [amount]` | any | `ultimatekits.admin` | Give key items (amount = stack size). Recipients get "You have received a <kit> kit key." |
| `/kitadmin crate <player\|all> <kit> <crate> [amount]` | any | `ultimatekits.admin` | Give crate items. Recipients get "You have received a <crate> <kit> crate." **[quirk]** the admin confirmation message is built but never sent. |

Tab completion exists for kit names, key/crate names, players and `all`. Sub-commands print
syntax on wrong arg count. A legacy chat listener cancels chat messages equal to `/kit`
(no practical effect today).

### 6.2 Permissions

| Node | Meaning |
|---|---|
| `ultimatekits.admin` | All admin commands, block editor via sneak-right-click, Edit button in preview, reorder mode in selector, bypass nothing else. |
| `ultimatekits.preview.<kit>` | See the kit in `/kit` and open its preview (also required for `/pk`). |
| `ultimatekits.claim.<kit>` | Claim the kit for free (`/kit <kit>`, right-click in selector, CLAIM blocks); also makes buyable kits free. |
| `ultimatekits.buy.<kit>` | Allowed to buy the kit (price or link). |
| `UltimateKits.use` | Declared in `plugin.yml` (default true) but **never checked** by code. |

There is **no** permission for keys/crates (item possession is the permission), no
cooldown-bypass permission (OP lore text claims one exists **[quirk]**), and no per-category
permission. Note the wiki-era `ultimatekits.use` for `/pk` no longer applies.

---

## 7. What admins can configure (deliberately shallow – see disclaimer in section 0)

> **Disclaimer:** the requester instructed me to mostly ignore config structure, key names and
> defaults. This section only states *what* is configurable and how it reaches the admin. A
> future agent must analyse the legacy config keys, defaults, comments and the legacy-key
> migrations in depth if the recode is to import or mirror them.

### 7.1 Plugin-wide settings
All of these live in the main config and are editable in-game through the settings GUI (5.13),
grouped into a general section, an interface section and a system section:

- **Behaviour on claiming:** whether command items are shown in previews; whether a level-up
  sound plays; whether a kit is refused when the inventory lacks room; whether armour from a kit
  is auto-equipped (a second, roulette-specific auto-equip toggle exists but is unused
  **[quirk]**); whether "Chance: N%" is shown in previews.
- **Economy:** currency symbol used for prices and money kit items; which installed economy
  hook (Vault, Reserve, PlayerPoints, …) the plugin uses.
- **Kits:** the starter kit given on first join; the material used for key items; the roulette
  animation duration multiplier.
- **Holograms:** the ordered hologram line layout (tokens or literal text, see 7.3).
- **Interface look:** exit and buy button materials; the three glass materials of the border
  pattern; rainbow-glass mode; borderless mode.
- **System:** active language file.
- **Particles:** particle type and amount for kit blocks (an older location in the config, but
  still exposed).

Legacy settings are auto-migrated on load and a stale resource file with descriptions of
pre-2019 settings is shipped but unused. Database connection settings are provided by
SongodaCore, not by the plugin (its own database section was removed in July 2026).

### 7.2 Key and crate definitions
Keys and crates are defined in two small dedicated files (defaults *Regular*, *Ultra*,
*Insane* are generated when missing). Each definition has a name, the number of kit items it
gives (or "all"), a multiplier for how many times the kit is given, and (keys only) whether the
item glows. A per-kit amount override option is present in the defaults but not implemented.
These definitions are the only functional settings **not** editable through a GUI (besides
adding language files).

### 7.3 Hologram layout tokens
- `{TITLE}` → dark-purple kit title (or formatted key).
- `{RIGHT-CLICK}` → CRATE block: "Left-Click with a key to open!"; link kit: "Left-Click for
  Buy Link!"; priced kit: "Left-Click to buy for $<price>!"; otherwise no line.
- `{LEFT-CLICK}` → CLAIM block: "Left-Click to Claim!"; else "Click to Preview!" (free kit) or
  "Right-Click to Preview!" (buyable kit).
- Anything else: literal text with `&` colours.
- **[quirk]** token names and texts contradict each other; actual behaviour is in 3.5.
- Hologram Y offset grows with line count and display items; lowered for chests/signs/ender
  chests. Holograms only exist while the chunk is loaded and a hologram plugin is present.

### 7.4 Language file
Every player/admin-visible string is a message in a per-language file, grouped by general
messages, interface texts (one group per GUI, plus hologram lines and key/crate item texts),
command feedback and event messages. Multi-line lore is expressed as one string with line
separators; messages use `%placeholder%` substitution for things like player, kit, price,
time, amounts and current values. Chat messages carry a `[UltimateKits]` prefix. The wiki lists
14 shipped translations (ar_EG, de_DE, en_US, es_ES, fr_FR, he_IL, it_IT, nl_NL, no_NO, pl_PL,
pt_PT, ru_RU, sv_SE, tr_TR); only English is in this repo.
Several strings are hard-coded English in code (Category Editor texts, "Edit canceled",
clone/anvil titles, OP explanation lore, "Some lore stuff man." on display items, console
warnings) **[quirk]**.

---

## 8. Third-party plugin integrations and support

| Plugin / system | Integration |
|---|---|
| **SongodaCore** (shaded) | GUI engine, command manager with help/tab-complete, config + in-game config GUI, language system, NBT API (item serialisation, NBT tags on keys/items), economy & hologram hook managers, database connector/migrations, plugin registration (Songoda plugin id 14, beacon icon), update checks/metrics (bStats id 4198). |
| **Economy** (via SongodaCore `EconomyManager`) | Vault, Reserve, PlayerPoints (all in `softdepend`); any hook SongodaCore supports; the preferred one is a plugin setting. Used for kit prices and ECONOMY kit items. |
| **Holograms** (via SongodaCore `HologramManager`) | HolographicDisplays, Holograms, DecentHolograms, CMI (all in `softdepend`). Legacy own armour-stand holograms are still protected from damage/interaction. |
| **PlaceholderAPI** | Placeholders inside kit item lore are resolved per viewing player in preview/editor lists (spaces are temporarily replaced with `_` while parsing **[quirk]**). |
| **Essentials / EssentialsX** | One-time import of kits (items incl. meta, delay) on first start when no kits exist (requires EssentialsX ≥ 2.20.1). Conversion only runs for EssentialsX builds (checks a class only old Essentials has). |
| **CMI** | One-time import of kits (items, commands, delay) via reflection on first start. |
| **UltimateCore** (softdepend, legacy) | Conversion support was dropped in 2024; only the softdepend remains. |
| **MiniKitPvP** (softdepend) | Listed only; no code references. |
| **UltimateStacker / BetterDrops** | Display-item entities carry metadata `US_EXEMPT`, `displayItem`, `betterdrops_ignore` so those plugins ignore them. |
| **Server versions** | Code targets 1.8–1.20 compatibility via SongodaCore/XSeries (off-hand checks guarded for ≥1.9, legacy material/particle mapping). |

---

## 9. Data storage (deliberately shallow – see disclaimer in section 0)

> **Disclaimer:** the requester instructed me to mostly ignore data structure and migration.
> The list below only states *what* is persisted and in which medium. A future agent must
> analyse the exact YAML/NBT/SQL formats, ordering semantics and migration needs in depth if the
> recode is to import legacy data.

- **YAML, `kit.yml`** – all kits: delay, title, link, price, hidden, animation, category key,
  display item (NBT/JSON string), items (list of NBT strings, optionally prefixed with per-item
  options `chance:..~display-item:..~display-name:..~display-lore:..;`). File is rewritten
  from scratch when kit order changes.
- **YAML, `category.yml`** – categories: name, material.
- **YAML, `data.yml`** – per-player cooldown timestamps (`Kits.<kit>.delays.<uuid>`) and legacy
  `BlockData` kit-block entries (migrated into SQL on load).
- **YAML, `keys.yml`, `crates.yml`** – key/crate definitions (7.2).
- **YAML, `config.yml`**, language files `*.lang`.
- **SQL via SongodaCore** (H2 by default, MySQL/MariaDB optional; SQLite legacy) – table
  `<prefix>blockdata`: kit-block locations with type and decor flags. Two migrations exist
  (initial table, de-duplication fix).

---

## 10. Legacy quirks and open decisions for the recode

Behaviour that is arguably a bug or an accident; decide explicitly rather than copy blindly:

1. No default permission grants visibility: players need `ultimatekits.preview.<kit>` to see
   any kit; `UltimateKits.use` is dead.
2. Uncategorised kits disappear from `/kit` as soon as one category exists; categories capped
   at 7 with no paging.
3. Crates ignore their item-count attribute; the per-kit amount override for keys is unimplemented; crates identified
   by lore text; keys identified by NBT (inconsistent).
4. Chance rolls consume "slots" when giving subsets; roulette always gives exactly one item.
5. Cooldown updated on CLAIM-block clicks even when the buy flow only *opened* a GUI.
6. Two option GUIs reuse the block-editor title; several hard-coded English strings; roulette
   win message shows the item type.
7. Kit Editor stashes and clears the admin's inventory (risk of loss on crash); commands/money
   are paper items relying on display names and NBT.
8. Console `/kit <kit> <player>` works but tab completion is player-only; `/kit <kit> all`
   spams the sender.
9. `{LEFT-CLICK}`/`{RIGHT-CLICK}` hologram tokens are semantically swapped versus their texts.
10. Legacy leftovers to drop: `/kit` chat cancel listener, armour-stand hologram protection,
    the stale setting-description resource, legacy config migrations.
11. Features that existed historically and were removed (may or may not be wanted back):
    `[previewkit]` **signs**, chat-based purchase confirmation, "Only show kits with perms" and
    "kits free with Essentials perms" options, `/uk help` pages, daily-kit blocks rendered as
    barrier blocks for players on cooldown (2017 `DailyHandler`, later disabled), Essentials
    permission compatibility, UltimateCore import, Arconix dependency.

---

## 11. Wiki, marketplace and archive research (kept separate on request)

### 11.1 Links found in the repo history and where they lead today

| URL | Status (2026-09-20) | Content |
|---|---|---|
| `https://songoda-reborn.com/plugins/ultimatemkits/wiki` (README, typo) | 404 | – |
| `https://songoda-reborn.com/plugins/ultimatekits/wiki` | live (JS-hydrated) | **Placeholder only**: "Installation – Download the latest release, place the JAR in plugins, restart." Nothing plugin-specific yet. Overview page lists pillars *Graphical kit editor / Player kit browsing / Crate-key support*, tags "Ultimate, kits, starter kits, gui", 47,884 downloads, rating 4.9; versions and gallery pages are empty ("No releases published yet"). |
| `https://wiki.craftaro.com/index.php/Ultimate_Kits` | dead (Cloudflare 403 on wiki.songoda.com; craftaro domain gone) | **Archived 2024-03-08** (last edited 2023-07-09) – the most complete wiki, summarised in 11.2. |
| `https://wiki.songoda.com/UltimateKits-1130f1089702811f90c0dc6113debf7d` (Notion-backed) | dead, not archived | – |
| `https://songoda.notion.site/UltimateKits-44fe8386ad0448a28dc29a2b120d0313` | "This page couldn't be found", not archived | – |
| `https://songoda.com/marketplace/product/14`, `…/product/ultimatekits-1`, `…/ultimatekits-when-kits-and-crates-merge.14` | songoda.com now only shows a closure notice (2016–2026) pointing to Songoda Reborn | Archived 2019 product page summarised in 11.3. |
| `https://craftaro.com/marketplace/product/ultimatekits.14` | archived 2023/2024 but JS-only (no content recoverable) | – |
| `http://songoda.com/support.php?a=product&id=UltimateKits.2` | dead | – |
| SpigotMC resource 31251 (`ultimatekits-minecraft-kits-without-limits-formerly-kitpreview`, earlier `ultimatekits-when-kits-crates-merge`) | live page blocks bots (403); archived 2018-12/2019-01 | Description is image-based; the **update changelog (2016–2019)** is recoverable and summarised in 11.4. |
| `https://cytrus.gitbook.io/songoda/ultimatekits-zhong-ji-li-bao` | live | Chinese community translation of the **2017/2018-era official wiki** (Arconix era); summarised in 11.5. |
| bStats `https://bstats.org/plugin/bukkit/UltimateKits/4198` | live | Metrics only. |
| Discord `https://discord.gg/vtuJUfebrd` (current), `7TXM8xr2Ng` (older) | – | Support. |

### 11.2 Craftaro wiki (archived March 2024; content state ~2023)
Sections: Getting Started, Plugin Files, Translations, Commands and Permissions, Placeholders,
Tutorial, FAQ.
- Intro: "Introduce a powerful and intuitive system that allows players to preview and purchase
  delicately crafted kits. Part of the Ultimate Series."
- Getting started: "Add the required dependencies: Vault, Economy Management Plugin" (Vault is
  treated as required in docs, though the code runs without it).
- Plugin Files: a verbatim dump of the main config of that time (same settings as section 7.1
  plus a database block, since removed) and the key/crate definition files with explanations:
  *Item Amount – amount of
  items from the kit you receive, -1 = full kit; Amount overrides – override the amount for
  specific kits, "useful if you have multiple kits and want to make certain items more common
  than others"; Amount of kit received – if above 1 the user receives that many kits.* (Amount
  overrides is not implemented in code – documentation/code mismatch.)
- Translations table with 14 languages (listed in 7.4).
- Commands table (matches section 6 with these wording differences): `/uk` "View the help
  menu"; `/uk key <kitname> <Ultra/Regular> <Player/All> <amount>` – "Ultra keys give all
  items, regular keys give some items"; `/kitadmin crate …` described (wrongly) as "Give a
  specific kit key". Permissions listed: `ultimatekits.preview.<kitname>`,
  `ultimatekits.admin`, `ultimatekits.buy.<kitname>`, `ultimatekits.claim.<kitname>`.
- Placeholders: only `{player}` ("returns the player").
- Tutorial: three video embeds ("Build 2.4.13", two "Build 2.3.8" Spanish tutorials).
- FAQ answers (questions were in collapsible headers and did not survive archiving; the
  Chinese mirror in 11.5 preserves them): free kit with cooldown → price 0 + delay; hide a kit →
  "blacklist" in Kit Editor GUI Options (= Hidden); change kit icon → GUI Options; set cooldown
  → `/uk edit`, General Options, Delay (seconds, 86400 = 24 h); stray holograms → kill
  armour stands with `/minecraft:kill @e[type=armor_stand,…]`; an Essentials conversion crash →
  "delete the Notch kit from Essentials".

### 11.3 songoda.com marketplace (archived July 2019, v2.3.14)
- Title "UltimateKits – When Kits & Crates Merge", collection "Ultimate".
- Description: "Creating and displaying your servers kits has never been easier. Use a GUI to
  drag kit items in then players can browse through them and even use crate keys on them."
- Compatible: Spigot 1.8.8 – 1.14.3 at the time.
- **Minecraft EULA disclaimer** displayed prominently: selling kits for real money is against
  the EULA; kits must be obtainable with in-game currency; author not responsible.
- Two Spanish community tutorials (Build 2.3.8), one English official tutorial (older
  KitPreview 5.2.7 R3 on Spigot).
- Sample changelog lines: "{player} will now be preserved when a kit is claimed" (2.3.11),
  "Updated support for essentialsx conversion" (2.3.12), "Fixed and optimized how kits are
  claimed" (2.3.13), "Fix non-rainbow glass in 1.12-" (2.3.14). Earlier: "Added Metrics"
  (2.2.8), "Fixed GUI ordering issue" (2.2.9).
- Reviews of the era praise "best kits/crates plugin, also free" and request translations.

### 11.4 SpigotMC update history (archived; 2016 → Feb 2019) – feature timeline
Useful to understand which features were milestones for the authors:
- 2016-11 (KitPreview 3.8→4.x, Brianna takes over): bind a kit to **any block** ("chests,
  stone, wool, doors… anything at all"), redesigned GUI and commands, **buy links**,
  **holograms**, optional **PlaceholderAPI**, editable preview GUI titles, **Vault** support,
  **commands on buy**, delays (initially from Essentials), **particles**, **item displays that
  iterate through kit items** above the block, 1.7–1.11 support, **keys** ("hand them out and
  players use them to buy your kits… special keys that give a random item soon"), set display
  item from hand, purchase confirmation (chat, later GUI).
- 2017: `/kits` GUI shows all kits by permission and cooldown; players with permission are not
  charged; option to disable all `/kp` commands; confirm GUI replaces chat confirm; "KitPreview
  5"; UltimateCore hook; beta program; **rainbow glass**, configurable exit/buy buttons;
  `/kit` opens GUI and `/kit <kit> [player]`; "Only-Show-Kits-With-Perms"; Arconix dependency
  introduced (later replaced by SongodaCore).
- 2018-04 (rename to UltimateKits 1.0/1.1): full rewrite, "Redid Kit Pricing", **DisplayItem
  overriding**, "Renamed the blacklist feature to Hidden", Maven/UTF-8.
- 2018-10/11 (UltimateKits 2, "The Interface Update", "Back To Our Roots"): new GUI engine,
  **kit item chances**, **kit animations (roulette)**, display options per item, redone option
  storage, new item-data saving system (NBT) "to fix all incompatibilities with certain items",
  animated cooldown timer in selector, give kits from console, console kit listing, "display
  chance in preview".
- 2019: HolographicDisplays support (Arconix removed), new language system, Songoda updater.
- Later (git log 2019–2026): categories (2020), crates as items, DecentHolograms/CMI holograms,
  EssentialsX/CMI conversion overhaul (2024), Java/Spigot API bumps, SongodaCore 3→4, database
  config moved to core (2026).

### 11.5 Chinese GitBook mirror of the ~2018 official wiki
Preserves the oldest official documentation wording:
- "UltimateKits is a powerful kit system that lets your players and admins view and purchase
  kits made in-game. Kits can easily contain any item and be bought with money or keys. The
  very simple online (in-game) kit editor makes it a must-have; it also maximises server profit
  and keeps players engaged long-term."
- Installation required **Arconix** (auto-updating helper plugin) and **Vault**.
- "Before UltimateKits 1 many commands were tied to features. Most were removed or replaced;
  most functionality moved into the kit editor, opened with `/uk edit <kit>`."
- Command table of that era: `/kits` (default), `/pk <kit>` (`ultimatekits.use`), `/uk help
  <page>`, `/uk reload|edit|set|remove|settings`, `/uk key <kit> <Ultra/Regular> <player/All>
  <amount>` ("Ultra keys give all rewards, Regular keys give part").
- FAQ (with questions): free kit with cooldown; hide a kit from the menu (blacklist → GUI
  Options); change kit icon (GUI Options); add cooldown (General Options → Delay, seconds).

### 11.6 Takeaways from the research for the recode
- Every marketing surface leads with the same three things: **drag-and-drop in-game kit
  editor**, **kits displayed/claimed via world blocks with holograms/display items**, and
  **crate-key monetisation** ("When Kits & Crates Merge"). Preserve these as first-class.
- The EULA disclaimer and the buy-link feature show the intended use case: kits as a
  rank/donation upsell inside the EULA (in-game currency or link to a store).
- Documentation consistently describes Vault as required and `{player}` as the only
  placeholder; the wiki claims `Amount overrides` for keys/crates which the code never
  implemented – decide whether to implement it for real.
- The old wiki's "blacklist" is today's "Hidden" flag; `/uk help` pages and
  `ultimatekits.use` are gone from code.
- Translations (14 languages) were a distributed asset; the recode should keep every string
  in the language file (the legacy code leaks hard-coded English in several places).
- The current Songoda Reborn wiki is empty; the README link is misspelled
  (`ultimatemkits`). No newer documentation than the 2023 craftaro wiki exists.
