package com.reservation.common;

import java.io.Serializable;

public class Response implements Serializable {
    private static final long serialVersionUID = 1L;
    private final boolean success;
    private final String message;
    private final Serializable data;

    public Response(boolean success, String message, Serializable data) {
        this.success = success; this.message = message; this.data = data;
    }
    public static Response ok(Serializable data) { return new Response(true, "OK", data); }
    public static Response error(String msg) { return new Response(false, msg, null); }
    public boolean isSuccess() { return success; }
    public String getMessage() { return message; }
    public Serializable getData() { return data; }
}
