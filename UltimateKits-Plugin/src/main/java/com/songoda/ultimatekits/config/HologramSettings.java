package com.songoda.ultimatekits.config;

import com.songoda.core.vortexcore.vinject.annotation.RegisterReloadHook;
import net.vortexdevelopment.vinject.annotation.yaml.Comment;
import net.vortexdevelopment.vinject.annotation.yaml.Key;
import net.vortexdevelopment.vinject.annotation.yaml.YamlConfiguration;

import java.util.List;
import java.util.Objects;

@RegisterReloadHook
@YamlConfiguration(file = "config.yml", path = "Hologram")
public final class HologramSettings {

    @Key("Lines")
    @Comment({"Lines shown above a kit block, top to bottom.",
            "<title> is the kit title, <action> the claim, key or buy line for the block type,",
            "<preview> the preview hint. Any other text is shown as written."})
    private List<String> lines = List.of("<title>", "<action>", "<preview>");

    public List<String> lines() {
        return lines == null ? List.of() : lines.stream().filter(Objects::nonNull).toList();
    }
}
