package fr.appreservation.client;

import javax.swing.SwingUtilities;

public final class ReservationClientApp {
    private ReservationClientApp() {}

    public static void main(String[] args) {
        String host = System.getProperty("app.server.host", System.getenv().getOrDefault("APP_SERVER_HOST", "localhost"));
        int port = Integer.parseInt(System.getProperty("app.server.port",
                System.getenv().getOrDefault("APP_SERVER_PORT", "5000")));
        SwingUtilities.invokeLater(() -> new LoginFrame(new ReservationClient(host, port)).setVisible(true));
    }
}
