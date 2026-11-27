package com.reservation.test;

import com.reservation.client.ApiException;
import com.reservation.client.ReservationClient;
import com.reservation.common.Action;
import com.reservation.common.Query;
import com.reservation.model.Reservation;
import com.reservation.model.Salle;
import com.reservation.model.Utilisateur;
import com.reservation.util.FileManager;

import java.io.File;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Tests (sans JUnit). Lancer le serveur + MySQL d'abord, puis : java -cp ... com.reservation.test.Tests
 * Option "offline" : ne lance que les tests de fichiers.
 */
public class Tests {
    static int pass = 0, fail = 0;

    static void check(String name, boolean ok) {
        System.out.println((ok ? "[PASS] " : "[FAIL] ") + name);
        if (ok) pass++; else fail++;
    }

    static ReservationClient login(String email, String pw) throws Exception {
        ReservationClient c = new ReservationClient();
        c.connect();
        c.execute(Action.LOGIN, new String[]{email, pw});
        return c;
    }

    public static void main(String[] args) throws Exception {
        testFiles();
        if (args.length == 0 || !args[0].equals("offline")) {
            testAuth();
            testCrud();
            testMultiClients();
            testConcurrentBooking();
            testConnectionLost();
        }
        System.out.println("\nRésultat : " + pass + " réussi(s), " + fail + " échoué(s)");
        System.exit(fail == 0 ? 0 : 1);
    }

    // 1. Authentification
    static void testAuth() throws Exception {
        try (ReservationClient c = login("admin@ecole.ma", "admin123")) { check("Authentification valide", true); }
        try {
            login("admin@ecole.ma", "mauvais");
            check("Authentification invalide refusée", false);
        } catch (ApiException e) { check("Authentification invalide refusée", true); }
    }

    // 2. CRUD
    @SuppressWarnings("unchecked")
    static void testCrud() throws Exception {
        try (ReservationClient c = login("admin@ecole.ma", "admin123")) {
            c.execute(Action.ADD_SALLE, new Salle(0, "TEST-" + System.nanoTime(), "Test", 10, true));
            List<Salle> salles = (List<Salle>) c.execute(Action.LIST_SALLES, null);
            Salle s = salles.stream().filter(x -> x.getNom().startsWith("TEST-")).findFirst().orElse(null);
            check("CRUD salle : ajout + lecture", s != null);

            Reservation r = new Reservation(0, 1, s.getId(), LocalDate.now().plusDays(30),
                    LocalTime.of(8, 0), LocalTime.of(9, 0), "test crud", "CONFIRMEE");
            c.execute(Action.ADD_RESERVATION, r);
            List<Reservation> l = (List<Reservation>) c.execute(Action.LIST_RESERVATIONS, new Query("test crud", null));
            check("CRUD réservation : ajout + recherche", !l.isEmpty());

            Reservation found = l.get(0);
            c.execute(Action.UPDATE_RESERVATION, new Reservation(found.getId(), 1, s.getId(), found.getDate(),
                    LocalTime.of(8, 0), LocalTime.of(9, 30), "test crud modif", "CONFIRMEE"));
            l = (List<Reservation>) c.execute(Action.LIST_RESERVATIONS, new Query("modif", null));
            check("CRUD réservation : modification", !l.isEmpty() && l.get(0).getHeureFin().equals(LocalTime.of(9, 30)));

            c.execute(Action.CANCEL_RESERVATION, found.getId());
            l = (List<Reservation>) c.execute(Action.LIST_RESERVATIONS, new Query("modif", null));
            check("Annulation", "ANNULEE".equals(l.get(0).getStatut()));

            c.execute(Action.DELETE_RESERVATION, found.getId());
            c.execute(Action.DELETE_SALLE, s.getId());
            check("CRUD : suppression", true);
        }
    }

    // 3. Au moins trois clients simultanés
    static void testMultiClients() throws Exception {
        List<ReservationClient> clients = new ArrayList<>();
        try {
            for (int i = 0; i < 3; i++) clients.add(login("sara@ecole.ma", "user123"));
            ExecutorService ex = Executors.newFixedThreadPool(3);
            List<Future<Object>> fs = new ArrayList<>();
            for (ReservationClient c : clients) fs.add(ex.submit(() -> c.execute(Action.LIST_SALLES, null)));
            boolean ok = true;
            for (Future<Object> f : fs) ok &= f.get(10, TimeUnit.SECONDS) != null;
            ex.shutdown();
            check("3 clients connectés simultanément", ok);
        } finally { for (ReservationClient c : clients) c.close(); }
    }

    // 4. Réservations concurrentes sur le même créneau : un seul gagnant
    @SuppressWarnings("unchecked")
    static void testConcurrentBooking() throws Exception {
        int nClients = 5;
        AtomicInteger success = new AtomicInteger(), refused = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        LocalDate day = LocalDate.now().plusDays(60 + new Random().nextInt(200));
        List<Thread> threads = new ArrayList<>();
        int salleId;
        try (ReservationClient admin = login("admin@ecole.ma", "admin123")) {
            salleId = ((List<Salle>) admin.execute(Action.LIST_SALLES, null)).stream()
                    .filter(Salle::isDisponible).findFirst().get().getId();
        }
        for (int i = 0; i < nClients; i++) {
            Thread t = new Thread(() -> {
                try (ReservationClient c = login("sara@ecole.ma", "user123")) {
                    start.await();
                    c.execute(Action.ADD_RESERVATION, new Reservation(0, 2, salleId, day,
                            LocalTime.of(10, 0), LocalTime.of(12, 0), "concurrent", "CONFIRMEE"));
                    success.incrementAndGet();
                } catch (ApiException e) { refused.incrementAndGet(); }
                catch (Exception e) { e.printStackTrace(); }
            });
            threads.add(t); t.start();
        }
        start.countDown();
        for (Thread t : threads) t.join();
        check("Concurrence : 1 seule réservation acceptée (" + success + " ok / " + refused + " refusées)",
                success.get() == 1 && refused.get() == nClients - 1);
        // nettoyage
        try (ReservationClient admin = login("admin@ecole.ma", "admin123")) {
            for (Reservation r : (List<Reservation>) admin.execute(Action.LIST_RESERVATIONS, new Query("concurrent", null)))
                admin.execute(Action.DELETE_RESERVATION, r.getId());
        }
    }

    // 5. Fichiers : CSV + sérialisation + logs
    static void testFiles() throws Exception {
        Reservation r = new Reservation(1, 1, 1, LocalDate.of(2026, 1, 15), LocalTime.of(9, 0), LocalTime.of(10, 0), "Cours; Java", "CONFIRMEE");
        r.setNoms("A101", "Sara");
        File csv = File.createTempFile("res", ".csv"), ser = File.createTempFile("res", ".ser");
        FileManager.exportCsv(List.of(r), csv);
        check("Export CSV (2 lignes)", java.nio.file.Files.readAllLines(csv.toPath()).size() == 2);
        FileManager.save(List.of(r), ser);
        List<Reservation> back = FileManager.load(ser);
        check("Sérialisation / lecture", back.size() == 1 && back.get(0).getMotif().equals("Cours; Java")
                && back.get(0).getNomSalle().equals("A101"));
        FileManager.log("TEST", "OK");
        check("logs.txt écrit", new File("logs.txt").length() > 0);
    }

    // 6. Perte de connexion
    static void testConnectionLost() {
        ReservationClient c = new ReservationClient("localhost", 5999);   // port sans serveur
        try { c.connect(); check("Perte de connexion détectée", false); }
        catch (Exception e) { check("Perte de connexion détectée proprement", true); }
        try { c.execute(Action.LIST_SALLES, null); check("Erreur claire si non connecté", false); }
        catch (ApiException e) { check("Erreur claire si non connecté : " + e.getMessage(), true); }
    }
}
