package fr.appreservation.model;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalTime;

public final class Reservation implements Serializable {
    private static final long serialVersionUID = 1L;

    private final long id;
    private final long idUtilisateur;
    private final String nomUtilisateur;
    private final long idSalle;
    private final String nomSalle;
    private final LocalDate date;
    private final LocalTime heureDebut;
    private final LocalTime heureFin;
    private final String motif;
    private final String statut;

    public Reservation(long id, long idUtilisateur, String nomUtilisateur, long idSalle, String nomSalle,
                       LocalDate date, LocalTime heureDebut, LocalTime heureFin, String motif, String statut) {
        this.id = id;
        this.idUtilisateur = idUtilisateur;
        this.nomUtilisateur = nomUtilisateur;
        this.idSalle = idSalle;
        this.nomSalle = nomSalle;
        this.date = date;
        this.heureDebut = heureDebut;
        this.heureFin = heureFin;
        this.motif = motif;
        this.statut = statut;
    }

    public long getId() { return id; }
    public long getIdUtilisateur() { return idUtilisateur; }
    public String getNomUtilisateur() { return nomUtilisateur; }
    public long getIdSalle() { return idSalle; }
    public String getNomSalle() { return nomSalle; }
    public LocalDate getDate() { return date; }
    public LocalTime getHeureDebut() { return heureDebut; }
    public LocalTime getHeureFin() { return heureFin; }
    public String getMotif() { return motif; }
    public String getStatut() { return statut; }
}
