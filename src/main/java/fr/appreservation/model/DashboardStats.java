package fr.appreservation.model;

import java.io.Serializable;

public final class DashboardStats implements Serializable {
    private static final long serialVersionUID = 1L;

    private final long roomCount;
    private final long activeReservationCount;

    public DashboardStats(long roomCount, long activeReservationCount) {
        this.roomCount = roomCount;
        this.activeReservationCount = activeReservationCount;
    }

    public long getRoomCount() { return roomCount; }
    public long getActiveReservationCount() { return activeReservationCount; }
}
