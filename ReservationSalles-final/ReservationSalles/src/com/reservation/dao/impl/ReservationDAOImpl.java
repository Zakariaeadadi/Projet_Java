package com.reservation.dao.impl;

import com.reservation.config.DatabaseConnection;
import com.reservation.dao.ReservationDAO;

import com.reservation.common.Query;
import com.reservation.model.Reservation;

import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;

public class ReservationDAOImpl implements ReservationDAO {
    /**
     * Verrou global : rend atomique la séquence "vérifier le conflit + écrire".
     * Garantit qu'un seul client obtient un créneau si deux demandes se chevauchent.
     */
    private static final Object LOCK = new Object();

    private static final String SELECT =
            "SELECT r.id, r.idUtilisateur, r.idSalle, r.date, r.heureDebut, r.heureFin, r.motif, r.statut, " +
            "s.nom AS nomSalle, u.nom AS nomUtilisateur " +
            "FROM Reservation r JOIN Salle s ON s.id = r.idSalle JOIN Utilisateur u ON u.id = r.idUtilisateur ";

    @Override
    public ArrayList<Reservation> findAll(Query q) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE 1=1 ");
        if (q.userId != null) sql.append("AND r.idUtilisateur = ? ");
        if (!q.keyword.isEmpty())
            sql.append("AND (r.motif LIKE ? OR s.nom LIKE ? OR u.nom LIKE ? OR CAST(r.date AS CHAR) LIKE ?) ");
        sql.append("ORDER BY r.date DESC, r.heureDebut");
        ArrayList<Reservation> list = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            int i = 1;
            if (q.userId != null) ps.setInt(i++, q.userId);
            if (!q.keyword.isEmpty()) {
                String k = "%" + q.keyword + "%";
                for (int j = 0; j < 4; j++) ps.setString(i++, k);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Reservation r = new Reservation(rs.getInt("id"), rs.getInt("idUtilisateur"), rs.getInt("idSalle"),
                            rs.getDate("date").toLocalDate(), rs.getTime("heureDebut").toLocalTime(),
                            rs.getTime("heureFin").toLocalTime(), rs.getString("motif"), rs.getString("statut"));
                    r.setNoms(rs.getString("nomSalle"), rs.getString("nomUtilisateur"));
                    list.add(r);
                }
            }
        }
        return list;
    }

    @Override
    public void create(Reservation r) throws SQLException {
        synchronized (LOCK) {
            try (Connection c = DatabaseConnection.getConnection()) {
                verify(c, r, 0);
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO Reservation (idUtilisateur,idSalle,date,heureDebut,heureFin,motif,statut) VALUES (?,?,?,?,?,?,?)")) {
                    fill(ps, r);
                    ps.executeUpdate();
                }
            }
        }
    }

    @Override
    public void update(Reservation r) throws SQLException {
        synchronized (LOCK) {
            try (Connection c = DatabaseConnection.getConnection()) {
                verify(c, r, r.getId());
                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE Reservation SET idUtilisateur=?, idSalle=?, date=?, heureDebut=?, heureFin=?, motif=?, statut=? WHERE id=?")) {
                    fill(ps, r);
                    ps.setInt(8, r.getId());
                    if (ps.executeUpdate() == 0) throw new IllegalStateException("Réservation introuvable.");
                }
            }
        }
    }

    @Override
    public void cancel(int id) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("UPDATE Reservation SET statut='ANNULEE' WHERE id=?")) {
            ps.setInt(1, id);
            if (ps.executeUpdate() == 0) throw new IllegalStateException("Réservation introuvable.");
        }
    }

    @Override
    public void delete(int id) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM Reservation WHERE id=?")) {
            ps.setInt(1, id);
            if (ps.executeUpdate() == 0) throw new IllegalStateException("Réservation introuvable.");
        }
    }

    @Override
    public LinkedHashMap<String, Integer> stats() throws SQLException {
        LinkedHashMap<String, Integer> m = new LinkedHashMap<>();
        try (Connection c = DatabaseConnection.getConnection(); Statement st = c.createStatement()) {
            try (ResultSet rs = st.executeQuery(
                    "SELECT COUNT(*), COALESCE(SUM(statut='CONFIRMEE'),0), COALESCE(SUM(statut='ANNULEE'),0) FROM Reservation")) {
                rs.next();
                m.put("Réservations (total)", rs.getInt(1));
                m.put("Confirmées", rs.getInt(2));
                m.put("Annulées", rs.getInt(3));
            }
            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM Salle")) { rs.next(); m.put("Salles", rs.getInt(1)); }
            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM Utilisateur")) { rs.next(); m.put("Utilisateurs", rs.getInt(1)); }
            try (ResultSet rs = st.executeQuery(
                    "SELECT s.nom, COUNT(r.id) FROM Salle s LEFT JOIN Reservation r ON r.idSalle=s.id AND r.statut='CONFIRMEE' " +
                    "GROUP BY s.id, s.nom ORDER BY s.nom")) {
                while (rs.next()) m.put("  • " + rs.getString(1), rs.getInt(2));
            }
        }
        return m;
    }

    // ---- utilitaires privés ----

    private void fill(PreparedStatement ps, Reservation r) throws SQLException {
        ps.setInt(1, r.getIdUtilisateur());
        ps.setInt(2, r.getIdSalle());
        ps.setDate(3, Date.valueOf(r.getDate()));
        ps.setTime(4, Time.valueOf(r.getHeureDebut()));
        ps.setTime(5, Time.valueOf(r.getHeureFin()));
        ps.setString(6, r.getMotif());
        ps.setString(7, r.getStatut());
    }

    /** Valide les règles métier ; lève IllegalStateException avec un message lisible. */
    private void verify(Connection c, Reservation r, int excludeId) throws SQLException {
        if (!r.getHeureFin().isAfter(r.getHeureDebut()))
            throw new IllegalStateException("L'heure de fin doit être après l'heure de début.");
        if ("ANNULEE".equals(r.getStatut())) return;   // une réservation annulée ne bloque rien
        try (PreparedStatement ps = c.prepareStatement("SELECT disponible FROM Salle WHERE id=?")) {
            ps.setInt(1, r.getIdSalle());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new IllegalStateException("Salle inexistante.");
                if (!rs.getBoolean(1)) throw new IllegalStateException("Cette salle n'est pas disponible.");
            }
        }
        String sql = "SELECT COUNT(*) FROM Reservation WHERE idSalle=? AND date=? AND statut<>'ANNULEE' " +
                     "AND id<>? AND heureDebut < ? AND heureFin > ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, r.getIdSalle());
            ps.setDate(2, Date.valueOf(r.getDate()));
            ps.setInt(3, excludeId);
            ps.setTime(4, Time.valueOf(r.getHeureFin()));
            ps.setTime(5, Time.valueOf(r.getHeureDebut()));
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                if (rs.getInt(1) > 0)
                    throw new IllegalStateException("Indisponible : la salle est déjà réservée sur ce créneau.");
            }
        }
    }
}
