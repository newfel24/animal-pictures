package com.example.animalpictures.core;

import java.util.Arrays;
import java.util.Locale;

/**
 * The animals the service knows.
 * Adding one means 1 new constant here, 1 new URL in application.properties and 1 new button in index.html.
 */
public enum Animal {
    CAT, DOG, BEAR;

    /** Reads the animal name from the URL: "dog", "Dog" and "DOG" all work. */
    public static Animal fromName(String name) {
        return Arrays.stream(values())
                .filter(animal -> animal.name().equalsIgnoreCase(name))
                .findFirst()
                .orElseThrow(() -> new UnknownAnimalException(name));
    }

    /** The lowercase name used in URLs and JSON, like "dog". */
    public String lowercaseName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
