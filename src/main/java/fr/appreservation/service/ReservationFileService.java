package fr.appreservation.service;

import fr.appreservation.model.Reservation;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public final class ReservationFileService {
    private ReservationFileService() {}

    public static void exportCsv(Path destination, List<Reservation> reservations) throws IOException {
        StringBuilder csv = new StringBuilder("id;utilisateur;salle;date;heureDebut;heureFin;motif;statut\n");
        for (Reservation item : reservations) {
            csv.append(item.getId()).append(';')
                    .append(field(item.getNomUtilisateur())).append(';')
                    .append(field(item.getNomSalle())).append(';')
                    .append(item.getDate()).append(';')
                    .append(item.getHeureDebut()).append(';')
                    .append(item.getHeureFin()).append(';')
                    .append(field(item.getMotif())).append(';')
                    .append(field(item.getStatut())).append('\n');
        }
        writeAtomically(destination, csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    public static void saveBinary(Path destination, List<Reservation> reservations) throws IOException {
        Path temporary = temporaryPath(destination);
        try {
            try (ObjectOutputStream output = new ObjectOutputStream(new BufferedOutputStream(Files.newOutputStream(temporary)))) {
                output.writeObject(new ArrayList<>(reservations));
            }
            moveIntoPlace(temporary, destination);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public static List<Reservation> loadBinary(Path source) throws IOException {
        try (ObjectInputStream input = new ObjectInputStream(new BufferedInputStream(Files.newInputStream(source)))) {
            input.setObjectInputFilter(info -> {
                if (info.depth() > 12 || info.references() > 20_000 || info.streamBytes() > 8_000_000
                        || info.arrayLength() > 100_000) return ObjectInputFilter.Status.REJECTED;
                Class<?> type = info.serialClass();
                if (type == null) return ObjectInputFilter.Status.UNDECIDED;
                if (type.isArray()) {
                    Class<?> component = type.getComponentType();
                    return component.isPrimitive() || component == Object.class || component == String.class
                            ? ObjectInputFilter.Status.ALLOWED : ObjectInputFilter.Status.REJECTED;
                }
                String name = type.getName();
                return name.equals("java.util.ArrayList") || name.startsWith("java.time.")
                        || name.equals("java.lang.String") || name.equals("fr.appreservation.model.Reservation")
                        ? ObjectInputFilter.Status.ALLOWED : ObjectInputFilter.Status.REJECTED;
            });
            Object value = input.readObject();
            if (!(value instanceof List<?> items)) throw new IOException("Le fichier ne contient pas une sauvegarde de réservations.");
            List<Reservation> reservations = new ArrayList<>();
            for (Object item : items) {
                if (!(item instanceof Reservation reservation)) throw new IOException("Sauvegarde contenant un objet inattendu.");
                reservations.add(reservation);
            }
            return reservations;
        } catch (ClassNotFoundException ex) {
            throw new IOException("Classe inconnue dans la sauvegarde.", ex);
        }
    }

    private static String field(String value) {
        String safe = value == null ? "" : value;
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    private static void writeAtomically(Path destination, byte[] bytes) throws IOException {
        Path temporary = temporaryPath(destination);
        try {
            Files.write(temporary, bytes);
            moveIntoPlace(temporary, destination);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static Path temporaryPath(Path destination) throws IOException {
        Path absolute = destination.toAbsolutePath();
        Path parent = absolute.getParent();
        if (parent != null) Files.createDirectories(parent);
        return Files.createTempFile(parent, absolute.getFileName().toString(), ".tmp");
    }

    private static void moveIntoPlace(Path temporary, Path destination) throws IOException {
        try {
            Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException ex) {
            Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
