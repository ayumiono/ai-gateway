package com.mysteel.ai.gateway.provider.exceptions;

public class RequestBodyHandleException extends Exception {

    private static final long serialVersionUID = 1L;
    
    public RequestBodyHandleException(String message, Throwable cause) {
        super(message, cause);
    }
    
    public RequestBodyHandleException(String message) {
        super(message, null);
    }

}
