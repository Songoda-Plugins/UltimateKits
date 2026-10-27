package com.songoda.ultimatekits.startup;

import com.songoda.core.compatibility.EnchantmentResolver;
import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.api.kit.RewardOptions;
import com.songoda.ultimatekits.kit.KitManagerImpl;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Gives a fresh server something to look at: the two kits the legacy plugin shipped, created only
 * when the kits folder did not exist yet. An admin who deleted every kit keeps an empty folder.
 */
public final class DefaultKits implements KitImporter {

    private static final long TOOLS_DELAY_SECONDS = 10;
    private static final long BETTER_TOOLS_DELAY_SECONDS = 300;

    private static final List<Material> TOOLS = List.of(Material.STONE_SWORD, Material.STONE_PICKAXE,
            Material.STONE_AXE, Material.STONE_SHOVEL, Material.STONE_HOE);
    private static final List<Material> BETTER_TOOLS = List.of(Material.DIAMOND_SWORD, Material.DIAMOND_PICKAXE,
            Material.DIAMOND_AXE, Material.DIAMOND_SHOVEL, Material.DIAMOND_HOE);

    private final KitManagerImpl kits;
    private final boolean kitsFolderWasMissing;

    public DefaultKits(KitManagerImpl kits, boolean kitsFolderWasMissing) {
        this.kits = kits;
        this.kitsFolderWasMissing = kitsFolderWasMissing;
    }

    @Override
    public boolean applies() {
        return kitsFolderWasMissing;
    }

    @Override
    public void run() {
        create("tools", Material.STONE_PICKAXE, TOOLS_DELAY_SECONDS, items(TOOLS, false));
        create("better_tools", Material.DIAMOND_PICKAXE, BETTER_TOOLS_DELAY_SECONDS, items(BETTER_TOOLS, true));
    }

    private void create(String key, Material icon, long delaySeconds, List<KitItem> items) {
        kits.createKit(key, kit -> {
            kit.setDisplayItem(new ItemStack(icon));
            kit.setDelaySeconds(delaySeconds);
            kit.setItems(items);
        });
    }

    private static List<KitItem> items(List<Material> materials, boolean enchanted) {
        List<KitItem> items = new ArrayList<>();
        for (Material material : materials) {
            items.add(new KitItem.ItemReward(item(material, enchanted), RewardOptions.defaults()));
        }
        return items;
    }

    private static ItemStack item(Material material, boolean enchanted) {
        ItemStack item = new ItemStack(material);
        if (enchanted) {
            item.addUnsafeEnchantment(EnchantmentResolver.resolve("unbreaking"), 3);
        }
        return item;
    }
}
