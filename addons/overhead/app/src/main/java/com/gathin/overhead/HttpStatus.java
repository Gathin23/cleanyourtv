package com.gathin.overhead;

import java.io.IOException;

/** A response other than 200, so callers can back off by the code (4xx much longer than 5xx). */
final class HttpStatus extends IOException {
    private static final long serialVersionUID = 1L;
    final int code;

    HttpStatus(int code) {
        super("HTTP " + code);
        this.code = code;
    }
}
