package fr.appreservation.server;

import fr.appreservation.model.User;
import fr.appreservation.protocol.Action;
import fr.appreservation.protocol.Request;
import fr.appreservation.protocol.Response;
import fr.appreservation.security.SessionRegistry;
import fr.appreservation.service.AuditLogger;
import fr.appreservation.service.ReservationService;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

public final class ClientHandler implements Runnable {
    private final Socket socket;
    private final ReservationService service;
    private final SessionRegistry sessions;

    public ClientHandler(Socket socket, ReservationService service, SessionRegistry sessions) {
        this.socket = socket;
        this.service = service;
        this.sessions = sessions;
    }

    @Override
    public void run() {
        String actor = "inconnu";
        String operation = "REQUETE";
        String result = "échec";
        try (Socket client = socket;
             ObjectOutputStream output = new ObjectOutputStream(client.getOutputStream())) {
            output.flush();
            try (ObjectInputStream input = new ObjectInputStream(client.getInputStream())) {
                input.setObjectInputFilter(SerializationFilters.applicationObjects());
                Object received = input.readObject();
                if (!(received instanceof Request request) || request.action == null) {
                    throw new IOException("Requête invalide.");
                }
                operation = request.action.name();
                Response response;
                User user = request.action == Action.LOGIN ? null : sessions.findUser(request.sessionToken);
                if (request.action != Action.LOGIN && user == null) {
                    response = Response.error("Session absente ou expirée. Reconnectez-vous.");
                } else {
                    actor = request.action == Action.LOGIN ? safeEmail(request.email) : user.getEmail();
                    try {
                        response = dispatch(request, user);
                    } catch (java.sql.SQLException ex) {
                        System.err.println("Erreur SQL pendant " + operation + ": " + ex.getSQLState());
                        response = Response.error("Erreur de base de données. Vérifiez la configuration PostgreSQL.");
                    } catch (IllegalArgumentException ex) {
                        response = Response.error("Données de requête invalides.");
                    }
                }
                result = response.message;
                output.writeObject(response);
                output.flush();
            }
        } catch (Exception ex) {
            result = "échec technique: " + ex.getClass().getSimpleName();
        } finally {
            try {
                AuditLogger.record(actor, operation, result);
            } catch (IOException ex) {
                System.err.println("Impossible d'écrire logs.txt: " + ex.getMessage());
            }
        }
    }

    private Response dispatch(Request request, User user) throws Exception {
        switch (request.action) {
            case LOGIN:
                try {
                    User authenticated = service.authenticate(request.email, request.password);
                    return authenticated == null ? Response.error("Identifiants invalides.")
                            : Response.ok("Connexion réussie.", sessions.create(authenticated));
                } finally {
                    if (request.password != null) java.util.Arrays.fill(request.password, '\0');
                }
            case LIST_ROOMS:
                return Response.ok("Salles chargées.", service.listRooms());
            case CREATE_ROOM:
                return service.createRoom(user, request);
            case UPDATE_ROOM:
                return service.updateRoom(user, request);
            case DELETE_ROOM:
                return service.deleteRoom(user, request.id);
            case DASHBOARD:
                return Response.ok("Statistiques chargées.", service.dashboard(user));
            case LIST_RESERVATIONS:
                return Response.ok("Réservations chargées.", service.listReservations(user, request.query));
            case CREATE_RESERVATION:
                return service.createReservation(user, request);
            case UPDATE_RESERVATION:
                return service.updateReservation(user, request);
            case CANCEL_RESERVATION:
                return service.cancelReservation(user, request.id);
            default:
                return Response.error("Opération non prise en charge.");
        }
    }

    private static String safeEmail(String email) {
        return email == null ? "inconnu" : email.replace('\r', ' ').replace('\n', ' ');
    }
}
