package fr.appreservation.server;

import fr.appreservation.security.SessionRegistry;
import fr.appreservation.service.ReservationService;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ReservationServer implements AutoCloseable {
    private final ReservationService service;
    private final int requestedPort;
    private final SessionRegistry sessions = new SessionRegistry();
    private final ExecutorService clients = Executors.newFixedThreadPool(32, runnable -> {
        Thread thread = new Thread(runnable, "reservation-client");
        thread.setDaemon(true);
        return thread;
    });
    private volatile ServerSocket serverSocket;
    private volatile boolean running;

    public ReservationServer(ReservationService service, int port) {
        this.service = service;
        this.requestedPort = port;
    }

    public synchronized void start() throws IOException {
        if (running) throw new IllegalStateException("Le serveur est déjà démarré.");
        serverSocket = new ServerSocket(requestedPort);
        running = true;
        Thread listener = new Thread(this::acceptClients, "reservation-server");
        listener.setDaemon(true);
        listener.start();
    }

    public int getPort() {
        if (serverSocket == null) throw new IllegalStateException("Le serveur n'est pas démarré.");
        return serverSocket.getLocalPort();
    }

    private void acceptClients() {
        while (running) {
            try {
                Socket socket = serverSocket.accept();
                socket.setSoTimeout(15_000);
                clients.execute(new ClientHandler(socket, service, sessions));
            } catch (SocketException ex) {
                if (running) System.err.println("Erreur d'écoute TCP: " + ex.getMessage());
                return;
            } catch (IOException | java.util.concurrent.RejectedExecutionException ex) {
                if (running) System.err.println("Client TCP refusé: " + ex.getMessage());
            }
        }
    }

    @Override
    public synchronized void close() {
        running = false;
        if (serverSocket != null) {
            try {
                serverSocket.close();
            } catch (IOException ex) {
                System.err.println("Erreur à l'arrêt du serveur: " + ex.getMessage());
            }
        }
        clients.shutdownNow();
    }
}
