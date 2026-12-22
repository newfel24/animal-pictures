package com.example.animalpictures.core;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Saves and finds pictures in the H2 database. Spring Data writes the code and the SQL behind this interface,
 * including saveAll.
 */
public interface PictureDatabase extends JpaRepository<Picture, Long> {

    /** Spring Data writes this query from the method name: the highest id for this animal. */
    Optional<Picture> findFirstByAnimalOrderByIdDesc(Animal animal);
}
