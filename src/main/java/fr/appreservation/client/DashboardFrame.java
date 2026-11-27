package fr.appreservation.client;

import fr.appreservation.model.DashboardStats;
import fr.appreservation.model.Reservation;
import fr.appreservation.model.Room;
import fr.appreservation.model.User;
import fr.appreservation.service.AuditLogger;
import fr.appreservation.service.ReservationFileService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingWorker;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

final class DashboardFrame extends JFrame {
    private final ReservationClient client;
    private final User user;
    private final JLabel statistics = new JLabel("Chargement des statistiques…");
    private final JTextField search = new JTextField(22);
    private final ReservationTableModel reservationModel = new ReservationTableModel();
    private final RoomTableModel roomModel = new RoomTableModel();
    private final JTable reservationTable = new JTable(reservationModel);
    private final JTable roomTable = new JTable(roomModel);
    private List<Reservation> reservations = new ArrayList<>();
    private List<Room> rooms = new ArrayList<>();

    DashboardFrame(ReservationClient client, User user) {
        super("AppReservation - " + user.getNom());
        this.client = client;
        this.user = user;
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1100, 650);
        setLocationRelativeTo(null);

        JPanel top = new JPanel(new BorderLayout());
        top.add(new JLabel("Bonjour " + user.getNom() + "  (" + user.getRole() + ")"), BorderLayout.WEST);
        top.add(statistics, BorderLayout.EAST);
        top.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Réservations", reservationPanel());
        if (user.isAdmin()) tabs.addTab("Gestion des salles", roomPanel());
        add(top, BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);
        reservationTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        roomTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        refresh();
    }

    private JPanel reservationPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton searchButton = new JButton("Rechercher");
        JButton add = new JButton("Nouvelle réservation");
        JButton edit = new JButton("Modifier");
        JButton cancel = new JButton("Annuler");
        JButton export = new JButton("Exporter CSV");
        JButton backup = new JButton("Sauvegarder");
        JButton restore = new JButton("Lire sauvegarde");
        JButton refresh = new JButton("Actualiser");
        toolbar.add(new JLabel("Recherche"));
        toolbar.add(search);
        toolbar.add(searchButton);
        toolbar.add(add);
        toolbar.add(edit);
        toolbar.add(cancel);
        toolbar.add(export);
        toolbar.add(backup);
        toolbar.add(restore);
        toolbar.add(refresh);
        panel.add(toolbar, BorderLayout.NORTH);
        panel.add(new JScrollPane(reservationTable), BorderLayout.CENTER);
        searchButton.addActionListener(event -> refreshReservations());
        refresh.addActionListener(event -> refresh());
        add.addActionListener(event -> createReservation());
        edit.addActionListener(event -> editReservation());
        cancel.addActionListener(event -> cancelReservation());
        export.addActionListener(event -> exportCsv());
        backup.addActionListener(event -> saveBackup());
        restore.addActionListener(event -> loadBackup());
        return panel;
    }

    private JPanel roomPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton add = new JButton("Ajouter une salle");
        JButton edit = new JButton("Modifier");
        JButton delete = new JButton("Supprimer");
        JButton refresh = new JButton("Actualiser");
        toolbar.add(add);
        toolbar.add(edit);
        toolbar.add(delete);
        toolbar.add(refresh);
        panel.add(toolbar, BorderLayout.NORTH);
        panel.add(new JScrollPane(roomTable), BorderLayout.CENTER);
        add.addActionListener(event -> editRoom(null));
        edit.addActionListener(event -> editSelectedRoom());
        delete.addActionListener(event -> deleteRoom());
        refresh.addActionListener(event -> refreshRooms());
        return panel;
    }

    private void refresh() {
        String query = search.getText().trim();
        runAsync(() -> new Snapshot(client.dashboard(), client.listReservations(query), client.listRooms()), snapshot -> {
            reservations = snapshot.reservations();
            rooms = snapshot.rooms();
            reservationModel.setRows(reservations);
            roomModel.setRows(rooms);
            DashboardStats stats = snapshot.stats();
            statistics.setText("Salles : " + stats.getRoomCount() + "   |   Réservations actives : "
                    + stats.getActiveReservationCount());
        });
    }

    private void refreshReservations() {
        String query = search.getText().trim();
        runAsync(() -> client.listReservations(query), rows -> {
            reservations = rows;
            reservationModel.setRows(rows);
        });
    }

    private void refreshRooms() {
        runAsync(client::listRooms, rows -> {
            rooms = rows;
            roomModel.setRows(rows);
        });
    }

    private void createReservation() {
        if (rooms.isEmpty()) {
            showMessage("Aucune salle disponible.");
            return;
        }
        ReservationInput input = askReservation(null);
        if (input == null) return;
        runAsync(() -> client.createReservation(input.room().getId(), input.date(), input.start(), input.end(), input.purpose()),
                response -> { showMessage(response.message); if (response.success) refresh(); });
    }

    private void editReservation() {
        Reservation selected = selectedReservation();
        if (selected == null) return;
        ReservationInput input = askReservation(selected);
        if (input == null) return;
        runAsync(() -> client.updateReservation(selected.getId(), input.room().getId(), input.date(),
                        input.start(), input.end(), input.purpose()),
                response -> { showMessage(response.message); if (response.success) refresh(); });
    }

    private void cancelReservation() {
        Reservation selected = selectedReservation();
        if (selected == null) return;
        if (JOptionPane.showConfirmDialog(this, "Annuler la réservation sélectionnée ?", "Confirmation",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        runAsync(() -> client.cancelReservation(selected.getId()),
                response -> { showMessage(response.message); if (response.success) refresh(); });
    }

    private Reservation selectedReservation() {
        int row = reservationTable.getSelectedRow();
        if (row < 0) {
            showMessage("Sélectionnez une réservation.");
            return null;
        }
        return reservations.get(reservationTable.convertRowIndexToModel(row));
    }

    private ReservationInput askReservation(Reservation current) {
        JComboBox<Room> roomChoice = new JComboBox<>(rooms.toArray(Room[]::new));
        if (current != null) {
            for (Room room : rooms) if (room.getId() == current.getIdSalle()) roomChoice.setSelectedItem(room);
        }
        JTextField date = new JTextField(current == null ? LocalDate.now().plusDays(1).toString() : current.getDate().toString());
        JTextField start = new JTextField(current == null ? "09:00" : current.getHeureDebut().toString());
        JTextField end = new JTextField(current == null ? "10:00" : current.getHeureFin().toString());
        JTextField purpose = new JTextField(current == null ? "" : current.getMotif());
        JPanel fields = new JPanel(new GridLayout(0, 2, 6, 6));
        fields.add(new JLabel("Salle")); fields.add(roomChoice);
        fields.add(new JLabel("Date (AAAA-MM-JJ)")); fields.add(date);
        fields.add(new JLabel("Début (HH:MM)")); fields.add(start);
        fields.add(new JLabel("Fin (HH:MM)")); fields.add(end);
        fields.add(new JLabel("Motif")); fields.add(purpose);
        if (JOptionPane.showConfirmDialog(this, fields, "Réservation",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return null;
        try {
            Room room = (Room) roomChoice.getSelectedItem();
            if (room == null) throw new IllegalArgumentException("Choisissez une salle.");
            return new ReservationInput(room, LocalDate.parse(date.getText().trim()),
                    LocalTime.parse(start.getText().trim()), LocalTime.parse(end.getText().trim()), purpose.getText().trim());
        } catch (DateTimeParseException | IllegalArgumentException ex) {
            showMessage("Date ou horaire invalide. Utilisez AAAA-MM-JJ et HH:MM.");
            return null;
        }
    }

    private void exportCsv() {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new java.io.File("reservations.csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path destination = chooser.getSelectedFile().toPath();
        List<Reservation> exportRows = List.copyOf(reservations);
        runAsync(() -> {
            ReservationFileService.exportCsv(destination, exportRows);
            AuditLogger.record(user.getEmail(), "EXPORT_CSV", "succès");
            return Boolean.TRUE;
        }, ignored -> showMessage("Export CSV terminé."));
    }

    private void saveBackup() {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new java.io.File("reservations.dat"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path destination = chooser.getSelectedFile().toPath();
        List<Reservation> backupRows = List.copyOf(reservations);
        runAsync(() -> {
            ReservationFileService.saveBinary(destination, backupRows);
            AuditLogger.record(user.getEmail(), "SAUVEGARDE_BINAIRE", "succès");
            return Boolean.TRUE;
        }, ignored -> showMessage("Sauvegarde binaire enregistrée."));
    }

    private void loadBackup() {
        JFileChooser chooser = new JFileChooser();
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path source = chooser.getSelectedFile().toPath();
        runAsync(() -> {
            List<Reservation> rows = ReservationFileService.loadBinary(source);
            AuditLogger.record(user.getEmail(), "LECTURE_SAUVEGARDE", "succès");
            return rows;
        }, rows -> {
            reservations = rows;
            reservationModel.setRows(rows);
            showMessage("Sauvegarde chargée dans le tableau.");
        });
    }

    private void editSelectedRoom() {
        int row = roomTable.getSelectedRow();
        if (row < 0) { showMessage("Sélectionnez une salle."); return; }
        editRoom(rooms.get(roomTable.convertRowIndexToModel(row)));
    }

    private void editRoom(Room room) {
        JTextField name = new JTextField(room == null ? "" : room.getNom());
        JTextField type = new JTextField(room == null ? "" : room.getType());
        JTextField capacity = new JTextField(room == null ? "" : Integer.toString(room.getCapacite()));
        javax.swing.JCheckBox available = new javax.swing.JCheckBox("Disponible", room == null || room.isDisponible());
        JPanel fields = new JPanel(new GridLayout(0, 2, 6, 6));
        fields.add(new JLabel("Nom")); fields.add(name);
        fields.add(new JLabel("Type")); fields.add(type);
        fields.add(new JLabel("Capacité")); fields.add(capacity);
        fields.add(new JLabel("État")); fields.add(available);
        if (JOptionPane.showConfirmDialog(this, fields, room == null ? "Ajouter une salle" : "Modifier une salle",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        try {
            String roomName = name.getText().trim();
            String roomType = type.getText().trim();
            int seats = Integer.parseInt(capacity.getText().trim());
            boolean isAvailable = available.isSelected();
            if (roomName.isEmpty() || roomType.isEmpty() || seats < 1) throw new IllegalArgumentException();
            runAsync(() -> room == null
                            ? client.createRoom(roomName, roomType, seats, isAvailable)
                            : client.updateRoom(room.getId(), roomName, roomType, seats, isAvailable),
                    response -> { showMessage(response.message); if (response.success) refresh(); });
        } catch (IllegalArgumentException ex) {
            showMessage("Saisissez un nom, un type et une capacité valide.");
        }
    }

    private void deleteRoom() {
        int row = roomTable.getSelectedRow();
        if (row < 0) { showMessage("Sélectionnez une salle."); return; }
        Room room = rooms.get(roomTable.convertRowIndexToModel(row));
        if (JOptionPane.showConfirmDialog(this, "Supprimer " + room.getNom() + " ?", "Confirmation",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        runAsync(() -> client.deleteRoom(room.getId()),
                response -> { showMessage(response.message); if (response.success) refresh(); });
    }

    private <T> void runAsync(Callable<T> work, Consumer<T> success) {
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception { return work.call(); }
            @Override protected void done() {
                try {
                    success.accept(get());
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    showMessage("Opération interrompue.");
                } catch (ExecutionException ex) {
                    Throwable cause = ex.getCause();
                    showMessage(cause == null ? "Erreur inconnue." : cause.getMessage());
                }
            }
        }.execute();
    }

    private void showMessage(String message) {
        JOptionPane.showMessageDialog(this, message, "AppReservation",
                message != null && message.toLowerCase().contains("impossible")
                        ? JOptionPane.ERROR_MESSAGE : JOptionPane.INFORMATION_MESSAGE);
    }

    private record Snapshot(DashboardStats stats, List<Reservation> reservations, List<Room> rooms) {}
    private record ReservationInput(Room room, LocalDate date, LocalTime start, LocalTime end, String purpose) {}

    private static final class ReservationTableModel extends AbstractTableModel {
        private final String[] columns = {"ID", "Utilisateur", "Salle", "Date", "Début", "Fin", "Motif", "Statut"};
        private List<Reservation> rows = new ArrayList<>();
        void setRows(List<Reservation> rows) { this.rows = new ArrayList<>(rows); fireTableDataChanged(); }
        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return columns.length; }
        @Override public String getColumnName(int column) { return columns[column]; }
        @Override public Object getValueAt(int row, int column) {
            Reservation item = rows.get(row);
            return switch (column) {
                case 0 -> item.getId();
                case 1 -> item.getNomUtilisateur();
                case 2 -> item.getNomSalle();
                case 3 -> item.getDate();
                case 4 -> item.getHeureDebut();
                case 5 -> item.getHeureFin();
                case 6 -> item.getMotif();
                default -> item.getStatut();
            };
        }
    }

    private static final class RoomTableModel extends AbstractTableModel {
        private final String[] columns = {"ID", "Nom", "Type", "Capacité", "Disponible"};
        private List<Room> rows = new ArrayList<>();
        void setRows(List<Room> rows) { this.rows = new ArrayList<>(rows); fireTableDataChanged(); }
        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return columns.length; }
        @Override public String getColumnName(int column) { return columns[column]; }
        @Override public Object getValueAt(int row, int column) {
            Room item = rows.get(row);
            return switch (column) {
                case 0 -> item.getId();
                case 1 -> item.getNom();
                case 2 -> item.getType();
                case 3 -> item.getCapacite();
                default -> item.isDisponible() ? "Oui" : "Non";
            };
        }
    }
}
