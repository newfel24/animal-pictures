package com.example.animalpictures.core;

/** No picture of this animal has been saved yet. Answered with 404. */
public class PictureNotFoundException extends RuntimeException {

    public PictureNotFoundException(Animal animal) {
        super("No %s picture saved yet. Call POST /api/pictures/%s first."
                .formatted(animal.lowercaseName(), animal.lowercaseName()));
    }
}
