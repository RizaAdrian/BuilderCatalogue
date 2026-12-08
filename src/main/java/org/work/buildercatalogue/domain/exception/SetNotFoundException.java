package org.work.buildercatalogue.domain.exception;

/** No set with the requested name exists in the catalogue. */
public class SetNotFoundException extends RuntimeException {

    /**
     * Creates the exception.
     *
     * @param setName the set name that was not found; included in the message
     */
    public SetNotFoundException(String setName) {
        super("Set not found: " + setName);
    }
}
