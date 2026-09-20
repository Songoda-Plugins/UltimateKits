package com.songoda.ultimatekits.cooldown;

import com.songoda.ultimatekits.api.kit.Kit;

import java.time.Instant;
import java.util.UUID;

public interface CooldownRecorder {

    void record(UUID playerId, Kit kit, Instant when);
}
