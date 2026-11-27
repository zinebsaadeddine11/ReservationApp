package fr.appreservation.client;

import fr.appreservation.model.Session;
import fr.appreservation.model.User;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.io.IOException;
import java.util.concurrent.ExecutionException;

final class LoginFrame extends JFrame {
    private final ReservationClient client;
    private final JTextField email = new JTextField("ahmed.admin@gmail.com", 24);
    private final JPasswordField password = new JPasswordField(24);
    private final JButton loginButton = new JButton("Se connecter");

    LoginFrame(ReservationClient client) {
        super("AppReservation - Connexion");
        this.client = client;
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(430, 210);
        setLocationRelativeTo(null);

        JPanel fields = new JPanel(new GridLayout(2, 2, 8, 8));
        fields.add(new JLabel("Adresse e-mail"));
        fields.add(email);
        fields.add(new JLabel("Mot de passe"));
        fields.add(password);
        JPanel content = new JPanel(new BorderLayout(12, 12));
        content.add(new JLabel("Gestion des réservations de salles"), BorderLayout.NORTH);
        content.add(fields, BorderLayout.CENTER);
        content.add(loginButton, BorderLayout.SOUTH);
        content.setBorder(javax.swing.BorderFactory.createEmptyBorder(18, 18, 18, 18));
        setContentPane(content);

        loginButton.addActionListener(event -> authenticate());
        getRootPane().setDefaultButton(loginButton);
    }

    private void authenticate() {
        String address = email.getText().trim();
        char[] secret = password.getPassword();
        loginButton.setEnabled(false);
        new SwingWorker<Session, Void>() {
            @Override
            protected Session doInBackground() throws IOException {
                return client.login(address, secret);
            }

            @Override
            protected void done() {
                loginButton.setEnabled(true);
                try {
                    Session session = get();
                    dispose();
                    new DashboardFrame(client, session.getUser()).setVisible(true);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    showError(ex);
                } catch (ExecutionException ex) {
                    showError(ex.getCause());
                }
            }
        }.execute();
    }

    private void showError(Throwable error) {
        JOptionPane.showMessageDialog(this, error.getMessage(), "Connexion impossible", JOptionPane.ERROR_MESSAGE);
    }
}
