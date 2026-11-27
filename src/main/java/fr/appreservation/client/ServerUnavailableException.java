package fr.appreservation.client;

import java.io.IOException;

public final class ServerUnavailableException extends IOException {
    private static final long serialVersionUID = 1L;

    public ServerUnavailableException(IOException cause) {
        super("Serveur indisponible. Vérifiez que ReservationServer fonctionne sur le port configuré.", cause);
    }
}
