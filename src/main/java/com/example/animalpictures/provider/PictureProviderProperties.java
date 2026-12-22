package com.example.animalpictures.provider;

import com.example.animalpictures.core.Animal;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * The settings under "animal-pictures" in application.properties:
 * the URLs for each animal, tried in order, and how long to wait for an external API.
 * {width} and {height} in a URL are replaced by a random size on each call.
 */
@ConfigurationProperties("animal-pictures")
public record PictureProviderProperties(Map<Animal, List<String>> urls, Duration timeout, Integer maxBytes) {

    public PictureProviderProperties {
        urls = urls == null ? Map.of() : Map.copyOf(urls);
        timeout = timeout == null ? Duration.ofSeconds(10) : timeout;
        maxBytes = maxBytes == null ? 5_000_000 : maxBytes;
    }
}
