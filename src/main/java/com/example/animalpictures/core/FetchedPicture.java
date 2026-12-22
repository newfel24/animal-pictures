package com.example.animalpictures.core;

/** 1 picture as it came back from an external API. */
public record FetchedPicture(byte[] imageBytes, String contentType, String sourceUrl) {
}
