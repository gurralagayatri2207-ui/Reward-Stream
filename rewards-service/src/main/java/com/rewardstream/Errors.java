package com.rewardstream;

import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.http.*;
import org.springframework.web.context.request.WebRequest;

class Problem extends RuntimeException {
    final int status;
    Problem(int status, String message) {
        super(message);
        this.status = status;
    }
}

@RestControllerAdvice
class Errors extends ResponseEntityExceptionHandler {
    @ExceptionHandler(Problem.class)
    ResponseEntity<?> problem(Problem e) {
        return ResponseEntity.status(e.status).body(Map.of("error", e.getMessage()));
    }

    @ExceptionHandler(DuplicateKeyException.class)
    ResponseEntity<?> duplicate() {
        return problem(new Problem(409, "Identifier already used"));
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        return new ResponseEntity<>(Map.of("error", "Invalid request"), headers, status);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<?> unexpected(Exception e) {
        logger.error("Request failed: " + e.getClass().getSimpleName());
        return problem(new Problem(500, "Request failed"));
    }
}
