package com.reservation.client;

import com.reservation.common.Action;
import com.reservation.model.Utilisateur;

import javax.swing.*;
import java.awt.*;

public class LoginFrame extends JFrame {
    private final JTextField emailField = new JTextField(20);
    private final JPasswordField passField = new JPasswordField(20);
    private final JButton loginBtn = new JButton("Se connecter");
    private final JLabel status = new JLabel(" ");
    private final ReservationClient client = new ReservationClient();

    public LoginFrame() {
        super("Réservation de salles - Authentification");
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        JPanel form = new JPanel(new GridLayout(2, 2, 8, 8));
        form.add(new JLabel("Email :"));        form.add(emailField);
        form.add(new JLabel("Mot de passe :")); form.add(passField);
        form.setBorder(BorderFactory.createEmptyBorder(15, 15, 5, 15));

        JPanel south = new JPanel(new BorderLayout(5, 5));
        south.setBorder(BorderFactory.createEmptyBorder(5, 15, 15, 15));
        south.add(loginBtn, BorderLayout.NORTH);
        status.setForeground(Color.RED);
        south.add(status, BorderLayout.SOUTH);

        add(form, BorderLayout.CENTER);
        add(south, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(loginBtn);
        loginBtn.addActionListener(e -> login());
        pack();
        setLocationRelativeTo(null);
    }

    private void login() {
        String email = emailField.getText().trim();
        String pass = new String(passField.getPassword());
        if (email.isEmpty() || pass.isEmpty()) { status.setText("Renseignez email et mot de passe."); return; }
        loginBtn.setEnabled(false);
        status.setText("Connexion en cours...");
        Async.run(() -> {
            client.connect();
            return (Utilisateur) client.execute(Action.LOGIN, new String[]{email, pass});
        }, user -> {
            new MainFrame(client, user).setVisible(true);
            dispose();
        }, ex -> {
            loginBtn.setEnabled(true);
            status.setText(ex instanceof ApiException ? ex.getMessage() : "Serveur injoignable (" + ex.getMessage() + ")");
        });
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new LoginFrame().setVisible(true));
    }
}
