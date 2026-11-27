package fr.appreservation;

import fr.appreservation.model.Reservation;
import fr.appreservation.service.ReservationFileService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReservationFileServiceTest {
    @TempDir Path directory;

    @Test
    void exportsCsvAndRoundTripsSerializedBackup() throws Exception {
        Reservation reservation = new Reservation(42, 7, "Alice", 3, "Salle Atlas",
                LocalDate.of(2027, 1, 15), LocalTime.of(9, 0), LocalTime.of(10, 0),
                "Planification; équipe \"A\"", "CONFIRMEE");
        Path csv = directory.resolve("exports").resolve("reservations.csv");
        Path binary = directory.resolve("exports").resolve("reservations.dat");

        ReservationFileService.exportCsv(csv, List.of(reservation));
        ReservationFileService.saveBinary(binary, List.of(reservation));

        assertTrue(Files.readString(csv).contains("\"Planification; équipe \"\"A\"\"\""));
        assertEquals(List.of(reservation.getMotif()),
                ReservationFileService.loadBinary(binary).stream().map(Reservation::getMotif).toList());
        assertTrue(Files.size(binary) > 0);
    }
}
