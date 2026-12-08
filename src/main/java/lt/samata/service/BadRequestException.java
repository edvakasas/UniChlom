package lt.samata.service;

/** The request asks for something that cannot be done, e.g. a setting with an unknown value. */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
