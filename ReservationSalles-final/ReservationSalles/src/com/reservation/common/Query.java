package com.reservation.common;

import java.io.Serializable;

/** Critères de consultation / recherche des réservations. */
public class Query implements Serializable {
    private static final long serialVersionUID = 1L;
    public final String keyword;      // "" = tout
    public final Integer userId;      // null = toutes les réservations

    public Query(String keyword, Integer userId) { this.keyword = keyword == null ? "" : keyword; this.userId = userId; }
}
