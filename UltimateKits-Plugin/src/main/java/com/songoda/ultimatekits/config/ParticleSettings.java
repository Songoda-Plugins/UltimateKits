package com.songoda.ultimatekits.config;

import com.songoda.core.vortexcore.vinject.annotation.RegisterReloadHook;
import net.vortexdevelopment.vinject.annotation.yaml.Comment;
import net.vortexdevelopment.vinject.annotation.yaml.Key;
import net.vortexdevelopment.vinject.annotation.yaml.YamlConfiguration;
import org.bukkit.Particle;

@RegisterReloadHook
@YamlConfiguration(file = "config.yml", path = "Particles")
public final class ParticleSettings {

    @Key("Type")
    @Comment("Particle spawned above kit blocks that have particles enabled.")
    private Particle type = Particle.WITCH;

    @Key("Amount")
    @Comment("Particles spawned per burst.")
    private int amount = 25;

    public Particle type() {
        return type;
    }

    public int amount() {
        return amount;
    }
}
