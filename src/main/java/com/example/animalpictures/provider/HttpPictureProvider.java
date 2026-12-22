package com.example.animalpictures.provider;

import com.example.animalpictures.core.Animal;
import com.example.animalpictures.core.FetchedPicture;
import com.example.animalpictures.core.PictureFetchException;
import com.example.animalpictures.core.PictureProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Fetches pictures over HTTP, from the URLs configured for each animal. */
@Component
public class HttpPictureProvider implements PictureProvider {

    private static final Logger log = LoggerFactory.getLogger(HttpPictureProvider.class);

    static final int MIN_SIZE = 200;
    static final int MAX_SIZE = 500;

    private final PictureProviderProperties properties;
    private final HttpClient httpClient;

    public HttpPictureProvider(PictureProviderProperties properties) {
        this.properties = properties;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.timeout())
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    /** Tries the animal's URLs in order and returns the first picture. If every URL fails, says why for each. */
    @Override
    public FetchedPicture fetchPicture(Animal animal) {
        List<String> templates = properties.urls().getOrDefault(animal, List.of());
        if (templates.isEmpty()) {
            throw new PictureFetchException("No picture API configured for " + animal.lowercaseName());
        }
        List<String> failures = new ArrayList<>();
        for (String template : templates) {
            try {
                return downloadPicture(withRandomSize(template));
            } catch (PictureFetchException e) {
                if (Thread.currentThread().isInterrupted()) {
                    throw e;
                }
                // Log each failure: the fallback must not hide a provider that is dying.
                log.warn("Picture API failed: {}", e.getMessage());
                failures.add(e.getMessage());
            }
        }
        throw new PictureFetchException("Every picture API failed for %s: %s"
                .formatted(animal.lowercaseName(), String.join("; ", failures)));
    }

    private FetchedPicture downloadPicture(String url) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("Accept", "image/*")
                .GET()
                .build();
        CompletableFuture<HttpResponse<byte[]>> call =
                httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray());
        try {
            // The time limit covers the whole call, image included: HttpRequest.timeout() stops at the headers.
            HttpResponse<byte[]> response = call.get(properties.timeout().toMillis(), TimeUnit.MILLISECONDS);
            String contentType = response.headers().firstValue("Content-Type").orElse("");
            // Check what came back: a website in trouble can answer 200 with an HTML page, not a picture.
            if (response.statusCode() != 200 || !contentType.startsWith("image/")) {
                throw new PictureFetchException("%s answered %d with '%s' instead of an image"
                        .formatted(url, response.statusCode(), contentType));
            }
            if (response.body().length > properties.maxBytes()) {
                throw new PictureFetchException("%s sent %d bytes, more than the %d allowed"
                        .formatted(url, response.body().length, properties.maxBytes()));
            }
            return new FetchedPicture(response.body(), contentType, url);
        } catch (TimeoutException e) {
            call.cancel(true);
            throw new PictureFetchException("%s took more than %d ms".formatted(url, properties.timeout().toMillis()), e);
        } catch (ExecutionException e) {
            throw new PictureFetchException("Could not reach %s (%s)"
                    .formatted(url, e.getCause().getClass().getSimpleName()), e);
        } catch (InterruptedException e) {
            call.cancel(true);
            Thread.currentThread().interrupt();
            throw new PictureFetchException("Interrupted while calling " + url, e);
        }
    }

    /** placebear.com returns the same bear for the same size, so each call asks for a random size. */
    static String withRandomSize(String template) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        return template
                .replace("{width}", String.valueOf(random.nextInt(MIN_SIZE, MAX_SIZE + 1)))
                .replace("{height}", String.valueOf(random.nextInt(MIN_SIZE, MAX_SIZE + 1)));
    }
}
