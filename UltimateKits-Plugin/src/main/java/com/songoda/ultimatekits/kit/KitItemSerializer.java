package com.songoda.ultimatekits.kit;

import com.songoda.core.vortexcore.vinject.serializer.ItemStackSerializer;
import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.api.kit.RewardOptions;
import net.vortexdevelopment.vinject.annotation.yaml.YamlSerializer;
import net.vortexdevelopment.vinject.config.serializer.YamlSerializerBase;
import org.bukkit.inventory.ItemStack;

import java.math.BigDecimal;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

@YamlSerializer
public final class KitItemSerializer implements YamlSerializerBase<KitItem> {

    private static final String ITEM = "Item";
    private static final String COMMAND = "Command";
    private static final String MONEY = "Money";
    private static final String CHANCE = "Chance";
    private static final String DISPLAY_ITEM = "Display Item";
    private static final String DISPLAY_NAME = "Display Name";
    private static final String DISPLAY_LORE = "Display Lore";

    private final ItemCodec codec;
    private final YamlSerializerBase<ItemStack> icons;

    public KitItemSerializer() {
        this(new PaperItemCodec(), new ItemStackSerializer());
    }

    KitItemSerializer(ItemCodec codec, YamlSerializerBase<ItemStack> icons) {
        this.codec = codec;
        this.icons = icons;
    }

    @Override
    public Class<KitItem> getTargetType() {
        return KitItem.class;
    }

    @Override
    public Map<String, Object> serialize(KitItem reward) {
        Map<String, Object> map = new LinkedHashMap<>();
        if (reward instanceof KitItem.ItemReward item) {
            map.put(ITEM, Base64.getEncoder().encodeToString(codec.encode(item.item())));
        } else if (reward instanceof KitItem.CommandReward command) {
            map.put(COMMAND, command.command());
        } else if (reward instanceof KitItem.MoneyReward money) {
            map.put(MONEY, money.amount().toPlainString());
        }
        writeOptions(reward.options(), map);
        return map;
    }

    /**
     * An empty map is what VInject hands back for the empty {@code Items:} key of a kit without
     * rewards, so it is nothing rather than a broken reward.
     */
    @Override
    public KitItem deserialize(Map<String, Object> map) {
        if (map.isEmpty()) {
            return null;
        }
        RewardOptions options = readOptions(map);
        if (map.containsKey(ITEM)) {
            return new KitItem.ItemReward(codec.decode(Base64.getDecoder().decode(text(map, ITEM))), options);
        }
        if (map.containsKey(COMMAND)) {
            return new KitItem.CommandReward(text(map, COMMAND), options);
        }
        if (map.containsKey(MONEY)) {
            return new KitItem.MoneyReward(new BigDecimal(text(map, MONEY)), options);
        }
        throw new IllegalArgumentException("A kit reward needs one of " + ITEM + ", " + COMMAND
                + " or " + MONEY + ", got " + map.keySet());
    }

    private void writeOptions(RewardOptions options, Map<String, Object> map) {
        if (!options.alwaysGiven()) {
            map.put(CHANCE, options.chancePercent());
        }
        options.displayItem().ifPresent(item -> map.put(DISPLAY_ITEM, icons.serialize(item)));
        options.displayName().ifPresent(name -> map.put(DISPLAY_NAME, name));
        options.displayLore().ifPresent(lore -> map.put(DISPLAY_LORE, lore));
    }

    private RewardOptions readOptions(Map<String, Object> map) {
        return new RewardOptions(chanceOf(map), displayItemOf(map),
                Optional.ofNullable(map.get(DISPLAY_NAME)).map(Object::toString),
                Optional.ofNullable(map.get(DISPLAY_LORE)).map(Object::toString));
    }

    private int chanceOf(Map<String, Object> map) {
        Object chance = map.get(CHANCE);
        if (chance instanceof Number number) {
            return number.intValue();
        }
        return chance == null ? 0 : Integer.parseInt(chance.toString());
    }

    @SuppressWarnings("unchecked")
    private Optional<ItemStack> displayItemOf(Map<String, Object> map) {
        Object item = map.get(DISPLAY_ITEM);
        if (item instanceof Map<?, ?> values) {
            return Optional.ofNullable(icons.deserialize((Map<String, Object>) values));
        }
        return Optional.empty();
    }

    private String text(Map<String, Object> map, String key) {
        return map.get(key).toString();
    }
}
