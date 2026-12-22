package com.example.animalpictures.core;

import java.util.Arrays;
import java.util.stream.Collectors;

/** The URL asked for an animal the service does not know. Answered with 400. */
public class UnknownAnimalException extends RuntimeException {

    public UnknownAnimalException(String name) {
        super("Unknown animal '%s'. Use one of: %s".formatted(name, knownAnimals()));
    }

    private static String knownAnimals() {
        return Arrays.stream(Animal.values())
                .map(Animal::lowercaseName)
                .collect(Collectors.joining(", "));
    }
}
