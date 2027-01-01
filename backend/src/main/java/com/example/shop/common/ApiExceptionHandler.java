package com.example.shop.common;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * One error format (RFC 9457 problem details) for the whole API. The framework's own errors (bad JSON, wrong method,
 * missing parameter, too large, ...) are handled by the parent class. The rest are turned into plain messages here,
 * and nothing technical ever reaches the customer.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    private static ProblemDetail problem(HttpStatus s, String detail) {
        return ProblemDetail.forStatusAndDetail(s, detail);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    ProblemDetail notFound(ResourceNotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, e.getMessage());
    }

    /** A unique value was used twice (a reference, an email, a handle). */
    @ExceptionHandler(DuplicateKeyException.class)
    ProblemDetail duplicate(DuplicateKeyException e) {
        log.info("Duplicate value rejected: {}", e.getMostSpecificCause().getMessage());
        return problem(HttpStatus.CONFLICT, "This value is already in use. Check it and try again.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail integrity(DataIntegrityViolationException e) {
        log.warn("Data rule rejected a change: {}", e.getMostSpecificCause().getMessage());
        return problem(HttpStatus.CONFLICT, "This change conflicts with existing data, so it was not saved. Refresh the page and try again.");
    }

    /** Two requests wanted the same rows at the same moment. Trying again is safe. */
    @ExceptionHandler({CannotAcquireLockException.class, PessimisticLockingFailureException.class})
    ProblemDetail busy(Exception e) {
        log.warn("Lock conflict: {}", e.getMessage());
        return problem(HttpStatus.CONFLICT, "The shop is busy with another change. Please try again in a moment.");
    }

    /** The database or Redis cannot be reached. */
    @ExceptionHandler({DataAccessResourceFailureException.class, CannotCreateTransactionException.class,
            CannotGetJdbcConnectionException.class, QueryTimeoutException.class, RedisConnectionFailureException.class})
    ProblemDetail unavailable(Exception e) {
        log.error("A backing service is not reachable: {}", e.toString());
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "The shop is temporarily unavailable. Please try again in a minute.");
    }

    /** Last resort. Security errors are passed on so the login rules still answer 401 and 403. */
    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception e) throws Exception {
        if (e instanceof AccessDeniedException || e instanceof AuthenticationException) throw e;
        var ref = UUID.randomUUID().toString().substring(0, 8);
        log.error("Unexpected error, reference {}", ref, e);
        var p = problem(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong on our side. Please try again. If it keeps happening, tell us this reference: " + ref);
        p.setProperty("reference", ref);
        return p;
    }
}
