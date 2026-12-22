package com.example.animalpictures.api;

import com.example.animalpictures.core.Animal;
import com.example.animalpictures.core.Picture;
import com.example.animalpictures.core.PictureService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/pictures")
public class PictureController {

    private final PictureService service;

    public PictureController(PictureService service) {
        this.service = service;
    }

    /** Task 1a: POST /api/pictures/dog?count=3 fetches 3 dog pictures and saves them. */
    @PostMapping("/{animal}")
    @ResponseStatus(HttpStatus.CREATED)
    public List<PictureResponse> fetchAndSavePictures(
            @PathVariable String animal,
            @RequestParam(defaultValue = "1") @Min(1) @Max(PictureService.MAX_COUNT) int count) {
        return service.fetchAndSavePictures(Animal.fromName(animal), count).stream()
                .map(PictureResponse::from)
                .toList();
    }

    /** Task 1b: GET /api/pictures/dog/latest returns the last saved dog picture, as an image. */
    @GetMapping("/{animal}/latest")
    public ResponseEntity<byte[]> getLatestPicture(@PathVariable String animal) {
        Picture picture = service.findLatestPicture(Animal.fromName(animal));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(picture.getContentType()))
                .cacheControl(CacheControl.noStore())
                .header("X-Picture-Id", String.valueOf(picture.getId()))
                .body(picture.getImageBytes());
    }
}
