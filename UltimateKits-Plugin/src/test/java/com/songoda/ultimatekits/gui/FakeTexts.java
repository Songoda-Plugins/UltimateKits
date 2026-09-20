package com.songoda.ultimatekits.gui;

import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Returns the key itself, or a template registered for it, so a test can assert which language
 * key a menu used and which placeholder values it filled in.
 */
public final class FakeTexts implements Texts {

    private final Map<String, String> templates = new HashMap<>();
    private final Map<String, List<String>> lists = new HashMap<>();

    public FakeTexts with(String key, String template) {
        templates.put(key, template);
        return this;
    }

    public FakeTexts withList(String key, List<String> lines) {
        lists.put(key, lines);
        return this;
    }

    @Override
    public String text(String key, MiniMessagePlaceholder... placeholders) {
        return Placeholders.apply(templates.getOrDefault(key, key), placeholders);
    }

    @Override
    public List<String> lines(String key, MiniMessagePlaceholder... placeholders) {
        return lists.getOrDefault(key, List.of(key)).stream()
                .map(line -> Placeholders.apply(line, placeholders))
                .toList();
    }

    @Override
    public String time(long seconds) {
        return seconds + "s";
    }
}
