package com.songoda.ultimatekits.command;

import com.songoda.ultimatekits.api.kit.Kit;

public final class Permissions {

    public static final String ADMIN = "ultimatekits.admin";

    private Permissions() {
    }

    public static String claim(Kit kit) {
        return "ultimatekits.claim." + kit.key();
    }

    public static String buy(Kit kit) {
        return "ultimatekits.buy." + kit.key();
    }

    public static String preview(Kit kit) {
        return "ultimatekits.preview." + kit.key();
    }
}
