package com.reservation.common;

import java.io.Serializable;

public class Request implements Serializable {
    private static final long serialVersionUID = 1L;
    private final Action action;
    private final Serializable payload;

    public Request(Action action, Serializable payload) { this.action = action; this.payload = payload; }
    public Action getAction() { return action; }
    public Serializable getPayload() { return payload; }
}
