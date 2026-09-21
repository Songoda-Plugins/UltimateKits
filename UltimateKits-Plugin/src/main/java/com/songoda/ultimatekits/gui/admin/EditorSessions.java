package com.songoda.ultimatekits.gui.admin;

import net.vortexdevelopment.vinject.annotation.component.Component;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The editors that are open right now, one per admin (design 6.5).
 */
@Component
public final class EditorSessions {

    private final Map<UUID, EditorSession> sessions = new ConcurrentHashMap<>();

    public Optional<EditorSession> get(UUID admin) {
        return Optional.ofNullable(sessions.get(admin));
    }

    public EditorSession start(UUID admin, String kitKey) {
        EditorSession session = new EditorSession(admin, kitKey);
        sessions.put(admin, session);
        return session;
    }

    public void end(UUID admin) {
        sessions.remove(admin);
    }

    public Collection<EditorSession> all() {
        return List.copyOf(sessions.values());
    }
}
