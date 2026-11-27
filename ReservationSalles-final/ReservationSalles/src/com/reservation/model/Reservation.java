package com.reservation.model;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalTime;

public class Reservation implements Serializable {
    private static final long serialVersionUID = 1L;
    private int id, idUtilisateur, idSalle;
    private LocalDate date;
    private LocalTime heureDebut, heureFin;
    private String motif, statut;
    private String nomSalle, nomUtilisateur;   // remplis par la jointure SQL

    public Reservation(int id, int idUtilisateur, int idSalle, LocalDate date,
                       LocalTime heureDebut, LocalTime heureFin, String motif, String statut) {
        this.id = id; this.idUtilisateur = idUtilisateur; this.idSalle = idSalle; this.date = date;
        this.heureDebut = heureDebut; this.heureFin = heureFin; this.motif = motif; this.statut = statut;
    }
    public int getId() { return id; }
    public int getIdUtilisateur() { return idUtilisateur; }
    public int getIdSalle() { return idSalle; }
    public LocalDate getDate() { return date; }
    public LocalTime getHeureDebut() { return heureDebut; }
    public LocalTime getHeureFin() { return heureFin; }
    public String getMotif() { return motif; }
    public String getStatut() { return statut; }
    public String getNomSalle() { return nomSalle; }
    public String getNomUtilisateur() { return nomUtilisateur; }
    public void setNoms(String salle, String utilisateur) { this.nomSalle = salle; this.nomUtilisateur = utilisateur; }
}
