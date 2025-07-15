package com.mysteel.ai.gateway.provider.exceptions;

/**
 * 标识在协议转换时发生了错误
 */
public class TransformationException extends Exception implements Signal {

    private static final long serialVersionUID = 1L;
    
    public TransformationException(String message, Throwable cause) {
        super(message, cause);
    }
    
    public TransformationException(String message) {
        super(message, null);
    }

}
