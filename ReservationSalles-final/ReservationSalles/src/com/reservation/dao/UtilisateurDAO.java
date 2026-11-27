package com.reservation.dao;

import com.reservation.model.Utilisateur;

import java.sql.SQLException;

/** Contrat d'accès aux données des utilisateurs. */
public interface UtilisateurDAO {
    /** Retourne l'utilisateur si email + hash correspondent, sinon null. */
    Utilisateur authenticate(String email, String passwordHash) throws SQLException;
}
