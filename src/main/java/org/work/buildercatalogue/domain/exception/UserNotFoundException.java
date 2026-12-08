package org.work.buildercatalogue.domain.exception;

/** No user with the requested username exists in the catalogue. */
public class UserNotFoundException extends RuntimeException {

    /**
     * Creates the exception.
     *
     * @param username the username that was not found; included in the message
     */
    public UserNotFoundException(String username) {
        super("User not found: " + username);
    }
}
