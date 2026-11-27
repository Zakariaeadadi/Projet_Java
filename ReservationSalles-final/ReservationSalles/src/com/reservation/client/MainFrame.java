package com.reservation.client;

import com.reservation.common.Action;
import com.reservation.common.Query;
import com.reservation.model.Reservation;
import com.reservation.model.Salle;
import com.reservation.model.Utilisateur;
import com.reservation.util.FileManager;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.File;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class MainFrame extends JFrame {
    private final ReservationClient client;
    private final Utilisateur user;

    private List<Salle> salles = new ArrayList<>();
    private List<Reservation> reservations = new ArrayList<>();

    private final DefaultTableModel resModel = readOnlyModel("ID", "Salle", "Utilisateur", "Date", "Début", "Fin", "Motif", "Statut");
    private final JTable resTable = new JTable(resModel);
    private final JTextField searchField = new JTextField(15);

    private final DefaultTableModel salleModel = readOnlyModel("ID", "Nom", "Type", "Capacité", "Disponible");
    private final JTable salleTable = new JTable(salleModel);

    private final JTextArea statsArea = new JTextArea();
    private final JLabel statusBar = new JLabel(" ");

    public MainFrame(ReservationClient client, Utilisateur user) {
        super("Réservation de salles - " + user);
        this.client = client;
        this.user = user;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(950, 520);
        setLocationRelativeTo(null);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Réservations", buildReservationPanel());
        if (user.isAdmin()) tabs.addTab("Salles", buildSallePanel());
        tabs.addTab("Tableau de bord", buildStatsPanel());

        add(tabs, BorderLayout.CENTER);
        add(statusBar, BorderLayout.SOUTH);
        statusBar.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));

        loadSalles();
        loadReservations();
        loadStats();
    }

    // ------------------------------------------------------------ panneaux

    private JPanel buildReservationPanel() {
        JPanel p = new JPanel(new BorderLayout(5, 5));
        p.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton searchBtn = new JButton("Rechercher");
        JButton resetBtn = new JButton("Tout afficher");
        top.add(new JLabel("Recherche :")); top.add(searchField); top.add(searchBtn); top.add(resetBtn);
        searchBtn.addActionListener(e -> loadReservations());
        searchField.addActionListener(e -> loadReservations());
        resetBtn.addActionListener(e -> { searchField.setText(""); loadReservations(); });

        resTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        resTable.setAutoCreateRowSorter(true);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton add = new JButton("Ajouter"), edit = new JButton("Modifier"), cancel = new JButton("Annuler la réservation"),
                del = new JButton("Supprimer"), csv = new JButton("Exporter CSV"),
                save = new JButton("Sauvegarder (.ser)"), load = new JButton("Charger (.ser)");
        for (JButton b : new JButton[]{add, edit, cancel}) bottom.add(b);
        if (user.isAdmin()) bottom.add(del);
        for (JButton b : new JButton[]{csv, save, load}) bottom.add(b);

        add.addActionListener(e -> addReservation());
        edit.addActionListener(e -> editReservation());
        cancel.addActionListener(e -> cancelReservation());
        del.addActionListener(e -> deleteReservation());
        csv.addActionListener(e -> exportCsv());
        save.addActionListener(e -> saveSer());
        load.addActionListener(e -> loadSer());

        p.add(top, BorderLayout.NORTH);
        p.add(new JScrollPane(resTable), BorderLayout.CENTER);
        p.add(bottom, BorderLayout.SOUTH);
        return p;
    }

    private JPanel buildSallePanel() {
        JPanel p = new JPanel(new BorderLayout(5, 5));
        p.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        salleTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton add = new JButton("Ajouter"), edit = new JButton("Modifier"), del = new JButton("Supprimer");
        bottom.add(add); bottom.add(edit); bottom.add(del);
        add.addActionListener(e -> saveSalle(null));
        edit.addActionListener(e -> {
            Salle s = selectedSalle();
            if (s != null) saveSalle(s);
        });
        del.addActionListener(e -> deleteSalle());

        p.add(new JScrollPane(salleTable), BorderLayout.CENTER);
        p.add(bottom, BorderLayout.SOUTH);
        return p;
    }

    private JPanel buildStatsPanel() {
        JPanel p = new JPanel(new BorderLayout(5, 5));
        p.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        statsArea.setEditable(false);
        statsArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
        JButton refresh = new JButton("Actualiser");
        refresh.addActionListener(e -> loadStats());
        p.add(new JScrollPane(statsArea), BorderLayout.CENTER);
        p.add(refresh, BorderLayout.SOUTH);
        return p;
    }

    // ------------------------------------------------------------ chargement

    @SuppressWarnings("unchecked")
    private void loadSalles() {
        Async.run(() -> (List<Salle>) client.execute(Action.LIST_SALLES, null), list -> {
            salles = list;
            salleModel.setRowCount(0);
            for (Salle s : list)
                salleModel.addRow(new Object[]{s.getId(), s.getNom(), s.getType(), s.getCapacite(), s.isDisponible() ? "Oui" : "Non"});
        }, this::showError);
    }

    @SuppressWarnings("unchecked")
    private void loadReservations() {
        String kw = searchField.getText().trim();
        Integer uid = user.isAdmin() ? null : user.getId();
        status("Chargement...");
        Async.run(() -> (List<Reservation>) client.execute(Action.LIST_RESERVATIONS, new Query(kw, uid)), list -> {
            reservations = list;
            fillReservationTable(list);
            status(list.size() + " réservation(s)");
        }, this::showError);
    }

    private void fillReservationTable(List<Reservation> list) {
        resModel.setRowCount(0);
        for (Reservation r : list)
            resModel.addRow(new Object[]{r.getId(), r.getNomSalle(), r.getNomUtilisateur(), r.getDate(),
                    r.getHeureDebut(), r.getHeureFin(), r.getMotif(), r.getStatut()});
    }

    @SuppressWarnings("unchecked")
    private void loadStats() {
        Async.run(() -> (Map<String, Integer>) client.execute(Action.STATS, null), m -> {
            StringBuilder sb = new StringBuilder("Statistiques\n============\n");
            m.forEach((k, v) -> sb.append(String.format("%-25s %d%n", k, v)));
            statsArea.setText(sb.toString());
        }, this::showError);
    }

    // ------------------------------------------------------------ réservations

    private Reservation selectedReservation() {
        int row = resTable.getSelectedRow();
        if (row < 0) { JOptionPane.showMessageDialog(this, "Sélectionnez une réservation."); return null; }
        int id = (Integer) resModel.getValueAt(resTable.convertRowIndexToModel(row), 0);
        for (Reservation r : reservations) if (r.getId() == id) return r;
        return null;
    }

    private void addReservation() { submitReservation(null); }

    private void editReservation() {
        Reservation r = selectedReservation();
        if (r != null) submitReservation(r);
    }

    private void submitReservation(Reservation existing) {
        if (salles.isEmpty()) { JOptionPane.showMessageDialog(this, "Aucune salle disponible."); return; }
        JComboBox<Salle> salleBox = new JComboBox<>(salles.toArray(new Salle[0]));
        JTextField date = new JTextField(existing == null ? LocalDate.now().toString() : existing.getDate().toString());
        JTextField debut = new JTextField(existing == null ? "09:00" : existing.getHeureDebut().toString());
        JTextField fin = new JTextField(existing == null ? "10:00" : existing.getHeureFin().toString());
        JTextField motif = new JTextField(existing == null ? "" : existing.getMotif());
        JComboBox<String> statut = new JComboBox<>(new String[]{"CONFIRMEE", "ANNULEE"});
        if (existing != null) {
            for (Salle s : salles) if (s.getId() == existing.getIdSalle()) salleBox.setSelectedItem(s);
            statut.setSelectedItem(existing.getStatut());
        }
        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        form.add(new JLabel("Salle :")); form.add(salleBox);
        form.add(new JLabel("Date (aaaa-mm-jj) :")); form.add(date);
        form.add(new JLabel("Début (hh:mm) :")); form.add(debut);
        form.add(new JLabel("Fin (hh:mm) :")); form.add(fin);
        form.add(new JLabel("Motif :")); form.add(motif);
        form.add(new JLabel("Statut :")); form.add(statut);

        if (JOptionPane.showConfirmDialog(this, form, existing == null ? "Nouvelle réservation" : "Modifier la réservation",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;

        Reservation r;
        try {
            Salle s = (Salle) salleBox.getSelectedItem();
            int owner = existing == null ? user.getId() : existing.getIdUtilisateur();
            r = new Reservation(existing == null ? 0 : existing.getId(), owner, s.getId(),
                    LocalDate.parse(date.getText().trim()), LocalTime.parse(debut.getText().trim()),
                    LocalTime.parse(fin.getText().trim()), motif.getText().trim(), (String) statut.getSelectedItem());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Format invalide (date aaaa-mm-jj, heure hh:mm).", "Erreur", JOptionPane.ERROR_MESSAGE);
            return;
        }
        Action act = existing == null ? Action.ADD_RESERVATION : Action.UPDATE_RESERVATION;
        status("Envoi au serveur...");
        Async.run(() -> client.execute(act, r), ok -> { status("Opération réussie."); loadReservations(); loadStats(); },
                this::showError);   // ex. "Indisponible : la salle est déjà réservée sur ce créneau."
    }

    private void cancelReservation() {
        Reservation r = selectedReservation();
        if (r == null) return;
        Async.run(() -> client.execute(Action.CANCEL_RESERVATION, r.getId()),
                ok -> { loadReservations(); loadStats(); }, this::showError);
    }

    private void deleteReservation() {
        Reservation r = selectedReservation();
        if (r == null) return;
        if (JOptionPane.showConfirmDialog(this, "Supprimer définitivement cette réservation ?", "Confirmation",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        Async.run(() -> client.execute(Action.DELETE_RESERVATION, r.getId()),
                ok -> { loadReservations(); loadStats(); }, this::showError);
    }

    // ------------------------------------------------------------ salles (admin)

    private Salle selectedSalle() {
        int row = salleTable.getSelectedRow();
        if (row < 0) { JOptionPane.showMessageDialog(this, "Sélectionnez une salle."); return null; }
        int id = (Integer) salleModel.getValueAt(row, 0);
        for (Salle s : salles) if (s.getId() == id) return s;
        return null;
    }

    private void saveSalle(Salle existing) {
        JTextField nom = new JTextField(existing == null ? "" : existing.getNom());
        JTextField type = new JTextField(existing == null ? "" : existing.getType());
        JTextField cap = new JTextField(existing == null ? "" : String.valueOf(existing.getCapacite()));
        JCheckBox dispo = new JCheckBox("Disponible", existing == null || existing.isDisponible());
        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        form.add(new JLabel("Nom :")); form.add(nom);
        form.add(new JLabel("Type :")); form.add(type);
        form.add(new JLabel("Capacité :")); form.add(cap);
        form.add(new JLabel("")); form.add(dispo);
        if (JOptionPane.showConfirmDialog(this, form, existing == null ? "Nouvelle salle" : "Modifier la salle",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        Salle s;
        try {
            int c = Integer.parseInt(cap.getText().trim());
            if (nom.getText().isBlank() || c <= 0) throw new IllegalArgumentException();
            s = new Salle(existing == null ? 0 : existing.getId(), nom.getText().trim(), type.getText().trim(), c, dispo.isSelected());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Nom obligatoire et capacité > 0.", "Erreur", JOptionPane.ERROR_MESSAGE);
            return;
        }
        Action act = existing == null ? Action.ADD_SALLE : Action.UPDATE_SALLE;
        Async.run(() -> client.execute(act, s), ok -> { loadSalles(); loadStats(); }, this::showError);
    }

    private void deleteSalle() {
        Salle s = selectedSalle();
        if (s == null) return;
        if (JOptionPane.showConfirmDialog(this, "Supprimer la salle " + s.getNom() + " et ses réservations ?", "Confirmation",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        Async.run(() -> client.execute(Action.DELETE_SALLE, s.getId()),
                ok -> { loadSalles(); loadReservations(); loadStats(); }, this::showError);
    }

    // ------------------------------------------------------------ fichiers

    private File chooseFile(String name, boolean save) {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File(name));
        int r = save ? fc.showSaveDialog(this) : fc.showOpenDialog(this);
        return r == JFileChooser.APPROVE_OPTION ? fc.getSelectedFile() : null;
    }

    private void exportCsv() {
        File f = chooseFile("reservations.csv", true);
        if (f == null) return;
        List<Reservation> snapshot = new ArrayList<>(reservations);
        Async.run(() -> { FileManager.exportCsv(snapshot, f); return f; },
                file -> { FileManager.log("EXPORT_CSV", "OK " + file.getName()); status("Export CSV : " + file.getName()); },
                ex -> { FileManager.log("EXPORT_CSV", "ECHEC " + ex.getMessage()); showError(ex); });
    }

    private void saveSer() {
        File f = chooseFile("reservations.ser", true);
        if (f == null) return;
        List<Reservation> snapshot = new ArrayList<>(reservations);
        Async.run(() -> { FileManager.save(snapshot, f); return f; },
                file -> { FileManager.log("SAVE_SER", "OK " + file.getName()); status("Sauvegarde : " + file.getName()); },
                ex -> { FileManager.log("SAVE_SER", "ECHEC " + ex.getMessage()); showError(ex); });
    }

    private void loadSer() {
        File f = chooseFile("reservations.ser", false);
        if (f == null) return;
        Async.run(() -> FileManager.load(f), list -> {
            fillReservationTable(list);
            reservations = list;
            FileManager.log("LOAD_SER", "OK " + f.getName());
            status("Sauvegarde chargée (" + list.size() + " réservations) - cliquez « Tout afficher » pour revenir aux données du serveur.");
        }, ex -> { FileManager.log("LOAD_SER", "ECHEC " + ex.getMessage()); showError(ex); });
    }

    // ------------------------------------------------------------ utilitaires

    private void status(String s) { statusBar.setText(s); }

    private void showError(Exception ex) {
        status("Erreur : " + ex.getMessage());
        JOptionPane.showMessageDialog(this, ex.getMessage(), "Erreur", JOptionPane.ERROR_MESSAGE);
    }

    private static DefaultTableModel readOnlyModel(String... cols) {
        return new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
            @Override public Class<?> getColumnClass(int c) { return c == 0 ? Integer.class : Object.class; }
        };
    }
}
