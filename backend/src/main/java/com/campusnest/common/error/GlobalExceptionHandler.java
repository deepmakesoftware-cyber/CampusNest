package com.campusnest.common.error;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Converts exceptions thrown by controllers into consistent ApiError JSON.
 * Unexpected exceptions are NOT handled here, so Spring returns a generic 500 without internal details.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiError> handleApiException(ApiException ex) {
        return ResponseEntity.status(ex.getStatus()).body(new ApiError(ex.getCode(), ex.getMessage(), ex.getFields()));
    }

    /** Two people changed the same record at the same time (optimistic locking via @Version). */
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ResponseEntity<ApiError> handleConcurrentUpdate(ObjectOptimisticLockingFailureException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError("CONCURRENT_UPDATE",
                "Someone else changed this at the same time. Reload the page and try again."));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ApiError> handleUploadTooLarge(MaxUploadSizeExceededException ex) {
        return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE)
                .body(new ApiError("FILE_TOO_LARGE", "The file is too large. The maximum size is 5 MB."));
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    ResponseEntity<ApiError> handleMissingPart(MissingServletRequestPartException ex) {
        return ResponseEntity.badRequest().body(new ApiError("FILE_MISSING", "Choose a file to upload."));
    }

    /** @Valid failed on a request body: report every invalid field so the form can highlight them. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> fields = new LinkedHashMap<>();
        String language = null;
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            fields.putIfAbsent(error.getField(), error.getDefaultMessage());
            if (language == null && "CleanLanguage".equals(error.getCode())) {
                language = error.getDefaultMessage();
            }
        }
        // Abusive language (B13) gets its own code and message, so pages that show only the message (chat, reviews)
        // still say why the text was refused.
        if (language != null) {
            return ResponseEntity.badRequest().body(new ApiError("INAPPROPRIATE_LANGUAGE", language, fields));
        }
        return ResponseEntity.badRequest()
                .body(new ApiError("VALIDATION_FAILED", "Please correct the highlighted fields.", fields));
    }

    /** Body was not valid JSON, or a value had the wrong type (e.g. an unknown role name). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiError> handleUnreadable(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest().body(new ApiError("MALFORMED_REQUEST", "The request body could not be read."));
    }

    /** A path or query parameter had the wrong type, e.g. /admin/users/abc. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ApiError> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return ResponseEntity.badRequest().body(new ApiError("INVALID_PARAMETER", "Invalid value for '" + ex.getName() + "'."));
    }

    /** A database constraint rejected the write (e.g. two registrations with the same email at the same instant). */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiError> handleConstraint(DataIntegrityViolationException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ApiError("CONFLICT", "This change conflicts with existing data."));
    }
}
