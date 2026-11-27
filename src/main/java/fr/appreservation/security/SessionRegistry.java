package fr.appreservation.security;

import fr.appreservation.model.Session;
import fr.appreservation.model.User;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class SessionRegistry {
    private static final long SESSION_LIFETIME_MILLIS = 8 * 60 * 60 * 1000L;
    private final ConcurrentMap<String, Session> sessions = new ConcurrentHashMap<>();

    public Session create(User user) {
        long expiry = System.currentTimeMillis() + SESSION_LIFETIME_MILLIS;
        Session session = new Session(UUID.randomUUID().toString(), user, expiry);
        sessions.put(session.getToken(), session);
        return session;
    }

    public User findUser(String token) {
        if (token == null) return null;
        Session session = sessions.get(token);
        if (session == null) return null;
        if (session.getExpiresAtMillis() <= System.currentTimeMillis()) {
            sessions.remove(token, session);
            return null;
        }
        return session.getUser();
    }
}
