package com.reservation.util;

import com.reservation.model.Reservation;

import java.io.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Gestion des fichiers : logs.txt, export CSV, sérialisation binaire. */
public final class FileManager {
    private static final Object LOG_LOCK = new Object();
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private FileManager() {}

    /** Ajoute une ligne "date | opération | résultat" dans logs.txt (thread-safe). */
    public static void log(String operation, String resultat) {
        synchronized (LOG_LOCK) {
            try (PrintWriter pw = new PrintWriter(new FileWriter("logs.txt", true))) {
                pw.println(LocalDateTime.now().format(FMT) + " | " + operation + " | " + resultat);
            } catch (IOException e) {
                System.err.println("Impossible d'écrire dans logs.txt : " + e.getMessage());
            }
        }
    }

    public static void exportCsv(List<Reservation> list, File f) throws IOException {
        try (PrintWriter pw = new PrintWriter(new FileWriter(f))) {
            pw.println("id;salle;utilisateur;date;heureDebut;heureFin;motif;statut");
            for (Reservation r : list) {
                pw.println(String.join(";", String.valueOf(r.getId()), esc(r.getNomSalle()), esc(r.getNomUtilisateur()),
                        String.valueOf(r.getDate()), String.valueOf(r.getHeureDebut()), String.valueOf(r.getHeureFin()),
                        esc(r.getMotif()), r.getStatut()));
            }
        }
    }
    private static String esc(String s) { return s == null ? "" : s.replace(";", ",").replace("\n", " "); }

    public static void save(List<Reservation> list, File f) throws IOException {
        try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(f))) {
            out.writeObject(new ArrayList<>(list));
        }
    }

    @SuppressWarnings("unchecked")
    public static List<Reservation> load(File f) throws IOException, ClassNotFoundException {
        try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(f))) {
            return (List<Reservation>) in.readObject();
        } catch (NotSerializableException e) {
            throw new IOException("Objet non sérialisable : " + e.getMessage(), e);
        }
    }
}
