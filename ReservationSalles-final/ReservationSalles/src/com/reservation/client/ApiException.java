package com.reservation.client;

/** Erreur renvoyée par le serveur ou perte de connexion. */
public class ApiException extends Exception {
    public ApiException(String message) { super(message); }
    public ApiException(String message, Throwable cause) { super(message, cause); }
}
