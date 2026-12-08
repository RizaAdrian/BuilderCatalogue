package org.work.buildercatalogue.domain.exception;

/**
 * A record from the catalogue could not be turned into a domain object, for example a colour that
 * is not a number or a negative piece count. The catalogue, not the caller, is at fault.
 */
public class InvalidCatalogueDataException extends RuntimeException {

    /**
     * Creates the exception. The message names only the kind and id of the record; the details stay
     * in the cause, so they can be logged without reaching the client.
     *
     * @param kind  the kind of record, e.g. {@code "user"} or {@code "set"}
     * @param id    the record's id
     * @param cause what was wrong with it
     */
    public InvalidCatalogueDataException(String kind, String id, Throwable cause) {
        super("Invalid catalogue data for " + kind + " " + id, cause);
    }
}
