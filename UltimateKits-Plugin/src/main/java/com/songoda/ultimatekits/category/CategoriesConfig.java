package com.songoda.ultimatekits.category;

import com.songoda.core.vortexcore.vinject.annotation.RegisterReloadHook;
import net.vortexdevelopment.vinject.annotation.yaml.Comment;
import net.vortexdevelopment.vinject.annotation.yaml.Key;
import net.vortexdevelopment.vinject.annotation.yaml.YamlConfiguration;
import net.vortexdevelopment.vinject.di.ConfigurationContainer;

import java.util.LinkedHashMap;
import java.util.Map;

@RegisterReloadHook
@YamlConfiguration(file = "categories.yml", path = "")
public final class CategoriesConfig {

    @Key("Categories")
    @Comment({"Kit categories, keyed by their identifier.",
            "A kit joins a category through its General Options in the kit editor."})
    private final Map<String, CategoryDefinition> categories = new LinkedHashMap<>();

    public Map<String, CategoryDefinition> categories() {
        return categories;
    }

    public void save() {
        ConfigurationContainer.getInstance().saveConfig(CategoriesConfig.class);
    }
}
