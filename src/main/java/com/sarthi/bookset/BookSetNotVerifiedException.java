package com.sarthi.bookset;

/**
 * Book No + Set No has not passed IBS "Verify Book &amp; Set". Extends BookSetInUseException so the
 * controllers that already return its message (HTTP 409) handle this too.
 */
public class BookSetNotVerifiedException extends BookSetInUseException {

    public BookSetNotVerifiedException(String message) {
        super(message);
    }
}
