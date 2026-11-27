package com.reservation.dao;

import com.reservation.model.Salle;

import java.sql.SQLException;
import java.util.List;

/** Contrat CRUD pour les salles. */
public interface SalleDAO {
    List<Salle> findAll() throws SQLException;

    void create(Salle salle) throws SQLException;

    void update(Salle salle) throws SQLException;

    void delete(int id) throws SQLException;
}
