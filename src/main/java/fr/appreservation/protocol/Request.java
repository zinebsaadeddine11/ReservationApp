package fr.appreservation.protocol;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalTime;

public final class Request implements Serializable {
    private static final long serialVersionUID = 1L;

    public final Action action;
    public String email;
    public char[] password;
    public String sessionToken;
    public long id;
    public long roomId;
    public LocalDate date;
    public LocalTime start;
    public LocalTime end;
    public String purpose;
    public String query;
    public String roomName;
    public String roomType;
    public int capacity;
    public boolean available;

    public Request(Action action) { this.action = action; }
}
