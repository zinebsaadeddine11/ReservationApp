package fr.appreservation.service;

import fr.appreservation.db.DatabaseConnection;
import fr.appreservation.model.DashboardStats;
import fr.appreservation.model.Reservation;
import fr.appreservation.model.Room;
import fr.appreservation.model.User;
import fr.appreservation.protocol.Request;
import fr.appreservation.protocol.Response;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

public final class ReservationService {
    public User authenticate(String email, char[] password) throws SQLException {
        if (email == null || password == null || email.isBlank()) return null;
        String sql = "SELECT \"id\", \"nom\", \"email\", \"motDePasse\", \"role\" FROM \"Utilisateur\" WHERE LOWER(\"email\") = LOWER(?)";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email.trim());
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next() || !new String(password).equals(rows.getString("motDePasse"))) return null;
                return new User(rows.getLong("id"), rows.getString("nom"), rows.getString("email"), rows.getString("role"));
            }
        }
    }

    public List<Room> listRooms() throws SQLException {
        String sql = "SELECT \"id\", \"nom\", \"type\", \"capacite\", \"disponible\" FROM \"Salle\" ORDER BY \"nom\"";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rows = statement.executeQuery()) {
            List<Room> rooms = new ArrayList<>();
            while (rows.next()) {
                rooms.add(new Room(rows.getLong("id"), rows.getString("nom"), rows.getString("type"),
                        rows.getInt("capacite"), rows.getBoolean("disponible")));
            }
            return rooms;
        }
    }

    public Response createRoom(User actor, Request request) throws SQLException {
        if (!isAdmin(actor)) return Response.error("Accès réservé à l'administrateur.");
        String error = validateRoom(request);
        if (error != null) return Response.error(error);
        String sql = "INSERT INTO \"Salle\" (\"nom\", \"type\", \"capacite\", \"disponible\") VALUES (?, ?, ?, ?)";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bindRoom(statement, request, 1);
            statement.executeUpdate();
            return Response.ok("Salle créée.", null);
        } catch (SQLException ex) {
            if (isUniqueViolation(ex)) return Response.error("Une salle porte déjà ce nom.");
            throw ex;
        }
    }

    public Response updateRoom(User actor, Request request) throws SQLException {
        if (!isAdmin(actor)) return Response.error("Accès réservé à l'administrateur.");
        String error = validateRoom(request);
        if (error != null) return Response.error(error);
        String sql = "UPDATE \"Salle\" SET \"nom\" = ?, \"type\" = ?, \"capacite\" = ?, \"disponible\" = ? WHERE \"id\" = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bindRoom(statement, request, 1);
            statement.setLong(5, request.id);
            if (statement.executeUpdate() == 0) return Response.error("Salle introuvable.");
            return Response.ok("Salle modifiée.", null);
        } catch (SQLException ex) {
            if (isUniqueViolation(ex)) return Response.error("Une salle porte déjà ce nom.");
            throw ex;
        }
    }

    public Response deleteRoom(User actor, long roomId) throws SQLException {
        if (!isAdmin(actor)) return Response.error("Accès réservé à l'administrateur.");
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM \"Salle\" WHERE \"id\" = ?")) {
            statement.setLong(1, roomId);
            if (statement.executeUpdate() == 0) return Response.error("Salle introuvable.");
            return Response.ok("Salle supprimée.", null);
        } catch (SQLException ex) {
            if ("23503".equals(ex.getSQLState())) return Response.error("Impossible de supprimer une salle déjà réservée.");
            throw ex;
        }
    }

    public DashboardStats dashboard(User actor) throws SQLException {
        String sql = "SELECT (SELECT COUNT(*) FROM \"Salle\"), "
                + "(SELECT COUNT(*) FROM \"Reservation\" WHERE \"statut\" = 'CONFIRMEE'"
                + (isAdmin(actor) ? "" : " AND \"idUtilisateur\" = ?") + ")";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (!isAdmin(actor)) statement.setLong(1, actor.getId());
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                return new DashboardStats(rows.getLong(1), rows.getLong(2));
            }
        }
    }

    public List<Reservation> listReservations(User actor, String search) throws SQLException {
        boolean admin = isAdmin(actor);
        String sql = "SELECT r.\"id\", r.\"idUtilisateur\", u.\"nom\" AS \"nomUtilisateur\", r.\"idSalle\", "
                + "s.\"nom\" AS \"nomSalle\", r.\"date\", r.\"heureDebut\", r.\"heureFin\", r.\"motif\", r.\"statut\" "
                + "FROM \"Reservation\" r JOIN \"Utilisateur\" u ON u.\"id\" = r.\"idUtilisateur\" "
                + "JOIN \"Salle\" s ON s.\"id\" = r.\"idSalle\" WHERE "
                + (admin ? "1 = 1" : "r.\"idUtilisateur\" = ?")
                + " AND (? = '' OR LOWER(s.\"nom\") LIKE ? OR LOWER(r.\"motif\") LIKE ? OR LOWER(u.\"nom\") LIKE ?) "
                + "ORDER BY r.\"date\" DESC, r.\"heureDebut\" DESC";
        String pattern = "%" + (search == null ? "" : search.trim().toLowerCase()) + "%";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            int index = 1;
            if (!admin) statement.setLong(index++, actor.getId());
            statement.setString(index++, search == null ? "" : search.trim());
            statement.setString(index++, pattern);
            statement.setString(index++, pattern);
            statement.setString(index, pattern);
            try (ResultSet rows = statement.executeQuery()) {
                List<Reservation> reservations = new ArrayList<>();
                while (rows.next()) reservations.add(readReservation(rows));
                return reservations;
            }
        }
    }

    public Response createReservation(User actor, Request request) throws SQLException {
        String error = validateReservation(request);
        if (error != null) return Response.error(error);
        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                if (!lockRooms(connection, List.of(request.roomId))) {
                    connection.rollback();
                    return Response.error("Salle inexistante ou indisponible.");
                }
                if (hasOverlap(connection, request.roomId, request.date, request.start, request.end, 0)) {
                    connection.rollback();
                    return Response.error("Cette salle est déjà réservée sur ce créneau.");
                }
                String sql = "INSERT INTO \"Reservation\" (\"idUtilisateur\", \"idSalle\", \"date\", \"heureDebut\", \"heureFin\", \"motif\", \"statut\") "
                        + "VALUES (?, ?, ?, ?, ?, ?, 'CONFIRMEE')";
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setLong(1, actor.getId());
                    bindReservation(statement, request, 2);
                    statement.executeUpdate();
                }
                connection.commit();
                return Response.ok("Réservation créée.", null);
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    public Response updateReservation(User actor, Request request) throws SQLException {
        String error = validateReservation(request);
        if (error != null) return Response.error(error);
        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                long oldRoomId;
                long ownerId;
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT \"idSalle\", \"idUtilisateur\" FROM \"Reservation\" WHERE \"id\" = ?")) {
                    statement.setLong(1, request.id);
                    try (ResultSet rows = statement.executeQuery()) {
                        if (!rows.next()) {
                            connection.rollback();
                            return Response.error("Réservation introuvable.");
                        }
                        oldRoomId = rows.getLong("idSalle");
                        ownerId = rows.getLong("idUtilisateur");
                    }
                }
                if (!isAdmin(actor) && ownerId != actor.getId()) {
                    connection.rollback();
                    return Response.error("Vous ne pouvez modifier que vos réservations.");
                }
                if (!lockRooms(connection, List.of(oldRoomId, request.roomId))) {
                    connection.rollback();
                    return Response.error("Salle inexistante ou indisponible.");
                }
                if (hasOverlap(connection, request.roomId, request.date, request.start, request.end, request.id)) {
                    connection.rollback();
                    return Response.error("Cette salle est déjà réservée sur ce créneau.");
                }
                String sql = "UPDATE \"Reservation\" SET \"idSalle\" = ?, \"date\" = ?, \"heureDebut\" = ?, "
                        + "\"heureFin\" = ?, \"motif\" = ? WHERE \"id\" = ?";
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    bindReservation(statement, request, 1);
                    statement.setLong(6, request.id);
                    statement.executeUpdate();
                }
                connection.commit();
                return Response.ok("Réservation modifiée.", null);
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    public Response cancelReservation(User actor, long reservationId) throws SQLException {
        String sql = "UPDATE \"Reservation\" SET \"statut\" = 'ANNULEE' WHERE \"id\" = ?"
                + (isAdmin(actor) ? "" : " AND \"idUtilisateur\" = ?");
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, reservationId);
            if (!isAdmin(actor)) statement.setLong(2, actor.getId());
            if (statement.executeUpdate() == 0) return Response.error("Réservation introuvable ou accès refusé.");
            return Response.ok("Réservation annulée.", null);
        }
    }

    private static boolean lockRooms(Connection connection, List<Long> roomIds) throws SQLException {
        TreeSet<Long> orderedIds = new TreeSet<>(roomIds);
        try (PreparedStatement lock = connection.prepareStatement(
                "SELECT \"id\", \"disponible\" FROM \"Salle\" WHERE \"id\" = ? FOR UPDATE")) {
            for (long roomId : orderedIds) {
                lock.setLong(1, roomId);
                try (ResultSet rows = lock.executeQuery()) {
                    if (!rows.next() || !rows.getBoolean("disponible")) return false;
                }
            }
        }
        return true;
    }

    private static boolean hasOverlap(Connection connection, long roomId, LocalDate date,
                                      LocalTime start, LocalTime end, long excludedId) throws SQLException {
        String sql = "SELECT 1 FROM \"Reservation\" WHERE \"idSalle\" = ? AND \"date\" = ? "
                + "AND \"statut\" = 'CONFIRMEE' AND \"heureDebut\" < ? AND \"heureFin\" > ?"
                + (excludedId == 0 ? "" : " AND \"id\" <> ?") + " FETCH FIRST 1 ROW ONLY";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, roomId);
            statement.setDate(2, Date.valueOf(date));
            statement.setTime(3, Time.valueOf(end));
            statement.setTime(4, Time.valueOf(start));
            if (excludedId != 0) statement.setLong(5, excludedId);
            try (ResultSet rows = statement.executeQuery()) { return rows.next(); }
        }
    }

    private static String validateReservation(Request request) {
        if (request.date == null || request.start == null || request.end == null || request.roomId <= 0) {
            return "Date, horaires et salle sont obligatoires.";
        }
        if (request.date.isBefore(LocalDate.now())) return "La date ne peut pas être dans le passé.";
        if (!request.start.isBefore(request.end)) return "L'heure de fin doit être après l'heure de début.";
        if (request.purpose == null || request.purpose.isBlank() || request.purpose.trim().length() > 500) {
            return "Le motif est obligatoire (500 caractères maximum).";
        }
        return null;
    }

    private static String validateRoom(Request request) {
        if (request.roomName == null || request.roomName.isBlank() || request.roomName.trim().length() > 120
                || request.roomType == null || request.roomType.isBlank() || request.roomType.trim().length() > 80) {
            return "Le nom et le type de salle sont obligatoires.";
        }
        if (request.capacity < 1) return "La capacité doit être supérieure à zéro.";
        return null;
    }

    private static void bindRoom(PreparedStatement statement, Request request, int start) throws SQLException {
        statement.setString(start, request.roomName.trim());
        statement.setString(start + 1, request.roomType.trim());
        statement.setInt(start + 2, request.capacity);
        statement.setBoolean(start + 3, request.available);
    }

    private static void bindReservation(PreparedStatement statement, Request request, int start) throws SQLException {
        statement.setLong(start, request.roomId);
        statement.setDate(start + 1, Date.valueOf(request.date));
        statement.setTime(start + 2, Time.valueOf(request.start));
        statement.setTime(start + 3, Time.valueOf(request.end));
        statement.setString(start + 4, request.purpose.trim());
    }

    private static Reservation readReservation(ResultSet rows) throws SQLException {
        return new Reservation(rows.getLong("id"), rows.getLong("idUtilisateur"), rows.getString("nomUtilisateur"),
                rows.getLong("idSalle"), rows.getString("nomSalle"), rows.getDate("date").toLocalDate(),
                rows.getTime("heureDebut").toLocalTime(), rows.getTime("heureFin").toLocalTime(),
                rows.getString("motif"), rows.getString("statut"));
    }

    private static boolean isAdmin(User user) { return user != null && user.isAdmin(); }

    private static boolean isUniqueViolation(SQLException ex) {
        return "23505".equals(ex.getSQLState());
    }
}
