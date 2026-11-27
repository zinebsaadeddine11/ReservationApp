package fr.appreservation.model;

import java.io.Serializable;

public final class User implements Serializable {
    private static final long serialVersionUID = 1L;

    private final long id;
    private final String nom;
    private final String email;
    private final String role;

    public User(long id, String nom, String email, String role) {
        this.id = id;
        this.nom = nom;
        this.email = email;
        this.role = role;
    }

    public long getId() { return id; }
    public String getNom() { return nom; }
    public String getEmail() { return email; }
    public String getRole() { return role; }
    public boolean isAdmin() { return "ADMIN".equals(role); }
}
