package com.example.animalpictures.core;

/** An external picture API failed or did not send an image. Answered with 502. */
public class PictureFetchException extends RuntimeException {

    public PictureFetchException(String message) {
        super(message);
    }

    public PictureFetchException(String message, Throwable cause) {
        super(message, cause);
    }
}
