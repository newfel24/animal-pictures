package com.example.animalpictures.core;

/**
 * Where pictures come from. The service only knows this interface:
 * the real one calls the picture APIs over HTTP (package "provider"), and the tests use a fake one.
 * So a dead API is replaced without touching the rest.
 */
public interface PictureProvider {

    FetchedPicture fetchPicture(Animal animal);
}
