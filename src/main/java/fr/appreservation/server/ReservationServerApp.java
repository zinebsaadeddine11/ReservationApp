package fr.appreservation.server;

import fr.appreservation.service.ReservationService;

import java.util.concurrent.CountDownLatch;

public final class ReservationServerApp {
    private ReservationServerApp() {}

    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(System.getProperty("app.server.port",
                System.getenv().getOrDefault("APP_SERVER_PORT", "5000")));
        ReservationServer server = new ReservationServer(new ReservationService(), port);
        server.start();
        Runtime.getRuntime().addShutdownHook(new Thread(server::close));
        System.out.println("ReservationServer écoute sur le port " + server.getPort());
        new CountDownLatch(1).await();
    }
}
