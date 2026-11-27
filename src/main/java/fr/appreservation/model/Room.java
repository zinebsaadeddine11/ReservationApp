package fr.appreservation.model;

import java.io.Serializable;

public final class Room implements Serializable {
    private static final long serialVersionUID = 1L;

    private final long id;
    private final String nom;
    private final String type;
    private final int capacite;
    private final boolean disponible;

    public Room(long id, String nom, String type, int capacite, boolean disponible) {
        this.id = id;
        this.nom = nom;
        this.type = type;
        this.capacite = capacite;
        this.disponible = disponible;
    }

    public long getId() { return id; }
    public String getNom() { return nom; }
    public String getType() { return type; }
    public int getCapacite() { return capacite; }
    public boolean isDisponible() { return disponible; }

    @Override
    public String toString() { return nom + " (" + capacite + " places)"; }
}
