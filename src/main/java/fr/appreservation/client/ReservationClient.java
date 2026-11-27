package fr.appreservation.client;

import fr.appreservation.model.DashboardStats;
import fr.appreservation.model.Reservation;
import fr.appreservation.model.Room;
import fr.appreservation.model.Session;
import fr.appreservation.protocol.Action;
import fr.appreservation.protocol.Request;
import fr.appreservation.protocol.Response;
import fr.appreservation.server.SerializationFilters;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;

public final class ReservationClient {
    private final String host;
    private final int port;
    private volatile Session session;

    public ReservationClient(String host, int port) {
        this.host = host;
        this.port = port;
    }

    public Session login(String email, char[] password) throws IOException {
        Request request = new Request(Action.LOGIN);
        request.email = email;
        request.password = password;
        try {
            Response response = call(request);
            if (!response.success) throw new IOException(response.message);
            if (!(response.payload instanceof Session authenticated)) throw new IOException("Réponse de connexion invalide.");
            session = authenticated;
            return authenticated;
        } finally {
            java.util.Arrays.fill(password, '\0');
        }
    }

    public List<Room> listRooms() throws IOException { return list(Action.LIST_ROOMS, Room.class); }

    public DashboardStats dashboard() throws IOException {
        Response response = call(authorized(Action.DASHBOARD));
        return payload(response, DashboardStats.class);
    }

    public List<Reservation> listReservations(String query) throws IOException {
        Request request = authorized(Action.LIST_RESERVATIONS);
        request.query = query == null ? "" : query;
        return payloadList(call(request), Reservation.class);
    }

    public Response createReservation(long roomId, java.time.LocalDate date, java.time.LocalTime start,
                                      java.time.LocalTime end, String purpose) throws IOException {
        Request request = reservationRequest(Action.CREATE_RESERVATION, 0, roomId, date, start, end, purpose);
        return call(authorized(request));
    }

    public Response updateReservation(long id, long roomId, java.time.LocalDate date, java.time.LocalTime start,
                                      java.time.LocalTime end, String purpose) throws IOException {
        Request request = reservationRequest(Action.UPDATE_RESERVATION, id, roomId, date, start, end, purpose);
        return call(authorized(request));
    }

    public Response cancelReservation(long id) throws IOException {
        Request request = authorized(Action.CANCEL_RESERVATION);
        request.id = id;
        return call(request);
    }

    public Response createRoom(String name, String type, int capacity, boolean available) throws IOException {
        return call(authorized(roomRequest(Action.CREATE_ROOM, 0, name, type, capacity, available)));
    }

    public Response updateRoom(long id, String name, String type, int capacity, boolean available) throws IOException {
        return call(authorized(roomRequest(Action.UPDATE_ROOM, id, name, type, capacity, available)));
    }

    public Response deleteRoom(long id) throws IOException {
        Request request = authorized(Action.DELETE_ROOM);
        request.id = id;
        return call(request);
    }

    private <T> List<T> list(Action action, Class<T> elementType) throws IOException {
        return payloadList(call(authorized(action)), elementType);
    }

    private Request authorized(Action action) throws IOException {
        Request request = new Request(action);
        return authorized(request);
    }

    private Request authorized(Request request) throws IOException {
        Session current = session;
        if (current == null) throw new IOException("Connectez-vous avant d'effectuer cette opération.");
        request.sessionToken = current.getToken();
        return request;
    }

    private Response call(Request request) throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), 3_000);
            socket.setSoTimeout(10_000);
            try (ObjectOutputStream output = new ObjectOutputStream(socket.getOutputStream())) {
                output.flush();
                output.writeObject(request);
                output.flush();
                try (ObjectInputStream input = new ObjectInputStream(socket.getInputStream())) {
                    input.setObjectInputFilter(SerializationFilters.applicationObjects());
                    Object response = input.readObject();
                    if (!(response instanceof Response typed)) throw new IOException("Réponse serveur invalide.");
                    return typed;
                } catch (ClassNotFoundException ex) {
                    throw new IOException("Format de réponse inconnu.", ex);
                }
            }
        } catch (IOException ex) {
            throw new ServerUnavailableException(ex);
        }
    }

    private static Request reservationRequest(Action action, long id, long roomId,
                                              java.time.LocalDate date, java.time.LocalTime start,
                                              java.time.LocalTime end, String purpose) {
        Request request = new Request(action);
        request.id = id;
        request.roomId = roomId;
        request.date = date;
        request.start = start;
        request.end = end;
        request.purpose = purpose;
        return request;
    }

    private static Request roomRequest(Action action, long id, String name, String type, int capacity, boolean available) {
        Request request = new Request(action);
        request.id = id;
        request.roomName = name;
        request.roomType = type;
        request.capacity = capacity;
        request.available = available;
        return request;
    }

    private static <T> T payload(Response response, Class<T> type) throws IOException {
        if (!response.success) throw new IOException(response.message);
        if (!type.isInstance(response.payload)) throw new IOException("Type de réponse inattendu.");
        return type.cast(response.payload);
    }

    private static <T> List<T> payloadList(Response response, Class<T> elementType) throws IOException {
        if (!response.success) throw new IOException(response.message);
        if (!(response.payload instanceof List<?> values)) throw new IOException("Liste de réponse invalide.");
        List<T> result = new ArrayList<>();
        for (Object value : values) {
            if (!elementType.isInstance(value)) throw new IOException("Élément de réponse invalide.");
            result.add(elementType.cast(value));
        }
        return result;
    }
}
