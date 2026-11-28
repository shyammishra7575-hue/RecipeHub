package com.recipehub.ai;

/** The configured AI provider could not produce a usable answer. Never replaced by a fake response. */
public class AiUnavailableException extends RuntimeException {
    public AiUnavailableException(String message) {
        super(message);
    }

    public AiUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
