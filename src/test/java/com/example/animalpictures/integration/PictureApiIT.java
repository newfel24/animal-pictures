package com.example.animalpictures.integration;

import com.example.animalpictures.core.Animal;
import com.example.animalpictures.core.FetchedPicture;
import com.example.animalpictures.core.PictureDatabase;
import com.example.animalpictures.core.PictureFetchException;
import com.example.animalpictures.core.PictureProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test: the 2 endpoints with the real controller, service and H2 database (in memory) working together.
 * Only the external picture APIs are replaced by a fake, so the tests need no internet.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:api-test;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class PictureApiIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    PictureDatabase database;

    @MockitoBean
    PictureProvider provider;

    @BeforeEach
    void emptyDatabase() {
        database.deleteAll();
    }

    @Test
    void savesPicturesAndReturnsTheLastOne() throws Exception {
        when(provider.fetchPicture(Animal.DOG)).thenReturn(
                picture("first dog", "image/jpeg", "https://dogs.test/1"),
                picture("second dog", "image/png", "https://dogs.test/2"));

        mvc.perform(post("/api/pictures/dog").param("count", "2"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].animal").value("dog"))
                .andExpect(jsonPath("$[1].sourceUrl").value("https://dogs.test/2"));

        mvc.perform(get("/api/pictures/dog/latest"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(bytes("second dog")))
                .andExpect(header().string("Cache-Control", "no-store"));

        verify(provider, times(2)).fetchPicture(Animal.DOG);
        assertThat(database.count()).isEqualTo(2);
    }

    @Test
    void countDefaultsToOne() throws Exception {
        when(provider.fetchPicture(Animal.BEAR)).thenReturn(picture("bear", "image/jpeg", "https://bears.test/1"));

        mvc.perform(post("/api/pictures/bear"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void latestIsPerAnimal() throws Exception {
        when(provider.fetchPicture(Animal.CAT)).thenReturn(picture("cat", "image/jpeg", "https://cats.test/1"));
        when(provider.fetchPicture(Animal.DOG)).thenReturn(picture("dog", "image/jpeg", "https://dogs.test/1"));

        mvc.perform(post("/api/pictures/cat")).andExpect(status().isCreated());
        mvc.perform(post("/api/pictures/dog")).andExpect(status().isCreated());

        mvc.perform(get("/api/pictures/cat/latest"))
                .andExpect(status().isOk())
                .andExpect(content().bytes(bytes("cat")));
    }

    @Test
    void animalNameIsNotCaseSensitive() throws Exception {
        when(provider.fetchPicture(Animal.DOG)).thenReturn(picture("dog", "image/jpeg", "https://dogs.test/1"));

        mvc.perform(post("/api/pictures/DOG")).andExpect(status().isCreated());
    }

    @Test
    void answers404WhenNoPictureIsSavedYet() throws Exception {
        mvc.perform(get("/api/pictures/bear/latest"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail")
                        .value("No bear picture saved yet. Call POST /api/pictures/bear first."));
    }

    @Test
    void answers400ForAnUnknownAnimal() throws Exception {
        mvc.perform(post("/api/pictures/unicorn"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Unknown animal 'unicorn'. Use one of: cat, dog, bear"));

        verifyNoInteractions(provider);
    }

    @Test
    void answers400WhenCountIsOutOfRange() throws Exception {
        mvc.perform(post("/api/pictures/dog").param("count", "0")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/pictures/dog").param("count", "11"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("count must be less than or equal to 10"));
        mvc.perform(post("/api/pictures/dog").param("count", "abc")).andExpect(status().isBadRequest());

        verifyNoInteractions(provider);
    }

    @Test
    void savesNothingWhenAnExternalApiFails() throws Exception {
        when(provider.fetchPicture(Animal.DOG))
                .thenReturn(picture("dog", "image/jpeg", "https://dogs.test/1"))
                .thenThrow(new PictureFetchException("place.dog is down"));

        mvc.perform(post("/api/pictures/dog").param("count", "2"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.detail").value("place.dog is down"));

        assertThat(database.count()).isZero();
    }

    private static FetchedPicture picture(String content, String contentType, String url) {
        return new FetchedPicture(bytes(content), contentType, url);
    }

    private static byte[] bytes(String content) {
        return content.getBytes(StandardCharsets.UTF_8);
    }
}
