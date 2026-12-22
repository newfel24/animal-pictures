package com.example.animalpictures.provider;

import com.example.animalpictures.core.Animal;
import com.example.animalpictures.core.FetchedPicture;
import com.example.animalpictures.core.PictureFetchException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests HttpPictureProvider alone, without Spring, against a small local web server that plays the external APIs,
 * including the bad cases seen in real life: an HTML page instead of a picture, an error, a picture too big or too slow,
 * and the fallback to the next URL.
 */
class HttpPictureProviderTest {

    private static final byte[] FAKE_JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x01, 0x02};

    private HttpServer server;
    private String baseUrl;

    @BeforeEach
    void startFakeApi() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/image", exchange -> answer(exchange, 200, "image/jpeg", FAKE_JPEG));
        server.createContext("/html", exchange -> answer(exchange, 200, "text/html", bytes("<html>gone</html>")));
        // An error that looks like a picture: only the status says it is not one.
        server.createContext("/error", exchange -> answer(exchange, 503, "image/jpeg", FAKE_JPEG));
        server.start();
        baseUrl = "http://localhost:" + server.getAddress().getPort();
    }

    @AfterEach
    void stopFakeApi() {
        server.stop(0);
    }

    @Test
    void returnsThePictureAndWhereItCameFrom() {
        FetchedPicture picture = providerFor(5_000_000, baseUrl + "/image/{width}/{height}").fetchPicture(Animal.BEAR);

        assertThat(picture.imageBytes()).isEqualTo(FAKE_JPEG);
        assertThat(picture.contentType()).isEqualTo("image/jpeg");
        assertThat(picture.sourceUrl()).matches(baseUrl + "/image/\\d{3}/\\d{3}");
    }

    @Test
    void rejectsAPageThatIsNotAPicture() {
        // A website in trouble can answer 200 OK with an HTML page, not a picture.
        assertThatThrownBy(() -> providerFor(5_000_000, baseUrl + "/html").fetchPicture(Animal.BEAR))
                .isInstanceOf(PictureFetchException.class)
                .hasMessageContaining("instead of an image");
    }

    @Test
    void rejectsAnErrorAnswer() {
        assertThatThrownBy(() -> providerFor(5_000_000, baseUrl + "/error").fetchPicture(Animal.BEAR))
                .isInstanceOf(PictureFetchException.class)
                .hasMessageContaining("503");
    }

    @Test
    void rejectsAPictureThatIsTooBig() {
        assertThatThrownBy(() -> providerFor(3, baseUrl + "/image").fetchPicture(Animal.BEAR))
                .isInstanceOf(PictureFetchException.class)
                .hasMessageContaining("more than the 3 allowed");
    }

    @Test
    void failsClearlyWhenTheAnimalHasNoUrl() {
        assertThatThrownBy(() -> providerFor(5_000_000, baseUrl + "/image").fetchPicture(Animal.DOG))
                .isInstanceOf(PictureFetchException.class)
                .hasMessage("No picture API configured for dog");
    }

    @Test
    void fallsBackToTheNextUrlWhenOneFails() {
        // The first API sends an HTML page: the second one gives the picture.
        FetchedPicture picture = providerFor(5_000_000, baseUrl + "/html", baseUrl + "/image/{width}/{height}")
                .fetchPicture(Animal.BEAR);

        assertThat(picture.imageBytes()).isEqualTo(FAKE_JPEG);
        assertThat(picture.sourceUrl()).startsWith(baseUrl + "/image/");
    }

    @Test
    void saysWhyEachUrlFailedWhenNoneWorks() {
        assertThatThrownBy(() -> providerFor(5_000_000, baseUrl + "/html", baseUrl + "/error", "http://localhost:1/dead")
                .fetchPicture(Animal.BEAR))
                .isInstanceOf(PictureFetchException.class)
                .hasMessageContaining("Every picture API failed for bear")
                .hasMessageContaining("instead of an image")
                .hasMessageContaining("503")
                // A closed port: the exact error depends on the machine, so only check that a reason is given.
                .hasMessageContaining("Could not reach http://localhost:1/dead (")
                .hasMessageNotContaining("null");
    }

    @Test
    @Timeout(value = 10, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    void givesUpOnAPictureThatNeverFinishes() {
        // Sends the headers and 5 bytes out of 1000, then nothing. The provider waits 2 seconds (see providerFor).
        server.createContext("/stalled", exchange -> {
            exchange.getResponseHeaders().set("Content-Type", "image/jpeg");
            exchange.sendResponseHeaders(200, 1000);
            exchange.getResponseBody().write(FAKE_JPEG);
            exchange.getResponseBody().flush();
        });

        assertThatThrownBy(() -> providerFor(5_000_000, baseUrl + "/stalled").fetchPicture(Animal.BEAR))
                .isInstanceOf(PictureFetchException.class)
                .hasMessageContaining("took more than 2000 ms");
    }

    @Test
    void randomSizeChangesAndStaysBetween200And500() {
        Set<String> sizes = new HashSet<>();
        for (int i = 0; i < 100; i++) {
            String url = HttpPictureProvider.withRandomSize("{width}x{height}");
            sizes.add(url);
            String[] size = url.split("x");
            assertThat(Integer.parseInt(size[0])).isBetween(200, 500);
            assertThat(Integer.parseInt(size[1])).isBetween(200, 500);
        }
        assertThat(sizes).hasSizeGreaterThan(1);
    }

    private static HttpPictureProvider providerFor(int maxBytes, String... bearUrls) {
        Map<Animal, List<String>> urls = Map.of(Animal.BEAR, List.of(bearUrls));
        return new HttpPictureProvider(new PictureProviderProperties(urls, Duration.ofSeconds(2), maxBytes));
    }

    private static void answer(HttpExchange exchange, int status, String contentType, byte[] body)
            throws IOException {
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
