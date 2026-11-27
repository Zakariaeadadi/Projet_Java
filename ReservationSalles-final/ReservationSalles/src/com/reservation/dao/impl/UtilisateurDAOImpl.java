package com.reservation.dao.impl;

import com.reservation.config.DatabaseConnection;
import com.reservation.dao.UtilisateurDAO;

import com.reservation.model.Utilisateur;

import java.sql.*;

public class UtilisateurDAOImpl implements UtilisateurDAO {
    /** Retourne l'utilisateur si email + hash correspondent, sinon null. */
    @Override
    public Utilisateur authenticate(String email, String hash) throws SQLException {
        String sql = "SELECT id, nom, email, motDePasse, role FROM Utilisateur WHERE email = ? AND motDePasse = ?";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, email);
            ps.setString(2, hash);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return new Utilisateur(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5));
            }
        }
    }
}
