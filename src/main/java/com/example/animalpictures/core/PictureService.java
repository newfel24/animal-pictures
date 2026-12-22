package com.example.animalpictures.core;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class PictureService {

    public static final int MAX_COUNT = 10;

    private final PictureProvider provider;
    private final PictureDatabase database;

    public PictureService(PictureProvider provider, PictureDatabase database) {
        this.provider = provider;
        this.database = database;
    }

    /**
     * Fetches {@code count} pictures first, then saves them in 1 transaction (saveAll).
     * So either all of them are saved or none: if 1 external call fails, nothing is half done.
     * The HTTP calls happen outside the transaction, so a slow API never holds the database.
     */
    public List<Picture> fetchAndSavePictures(Animal animal, int count) {
        List<Picture> pictures = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            FetchedPicture fetched = provider.fetchPicture(animal);
            pictures.add(new Picture(animal, fetched.contentType(), fetched.imageBytes(),
                    fetched.sourceUrl(), Instant.now()));
        }
        return database.saveAll(pictures);
    }

    public Picture findLatestPicture(Animal animal) {
        return database.findFirstByAnimalOrderByIdDesc(animal)
                .orElseThrow(() -> new PictureNotFoundException(animal));
    }
}
