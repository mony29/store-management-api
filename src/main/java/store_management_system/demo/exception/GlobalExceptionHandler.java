package store_management_system.demo.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
//import java.nio.file.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
// Think of @RestControllerAdvice like global window.onerror or Axios response interceptor in React
// We no longer need to call handleNotFound or handleDuplicate, etc.
public class GlobalExceptionHandler {
    // 1. 404 Not found (e.g., Product ID 100 does not exist)
    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleNotFound(ResourceNotFoundException exception) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
        problemDetail.setTitle("Resource not found");
        problemDetail.setProperty("timestamp", Instant.now());
        return problemDetail;
    }

    // 2. 409 Conflict (e.g., Duplicate SKU or email)
    @ExceptionHandler(DuplicateResourceException.class)
    public ProblemDetail handleDuplicate(DuplicateResourceException exception) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
        problemDetail.setTitle("Duplicate resource");
        problemDetail.setProperty("timestamp", Instant.now());
        return problemDetail;
    }

    // 3. 422 Unprocessable content (e.g., Insufficient stock during checkout)
    @ExceptionHandler(BusinessRuleException.class)
    public ProblemDetail handleBusinessRule(BusinessRuleException exception) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, exception.getMessage());
        problemDetail.setTitle(("Business rule violation"));
        problemDetail.setProperty("timestamp", Instant.now());
        return problemDetail;
    }

    // 4. 409 Conflict (Optimistic locking when two cashiers buy the last item simultaneously)
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ProblemDetail handleOptimisticLock(ObjectOptimisticLockingFailureException exception) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                "This record was updated by another user while you were processing it. Please refresh and try again.");
        problemDetail.setTitle("Current modification conflict");
        problemDetail.setProperty("timestamp", Instant.now());
        return problemDetail;
    }

    // 5. 400 Bad request (@Valid DTO filed validation errors)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidationErrors(MethodArgumentNotValidException exception) {
        Map<String, String> fieldErrors = new HashMap<>();
        for (FieldError error : exception.getBindingResult().getFieldErrors()) {
            fieldErrors.put(error.getField(), error.getDefaultMessage());
        }

        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Request validation failed. Check the 'errors' field for details.");
        problemDetail.setTitle("Validation error");
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setProperty("errors", fieldErrors);
        return problemDetail;
    }

    // 6. 401 Unauthorized (Wrong email or password during login)
    @ExceptionHandler(BadCredentialsException.class)
    public ProblemDetail handleBadCredentials(BadCredentialsException exception) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNAUTHORIZED,
                "Invalid email or password"
        );
        problemDetail.setTitle("Authentication failed");
        problemDetail.setProperty("timestamp", Instant.now());
        return problemDetail;
    }

    // 7. 403 Forbidden (@PreAuthorize role check failed)
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException exception) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN,
                "You do not have permission to perform this action"
        );
        problemDetail.setTitle("Access denied");
        problemDetail.setProperty("timestamp", Instant.now());
        return problemDetail;
    }
}
