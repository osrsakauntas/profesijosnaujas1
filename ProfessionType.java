package com.server.professions.profession;

import java.util.Locale;
import java.util.Optional;

public enum ProfessionType {
    FARMER,
    BLACKSMITH,
    ENCHANTER,
    BAKER,
    MERCHANT,
    ALCHEMIST,
    SHEPHERD;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String commandName() {
        return switch (this) {
            case FARMER -> "ūkininkas";
            case BLACKSMITH -> "kalvis";
            case ENCHANTER -> "būrėjas";
            case BAKER -> "kepėjas";
            case MERCHANT -> "pirklys";
            case ALCHEMIST -> "eliksyrininkas";
            case SHEPHERD -> "piemuo";
        };
    }

    public static Optional<ProfessionType> from(String value) {
        if (value == null) {
            return Optional.empty();
        }
        switch (value.toLowerCase(Locale.ROOT)) {
            case "ūkininkas", "ukininkas" -> {
                return Optional.of(FARMER);
            }
            case "kalvis" -> {
                return Optional.of(BLACKSMITH);
            }
            case "būrėjas", "burejas" -> {
                return Optional.of(ENCHANTER);
            }
            case "kepėjas", "kepejas" -> {
                return Optional.of(BAKER);
            }
            case "pirklys" -> {
                return Optional.of(MERCHANT);
            }
            case "eliksyrininkas", "alchemikas" -> {
                return Optional.of(ALCHEMIST);
            }
            case "piemuo", "ganytojas" -> {
                return Optional.of(SHEPHERD);
            }
        }
        try {
            return Optional.of(valueOf(value.toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException ignored) {
            return Optional.empty();
        }
    }
}