package com.reservation.server;

import com.reservation.common.Action;
import com.reservation.common.Query;
import com.reservation.dao.ReservationDAO;
import com.reservation.dao.SalleDAO;
import com.reservation.dao.UtilisateurDAO;
import com.reservation.dao.impl.ReservationDAOImpl;
import com.reservation.dao.impl.SalleDAOImpl;
import com.reservation.dao.impl.UtilisateurDAOImpl;
import com.reservation.common.Request;
import com.reservation.common.Response;
import com.reservation.model.Reservation;
import com.reservation.model.Salle;
import com.reservation.model.Utilisateur;
import com.reservation.util.FileManager;
import com.reservation.util.Hash;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.net.Socket;
import java.util.ArrayList;
import java.util.LinkedHashMap;

/** Un thread par client connecté. */
public class ClientHandler implements Runnable {
    private final Socket socket;
    private final UtilisateurDAO userDao = new UtilisateurDAOImpl();
    private final SalleDAO salleDao = new SalleDAOImpl();
    private final ReservationDAO resDao = new ReservationDAOImpl();
    private Utilisateur current;   // utilisateur authentifié sur cette connexion

    public ClientHandler(Socket socket) { this.socket = socket; }

    @Override
    public void run() {
        String who = socket.getRemoteSocketAddress().toString();
        try (Socket s = socket;
             ObjectOutputStream out = new ObjectOutputStream(s.getOutputStream());
             ObjectInputStream in = new ObjectInputStream(s.getInputStream())) {
            out.flush();
            while (true) {
                Request req = (Request) in.readObject();
                Response resp = handle(req);
                FileManager.log("SERVER " + who + " " + req.getAction(), resp.isSuccess() ? "OK" : "ECHEC: " + resp.getMessage());
                out.writeObject(resp);
                out.flush();
                out.reset();
            }
        } catch (java.io.EOFException | java.net.SocketException e) {
            // client déconnecté
        } catch (IOException | ClassNotFoundException e) {
            FileManager.log("SERVER " + who, "ERREUR: " + e.getMessage());
        } finally {
            ReservationServer.clientDisconnected(who);
        }
    }

    private Response handle(Request req) {
        try {
            if (req.getAction() == Action.LOGIN) {
                String[] cred = (String[]) req.getPayload();
                Utilisateur u = userDao.authenticate(cred[0], Hash.sha256(cred[1]));
                if (u == null) return Response.error("Email ou mot de passe incorrect.");
                current = u;
                return Response.ok(u);
            }
            if (current == null) return Response.error("Non authentifié.");

            switch (req.getAction()) {
                case LIST_SALLES:
                    return Response.ok(new ArrayList<>(salleDao.findAll()));
                case ADD_SALLE:    requireAdmin(); salleDao.create((Salle) req.getPayload());   return Response.ok(null);
                case UPDATE_SALLE: requireAdmin(); salleDao.update((Salle) req.getPayload());   return Response.ok(null);
                case DELETE_SALLE: requireAdmin(); salleDao.delete((Integer) req.getPayload());  return Response.ok(null);

                case LIST_RESERVATIONS: {
                    Query q = (Query) req.getPayload();
                    // un simple utilisateur ne voit que ses propres réservations
                    if (!current.isAdmin()) q = new Query(q.keyword, current.getId());
                    return Response.ok(new ArrayList<>(resDao.findAll(q)));
                }
                case ADD_RESERVATION: {
                    Reservation r = (Reservation) req.getPayload();
                    if (!current.isAdmin() && r.getIdUtilisateur() != current.getId())
                        return Response.error("Vous ne pouvez réserver que pour vous-même.");
                    resDao.create(r);
                    return Response.ok(null);
                }
                case UPDATE_RESERVATION: {
                    Reservation r = (Reservation) req.getPayload();
                    if (!current.isAdmin() && r.getIdUtilisateur() != current.getId())
                        return Response.error("Accès refusé.");
                    resDao.update(r);
                    return Response.ok(null);
                }
                case CANCEL_RESERVATION: resDao.cancel((Integer) req.getPayload());  return Response.ok(null);
                case DELETE_RESERVATION: requireAdmin(); resDao.delete((Integer) req.getPayload()); return Response.ok(null);
                case STATS:
                    return Response.ok(new LinkedHashMap<>(resDao.stats()));
                default:
                    return Response.error("Action inconnue.");
            }
        } catch (SecurityException | IllegalStateException e) {
            return Response.error(e.getMessage());
        } catch (Exception e) {
            return Response.error("Erreur serveur : " + e.getMessage());
        }
    }

    private void requireAdmin() {
        if (current == null || !current.isAdmin()) throw new SecurityException("Réservé à l'administrateur.");
    }
}
