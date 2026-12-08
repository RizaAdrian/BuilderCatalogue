package org.work.buildercatalogue.adapter.in.web;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.work.buildercatalogue.domain.exception.InvalidCatalogueDataException;
import org.work.buildercatalogue.domain.exception.SetNotFoundException;
import org.work.buildercatalogue.domain.exception.UserNotFoundException;

/**
 * Maps exceptions to RFC 9457 problem responses ({@code application/problem+json}).
 *
 * <p>Request errors (missing or malformed parameters) are answered with a fixed message, never
 * the underlying exception text. A failure of the upstream catalogue API (an error status, a
 * timeout or an unreachable host) becomes 502, without the upstream details, and so does a record
 * from the catalogue that can't be mapped. Any other {@link IllegalArgumentException} comes from
 * the request and becomes 400.
 */
@RestControllerAdvice
class GlobalExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * Maps an unknown user or set to 404.
     *
     * @param e the not-found exception
     * @return a 404 problem whose detail names the missing user or set
     */
    @ExceptionHandler({UserNotFoundException.class, SetNotFoundException.class})
    ProblemDetail handleNotFound(RuntimeException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    /**
     * Maps a missing required query parameter to 400.
     *
     * @param e the exception naming the missing parameter
     * @return a 400 problem naming the parameter
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    ProblemDetail handleMissingParameter(MissingServletRequestParameterException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Required query parameter '" + e.getParameterName() + "' is missing");
    }

    /**
     * Maps a parameter that cannot be converted to its type (e.g. a non-numeric threshold) to 400.
     * Handled here so the conversion error's own message is not sent to the client.
     *
     * @param e the conversion failure
     * @return a 400 problem naming the parameter
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Invalid value for parameter '" + e.getName() + "'");
    }

    /**
     * Maps a failure of the upstream catalogue API to 502 Bad Gateway. The upstream response and
     * error text are not passed on to the client, but they are logged so the failure stays visible.
     *
     * @param e the client error: an error status, a timeout or an I/O failure
     * @return a 502 problem with a fixed detail
     */
    @ExceptionHandler(RestClientException.class)
    ProblemDetail handleUpstreamFailure(RestClientException e) {
        LOG.warn("Catalogue API call failed", e);
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, "The catalogue API is unavailable");
    }

    /**
     * Maps catalogue data that can't be turned into domain objects to 502 Bad Gateway: the
     * catalogue, not the caller, is at fault. The record and its details are logged, not returned.
     *
     * @param e the exception naming the record, with the problem as its cause
     * @return a 502 problem with a fixed detail
     */
    @ExceptionHandler(InvalidCatalogueDataException.class)
    ProblemDetail handleInvalidCatalogueData(InvalidCatalogueDataException e) {
        LOG.warn("Catalogue API returned invalid data", e);
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, "The catalogue API returned invalid data");
    }

    /**
     * Maps invalid input to 400. Bad catalogue data never arrives here: the mapper turns it into
     * {@link InvalidCatalogueDataException}.
     *
     * @param e the exception; its message becomes the problem detail
     * @return a 400 problem
     */
    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail handleBadRequest(IllegalArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }
}
