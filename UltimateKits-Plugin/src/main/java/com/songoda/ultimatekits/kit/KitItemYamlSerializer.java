package com.songoda.ultimatekits.kit;

import com.songoda.ultimatekits.api.kit.KitItem;
import net.vortexdevelopment.vinject.annotation.yaml.YamlSerializer;
import net.vortexdevelopment.vinject.config.serializer.YamlSerializerBase;
import net.vortexdevelopment.vinject.config.serializer.YamlSerializerRegistry;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.Objects;

@YamlSerializer
public final class KitItemYamlSerializer implements YamlSerializerBase<KitItem> {

    private final ItemCodec codec = new PaperItemCodec();

    @Override
    public Class<KitItem> getTargetType() {
        return KitItem.class;
    }

    @Override
    public Map<String, Object> serialize(KitItem reward) {
        return serializer().serialize(reward);
    }

    @Override
    public KitItem deserialize(Map<String, Object> map) {
        return serializer().deserialize(map);
    }

    private KitItemSerializer serializer() {
        // VInject registers all serializers before mapping YAML, without defining registration order.
        YamlSerializerBase<ItemStack> icons = Objects.requireNonNull(YamlSerializerRegistry.getSerializer(ItemStack.class),
                "SongodaCore's ItemStack YAML serializer is not registered");
        return new KitItemSerializer(codec, icons);
    }
}
