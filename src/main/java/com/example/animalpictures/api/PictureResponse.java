package com.example.animalpictures.api;

import com.example.animalpictures.core.Picture;

import java.time.Instant;

/** What POST returns for each saved picture: the facts about it, not the image bytes. */
public record PictureResponse(
        Long id,
        String animal,
        String contentType,
        int sizeBytes,
        String sourceUrl,
        Instant createdAt) {

    static PictureResponse from(Picture picture) {
        return new PictureResponse(
                picture.getId(),
                picture.getAnimal().lowercaseName(),
                picture.getContentType(),
                picture.getImageBytes().length,
                picture.getSourceUrl(),
                picture.getCreatedAt());
    }
}
