package com.songoda.ultimatekits;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The shipped language file has to agree with what a click actually does. The legacy key lore told
 * players to right-click a key, which opens the preview and never spends it, so the instruction
 * printed on the item was the one thing guaranteed not to work. Design 7 row 6.
 */
class LangClickInstructionsTest {

    private static YamlConfiguration lang;

    @BeforeAll
    static void readShippedLanguageFile() throws Exception {
        try (InputStream stream = LangClickInstructionsTest.class.getResourceAsStream("/lang.yml")) {
            assertThat(stream).as("lang.yml on the classpath").isNotNull();
            lang = YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
        }
    }

    /**
     * {@code KitBlockInteraction.leftClick} is the only path to {@code REDEEM_KEY}.
     */
    @Test
    void theKeyLoreSaysLeftClickBecauseThatIsWhatRedeemsIt() {
        assertThat(lines("Items.Key.Lore")).anyMatch(line -> line.contains("Left-Click"));
        assertThat(lines("Items.Key.Lore")).noneMatch(line -> line.contains("Right-Click"));
        assertThat(lines("Items.Key.Any Lore")).anyMatch(line -> line.contains("Left-Click"));
        assertThat(lines("Items.Key.Any Lore")).noneMatch(line -> line.contains("Right-Click"));
        assertThat(lang.getString("Hologram.Key")).contains("Left-Click");
    }

    /**
     * {@code CrateListener} opens on a right click and previews on a left one.
     */
    @Test
    void theCrateLoreSaysRightClickBecauseThatIsWhatOpensIt() {
        assertThat(lines("Items.Crate.Lore")).anyMatch(line -> line.contains("Right-Click"));
        assertThat(lines("Items.Crate.Lore")).noneMatch(line -> line.contains("Left-Click"));
    }

    /**
     * A wildcard key has no kit to name, so its lines must not read "a Any kit".
     */
    @Test
    void noMessageGluesAnArticleOntoTheWildcardKeysKitName() {
        assertThat(lines("Items.Key.Any Lore")).noneMatch(line -> line.contains("<kit>"));
        assertThat(lang.getString("General.Any Key Received")).doesNotContain("<kit>");
    }

    private static List<String> lines(String key) {
        List<String> lines = lang.getStringList(key);
        assertThat(lines).as(key).isNotEmpty();
        return lines;
    }
}
