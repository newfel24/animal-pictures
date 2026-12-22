package com.example.animalpictures.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/** Unit test: the rules of PictureService alone, with a fake provider and a fake database. No Spring. */
@ExtendWith(MockitoExtension.class)
class PictureServiceTest {

    @Mock
    PictureProvider provider;

    @Mock
    PictureDatabase database;

    @InjectMocks
    PictureService service;

    @Test
    void savesAllThePicturesInOneCall() {
        when(provider.fetchPicture(Animal.DOG)).thenReturn(fetched("https://dogs.test/1"), fetched("https://dogs.test/2"));
        when(database.saveAll(anyList())).then(returnsFirstArg());

        List<Picture> saved = service.fetchAndSavePictures(Animal.DOG, 2);

        assertThat(saved).extracting(Picture::getSourceUrl)
                .containsExactly("https://dogs.test/1", "https://dogs.test/2");
        // 1 saveAll for both pictures, and nothing else: that is what makes it all or nothing.
        verify(database).saveAll(anyList());
        verifyNoMoreInteractions(database);
    }

    @Test
    void neverTouchesTheDatabaseWhenOneFetchFails() {
        when(provider.fetchPicture(Animal.DOG))
                .thenReturn(fetched("https://dogs.test/1"))
                .thenThrow(new PictureFetchException("every dog website is down"));

        assertThatThrownBy(() -> service.fetchAndSavePictures(Animal.DOG, 2))
                .isInstanceOf(PictureFetchException.class);

        verifyNoInteractions(database);
    }

    @Test
    void returnsTheLastPicture() {
        Picture last = new Picture(Animal.CAT, "image/jpeg", new byte[] {1}, "https://cats.test/1", Instant.now());
        when(database.findFirstByAnimalOrderByIdDesc(Animal.CAT)).thenReturn(Optional.of(last));

        assertThat(service.findLatestPicture(Animal.CAT)).isSameAs(last);
    }

    @Test
    void saysSoWhenNoPictureIsSavedYet() {
        when(database.findFirstByAnimalOrderByIdDesc(Animal.BEAR)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findLatestPicture(Animal.BEAR))
                .isInstanceOf(PictureNotFoundException.class)
                .hasMessageContaining("No bear picture saved yet");
    }

    private static FetchedPicture fetched(String url) {
        return new FetchedPicture(new byte[] {1, 2, 3}, "image/jpeg", url);
    }
}
