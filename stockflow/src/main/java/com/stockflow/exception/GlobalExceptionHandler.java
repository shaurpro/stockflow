package com.stockflow.exception;

import com.stockflow.dto.ApiError;
import java.util.stream.Collectors;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * One place that turns exceptions into HTTP responses, so controllers and
 * services never need try/catch blocks for it.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ApiError> notFound(NotFoundException e) {
        return respond(HttpStatus.NOT_FOUND, e.getMessage());
    }

    /** Also handles InsufficientStockException, which is a subclass. */
    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ApiError> conflict(ConflictException e) {
        return respond(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler(InvalidRequestException.class)
    public ResponseEntity<ApiError> invalid(InvalidRequestException e) {
        return respond(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    /** A field in the request body broke a rule such as @NotNull or @Min. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> validation(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(field -> field.getField() + " " + field.getDefaultMessage())
                .sorted()
                .collect(Collectors.joining("; "));
        return respond(HttpStatus.BAD_REQUEST, message);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> malformedJson(HttpMessageNotReadableException e) {
        return respond(HttpStatus.BAD_REQUEST, "Request body is missing or is not valid JSON");
    }

    /** For example /orders/abc, where a number is expected. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> wrongType(MethodArgumentTypeMismatchException e) {
        return respond(HttpStatus.BAD_REQUEST, e.getName() + " has the wrong type");
    }

    /** For example a missing Idempotency-Key header. */
    @ExceptionHandler(ServletRequestBindingException.class)
    public ResponseEntity<ApiError> missingHeader(ServletRequestBindingException e) {
        return respond(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    /** Waited too long for a row lock, or the database broke a deadlock. Retrying is safe. */
    @ExceptionHandler(ConcurrencyFailureException.class)
    public ResponseEntity<ApiError> busy(ConcurrencyFailureException e) {
        return respond(HttpStatus.SERVICE_UNAVAILABLE, "The system is busy, please retry");
    }

    private ResponseEntity<ApiError> respond(HttpStatus status, String message) {
        return ResponseEntity.status(status)
                .body(new ApiError(status.value(), status.getReasonPhrase(), message));
    }
}
