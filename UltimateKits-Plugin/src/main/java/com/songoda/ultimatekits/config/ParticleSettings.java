package com.songoda.ultimatekits.config;

import com.songoda.core.vinject.annotation.RegisterReloadHook;
import net.vortexdevelopment.vinject.annotation.yaml.Comment;
import net.vortexdevelopment.vinject.annotation.yaml.Key;
import net.vortexdevelopment.vinject.annotation.yaml.YamlConfiguration;
import org.bukkit.Particle;

@RegisterReloadHook
@YamlConfiguration(file = "config.yml", path = "Particles")
public final class ParticleSettings {

    @Key("Type")
    @Comment("Particle spawned above kit blocks that have particles enabled.")
    private Particle type = witch();

    @Key("Amount")
    @Comment("Particles spawned per burst.")
    private int amount = 25;

    public Particle type() {
        return type;
    }

    public int amount() {
        return amount;
    }

    private static Particle witch() {
        try {
            return Particle.valueOf("WITCH");
        } catch (IllegalArgumentException renamedIn1_20_5) {
            return Particle.valueOf("SPELL_WITCH");
        }
    }
}
