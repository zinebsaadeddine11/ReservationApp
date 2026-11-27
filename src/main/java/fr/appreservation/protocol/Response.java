package fr.appreservation.protocol;

import java.io.Serializable;

public final class Response implements Serializable {
    private static final long serialVersionUID = 1L;

    public final boolean success;
    public final String message;
    public final Object payload;

    public Response(boolean success, String message, Object payload) {
        this.success = success;
        this.message = message;
        this.payload = payload;
    }

    public static Response ok(String message, Object payload) {
        return new Response(true, message, payload);
    }

    public static Response error(String message) {
        return new Response(false, message, null);
    }
}
