package com.songoda.ultimatekits.gui;

import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.core.vortexcore.text.lang.Lang;
import com.songoda.core.vortexcore.utils.TimeUtils;

import java.util.List;

public final class LangTexts implements Texts {

    @Override
    public String text(String key, MiniMessagePlaceholder... placeholders) {
        return Placeholders.apply(Lang.getString(key), placeholders);
    }

    @Override
    public List<String> lines(String key, MiniMessagePlaceholder... placeholders) {
        return Lang.getList(key).stream().map(line -> Placeholders.apply(line, placeholders)).toList();
    }

    @Override
    public String time(long seconds) {
        return TimeUtils.secondsToTime(seconds);
    }
}
