package fr.appreservation.model;

import java.io.Serializable;

public final class Session implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String token;
    private final User user;
    private final long expiresAtMillis;

    public Session(String token, User user, long expiresAtMillis) {
        this.token = token;
        this.user = user;
        this.expiresAtMillis = expiresAtMillis;
    }

    public String getToken() { return token; }
    public User getUser() { return user; }
    public long getExpiresAtMillis() { return expiresAtMillis; }
}
