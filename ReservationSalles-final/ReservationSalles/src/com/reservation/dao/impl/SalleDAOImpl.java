package com.reservation.dao.impl;

import com.reservation.config.DatabaseConnection;
import com.reservation.dao.SalleDAO;

import com.reservation.model.Salle;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class SalleDAOImpl implements SalleDAO {
    @Override
    public ArrayList<Salle> findAll() throws SQLException {
        ArrayList<Salle> list = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, nom, type, capacite, disponible FROM Salle ORDER BY nom")) {
            while (rs.next())
                list.add(new Salle(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getInt(4), rs.getBoolean(5)));
        }
        return list;
    }

    @Override
    public void create(Salle s) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("INSERT INTO Salle (nom, type, capacite, disponible) VALUES (?,?,?,?)")) {
            ps.setString(1, s.getNom()); ps.setString(2, s.getType());
            ps.setInt(3, s.getCapacite()); ps.setBoolean(4, s.isDisponible());
            ps.executeUpdate();
        }
    }

    @Override
    public void update(Salle s) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("UPDATE Salle SET nom=?, type=?, capacite=?, disponible=? WHERE id=?")) {
            ps.setString(1, s.getNom()); ps.setString(2, s.getType());
            ps.setInt(3, s.getCapacite()); ps.setBoolean(4, s.isDisponible()); ps.setInt(5, s.getId());
            if (ps.executeUpdate() == 0) throw new IllegalStateException("Salle introuvable.");
        }
    }

    @Override
    public void delete(int id) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM Salle WHERE id=?")) {
            ps.setInt(1, id);
            if (ps.executeUpdate() == 0) throw new IllegalStateException("Salle introuvable.");
        }
    }
}
