package com.example.animalpictures.endtoend;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.io.IOException;
import java.net.InetSocketAddress;

/**
 * End-to-end test: the whole app, started on a real port and called over HTTP, with nothing faked inside.
 * Only the picture websites are played by a small local web server, so the tests need no internet.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:end-to-end-test;DB_CLOSE_DELAY=-1")
class AnimalPicturesEndToEndIT {

    private static final byte[] DOG_IMAGE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x01, 0x02};

    private static HttpServer websites;

    @LocalServerPort
    int port;

    RestTestClient client;

    /** Starts the fake websites, then points the app to them: the first dog website and the only bear one are down. */
    @DynamicPropertySource
    static void useFakeWebsites(DynamicPropertyRegistry registry) throws IOException {
        websites = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        websites.createContext("/down", exchange -> {
            exchange.sendResponseHeaders(503, -1);
            exchange.close();
        });
        websites.createContext("/dog", exchange -> {
            exchange.getResponseHeaders().set("Content-Type", "image/jpeg");
            exchange.sendResponseHeaders(200, DOG_IMAGE.length);
            exchange.getResponseBody().write(DOG_IMAGE);
            exchange.close();
        });
        websites.start();
        String url = "http://localhost:" + websites.getAddress().getPort();
        registry.add("animal-pictures.urls.dog[0]", () -> url + "/down");
        registry.add("animal-pictures.urls.dog[1]", () -> url + "/dog/{width}/{height}");
        registry.add("animal-pictures.urls.bear[0]", () -> url + "/down");
    }

    @AfterAll
    static void stopFakeWebsites() {
        websites.stop(0);
    }

    @BeforeEach
    void connectToTheApp() {
        client = RestTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
    }

    @Test
    void savesDogsFromTheSecondWebsiteThenReturnsTheLastOne() {
        client.post().uri("/api/pictures/dog?count=2").exchange()
                .expectStatus().isCreated()
                .expectBody().jsonPath("$.length()").isEqualTo(2);

        client.get().uri("/api/pictures/dog/latest").exchange()
                .expectStatus().isOk()
                .expectHeader().contentType("image/jpeg")
                .expectBody(byte[].class).isEqualTo(DOG_IMAGE);
    }

    @Test
    void answers502AndSavesNothingWhenEveryWebsiteIsDown() {
        client.post().uri("/api/pictures/bear").exchange()
                .expectStatus().isEqualTo(502);

        client.get().uri("/api/pictures/bear/latest").exchange()
                .expectStatus().isNotFound();
    }
}
