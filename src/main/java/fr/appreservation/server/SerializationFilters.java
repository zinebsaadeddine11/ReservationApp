package fr.appreservation.server;

import java.io.ObjectInputFilter;

public final class SerializationFilters {
    private SerializationFilters() {}

    public static ObjectInputFilter applicationObjects() {
        return info -> {
            if (info.depth() > 20 || info.references() > 20_000 || info.streamBytes() > 8_000_000
                    || info.arrayLength() > 100_000) {
                return ObjectInputFilter.Status.REJECTED;
            }
            Class<?> type = info.serialClass();
            if (type == null) return ObjectInputFilter.Status.UNDECIDED;
            if (type.isArray()) {
                Class<?> component = type.getComponentType();
                return component.isPrimitive() || component == Object.class || component == String.class
                        ? ObjectInputFilter.Status.ALLOWED : ObjectInputFilter.Status.REJECTED;
            }
            String name = type.getName();
            if (name.startsWith("fr.appreservation.model.")
                    || name.startsWith("fr.appreservation.protocol.")
                    || name.startsWith("java.time.")
                    || name.equals("java.lang.String")
                    || name.equals("java.lang.Enum")
                    || name.equals("java.util.ArrayList")
                    || name.equals("java.util.CollSer")) {
                return ObjectInputFilter.Status.ALLOWED;
            }
            return ObjectInputFilter.Status.REJECTED;
        };
    }
}
