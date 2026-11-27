package com.reservation.client;

import com.reservation.common.Action;
import com.reservation.config.AppConfig;
import com.reservation.common.Request;
import com.reservation.common.Response;
import com.reservation.util.FileManager;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.net.InetSocketAddress;
import java.net.Socket;

public class ReservationClient implements AutoCloseable {
    private final String host;
    private final int port;
    private Socket socket;
    private ObjectOutputStream out;
    private ObjectInputStream in;
    private String[] credentials;   // pour se ré-authentifier après une reconnexion

    /** Hôte et port lus dans config.properties. */
    public ReservationClient() { this(AppConfig.get("server.host"), AppConfig.getInt("server.port")); }

    public ReservationClient(String host, int port) { this.host = host; this.port = port; }

    public synchronized void connect() throws IOException {
        closeQuietly();
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress(host, port), 3000);
            s.setSoTimeout(15000);
            ObjectOutputStream o = new ObjectOutputStream(s.getOutputStream());
            o.flush();
            ObjectInputStream i = new ObjectInputStream(s.getInputStream());
            // les champs ne sont affectés qu'une fois la connexion complètement établie
            socket = s;
            out = o;
            in = i;
        } catch (IOException e) {
            try { s.close(); } catch (IOException ignored) { }
            socket = null;
            out = null;
            in = null;
            throw e;
        }
    }

    /** Envoie une requête, retourne les données, lève ApiException en cas d'échec. */
    public synchronized Object execute(Action action, Serializable payload) throws ApiException {
        if (action == Action.LOGIN) credentials = (String[]) payload;
        try {
            return exchange(action, payload);
        } catch (IOException first) {
            // perte de connexion : une tentative de reconnexion automatique
            try {
                connect();
                if (credentials != null && action != Action.LOGIN) exchange(Action.LOGIN, credentials);
                return exchange(action, payload);
            } catch (IOException second) {
                FileManager.log("CLIENT " + action, "ECHEC: connexion perdue (" + second.getMessage() + ")");
                throw new ApiException("Connexion au serveur perdue. Vérifiez que le serveur est démarré.", second);
            }
        }
    }

    private Object exchange(Action action, Serializable payload) throws IOException, ApiException {
        if (socket == null || socket.isClosed() || out == null || in == null) throw new IOException("Non connecté");
        try {
            out.writeObject(new Request(action, payload));
            out.flush();
            out.reset();
            Response r = (Response) in.readObject();
            FileManager.log("CLIENT " + action, r.isSuccess() ? "OK" : "ECHEC: " + r.getMessage());
            if (!r.isSuccess()) throw new ApiException(r.getMessage());
            return r.getData();
        } catch (ClassNotFoundException e) {
            throw new IOException(e);
        }
    }

    private void closeQuietly() {
        try { if (socket != null) socket.close(); } catch (IOException ignored) { }
        socket = null;
        out = null;
        in = null;
    }

    @Override public synchronized void close() { closeQuietly(); }
}
