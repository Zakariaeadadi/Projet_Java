package com.reservation.dao;

import com.reservation.common.Query;
import com.reservation.model.Reservation;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/** Contrat CRUD + règles métier pour les réservations. */
public interface ReservationDAO {
    List<Reservation> findAll(Query query) throws SQLException;

    /** @throws IllegalStateException si la salle est indisponible ou si le créneau est en conflit */
    void create(Reservation reservation) throws SQLException;

    void update(Reservation reservation) throws SQLException;

    void cancel(int id) throws SQLException;

    void delete(int id) throws SQLException;

    Map<String, Integer> stats() throws SQLException;
}
