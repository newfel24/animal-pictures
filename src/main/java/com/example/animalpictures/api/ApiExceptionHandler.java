package com.example.animalpictures.api;

import com.example.animalpictures.core.PictureFetchException;
import com.example.animalpictures.core.PictureNotFoundException;
import com.example.animalpictures.core.UnknownAnimalException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.stream.Collectors;

/**
 * Turns errors into clear HTTP answers, in the standard "problem details" JSON format (RFC 9457).
 * The parent class already does it for Spring's own errors, like a count that is not a number (400).
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(UnknownAnimalException.class)
    ProblemDetail handleUnknownAnimal(UnknownAnimalException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(PictureNotFoundException.class)
    ProblemDetail handlePictureNotFound(PictureNotFoundException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    /** A count of 0 or 11: say which parameter is wrong and why, not only "Validation failure". */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException e,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detail = e.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream()
                        .map(error -> result.getMethodParameter().getParameterName() + " " + error.getDefaultMessage()))
                .collect(Collectors.joining("; "));
        return handleExceptionInternal(e, ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail),
                headers, HttpStatus.BAD_REQUEST, request);
    }

    /** 502 Bad Gateway: our service is fine, the external picture API is not. */
    @ExceptionHandler(PictureFetchException.class)
    ProblemDetail handlePictureFetchFailed(PictureFetchException e) {
        log.warn("External picture API failed: {}", e.getMessage());
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, e.getMessage());
    }
}
