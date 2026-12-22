package com.example.animalpictures.core;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

import java.time.Instant;

/** 1 saved picture: the image bytes and where they came from. */
@Entity
@Table(name = "picture", indexes = @Index(name = "idx_picture_animal", columnList = "animal"))
public class Picture {

    /** IDENTITY: the database numbers each row, so a higher id always means saved later. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** A text column: by default the table would only accept the animals known when it was created. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(16)")
    private Animal animal;

    @Column(nullable = false, length = 100)
    private String contentType;

    @Lob
    @Column(nullable = false)
    private byte[] imageBytes;

    @Column(nullable = false, length = 1000)
    private String sourceUrl;

    @Column(nullable = false)
    private Instant createdAt;

    /** Needed by JPA. */
    protected Picture() {
    }

    public Picture(Animal animal, String contentType, byte[] imageBytes, String sourceUrl, Instant createdAt) {
        this.animal = animal;
        this.contentType = contentType;
        this.imageBytes = imageBytes;
        this.sourceUrl = sourceUrl;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Animal getAnimal() {
        return animal;
    }

    public String getContentType() {
        return contentType;
    }

    public byte[] getImageBytes() {
        return imageBytes;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
