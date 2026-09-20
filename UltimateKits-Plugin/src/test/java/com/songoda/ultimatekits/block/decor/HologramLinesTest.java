package com.songoda.ultimatekits.block.decor;

import com.songoda.ultimatekits.api.block.KitBlockType;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import com.songoda.ultimatekits.economy.Economy;
import com.songoda.ultimatekits.economy.NoEconomy;
import com.songoda.ultimatekits.gui.FakeTexts;
import com.songoda.ultimatekits.kit.KitDefinition;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HologramLinesTest {

    private static final List<String> LAYOUT = List.of("<title>", "<action>", "<preview>");

    private final Economy economy = new NoEconomy(dollars());
    private final FakeTexts texts = new FakeTexts()
            .with("Hologram.Title", "title <kit>")
            .with("Hologram.Claim", "claim")
            .with("Hologram.Key", "key")
            .with("Hologram.Buy", "buy for <price>")
            .with("Hologram.Link", "link")
            .with("Hologram.Preview Any Click", "click to preview")
            .with("Hologram.Preview Right Click", "right click to preview");

    @Test
    void aCrateBlockAsksForAKey() {
        assertThat(compose(LAYOUT, kit("tools"), KitBlockType.CRATE))
                .containsExactly("title Tools", "key", "right click to preview");
    }

    @Test
    void aClaimBlockOnALinkKitPointsAtTheLink() {
        KitDefinition kit = kit("tools");
        kit.setLink("https://example.test/tools");

        assertThat(compose(LAYOUT, kit, KitBlockType.CLAIM))
                .containsExactly("title Tools", "link", "right click to preview");
    }

    @Test
    void aClaimBlockOnAPricedKitShowsThePriceWithoutTrippingOverTheCurrencySymbol() {
        KitDefinition kit = kit("tools");
        kit.setPrice(new BigDecimal("250"));

        assertThat(compose(LAYOUT, kit, KitBlockType.CLAIM))
                .containsExactly("title Tools", "buy for $250", "right click to preview");
    }

    @Test
    void aFreeClaimBlockInvitesTheClaimAndStillSendsThePreviewToTheOtherButton() {
        assertThat(compose(LAYOUT, kit("tools"), KitBlockType.CLAIM))
                .containsExactly("title Tools", "claim", "right click to preview");
    }

    @Test
    void onlyAPreviewBlockSaysThatAnyClickPreviews() {
        assertThat(compose(List.of("<preview>"), kit("tools"), KitBlockType.PREVIEW))
                .containsExactly("click to preview");
        assertThat(compose(List.of("<preview>"), kit("tools"), KitBlockType.CRATE))
                .containsExactly("right click to preview");
    }

    @Test
    void aPreviewBlockHasNoActionLineSoTheLineIsDropped() {
        assertThat(compose(LAYOUT, kit("tools"), KitBlockType.PREVIEW))
                .containsExactly("title Tools", "click to preview");
    }

    @Test
    void textTheAdminWroteIsKeptVerbatim() {
        assertThat(compose(List.of("<gold>Welcome!", "<title>", "-- <action> --"), kit("tools"), KitBlockType.CRATE))
                .containsExactly("<gold>Welcome!", "title Tools", "-- key --");
    }

    private List<String> compose(List<String> layout, KitDefinition kit, KitBlockType type) {
        return HologramLines.compose(layout, kit, type, texts, economy);
    }

    private static KitDefinition kit(String key) {
        KitDefinition kit = new KitDefinition(key);
        kit.setTitle("Tools");
        return kit;
    }

    private static GeneralSettingsView dollars() {
        GeneralSettingsView settings = mock(GeneralSettingsView.class);
        when(settings.currencySymbol()).thenReturn("$");
        return settings;
    }
}
