package com.reservation.server;

import com.reservation.config.AppConfig;
import com.reservation.util.FileManager;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.atomic.AtomicInteger;

/** Point d'entrée du serveur TCP ; le port est lu dans config.properties (server.port). */
public class ReservationServer {
    private static final AtomicInteger CONNECTED = new AtomicInteger();

    public static void main(String[] args) throws IOException {
        int port = AppConfig.getInt("server.port");
        try (ServerSocket server = new ServerSocket(port)) {
            System.out.println("Serveur démarré sur le port " + port);
            FileManager.log("SERVER", "Démarrage sur le port " + port);
            while (true) {
                Socket client = server.accept();
                int n = CONNECTED.incrementAndGet();
                System.out.println("Client connecté : " + client.getRemoteSocketAddress() + " (" + n + " actifs)");
                new Thread(new ClientHandler(client), "client-" + n).start();
            }
        }
    }

    static void clientDisconnected(String who) {
        System.out.println("Client déconnecté : " + who + " (" + CONNECTED.decrementAndGet() + " actifs)");
    }
}
